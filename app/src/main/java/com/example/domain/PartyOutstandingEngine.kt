package com.example.domain

import com.example.data.BuildXDao
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.TagStyle
import com.example.data.VoucherAllocationEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import kotlinx.coroutines.flow.first
import java.util.Locale
import kotlin.math.abs

/**
 * Authoritative Windows-parity party outstanding & supplier summary engine.
 *
 * Rules (matching Windows EXE sqliteInvoiceRepository & party ledger rules):
 * 1. Opening balance: TO_RECEIVE = +openingBalance, TO_PAY = -openingBalance.
 * 2. Active financial vouchers only (excludes isDeleted, CANCELLED, VOID, DELETED,
 *    ledger-neutral pre-billing docs, and [EXPENSE] pay-out vouchers).
 * 3. Strictly scoped per companyId/firmId; matches vouchers to parties by partyId first,
 *    then trimmed case-insensitive partyName fallback when partyId <= 0 or unmapped.
 * 4. Zero double-counting:
 *    - SALE / PURCHASE contribute their actual remaining due (+saleDue / -purchaseDue).
 *    - PAY_IN / PAY_OUT contribute ONLY their unallocated portion (advance / opening-balance
 *      settlement) so payments already deducted from invoice/bill remainingBalance are NEVER
 *      counted twice — whether explicit VoucherAllocationEntity rows exist or vouchers were
 *      synced from Windows Host without nested allocations.
 *    - CREDIT_NOTE / DEBIT_NOTE contribute only their open unallocated credit/debit.
 */
object PartyOutstandingEngine {

    private val VOID_STATUSES = setOf("CANCELLED", "VOID", "DELETED")
    private val SETTLED_STATUSES = setOf("PAID", "SETTLED", "REFUNDED")
    private val LEDGER_NEUTRAL_TYPES = setOf(
        VoucherType.ESTIMATE,
        VoucherType.PROFORMA_INVOICE,
        VoucherType.SALE_ORDER,
        VoucherType.DELIVERY_CHALLAN,
        VoucherType.PURCHASE_ORDER
    )

    data class PartyBalanceComputation(
        val partyId: Long,
        val signedBalance: Double, // +ve = Receivable (You'll Get), -ve = Payable (You'll Give)
        val partyType: String,
        val absoluteBalance: Double,
        val unpaidPurchaseBillsCount: Int,
        val unpaidPurchaseTotal: Double,
        val unpaidSaleInvoicesCount: Int,
        val unpaidSaleTotal: Double,
        val hasActiveFinancialVouchers: Boolean
    )

    data class ReconciledPartySummary(
        val parties: List<PartyEntity>,
        val computationsByPartyId: Map<Long, PartyBalanceComputation>,
        val totalReceivable: Double,
        val totalPayable: Double,
        val receivablePartiesCount: Int,
        val payablePartiesCount: Int,
        val settledPartiesCount: Int,
        val unpaidSupplierBillsCount: Int,
        val unpaidSalesInvoicesCount: Int
    )

    fun isCancelledOrDeleted(v: VoucherEntity): Boolean {
        if (v.isDeleted) return true
        val st = v.status.trim().uppercase(Locale.US)
        return st in VOID_STATUSES
    }

    fun isExpenseVoucher(v: VoucherEntity): Boolean {
        return v.voucherType == VoucherType.PAY_OUT &&
            v.note.trim().startsWith("[EXPENSE]", ignoreCase = true)
    }

    fun isActiveFinancialVoucher(v: VoucherEntity): Boolean {
        if (isCancelledOrDeleted(v)) return false
        if (v.voucherType in LEDGER_NEUTRAL_TYPES) return false
        if (isExpenseVoucher(v)) return false
        return v.voucherType == VoucherType.SALE ||
            v.voucherType == VoucherType.PURCHASE ||
            v.voucherType == VoucherType.PAY_IN ||
            v.voucherType == VoucherType.PAY_OUT ||
            v.voucherType == VoucherType.CREDIT_NOTE ||
            v.voucherType == VoucherType.DEBIT_NOTE
    }

