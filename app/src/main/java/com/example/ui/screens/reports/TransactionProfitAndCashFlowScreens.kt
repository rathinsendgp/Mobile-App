package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// 1. PROFIT AND LOSS REPORT
// ============================================================================

internal data class PnlMetrics(
    val grossSales: Double,
    val salesReturn: Double,
    val netSales: Double,
    val grossPurchases: Double,
    val purchaseReturn: Double,
    val netPurchases: Double,
    val freightAndHandling: Double,
    val directOperatingCosts: Double,
    val totalDirectExpenses: Double,
    val outputGst: Double,
    val inputGst: Double,
    val netGstLiability: Double,
    val openingStock: Double,
    val closingStock: Double,
    val netStockImpact: Double,
    val grossProfit: Double,
    val netProfit: Double,
    val profitMarginPct: Double,
    val otherIncome: Double = 0.0,
    val valuationMethodUsed: String = "FIFO"
)

private fun rememberValuationMethod(
    @Suppress("UNUSED_PARAMETER") settings: com.example.data.FirmSettingsEntity,
    @Suppress("UNUSED_PARAMETER") fallback: String
): String = "FIFO"

internal fun computePnlMetrics(uiState: BuildXUiState, filter: ReportFilterState): PnlMetrics {
    val scopedVouchers = uiState.vouchers.filter {
        isValidReportVoucher(it) && matchesPeriod(it.isoDate.ifBlank { it.dateLabel }, filter)
    }

    val saleVouchers = scopedVouchers.filter { it.voucherType == VoucherType.SALE }
    val creditNotes = scopedVouchers.filter { it.voucherType == VoucherType.CREDIT_NOTE }
    val purchaseVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PURCHASE }
    val debitNotes = scopedVouchers.filter { it.voucherType == VoucherType.DEBIT_NOTE }
    val payInVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PAY_IN }
    val payOutVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PAY_OUT }

    fun voucherGst(v: com.example.data.VoucherEntity): Double {
        val storedGst = v.cgst + v.sgst + v.igst + v.cessAmount
        if (storedGst > 0.0) return storedGst
        val rate = v.gstPercent.coerceAtLeast(0)
        return if (rate > 0) v.amount - (v.amount / (1.0 + rate / 100.0)) else 0.0
    }

    fun voucherTaxable(v: com.example.data.VoucherEntity): Double {
        if (v.taxableValue > 0.0) return v.taxableValue
        return (v.amount - voucherGst(v)).coerceAtLeast(0.0)
    }

    // REG-001: Strictly use taxable values (excluding GST) matching Windows P&L Dim 1-6!
    val grossSales = roundReportMoney(saleVouchers.sumOf { voucherTaxable(it) })
    val salesReturn = roundReportMoney(creditNotes.sumOf { voucherTaxable(it) })
    val netSales = roundReportMoney(grossSales - salesReturn)

    val grossPurchases = roundReportMoney(purchaseVouchers.sumOf { voucherTaxable(it) })
    val purchaseReturn = roundReportMoney(debitNotes.sumOf { voucherTaxable(it) })
    val netPurchases = roundReportMoney(grossPurchases - purchaseReturn)

    val dedicatedExpenses = uiState.expenses.filter { !it.isDeleted && matchesPeriod(it.isoDate, filter) }
    val dedicatedIncomes = uiState.incomes.filter { !it.isDeleted && matchesPeriod(it.isoDate, filter) }

    val outputGst = roundReportMoney((saleVouchers.sumOf { voucherGst(it) } - creditNotes.sumOf { voucherGst(it) } + dedicatedIncomes.sumOf { it.gstAmount }).coerceAtLeast(0.0))
    val inputGst = roundReportMoney((purchaseVouchers.sumOf { voucherGst(it) } - debitNotes.sumOf { voucherGst(it) } + dedicatedExpenses.sumOf { it.gstAmount }).coerceAtLeast(0.0))
    val netGstLiability = roundReportMoney(outputGst - inputGst)

    // Real stock valuation from active Room StockItemEntity (zero synthetic multipliers!)
    val activeStockItems = uiState.stockItems.filter { !it.isDeleted }
    val openingStock = roundReportMoney(
        activeStockItems
            .filter { it.trackInventory && !it.isService }
            .sumOf { item ->
                val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else 0.0
                item.openingStock.coerceAtLeast(0.0) * unitCost
            }
    )
    val syncedValuationMethod = rememberValuationMethod(uiState.activeFirmSettings, filter.valuationMethod)
    val closingStock = roundReportMoney(
        if (uiState.stockMovements.isNotEmpty()) {
            com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(
                items = activeStockItems,
                movements = uiState.stockMovements,
                method = syncedValuationMethod
            ).totalClosingValue
        } else {
            activeStockItems
                .filter { it.trackInventory && !it.isService }
                .sumOf { item ->
                    val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else 0.0
                    item.stockQuantity.coerceAtLeast(0.0) * unitCost
                }
        }
    )
    val netStockImpact = roundReportMoney(closingStock - openingStock)

    // Real freight/charges + dedicated Expenses + legacy [EXPENSE] Payment-Out + Other Income
    val freightAndHandling = roundReportMoney(purchaseVouchers.sumOf { it.additionalCharges }.coerceAtLeast(0.0))
    val legacyExpenses = payOutVouchers
        .filter { it.note.startsWith("[EXPENSE]", ignoreCase = true) || it.partyName.startsWith("EXPENSE:", ignoreCase = true) }
        .sumOf { it.amount }
    val dedicatedExpenseTaxable = dedicatedExpenses.sumOf { (it.amount - it.gstAmount).coerceAtLeast(0.0) }
    val dedicatedIncomeTaxable = roundReportMoney(dedicatedIncomes.sumOf { (it.amount - it.gstAmount).coerceAtLeast(0.0) })
    val discountAllowed = payInVouchers.sumOf { it.discountAmount } + saleVouchers.sumOf { it.loyaltyDiscount }
    val discountReceived = payOutVouchers.sumOf { it.discountAmount }
    val directOperatingCosts = roundReportMoney((dedicatedExpenseTaxable + legacyExpenses + discountAllowed - discountReceived).coerceAtLeast(0.0))
    val totalDirectExpenses = roundReportMoney(freightAndHandling + directOperatingCosts)

    val grossProfit = roundReportMoney(netSales - netPurchases + netStockImpact)
    val netProfit = roundReportMoney(grossProfit + dedicatedIncomeTaxable - freightAndHandling - directOperatingCosts)
    val marginPct = if (netSales > 0.01) (netProfit / netSales) * 100.0 else 0.0

    return PnlMetrics(
        grossSales = grossSales,
        salesReturn = salesReturn,
        netSales = netSales,
        grossPurchases = grossPurchases,
        purchaseReturn = purchaseReturn,
        netPurchases = netPurchases,
        freightAndHandling = freightAndHandling,
        directOperatingCosts = directOperatingCosts,
        totalDirectExpenses = totalDirectExpenses,
        outputGst = outputGst,
        inputGst = inputGst,
        netGstLiability = netGstLiability,
        openingStock = openingStock,
        closingStock = closingStock,
        netStockImpact = netStockImpact,
        grossProfit = grossProfit,
        netProfit = netProfit,
        profitMarginPct = if (marginPct.isFinite()) marginPct else 0.0,
        otherIncome = dedicatedIncomeTaxable,
        valuationMethodUsed = syncedValuationMethod
    )
}

