package com.example.ui.screens

import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.VoucherEntity
import com.example.domain.DateAndSeriesUtils
import com.example.domain.PartyOutstandingEngine
import com.example.domain.WindowsInvoiceMathEngine
import java.util.Locale

data class PaymentSettlementSummary(
    val eligibleDue: Double,
    val paidAmount: Double,
    val discountAmount: Double,
    val totalSettled: Double,
    val remainingBalance: Double
)

enum class BillAllocationStage {
    CLEARED,
    PARTIAL,
    UNTOUCHED
}

data class BillFifoPreviewRow(
    val billNumber: String,
    val billDateLabel: String,
    val billVoucherId: Long,
    val originalDue: Double,
    val allocatedAmount: Double,
    val postRemainingDue: Double,
    val stage: BillAllocationStage
)

data class PaymentFifoPreview(
    val totalOpenBillsDue: Double,
    val totalAllocated: Double,
    val unallocatedAdvance: Double,
    val clearedBillsCount: Int,
    val partialBillsCount: Int,
    val rows: List<BillFifoPreviewRow>
)

/**
 * Shared payment entry math & defaults matching Windows EXE (`PaymentOutModal.tsx` / `PaymentInModal.tsx`).
 * Pure Kotlin so JVM unit tests verify all quick actions, defaults, validation, and rounding directly.
 */
object PaymentFormCalculations {

    fun formatMoneyInput(amount: Double): String =
        String.format(Locale.US, "%.2f", WindowsInvoiceMathEngine.roundMoney(amount.coerceAtLeast(0.0)))

    /**
     * New Payment-Out and Payment-In entries MUST start at "0.00" (never prefilled with full bill due).
     * Edit mode preserves the stored voucher amount.
     */
    fun initialAmountText(existingVoucher: VoucherEntity?): String =
        if (existingVoucher != null) formatMoneyInput(existingVoucher.amount) else "0.00"

    fun initialDiscountText(existingVoucher: VoucherEntity?): String =
        if (existingVoucher != null && existingVoucher.discountAmount > 0.009) {
            formatMoneyInput(existingVoucher.discountAmount)
        } else {
            "0.00"
        }

    /**
     * Selecting a Party or Bill must NOT auto-fill the outstanding amount for new entries.
     */
    fun defaultAmountOnSelectionChanged(): String = "0.00"

    /**
     * Sanitizes manual decimal currency entry: blocks negatives/letters, limits to 2 fractional digits,
     * and avoids "0.005" artifacts when typing directly into a "0.00" default field.
     */
    fun sanitizeCurrencyInput(previous: String, raw: String): String {
        // Handle typing directly into default "0.00" (e.g. cursor at end -> "0.005" -> "5") BEFORE decimal truncation
        if (previous == "0.00" && raw.length == 5 && raw.startsWith("0.00")) {
            val typed = raw.last()
            if (typed.isDigit()) {
                return if (typed == '0') "0" else typed.toString()
            }
        }

        val cleaned = buildString {
            var seenDot = false
            var decDigits = 0
            for (ch in raw) {
                if (ch.isDigit()) {
                    if (seenDot) {
                        if (decDigits < 2) {
                            append(ch)
                            decDigits++
                        }
                    } else {
                        append(ch)
                    }
                } else if (ch == '.' && !seenDot) {
                    seenDot = true
                    append(ch)
                }
            }
        }

        // Smooth typing directly after default "0.00" (e.g. cursor at end -> "0.005" -> "5")
        if (previous == "0.00" && cleaned.length == 5 && cleaned.startsWith("0.00")) {
            val typed = cleaned.last()
            return if (typed == '0') "0" else typed.toString()
        }
        // Smooth typing into single "0" (e.g. "05" -> "5")
        if (cleaned.length >= 2 && cleaned[0] == '0' && cleaned[1].isDigit()) {
            return cleaned.trimStart('0').ifEmpty { "0" }
        }
        if (cleaned == ".") return "0."
        return cleaned
    }