    /**
     * Authoritative remaining balance for a SALE or PURCHASE document.
     * Respects PAID/SETTLED status, non-zero remainingBalance, and falls back to
     * (amount - paidAmount) if a synced UNPAID/OVERDUE bill arrived with remainingBalance == 0.
     */
    fun effectiveBillRemaining(v: VoucherEntity): Double {
        if (isCancelledOrDeleted(v)) return 0.0
        val st = v.status.trim().uppercase(Locale.US)
        if (st in SETTLED_STATUSES) return 0.0
        val gross = abs(v.amount)
        val paid = abs(v.paidAmount).coerceIn(0.0, gross)
        val rawRem = v.remainingBalance
        val resolved = when {
            rawRem > 0.009 -> rawRem.coerceAtMost(gross)
            st == "UNPAID" || st == "OVERDUE" || st == "POSTED" || st == "PARTIAL" || st == "OPEN" ->
                (gross - paid).coerceAtLeast(0.0)
            else -> 0.0
        }
        return WindowsInvoiceMathEngine.roundMoney(resolved.coerceAtLeast(0.0))
    }

    /**
     * Canonical chronological FIFO bill comparator: oldest bill first (`Bill 1` -> `Bill 2` -> ...).
     * Normalizes both `isoDate` and `dateLabel` so legacy/local and synced bills always order consistently.
     */
    fun sortPendingBillsFifo(bills: List<VoucherEntity>): List<VoucherEntity> =
        bills.sortedWith(
            compareBy<VoucherEntity> {
                DateAndSeriesUtils.toIsoDate(it.isoDate.ifBlank { it.dateLabel }).ifBlank { "9999-99-99" }
            }.thenBy { it.createdAt }.thenBy { it.id }
        )

    /**
     * Returns all active unpaid/partial bills for a party in strict FIFO oldest-first order
     * (`SALE` for Payment-In, `PURCHASE` for Payment-Out).
     */
    fun findPartyPendingBillsFifo(
        party: PartyEntity?,
        vouchers: List<VoucherEntity>,
        isPaymentOut: Boolean,
        partyNameFallback: String = ""
    ): List<VoucherEntity> {
        val targetVoucherType = if (isPaymentOut) VoucherType.PURCHASE else VoucherType.SALE
        val targetPartyId = party?.id ?: 0L
        val normTargetName = normalizeName(party?.name?.ifBlank { partyNameFallback } ?: partyNameFallback)
        if (targetPartyId <= 0L && normTargetName.isEmpty()) return emptyList()
        return sortPendingBillsFifo(
            vouchers.filter { v ->
                !isCancelledOrDeleted(v) &&
                    v.voucherType == targetVoucherType &&
                    effectiveBillRemaining(v) > 0.009 &&
                    ((targetPartyId > 0L && v.partyId == targetPartyId) ||
                        (normTargetName.isNotEmpty() && normalizeName(v.partyName) == normTargetName))
            }
        )
    }

    /**
     * Authoritative gross settled amount (cash/bank + cash discount) for PAY_IN / PAY_OUT.
     * Handles both Android storage (`amount = cash`, `discountAmount = disc`) and Host JSON
     * where `amount` may already equal `paidAmount + discountAmount`.
     */
    fun effectivePaymentGross(v: VoucherEntity): Double {
        val amt = abs(v.amount)
        val disc = abs(v.discountAmount)
        val paid = abs(v.paidAmount)
        return if (paid > 0.009 && disc > 0.009 && abs(amt - (paid + disc)) < 0.02) {
            WindowsInvoiceMathEngine.roundMoney(amt)
        } else {
            WindowsInvoiceMathEngine.roundMoney(amt + disc)
        }
    }

    /**
     * Authoritative open credit/debit amount on a CREDIT_NOTE or DEBIT_NOTE before allocation deduction.
     */
    fun effectiveReturnOpenAmount(v: VoucherEntity): Double {
        if (isCancelledOrDeleted(v)) return 0.0
        val st = v.status.trim().uppercase(Locale.US)
        if (st in SETTLED_STATUSES) return 0.0
        val gross = abs(v.amount)
        val rem = when {
            v.remainingBalance > 0.009 -> v.remainingBalance.coerceAtMost(gross)
            else -> (gross - abs(v.paidAmount)).coerceAtLeast(0.0)
        }
        return WindowsInvoiceMathEngine.roundMoney(rem.coerceAtLeast(0.0))
    }

    fun normalizeName(name: String): String = name.trim().lowercase(Locale.US)

