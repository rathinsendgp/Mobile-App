package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import java.util.Locale

internal data class SalesOrPurchaseRow(
    val voucher: VoucherEntity,
    val partyName: String,
    val partyGstin: String,
    val partyGroup: String,
    val docNumber: String,
    val dateLabel: String,
    val mode: String,
    val status: String,
    val billedAmount: Double,
    val noteAdjustment: Double,
    val paidAmount: Double,
    val dueAmount: Double
)

internal fun computeSalesOrPurchaseRows(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    isPurchase: Boolean
): List<SalesOrPurchaseRow> {
    val primaryType = if (isPurchase) VoucherType.PURCHASE else VoucherType.SALE
    val returnType = if (isPurchase) VoucherType.DEBIT_NOTE else VoucherType.CREDIT_NOTE

    val activeParties = uiState.parties.filter { !it.isDeleted }
    val activeVouchers = uiState.vouchers.filter { v -> isValidReportVoucher(v) }

    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())

    return activeVouchers
        .filter { it.voucherType == primaryType || it.voucherType == returnType }
        .map { v ->
            val isReturn = v.voucherType == returnType
            val party = matchPartyForVoucher(v, activeParties)
            val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: "URP / Unregistered"
            val group = party?.partyGroup ?: "General"
            val mode = v.paymentMode.takeIf { it.isNotBlank() } ?: extractPaymentMode(v.note, v.status)
            val status = resolveVoucherStatus(v)
            val billed = if (isReturn) 0.0 else v.amount
            val noteAdj = if (isReturn) v.amount else 0.0
            val due = if (isReturn) 0.0 else com.example.domain.PartyOutstandingEngine.effectiveBillRemaining(v)
            val paid = if (isReturn) 0.0 else (v.amount - due).coerceAtLeast(0.0)
            SalesOrPurchaseRow(
                voucher = v,
                partyName = v.partyName,
                partyGstin = gstin,
                partyGroup = group,
                docNumber = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber)
                    .ifBlank { if (isPurchase) "PB-${v.id}" else "INV-${v.id}" },
                dateLabel = v.dateLabel,
                mode = mode,
                status = if (isReturn) (if (isPurchase) "DEBIT NOTE" else "CREDIT NOTE") else status,
                billedAmount = billed,
                noteAdjustment = noteAdj,
                paidAmount = paid,
                dueAmount = due
            )
        }
        .filter { row ->
            matchesPeriod(row.voucher.isoDate.ifBlank { row.dateLabel }, filter) &&
                (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.partyGroup.equals(filter.partyGroup, true)) &&
                (filter.partyName == "All Parties" || row.partyName.equals(filter.partyName, true)) &&
                (filter.paymentMode == "All Modes" || row.mode.equals(filter.paymentMode, true)) &&
                (filter.paymentStatus == "All Status" || row.status.equals(filter.paymentStatus, true)) &&
                (q.isEmpty() ||
                    row.docNumber.lowercase(Locale.getDefault()).contains(q) ||
                    row.partyName.lowercase(Locale.getDefault()).contains(q) ||
                    row.partyGstin.lowercase(Locale.getDefault()).contains(q))
        }
}

internal fun buildSalesOrPurchaseExport(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    isPurchase: Boolean
): ReportExportPayload {
    val rows = computeSalesOrPurchaseRows(uiState, filter, isPurchase)
    val totalBilled = rows.sumOf { it.billedAmount }
    val totalAdj = rows.sumOf { it.noteAdjustment }
    val totalPaid = rows.sumOf { it.paidAmount }
    val totalDue = rows.sumOf { it.dueAmount }
    val distinctParties = rows.map { it.partyName.lowercase(Locale.getDefault()) }.distinct().size
    val noteLabel = if (isPurchase) "Debit Note" else "Credit Note"
    return ReportExportPayload(
        title = if (isPurchase) "Purchase Report" else "Sales Report",
        subtitle = if (isPurchase) "Detailed Purchase Register" else "Detailed Sales Register",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            (if (isPurchase) "Total Purchase" else "Total Billed") to formatInrExact(totalBilled),
            noteLabel to formatInrExact(totalAdj),
            "Total Paid" to formatInrExact(totalPaid),
            "Total Due" to formatInrExact(totalDue),
            (if (isPurchase) "Suppliers Billed" else "Parties Billed") to "$distinctParties"
        ),
        headers = listOf("Voucher #", "Date", "Party Name", "Mode", "Status", "Billed", noteLabel, "Paid", "Due"),
        rows = rows.map {
            listOf(
                it.docNumber,
                it.dateLabel,
                it.partyName,
                it.mode,
                it.status,
                formatInrExact(it.billedAmount),
                formatInrExact(it.noteAdjustment),
                formatInrExact(it.paidAmount),
                formatInrExact(it.dueAmount)
            )
        },
        footerNote = "Showing ${rows.size} voucher(s) across $distinctParties party ledger(s) • BuildX GST"
    )
}