internal fun buildProfitAndLossExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val m = computePnlMetrics(uiState, filter)
    val fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings)
    return ReportExportPayload(
        title = "Profit & Loss Statement",
        subtitle = "Accounting Summary (${m.valuationMethodUsed})",
        companyName = uiState.activeCompany.name,
        fyLabel = fyLabel,
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Total Profit" to formatInrExact(m.netProfit.coerceAtLeast(0.0)),
            "Total Loss" to formatInrExact(abs(m.netProfit.coerceAtMost(0.0))),
            "Net Result" to formatInrExact(m.netProfit, showSign = true),
            "P/L Ratio" to String.format(Locale.US, "%.1f%%", m.profitMarginPct)
        ),
        headers = listOf("Section", "Particulars", "Sign", "Amount (INR)"),
        rows = listOf(
            listOf("01 SALES", "Gross Sales Revenue", "+", formatInrExact(m.grossSales)),
            listOf("01 SALES", "Less: Credit Notes / Returns", "-", formatInrExact(m.salesReturn)),
            listOf("01 SALES", "Net Sales Revenue", "=", formatInrExact(m.netSales)),
            listOf("02 PURCHASE", "Gross Purchase Bills", "-", formatInrExact(m.grossPurchases)),
            listOf("02 PURCHASE", "Less: Debit Notes / Returns", "+", formatInrExact(m.purchaseReturn)),
            listOf("02 PURCHASE", "Net Purchases", "=", formatInrExact(m.netPurchases)),
            listOf("03 DIRECT EXP", "Freight & Handling", "-", formatInrExact(m.freightAndHandling)),
            listOf("03 DIRECT EXP", "Direct Operating Expenses", "-", formatInrExact(m.directOperatingCosts)),
            listOf("04 TAX (GST)", "Output GST on Sales", "+", formatInrExact(m.outputGst)),
            listOf("04 TAX (GST)", "Input GST Credit (ITC)", "-", formatInrExact(m.inputGst)),
            listOf("05 STOCK", "Opening Stock", "-", formatInrExact(m.openingStock)),
            listOf("05 STOCK", "Closing Stock (${m.valuationMethodUsed})", "+", formatInrExact(m.closingStock)),
            listOf("06 OTHER INC", "Other Income (Net of GST)", "+", formatInrExact(m.otherIncome)),
            listOf("RESULT", "GROSS PROFIT", "=", formatInrExact(m.grossProfit)),
            listOf("RESULT", "NET PROFIT / (LOSS)", "=", formatInrExact(m.netProfit))
        ),
        footerNote = "Compiled per Indian Accounting Standards (AS-2 Inventory ${m.valuationMethodUsed}) • BuildX GST"
    )
}