    /**
     * Dynamically reconciles every party's live outstanding balance, status type, and
     * firm-wide receivable/payable/unpaid-supplier-bill aggregates from Room records.
     */
    fun reconcileParties(
        parties: List<PartyEntity>,
        vouchers: List<VoucherEntity>,
        allocations: List<VoucherAllocationEntity> = emptyList()
    ): ReconciledPartySummary {
        val activeParties = parties.filter { !it.isDeleted }
        val partyById = activeParties.associateBy { it.id }
        val partyByNormName = HashMap<String, PartyEntity>(activeParties.size)
        for (p in activeParties) {
            val norm = normalizeName(p.name)
            if (norm.isNotEmpty() && !partyByNormName.containsKey(norm)) {
                partyByNormName[norm] = p
            }
        }

        val activeVouchers = vouchers.filter { isActiveFinancialVoucher(it) }
        val activeVoucherIds = activeVouchers.map { it.id }.toHashSet()
        val activeDocNumbers = HashSet<String>(activeVouchers.size * 2)
        val activeServerIds = HashSet<String>(activeVouchers.size)
        for (v in activeVouchers) {
            if (v.voucherNumber.isNotBlank()) activeDocNumbers.add(v.voucherNumber.trim().uppercase(Locale.US))
            if (!v.officialDocNo.isNullOrBlank()) activeDocNumbers.add(v.officialDocNo.trim().uppercase(Locale.US))
            if (!v.serverId.isNullOrBlank()) activeServerIds.add(v.serverId.trim())
        }

        // Group allocations by sourceVoucherId (only counting allocations whose source voucher is active)
        val allocationsBySourceId = HashMap<Long, MutableList<VoucherAllocationEntity>>()
        for (alloc in allocations) {
            if (alloc.sourceVoucherId in activeVoucherIds && alloc.allocatedAmount > 0.009) {
                allocationsBySourceId.getOrPut(alloc.sourceVoucherId) { mutableListOf() }.add(alloc)
            }
        }

        // Assign each active financial voucher to its matching party within the same company
        val vouchersByPartyId = HashMap<Long, MutableList<VoucherEntity>>()
        var unpaidSupplierBillsCount = 0
        var unpaidSalesInvoicesCount = 0

        for (v in activeVouchers) {
            if (v.voucherType == VoucherType.PURCHASE && effectiveBillRemaining(v) > 0.009) {
                unpaidSupplierBillsCount++
            } else if (v.voucherType == VoucherType.SALE && effectiveBillRemaining(v) > 0.009) {
                unpaidSalesInvoicesCount++
            }

            val matchedParty = (if (v.partyId > 0L) partyById[v.partyId] else null)
                ?: partyByNormName[normalizeName(v.partyName)]
            if (matchedParty != null && matchedParty.companyId == v.companyId) {
                vouchersByPartyId.getOrPut(matchedParty.id) { mutableListOf() }.add(v)
            }
        }

        val reconciledParties = ArrayList<PartyEntity>(parties.size)
        val computationsByPartyId = HashMap<Long, PartyBalanceComputation>(activeParties.size)
        var totalReceivable = 0.0
        var totalPayable = 0.0
        var recCount = 0
        var payCount = 0
        var setCount = 0

        for (party in parties) {
            if (party.isDeleted) {
                reconciledParties.add(party)
                continue
            }
            val pVouchers = vouchersByPartyId[party.id].orEmpty()
            val comp = computePartyBalance(party, pVouchers, allocationsBySourceId)
            computationsByPartyId[party.id] = comp

            val updatedParty = applyComputationToParty(party, comp)
            reconciledParties.add(updatedParty)

            when (updatedParty.type) {
                PartyType.RECEIVABLE -> {
                    recCount++
                    totalReceivable = WindowsInvoiceMathEngine.roundMoney(totalReceivable + updatedParty.balance)
                }
                PartyType.PAYABLE -> {
                    payCount++
                    totalPayable = WindowsInvoiceMathEngine.roundMoney(totalPayable + updatedParty.balance)
                }
                else -> setCount++
            }
        }

        return ReconciledPartySummary(
            parties = reconciledParties,
            computationsByPartyId = computationsByPartyId,
            totalReceivable = totalReceivable,
            totalPayable = totalPayable,
            receivablePartiesCount = recCount,
            payablePartiesCount = payCount,
            settledPartiesCount = setCount,
            unpaidSupplierBillsCount = unpaidSupplierBillsCount,
            unpaidSalesInvoicesCount = unpaidSalesInvoicesCount
        )
    }

