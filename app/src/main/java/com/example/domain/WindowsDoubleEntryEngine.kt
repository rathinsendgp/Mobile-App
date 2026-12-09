package com.example.domain

import com.example.data.BuildXDao
import com.example.data.ContraVoucherEntity
import com.example.data.ExpenseEntity
import com.example.data.IncomeEntity
import com.example.data.JournalLineEntity
import com.example.data.JournalVoucherEntity
import com.example.data.ManualJournalEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import kotlin.math.abs

/**
 * Exact 1:1 Kotlin port of Windows `src/services/doubleEntryPostingService.ts`.
 * Generates strictly balanced double-entry Journal Vouchers (Dr === Cr) for every accounting
 * voucher (Sales, Purchases, Payment-In, Payment-Out / Expenses, Credit Notes, Debit Notes),
 * guaranteeing Trial Balance, Balance Sheet, P&L, and Cash Flow match Windows EXE.
 */
object WindowsDoubleEntryEngine {

    private const val MAX_ROUND_OFF_TOLERANCE = 10.0

    fun isCashMode(paymentMode: String): Boolean {
        val m = paymentMode.trim().lowercase()
        return m.isEmpty() || m.contains("cash")
    }

    fun cashOrBankAccount(paymentMode: String): String =
        if (isCashMode(paymentMode)) "Cash Account" else "Bank Account"

    private fun isBlockedItcVoucher(v: VoucherEntity): Boolean {
        val n = v.note.lowercase(java.util.Locale.US)
        return n.contains("17(5)") || n.contains("blocked") || n.contains("ineligible") || n.contains("personal")
    }