@Composable
internal fun ProfitAndLossReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val m = remember(
        uiState.vouchers,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.expenses,
        uiState.incomes,
        uiState.activeFirmSettings,
        filter
    ) {
        computePnlMetrics(uiState, filter)
    }
    val fyLabel = remember(uiState.activeFirmSettings) { resolveActiveFyLabel(uiState.activeFirmSettings) }
    val totalProfitDisplay = m.netProfit.coerceAtLeast(0.0)
    val totalLossDisplay = abs(m.netProfit.coerceAtMost(0.0))
    val isSurplus = m.netProfit >= 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4-col Financial Outcome Summary
        ReportSummarySectionCard(
            title = "Financial Outcome Summary",
            trailingBadge = m.valuationMethodUsed,
            trailingBadgeBg = TxSkyBg,
            trailingBadgeText = TxSkyDark
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportKpiCell(
                    label = "Total Profit",
                    value = formatInrCompactMetric(totalProfitDisplay),
                    sublabel = "Surplus ↗",
                    modifier = Modifier.weight(1f),
                    bgColor = TxEmeraldBg,
                    borderColor = TxEmeraldBorder,
                    labelColor = TxEmeraldDark,
                    valueColor = TxEmeraldDark,
                    sublabelColor = TxEmerald
                )
                ReportKpiCell(
                    label = "Total Loss",
                    value = formatInrCompactMetric(totalLossDisplay),
                    sublabel = "Deficit ↘",
                    modifier = Modifier.weight(1f),
                    bgColor = TxRoseBg,
                    borderColor = TxRoseBorder,
                    labelColor = TxRoseDark,
                    valueColor = TxRoseDark,
                    sublabelColor = TxRose
                )
                ReportKpiCell(
                    label = "Net Result",
                    value = formatInrCompactMetric(m.netProfit),
                    sublabel = if (isSurplus) "Profit" else "Loss",
                    modifier = Modifier.weight(1f),
                    bgColor = TxSkyBg,
                    borderColor = TxSkyBorder,
                    labelColor = TxSkyDark,
                    valueColor = if (isSurplus) TxSkyDark else TxRoseDark,
                    sublabelColor = TxSky
                )
                ReportKpiCell(
                    label = "P/L Ratio",
                    value = String.format(Locale.US, "%.1f%%", m.profitMarginPct),
                    sublabel = "Margin %",
                    modifier = Modifier.weight(1f),
                    bgColor = TxSurfaceSoft,
                    borderColor = TxBorder,
                    valueColor = TxInk,
                    sublabelColor = TxMuted
                )
            }
        }

        ReportRegisterSectionTitle(
            title = "Statement Particulars",
            rightCaption = if (m.otherIncome > 0.004) "6 Accounting Groups" else "5 Accounting Groups"
        )

        PnlAccountingGroupCard(
            sectionCode = "SECTION 01",
            sectionTitle = "SALES",
            accentBg = TxEmeraldBg,
            accentText = TxEmeraldDark,
            lines = listOf(
                PnlLine("Gross Sales Revenue", m.grossSales, isCreditPlus = true),
                PnlLine("Less: Sales Return / Credit Notes", m.salesReturn, isCreditPlus = false)
            ),
            subtotalLabel = "Net Sales Revenue",
            subtotalValue = m.netSales,
            subtotalColor = TxEmeraldDark
        )

        PnlAccountingGroupCard(
            sectionCode = "SECTION 02",
            sectionTitle = "PURCHASE",
            accentBg = TxSkyBg,
            accentText = TxSkyDark,
            lines = listOf(
                PnlLine("Gross Purchase Bills", m.grossPurchases, isCreditPlus = false),
                PnlLine("Less: Purchase Return / Debit Notes", m.purchaseReturn, isCreditPlus = true)
            ),
            subtotalLabel = "Net Purchases",
            subtotalValue = m.netPurchases,
            subtotalColor = TxSkyDark
        )

        PnlAccountingGroupCard(
            sectionCode = "SECTION 03",
            sectionTitle = "DIRECT EXPENSES",
            accentBg = TxAmberBg,
            accentText = TxAmberDark,
            lines = listOf(
                PnlLine("Freight, Handling & Packing", m.freightAndHandling, isCreditPlus = false),
                PnlLine("Direct Operating Overheads", m.directOperatingCosts, isCreditPlus = false)
            ),
            subtotalLabel = "Total Direct Expenses",
            subtotalValue = m.totalDirectExpenses,
            subtotalColor = TxAmberDark
        )

        PnlAccountingGroupCard(
            sectionCode = "SECTION 04",
            sectionTitle = "TAX EFFECTS (GST)",
            accentBg = TxIndigoBg,
            accentText = TxIndigoDark,
            lines = listOf(
                PnlLine("Output GST Collected (Sales)", m.outputGst, isCreditPlus = true),
                PnlLine("Input Tax Credit (Purchase ITC)", m.inputGst, isCreditPlus = false)
            ),
            subtotalLabel = "Net GST Position",
            subtotalValue = m.netGstLiability,
            subtotalColor = TxIndigoDark
        )

        PnlAccountingGroupCard(
            sectionCode = "SECTION 05",
            sectionTitle = "STOCK VALUATION",
            accentBg = TxTealBg,
            accentText = TxTealDark,
            lines = listOf(
                PnlLine("Opening Inventory Valuation", m.openingStock, isCreditPlus = false),
                PnlLine("Closing Stock (${m.valuationMethodUsed})", m.closingStock, isCreditPlus = true)
            ),
            subtotalLabel = "Net Stock Impact",
            subtotalValue = m.netStockImpact,
            subtotalColor = TxTealDark
        )

        if (m.otherIncome > 0.004) {
            PnlAccountingGroupCard(
                sectionCode = "SECTION 06",
                sectionTitle = "OTHER INCOME",
                accentBg = TxEmeraldBg,
                accentText = TxEmeraldDark,
                lines = listOf(
                    PnlLine("Indirect / Other Income (Net of GST)", m.otherIncome, isCreditPlus = true)
                ),
                subtotalLabel = "Total Other Income",
                subtotalValue = m.otherIncome,
                subtotalColor = TxEmeraldDark
            )
        }

        // Final Highlight Cards: GROSS PROFIT + NET PROFIT (SURPLUS)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxEmeraldBg,
            border = BorderStroke(1.2.dp, TxEmeraldBorderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "GROSS PROFIT",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TxEmeraldDark
                    )
                    Text(
                        text = "Taxable Sales − Net Purchases + Stock Impact",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxEmerald
                    )
                }
                Text(
                    text = formatInrExact(m.grossProfit, showSign = true),
                    fontFamily = InterFontFamily,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TxEmeraldDark
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSurplus) TxSkyBg else TxRoseBg,
            border = BorderStroke(1.4.dp, if (isSurplus) TxSkyBorderStrong else TxRoseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isSurplus) "NET PROFIT (SURPLUS)" else "NET LOSS (DEFICIT)",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSurplus) TxSkyDark else TxRoseDark
                    )
                    Text(
                        text = String.format(Locale.US, "Net Margin: %.2f%% • %s", m.profitMarginPct, fyLabel),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = if (isSurplus) TxSky else TxRose
                    )
                }
                Text(
                    text = formatInrExact(m.netProfit, showSign = true),
                    fontFamily = InterFontFamily,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isSurplus) TxSkyDark else TxRoseDark
                )
            }
        }

        ReportEndFooter("Provisional P&L Statement • Computed from live BuildX GST vouchers")
    }
}