    /** Full Due: fills eligible outstanding amount with 0.00 discount. */
    fun applyFullDue(eligibleDue: Double): Pair<String, String> {
        val cleanDue = WindowsInvoiceMathEngine.roundMoney(eligibleDue.coerceAtLeast(0.0))
        return formatMoneyInput(cleanDue) to "0.00"
    }

    /** Half (50%): fills half of eligible outstanding amount with 0.00 discount. */
    fun applyHalfDue(eligibleDue: Double): Pair<String, String> {
        val half = WindowsInvoiceMathEngine.roundMoney((eligibleDue / 2.0).coerceAtLeast(0.0))
        return formatMoneyInput(half) to "0.00"
    }

    /**
     * 2% Disc: Windows settlement discount calculation.
     * Rounds 2% discount HALF_UP first so netPaid + discount equals exact eligibleDue to the paisa.
     */
    fun applyTwoPercentDiscount(eligibleDue: Double): Pair<String, String> {
        val cleanDue = WindowsInvoiceMathEngine.roundMoney(eligibleDue.coerceAtLeast(0.0))
        val disc = WindowsInvoiceMathEngine.roundMoney(cleanDue * 0.02)
        val netPaid = WindowsInvoiceMathEngine.roundMoney((cleanDue - disc).coerceAtLeast(0.0))
        return formatMoneyInput(netPaid) to formatMoneyInput(disc)
    }

    /** Settle Diff: computes remaining difference (eligibleDue - currentPaid) as settlement discount. */
    fun applySettleDiff(eligibleDue: Double, currentPaid: Double): String {
        val diff = WindowsInvoiceMathEngine.roundMoney((eligibleDue - currentPaid.coerceAtLeast(0.0)).coerceAtLeast(0.0))
        return formatMoneyInput(diff)
    }

    /** Clear: resets both editable amount and discount fields to 0.00. */
    fun applyClear(): Pair<String, String> = "0.00" to "0.00"

    /**
     * Resolves total eligible due for FIFO multi-bill settlement:
     * sums all open pending bills (even if party balance hasn't reconciled yet) and
     * preserves any larger party ledger due (such as opening balance).
     */
    fun resolveEligibleDue(
        party: PartyEntity?,
        pendingInvoices: List<VoucherEntity>,
        isPaymentOut: Boolean
    ): Double {
        val openBillsSum = WindowsInvoiceMathEngine.roundMoney(
            pendingInvoices.sumOf { PartyOutstandingEngine.effectiveBillRemaining(it) }
        )
        val expectedType = if (isPaymentOut) PartyType.PAYABLE else PartyType.RECEIVABLE
        val partyLedgerDue = if (party != null && party.type == expectedType) {
            WindowsInvoiceMathEngine.roundMoney(party.balance.coerceAtLeast(0.0))
        } else {
            0.0
        }
        return WindowsInvoiceMathEngine.roundMoney(maxOf(openBillsSum, partyLedgerDue))
    }

