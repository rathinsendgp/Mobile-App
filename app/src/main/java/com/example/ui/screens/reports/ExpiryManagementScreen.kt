package com.example.ui.screens.reports

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.util.ItemDisplaySanitizer
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

private enum class BatchExpiryStatus {
    EXPIRED,
    EXPIRING_SOON,
    VALID
}

private enum class BatchStatusTab(val label: String) {
    ALL("All"),
    EXPIRED("Expired"),
    EXPIRING_SOON("Expiring Soon"),
    VALID("Valid")
}

private enum class ExpirySortMode(val label: String) {
    URGENCY("Most Urgent"),
    VALUE("Highest Value")
}

private data class BatchExpiryRecord(
    val batchKey: String,
    val itemId: Long,
    val itemName: String,
    val category: String,
    val skuCode: String,
    val batchNumber: String,
    val mfgDateLabel: String,
    val expDateLabel: String,
    val expDateIso: String,
    val daysRemaining: Int,
    val stockQty: Int,
    val unit: String,
    val stockValue: Double,
    val warehouseSlot: String,
    val supplierName: String,
    val status: BatchExpiryStatus
)

private data class ExpiryManagementComputed(
    val companyName: String,
    val fyLabel: String,
    val alertThresholdDays: Int,
    val periodLabel: String,
    val batches: List<BatchExpiryRecord>,
    val categoryOptions: List<String>
)

private fun computeBatchExpiryReport(
    uiState: BuildXUiState,
    alertThresholdDays: Int,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): ExpiryManagementComputed {
    val company = uiState.activeCompany
    val stockById = uiState.stockItems.associateBy { it.id }
    val voucherById = uiState.vouchers.associateBy { it.id }
    val todayMillis = System.currentTimeMillis()
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
    val normPreset = normalizeItemStockPreset(periodPreset)
    val periodDisplay = formatItemStockHeaderPeriodPill(normPreset, customStartIso, customEndIso)

    // Aggregate ONLY real batch/expiry lines recorded in Room VoucherLineItemEntity
    val realBatchLines = uiState.voucherLineItems.filter { it.expDate.isNotBlank() }
    val batches = realBatchLines.mapNotNull { line ->
        val voucher = voucherById[line.voucherId]
        if (voucher != null && (voucher.isDeleted || voucher.status.equals("CANCELLED", true))) return@mapNotNull null
        val item = stockById[line.itemId]
        val isoExp = com.example.domain.DateAndSeriesUtils.toIsoDate(line.expDate)
        val parsedExp = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoExp) }.getOrNull()
            ?: return@mapNotNull null

        // For FY 2026-27 (default full view), include all active batches; for narrower presets / Custom Range, filter by expiry date
        if (normPreset != "FY 2026-27" && !matchesItemStockDate(isoExp, normPreset, customStartIso, customEndIso)) {
            return@mapNotNull null
        }

        val daysRem = ((parsedExp.time - todayMillis) / 86_400_000L).toInt()
        val status = when {
            daysRem < 0 -> BatchExpiryStatus.EXPIRED
            daysRem <= alertThresholdDays -> BatchExpiryStatus.EXPIRING_SOON
            else -> BatchExpiryStatus.VALID
        }
        val qty = (item?.quantity ?: line.qty.toInt()).coerceAtLeast(0)
        val unitRate = if ((item?.purchasePrice ?: 0.0) > 0.0) item!!.purchasePrice else line.rate
        val batchNo = line.batchNo.ifBlank { "BATCH-${line.id}" }
        val cat = item?.category?.ifBlank { "General" }
            ?: item?.let { uiState.itemCategories[it.id] }?.ifBlank { "General" }
            ?: "General"
        val sku = ItemDisplaySanitizer.sanitizeDisplaySku(
            line.itemCode.ifBlank { item?.itemCode.orEmpty() },
            item?.serverId
        ) ?: "SKU-${line.itemId}"
        BatchExpiryRecord(
            batchKey = "${line.itemId}_${batchNo}_${line.id}",
            itemId = line.itemId,
            itemName = line.itemName,
            category = cat,
            skuCode = sku,
            batchNumber = batchNo,
            mfgDateLabel = "—",
            expDateLabel = dateFmt.format(parsedExp),
            expDateIso = isoExp,
            daysRemaining = daysRem,
            stockQty = qty,
            unit = line.unit.uppercase(Locale.US).ifBlank { "PCS" },
            stockValue = qty * unitRate,
            warehouseSlot = "Main Store",
            supplierName = voucher?.partyName ?: "Opening Stock",
            status = status
        )
    }.distinctBy { "${it.itemId}_${it.batchNumber}" }.sortedBy { it.daysRemaining }

    val categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values + uiState.stockItems.map { it.category } + batches.map { it.category }
    )

    return ExpiryManagementComputed(
        companyName = company.name,
        fyLabel = "FY ${uiState.activeFirmSettings.financialYearLabel}",
        alertThresholdDays = alertThresholdDays,
        periodLabel = periodDisplay,
        batches = batches,
        categoryOptions = categories
    )
}