private data class PnlLine(
    val label: String,
    val amount: Double,
    val isCreditPlus: Boolean
)

@Composable
private fun PnlAccountingGroupCard(
    sectionCode: String,
    sectionTitle: String,
    accentBg: Color,
    accentText: Color,
    lines: List<PnlLine>,
    subtotalLabel: String,
    subtotalValue: Double,
    subtotalColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReportPillTag(
                    text = sectionCode,
                    bgColor = accentBg,
                    textColor = accentText
                )
                Text(
                    text = sectionTitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                lines.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (line.isCreditPlus) TxEmeraldSoft else TxRoseSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (line.isCreditPlus) "+" else "−",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (line.isCreditPlus) TxEmeraldDark else TxRoseDark
                                )
                            }
                            Text(
                                text = line.label,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxInkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatInrExact(line.amount),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TxInk
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TxSurfaceSoft)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subtotalLabel,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = formatInrExact(subtotalValue),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = subtotalColor
                )
            }
        }
    }
}

// ============================================================================
// 2. BILL WISE PROFIT REPORT
// ============================================================================

internal data class BillWiseProfitRow(
    val docNumber: String,
    val dateLabel: String,
    val status: String,
    val mode: String,
    val partyName: String,
    val partyGstin: String,
    val partyGroup: String,
    val invoiceValue: Double,
    val taxableSales: Double,
    val costOfGoods: Double,
    val profitAmount: Double,
    val marginPercent: Double
)

internal fun computeBillWiseProfitRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<BillWiseProfitRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val activeStockItems = uiState.stockItems.filter { !it.isDeleted }
    val stockById = activeStockItems.associateBy { it.id }
    val stockByName = activeStockItems.associateBy { it.name.trim().lowercase(Locale.US) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val movementsByItem = uiState.stockMovements.filter { !it.isDeleted }.groupBy { it.itemId }

    return uiState.vouchers
        .filter {
            it.voucherType == VoucherType.SALE &&
                isValidReportVoucher(it) &&
                matchesPeriod(it.isoDate.ifBlank { it.dateLabel }, filter)
        }
        .map { v ->
            val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
            val sign = if (isReturn) -1.0 else 1.0
            val party = matchPartyForVoucher(v, activeParties)
            val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: v.partyGstin.ifBlank { "URP / Unregistered" }
            val group = party?.partyGroup ?: "General"
            val mode = extractPaymentMode(v.paymentMode.ifBlank { v.note }, v.status)
            val status = resolveVoucherStatus(v)
            val rate = v.gstPercent.coerceAtLeast(0)
            val rawTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            val billLines = linesByVoucher[v.id].orEmpty()
            val rawCogs = billLines.sumOf { line ->
                val item = stockById[line.itemId] ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
                com.example.domain.WindowsStockValuationEngine.calculateFifoCogs(
                    item = item,
                    soldQty = line.qty,
                    movementsForItem = item?.let { movementsByItem[it.id].orEmpty() }.orEmpty(),
                    voucherIdToExclude = v.id
                )
            }
            val invoiceVal = roundReportMoney(sign * v.amount)
            val taxable = roundReportMoney(sign * rawTaxable)
            val cogs = roundReportMoney(sign * rawCogs)
            val profit = roundReportMoney(taxable - cogs)
            val margin = if (abs(taxable) > 0.01) (profit / abs(taxable)) * 100.0 else 0.0
            BillWiseProfitRow(
                docNumber = (v.officialDocNo ?: v.voucherNumber).ifBlank { if (isReturn) "CN-${v.id}" else "INV-${v.id}" },
                dateLabel = v.dateLabel,
                status = status,
                mode = mode,
                partyName = v.partyName,
                partyGstin = gstin,
                partyGroup = group,
                invoiceValue = invoiceVal,
                taxableSales = taxable,
                costOfGoods = cogs,
                profitAmount = profit,
                marginPercent = if (margin.isFinite()) margin else 0.0
            )
        }
        .filter { row ->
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

internal fun buildBillWiseProfitExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computeBillWiseProfitRows(uiState, filter)
    val taxableTotal = roundReportMoney(rows.sumOf { it.taxableSales })
    val cogsTotal = roundReportMoney(rows.sumOf { it.costOfGoods })
    val netProfit = roundReportMoney(rows.sumOf { it.profitAmount })
    val avgMargin = if (abs(taxableTotal) > 0.01) (netProfit / abs(taxableTotal)) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Bill Wise Profit Report",
        subtitle = "Invoice-Level Margin & COGS Analysis",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Total Bills" to "${rows.size}",
            "Taxable Sales" to formatInrExact(taxableTotal),
            "Total COGS" to formatInrExact(cogsTotal),
            "Net Profit" to formatInrExact(netProfit),
            "Avg Margin" to String.format(Locale.US, "%.1f%%", avgMargin)
        ),
        headers = listOf("Invoice #", "Date", "Party", "Taxable", "COGS", "Profit", "Margin %"),
        rows = rows.map {
            listOf(
                it.docNumber,
                it.dateLabel,
                it.partyName,
                formatInrExact(it.taxableSales),
                formatInrExact(it.costOfGoods),
                formatInrExact(it.profitAmount),
                String.format(Locale.US, "%.1f%%", it.marginPercent)
            )
        },
        footerNote = "${rows.size} Bills Analyzed • BuildX GST Margin Engine"
    )
}

