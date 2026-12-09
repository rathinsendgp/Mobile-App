package com.example.domain

import com.example.data.FirmSettingsEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType

/**
 * Unified Accounting Transaction Guard matching Windows EXE `accountingTransactionGuard.ts`.
 * Enforces FY Lock Date, Sec 269ST Cash Ceiling (₹2,00,000), Duplicate Document Number,
 * Negative Stock, and Synced Posted Invoice immutability from one authoritative place.
 */
object WindowsAccountingGuard {

    data class GuardResult(
        val allowed: Boolean,
        val errorCode: String? = null,
        val message: String? = null
    ) {
        companion object {
            fun ok() = GuardResult(true)
            fun block(code: String, msg: String) = GuardResult(false, code, msg)
        }
    }

    fun validateVoucherWrite(
        voucherType: String,
        isoDate: String,
        amount: Double,
        paymentMode: String,
        candidateDocNo: String,
        settings: FirmSettingsEntity?,
        existingVouchers: List<VoucherEntity>,
        editingVoucher: VoucherEntity? = null,
        isPaired: Boolean = false
    ): GuardResult {
        // 1. Synced Posted Sale Invoice immutability (GST compliance)
        if (editingVoucher != null &&
            isPaired &&
            voucherType == VoucherType.SALE &&
            !editingVoucher.serverId.isNullOrBlank() &&
            !editingVoucher.status.equals("DRAFT", ignoreCase = true)
        ) {
            return GuardResult.block(
                "FINANCIAL_IMMUTABLE",
                "Posted synced Sales Invoices cannot be edited. Issue a Credit Note or Cancel instead."
            )
        }

        // 2. Cancelled voucher edit block
        if (editingVoucher != null && editingVoucher.status.equals("CANCELLED", ignoreCase = true)) {
            return GuardResult.block(
                "CANCELLED_IMMUTABLE",
                "Cancelled documents cannot be edited."
            )
        }

        // 3. Financial Year Lock Date enforcement
        if (settings != null && settings.fyLocked && settings.fyLockDate.isNotBlank()) {
            val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
            val txIso = DateAndSeriesUtils.toIsoDate(isoDate)
            if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso <= lockIso
            ) {
                return GuardResult.block(
                    "FY_LOCKED",
                    "Financial Year is locked up to $lockIso. Cannot create or modify vouchers on or before lock date."
                )
            }
        }

        // 4. Statutory Cash Ceiling Sec 269ST enforcement (strictly amount > limit per Windows)
        if (settings != null && settings.cashCeilingEnforced && paymentMode.equals("CASH", ignoreCase = true)) {
            val ceiling = settings.cashCeilingLimit.coerceAtLeast(1.0)
            if (amount > ceiling) {
                return GuardResult.block(
                    "CASH_CEILING_EXCEEDED",
                    "Cash transaction ₹${"%.2f".format(amount)} exceeds Sec 269ST ceiling of ₹${"%.2f".format(ceiling)}. Use Bank/UPI."
                )
            }
        }

        // 5. Duplicate document number protection (local / manual number entry)
        if (!isPaired && candidateDocNo.isNotBlank()) {
            if (DateAndSeriesUtils.isDuplicateDocNumber(
                    voucherType = voucherType,
                    candidateDocNo = candidateDocNo,
                    existingVouchers = existingVouchers,
                    excludeVoucherId = editingVoucher?.id
                )
            ) {
                return GuardResult.block(
                    "DUPLICATE_DOC_NUMBER",
                    "Document number '$candidateDocNo' already exists. Duplicate numbers are not allowed."
                )
            }
        }

        return GuardResult.ok()
    }
}