    private fun computePartyBalance(
        party: PartyEntity,
        partyVouchers: List<VoucherEntity>,
        allocationsBySourceId: Map<Long, List<VoucherAllocationEntity>>
    ): PartyBalanceComputation {
        val openingSigned = if (party.openingBalance > 0.004) {
            if (party.openingBalanceType.equals("TO_PAY", ignoreCase = true)) -abs(party.openingBalance)
            else abs(party.openingBalance)
        } else {
            0.0
        }

        // Preserve legacy/standalone opening balance when a party has NO vouchers and openingBalance == 0
        if (partyVouchers.isEmpty()) {
            val signed = if (abs(openingSigned) > 0.004) {
                openingSigned
            } else {
                when (party.type) {
                    PartyType.RECEIVABLE -> abs(party.balance)
                    PartyType.PAYABLE -> -abs(party.balance)
                    else -> 0.0
                }
            }
            val rounded = WindowsInvoiceMathEngine.roundMoney(signed)
            val (pType, absBal) = signedToTypeAndAbs(rounded)
            return PartyBalanceComputation(
                partyId = party.id,
                signedBalance = rounded,
                partyType = pType,
                absoluteBalance = absBal,
                unpaidPurchaseBillsCount = 0,
                unpaidPurchaseTotal = 0.0,
                unpaidSaleInvoicesCount = 0,
                unpaidSaleTotal = 0.0,
                hasActiveFinancialVouchers = false
            )
        }

        var saleDueTotal = 0.0
        var salePaidTotal = 0.0
        var unpaidSaleCount = 0

        var purchaseDueTotal = 0.0
        var purchasePaidTotal = 0.0
        var unpaidPurchaseCount = 0

        val payIns = mutableListOf<VoucherEntity>()
        val payOuts = mutableListOf<VoucherEntity>()
        val creditNotes = mutableListOf<VoucherEntity>()
        val debitNotes = mutableListOf<VoucherEntity>()

        for (v in partyVouchers) {
            when (v.voucherType) {
                VoucherType.SALE -> {
                    val due = effectiveBillRemaining(v)
                    val paid = (abs(v.amount) - due).coerceAtLeast(0.0)
                    saleDueTotal += due
                    salePaidTotal += paid
                    if (due > 0.009) unpaidSaleCount++
                }
                VoucherType.PURCHASE -> {
                    val due = effectiveBillRemaining(v)
                    val paid = (abs(v.amount) - due).coerceAtLeast(0.0)
                    purchaseDueTotal += due
                    purchasePaidTotal += paid
                    if (due > 0.009) unpaidPurchaseCount++
                }
                VoucherType.PAY_IN -> payIns.add(v)
                VoucherType.PAY_OUT -> payOuts.add(v)
                VoucherType.CREDIT_NOTE -> creditNotes.add(v)
                VoucherType.DEBIT_NOTE -> debitNotes.add(v)
            }
        }

        // Compute unallocated portions for SALE-side settlements (PAY_IN + CREDIT_NOTE)
        val unallocatedPayInAndCn = computeUnallocatedSettlementTotal(
            payments = payIns,
            returns = creditNotes,
            totalBillPaid = salePaidTotal,
            allocationsBySourceId = allocationsBySourceId
        )

        // Compute unallocated portions for PURCHASE-side settlements (PAY_OUT + DEBIT_NOTE)
        val unallocatedPayOutAndDn = computeUnallocatedSettlementTotal(
            payments = payOuts,
            returns = debitNotes,
            totalBillPaid = purchasePaidTotal,
            allocationsBySourceId = allocationsBySourceId
        )

        // Signed balance:
        // +openingSigned + saleDueTotal - purchaseDueTotal - unallocatedPayInAndCn + unallocatedPayOutAndDn
        val signedNet = WindowsInvoiceMathEngine.roundMoney(
            openingSigned + saleDueTotal - purchaseDueTotal - unallocatedPayInAndCn + unallocatedPayOutAndDn
        )
        val (pType, absBal) = signedToTypeAndAbs(signedNet)

        return PartyBalanceComputation(
            partyId = party.id,
            signedBalance = signedNet,
            partyType = pType,
            absoluteBalance = absBal,
            unpaidPurchaseBillsCount = unpaidPurchaseCount,
            unpaidPurchaseTotal = WindowsInvoiceMathEngine.roundMoney(purchaseDueTotal),
            unpaidSaleInvoicesCount = unpaidSaleCount,
            unpaidSaleTotal = WindowsInvoiceMathEngine.roundMoney(saleDueTotal),
            hasActiveFinancialVouchers = true
        )
    }