@Composable
internal fun BillWiseProfitReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val rows = remember(
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.parties,
        uiState.activeFirmSettings,
        filter
    ) {
        computeBillWiseProfitRows(uiState, filter)
    }
    val totalBills = rows.size
    val profitableBills = rows.count { it.profitAmount > 0.0 }
    val taxableSales = rows.sumOf { it.taxableSales }
    val totalCogs = rows.sumOf { it.costOfGoods }
    val invoiceValue = rows.sumOf { it.invoiceValue }
    val maxProfit = rows.maxOfOrNull { it.profitAmount } ?: 0.0
    val netProfit = rows.sumOf { it.profitAmount }
    val avgMargin = if (taxableSales > 0.01) (netProfit / taxableSales) * 100.0 else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4-col x 2-row Profit & Margin Summary
        ReportSummarySectionCard(
            title = "Profit & Margin Summary",
            trailingBadge = "$totalBills Bills Analyzed",
            trailingBadgeBg = TxEmeraldBg,
            trailingBadgeText = TxEmeraldDark
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell("Total Bills", "$totalBills", Modifier.weight(1f))
                    ReportKpiCell(
                        "Profitable",
                        "$profitableBills",
                        Modifier.weight(1f),
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder,
                        labelColor = TxEmeraldDark,
                        valueColor = TxEmeraldDark
                    )
                    ReportKpiCell("Taxable Sales", formatInrCompactMetric(taxableSales), Modifier.weight(1f))
                    ReportKpiCell("Total COGS", formatInrCompactMetric(totalCogs), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell("Invoice Value", formatInrCompactMetric(invoiceValue), Modifier.weight(1f))
                    ReportKpiCell("Max Profit", formatInrCompactMetric(maxProfit), Modifier.weight(1f))
                    ReportKpiCell(
                        "Net Profit",
                        formatInrCompactMetric(netProfit),
                        Modifier.weight(1f),
                        bgColor = TxSkyBg,
                        borderColor = TxSkyBorder,
                        labelColor = TxSkyDark,
                        valueColor = TxSkyDark
                    )
                    ReportKpiCell(
                        "Avg Margin",
                        String.format(Locale.US, "%.1f%%", avgMargin),
                        Modifier.weight(1f),
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder,
                        labelColor = TxEmeraldDark,
                        valueColor = TxEmeraldDark
                    )
                }
            }
        }

        ReportRegisterSectionTitle(
            title = "Detailed Bill Register",
            rightCaption = "${rows.size} Tax Invoices"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No bills match current filters",
                subtitle = "Reset filters or record a sale invoice to analyze bill-wise margin."
            )
        } else {
            rows.forEach { row ->
                val isPositive = row.profitAmount >= 0.0
                val (statusBg, statusFg) = when (row.status) {
                    "Paid" -> TxEmeraldSoft to TxEmeraldDark
                    "Partial" -> TxAmberSoft to TxAmberDark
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
                                color = TxMuted
                            )
                        }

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
                                text = "GSTIN: ${row.partyGstin} • Inv Val ${formatInrWhole(row.invoiceValue)}",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ReportMetricBox("Taxable Sales", formatInrWhole(row.taxableSales), Modifier.weight(1f))
                            ReportMetricBox("Cost of Goods", formatInrWhole(row.costOfGoods), Modifier.weight(1f))
                            ReportMetricBox(
                                label = "Profit (₹)",
                                value = formatInrWhole(row.profitAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = if (isPositive) TxEmeraldDark else TxRoseDark,
                                bgColor = if (isPositive) TxEmeraldBg else TxRoseBg
                            )
                            ReportMetricBox(
                                label = "Margin %",
                                value = String.format(Locale.US, "%.1f%%", row.marginPercent),
                                modifier = Modifier.weight(1f),
                                valueColor = if (isPositive) TxSkyDark else TxRoseDark,
                                bgColor = if (isPositive) TxSkyBg else TxRoseBg
                            )
                        }
                    }
                }
            }
            ReportEndFooter("Analyzed ${rows.size} invoice(s) • COGS calculated net of GST")
        }
    }
}

