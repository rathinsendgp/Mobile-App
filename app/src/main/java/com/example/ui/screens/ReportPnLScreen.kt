package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherType
import com.example.ui.components.BuildXSectionCard
import com.example.ui.components.BuildXSectionLabel
import com.example.ui.components.BuildXSignLedgerRow
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueTileBg
import com.example.ui.theme.CardStroke
import com.example.ui.theme.EmeraldBorderStrong
import com.example.ui.theme.IndigoTileBg
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.PurpleTileBg
import com.example.ui.theme.PurpleTileTint
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyBadgeBg
import com.example.ui.theme.SkyBadgeBorder
import com.example.ui.theme.SkyBadgeText
import com.example.ui.theme.SkyBorderStrong
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.TealTileBg
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.formatInr
import java.util.Locale
import kotlin.math.abs

private data class PnlPeriodOption(
    val shortLabel: String,
    val dropdownLabel: String,
    val rangeDisplay: String,
    val presetKey: String,
    val startIso: String,
    val endIso: String
)

private fun buildPnlPeriodOptions(fyLabel: String): List<PnlPeriodOption> {
    val monthFmt = java.text.SimpleDateFormat("MMM yyyy", Locale.US)
    val shortFmt = java.text.SimpleDateFormat("MMM dd", Locale.US)
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = java.util.Calendar.getInstance()
    val curMonthLabel = monthFmt.format(cal.time)
    val curMonthStart = (cal.clone() as java.util.Calendar).apply { set(java.util.Calendar.DAY_OF_MONTH, 1) }
    val curMonthEnd = (cal.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
    }

    val prevStart = (cal.clone() as java.util.Calendar).apply {
        add(java.util.Calendar.MONTH, -1)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
    }
    val prevEnd = (prevStart.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
    }
    val prevMonthLabel = monthFmt.format(prevStart.time)

    val monthIdx = cal.get(java.util.Calendar.MONTH)
    val qStartMonth = (monthIdx / 3) * 3
    val qStart = (cal.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.MONTH, qStartMonth)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
    }
    val qEnd = (cal.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.MONTH, qStartMonth + 2)
        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
    }
    val indianQ = when (qStartMonth) {
        3 -> "Q1"
        6 -> "Q2"
        9 -> "Q3"
        else -> "Q4"
    }
    val fyStartYear = com.example.ui.screens.reports.parseFyStartYear(fyLabel)
        ?: com.example.ui.screens.reports.currentIndianFyStartYear()
    val fyEndYear = fyStartYear + 1

    return listOf(
        PnlPeriodOption(
            shortLabel = "This Month",
            dropdownLabel = "This Month ($curMonthLabel)",
            rangeDisplay = "${shortFmt.format(curMonthStart.time)} - ${shortFmt.format(curMonthEnd.time)}",
            presetKey = "This Month",
            startIso = isoFmt.format(curMonthStart.time),
            endIso = isoFmt.format(curMonthEnd.time)
        ),
        PnlPeriodOption(
            shortLabel = "Previous Month",
            dropdownLabel = "Previous Month ($prevMonthLabel)",
            rangeDisplay = "${shortFmt.format(prevStart.time)} - ${shortFmt.format(prevEnd.time)}",
            presetKey = "Last Month",
            startIso = isoFmt.format(prevStart.time),
            endIso = isoFmt.format(prevEnd.time)
        ),
        PnlPeriodOption(
            shortLabel = "Current Quarter",
            dropdownLabel = "Current Quarter ($indianQ $fyLabel)",
            rangeDisplay = "${shortFmt.format(qStart.time)} - ${shortFmt.format(qEnd.time)}",
            presetKey = "This Quarter",
            startIso = isoFmt.format(qStart.time),
            endIso = isoFmt.format(qEnd.time)
        ),
        PnlPeriodOption(
            shortLabel = "Entire $fyLabel",
            dropdownLabel = "Entire $fyLabel",
            rangeDisplay = "Apr 01, $fyStartYear - Mar 31, $fyEndYear",
            presetKey = fyLabel,
            startIso = "$fyStartYear-04-01",
            endIso = "$fyEndYear-03-31"
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportPnLScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activeFyLabel = remember(uiState.activeFirmSettings) {
        com.example.ui.screens.reports.resolveActiveFyLabel(uiState.activeFirmSettings)
    }
    val periodOptions = remember(activeFyLabel) { buildPnlPeriodOptions(activeFyLabel) }

    var selectedPeriod by remember(periodOptions) { mutableStateOf(periodOptions.first()) }
    var valuationBasis by remember { mutableStateOf("Accrual Basis") }
    var showFilterSheet by remember { mutableStateOf(false) }

    // Draft filter state inside bottom sheet
    var draftPeriod by remember(periodOptions) { mutableStateOf(selectedPeriod) }
    var draftValuation by remember { mutableStateOf(valuationBasis) }

    val activeFilterCount = remember(selectedPeriod, valuationBasis) {
        var count = 1 // Period always active
        if (valuationBasis == "Cash Basis") count++
        count
    }

    // Compute live P&L numbers strictly from authoritative Room vouchers, expenses, incomes & stock items
    val metrics = remember(
        uiState.vouchers,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.expenses,
        uiState.incomes,
        uiState.activeFirmSettings,
        selectedPeriod,
        valuationBasis
    ) {
        fun inSelectedRange(isoRaw: String, dateLabelFallback: String = ""): Boolean {
            val iso = com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(isoRaw)
                ?: com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(dateLabelFallback)
                ?: return false
            return iso >= selectedPeriod.startIso && iso <= selectedPeriod.endIso
        }

        val scoped = uiState.vouchers.filter { v ->
            com.example.ui.screens.reports.isValidReportVoucher(v) && inSelectedRange(v.isoDate, v.dateLabel)
        }
        val dedicatedExpenses = uiState.expenses.filter { !it.isDeleted && inSelectedRange(it.isoDate) }
        val dedicatedIncomes = uiState.incomes.filter { !it.isDeleted && inSelectedRange(it.isoDate) }
        val cashBasisOnly = valuationBasis == "Cash Basis"

        fun cashFraction(v: com.example.data.VoucherEntity): Double {
            if (!cashBasisOnly || v.amount <= 0.004) return 1.0
            val paid = (v.amount - v.remainingBalance).coerceIn(0.0, v.amount)
            return paid / v.amount
        }

        fun voucherGst(v: com.example.data.VoucherEntity): Double {
            val stored = v.cgst + v.sgst + v.igst + v.cessAmount
            val rawGst = if (stored > 0.0) stored else if (v.gstPercent > 0) v.amount - (v.amount / (1.0 + v.gstPercent / 100.0)) else 0.0
            return rawGst * cashFraction(v)
        }

        fun voucherTaxable(v: com.example.data.VoucherEntity): Double {
            val rawTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (v.gstPercent > 0) v.amount / (1.0 + v.gstPercent / 100.0) else v.amount
            return rawTaxable * cashFraction(v)
        }

        val saleVouchers = scoped.filter { it.voucherType == VoucherType.SALE }
        val cnVouchers = scoped.filter { it.voucherType == VoucherType.CREDIT_NOTE }
        val purchaseVouchers = scoped.filter { it.voucherType == VoucherType.PURCHASE }
        val dnVouchers = scoped.filter { it.voucherType == VoucherType.DEBIT_NOTE }
        val payInVouchers = scoped.filter { it.voucherType == VoucherType.PAY_IN }
        val payOutVouchers = scoped.filter { it.voucherType == VoucherType.PAY_OUT }

        val taxableSale = com.example.ui.screens.reports.roundReportMoney(saleVouchers.sumOf { voucherTaxable(it) })
        val creditNoteTaxable = com.example.ui.screens.reports.roundReportMoney(cnVouchers.sumOf { voucherTaxable(it) })
        val saleFa = 0.0
        val netSales = com.example.ui.screens.reports.roundReportMoney(taxableSale - creditNoteTaxable + saleFa)

        val taxablePurchase = com.example.ui.screens.reports.roundReportMoney(purchaseVouchers.sumOf { voucherTaxable(it) })
        val debitNoteTaxable = com.example.ui.screens.reports.roundReportMoney(dnVouchers.sumOf { voucherTaxable(it) })
        val purchaseFa = 0.0
        val netPurchases = com.example.ui.screens.reports.roundReportMoney(taxablePurchase - debitNoteTaxable + purchaseFa)

        val outputGst = com.example.ui.screens.reports.roundReportMoney(
            (saleVouchers.sumOf { voucherGst(it) } - cnVouchers.sumOf { voucherGst(it) } + dedicatedIncomes.sumOf { it.gstAmount }).coerceAtLeast(0.0)
        )
        val inputItc = com.example.ui.screens.reports.roundReportMoney(
            (purchaseVouchers.sumOf { voucherGst(it) } - dnVouchers.sumOf { voucherGst(it) } + dedicatedExpenses.sumOf { it.gstAmount }).coerceAtLeast(0.0)
        )
        val netTaxImpact = com.example.ui.screens.reports.roundReportMoney(outputGst - inputItc)

        val recordedExpenses = payOutVouchers
            .filter { it.note.startsWith("[EXPENSE]", ignoreCase = true) || it.partyName.startsWith("EXPENSE:", ignoreCase = true) }
            .sumOf { it.amount }
        val dedicatedExpenseTaxable = dedicatedExpenses.sumOf { (it.amount - it.gstAmount).coerceAtLeast(0.0) }
        val otherIncomeTaxable = com.example.ui.screens.reports.roundReportMoney(
            dedicatedIncomes.sumOf { (it.amount - it.gstAmount).coerceAtLeast(0.0) }
        )
        val otherDirectExp = com.example.ui.screens.reports.roundReportMoney(
            purchaseVouchers.sumOf { it.additionalCharges }.coerceAtLeast(0.0) + recordedExpenses + dedicatedExpenseTaxable
        )
        val paymentInDiscount = com.example.ui.screens.reports.roundReportMoney(
            (payInVouchers.sumOf { it.discountAmount } + saleVouchers.sumOf { it.loyaltyDiscount } - payOutVouchers.sumOf { it.discountAmount }).coerceAtLeast(0.0)
        )
        val totalDirectExpenses = com.example.ui.screens.reports.roundReportMoney(otherDirectExp + paymentInDiscount)

        val activeStockItems = uiState.stockItems.filter { !it.isDeleted }
        val openingStockValue = com.example.ui.screens.reports.roundReportMoney(
            activeStockItems
                .filter { it.trackInventory && !it.isService }
                .sumOf { item ->
                    val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
                    item.openingStock.coerceAtLeast(0.0) * unitCost
                }
        )
        val firmStockMethod = runCatching {
            val raw = uiState.activeFirmSettings.extraSettingsJson
            if (raw.startsWith("{")) org.json.JSONObject(raw).optString("stockValuationMethod", "FIFO").ifBlank { "FIFO" } else "FIFO"
        }.getOrDefault("FIFO")
        val closingStockValue = com.example.ui.screens.reports.roundReportMoney(
            if (uiState.stockMovements.isNotEmpty()) {
                com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(
                    items = activeStockItems,
                    movements = uiState.stockMovements,
                    method = firmStockMethod
                ).totalClosingValue
            } else {
                activeStockItems
                    .filter { it.trackInventory && !it.isService }
                    .sumOf { item ->
                        val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
                        item.stockQuantity.coerceAtLeast(0.0) * unitCost
                    }
            }
        )
        val netStockAdjustment = com.example.ui.screens.reports.roundReportMoney(closingStockValue - openingStockValue)

        val grossProfit = com.example.ui.screens.reports.roundReportMoney(netSales - netPurchases + netStockAdjustment)
        val netProfit = com.example.ui.screens.reports.roundReportMoney(grossProfit + otherIncomeTaxable - totalDirectExpenses)
        val totalProfit = if (netProfit >= 0.0) netProfit else 0.0
        val totalLoss = if (netProfit < 0.0) abs(netProfit) else 0.0
        val marginPct = if (netSales > 0.01) (netProfit / netSales) * 100.0 else 0.0

        PnlMetrics(
            sale = taxableSale,
            creditNote = creditNoteTaxable,
            saleFa = saleFa,
            netSales = netSales,
            purchase = taxablePurchase,
            debitNote = debitNoteTaxable,
            purchaseFa = purchaseFa,
            netPurchases = netPurchases,
            otherDirectExpenses = otherDirectExp,
            paymentInDiscount = paymentInDiscount,
            totalDirectExpenses = totalDirectExpenses,
            gstPayableOutput = outputGst,
            gstReceivableItc = inputItc,
            netTaxImpact = netTaxImpact,
            openingStock = openingStockValue,
            closingStock = closingStockValue,
            openingStockFa = 0.0,
            closingStockFa = 0.0,
            netStockAdjustment = netStockAdjustment,
            otherIncome = otherIncomeTaxable,
            grossProfit = grossProfit,
            netProfit = netProfit,
            totalProfit = totalProfit,
            totalLoss = totalLoss,
            marginPercent = if (marginPct.isFinite()) marginPct else 0.0
        )
    }

    fun pnlKpis(): List<Pair<String, String>> = listOf(
        "Net Sales" to formatInr(metrics.netSales),
        "Net Purchases" to formatInr(metrics.netPurchases),
        "Gross Profit" to formatInr(metrics.grossProfit),
        "Net Profit / Loss" to formatInr(metrics.netProfit)
    )

    val pnlHeaders = listOf("Particulars", "Section", "Amount (INR)")

    fun pnlRows(): List<List<String>> = listOf(
        listOf("Taxable Sales Turnover", "Trading Income", formatInr(metrics.sale)),
        listOf("Less: Credit Notes / Sales Return", "Trading Income", formatInr(-metrics.creditNote)),
        listOf("Net Sales Turnover", "Trading Income", formatInr(metrics.netSales)),
        listOf("Taxable Purchases", "Cost of Goods", formatInr(metrics.purchase)),
        listOf("Less: Debit Notes / Purchase Return", "Cost of Goods", formatInr(-metrics.debitNote)),
        listOf("Net Purchases", "Cost of Goods", formatInr(metrics.netPurchases)),
        listOf("Opening Stock Valuation", "Inventory", formatInr(metrics.openingStock)),
        listOf("Closing Stock Valuation", "Inventory", formatInr(metrics.closingStock)),
        listOf("Net Stock Adjustment", "Inventory", formatInr(metrics.netStockAdjustment)),
        listOf("GROSS PROFIT", "Summary", formatInr(metrics.grossProfit)),
        listOf("Indirect / Other Income", "Other Income", formatInr(metrics.otherIncome)),
        listOf("Other Direct & Business Expenses", "Expenses", formatInr(metrics.otherDirectExpenses)),
        listOf("Payment-In / Loyalty Discounts", "Expenses", formatInr(metrics.paymentInDiscount)),
        listOf("Total Direct Expenses", "Expenses", formatInr(metrics.totalDirectExpenses)),
        listOf("GST Output Tax Payable", "GST Summary", formatInr(metrics.gstPayableOutput)),
        listOf("GST Input Tax Credit (ITC)", "GST Summary", formatInr(metrics.gstReceivableItc)),
        listOf("NET PROFIT / (LOSS)", "Final Result", formatInr(metrics.netProfit))
    )

    val pnlFileSlug = "BUILDxGST_PnL_${selectedPeriod.shortLabel.replace(Regex("[^A-Za-z0-9]+"), "_")}"
    val pnlSubtitle = "${selectedPeriod.shortLabel} (${selectedPeriod.rangeDisplay}) • $valuationBasis"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light White Top Bar + Period/Export Action Row
        BuildXTopBar(
            title = "Profit And Loss",
            badgeText = "TRANSACTION REPORT",
            companyName = uiState.activeCompany.name,
            fiscalYear = activeFyLabel,
            onBack = onBack,
            backTestTag = "pnl_back_button",
            bottomContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Period Pill
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable {
                                draftPeriod = selectedPeriod
                                draftValuation = valuationBasis
                                showFilterSheet = true
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = SlateLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Period:",
                                fontSize = 12.sp,
                                color = SlateLight,
                                maxLines = 1
                            )
                            Text(
                                text = selectedPeriod.shortLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 4 Export Action Buttons matching Windows Profit & Loss Statement PDF
                    val buildPnlDocument: () -> com.example.util.reports.ProfitAndLossReportDoc = {
                        com.example.util.reports.TransactionReportPdfBuilder.buildProfitAndLossDoc(
                            uiState = uiState,
                            filter = com.example.ui.screens.reports.ReportFilterState(
                                periodPreset = "Custom Range",
                                customStartIso = selectedPeriod.startIso,
                                customEndIso = selectedPeriod.endIso
                            )
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PnlActionSquareButton(
                            icon = Icons.Rounded.Description,
                            contentDescription = "Download PDF",
                            containerColor = Color.White,
                            borderColor = CardStroke,
                            iconTint = PayableSubText,
                            testTag = "pnl_pdf_button",
                            onClick = {
                                val doc = buildPnlDocument()
                                com.example.util.reports.TransactionReportPdfEngine.saveDocumentToDownloads(
                                    context = context,
                                    document = doc
                                ).onSuccess { path ->
                                    onShowFeedback("Downloaded PDF: $path")
                                }.onFailure { err ->
                                    onShowFeedback("PDF download failed: ${err.message ?: "Unavailable"}")
                                }
                            }
                        )
                        PnlActionSquareButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share PDF",
                            containerColor = ReceivableSubText,
                            borderColor = ReceivableSubText,
                            iconTint = Color.White,
                            testTag = "pnl_whatsapp_button",
                            onClick = {
                                val doc = buildPnlDocument()
                                com.example.util.reports.TransactionReportPdfEngine.shareDocumentPdf(
                                    context = context,
                                    document = doc
                                ).onFailure { err ->
                                    onShowFeedback("PDF share failed: ${err.message ?: "Unavailable"}")
                                }
                            }
                        )
                        PnlActionSquareButton(
                            icon = Icons.Rounded.Print,
                            contentDescription = "Print Report",
                            containerColor = Color.White,
                            borderColor = CardStroke,
                            iconTint = SlateMuted,
                            testTag = "pnl_print_button",
                            onClick = {
                                val doc = buildPnlDocument()
                                com.example.util.reports.TransactionReportPdfEngine.printDocument(
                                    context = context,
                                    document = doc
                                ).onSuccess {
                                    onShowFeedback("Opened print preview for Profit & Loss (${selectedPeriod.shortLabel})")
                                }.onFailure { err ->
                                    onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                                }
                            }
                        )
                        PnlActionSquareButton(
                            icon = Icons.Rounded.Download,
                            contentDescription = "Export to Excel",
                            containerColor = OnSurface,
                            borderColor = OnSurface,
                            iconTint = Color(0xFF34D399),
                            testTag = "pnl_excel_button",
                            onClick = {
                                val bytes = com.example.util.WindowsExcelExporter.buildWindowsReportXlsxBytes(
                                    companyName = uiState.activeCompany.name,
                                    title = "PROFIT & LOSS STATEMENT",
                                    subtitle = pnlSubtitle,
                                    periodLabel = selectedPeriod.shortLabel,
                                    fyLabel = activeFyLabel,
                                    kpiPairs = pnlKpis(),
                                    headers = pnlHeaders,
                                    rows = pnlRows(),
                                    footerNote = "Generated by ${uiState.activeCompany.name}"
                                )
                                com.example.util.WindowsExcelExporter.saveXlsxToDownloads(context, pnlFileSlug, bytes)
                                    .onSuccess { name ->
                                        onShowFeedback("Saved Excel: $name")
                                        com.example.util.WindowsExcelExporter.shareXlsxFile(context, pnlFileSlug, bytes)
                                    }
                                    .onFailure { err ->
                                        onShowFeedback("Excel export failed: ${err.message ?: "Unavailable"}")
                                    }
                            }
                        )
                    }
                }
            }
        )

        val scrollState = rememberScrollState()
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 28.dp + bottomNavInset
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Filter Bar Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            draftPeriod = selectedPeriod
                            draftValuation = valuationBasis
                            showFilterSheet = true
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = SkyAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = selectedPeriod.shortLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "• ${selectedPeriod.rangeDisplay}",
                            fontSize = 12.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            draftPeriod = selectedPeriod
                            draftValuation = valuationBasis
                            showFilterSheet = true
                        }
                        .testTag("pnl_filter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Filters",
                            tint = SlateMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Filters",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SkyBadgeBg,
                            border = BorderStroke(1.dp, SkyBadgeBorder)
                        ) {
                            Text(
                                text = "$activeFilterCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkyBadgeText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // FINANCIAL OUTCOME SUMMARY Card (4-Column Grid)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(ReceivableSubText)
                            )
                            Text(
                                text = "FINANCIAL OUTCOME SUMMARY",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, CardStroke)
                        ) {
                            Text(
                                text = "Live Statement",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = CardStroke,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutcomeMetricColumn(
                            label = "Total Profit",
                            value = compactInr(metrics.totalProfit),
                            valueColor = ReceivableSubText,
                            subLabel = "Surplus ↗",
                            subColor = ReceivableText,
                            modifier = Modifier.weight(1f)
                        )
                        OutcomeMetricColumn(
                            label = "Total Loss",
                            value = compactInr(metrics.totalLoss),
                            valueColor = PayableSubText,
                            subLabel = "Deficit ↘",
                            subColor = PayableSubText,
                            modifier = Modifier.weight(1f)
                        )
                        OutcomeMetricColumn(
                            label = "Net Result",
                            value = compactInr(abs(metrics.netProfit)),
                            valueColor = if (metrics.netProfit >= 0) SkyAccent else PayableSubText,
                            subLabel = if (metrics.netProfit >= 0) "Profit" else "Loss",
                            subColor = if (metrics.netProfit >= 0) SkyAccent else PayableSubText,
                            modifier = Modifier.weight(1f)
                        )
                        OutcomeMetricColumn(
                            label = "P/L Ratio",
                            value = String.format(Locale.US, "%.1f%%", metrics.marginPercent),
                            valueColor = OnSurface,
                            subLabel = "Margin %",
                            subColor = SlateLight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // STATEMENT PARTICULARS Header
            BuildXSectionLabel(
                title = "Statement Particulars",
                dotColor = Secondary,
                trailingCaption = "5 Accounting Groups"
            )

            // SECTION 01: SALES
            BuildXSectionCard(
                title = "Sales",
                icon = Icons.Rounded.LocalOffer,
                iconBg = BlueTileBg,
                iconTint = Primary,
                sectionBadge = "SECTION 01",
                footerBg = SkyBadgeBg,
                footerBorderColor = SkyBadgeBorder,
                footerContent = {
                    Text(
                        text = "Net Sales Turnover",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyBadgeText
                    )
                    Text(
                        text = formatInr(metrics.netSales),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SkyBadgeText
                    )
                }
            ) {
                BuildXSignLedgerRow(
                    label = "Sale",
                    amountText = formatInr(metrics.sale),
                    isPositive = true,
                    isZeroMuted = metrics.sale == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Credit Note / Sales Return",
                    amountText = formatInr(metrics.creditNote),
                    isPositive = false,
                    isZeroMuted = metrics.creditNote == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Sale FA (Fixed Assets)",
                    amountText = formatInr(metrics.saleFa),
                    isPositive = true,
                    isZeroMuted = metrics.saleFa == 0.0,
                    showDivider = false
                )
            }

            // SECTION 02: PURCHASE
            BuildXSectionCard(
                title = "Purchase",
                icon = Icons.Rounded.ShoppingBag,
                iconBg = AmberBadgeBg,
                iconTint = AmberText,
                sectionBadge = "SECTION 02",
                footerBg = SurfaceContainer,
                footerBorderColor = CardStroke,
                footerContent = {
                    Text(
                        text = "Net Purchases",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = formatInr(metrics.netPurchases),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface
                    )
                }
            ) {
                BuildXSignLedgerRow(
                    label = "Purchase",
                    amountText = formatInr(metrics.purchase),
                    isPositive = false,
                    isZeroMuted = metrics.purchase == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Debit Note / Purchase Return",
                    amountText = formatInr(metrics.debitNote),
                    isPositive = true,
                    isZeroMuted = metrics.debitNote == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Purchase FA (Fixed Assets)",
                    amountText = formatInr(metrics.purchaseFa),
                    isPositive = false,
                    isZeroMuted = metrics.purchaseFa == 0.0,
                    showDivider = false
                )
            }

            // SECTION 03: DIRECT EXPENSES
            BuildXSectionCard(
                title = "Direct Expenses",
                icon = Icons.Rounded.Payments,
                iconBg = PurpleTileBg,
                iconTint = PurpleTileTint,
                sectionBadge = "SECTION 03",
                footerBg = SlateBg,
                footerBorderColor = CardStroke,
                footerContent = {
                    Text(
                        text = "Total Direct Expenses",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(metrics.totalDirectExpenses),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted
                    )
                }
            ) {
                BuildXSignLedgerRow(
                    label = "Other Direct Expenses",
                    amountText = formatInr(metrics.otherDirectExpenses),
                    isPositive = false,
                    isZeroMuted = metrics.otherDirectExpenses == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Payment-In Discount",
                    amountText = formatInr(metrics.paymentInDiscount),
                    isPositive = false,
                    isZeroMuted = metrics.paymentInDiscount == 0.0,
                    showDivider = false
                )
            }

            // SECTION 04: TAX EFFECTS (GST)
            BuildXSectionCard(
                title = "Tax Effects (GST)",
                icon = Icons.Rounded.ReceiptLong,
                iconBg = TealTileBg,
                iconTint = ReceivableText,
                sectionBadge = "SECTION 04",
                footerBg = SlateBg,
                footerBorderColor = CardStroke,
                footerContent = {
                    Text(
                        text = "Net Tax Impact",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(metrics.netTaxImpact),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (metrics.netTaxImpact > 0) PayableSubText else ReceivableSubText
                    )
                }
            ) {
                BuildXSignLedgerRow(
                    label = "GST Payable (Output)",
                    amountText = formatInr(metrics.gstPayableOutput),
                    isPositive = false,
                    amountColor = PayableSubText,
                    isZeroMuted = metrics.gstPayableOutput == 0.0
                )
                BuildXSignLedgerRow(
                    label = "GST Receivable (ITC Input)",
                    amountText = formatInr(metrics.gstReceivableItc),
                    isPositive = true,
                    amountColor = ReceivableSubText,
                    isZeroMuted = metrics.gstReceivableItc == 0.0,
                    showDivider = false
                )
            }

            // SECTION 05: STOCK VALUATION
            BuildXSectionCard(
                title = "Stock Valuation",
                icon = Icons.Rounded.Inventory2,
                iconBg = IndigoTileBg,
                iconTint = Primary,
                sectionBadge = "SECTION 05",
                footerBg = SlateBg,
                footerBorderColor = CardStroke,
                footerContent = {
                    Text(
                        text = "Net Stock Adjustment",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(metrics.netStockAdjustment),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted
                    )
                }
            ) {
                BuildXSignLedgerRow(
                    label = "Opening Stock",
                    amountText = formatInr(metrics.openingStock),
                    isPositive = false,
                    isZeroMuted = metrics.openingStock == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Closing Stock",
                    amountText = formatInr(metrics.closingStock),
                    isPositive = true,
                    isZeroMuted = metrics.closingStock == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Opening Stock FA",
                    amountText = formatInr(metrics.openingStockFa),
                    isPositive = false,
                    isZeroMuted = metrics.openingStockFa == 0.0
                )
                BuildXSignLedgerRow(
                    label = "Closing Stock FA",
                    amountText = formatInr(metrics.closingStockFa),
                    isPositive = true,
                    isZeroMuted = metrics.closingStockFa == 0.0,
                    showDivider = false
                )
            }

            if (metrics.otherIncome > 0.004) {
                BuildXSectionCard(
                    title = "Other Income",
                    icon = Icons.Rounded.Payments,
                    iconBg = TealTileBg,
                    iconTint = ReceivableText,
                    sectionBadge = "SECTION 06",
                    footerBg = ReceivableBg,
                    footerBorderColor = EmeraldBorderStrong,
                    footerContent = {
                        Text(
                            text = "Total Other Income",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ReceivableText
                        )
                        Text(
                            text = formatInr(metrics.otherIncome),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ReceivableText
                        )
                    }
                ) {
                    BuildXSignLedgerRow(
                        label = "Indirect / Other Income (Net of GST)",
                        amountText = formatInr(metrics.otherIncome),
                        isPositive = true,
                        isZeroMuted = false,
                        showDivider = false
                    )
                }
            }

            // GROSS PROFIT Outcome Card
            val grossPositive = metrics.grossProfit >= 0.0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (grossPositive) ReceivableBg else PayableBg,
                border = BorderStroke(2.dp, if (grossPositive) EmeraldBorderStrong else PayableSubText.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (grossPositive) "OPERATIONAL TRADING SURPLUS" else "OPERATIONAL TRADING DEFICIT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (grossPositive) ReceivableText else PayableText,
                        )
                        Text(
                            text = if (grossPositive) "GROSS PROFIT" else "GROSS LOSS",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OnSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(abs(metrics.grossProfit)),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = if (grossPositive) ReceivableText else PayableSubText
                        )
                        Text(
                            text = "Margin: ${String.format(Locale.US, "%.1f%%", metrics.marginPercent)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (grossPositive) ReceivableText else PayableText
                        )
                    }
                }
            }

            // NET PROFIT (SURPLUS) Outcome Card
            val netPositive = metrics.netProfit >= 0.0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (netPositive) SkyBadgeBg else PayableBg,
                border = BorderStroke(2.dp, if (netPositive) SkyBorderStrong else PayableSubText.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "STATUTORY AUDIT OUTCOME",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (netPositive) SkyAccent else PayableText,
                        )
                        Text(
                            text = if (netPositive) "NET PROFIT (SURPLUS)" else "NET LOSS (DEFICIT)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OnSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(abs(metrics.netProfit)),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = if (netPositive) SkyAccent else PayableSubText
                        )
                        Text(
                            text = "Transferred to Capital",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (netPositive) SkyBadgeText else PayableText
                        )
                    }
                }
            }
        }
    }

    // Filter Statement Bottom Sheet Modal (matching code_af53b386.html)
    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var periodMenuExpanded by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SkyBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = SkyAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Filter Statement",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainer)
                            .clickable { showFilterSheet = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close filters",
                            tint = SlateMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                // Accounting Period Dropdown
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ACCOUNTING PERIOD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight,
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { periodMenuExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = draftPeriod.dropdownLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = periodMenuExpanded,
                            onDismissRequest = { periodMenuExpanded = false },
                            containerColor = Color.White
                        ) {
                            periodOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.dropdownLabel,
                                            fontSize = 14.sp,
                                            fontWeight = if (option == draftPeriod) FontWeight.Bold else FontWeight.Medium,
                                            color = if (option == draftPeriod) Secondary else OnSurface
                                        )
                                    },
                                    trailingIcon = if (option == draftPeriod) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        draftPeriod = option
                                        periodMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Active Firm Scope (Read-Only Indicator)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ACTIVE FIRM SCOPE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${uiState.activeCompany.name} • $activeFyLabel",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
                        )
                    }
                }

                // Valuation Method Toggle
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "VALUATION METHOD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Accrual Basis", "Cash Basis").forEach { basis ->
                            val selected = draftValuation == basis
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) SkyBadgeBg else Color.White,
                                border = BorderStroke(1.dp, if (selected) SkyAccent else CardStroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { draftValuation = basis }
                            ) {
                                Text(
                                    text = basis,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) SkyAccent else SlateMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedPeriod = periodOptions.first()
                            valuationBasis = "Accrual Basis"
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Reset",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            selectedPeriod = draftPeriod
                            valuationBasis = draftValuation
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Secondary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(2f)
                            .height(44.dp)
                            .testTag("pnl_apply_filters_button")
                    ) {
                        Text(
                            text = "Apply Filters",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PnlActionSquareButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun OutcomeMetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    subLabel: String,
    subColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = SlateLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subLabel,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = subColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun compactInr(amount: Double): String {
    if (!amount.isFinite()) return "₹0"
    val absAmt = abs(amount)
    return when {
        absAmt >= 1_00_000.0 -> String.format(Locale.US, "₹%.2fL", absAmt / 1_00_000.0)
        absAmt >= 10_000.0 -> String.format(Locale.US, "₹%.1fk", absAmt / 1_000.0)
        else -> formatInr(absAmt).replace("₹ ", "₹")
    }
}

private data class PnlMetrics(
    val sale: Double,
    val creditNote: Double,
    val saleFa: Double,
    val netSales: Double,
    val purchase: Double,
    val debitNote: Double,
    val purchaseFa: Double,
    val netPurchases: Double,
    val otherDirectExpenses: Double,
    val paymentInDiscount: Double,
    val totalDirectExpenses: Double,
    val gstPayableOutput: Double,
    val gstReceivableItc: Double,
    val netTaxImpact: Double,
    val openingStock: Double,
    val closingStock: Double,
    val openingStockFa: Double,
    val closingStockFa: Double,
    val netStockAdjustment: Double,
    val otherIncome: Double = 0.0,
    val grossProfit: Double,
    val netProfit: Double,
    val totalProfit: Double,
    val totalLoss: Double,
    val marginPercent: Double
)