@Composable
internal fun SalesReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    isPurchase: Boolean
) {
    val rows = remember(uiState.vouchers, uiState.parties, filter, isPurchase) {
        computeSalesOrPurchaseRows(uiState, filter, isPurchase)
    }
    val totalBilled = rows.sumOf { it.billedAmount }
    val totalNoteAdj = rows.sumOf { it.noteAdjustment }
    val totalPaid = rows.sumOf { it.paidAmount }
    val totalDue = rows.sumOf { it.dueAmount }
    val distinctParties = rows.map { it.partyName.lowercase(Locale.getDefault()) }.distinct().size

    val noteLabel = if (isPurchase) "Debit Note" else "Credit Note"
    val billedLabel = if (isPurchase) "Total Purchase" else "Total Billed"
    val rowAmtLabel = if (isPurchase) "Purchase Amt" else "Invoice Amt"
    val partyCountLabel = if (isPurchase) "$distinctParties Suppliers Billed" else "$distinctParties Parties Billed"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Grand Total Summary Card (4-col metric grid)
        ReportSummarySectionCard(
            title = "Grand Total Summary",
            trailingBadge = partyCountLabel,
            trailingBadgeBg = TxSkyBg,
            trailingBadgeText = TxSkyDark
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportKpiCell(
                    label = billedLabel,
                    value = formatInrCompactMetric(totalBilled),
                    modifier = Modifier.weight(1f),
                    bgColor = TxSurfaceSoft,
                    borderColor = TxBorder,
                    valueColor = TxInk
                )
                ReportKpiCell(
                    label = noteLabel,
                    value = formatInrCompactMetric(totalNoteAdj),
                    modifier = Modifier.weight(1f),
                    bgColor = TxAmberBg,
                    borderColor = TxAmberBorder,
                    labelColor = TxAmberDark,
                    valueColor = TxAmberDark
                )
                ReportKpiCell(
                    label = "Total Paid",
                    value = formatInrCompactMetric(totalPaid),
                    modifier = Modifier.weight(1f),
                    bgColor = TxEmeraldBg,
                    borderColor = TxEmeraldBorder,
                    labelColor = TxEmeraldDark,
                    valueColor = TxEmeraldDark
                )
                ReportKpiCell(
                    label = "Total Due",
                    value = formatInrCompactMetric(totalDue),
                    modifier = Modifier.weight(1f),
                    bgColor = TxRoseBg,
                    borderColor = TxRoseBorder,
                    labelColor = TxRoseDark,
                    valueColor = TxRoseDark
                )
            }
        }

        // Register Header
        ReportRegisterSectionTitle(
            title = if (isPurchase) "Detailed Purchase Register" else "Detailed Sales Register",
            rightCaption = "${rows.size} ${if (isPurchase) "Bills" else "Invoices"}"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = if (isPurchase) "No purchase bills match filters" else "No sales invoices match filters",
                subtitle = "Try resetting filters or changing the date period."
            )
        } else {
            rows.forEach { row ->
                val (statusBg, statusFg) = when (row.status) {
                    "Paid" -> TxEmeraldSoft to TxEmeraldDark
                    "Partial" -> TxAmberSoft to TxAmberDark
                    "Overdue" -> TxRoseSoft to TxRoseDark
                    else -> TxRoseSoft to TxRoseDark
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Row: Voucher # + Status + Mode | Date
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = row.docNumber,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxSkyDark
                                )
                                ReportPillTag(
                                    text = row.status.uppercase(Locale.getDefault()),
                                    bgColor = statusBg,
                                    textColor = statusFg
                                )
                                ReportPillTag(
                                    text = row.mode,
                                    bgColor = TxSurfaceMuted,
                                    textColor = TxInkSub
                                )
                            }
                            Text(
                                text = row.dateLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TxMuted
                            )
                        }

                        // Party Name + GSTIN
                        Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                            Text(
                                text = row.partyName,
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "GSTIN: ${row.partyGstin} • ${row.partyGroup}",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                        // 4-col Financial Matrix
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ReportMetricBox(
                                label = rowAmtLabel,
                                value = formatInrWhole(row.billedAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = TxInk
                            )
                            ReportMetricBox(
                                label = noteLabel,
                                value = formatInrWhole(row.noteAdjustment),
                                modifier = Modifier.weight(1f),
                                valueColor = if (row.noteAdjustment > 0.01) TxAmberDark else TxMuted
                            )
                            ReportMetricBox(
                                label = "Paid Amt",
                                value = formatInrWhole(row.paidAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = TxEmeraldDark
                            )
                            ReportMetricBox(
                                label = "Balance Due",
                                value = formatInrWhole(row.dueAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = if (row.dueAmount > 0.01) TxRoseDark else TxEmeraldDark,
                                bgColor = if (row.dueAmount > 0.01) TxRoseBg else TxEmeraldBg
                            )
                        }
                    }
                }
            }
            ReportEndFooter(
                text = "Showing all ${rows.size} ${if (isPurchase) "purchase" else "sales"} entries • End of register"
            )
        }
    }
}