// ============================================================================
// 3. CASH FLOW REPORT
// ============================================================================

internal data class CashFlowEntry(
    val docNumber: String,
    val dateLabel: String,
    val isInflow: Boolean,
    val mode: String,
    val isBank: Boolean,
    val partyName: String,
    val partyGroup: String,
    val description: String,
    val inflowAmount: Double,
    val outflowAmount: Double,
    val runningBalance: Double,
    val sortIso: String = "",
    val sortId: Long = 0L
)

internal data class CashFlowSummary(
    val openingBalance: Double,
    val cashIn: Double,
    val bankIn: Double,
    val totalIn: Double,
    val cashOut: Double,
    val bankOut: Double,
    val totalOut: Double,
    val closingBalance: Double,
    val entries: List<CashFlowEntry>
)

internal fun computeCashFlowSummary(
    uiState: BuildXUiState,
    filter: ReportFilterState
): CashFlowSummary {
    val bankOpeningBalance = if (uiState.bankAccounts.isNotEmpty()) {
        uiState.bankAccounts.filter { !it.isDeleted && it.isActive }.sumOf { it.openingBalance }
    } else {
        uiState.activeCompany.bankAccounts.sumOf { it.openingBalance }
    }
    var cashOpeningBalance = 0.0
    var cashAsOfIso = ""
    if (uiState.activeFirmSettings.extraSettingsJson.trim().startsWith("{")) {
        try {
            val extra = org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson)
            val cashObj = extra.optJSONObject("cashAccountSettings")
            val acctObj = extra.optJSONObject("accountingSettings")
            cashOpeningBalance = when {
                cashObj != null -> cashObj.optDouble("openingBalance", 0.0)
                acctObj != null -> acctObj.optDouble("cashOpeningBalance", 0.0)
                else -> 0.0
            }.let { if (it.isFinite()) it else 0.0 }
            val rawCashDate = when {
                cashObj != null -> cashObj.optString("asOfDate", "")
                acctObj != null -> acctObj.optString("cashOpeningAsOfDate", "")
                else -> ""
            }.trim()
            if (rawCashDate.isNotBlank()) {
                cashAsOfIso = com.example.domain.DateAndSeriesUtils.toIsoDate(rawCashDate)
            }
        } catch (_: Exception) {
        }
    }
    val baseOpeningBalance = roundReportMoney(bankOpeningBalance + cashOpeningBalance)
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())

    val voucherEvents = uiState.vouchers.filter { isValidReportVoucher(it) }.mapNotNull { v ->
        val party = matchPartyForVoucher(v, activeParties)
        val group = party?.partyGroup ?: "General"
        val mode = extractPaymentMode(v.paymentMode.ifBlank { v.note }, v.status)
        val bank = isBankMode(mode)
        when (v.voucherType) {
            VoucherType.PAY_IN -> Triple(true, v.amount, "Payment received from ${v.partyName}")
            VoucherType.PAY_OUT -> Triple(false, v.amount, "Payment released to ${v.partyName}")
            VoucherType.SALE -> {
                // Use immediate invoice paidAmount (NOT amount - remainingBalance) so subsequent linked PAY_IN vouchers are never double-counted
                val paidNow = v.paidAmount.coerceAtLeast(0.0)
                if (paidNow > 0.01) Triple(true, paidNow, "Sale invoice receipt (${v.voucherNumber})") else null
            }
            VoucherType.PURCHASE -> {
                // Use immediate bill paidAmount (NOT amount - remainingBalance) so subsequent linked PAY_OUT vouchers are never double-counted
                val paidNow = v.paidAmount.coerceAtLeast(0.0)
                if (paidNow > 0.01) Triple(false, paidNow, "Purchase bill settlement (${v.voucherNumber})") else null
            }
            else -> null
        }?.let { (isIn, amt, desc) ->
            val ref = v.voucherNumber.ifBlank { if (isIn) "REC-${v.id}" else "PMT-${v.id}" }
            val iso = v.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.toIsoDate(v.dateLabel) }
            CashFlowEntry(
                docNumber = ref,
                dateLabel = v.dateLabel,
                isInflow = isIn,
                mode = if (bank) "Bank / UPI" else "Cash",
                isBank = bank,
                partyName = v.partyName,
                partyGroup = group,
                description = v.note.takeIf { it.isNotBlank() } ?: desc,
                inflowAmount = if (isIn) amt else 0.0,
                outflowAmount = if (!isIn) amt else 0.0,
                runningBalance = 0.0,
                sortIso = iso,
                sortId = v.id
            )
        }
    }
    val dedicatedExpenseEvents = uiState.expenses.filter { !it.isDeleted && it.amount > 0.004 }.map { e ->
        val bank = isBankMode(e.paymentMode)
        val iso = e.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        CashFlowEntry(
            docNumber = e.voucherNo.ifBlank { "EXP-${e.id}" },
            dateLabel = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso),
            isInflow = false,
            mode = if (bank) "Bank / UPI" else "Cash",
            isBank = bank,
            partyName = e.partyName.ifBlank { e.category },
            partyGroup = "Expense",
            description = e.notes.ifBlank { "Expense • ${e.category}" },
            inflowAmount = 0.0,
            outflowAmount = e.amount,
            runningBalance = 0.0,
            sortIso = iso,
            sortId = 1_000_000L + e.id
        )
    }
    val dedicatedIncomeEvents = uiState.incomes.filter { !it.isDeleted && it.amount > 0.004 }.map { inc ->
        val bank = isBankMode(inc.paymentMode)
        val iso = inc.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        CashFlowEntry(
            docNumber = inc.voucherNo.ifBlank { "INC-${inc.id}" },
            dateLabel = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso),
            isInflow = true,
            mode = if (bank) "Bank / UPI" else "Cash",
            isBank = bank,
            partyName = inc.partyName.ifBlank { inc.category },
            partyGroup = "Income",
            description = inc.notes.ifBlank { "Other Income • ${inc.category}" },
            inflowAmount = inc.amount,
            outflowAmount = 0.0,
            runningBalance = 0.0,
            sortIso = iso,
            sortId = 2_000_000L + inc.id
        )
    }
    val contraEvents = uiState.contraVouchers.filter { !it.isDeleted && it.amount > 0.004 }.flatMap { c ->
        val fromBank = isBankMode(c.fromAccount)
        val toBank = isBankMode(c.toAccount)
        val iso = c.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        val dl = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso)
        val doc = c.voucherNo.ifBlank { "CTR-${c.id}" }
        listOf(
            CashFlowEntry(doc, dl, false, if (fromBank) "Bank / UPI" else "Cash", fromBank, c.fromAccount, "Contra", c.narration.ifBlank { "Contra out -> ${c.toAccount}" }, 0.0, c.amount, 0.0, iso, 3_000_000L + c.id * 2),
            CashFlowEntry(doc, dl, true, if (toBank) "Bank / UPI" else "Cash", toBank, c.toAccount, "Contra", c.narration.ifBlank { "Contra in <- ${c.fromAccount}" }, c.amount, 0.0, 0.0, iso, 3_000_000L + c.id * 2 + 1)
        )
    }

    val scopedAllDates = (voucherEvents + dedicatedExpenseEvents + dedicatedIncomeEvents + contraEvents)
        .filter { e ->
            (!(!e.isBank && cashAsOfIso.isNotBlank() && e.sortIso.isNotBlank() && e.sortIso < cashAsOfIso)) &&
                (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || e.partyGroup.equals(filter.partyGroup, true)) &&
                (filter.partyName == "All Parties" || e.partyName.equals(filter.partyName, true)) &&
                (filter.paymentMode == "All Modes" || e.mode.equals(filter.paymentMode, true))
        }
        .sortedWith(compareBy<CashFlowEntry>({ it.sortIso }, { it.sortId }))

    val prePeriodDelta = scopedAllDates
        .filter { isBeforePeriodStart(it.sortIso, filter.periodPreset, filter.customStartIso, filter.customEndIso) }
        .sumOf { it.inflowAmount - it.outflowAmount }
    val openingBalance = roundReportMoney(baseOpeningBalance + prePeriodDelta)

    val inPeriodEvents = scopedAllDates.filter { matchesPeriod(it.sortIso, filter) }

    var running = openingBalance
    val withRunningChrono = inPeriodEvents.map { e ->
        running = roundReportMoney(running + e.inflowAmount - e.outflowAmount)
        e.copy(runningBalance = running)
    }

    // Period cash/bank KPIs remain invariant across view-only flowType / search filters
    val cashIn = roundReportMoney(withRunningChrono.filter { !it.isBank }.sumOf { it.inflowAmount })
    val bankIn = roundReportMoney(withRunningChrono.filter { it.isBank }.sumOf { it.inflowAmount })
    val cashOut = roundReportMoney(withRunningChrono.filter { !it.isBank }.sumOf { it.outflowAmount })
    val bankOut = roundReportMoney(withRunningChrono.filter { it.isBank }.sumOf { it.outflowAmount })
    val totalIn = roundReportMoney(cashIn + bankIn)
    val totalOut = roundReportMoney(cashOut + bankOut)
    val closing = roundReportMoney(openingBalance + totalIn - totalOut)

    val visibleEntries = withRunningChrono.reversed().filter { e ->
        (filter.flowType == "All Flows" ||
            (filter.flowType == "Inflow Only" && e.isInflow) ||
            (filter.flowType == "Outflow Only" && !e.isInflow)) &&
            (q.isEmpty() ||
                e.docNumber.lowercase(Locale.getDefault()).contains(q) ||
                e.partyName.lowercase(Locale.getDefault()).contains(q) ||
                e.description.lowercase(Locale.getDefault()).contains(q))
    }

    return CashFlowSummary(
        openingBalance = openingBalance,
        cashIn = cashIn,
        bankIn = bankIn,
        totalIn = totalIn,
        cashOut = cashOut,
        bankOut = bankOut,
        totalOut = totalOut,
        closingBalance = closing,
        entries = visibleEntries
    )
}