    /**
     * Simulates exact FIFO bill-by-bill clearing matching `BuildXRepository.applyPaymentAllocation`:
     * If `pinnedBill` is selected, clears it first and spills any remaining amount into the
     * remaining open bills in chronological oldest-first (`Bill 1 -> Bill 2 -> ...`) order.
     */
    fun computeFifoAllocationPreview(
        pendingBills: List<VoucherEntity>,
        pinnedBill: VoucherEntity?,
        totalSettled: Double
    ): PaymentFifoPreview {
        val sortedFifo = PartyOutstandingEngine.sortPendingBillsFifo(
            pendingBills.filter {
                !PartyOutstandingEngine.isCancelledOrDeleted(it) &&
                    PartyOutstandingEngine.effectiveBillRemaining(it) > 0.009
            }
        )
        val orderedCandidates = buildList {
            if (pinnedBill != null &&
                !PartyOutstandingEngine.isCancelledOrDeleted(pinnedBill) &&
                PartyOutstandingEngine.effectiveBillRemaining(pinnedBill) > 0.009
            ) {
                add(pinnedBill)
                addAll(sortedFifo.filter { it.id != pinnedBill.id })
            } else {
                addAll(sortedFifo)
            }
        }

        val totalOpenBillsDue = WindowsInvoiceMathEngine.roundMoney(
            orderedCandidates.sumOf { PartyOutstandingEngine.effectiveBillRemaining(it) }
        )
        var remainingBudget = WindowsInvoiceMathEngine.roundMoney(totalSettled.coerceAtLeast(0.0))
        var totalAllocated = 0.0
        var clearedCount = 0
        var partialCount = 0
        val rows = ArrayList<BillFifoPreviewRow>(orderedCandidates.size)

        for (bill in orderedCandidates) {
            val billDue = PartyOutstandingEngine.effectiveBillRemaining(bill)
            val allocated = if (remainingBudget > 0.009) {
                WindowsInvoiceMathEngine.roundMoney(minOf(remainingBudget, billDue))
            } else {
                0.0
            }
            val postRemaining = WindowsInvoiceMathEngine.roundMoney((billDue - allocated).coerceAtLeast(0.0))
            val stage = when {
                allocated > 0.009 && postRemaining <= 0.009 -> {
                    clearedCount++
                    BillAllocationStage.CLEARED
                }
                allocated > 0.009 -> {
                    partialCount++
                    BillAllocationStage.PARTIAL
                }
                else -> BillAllocationStage.UNTOUCHED
            }
            rows.add(
                BillFifoPreviewRow(
                    billNumber = DateAndSeriesUtils.resolveDisplayDocNo(bill),
                    billDateLabel = bill.dateLabel.ifBlank { bill.isoDate },
                    billVoucherId = bill.id,
                    originalDue = billDue,
                    allocatedAmount = allocated,
                    postRemainingDue = postRemaining,
                    stage = stage
                )
            )
            totalAllocated = WindowsInvoiceMathEngine.roundMoney(totalAllocated + allocated)
            remainingBudget = WindowsInvoiceMathEngine.roundMoney((remainingBudget - allocated).coerceAtLeast(0.0))
        }

        return PaymentFifoPreview(
            totalOpenBillsDue = totalOpenBillsDue,
            totalAllocated = totalAllocated,
            unallocatedAdvance = remainingBudget,
            clearedBillsCount = clearedCount,
            partialBillsCount = partialCount,
            rows = rows
        )
    }

    fun computeSettlementSummary(
        eligibleDue: Double,
        paidText: String,
        discountText: String
    ): PaymentSettlementSummary {
        val due = WindowsInvoiceMathEngine.roundMoney(eligibleDue.coerceAtLeast(0.0))
        val paid = WindowsInvoiceMathEngine.roundMoney((paidText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0))
        val disc = WindowsInvoiceMathEngine.roundMoney((discountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0))
        val settled = WindowsInvoiceMathEngine.roundMoney(paid + disc)
        val remaining = WindowsInvoiceMathEngine.roundMoney(due - settled)
        return PaymentSettlementSummary(
            eligibleDue = due,
            paidAmount = paid,
            discountAmount = disc,
            totalSettled = settled,
            remainingBalance = remaining
        )
    }

    fun validateBeforeSave(
        hasParty: Boolean,
        isPaymentOut: Boolean,
        summary: PaymentSettlementSummary
    ): String? {
        if (!hasParty) {
            return if (isPaymentOut) "Please select a Supplier / Party" else "Please select a Customer / Party"
        }
        if (summary.totalSettled <= 0.009) {
            return if (isPaymentOut) "Please enter a valid Paid Amount" else "Please enter a valid Received Amount"
        }
        if (summary.discountAmount > 0.009) {
            if (summary.eligibleDue <= 0.009) {
                return "Settlement discount requires an eligible outstanding balance"
            }
            if (summary.discountAmount > summary.eligibleDue + 0.009) {
                return "Settlement discount cannot exceed eligible outstanding balance"
            }
        }
        return null
    }
}