// ============================================================================
// DAY BOOK / ALL TRANSACTIONS REPORT
// ============================================================================

internal data class DayBookRow(
    val id: Long,
    val badgeType: String, // SALE, PURCHASE, PAYMENT-IN, PAYMENT-OUT, EXPENSE, INCOME, CONTRA, JOURNAL
    val docNumber: String,
    val dateLabel: String,
    val partyName: String,
    val partyGroup: String,
    val debitAmount: Double,
    val creditAmount: Double,
    val modeAndRef: String,
    val sortIso: String = ""
)

internal fun computeDayBookRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<DayBookRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val activeParties = uiState.parties.filter { !it.isDeleted }

    val voucherRows = uiState.vouchers
        .filter { v ->
            isValidReportVoucher(v) &&
                v.voucherType in setOf(
                    VoucherType.SALE,
                    VoucherType.PURCHASE,
                    VoucherType.PAY_IN,
                    VoucherType.PAY_OUT,
                    VoucherType.CREDIT_NOTE,
                    VoucherType.DEBIT_NOTE
                )
        }
        .map { v ->
            val party = matchPartyForVoucher(v, activeParties)
            val group = party?.partyGroup ?: "General"
            val mode = v.paymentMode.takeIf { it.isNotBlank() } ?: extractPaymentMode(v.note, v.status)
            // Windows dayBookReportService.ts party-ledger Dr/Cr convention:
            // Sale Dr, Purchase Cr, Pay-In Cr, Pay-Out Dr, Credit Note Cr, Debit Note Dr
            val (badge, dr, cr) = when (v.voucherType) {
                VoucherType.SALE -> Triple("SALE", v.amount, 0.0)
                VoucherType.PURCHASE -> Triple("PURCHASE", 0.0, v.amount)
                VoucherType.PAY_IN -> Triple("PAYMENT-IN", 0.0, v.amount)
                VoucherType.PAY_OUT -> Triple("PAYMENT-OUT", v.amount, 0.0)
                VoucherType.CREDIT_NOTE -> Triple("CREDIT NOTE", 0.0, v.amount)
                VoucherType.DEBIT_NOTE -> Triple("DEBIT NOTE", v.amount, 0.0)
                else -> Triple("SALE", v.amount, 0.0)
            }
            val docNo = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber).ifBlank { "#TX-${v.id}" }
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(v.isoDate.ifBlank { v.dateLabel })
            DayBookRow(
                id = v.id,
                badgeType = badge,
                docNumber = docNo,
                dateLabel = v.dateLabel,
                partyName = v.partyName,
                partyGroup = group,
                debitAmount = dr,
                creditAmount = cr,
                modeAndRef = "$mode • $docNo",
                sortIso = iso
            )
        }

    // ExpenseEntity.amount and IncomeEntity.amount are already GST-inclusive per WindowsDoubleEntryEngine
    val expenseRows = uiState.expenses
        .filter { !it.isDeleted }
        .map { e ->
            val docNo = e.voucherNo.ifBlank { "EXP-${e.id}" }
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(e.isoDate)
            DayBookRow(
                id = 1_000_000L + e.id,
                badgeType = "EXPENSE",
                docNumber = docNo,
                dateLabel = e.isoDate,
                partyName = e.partyName.ifBlank { e.category },
                partyGroup = e.category,
                debitAmount = e.amount,
                creditAmount = 0.0,
                modeAndRef = "${e.paymentMode.ifBlank { "CASH" }} • $docNo",
                sortIso = iso
            )
        }

    val incomeRows = uiState.incomes
        .filter { !it.isDeleted }
        .map { inc ->
            val docNo = inc.voucherNo.ifBlank { "INC-${inc.id}" }
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(inc.isoDate)
            DayBookRow(
                id = 2_000_000L + inc.id,
                badgeType = "INCOME",
                docNumber = docNo,
                dateLabel = inc.isoDate,
                partyName = inc.partyName.ifBlank { inc.category },
                partyGroup = inc.category,
                debitAmount = 0.0,
                creditAmount = inc.amount,
                modeAndRef = "${inc.paymentMode.ifBlank { "CASH" }} • $docNo",
                sortIso = iso
            )
        }

    val contraRows = uiState.contraVouchers
        .filter { !it.isDeleted && it.amount > 0.0 }
        .map { c ->
            val docNo = c.voucherNo.ifBlank { "CNT-${c.id}" }
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(c.isoDate)
            DayBookRow(
                id = 3_000_000L + c.id,
                badgeType = "CONTRA",
                docNumber = docNo,
                dateLabel = c.isoDate,
                partyName = "${c.fromAccount} → ${c.toAccount}",
                partyGroup = "Contra",
                debitAmount = c.amount,
                creditAmount = c.amount,
                modeAndRef = "CONTRA • $docNo",
                sortIso = iso
            )
        }

    val journalRows = uiState.manualJournals
        .filter { !it.isDeleted && (it.totalDebit > 0.0 || it.totalCredit > 0.0) }
        .map { j ->
            val docNo = j.voucherNo.ifBlank { "JV-${j.id}" }
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(j.isoDate)
            DayBookRow(
                id = 4_000_000L + j.id,
                badgeType = "JOURNAL",
                docNumber = docNo,
                dateLabel = j.isoDate,
                partyName = j.narration.ifBlank { "Manual Journal Entry" },
                partyGroup = "Journal",
                debitAmount = j.totalDebit,
                creditAmount = j.totalCredit,
                modeAndRef = "JOURNAL • $docNo",
                sortIso = iso
            )
        }

    return (voucherRows + expenseRows + incomeRows + contraRows + journalRows)
        .filter { row ->
            matchesPeriod(row.sortIso.ifBlank { row.dateLabel }, filter) &&
                (filter.txType == "All Types" || row.badgeType.equals(filter.txType, true)) &&
                (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.partyGroup.equals(filter.partyGroup, true)) &&
                (filter.partyName == "All Parties" || row.partyName.equals(filter.partyName, true)) &&
                (filter.paymentMode == "All Modes" || row.modeAndRef.contains(filter.paymentMode, true)) &&
                (q.isEmpty() ||
                    row.docNumber.lowercase(Locale.getDefault()).contains(q) ||
                    row.partyName.lowercase(Locale.getDefault()).contains(q) ||
                    row.badgeType.lowercase(Locale.getDefault()).contains(q))
        }
        .sortedWith(compareByDescending<DayBookRow> { it.sortIso }.thenByDescending { it.id })
}

