package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GodownReportFilterState
import com.example.data.GodownReportOutput
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.isoToUtcMillis
import com.example.ui.screens.reports.resolveActiveFyLabel
import com.example.ui.screens.reports.utcMillisToIso
import com.example.ui.screens.reports.writeXlsxReportToStream
import com.example.util.reports.GenericWindowsReportDoc
import com.example.util.reports.ReportCompanyHeader
import com.example.util.reports.ReportKpiCard
import com.example.util.reports.ReportKpiTone
import com.example.util.reports.TransactionReportPdfEngine
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.BuildXViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

private val PeriodPresets = listOf("Full FY", "This Month", "Last Month", "This Quarter", "Today", "All Time", "Custom")
private val StockStatusOptions = listOf(
    "ALL" to "All Status",
    "IN_STOCK" to "In Stock",
    "LOW_STOCK" to "Low Stock",
    "ZERO_STOCK" to "Zero Stock",
    "NEGATIVE_STOCK" to "Negative Stock",
    "DAMAGED" to "Damaged"
)
private val TransferStatusOptions = listOf(
    "ALL" to "All Status",
    "COMPLETED" to "Completed",
    "IN_TRANSIT" to "In Transit",
    "PENDING" to "Pending",
    "APPROVED" to "Approved",
    "DISPATCHED" to "Dispatched",
    "REJECTED" to "Rejected",
    "CANCELLED" to "Cancelled"
)
private val GodownTypeOptions = listOf(
    "ALL" to "All Types",
    "MAIN" to "MAIN",
    "SECONDARY_HUB" to "SECONDARY HUB",
    "BRANCH" to "BRANCH",
    "RETAIL_FLOOR" to "RETAIL FLOOR",
    "DAMAGE_HOLD" to "DAMAGE HOLD"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodownReportsScreen(
    reportId: String,
    uiState: BuildXUiState,
    viewModel: BuildXViewModel,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeReportId = remember(reportId) { reportId.ifBlank { "godown_stock_summary" } }
    val spec = remember(activeReportId) { resolveGodownReportSpec(activeReportId) }
    val fyLabel = remember(uiState.activeFirmSettings) { resolveActiveFyLabel(uiState.activeFirmSettings) }
    val defaultFyDates = remember(fyLabel) { resolvePeriodRange("Full FY", fyLabel) }

    var periodPreset by remember(activeReportId) { mutableStateOf("Full FY") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var filtersExpanded by remember(activeReportId) { mutableStateOf(false) }

    // Applied filters driving the live Room report query
    var appliedFilters by remember(activeReportId, defaultFyDates) {
        mutableStateOf(
            GodownReportFilterState(
                startDate = defaultFyDates.first,
                endDate = defaultFyDates.second
            )
        )
    }
    // Draft filters edited inside the expandable filter card
    var draftFilters by remember(activeReportId, defaultFyDates) {
        mutableStateOf(
            GodownReportFilterState(
                startDate = defaultFyDates.first,
                endDate = defaultFyDates.second
            )
        )
    }

    var activeDatePickerTarget by remember { mutableStateOf<String?>(null) } // "FROM" | "TO" | null
    var reportOutput by remember { mutableStateOf<GodownReportOutput?>(null) }

    val availableCategories = remember(uiState.stockItems) {
        uiState.stockItems
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    LaunchedEffect(
        activeReportId,
        appliedFilters,
        uiState.godowns,
        uiState.godownStock,
        uiState.stockTransfers,
        uiState.vouchers
    ) {
        reportOutput = viewModel.generateGodownReportSuspend(activeReportId, appliedFilters)
    }

    val selectedGodownLabel = remember(appliedFilters.godownId, uiState.godowns) {
        if (appliedFilters.godownId == "ALL") "All Godowns"
        else uiState.godowns.firstOrNull { it.id == appliedFilters.godownId }?.name ?: "Selected Godown"
    }
    val dateRangeSummary = remember(appliedFilters.startDate, appliedFilters.endDate, selectedGodownLabel) {
        "${formatGodownShortRange(appliedFilters.startDate, appliedFilters.endDate)} • $selectedGodownLabel"
    }
    val activeFilterCount = remember(appliedFilters) {
        listOf(
            appliedFilters.godownId != "ALL",
            appliedFilters.stockStatus != "ALL",
            appliedFilters.category != "ALL",
            appliedFilters.godownType != "ALL",
            appliedFilters.searchQuery.isNotBlank(),
            appliedFilters.codeOrDocQuery.isNotBlank()
        ).count { it }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val out = reportOutput ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val payload = buildGodownExcelPayload(uiState, spec, out, dateRangeSummary)
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        writeXlsxReportToStream(os, payload)
                    } ?: error("Unable to open Excel output stream")
                }
            }.onSuccess { onShowFeedback("${spec.headerTitle} exported to Excel.") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message}") }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val out = reportOutput ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val doc = buildGodownPdfDocument(uiState, spec, out, dateRangeSummary, fyLabel)
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, os)
                    } ?: error("Unable to open PDF output stream")
                }
            }.onSuccess { onShowFeedback("${spec.headerTitle} PDF saved.") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message}") }
        }
    }

    Scaffold(
        containerColor = GdrBg,
        topBar = {
            Surface(color = GdCard) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Row 1: Back + Title & Company • FY Subtitle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GdrBg)
                                    .border(1.dp, GdrBorder, RoundedCornerShape(12.dp))
                                    .clickable(onClick = onBack)
                                    .testTag("godown_report_back_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = GdPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.headerTitle,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GdPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.activeCompany.name.ifBlank { "MY BUSINESS" }.uppercase(Locale.US)} • $fyLabel",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = GdTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Row 2: Period Pill (Left) + 4 Export/Action Square Icon Buttons (Right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(GdrBg)
                                        .border(1.dp, GdrBorder, RoundedCornerShape(10.dp))
                                        .clickable { periodMenuOpen = true }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .testTag("godown_report_period_pill"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Period: ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = GdTextSecondary
                                    )
                                    Text(
                                        text = periodPreset,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GdPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Select Period",
                                        tint = GdTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = periodMenuOpen,
                                    onDismissRequest = { periodMenuOpen = false },
                                    containerColor = GdCard
                                ) {
                                    PeriodPresets.forEach { preset ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = preset,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (preset == periodPreset) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (preset == periodPreset) GdInfo else GdPrimary
                                                )
                                            },
                                            onClick = {
                                                periodMenuOpen = false
                                                periodPreset = preset
                                                if (preset == "Custom") {
                                                    filtersExpanded = true
                                                } else {
                                                    val (s, e) = resolvePeriodRange(preset, fyLabel)
                                                    draftFilters = draftFilters.copy(startDate = s, endDate = e)
                                                    appliedFilters = appliedFilters.copy(startDate = s, endDate = e)
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HeaderActionSquareButton(
                                    icon = Icons.Rounded.PictureAsPdf,
                                    contentDescription = "Export PDF",
                                    tint = GdError,
                                    bg = GdErrorBg,
                                    border = GdErrorBorder,
                                    tag = "godown_report_pdf_button",
                                    onClick = { pdfLauncher.launch("${spec.fileSlug}.pdf") }
                                )
                                HeaderActionSquareButton(
                                    icon = Icons.Rounded.TableView,
                                    contentDescription = "Export Excel",
                                    tint = GdSuccess,
                                    bg = GdSuccessBg,
                                    border = GdSuccessBorder,
                                    tag = "godown_report_excel_button",
                                    onClick = { excelLauncher.launch("${spec.fileSlug}.xlsx") }
                                )
                                HeaderActionSquareButton(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = "Share PDF",
                                    tint = GdSuccess,
                                    bg = GdSuccessBg,
                                    border = GdSuccessBorder,
                                    tag = "godown_report_share_button",
                                    onClick = {
                                        val out = reportOutput ?: return@HeaderActionSquareButton
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                val doc = buildGodownPdfDocument(uiState, spec, out, dateRangeSummary, fyLabel)
                                                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                                            }
                                            res.onFailure { onShowFeedback("Share failed: ${it.message}") }
                                        }
                                    }
                                )
                                HeaderActionSquareButton(
                                    icon = Icons.Rounded.Print,
                                    contentDescription = "Print Report",
                                    tint = GdPrimary,
                                    bg = GdrBg,
                                    border = GdrBorder,
                                    tag = "godown_report_print_button",
                                    onClick = {
                                        val out = reportOutput ?: return@HeaderActionSquareButton
                                        val doc = buildGodownPdfDocument(uiState, spec, out, dateRangeSummary, fyLabel)
                                        TransactionReportPdfEngine.printDocument(context, doc)
                                            .onFailure { onShowFeedback("Print failed: ${it.message}") }
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = GdrBorder)
                }
            }
        }
    ) { padding ->
        val out = reportOutput
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (out == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GdPrimary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Date Range Summary Bar + Expandable Filters Button
                    item(key = "filter_toggle_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GdCard)
                                    .border(1.dp, GdrBorder, RoundedCornerShape(12.dp))
                                    .clickable { filtersExpanded = !filtersExpanded }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Date Range",
                                    tint = GdInfo,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = dateRangeSummary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GdPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (filtersExpanded || activeFilterCount > 0) GdPrimary else GdCard)
                                    .border(
                                        1.dp,
                                        if (filtersExpanded || activeFilterCount > 0) GdPrimary else GdrBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { filtersExpanded = !filtersExpanded }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("godown_report_filters_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Filters",
                                    tint = if (filtersExpanded || activeFilterCount > 0) Color.White else GdPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (filtersExpanded || activeFilterCount > 0) Color.White else GdPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Animated Expandable Filter Card
                    item(key = "filter_panel") {
                        AnimatedVisibility(
                            visible = filtersExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            GodownFilterPanelCard(
                                spec = spec,
                                uiState = uiState,
                                availableCategories = availableCategories,
                                draft = draftFilters,
                                onDraftChange = { draftFilters = it },
                                onPickFromDate = { activeDatePickerTarget = "FROM" },
                                onPickToDate = { activeDatePickerTarget = "TO" },
                                onReset = {
                                    periodPreset = "Full FY"
                                    val fresh = GodownReportFilterState(
                                        startDate = defaultFyDates.first,
                                        endDate = defaultFyDates.second
                                    )
                                    draftFilters = fresh
                                    appliedFilters = fresh
                                    filtersExpanded = false
                                },
                                onApply = {
                                    appliedFilters = draftFilters
                                    filtersExpanded = false
                                }
                            )
                        }
                    }

                    // Summary KPI Card
                    item(key = "summary_kpi_card") {
                        GodownReportSummaryBlock(reportId = activeReportId, output = out)
                    }

                    // Register Section Header
                    item(key = "list_header") {
                        Spacer(Modifier.height(2.dp))
                        GodownRegisterSectionHeader(
                            title = spec.listTitle,
                            countBadge = godownListCountBadge(activeReportId, out.rows.size)
                        )
                    }

                    // Rows or Empty State
                    if (out.rows.isEmpty()) {
                        item(key = "empty_state") {
                            GodownEmptyStateCard()
                        }
                    } else {
                        itemsIndexed(
                            items = out.rows,
                            key = { idx, row ->
                                "${activeReportId}_${idx}_${row["godownId"].orEmpty()}_${row["transferId"].orEmpty()}_${row["voucherId"].orEmpty()}_${row["sku"].orEmpty()}_${row["itemName"].orEmpty()}"
                            }
                        ) { _, row ->
                            when (activeReportId) {
                                "godown_stock_summary" -> GodownStockSummaryCard(row)
                                "godown_stock_details" -> GodownStockDetailCard(row)
                                "godown_transfer_register" -> GodownTransferRegisterCard(row)
                                "godown_sales_report", "godown_purchase_report" -> GodownVoucherLineCard(row)
                                else -> GodownStockSummaryCard(row)
                            }
                        }

                        item(key = "footer_note") {
                            GodownRegisterFooterNote(godownFooterNote(activeReportId, out.rows.size))
                        }
                    }
                }
            }
        }
    }

    // Material 3 DatePickerDialog for From / To Date
    activeDatePickerTarget?.let { target ->
        val currentIso = if (target == "FROM") draftFilters.startDate else draftFilters.endDate
        val initialMillis = remember(target, currentIso) { isoToUtcMillis(currentIso) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { activeDatePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = pickerState.selectedDateMillis?.let { utcMillisToIso(it) }
                        if (!picked.isNullOrBlank()) {
                            periodPreset = "Custom"
                            draftFilters = if (target == "FROM") {
                                draftFilters.copy(startDate = picked)
                            } else {
                                draftFilters.copy(endDate = picked)
                            }
                        }
                        activeDatePickerTarget = null
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = GdPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerTarget = null }) {
                    Text("Cancel", color = GdTextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun HeaderActionSquareButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bg: Color,
    border: Color,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun GodownFilterPanelCard(
    spec: GodownReportUiSpec,
    uiState: BuildXUiState,
    availableCategories: List<String>,
    draft: GodownReportFilterState,
    onDraftChange: (GodownReportFilterState) -> Unit,
    onPickFromDate: () -> Unit,
    onPickToDate: () -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    val godownOptions = remember(uiState.godowns) {
        listOf("ALL" to "All Godowns") + uiState.godowns.map { it.id to it.name }
    }
    val statusOptions = if (spec.usesTransferStatus) TransferStatusOptions else StockStatusOptions
    val categoryOptions = remember(availableCategories) {
        listOf("ALL" to "All Categories") + availableCategories.map { it to it }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("godown_report_filter_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Godown Selection + Stock/Transfer Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactDropdownField(
                    label = "Godown Selection",
                    selectedKey = draft.godownId,
                    options = godownOptions,
                    onSelect = { onDraftChange(draft.copy(godownId = it)) },
                    modifier = Modifier.weight(1f)
                )
                CompactDropdownField(
                    label = if (spec.usesTransferStatus) "Transfer Status" else "Stock Status",
                    selectedKey = draft.stockStatus,
                    options = statusOptions,
                    onSelect = { onDraftChange(draft.copy(stockStatus = it)) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 2: From Date + To Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactDateField(
                    label = "From Date",
                    isoDate = draft.startDate,
                    onClick = onPickFromDate,
                    modifier = Modifier.weight(1f)
                )
                CompactDateField(
                    label = "To Date",
                    isoDate = draft.endDate,
                    onClick = onPickToDate,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: Search Input
            CompactTextField(
                label = spec.searchLabel,
                value = draft.searchQuery,
                placeholder = spec.searchPlaceholder,
                leadingIcon = Icons.Rounded.Search,
                onValueChange = { onDraftChange(draft.copy(searchQuery = it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("godown_report_search_input")
            )

            // Row 4: Type/Category + Code/Doc Search
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (spec.usesGodownTypeInsteadOfCategory) {
                    CompactDropdownField(
                        label = "Type",
                        selectedKey = draft.godownType,
                        options = GodownTypeOptions,
                        onSelect = { onDraftChange(draft.copy(godownType = it)) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    CompactDropdownField(
                        label = "Category",
                        selectedKey = draft.category,
                        options = categoryOptions,
                        onSelect = { onDraftChange(draft.copy(category = it)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                CompactTextField(
                    label = spec.secondaryCodeLabel,
                    value = draft.codeOrDocQuery,
                    placeholder = spec.secondaryCodePlaceholder,
                    leadingIcon = null,
                    onValueChange = { onDraftChange(draft.copy(codeOrDocQuery = it)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("godown_report_code_input")
                )
            }

            // Row 5: Reset + Apply Filters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GdrBorder),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("godown_report_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdPrimary
                    )
                }
                Button(
                    onClick = onApply,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GdPrimary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("godown_report_apply_button")
                ) {
                    Text(
                        text = "Apply Filters",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactDropdownField(
    label: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first.equals(selectedKey, true) }?.second
        ?: options.firstOrNull()?.second
        ?: selectedKey

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = GdTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(GdrBg)
                    .border(1.dp, GdrBorder, RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = GdPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Select $label",
                    tint = GdTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = GdCard
            ) {
                options.forEach { (key, display) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = display,
                                fontSize = 12.sp,
                                fontWeight = if (key.equals(selectedKey, true)) FontWeight.Bold else FontWeight.Normal,
                                color = if (key.equals(selectedKey, true)) GdInfo else GdPrimary
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(key)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactDateField(
    label: String,
    isoDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = GdTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GdrBg)
                .border(1.dp, GdrBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isoDate.isBlank()) "Select Date" else formatGodownDisplayDate(isoDate),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (isoDate.isBlank()) GdTextMuted else GdPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = label,
                tint = GdTextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun CompactTextField(
    label: String,
    value: String,
    placeholder: String,
    leadingIcon: ImageVector?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = GdTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(GdrBg)
                .border(1.dp, GdrBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = GdTextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = GdTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdPrimary
                    ),
                    cursorBrush = SolidColor(GdPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ==================== PERIOD & EXPORT HELPERS ====================

private fun resolvePeriodRange(preset: String, fyLabel: String): Pair<String, String> {
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    val todayIso = isoFmt.format(cal.time)
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val parsedFyStart = Regex("(20\\d{2})").find(fyLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val fyStartYear = parsedFyStart ?: if (month >= 3) year else year - 1

    return when (preset) {
        "Full FY" -> "${fyStartYear}-04-01" to "${fyStartYear + 1}-03-31"
        "This Month" -> {
            val start = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            isoFmt.format(start.time) to todayIso
        }
        "Last Month" -> {
            val start = (cal.clone() as Calendar).apply {
                add(Calendar.MONTH, -1)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val end = (start.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
            isoFmt.format(start.time) to isoFmt.format(end.time)
        }
        "This Quarter" -> {
            val qStartMonth = (month / 3) * 3
            val start = (cal.clone() as Calendar).apply {
                set(Calendar.MONTH, qStartMonth)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            isoFmt.format(start.time) to todayIso
        }
        "Today" -> todayIso to todayIso
        "All Time" -> "" to ""
        else -> "${fyStartYear}-04-01" to todayIso
    }
}

private fun formatCellForExport(colKey: String, raw: String): String {
    val num = raw.toDoubleOrNull()
    return when (colKey) {
        "stockValue", "taxableAmount", "totalAmount" -> if (num != null) formatGodownInr(num) else raw
        "onHandQty", "reservedQty", "availableQty", "inTransitQty", "damagedQty", "totalQty", "receivedQty", "quantity" ->
            if (num != null) formatGodownQty(num) else raw
        "transferDate", "date" -> formatGodownDisplayDate(raw)
        else -> raw.ifBlank { "—" }
    }
}

private fun buildGodownKpiCards(reportId: String, output: GodownReportOutput): List<ReportKpiCard> {
    return when (reportId) {
        "godown_stock_summary" -> listOf(
            ReportKpiCard("ON-HAND QTY", "${formatGodownQty(output.totals["onHandQty"] ?: 0.0)} PCS", ReportKpiTone.NEUTRAL),
            ReportKpiCard("AVAILABLE QTY", "${formatGodownQty(output.totals["availableQty"] ?: 0.0)} PCS", ReportKpiTone.SKY),
            ReportKpiCard("STOCK VALUE", formatGodownInr(output.totals["stockValue"] ?: 0.0), ReportKpiTone.EMERALD)
        )
        "godown_stock_details" -> listOf(
            ReportKpiCard("ON-HAND QTY", "${formatGodownQty(output.totals["onHandQty"] ?: 0.0)} PCS", ReportKpiTone.NEUTRAL),
            ReportKpiCard("AVAILABLE QTY", "${formatGodownQty(output.totals["availableQty"] ?: 0.0)} PCS", ReportKpiTone.EMERALD)
        )
        "godown_transfer_register" -> listOf(
            ReportKpiCard("TRANSFER QTY", "${formatGodownQty(output.totals["transferQty"] ?: 0.0)} PCS", ReportKpiTone.NEUTRAL),
            ReportKpiCard("RECEIVED QTY", "${formatGodownQty(output.totals["receivedQty"] ?: 0.0)} PCS", ReportKpiTone.EMERALD)
        )
        "godown_sales_report" -> listOf(
            ReportKpiCard("INVOICES", "${(output.totals["docCount"] ?: 0.0).roundToLong()}", ReportKpiTone.SKY),
            ReportKpiCard("TOTAL QTY", "${formatGodownQty(output.totals["totalQty"] ?: 0.0)} PCS", ReportKpiTone.NEUTRAL),
            ReportKpiCard("TOTAL SALES", formatGodownInr(output.totals["totalAmount"] ?: 0.0), ReportKpiTone.EMERALD)
        )
        "godown_purchase_report" -> listOf(
            ReportKpiCard("BILLS", "${(output.totals["docCount"] ?: 0.0).roundToLong()}", ReportKpiTone.SKY),
            ReportKpiCard("TOTAL QTY", "${formatGodownQty(output.totals["totalQty"] ?: 0.0)} PCS", ReportKpiTone.NEUTRAL),
            ReportKpiCard("TOTAL PURCHASE", formatGodownInr(output.totals["totalAmount"] ?: 0.0), ReportKpiTone.EMERALD)
        )
        else -> emptyList()
    }
}

private fun buildGodownPdfDocument(
    uiState: BuildXUiState,
    spec: GodownReportUiSpec,
    output: GodownReportOutput,
    periodSummary: String,
    fyLabel: String
): GenericWindowsReportDoc {
    val headers = output.columns.map { it.label }
    val rows = output.rows.map { r ->
        output.columns.map { c -> formatCellForExport(c.key, r[c.key].orEmpty()) }
    }
    val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
    val fileDate = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    return GenericWindowsReportDoc(
        company = ReportCompanyHeader.from(uiState.activeCompany),
        badgeTitle = spec.headerTitle.uppercase(Locale.US),
        subtitle = "${uiState.activeCompany.name} • $fyLabel",
        periodLabel = periodSummary,
        generatedAt = stamp,
        kpiCards = buildGodownKpiCards(spec.id, output),
        headers = headers,
        rows = rows,
        footerLeft = "${uiState.activeCompany.name} • $fyLabel",
        footerRight = "Total Records: ${output.rows.size}",
        isLandscape = headers.size >= 6,
        fileBaseName = "${spec.fileSlug}_$fileDate"
    )
}

private fun buildGodownExcelPayload(
    uiState: BuildXUiState,
    spec: GodownReportUiSpec,
    output: GodownReportOutput,
    periodSummary: String
): ReportExportPayload {
    val headers = output.columns.map { it.label }
    val rows = output.rows.map { r ->
        output.columns.map { c -> formatCellForExport(c.key, r[c.key].orEmpty()) }
    }
    val kpis = buildGodownKpiCards(spec.id, output).map { it.label to it.value }
    return ReportExportPayload(
        title = spec.headerTitle,
        subtitle = "${uiState.activeCompany.name} • ${output.rows.size} records",
        companyName = uiState.activeCompany.name,
        periodLabel = periodSummary,
        kpiPairs = kpis,
        headers = headers,
        rows = rows
    )
}