    /**
     * Computes the exact portion of payments (PAY_IN / PAY_OUT) and returns (CREDIT_NOTE / DEBIT_NOTE)
     * that has NOT already been deducted from invoice/bill `remainingBalance`, guaranteeing
     * zero double-counting across both local Room allocations and Host-synced vouchers.
     */
    private fun computeUnallocatedSettlementTotal(
        payments: List<VoucherEntity>,
        returns: List<VoucherEntity>,
        totalBillPaid: Double,
        allocationsBySourceId: Map<Long, List<VoucherAllocationEntity>>
    ): Double {
        var explicitAllocatedTotal = 0.0
        var unallocatedTotal = 0.0

        val unallocatedCandidatePayments = mutableListOf<Pair<VoucherEntity, Double>>()
        val unallocatedCandidateReturns = mutableListOf<Pair<VoucherEntity, Double>>()

        for (p in payments) {
            val gross = effectivePaymentGross(p)
            if (gross <= 0.009) continue
            val allocs = allocationsBySourceId[p.id]
            if (!allocs.isNullOrEmpty()) {
                val allocSum = allocs.sumOf { it.allocatedAmount }.coerceAtMost(gross)
                explicitAllocatedTotal += allocSum
                unallocatedTotal += (gross - allocSum).coerceAtLeast(0.0)
            } else if (p.remainingBalance > 0.009) {
                unallocatedTotal += p.remainingBalance.coerceAtMost(gross)
                explicitAllocatedTotal += (gross - p.remainingBalance.coerceAtMost(gross)).coerceAtLeast(0.0)
            } else if (p.status.equals("ADVANCE", ignoreCase = true)) {
                unallocatedTotal += gross
            } else {
                // No allocation rows & remainingBalance == 0: may be Host-synced payment
                // already reflected in bill paidAmount, OR a payment against opening balance.
                unallocatedCandidatePayments.add(p to gross)
            }
        }

        for (r in returns) {
            val openAmt = effectiveReturnOpenAmount(r)
            if (openAmt <= 0.009) continue
            val allocs = allocationsBySourceId[r.id]
            if (!allocs.isNullOrEmpty()) {
                val allocSum = allocs.sumOf { it.allocatedAmount }.coerceAtMost(openAmt)
                explicitAllocatedTotal += allocSum
                unallocatedTotal += (openAmt - allocSum).coerceAtLeast(0.0)
            } else if (r.linkedDocNo.isNotBlank()) {
                // Linked return without local allocation rows (e.g. synced from Host)
                unallocatedCandidateReturns.add(r to openAmt)
            } else {
                // Unlinked open credit/debit note directly adjusts party account
                unallocatedTotal += openAmt
            }
        }

        // Any payment/return without explicit allocation rows can at most account for
        // the remaining unexplained `paidAmount` on the party's bills; anything above that
        // is true unallocated advance or opening-balance settlement.
        var unexplainedBillPaid = (totalBillPaid - explicitAllocatedTotal).coerceAtLeast(0.0)
        for ((_, gross) in unallocatedCandidatePayments) {
            val absorbedByBills = minOf(gross, unexplainedBillPaid)
            unexplainedBillPaid = (unexplainedBillPaid - absorbedByBills).coerceAtLeast(0.0)
            unallocatedTotal += (gross - absorbedByBills).coerceAtLeast(0.0)
        }
        for ((_, openAmt) in unallocatedCandidateReturns) {
            val absorbedByBills = minOf(openAmt, unexplainedBillPaid)
            unexplainedBillPaid = (unexplainedBillPaid - absorbedByBills).coerceAtLeast(0.0)
            unallocatedTotal += (openAmt - absorbedByBills).coerceAtLeast(0.0)
        }

        return WindowsInvoiceMathEngine.roundMoney(unallocatedTotal.coerceAtLeast(0.0))
    }