internal fun buildDayBookExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computeDayBookRows(uiState, filter)
    val totalDr = rows.sumOf { it.debitAmount }
    val totalCr = rows.sumOf { it.creditAmount }
    val netFlow = totalCr - totalDr
    val activeParties = rows.map { it.partyName.lowercase(Locale.getDefault()) }.distinct().size
    return ReportExportPayload(
        title = "Day Book (All Transactions)",
        subtitle = "Chronological Double-Entry Register",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Total Debit (Dr)" to formatInrExact(totalDr),
            "Total Credit (Cr)" to formatInrExact(totalCr),
            "Net Flow" to formatInrExact(netFlow, showSign = true),
            "Active Parties" to "$activeParties"
        ),
        headers = listOf("Type", "Ref #", "Date", "Party", "Debit (Dr)", "Credit (Cr)", "Mode"),
        rows = rows.map {
            listOf(
                it.badgeType,
                it.docNumber,
                it.dateLabel,
                it.partyName,
                if (it.debitAmount > 0.0) formatInrExact(it.debitAmount) else "—",
                if (it.creditAmount > 0.0) formatInrExact(it.creditAmount) else "—",
                it.modeAndRef
            )
        },
        footerNote = "${rows.size} Entries across $activeParties Parties • BuildX GST Day Book"
    )
}

