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
    val stockQty: Double,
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

private fun readConfiguredExpiryAlertDays(extraSettingsJson: String): Int {
    return runCatching {
        val raw = org.json.JSONObject(extraSettingsJson.ifBlank { "{}" })
            .optString("expiryAlertDays", "30")
            .trim()
        raw.toIntOrNull()?.coerceIn(1, 365) ?: 30
    }.getOrDefault(30)
}

private fun computeBatchExpiryReport(
    uiState: BuildXUiState,
    alertThresholdDays: Int,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): ExpiryManagementComputed {
    val company = uiState.activeCompany
    val activeFyLabel = resolveActiveFyLabel(uiState.activeFirmSettings)
    val stockById = uiState.stockItems.filter { !it.isDeleted }.associateBy { it.id }
    val voucherById = uiState.vouchers.associateBy { it.id }
    val todayMillis = System.currentTimeMillis()
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val normPreset = normalizeItemStockPreset(periodPreset)
    val periodDisplay = formatItemStockHeaderPeriodPill(normPreset, customStartIso, customEndIso)

    data class BatchAcc(
        val itemId: Long,
        var itemName: String,
        val batchNumber: String,
        var expDateIso: String,
        var expMillis: Long,
        var mfgDateLabel: String = "—",
        var unit: String,
        var itemCode: String,
        var inwardQty: Double = 0.0,
        var outwardQty: Double = 0.0,
        var unitRate: Double = 0.0,
        var supplierName: String = "Opening Stock"
    )

    val batchMap = linkedMapOf<String, BatchAcc>()

    // Pass 1: Seed batches from inward purchase / credit-note / opening lines that carry an expiry date
    uiState.voucherLineItems.forEach { line ->
        val voucher = voucherById[line.voucherId]
        if (voucher != null && !isValidReportVoucher(voucher)) return@forEach
        val item = stockById[line.itemId]
        if (line.itemId > 0L && item == null) return@forEach

        val vType = voucher?.voucherType
        val isInward = vType == null ||
            vType == com.example.data.VoucherType.PURCHASE ||
            vType == com.example.data.VoucherType.CREDIT_NOTE
        if (!isInward || line.expDate.isBlank()) return@forEach

        val isoExp = com.example.domain.DateAndSeriesUtils.toIsoDate(line.expDate)
        val parsedExp = runCatching { isoFmt.parse(isoExp) }.getOrNull() ?: return@forEach
        val batchNo = line.batchNo.trim().ifBlank { "BATCH-${line.id}" }
        val key = "${line.itemId}_${batchNo.uppercase(Locale.US)}"
        val safeQty = abs((line.qty.takeIf { it.isFinite() } ?: 0.0) + (line.freeQty.takeIf { it.isFinite() } ?: 0.0))
        val lineRate = line.rate.takeIf { it > 0.0 && it.isFinite() }
            ?: item?.purchasePrice?.takeIf { it > 0.0 && it.isFinite() }
            ?: 0.0
        val supplier = if (vType == com.example.data.VoucherType.PURCHASE) {
            voucher.partyName.ifBlank { "Purchase Supplier" }
        } else {
            "Opening Stock"
        }

        val acc = batchMap.getOrPut(key) {
            BatchAcc(
                itemId = line.itemId,
                itemName = line.itemName.ifBlank { item?.name ?: "Item #${line.itemId}" },
                batchNumber = batchNo,
                expDateIso = isoExp,
                expMillis = parsedExp.time,
                unit = line.unit.ifBlank { item?.unit ?: "PCS" }.uppercase(Locale.US),
                itemCode = line.itemCode.ifBlank { item?.itemCode.orEmpty() },
                unitRate = lineRate,
                supplierName = supplier
            )
        }
        acc.inwardQty += safeQty
        if (lineRate > 0.0 && acc.unitRate <= 0.0) acc.unitRate = lineRate
        if (vType == com.example.data.VoucherType.PURCHASE && voucher.partyName.isNotBlank()) {
            acc.supplierName = voucher.partyName
        }
    }

    // Pass 2: Deduct outward consumption (SALE / DEBIT_NOTE / DELIVERY_CHALLAN) against matching batches
    uiState.voucherLineItems.forEach { line ->
        val voucher = voucherById[line.voucherId] ?: return@forEach
        if (!isValidReportVoucher(voucher)) return@forEach
        val isOutward = voucher.voucherType == com.example.data.VoucherType.SALE ||
            voucher.voucherType == com.example.data.VoucherType.DEBIT_NOTE ||
            voucher.voucherType == com.example.data.VoucherType.DELIVERY_CHALLAN
        if (!isOutward || line.batchNo.isBlank()) return@forEach

        val key = "${line.itemId}_${line.batchNo.trim().uppercase(Locale.US)}"
        val acc = batchMap[key] ?: return@forEach
        val safeQty = abs((line.qty.takeIf { it.isFinite() } ?: 0.0) + (line.freeQty.takeIf { it.isFinite() } ?: 0.0))
        acc.outwardQty += safeQty
    }

    val batches = batchMap.values.mapNotNull { acc ->
        val remainingQty = (acc.inwardQty - acc.outwardQty).coerceAtLeast(0.0)
        if (remainingQty <= 0.0001) return@mapNotNull null

        // For active FY or All Time, include all on-hand batches; for narrower presets / Custom Range, filter by expiry date
        val showAllBatches = normPreset.equals(activeFyLabel, ignoreCase = true) ||
            normPreset.equals("All Time", ignoreCase = true)
        if (!showAllBatches && !matchesItemStockDate(acc.expDateIso, normPreset, customStartIso, customEndIso)) {
            return@mapNotNull null
        }

        val item = stockById[acc.itemId]
        val daysRem = ((acc.expMillis - todayMillis) / 86_400_000L).toInt()
        val status = when {
            daysRem < 0 -> BatchExpiryStatus.EXPIRED
            daysRem <= alertThresholdDays -> BatchExpiryStatus.EXPIRING_SOON
            else -> BatchExpiryStatus.VALID
        }
        val unitRate = item?.purchasePrice?.takeIf { it > 0.0 && it.isFinite() } ?: acc.unitRate
        val cat = item?.category?.takeIf { it.isNotBlank() }
            ?: item?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
            ?: "General"
        val sku = ItemDisplaySanitizer.sanitizeDisplaySku(
            acc.itemCode.ifBlank { item?.itemCode.orEmpty() },
            item?.serverId
        ) ?: "SKU-${acc.itemId}"

        BatchExpiryRecord(
            batchKey = "${acc.itemId}_${acc.batchNumber}",
            itemId = acc.itemId,
            itemName = acc.itemName,
            category = cat,
            skuCode = sku,
            batchNumber = acc.batchNumber,
            mfgDateLabel = acc.mfgDateLabel,
            expDateLabel = dateFmt.format(java.util.Date(acc.expMillis)),
            expDateIso = acc.expDateIso,
            daysRemaining = daysRem,
            stockQty = remainingQty,
            unit = acc.unit,
            stockValue = roundReportMoney(remainingQty * unitRate),
            warehouseSlot = "Main Store",
            supplierName = acc.supplierName,
            status = status
        )
    }.sortedBy { it.daysRemaining }

    val categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values + stockById.values.map { it.category } + batches.map { it.category }
    )

    return ExpiryManagementComputed(
        companyName = company.name,
        fyLabel = activeFyLabel,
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
    val atRiskVal = roundReportMoney(expired.sumOf { it.stockValue } + expiring.sumOf { it.stockValue })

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
                "${formatDecimalQty(b.stockQty)} ${b.unit}",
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

    val defaultFyLabel = remember(uiState.activeFirmSettings.financialYearLabel) {
        resolveActiveFyLabel(uiState.activeFirmSettings)
    }
    val configuredAlertDays = remember(uiState.activeFirmSettings.extraSettingsJson) {
        readConfiguredExpiryAlertDays(uiState.activeFirmSettings.extraSettingsJson)
    }
    var selectedPeriod by remember(defaultFyLabel) { mutableStateOf(defaultFyLabel) }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var alertThresholdDays by remember(configuredAlertDays) { mutableIntStateOf(configuredAlertDays) }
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
        defaultFyLabel,
        selectedCategory,
        selectedTab,
        alertThresholdDays,
        configuredAlertDays,
        sortMode
    ) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != defaultFyLabel) count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (selectedTab != BatchStatusTab.ALL) count++
        if (alertThresholdDays != configuredAlertDays) count++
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

    val thresholdOptions = remember(configuredAlertDays) {
        (listOf(15, 30, 60, 90, configuredAlertDays).distinct().sorted()).map { "$it Days" }
    }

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
        val productOptions = remember(uiState.stockItems, uiState.itemCategories) {
            buildReportProductOptions(uiState.stockItems, uiState.itemCategories)
        }
        ItemStockFilterBottomSheet(
            reportTitle = "Expiry & Batch Alerts",
            subtitle = "Refine expiry date range, categories, status, and alert window",
            searchPlaceholder = "Search product name, SKU, batch no, or category...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = defaultFyLabel,
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categoryOptions,
            initialCategory = selectedCategory,
            availableProducts = productOptions,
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
                    defaultValue = "$configuredAlertDays Days"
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
                    ?: configuredAlertDays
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
                            text = "${formatDecimalQty(batch.stockQty)} ${batch.unit}",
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