    private fun signedToTypeAndAbs(signed: Double): Pair<String, Double> = when {
        signed > 0.009 -> PartyType.RECEIVABLE to WindowsInvoiceMathEngine.roundMoney(signed)
        signed < -0.009 -> PartyType.PAYABLE to WindowsInvoiceMathEngine.roundMoney(abs(signed))
        else -> PartyType.SETTLED to 0.0
    }

    private fun applyComputationToParty(party: PartyEntity, comp: PartyBalanceComputation): PartyEntity {
        val balanceChanged = abs(party.balance - comp.absoluteBalance) > 0.009
        val typeChanged = party.type != comp.partyType
        if (!balanceChanged && !typeChanged) return party

        val updatedSubtitle = when {
            comp.partyType == PartyType.SETTLED -> "Settled"
            party.subtitleNote.equals("Settled", ignoreCase = true) ||
                party.subtitleNote.equals("All dues cleared", ignoreCase = true) -> {
                if (comp.partyType == PartyType.PAYABLE && comp.unpaidPurchaseBillsCount > 0) {
                    "${comp.unpaidPurchaseBillsCount} unpaid ${if (comp.unpaidPurchaseBillsCount == 1) "bill" else "bills"}"
                } else ""
            }
            else -> party.subtitleNote
        }
        val updatedStyle = when (comp.partyType) {
            PartyType.PAYABLE -> if (updatedSubtitle.isNotBlank()) TagStyle.DANGER else TagStyle.NONE
            PartyType.SETTLED -> TagStyle.SUCCESS
            else -> if (updatedSubtitle.isNotBlank()) TagStyle.NORMAL else TagStyle.NONE
        }
        return party.copy(
            balance = comp.absoluteBalance,
            type = comp.partyType,
            subtitleNote = updatedSubtitle,
            subtitleStyle = updatedStyle,
            hasActiveDot = comp.partyType == PartyType.RECEIVABLE,
            isVerified = comp.partyType == PartyType.SETTLED || party.gstin.length == 15
        )
    }

    /**
     * Links any unlinked vouchers (partyId <= 0) to their matching PartyEntity in Room
     * and persists authoritative reconciled PartyEntity balances & types for the company.
     * Non-destructive: only updates rows whose partyId, balance, or type actually changed.
     */
    suspend fun reconcileCompanyPartiesInDb(dao: BuildXDao, companyId: Int): ReconciledPartySummary {
        val parties = dao.observePartiesByCompany(companyId).first()
        val vouchers = dao.observeVouchersByCompany(companyId).first()
        val allocations = dao.getAllocationsForCompany(companyId)

        val partyByNormName = HashMap<String, PartyEntity>(parties.size)
        for (p in parties) {
            if (!p.isDeleted) {
                val norm = normalizeName(p.name)
                if (norm.isNotEmpty() && !partyByNormName.containsKey(norm)) {
                    partyByNormName[norm] = p
                }
            }
        }

        // Repair missing partyId linkage on vouchers (e.g. synced before party arrived or imported by name)
        val repairedVouchers = ArrayList<VoucherEntity>(vouchers.size)
        for (v in vouchers) {
            if (v.partyId <= 0L && v.partyName.isNotBlank()) {
                val match = partyByNormName[normalizeName(v.partyName)]
                if (match != null && match.companyId == v.companyId) {
                    val linked = v.copy(
                        partyId = match.id,
                        firmId = v.firmId.ifBlank { match.firmId }
                    )
                    dao.updateVoucher(linked)
                    repairedVouchers.add(linked)
                    continue
                }
            }
            repairedVouchers.add(v)
        }

        val summary = reconcileParties(parties, repairedVouchers, allocations)
        val originalById = parties.associateBy { it.id }
        val now = System.currentTimeMillis()
        for (updated in summary.parties) {
            val orig = originalById[updated.id] ?: continue
            if (abs(orig.balance - updated.balance) > 0.009 || orig.type != updated.type) {
                dao.updateParty(updated.copy(updatedAt = now))
            }
        }
        return summary
    }
}