    fun buildJournalForVoucher(
        voucher: VoucherEntity,
        companyId: Int,
        firmId: String
    ): Pair<JournalVoucherEntity, List<JournalLineEntity>>? {
        if (voucher.isDeleted || voucher.status.equals("CANCELLED", ignoreCase = true) || voucher.status.equals("DRAFT", ignoreCase = true)) {
            return null
        }
        val r = WindowsInvoiceMathEngine::roundMoney
        val lines = mutableListOf<JournalLineEntity>()
        val partyTitle = voucher.partyName.ifBlank { "Cash Party" }
        val iso = voucher.isoDate.ifBlank { DateAndSeriesUtils.toIsoDate(voucher.dateLabel) }
        val docNo = voucher.officialDocNo?.ifBlank { null } ?: voucher.voucherNumber

        fun addLine(account: String, group: String, debit: Double = 0.0, credit: Double = 0.0) {
            val dr = r(debit)
            val cr = r(credit)
            if (dr <= 0.004 && cr <= 0.004) return
            lines.add(
                JournalLineEntity(
                    journalVoucherId = 0L,
                    companyId = companyId,
                    firmId = firmId,
                    accountName = account,
                    accountGroup = group,
                    debit = dr,
                    credit = cr
                )
            )
        }

        val jvNo: String
        val sourceType: String
        val narration: String

        when (voucher.voucherType) {
            VoucherType.SALE -> {
                jvNo = "JV-SAL-$docNo"
                sourceType = "SALE"
                narration = "Sales Invoice $docNo to $partyTitle"
                val total = r(voucher.amount)
                val paid = r(if (voucher.paidAmount > 0.0) voucher.paidAmount else (total - voucher.remainingBalance).coerceAtLeast(0.0))
                val pending = r((total - paid).coerceAtLeast(0.0))
                val loyalty = r(voucher.loyaltyDiscount)
                val taxable = r(
                    if (voucher.taxableValue > 0.0) voucher.taxableValue
                    else if (voucher.gstPercent > 0) total / (1.0 + voucher.gstPercent / 100.0)
                    else total
                )
                val cgst = r(voucher.cgst)
                val sgst = r(voucher.sgst)
                val igst = r(voucher.igst)
                val cess = r(voucher.cessAmount)
                val addCharges = r(voucher.additionalCharges)
                val postTaxDisc = if (voucher.discountType.equals("POST_TAX", ignoreCase = true)) r(voucher.extraDiscAmt) else 0.0
                val fallbackGst = if (cgst + sgst + igst <= 0.004 && total > taxable + addCharges + cess) r(total - taxable - addCharges - cess) else 0.0

                addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", debit = paid)
                addLine("Sundry Debtors - $partyTitle", "ASSET", debit = pending)
                addLine("Loyalty Points Redemption Discount", "EXPENSE", debit = loyalty)
                addLine("Discount Allowed Account", "EXPENSE", debit = postTaxDisc)

                addLine("Sales Account", "INCOME", credit = taxable)
                if (addCharges > 0.0) addLine("Freight & Additional Charges Income", "INCOME", credit = addCharges)
                if (cgst > 0.0) addLine("Output CGST Account", "LIABILITY", credit = cgst)
                if (sgst > 0.0) addLine("Output SGST Account", "LIABILITY", credit = sgst)
                if (igst > 0.0) addLine("Output IGST Account", "LIABILITY", credit = igst)
                if (cess > 0.0) addLine("Output Cess Account", "LIABILITY", credit = cess)
                if (fallbackGst > 0.0) {
                    if (voucher.isInterState) {
                        addLine("Output IGST Account", "LIABILITY", credit = fallbackGst)
                    } else {
                        val half = r(fallbackGst / 2.0)
                        addLine("Output CGST Account", "LIABILITY", credit = half)
                        addLine("Output SGST Account", "LIABILITY", credit = r(fallbackGst - half))
                    }
                }
            }

            VoucherType.PURCHASE -> {
                jvNo = "JV-PUR-$docNo"
                sourceType = "PURCHASE"
                narration = "Purchase Bill $docNo from $partyTitle"
                val total = r(voucher.amount)
                val paid = r(if (voucher.paidAmount > 0.0) voucher.paidAmount else (total - voucher.remainingBalance).coerceAtLeast(0.0))
                val pending = r((total - paid).coerceAtLeast(0.0))
                val taxable = r(
                    if (voucher.taxableValue > 0.0) voucher.taxableValue
                    else if (voucher.gstPercent > 0) total / (1.0 + voucher.gstPercent / 100.0)
                    else total
                )
                val cgst = r(voucher.cgst)
                val sgst = r(voucher.sgst)
                val igst = r(voucher.igst)
                val cess = r(voucher.cessAmount)
                val addCharges = r(voucher.additionalCharges)
                val postTaxDisc = if (voucher.discountType.equals("POST_TAX", ignoreCase = true)) r(voucher.extraDiscAmt) else 0.0
                val fallbackGst = if (cgst + sgst + igst <= 0.004 && total > taxable + addCharges + cess) r(total - taxable - addCharges - cess) else 0.0
                val totalTax = r(cgst + sgst + igst + cess + fallbackGst)
                val totalRcmTax = if (voucher.isRcm) totalTax else 0.0
                val isBlockedItc = isBlockedItcVoucher(voucher)

                if (isBlockedItc) {
                    // Sec 17(5) & AS-2: Blocked/ineligible GST is capitalized into purchase cost instead of Input GST Asset
                    addLine("Purchase Account", "EXPENSE", debit = r(taxable + totalTax))
                    if (addCharges > 0.0) addLine("Freight & Additional Charges", "EXPENSE", debit = addCharges)
                } else {
                    addLine("Purchase Account", "EXPENSE", debit = taxable)
                    if (addCharges > 0.0) addLine("Freight & Additional Charges", "EXPENSE", debit = addCharges)
                    if (cgst > 0.0) addLine("Input CGST Account", "ASSET", debit = cgst)
                    if (sgst > 0.0) addLine("Input SGST Account", "ASSET", debit = sgst)
                    if (igst > 0.0) addLine("Input IGST Account", "ASSET", debit = igst)
                    if (cess > 0.0) addLine("Input Cess Account", "ASSET", debit = cess)
                    if (fallbackGst > 0.0) {
                        if (voucher.isInterState) {
                            addLine("Input IGST Account", "ASSET", debit = fallbackGst)
                        } else {
                            val half = r(fallbackGst / 2.0)
                            addLine("Input CGST Account", "ASSET", debit = half)
                            addLine("Input SGST Account", "ASSET", debit = r(fallbackGst - half))
                        }
                    }
                }

                addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", credit = paid)
                addLine("Sundry Creditors - $partyTitle", "LIABILITY", credit = pending)
                if (totalRcmTax > 0.0) addLine("RCM Output GST Payable", "LIABILITY", credit = totalRcmTax)
                if (postTaxDisc > 0.0) addLine("Discount Received Account", "INCOME", credit = postTaxDisc)
            }

            VoucherType.PAY_IN -> {
                jvNo = "JV-PAY-$docNo"
                sourceType = "PAYMENT_IN"
                narration = "Payment-In $docNo from $partyTitle"
                val netReceived = r(voucher.amount)
                val disc = r(voucher.discountAmount)
                val grossSettled = r(netReceived + disc)
                addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", debit = netReceived)
                addLine("Discount Allowed Account", "EXPENSE", debit = disc)
                addLine("Sundry Debtors - $partyTitle", "ASSET", credit = grossSettled)
            }

            VoucherType.PAY_OUT -> {
                jvNo = "JV-PAY-$docNo"
                sourceType = "PAYMENT_OUT"
                val isExpense = voucher.note.startsWith("[EXPENSE]", ignoreCase = true) ||
                    partyTitle.startsWith("EXPENSE:", ignoreCase = true)
                narration = if (isExpense) "Expense $docNo - $partyTitle" else "Payment-Out $docNo to $partyTitle"
                val netPaid = r(voucher.amount)
                val disc = r(voucher.discountAmount)
                val grossSettled = r(netPaid + disc)
                if (isExpense) {
                    addLine("Operating Expenses - $partyTitle", "EXPENSE", debit = grossSettled)
                } else {
                    addLine("Sundry Creditors - $partyTitle", "LIABILITY", debit = grossSettled)
                }
                addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", credit = netPaid)
                addLine("Discount Received Account", "INCOME", credit = disc)
            }

            VoucherType.CREDIT_NOTE -> {
                jvNo = "JV-RET-$docNo"
                sourceType = "CREDIT_NOTE"
                narration = "Sales Return / Credit Note $docNo for $partyTitle"
                val total = r(voucher.amount)
                val taxable = r(
                    when {
                        voucher.isBillOfSupply -> total
                        voucher.taxableValue > 0.0 -> voucher.taxableValue
                        voucher.gstPercent > 0 -> total / (1.0 + voucher.gstPercent / 100.0)
                        else -> total
                    }
                )
                val storedCgst = r(voucher.cgst)
                val storedSgst = r(voucher.sgst)
                val storedIgst = r(voucher.igst)
                val cess = r(voucher.cessAmount.coerceAtLeast(0.0))
                val derivedGst = r((total - taxable - cess).coerceAtLeast(0.0))
                val hasExplicitTax = storedCgst > 0.0 || storedSgst > 0.0 || storedIgst > 0.0
                val cgst = if (hasExplicitTax) storedCgst else if (!voucher.isInterState && !voucher.isBillOfSupply) r(derivedGst / 2.0) else 0.0
                val sgst = if (hasExplicitTax) storedSgst else if (!voucher.isInterState && !voucher.isBillOfSupply) r(derivedGst - cgst) else 0.0
                val igst = if (hasExplicitTax) storedIgst else if (voucher.isInterState && !voucher.isBillOfSupply) derivedGst else 0.0
                val refundedNow = r(if (voucher.paidAmount > 0.0) voucher.paidAmount.coerceAtMost(total) else 0.0)
                val creditToParty = r((total - refundedNow).coerceAtLeast(0.0))
                addLine("Sales Return Account", "EXPENSE", debit = taxable)
                if (cgst > 0.0) addLine("Output CGST Account", "LIABILITY", debit = cgst)
                if (sgst > 0.0) addLine("Output SGST Account", "LIABILITY", debit = sgst)
                if (igst > 0.0) addLine("Output IGST Account", "LIABILITY", debit = igst)
                if (cess > 0.0) addLine("Output Cess Account", "LIABILITY", debit = cess)
                if (refundedNow > 0.0) addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", credit = refundedNow)
                if (creditToParty > 0.0) addLine("Sundry Debtors - $partyTitle", "ASSET", credit = creditToParty)
            }

            VoucherType.DEBIT_NOTE -> {
                jvNo = "JV-RET-$docNo"
                sourceType = "DEBIT_NOTE"
                narration = "Purchase Return / Debit Note $docNo for $partyTitle"
                val total = r(voucher.amount)
                val taxable = r(
                    when {
                        voucher.isBillOfSupply -> total
                        voucher.taxableValue > 0.0 -> voucher.taxableValue
                        voucher.gstPercent > 0 -> total / (1.0 + voucher.gstPercent / 100.0)
                        else -> total
                    }
                )
                val storedCgst = r(voucher.cgst)
                val storedSgst = r(voucher.sgst)
                val storedIgst = r(voucher.igst)
                val cess = r(voucher.cessAmount.coerceAtLeast(0.0))
                val derivedGst = r((total - taxable - cess).coerceAtLeast(0.0))
                val hasExplicitTax = storedCgst > 0.0 || storedSgst > 0.0 || storedIgst > 0.0
                val cgst = if (hasExplicitTax) storedCgst else if (!voucher.isInterState && !voucher.isBillOfSupply) r(derivedGst / 2.0) else 0.0
                val sgst = if (hasExplicitTax) storedSgst else if (!voucher.isInterState && !voucher.isBillOfSupply) r(derivedGst - cgst) else 0.0
                val igst = if (hasExplicitTax) storedIgst else if (voucher.isInterState && !voucher.isBillOfSupply) derivedGst else 0.0
                val receivedNow = r(if (voucher.paidAmount > 0.0) voucher.paidAmount.coerceAtMost(total) else 0.0)
                val debitToParty = r((total - receivedNow).coerceAtLeast(0.0))
                if (receivedNow > 0.0) addLine(cashOrBankAccount(voucher.paymentMode), "ASSET", debit = receivedNow)
                if (debitToParty > 0.0) addLine("Sundry Creditors - $partyTitle", "LIABILITY", debit = debitToParty)
                addLine("Purchase Return Account", "INCOME", credit = taxable)
                if (cgst > 0.0) addLine("Input CGST Account", "ASSET", credit = cgst)
                if (sgst > 0.0) addLine("Input SGST Account", "ASSET", credit = sgst)
                if (igst > 0.0) addLine("Input IGST Account", "ASSET", credit = igst)
                if (cess > 0.0) addLine("Input Cess Account", "ASSET", credit = cess)
            }

            else -> return null
        }

        if (lines.isEmpty()) return null

        // Auto-balance within Windows MAX_ROUND_OFF_TOLERANCE (₹10.00) via Round Off Account
        var drTotal = r(lines.sumOf { it.debit })
        var crTotal = r(lines.sumOf { it.credit })
        val diff = r(drTotal - crTotal)
        if (abs(diff) in 0.005..MAX_ROUND_OFF_TOLERANCE) {
            if (diff > 0.0) {
                addLine("Round Off Account", "EXPENSE", credit = diff)
            } else {
                addLine("Round Off Account", "EXPENSE", debit = abs(diff))
            }
            drTotal = r(lines.sumOf { it.debit })
            crTotal = r(lines.sumOf { it.credit })
        }
        if (abs(drTotal - crTotal) > 0.01) {
            return null
        }

        val jv = JournalVoucherEntity(
            companyId = companyId,
            firmId = firmId,
            voucherNo = jvNo,
            isoDate = iso,
            sourceDocType = sourceType,
            sourceVoucherId = voucher.id,
            sourceDocNo = docNo,
            narration = narration,
            totalDebit = drTotal,
            totalCredit = crTotal,
            isVoided = false,
            createdAt = voucher.createdAt
        )
        return jv to lines
    }

