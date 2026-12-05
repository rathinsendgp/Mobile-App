package com.example.ui.screens

import com.example.data.VoucherEntity
import com.example.domain.WindowsInvoiceMathEngine
import java.util.Locale

data class PaymentSettlementSummary(
    val eligibleDue: Double,
    val paidAmount: Double,
    val discountAmount: Double,
    val totalSettled: Double,
    val remainingBalance: Double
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