private fun buildExpiryReportExportPayload(
    data: ExpiryManagementComputed,
    rows: List<BatchExpiryRecord>
): ReportExportPayload {
    val expired = rows.filter { it.status == BatchExpiryStatus.EXPIRED }
    val expiring = rows.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }
    val valid = rows.filter { it.status == BatchExpiryStatus.VALID }
    val atRiskVal = expired.sumOf { it.stockValue } + expiring.sumOf { it.stockValue }

    return ReportExportPayload(
        title = "Expiry Management & Batch Alerts",
        subtitle = "${data.companyName} • ${data.periodLabel} • ${data.alertThresholdDays}-Day Alert Policy",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = "${data.periodLabel} • ≤ ${data.alertThresholdDays}d Alert",
        kpiPairs = listOf(
            "Tracked Batches" to "${rows.size} (${valid.size} Valid)",
            "Already Expired" to "${expired.size} (${formatInrExact(expired.sumOf { it.stockValue })})",
            "Expiring Soon" to "${expiring.size} (${formatInrExact(expiring.sumOf { it.stockValue })})",
            "Total At-Risk Value" to formatInrExact(atRiskVal)
        ),
        headers = listOf(
            "Item Name",
            "Category",
            "Batch No.",
            "MFG Date",
            "EXP Date",
            "Status",
            "Days Left",
            "Stock Qty",
            "Value"
        ),
        rows = rows.map { b ->
            val statusStr = when (b.status) {
                BatchExpiryStatus.EXPIRED -> "Expired"
                BatchExpiryStatus.EXPIRING_SOON -> "Expiring Soon"
                BatchExpiryStatus.VALID -> "Valid"
            }
            listOf(
                b.itemName,
                b.category,
                b.batchNumber,
                b.mfgDateLabel,
                b.expDateLabel,
                statusStr,
                "${b.daysRemaining}d",
                "${b.stockQty} ${b.unit}",
                formatInrExact(b.stockValue)
            )
        }
    )
}