    fun buildJournalForContra(
        contra: ContraVoucherEntity,
        companyId: Int,
        firmId: String
    ): Pair<JournalVoucherEntity, List<JournalLineEntity>>? {
        if (contra.isDeleted || contra.amount <= 0.004) return null
        val amt = WindowsInvoiceMathEngine.roundMoney(contra.amount)
        val docNo = contra.voucherNo.ifBlank { "CTR-${contra.id}" }
        val lines = listOf(
            JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = contra.toAccount.ifBlank { "Bank Account" }, accountGroup = "ASSET", debit = amt, credit = 0.0),
            JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = contra.fromAccount.ifBlank { "Cash Account" }, accountGroup = "ASSET", debit = 0.0, credit = amt)
        )
        val jv = JournalVoucherEntity(
            companyId = companyId, firmId = firmId, voucherNo = "JV-$docNo", isoDate = contra.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
            sourceDocType = "CONTRA", sourceVoucherId = contra.id, sourceDocNo = docNo,
            narration = contra.narration.ifBlank { "Contra $docNo: ${contra.fromAccount} -> ${contra.toAccount}" },
            totalDebit = amt, totalCredit = amt, isVoided = false, createdAt = contra.updatedAt
        )
        return jv to lines
    }

    fun buildJournalForManualJournal(
        mj: ManualJournalEntity,
        companyId: Int,
        firmId: String
    ): Pair<JournalVoucherEntity, List<JournalLineEntity>>? {
        if (mj.isDeleted || mj.totalDebit <= 0.004 || abs(mj.totalDebit - mj.totalCredit) > 0.01) return null
        val docNo = mj.voucherNo.ifBlank { "JV-${mj.id}" }
        val lines = mutableListOf<JournalLineEntity>()
        try {
            val arr = JSONArray(mj.linesJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val accName = obj.optString("accountName", "").trim().ifBlank { continue }
                val accGroup = obj.optString("accountGroup", "ASSET").trim().uppercase().ifBlank { "ASSET" }
                val dr = WindowsInvoiceMathEngine.roundMoney(obj.optDouble("debit", 0.0).coerceAtLeast(0.0))
                val cr = WindowsInvoiceMathEngine.roundMoney(obj.optDouble("credit", 0.0).coerceAtLeast(0.0))
                if (dr > 0.0 || cr > 0.0) {
                    lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = accName, accountGroup = accGroup, debit = dr, credit = cr))
                }
            }
        } catch (_: Exception) {
            return null
        }
        if (lines.size < 2) return null
        val drSum = WindowsInvoiceMathEngine.roundMoney(lines.sumOf { it.debit })
        val crSum = WindowsInvoiceMathEngine.roundMoney(lines.sumOf { it.credit })
        if (abs(drSum - crSum) > 0.01) return null
        val jv = JournalVoucherEntity(
            companyId = companyId, firmId = firmId, voucherNo = docNo, isoDate = mj.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
            sourceDocType = "MANUAL_JOURNAL", sourceVoucherId = mj.id, sourceDocNo = docNo,
            narration = mj.narration.ifBlank { "Manual Journal $docNo" },
            totalDebit = drSum, totalCredit = crSum, isVoided = false, createdAt = mj.updatedAt
        )
        return jv to lines
    }

    fun buildJournalForExpense(
        exp: ExpenseEntity,
        companyId: Int,
        firmId: String
    ): Pair<JournalVoucherEntity, List<JournalLineEntity>>? {
        if (exp.isDeleted || exp.amount <= 0.004) return null
        val total = WindowsInvoiceMathEngine.roundMoney(exp.amount)
        val gst = WindowsInvoiceMathEngine.roundMoney(exp.gstAmount.coerceIn(0.0, total))
        val base = WindowsInvoiceMathEngine.roundMoney((total - gst).coerceAtLeast(0.0))
        val docNo = exp.voucherNo.ifBlank { "EXP-${exp.id}" }
        val lines = mutableListOf<JournalLineEntity>()
        if (base > 0.0) {
            lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Operating Expenses - ${exp.category}", accountGroup = "EXPENSE", debit = base, credit = 0.0))
        }
        if (gst > 0.0) {
            val halfCgst = WindowsInvoiceMathEngine.roundMoney(gst / 2.0)
            val halfSgst = WindowsInvoiceMathEngine.roundMoney(gst - halfCgst)
            if (halfCgst > 0.0) lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Input CGST Account", accountGroup = "ASSET", debit = halfCgst, credit = 0.0))
            if (halfSgst > 0.0) lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Input SGST Account", accountGroup = "ASSET", debit = halfSgst, credit = 0.0))
        }
        lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = cashOrBankAccount(exp.paymentMode), accountGroup = "ASSET", debit = 0.0, credit = total))
        val jv = JournalVoucherEntity(
            companyId = companyId, firmId = firmId, voucherNo = "JV-$docNo", isoDate = exp.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
            sourceDocType = "EXPENSE", sourceVoucherId = exp.id, sourceDocNo = docNo,
            narration = exp.notes.ifBlank { "Expense $docNo - ${exp.category}" },
            totalDebit = total, totalCredit = total, isVoided = false, createdAt = exp.updatedAt
        )
        return jv to lines
    }

    fun buildJournalForIncome(
        inc: IncomeEntity,
        companyId: Int,
        firmId: String
    ): Pair<JournalVoucherEntity, List<JournalLineEntity>>? {
        if (inc.isDeleted || inc.amount <= 0.004) return null
        val total = WindowsInvoiceMathEngine.roundMoney(inc.amount)
        val gst = WindowsInvoiceMathEngine.roundMoney(inc.gstAmount.coerceIn(0.0, total))
        val base = WindowsInvoiceMathEngine.roundMoney((total - gst).coerceAtLeast(0.0))
        val docNo = inc.voucherNo.ifBlank { "INC-${inc.id}" }
        val lines = mutableListOf<JournalLineEntity>()
        lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = cashOrBankAccount(inc.paymentMode), accountGroup = "ASSET", debit = total, credit = 0.0))
        if (base > 0.0) {
            lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Other Income - ${inc.category}", accountGroup = "INCOME", debit = 0.0, credit = base))
        }
        if (gst > 0.0) {
            val halfCgst = WindowsInvoiceMathEngine.roundMoney(gst / 2.0)
            val halfSgst = WindowsInvoiceMathEngine.roundMoney(gst - halfCgst)
            if (halfCgst > 0.0) lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Output CGST Account", accountGroup = "LIABILITY", debit = 0.0, credit = halfCgst))
            if (halfSgst > 0.0) lines.add(JournalLineEntity(journalVoucherId = 0L, companyId = companyId, firmId = firmId, accountName = "Output SGST Account", accountGroup = "LIABILITY", debit = 0.0, credit = halfSgst))
        }
        val jv = JournalVoucherEntity(
            companyId = companyId, firmId = firmId, voucherNo = "JV-$docNo", isoDate = inc.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
            sourceDocType = "INCOME", sourceVoucherId = inc.id, sourceDocNo = docNo,
            narration = inc.notes.ifBlank { "Other Income $docNo - ${inc.category}" },
            totalDebit = total, totalCredit = total, isVoided = false, createdAt = inc.updatedAt
        )
        return jv to lines
    }

    /**
     * Rebuilds the company's double-entry journal tables deterministically from all authoritative Room records
     * (Vouchers + Contra + Manual Journals + Dedicated Expenses + Dedicated Other Incomes).
     */
    suspend fun rebuildJournalsForCompany(
        dao: BuildXDao,
        companyId: Int,
        firmId: String,
        vouchers: List<VoucherEntity>
    ) {
        dao.clearJournalLinesForCompany(companyId)
        dao.clearJournalVouchersForCompany(companyId)
        for (v in vouchers) {
            val built = buildJournalForVoucher(v, companyId, firmId) ?: continue
            val jvId = dao.insertJournalVoucher(built.first)
            dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
        }
        val contras = dao.observeContraVouchersByCompany(companyId).first()
        for (c in contras) {
            val built = buildJournalForContra(c, companyId, firmId) ?: continue
            val jvId = dao.insertJournalVoucher(built.first)
            dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
        }
        val manualJournals = dao.observeManualJournalsByCompany(companyId).first()
        for (mj in manualJournals) {
            val built = buildJournalForManualJournal(mj, companyId, firmId) ?: continue
            val jvId = dao.insertJournalVoucher(built.first)
            dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
        }
        val expenses = dao.observeExpensesByCompany(companyId).first()
        for (e in expenses) {
            val built = buildJournalForExpense(e, companyId, firmId) ?: continue
            val jvId = dao.insertJournalVoucher(built.first)
            dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
        }
        val incomes = dao.observeIncomesByCompany(companyId).first()
        for (inc in incomes) {
            val built = buildJournalForIncome(inc, companyId, firmId) ?: continue
            val jvId = dao.insertJournalVoucher(built.first)
            dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
        }
    }
}