internal fun buildCashFlowExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val cf = computeCashFlowSummary(uiState, filter)
    return ReportExportPayload(
        title = "Cash Flow Report",
        subtitle = "Cash & Bank Liquidity Movement",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Opening Balance" to formatInrExact(cf.openingBalance),
            "Total Inflow (+)" to formatInrExact(cf.totalIn),
            "Total Outflow (-)" to formatInrExact(cf.totalOut),
            "Closing Balance" to formatInrExact(cf.closingBalance)
        ),
        headers = listOf("Voucher #", "Date", "Flow", "Mode", "Party", "Inflow", "Outflow", "Running Bal"),
        rows = cf.entries.map {
            listOf(
                it.docNumber,
                it.dateLabel,
                if (it.isInflow) "INFLOW" else "OUTFLOW",
                it.mode,
                it.partyName,
                if (it.inflowAmount > 0.0) formatInrExact(it.inflowAmount) else "—",
                if (it.outflowAmount > 0.0) formatInrExact(it.outflowAmount) else "—",
                formatInrExact(it.runningBalance)
            )
        },
        footerNote = "Opening ${formatInrExact(cf.openingBalance)} → Closing ${formatInrExact(cf.closingBalance)} • BuildX GST"
    )
}

@Composable
internal fun CashFlowReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val cf = remember(
        uiState.vouchers,
        uiState.parties,
        uiState.bankAccounts,
        uiState.expenses,
        uiState.incomes,
        uiState.contraVouchers,
        uiState.activeCompany,
        filter
    ) {
        computeCashFlowSummary(uiState, filter)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4-col x 2-row Cash Flow Summary
        ReportSummarySectionCard(
            title = "Cash Flow Summary",
            trailingBadge = "${cf.entries.size} Movements",
            trailingBadgeBg = TxSkyBg,
            trailingBadgeText = TxSkyDark
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell("Opening Bal", formatInrCompactMetric(cf.openingBalance), Modifier.weight(1f))
                    ReportKpiCell("Cash In", formatInrCompactMetric(cf.cashIn), Modifier.weight(1f))
                    ReportKpiCell("Bank In", formatInrCompactMetric(cf.bankIn), Modifier.weight(1f))
                    ReportKpiCell(
                        "Total In (+)",
                        formatInrCompactMetric(cf.totalIn),
                        Modifier.weight(1f),
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder,
                        labelColor = TxEmeraldDark,
                        valueColor = TxEmeraldDark
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell("Cash Out", formatInrCompactMetric(cf.cashOut), Modifier.weight(1f))
                    ReportKpiCell("Bank Out", formatInrCompactMetric(cf.bankOut), Modifier.weight(1f))
                    ReportKpiCell(
                        "Total Out (-)",
                        formatInrCompactMetric(cf.totalOut),
                        Modifier.weight(1f),
                        bgColor = TxRoseBg,
                        borderColor = TxRoseBorder,
                        labelColor = TxRoseDark,
                        valueColor = TxRoseDark
                    )
                    ReportKpiCell(
                        "Closing Bal",
                        formatInrCompactMetric(cf.closingBalance),
                        Modifier.weight(1f),
                        bgColor = TxSkyBg,
                        borderColor = TxSkyBorder,
                        labelColor = TxSkyDark,
                        valueColor = TxSkyDark
                    )
                }
            }
        }

        ReportRegisterSectionTitle(
            title = "Detailed Cash Flow Register",
            rightCaption = "${cf.entries.size} Entries"
        )

        if (cf.entries.isEmpty()) {
            ReportEmptyCard(
                title = "No cash or bank movements found",
                subtitle = "Record Payment-In, Payment-Out, or paid invoices to track liquidity."
            )
        } else {
            cf.entries.forEach { entry ->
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
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = entry.docNumber,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk
                                )
                                ReportPillTag(
                                    text = if (entry.isInflow) "+ INFLOW" else "− OUTFLOW",
                                    bgColor = if (entry.isInflow) TxEmeraldSoft else TxRoseSoft,
                                    textColor = if (entry.isInflow) TxEmeraldDark else TxRoseDark
                                )
                                ReportPillTag(
                                    text = entry.mode,
                                    bgColor = TxSurfaceMuted,
                                    textColor = TxInkSub
                                )
                            }
                            Text(
                                text = entry.dateLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                            Text(
                                text = entry.partyName,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.description,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricBox(
                                label = "Inflow (₹)",
                                value = if (entry.inflowAmount > 0.0) formatInrWhole(entry.inflowAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (entry.inflowAmount > 0.0) TxEmeraldDark else TxMutedLight,
                                bgColor = if (entry.inflowAmount > 0.0) TxEmeraldBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Outflow (₹)",
                                value = if (entry.outflowAmount > 0.0) formatInrWhole(entry.outflowAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (entry.outflowAmount > 0.0) TxRoseDark else TxMutedLight,
                                bgColor = if (entry.outflowAmount > 0.0) TxRoseBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Running Bal (₹)",
                                value = formatInrWhole(entry.runningBalance),
                                modifier = Modifier.weight(1f),
                                valueColor = TxSkyDark,
                                bgColor = TxSkyBg
                            )
                        }
                    }
                }
            }

            // TOTAL FOR FILTERED PERIOD Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxInk,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TOTAL FOR FILTERED PERIOD",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMutedLight
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total Inflow",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMutedLight
                            )
                            Text(
                                text = formatInrExact(cf.totalIn),
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxEmeraldAccent
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total Outflow",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMutedLight
                            )
                            Text(
                                text = formatInrExact(cf.totalOut),
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFB7185)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Closing Bal",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMutedLight
                            )
                            Text(
                                text = formatInrExact(cf.closingBalance),
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
            ReportEndFooter("Cash & Bank flow reconciled with voucher settlements • BuildX GST")
        }
    }
}
