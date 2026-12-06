package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.screens.reports.gstr1.Gstr1ReportScreen
import com.example.ui.screens.reports.gstr2b.Gstr2bReportScreen
import com.example.ui.screens.reports.gstr3b.Gstr3bReportScreen
import com.example.ui.screens.reports.gstr9.Gstr9ReportScreen
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TransactionReportScreen(
    reportId: String,
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onNewSaleClick: () -> Unit = {},
    onOpenInvoiceDetail: (Long) -> Unit = {}
) {
    var activeReportId by remember(reportId) { mutableStateOf(reportId) }
    var returnToReportId by remember(reportId) { mutableStateOf<String?>(null) }
    var initialPartyOverride by remember(reportId) { mutableStateOf<String?>(null) }

    val handleBack: () -> Unit = {
        val prev = returnToReportId
        if (prev != null) {
            activeReportId = prev
            returnToReportId = null
            initialPartyOverride = null
        } else {
            onBack()
        }
    }

    if (activeReportId == "gstr_1") {
        Gstr1ReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onNewSaleClick = onNewSaleClick,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gstr_2b") {
        Gstr2bReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gstr_3b") {
        Gstr3bReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenGstr2b = {
                returnToReportId = "gstr_3b"
                activeReportId = "gstr_2b"
            },
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gstr_9") {
        Gstr9ReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "sale_by_hsn") {
        SaleSummaryByHsnScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "sac_report") {
        SacReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gst_reconciliation") {
        GstReconciliationScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gst_rate_report") {
        GstRateReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "gst_exceptions") {
        GstExceptionsAuditScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "stock_summary") {
        StockSummaryReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "item_report_by_party") {
        ItemReportByPartyScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "item_wise_pnl") {
        ItemWisePnlReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "item_cat_pnl") {
        ItemCategoryWisePnlScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "low_stock_summary") {
        LowStockSummaryScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "stock_detail") {
        StockDetailReportScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "sale_purchase_by_cat") {
        SalePurchaseByItemCategoryScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "stock_summary_by_cat") {
        StockSummaryByCategoryScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "item_wise_discount") {
        ItemWiseDiscountScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "expiry_management") {
        ExpiryManagementScreen(
            uiState = uiState,
            onBack = handleBack,
            onShowFeedback = onShowFeedback
        )
        return
    }
    if (activeReportId == "bank_statement") {
        BankStatementScreen(
            uiState = uiState,
            onBack = handleBack,
            onOpenInvoiceDetail = onOpenInvoiceDetail,
            onShowFeedback = onShowFeedback
        )
        return
    }

    BackHandler(onBack = handleBack)

    val reportType = remember(activeReportId) { TransactionReportType.fromId(activeReportId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var filterState by remember(activeReportId, initialPartyOverride) {
        mutableStateOf(
            ReportFilterState(partyName = initialPartyOverride ?: "All Parties")
        )
    }
    var showFilterSheet by remember { mutableStateOf(false) }
    var columnsConfig by remember { mutableStateOf(PartyItemColumnsConfig()) }
    var showColumnsSheet by remember { mutableStateOf(false) }

    val availableParties = remember(uiState.parties) {
        listOf("All Parties") + uiState.parties.filter { !it.isDeleted }.map { it.name }.distinct().sorted()
    }
    val partyGroupByName = remember(uiState.parties) {
        uiState.parties
            .filter { !it.isDeleted && it.name.isNotBlank() }
            .associate { party ->
                party.name to party.partyGroup.trim().ifBlank { "General" }
            }
    }

    fun currentExportPayload(): ReportExportPayload = when (reportType) {
        TransactionReportType.SALES -> buildSalesOrPurchaseExport(uiState, filterState, isPurchase = false)
        TransactionReportType.PURCHASE -> buildSalesOrPurchaseExport(uiState, filterState, isPurchase = true)
        TransactionReportType.DAY_BOOK -> buildDayBookExport(uiState, filterState)
        TransactionReportType.PROFIT_AND_LOSS -> buildProfitAndLossExport(uiState, filterState)
        TransactionReportType.BILL_WISE_PROFIT -> buildBillWiseProfitExport(uiState, filterState)
        TransactionReportType.CASH_FLOW -> buildCashFlowExport(uiState, filterState)
        TransactionReportType.TRIAL_BALANCE -> buildTrialBalanceExport(uiState, filterState)
        TransactionReportType.BALANCE_SHEET -> buildBalanceSheetExport(uiState, filterState)
        TransactionReportType.PARTY_STATEMENT -> buildPartyStatementExport(uiState, filterState)
        TransactionReportType.PARTY_WISE_PNL -> buildPartyWisePnlExport(uiState, filterState)
        TransactionReportType.PARTY_REPORT_BY_ITEM -> buildPartyReportByItemExport(uiState, filterState)
        TransactionReportType.SALE_PURCHASE_BY_PARTY -> buildSalePurchaseByPartyExport(uiState, filterState)
        TransactionReportType.SALE_PURCHASE_BY_GROUP -> buildSalePurchaseByGroupExport(uiState, filterState)
    }

    fun currentReportDocument(): com.example.util.reports.WindowsTransactionReportDocument =
        com.example.util.reports.TransactionReportPdfBuilder.buildForReportType(
            reportType = reportType,
            uiState = uiState,
            filter = filterState,
            fallbackPayload = currentExportPayload()
        )

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = currentReportDocument()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        com.example.util.reports.TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Unable to open PDF output stream")
                }
            }
            result.onSuccess {
                onShowFeedback("${reportType.title} saved as PDF")
            }.onFailure { err ->
                onShowFeedback("PDF export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = currentExportPayload()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Unable to open Excel output stream")
                }
            }
            result.onSuccess {
                onShowFeedback("${reportType.title} exported as Excel (.xlsx)")
            }.onFailure { err ->
                onShowFeedback("Excel export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun triggerPdfExport() {
        val doc = currentReportDocument()
        pdfExportLauncher.launch("${doc.fileBaseName}.pdf")
    }

    fun triggerExcelExport() {
        xlsxExportLauncher.launch("BuildX_${reportType.fileSlug}_${currentFyFileSlug()}.xlsx")
    }

    fun triggerWhatsAppShare() {
        val payload = currentExportPayload()
        val doc = currentReportDocument()
        com.example.util.reports.TransactionReportPdfEngine.shareDocumentPdf(
            context = context,
            document = doc,
            extraCaption = buildShareText(payload)
        ).onFailure { err ->
            onShowFeedback("PDF share failed: ${err.message ?: "No share app available"}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        TransactionReportHeader(
            reportType = reportType,
            companyName = uiState.activeCompany.name,
            periodPreset = filterState.periodPreset,
            periodSubtitle = filterState.dateRangeSubtitle(reportType.isAsOfDate),
            onBack = handleBack,
            onExportPdf = ::triggerPdfExport,
            onShareWhatsApp = ::triggerWhatsAppShare,
            onPrint = {
                val doc = currentReportDocument()
                com.example.util.reports.TransactionReportPdfEngine.printDocument(context, doc)
                    .onSuccess { onShowFeedback("Opened print preview for ${reportType.title}") }
                    .onFailure { err -> onShowFeedback("Print failed: ${err.message ?: "Print service unavailable"}") }
            },
            onExportExcel = ::triggerExcelExport
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = 28.dp + bottomNavInset
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "filter_bar") {
                    TransactionFilterBar(
                        reportType = reportType,
                        filterState = filterState,
                        onOpenFilterSheet = { showFilterSheet = true },
                        onOpenColumnsSheet = if (reportType == TransactionReportType.PARTY_REPORT_BY_ITEM) {
                            { showColumnsSheet = true }
                        } else {
                            null
                        }
                    )
                }

                item(key = "report_body_${reportType.id}") {
                    when (reportType) {
                        TransactionReportType.SALES -> SalesReportBody(
                            uiState = uiState,
                            filter = filterState,
                            isPurchase = false
                        )
                        TransactionReportType.PURCHASE -> SalesReportBody(
                            uiState = uiState,
                            filter = filterState,
                            isPurchase = true
                        )
                        TransactionReportType.DAY_BOOK -> DayBookReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.PROFIT_AND_LOSS -> ProfitAndLossReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.BILL_WISE_PROFIT -> BillWiseProfitReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.CASH_FLOW -> CashFlowReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.TRIAL_BALANCE -> TrialBalanceReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.BALANCE_SHEET -> BalanceSheetReportBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.PARTY_STATEMENT -> PartyStatementReportBody(
                            uiState = uiState,
                            filter = filterState,
                            onChangePartyClick = { showFilterSheet = true }
                        )
                        TransactionReportType.PARTY_WISE_PNL -> PartyWisePnlReportBody(
                            uiState = uiState,
                            filter = filterState,
                            onOpenPartyLedger = { partyName ->
                                returnToReportId = activeReportId
                                initialPartyOverride = partyName
                                activeReportId = TransactionReportType.PARTY_STATEMENT.id
                            },
                            onShowFeedback = onShowFeedback
                        )
                        TransactionReportType.PARTY_REPORT_BY_ITEM -> PartyReportByItemBody(
                            uiState = uiState,
                            filter = filterState,
                            columnsConfig = columnsConfig
                        )
                        TransactionReportType.SALE_PURCHASE_BY_PARTY -> SalePurchaseByPartyBody(
                            uiState = uiState,
                            filter = filterState
                        )
                        TransactionReportType.SALE_PURCHASE_BY_GROUP -> SalePurchaseByGroupBody(
                            uiState = uiState,
                            filter = filterState
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ReportFilterBottomSheet(
            reportType = reportType,
            initialState = filterState,
            availableGroups = uiState.availablePartyGroups,
            availableParties = availableParties,
            partyGroupByName = partyGroupByName,
            onDismiss = { showFilterSheet = false },
            onApply = { updated ->
                filterState = updated
                showFilterSheet = false
            }
        )
    }

    if (showColumnsSheet) {
        PartyItemColumnsBottomSheet(
            config = columnsConfig,
            onChange = { columnsConfig = it },
            onDismiss = { showColumnsSheet = false }
        )
    }
}