@Composable
internal fun DayBookReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val rows = remember(
        uiState.vouchers,
        uiState.parties,
        uiState.expenses,
        uiState.incomes,
        uiState.contraVouchers,
        uiState.manualJournals,
        filter
    ) {
        computeDayBookRows(uiState, filter)
    }
    val totalDr = rows.sumOf { it.debitAmount }
    val totalCr = rows.sumOf { it.creditAmount }
    val netFlow = totalCr - totalDr
    val activeParties = rows.map { it.partyName.lowercase(Locale.getDefault()) }.distinct().size

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReportSummarySectionCard(
            title = "Grand Total Summary",
            trailingBadge = "${rows.size} Entries • $activeParties Parties",
            trailingBadgeBg = TxSkyBg,
            trailingBadgeText = TxSkyDark
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportKpiCell(
                    label = "Total Debit (Dr)",
                    value = formatInrCompactMetric(totalDr),
                    modifier = Modifier.weight(1f),
                    bgColor = TxRoseBg,
                    borderColor = TxRoseBorder,
                    labelColor = TxRoseDark,
                    valueColor = TxRoseDark
                )
                ReportKpiCell(
                    label = "Total Credit (Cr)",
                    value = formatInrCompactMetric(totalCr),
                    modifier = Modifier.weight(1f),
                    bgColor = TxEmeraldBg,
                    borderColor = TxEmeraldBorder,
                    labelColor = TxEmeraldDark,
                    valueColor = TxEmeraldDark
                )
                ReportKpiCell(
                    label = "Net Flow",
                    value = formatInrCompactMetric(netFlow),
                    modifier = Modifier.weight(1f),
                    bgColor = if (netFlow >= 0) TxSkyBg else TxAmberBg,
                    borderColor = if (netFlow >= 0) TxSkyBorder else TxAmberBorder,
                    labelColor = if (netFlow >= 0) TxSkyDark else TxAmberDark,
                    valueColor = if (netFlow >= 0) TxSkyDark else TxAmberDark
                )
                ReportKpiCell(
                    label = "Active Parties",
                    value = "$activeParties",
                    modifier = Modifier.weight(1f),
                    bgColor = TxSurfaceSoft,
                    borderColor = TxBorder,
                    valueColor = TxInk
                )
            }
        }

        ReportRegisterSectionTitle(
            title = "Detailed Transaction Register",
            rightCaption = "${rows.size} Vouchers"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No day book entries found",
                subtitle = "Adjust transaction type or search filters to view vouchers."
            )
        } else {
            rows.forEach { row ->
                val (badgeBg, badgeFg, badgeBorder) = when (row.badgeType) {
                    "PURCHASE" -> Triple(TxSkySoft, TxSkyDark, TxSkyBorder)
                    "SALE" -> Triple(TxEmeraldSoft, TxEmeraldDark, TxEmeraldBorder)
                    "PAYMENT-OUT" -> Triple(TxAmberSoft, TxAmberDark, TxAmberBorder)
                    else -> Triple(TxTealSoft, TxTealDark, TxTealBorder)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReportPillTag(
                                    text = row.badgeType,
                                    bgColor = badgeBg,
                                    textColor = badgeFg,
                                    borderColor = badgeBorder
                                )
                                Text(
                                    text = row.docNumber,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInkSub
                                )
                            }
                            Text(
                                text = row.dateLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TxMuted
                            )
                        }

                        Text(
                            text = row.partyName,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricBox(
                                label = "Debit (₹)",
                                value = if (row.debitAmount > 0.0) formatInrWhole(row.debitAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (row.debitAmount > 0.0) TxRoseDark else TxMutedLight,
                                bgColor = if (row.debitAmount > 0.0) TxRoseBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Credit (₹)",
                                value = if (row.creditAmount > 0.0) formatInrWhole(row.creditAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (row.creditAmount > 0.0) TxEmeraldDark else TxMutedLight,
                                bgColor = if (row.creditAmount > 0.0) TxEmeraldBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Mode / Ref",
                                value = row.modeAndRef.substringBefore(" •"),
                                modifier = Modifier.weight(1f),
                                valueColor = TxInkSub,
                                bgColor = TxSurfaceSoft
                            )
                        }
                    }
                }
            }
            ReportEndFooter("Showing all ${rows.size} chronological entries • BuildX GST Day Book")
        }
    }
}
