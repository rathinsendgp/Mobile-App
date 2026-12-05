package com.example.domain

import com.example.data.VoucherEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Dynamic, timezone-aware accounting date period model for transaction list filters.
 *
 * Eliminates hardcoded month labels (e.g. "This Month • Nov 01–30") and enforces strict
 * inclusive ISO date bounds (yyyy-MM-dd) so transactions outside the selected period
 * are never mixed into lists or KPI summaries.
 */
enum class TransactionPeriodKind {
    THIS_MONTH,
    PREVIOUS_MONTH,
    LAST_30_DAYS,
    CURRENT_QUARTER,
    ENTIRE_FY,
    ALL_TIME
}

data class TransactionDatePeriod(
    val kind: TransactionPeriodKind,
    val label: String,
    val startIso: String?, // Inclusive yyyy-MM-dd; null for ALL_TIME
    val endIso: String?    // Inclusive yyyy-MM-dd; null for ALL_TIME
) {
    fun matchesIsoDate(isoDate: String?): Boolean {
        if (kind == TransactionPeriodKind.ALL_TIME || startIso == null || endIso == null) return true
        val normalized = DateAndSeriesUtils.toIsoDateOrNull(isoDate) ?: return false
        return normalized >= startIso && normalized <= endIso
    }

    fun matchesVoucher(voucher: VoucherEntity): Boolean {
        if (kind == TransactionPeriodKind.ALL_TIME || startIso == null || endIso == null) return true
        val resolvedIso = resolveVoucherIsoDate(voucher) ?: return false
        return resolvedIso >= startIso && resolvedIso <= endIso
    }

    companion object {

        fun resolveVoucherIsoDate(voucher: VoucherEntity): String? {
            return DateAndSeriesUtils.toIsoDateOrNull(voucher.isoDate)
                ?: DateAndSeriesUtils.toIsoDateOrNull(voucher.dateLabel)
        }

        private fun formatIso(cal: Calendar, timeZone: TimeZone): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = timeZone
            return sdf.format(cal.time)
        }

        private fun formatMonthRange(cal: Calendar, timeZone: TimeZone): String {
            val monSdf = SimpleDateFormat("MMM", Locale.ENGLISH)
            monSdf.timeZone = timeZone
            val mon = monSdf.format(cal.time)
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            return "$mon 01–${maxDay.toString().padStart(2, '0')}"
        }

        fun currentFiscalYearLabel(
            referenceDate: Date = Date(),
            timeZone: TimeZone = TimeZone.getDefault()
        ): String {
            val cal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { time = referenceDate }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) // 0 = Jan, 3 = Apr
            val fyStartYear = if (month >= Calendar.APRIL) year else year - 1
            val fyEndShort = (fyStartYear + 1) % 100
            return "FY $fyStartYear-${fyEndShort.toString().padStart(2, '0')}"
        }

        /**
         * Dynamic period options for Sale Invoices, Purchase Bills, Credit/Debit Notes,
         * Estimates, Orders, and Challans — always anchored to the device's current date & timezone.
         */
        fun standardTransactionOptions(
            referenceDate: Date = Date(),
            timeZone: TimeZone = TimeZone.getDefault()
        ): List<TransactionDatePeriod> {
            val nowCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { time = referenceDate }

            // 1. This Month
            val thisMonthStart = (nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            val thisMonthEnd = (nowCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            val thisMonth = TransactionDatePeriod(
                kind = TransactionPeriodKind.THIS_MONTH,
                label = "This Month • ${formatMonthRange(thisMonthStart, timeZone)}",
                startIso = formatIso(thisMonthStart, timeZone),
                endIso = formatIso(thisMonthEnd, timeZone)
            )

            // 2. Previous Month
            val prevMonthCal = (nowCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
            }
            val prevMonthEnd = (prevMonthCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            val prevMonth = TransactionDatePeriod(
                kind = TransactionPeriodKind.PREVIOUS_MONTH,
                label = "Previous Month • ${formatMonthRange(prevMonthCal, timeZone)}",
                startIso = formatIso(prevMonthCal, timeZone),
                endIso = formatIso(prevMonthEnd, timeZone)
            )

            // 3. Current Indian FY Quarter (Q1: Apr–Jun, Q2: Jul–Sep, Q3: Oct–Dec, Q4: Jan–Mar)
            val year = nowCal.get(Calendar.YEAR)
            val month = nowCal.get(Calendar.MONTH)
            val fyStartYear = if (month >= Calendar.APRIL) year else year - 1
            val fyStartShort = fyStartYear % 100
            val fyEndShort = (fyStartYear + 1) % 100
            val (quarterNum, qStartMonth, qYear) = when (month) {
                in Calendar.APRIL..Calendar.JUNE -> Triple(1, Calendar.APRIL, year)
                in Calendar.JULY..Calendar.SEPTEMBER -> Triple(2, Calendar.JULY, year)
                in Calendar.OCTOBER..Calendar.DECEMBER -> Triple(3, Calendar.OCTOBER, year)
                else -> Triple(4, Calendar.JANUARY, year)
            }
            val qStartCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
                set(qYear, qStartMonth, 1)
            }
            val qEndCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
                set(qYear, qStartMonth + 2, 1)
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            val currentQuarter = TransactionDatePeriod(
                kind = TransactionPeriodKind.CURRENT_QUARTER,
                label = "Current Quarter • Q$quarterNum FY ${fyStartShort.toString().padStart(2, '0')}-${fyEndShort.toString().padStart(2, '0')}",
                startIso = formatIso(qStartCal, timeZone),
                endIso = formatIso(qEndCal, timeZone)
            )

            // 4. Entire Indian FY (Apr 01 – Mar 31)
            val fyStartCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
                set(fyStartYear, Calendar.APRIL, 1)
            }
            val fyEndCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
                set(fyStartYear + 1, Calendar.MARCH, 31)
            }
            val entireFy = TransactionDatePeriod(
                kind = TransactionPeriodKind.ENTIRE_FY,
                label = "Entire FY $fyStartYear-${fyEndShort.toString().padStart(2, '0')}",
                startIso = formatIso(fyStartCal, timeZone),
                endIso = formatIso(fyEndCal, timeZone)
            )

            // 5. All Time (unbounded)
            val allTime = TransactionDatePeriod(
                kind = TransactionPeriodKind.ALL_TIME,
                label = "All Time",
                startIso = null,
                endIso = null
            )

            return listOf(thisMonth, prevMonth, currentQuarter, entireFy, allTime)
        }

        /**
         * Dynamic period options for Payment-In & Payment-Out lists.
         */
        fun paymentListOptions(
            referenceDate: Date = Date(),
            timeZone: TimeZone = TimeZone.getDefault()
        ): List<TransactionDatePeriod> {
            val std = standardTransactionOptions(referenceDate, timeZone)
            val thisMonth = std.first { it.kind == TransactionPeriodKind.THIS_MONTH }
            val endCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { time = referenceDate }
            val start30 = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -29) }
            val last30 = TransactionDatePeriod(
                kind = TransactionPeriodKind.LAST_30_DAYS,
                label = "Last 30 Days",
                startIso = formatIso(start30, timeZone),
                endIso = formatIso(endCal, timeZone)
            )
            val allTime = std.first { it.kind == TransactionPeriodKind.ALL_TIME }
            return listOf(thisMonth, last30, allTime)
        }
    }
}