@Composable
fun ExpiryManagementScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("FY 2026-27") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var alertThresholdDays by remember { mutableIntStateOf(30) }
    var selectedTab by remember { mutableStateOf(BatchStatusTab.ALL) }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var sortMode by remember { mutableStateOf(ExpirySortMode.URGENCY) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedBatches = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.stockAdjustments,
        uiState.vouchers,
        uiState.voucherLineItems,
        alertThresholdDays,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeBatchExpiryReport(uiState, alertThresholdDays, selectedPeriod, customStartIso, customEndIso)
    }

    LaunchedEffect(computed.batches.firstOrNull()?.batchKey) {
        val firstKey = computed.batches.firstOrNull()?.batchKey
        if (firstKey != null && expandedBatches.isEmpty()) {
            expandedBatches[firstKey] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())

    val scopedBatches = remember(computed.batches, selectedCategory, queryLower) {
        computed.batches.filter { b ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                b.category.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                b.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.batchNumber.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.skuCode.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.category.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesSearch
        }
    }

    val expiredCount = scopedBatches.count { it.status == BatchExpiryStatus.EXPIRED }
    val expiringSoonCount = scopedBatches.count { it.status == BatchExpiryStatus.EXPIRING_SOON }
    val validCount = scopedBatches.count { it.status == BatchExpiryStatus.VALID }

    val expiredValue = scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRED }.sumOf { it.stockValue }
    val expiringSoonValue = scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }.sumOf { it.stockValue }
    val totalAtRiskValue = expiredValue + expiringSoonValue

    val filteredBatches = remember(scopedBatches, selectedTab, sortMode) {
        val tabFiltered = when (selectedTab) {
            BatchStatusTab.ALL -> scopedBatches
            BatchStatusTab.EXPIRED -> scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRED }
            BatchStatusTab.EXPIRING_SOON -> scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }
            BatchStatusTab.VALID -> scopedBatches.filter { it.status == BatchExpiryStatus.VALID }
        }
        when (sortMode) {
            ExpirySortMode.URGENCY -> tabFiltered.sortedBy { it.daysRemaining }
            ExpirySortMode.VALUE -> tabFiltered.sortedByDescending { it.stockValue }
        }
    }

    val activeFilterCount = remember(
        searchQuery,
        selectedPeriod,
        selectedCategory,
        selectedTab,
        alertThresholdDays,
        sortMode
    ) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != "FY 2026-27") count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (selectedTab != BatchStatusTab.ALL) count++
        if (alertThresholdDays != 30) count++
        if (sortMode != ExpirySortMode.URGENCY) count++
        count
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val periodSlug = computed.periodLabel.replace(Regex("[^A-Za-z0-9]+"), "_")

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildExpiryReportExportPayload(computed, filteredBatches)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Expiry Management Report saved as PDF") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildExpiryReportExportPayload(computed, filteredBatches)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Expiry Management Report exported as Excel (CSV)") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val thresholdOptions = listOf("15 Days", "30 Days", "60 Days", "90 Days")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Expiry & Batch Alerts",
            companyName = computed.companyName,
            periodLabel = computed.periodLabel,
            onBack = onBack,
            onExportPdf = { pdfLauncher.launch("Expiry_Batch_Alerts_${periodSlug}_${alertThresholdDays}d.pdf") },
            onExportExcel = { excelLauncher.launch("Expiry_Batch_Alerts_${periodSlug}_${alertThresholdDays}d.xlsx") },
            onShare = {
                shareReportPdfPayload(
                    context = context,
                    fileBaseName = "Expiry_Batch_Alerts_${periodSlug}_${alertThresholdDays}d",
                    payload = buildExpiryReportExportPayload(computed, filteredBatches),
                    onFeedback = onShowFeedback
                )
            },
            onPrint = {
                printReportPayload(context, buildExpiryReportExportPayload(computed, filteredBatches), onShowFeedback)
            },
            fyLabel = computed.fyLabel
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
                    .widthIn(max = 680.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("expiry_mgmt_list"),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = bottomNavInset + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "expiry_header_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ItemStockFilterBar(
                            periodText = formatItemStockPeriodBarText(selectedPeriod, customStartIso, customEndIso),
                            activeFilterCount = activeFilterCount,
                            onOpenFilters = { showFilterSheet = true }
                        )

                        val batchWord = if (scopedBatches.size == 1) "Batch" else "Batches"
                        ItemStockSummaryCard(
                            title = "Batch Expiry Summary",
                            badgeText = "${scopedBatches.size} $batchWord",
                            tiles = listOf(
                                ItemStockKpiTile(
                                    label = "Expired",
                                    value = "$expiredCount",
                                    tone = ItemStockKpiTone.ROSE
                                ),
                                ItemStockKpiTile(
                                    label = "Expiring",
                                    value = "$expiringSoonCount",
                                    tone = ItemStockKpiTone.AMBER
                                ),
                                ItemStockKpiTile(
                                    label = "Valid",
                                    value = "$validCount",
                                    tone = ItemStockKpiTone.EMERALD
                                ),
                                ItemStockKpiTile(
                                    label = "At-Risk",
                                    value = formatInrCompactMetric(totalAtRiskValue),
                                    tone = ItemStockKpiTone.SLATE
                                )
                            )
                        )

                        ReportRegisterSectionTitle(
                            title = "Batch Expiry Register",
                            rightCaption = "${filteredBatches.size} ${if (filteredBatches.size == 1) "Batch" else "Batches"}"
                        )
                    }
                }

                if (filteredBatches.isEmpty()) {
                    item(key = "empty_state") {
                        ReportEmptyCard(
                            title = "No expiry batches match filters",
                            subtitle = "Try resetting filters or changing the expiry date range."
                        )
                    }
                } else {
                    items(filteredBatches, key = { it.batchKey }) { batch ->
                        val isExpanded = expandedBatches[batch.batchKey] == true
                        BatchExpiryCard(
                            batch = batch,
                            isExpanded = isExpanded,
                            onToggleExpand = { expandedBatches[batch.batchKey] = !isExpanded }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ItemStockFilterBottomSheet(
            reportTitle = "Expiry & Batch Alerts",
            subtitle = "Refine expiry date range, categories, status, and alert window",
            searchPlaceholder = "Search item name, SKU, batch no, or category...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = "FY 2026-27",
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categoryOptions,
            initialCategory = selectedCategory,
            extraSections = listOf(
                ItemStockFilterSection(
                    key = "status",
                    label = "EXPIRY STATUS",
                    options = BatchStatusTab.entries.map { it.label },
                    selected = selectedTab.label,
                    defaultValue = BatchStatusTab.ALL.label
                ),
                ItemStockFilterSection(
                    key = "alert_window",
                    label = "ALERT WINDOW",
                    options = thresholdOptions,
                    selected = "$alertThresholdDays Days",
                    defaultValue = "30 Days"
                ),
                ItemStockFilterSection(
                    key = "sort",
                    label = "SORT BY",
                    options = ExpirySortMode.entries.map { it.label },
                    selected = sortMode.label,
                    defaultValue = ExpirySortMode.URGENCY.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { result ->
                searchQuery = result.searchQuery
                selectedPeriod = result.periodPreset
                customStartIso = result.customStartIso
                customEndIso = result.customEndIso
                selectedCategory = result.category
                selectedTab = BatchStatusTab.entries.firstOrNull {
                    it.label == result.extras["status"]
                } ?: BatchStatusTab.ALL
                alertThresholdDays = result.extras["alert_window"]
                    ?.substringBefore(" ")
                    ?.toIntOrNull()
                    ?: 30
                sortMode = ExpirySortMode.entries.firstOrNull {
                    it.label == result.extras["sort"]
                } ?: ExpirySortMode.URGENCY
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun BatchExpiryCard(
    batch: BatchExpiryRecord,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val cardBorder = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseBorder
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBorder
        BatchExpiryStatus.VALID -> TxBorder
    }

    val statusPillText = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> "Expired ${abs(batch.daysRemaining)}d Ago"
        BatchExpiryStatus.EXPIRING_SOON -> "${batch.daysRemaining}d Remaining"
        BatchExpiryStatus.VALID -> "${batch.daysRemaining}d (Valid)"
    }
    val statusPillBg = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseBg
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBg
        BatchExpiryStatus.VALID -> TxEmeraldBg
    }
    val statusPillFg = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseDark
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
        BatchExpiryStatus.VALID -> TxEmeraldDark
    }
    val statusSubLabel = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> "${batch.daysRemaining}d Overdue"
        BatchExpiryStatus.EXPIRING_SOON -> "Expiring Soon"
        BatchExpiryStatus.VALID -> "Normal"
    }

    val valueLabel = if (batch.status == BatchExpiryStatus.VALID) "Value:" else "At-Risk:"
    val valueColor = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseDark
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
        BatchExpiryStatus.VALID -> TxEmeraldDark
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expiry_batch_card_${batch.batchKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = batch.itemName,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        color = TxInk
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder)
                        ) {
                            Text(
                                text = batch.category,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxInkSub,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                            )
                        }
                        Text(
                            text = "${batch.skuCode} • ${batch.batchNumber}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ReportPillTag(statusPillText, statusPillBg, statusPillFg)
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MFG: ${batch.mfgDateLabel}  |  EXP: ${batch.expDateLabel}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxInkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = statusSubLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = statusPillFg,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Stock:",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "${batch.stockQty} ${batch.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (batch.status == BatchExpiryStatus.EXPIRED) TxRoseDark else TxInk
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = valueLabel,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(batch.stockValue),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = valueColor
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HorizontalDivider(color = TxBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Warehouse: ${batch.warehouseSlot}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Supplier: ${batch.supplierName}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val actionText = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> "Action: Move batch to quarantine or process stock write-off."
                        BatchExpiryStatus.EXPIRING_SOON -> "Action: Prioritize FEFO dispatch or apply clearance discount."
                        BatchExpiryStatus.VALID -> "Status: Healthy shelf life — continue standard FEFO rotation."
                    }
                    val actionBg = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseBg
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBg
                        BatchExpiryStatus.VALID -> TxEmeraldBg
                    }
                    val actionBorder = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseBorder
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBorder
                        BatchExpiryStatus.VALID -> TxEmeraldBorder
                    }
                    val actionFg = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseDark
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
                        BatchExpiryStatus.VALID -> TxEmeraldDark
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = actionBg,
                        border = BorderStroke(1.dp, actionBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = actionText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = actionFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isExpanded) "Hide Details" else "View Details",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = if (isExpanded) TxSkyDark else TxInkSub
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Hide details" else "View details",
                    tint = if (isExpanded) TxSkyDark else TxMuted,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(17.dp)
                )
            }
        }
    }
}
