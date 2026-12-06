package com.example.ui.screens.reports

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.util.ItemDisplaySanitizer
import com.example.util.reports.ItemStockReportPdfBuilder
import com.example.util.reports.TransactionReportPdfEngine
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val StockAmberBg = Color(0xFFFFFBEB)
private val StockAmberDark = Color(0xFFB45309)

private enum class StockSummaryTab(val label: String) {
    ALL("All Items"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock"),
    CATEGORIES("By Category")
}

private enum class StockHealthState {
    IN_STOCK,
    LOW_STOCK,
    ZERO_STOCK,
    NEGATIVE_STOCK
}

private data class StockSummaryRow(
    val id: Long,
    val name: String,
    val category: String,
    val hsnCode: String,
    val unit: String,
    val quantity: Double,
    val salePrice: Double,
    val gstRate: Int,
    val reorderLevel: Double,
    val barcode: String,
    val stockValue: Double,
    val health: StockHealthState
)

private data class StockCategorySummary(
    val name: String,
    val itemCount: Int,
    val totalQty: Double,
    val totalValue: Double,
    val lowOrOutCount: Int
)

private data class StockSummaryComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val periodDisplay: String,
    val rows: List<StockSummaryRow>,
    val categories: List<String>,
    val categoryBreakdown: List<StockCategorySummary>
) {
    val totalItems: Int get() = rows.size
    val totalQty: Double get() = rows.sumOf { it.quantity }
    val totalValuation: Double get() = rows.sumOf { it.stockValue }
    val inStockCount: Int get() = rows.count { it.health == StockHealthState.IN_STOCK }
    val lowStockCount: Int get() = rows.count { it.health == StockHealthState.LOW_STOCK }
    val outOfStockCount: Int get() = rows.count { it.health == StockHealthState.ZERO_STOCK || it.health == StockHealthState.NEGATIVE_STOCK }
}

private fun formatStockQty(qty: Double): String {
    val safe = if (qty.isFinite()) qty else 0.0
    val absQty = kotlin.math.abs(safe)
    val sign = if (safe < -0.0001) "-" else ""
    return when {
        absQty >= 100_000.0 -> String.format(Locale.US, "%s%.1fL", sign, absQty / 100_000.0)
        absQty >= 10_000.0 -> String.format(Locale.US, "%s%.1fK", sign, absQty / 1_000.0)
        kotlin.math.abs(absQty - kotlin.math.round(absQty)) <= 0.0005 ->
            "$sign${com.example.viewmodel.formatIndianLong(kotlin.math.round(absQty).toLong())}"
        else -> formatDecimalQty(safe)
    }
}

private fun computeStockSummary(
    uiState: BuildXUiState,
    periodLabel: String,
    customStartIso: String,
    customEndIso: String
): StockSummaryComputed {
    val company = uiState.activeCompany
    val periodDisplay = formatItemStockPeriodBarText(periodLabel, customStartIso, customEndIso)

    val activeItems = uiState.stockItems.filter {
        !it.isDeleted && it.isActive && it.trackInventory && it.id !in uiState.inactiveItemIds && !it.isService
    }
    val valuationMethod = runCatching {
        org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
            .optString("stockValuationMethod", "FIFO")
    }.getOrDefault("FIFO")
    val fifoResult = if (uiState.stockMovements.isNotEmpty()) {
        com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(
            items = activeItems,
            movements = uiState.stockMovements,
            method = valuationMethod
        ).items.associateBy { it.itemId }
    } else {
        emptyMap()
    }
    val rows = activeItems.map { item ->
        val category = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val qty = if (item.stockQuantity.isFinite()) item.stockQuantity else item.quantity.toDouble()
        val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
        val barcode = item.barcode.ifBlank { uiState.itemBarcodes[item.id].orEmpty() }
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val unitCost = if (item.purchasePrice > 0.0 && item.purchasePrice.isFinite()) item.purchasePrice else item.salePrice.takeIf { it.isFinite() } ?: 0.0
        val rawValue = fifoResult[item.id]?.closingValue ?: (qty.coerceAtLeast(0.0) * unitCost)
        val stockValue = roundReportMoney(if (rawValue.isFinite()) rawValue else 0.0)
        val health = when {
            qty < -0.0001 -> StockHealthState.NEGATIVE_STOCK
            kotlin.math.abs(qty) <= 0.0001 -> StockHealthState.ZERO_STOCK
            qty <= reorder + 0.0001 -> StockHealthState.LOW_STOCK
            else -> StockHealthState.IN_STOCK
        }
        StockSummaryRow(
            id = item.id,
            name = item.name,
            category = category,
            hsnCode = item.hsnCode.ifBlank { "—" },
            unit = unit,
            quantity = qty,
            salePrice = unitCost,
            gstRate = item.gstRate,
            reorderLevel = reorder,
            barcode = barcode,
            stockValue = stockValue,
            health = health
        )
    }

    val distinctCategories = rows.map { it.category }.distinct().sorted()
    val categoryBreakdown = distinctCategories.map { cat ->
        val catRows = rows.filter { it.category == cat }
        StockCategorySummary(
            name = cat,
            itemCount = catRows.size,
            totalQty = catRows.sumOf { it.quantity },
            totalValue = roundReportMoney(catRows.sumOf { it.stockValue }),
            lowOrOutCount = catRows.count { it.health != StockHealthState.IN_STOCK }
        )
    }.sortedByDescending { it.totalValue }

    return StockSummaryComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = periodLabel,
        periodDisplay = periodDisplay,
        rows = rows,
        categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(distinctCategories),
        categoryBreakdown = categoryBreakdown
    )
}

private fun buildStockSummaryExportPayload(
    data: StockSummaryComputed,
    visibleRows: List<StockSummaryRow>,
    selectedCategory: String
): ReportExportPayload {
    return ReportExportPayload(
        title = "Stock Summary Report",
        subtitle = "${data.companyName} • ${data.periodDisplay} • $selectedCategory",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodDisplay,
        kpiPairs = listOf(
            "Total Items" to "${visibleRows.size} Items",
            "Total Quantity" to "${formatStockQty(visibleRows.sumOf { it.quantity })} Units",
            "Stock Valuation" to formatInrExact(visibleRows.sumOf { it.stockValue }),
            "Low / Out Stock" to "${visibleRows.count { it.health != StockHealthState.IN_STOCK }} Items"
        ),
        headers = listOf("Item Name", "Category", "HSN", "Qty", "Unit", "Rate", "GST %", "Stock Value", "Status"),
        rows = visibleRows.map { row ->
            val statusLabel = when (row.health) {
                StockHealthState.IN_STOCK -> "In Stock"
                StockHealthState.LOW_STOCK -> "Low Stock"
                StockHealthState.ZERO_STOCK -> "Out of Stock"
                StockHealthState.NEGATIVE_STOCK -> "Negative Stock"
            }
            listOf(
                row.name,
                row.category,
                row.hsnCode,
                formatDecimalQty(row.quantity),
                row.unit,
                formatInrExact(row.salePrice),
                "${row.gstRate}%",
                formatInrExact(row.stockValue),
                statusLabel
            )
        }
    )
}

@Composable
fun StockSummaryReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(StockSummaryTab.ALL) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedItems = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        uiState.itemBarcodes,
        uiState.stockMovements,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeStockSummary(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val categoryScopedRows = remember(computed.rows, selectedCategory) {
        if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) computed.rows
        else computed.rows.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(categoryScopedRows, activeTab, queryLower) {
        categoryScopedRows.filter { row ->
            val matchesTab = when (activeTab) {
                StockSummaryTab.ALL, StockSummaryTab.CATEGORIES -> true
                StockSummaryTab.LOW_STOCK -> row.health == StockHealthState.LOW_STOCK
                StockSummaryTab.OUT_OF_STOCK -> row.health == StockHealthState.ZERO_STOCK || row.health == StockHealthState.NEGATIVE_STOCK
            }
            val matchesQuery = if (queryLower.isEmpty()) true else {
                row.name.lowercase(Locale.getDefault()).contains(queryLower) ||
                    row.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    row.hsnCode.lowercase(Locale.getDefault()).contains(queryLower) ||
                    row.barcode.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesTab && matchesQuery
        }
    }

    val activeFilterCount = listOf(
        selectedPeriod != "This Month",
        !ItemDisplaySanitizer.isAllItemCategories(selectedCategory),
        activeTab != StockSummaryTab.ALL,
        searchQuery.isNotBlank()
    ).count { it }

    val visibleQty = filteredRows.sumOf { it.quantity }
    val visibleValuation = filteredRows.sumOf { it.stockValue }
    val visibleInStock = filteredRows.count { it.health == StockHealthState.IN_STOCK }
    val visibleLowOrOut = filteredRows.count { it.health != StockHealthState.IN_STOCK }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = ItemStockReportPdfBuilder.buildStockSummaryDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        statusTab = activeTab.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary PDF saved") }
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
                    val payload = buildStockSummaryExportPayload(computed, filteredRows, selectedCategory)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open Excel stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary Excel exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Stock Summary",
            companyName = computed.companyName,
            periodLabel = formatItemStockHeaderPeriodPill(selectedPeriod, customStartIso, customEndIso),
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    statusTab = activeTab.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("BuildX_Stock_Summary_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    statusTab = activeTab.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    statusTab = activeTab.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.printDocument(context, doc)
                    .onFailure { onShowFeedback("Print failed: ${it.message ?: "Unknown error"}") }
            },
            fyLabel = computed.fyLabel
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ItemStockFilterBar(
                    periodText = computed.periodDisplay,
                    activeFilterCount = activeFilterCount,
                    onOpenFilters = { showFilterSheet = true }
                )
            }

            item {
                ItemStockSummaryCard(
                    title = "Stock Valuation Summary",
                    badgeText = "${filteredRows.size} Items",
                    tiles = listOf(
                        ItemStockKpiTile("Total Qty", "${formatStockQty(visibleQty)}", ItemStockKpiTone.SLATE),
                        ItemStockKpiTile("Valuation", formatInrCompactMetric(visibleValuation), ItemStockKpiTone.AMBER),
                        ItemStockKpiTile("In Stock", "$visibleInStock", ItemStockKpiTone.EMERALD),
                        ItemStockKpiTile("Low / Out", "$visibleLowOrOut", ItemStockKpiTone.ROSE)
                    )
                )
            }

            item {
                ReportRegisterSectionTitle(
                    title = if (activeTab == StockSummaryTab.CATEGORIES) "Category Valuation Register" else "Detailed Stock Register",
                    rightCaption = if (activeTab == StockSummaryTab.CATEGORIES) {
                        "${computed.categoryBreakdown.size} Categories"
                    } else {
                        "${filteredRows.size} Items"
                    }
                )
            }

            if (activeTab == StockSummaryTab.CATEGORIES) {
                if (computed.categoryBreakdown.isEmpty()) {
                    item {
                        ReportEmptyCard(
                            title = "No stock categories match filters",
                            subtitle = "Try resetting filters or changing the date period."
                        )
                    }
                } else {
                    items(computed.categoryBreakdown, key = { "cat_${it.name}" }) { cat ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedCategory = cat.name
                                    activeTab = StockSummaryTab.ALL
                                }
                                .testTag("stock_category_card_${cat.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = cat.name,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TxInk
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ReportPillTag("${cat.itemCount} Items", TxSurfaceSoft, TxMuted)
                                        ReportPillTag("${formatStockQty(cat.totalQty)} Units", TxEmeraldBg, TxEmeraldDark)
                                        if (cat.lowOrOutCount > 0) {
                                            ReportPillTag("${cat.lowOrOutCount} Alerts", StockAmberBg, StockAmberDark)
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatInrExact(cat.totalValue),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = TxSkyDark
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = TxMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No stock items match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
                }
            } else {
                items(filteredRows, key = { it.id }) { row ->
                    val isExpanded = expandedItems[row.id] == true
                    StockSummaryItemCard(
                        row = row,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedItems.clear()
                            } else {
                                expandedItems.clear()
                                expandedItems[row.id] = true
                            }
                        }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        val productOptions = remember(uiState.stockItems, uiState.itemCategories) {
            buildReportProductOptions(uiState.stockItems, uiState.itemCategories)
        }
        ItemStockFilterBottomSheet(
            reportTitle = "Stock Summary",
            subtitle = "Refine period, category, and stock status scope",
            searchPlaceholder = "Search product name, HSN, category, barcode...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = "This Month",
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categories,
            initialCategory = selectedCategory,
            availableProducts = productOptions,
            extraSections = listOf(
                ItemStockFilterSection(
                    key = "status",
                    label = "STOCK STATUS VIEW",
                    options = StockSummaryTab.entries.map { it.label },
                    selected = activeTab.label,
                    defaultValue = StockSummaryTab.ALL.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { res ->
                searchQuery = res.searchQuery
                selectedPeriod = res.periodPreset
                customStartIso = res.customStartIso
                customEndIso = res.customEndIso
                selectedCategory = res.category
                val statusLabel = res.extras["status"] ?: StockSummaryTab.ALL.label
                activeTab = StockSummaryTab.entries.firstOrNull { it.label == statusLabel } ?: StockSummaryTab.ALL
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun StockSummaryItemCard(
    row: StockSummaryRow,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val qtyPillBg = when (row.health) {
        StockHealthState.IN_STOCK -> TxEmeraldBg
        StockHealthState.LOW_STOCK -> StockAmberBg
        StockHealthState.ZERO_STOCK -> TxSurfaceSoft
        StockHealthState.NEGATIVE_STOCK -> TxRoseBg
    }
    val qtyPillText = when (row.health) {
        StockHealthState.IN_STOCK -> TxEmeraldDark
        StockHealthState.LOW_STOCK -> StockAmberDark
        StockHealthState.ZERO_STOCK -> TxMuted
        StockHealthState.NEGATIVE_STOCK -> TxRoseDark
    }
    val valueTextColor = when (row.health) {
        StockHealthState.NEGATIVE_STOCK -> TxRoseDark
        StockHealthState.ZERO_STOCK -> TxInk
        else -> TxSkyDark
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .testTag("stock_summary_item_${row.id}")
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = row.name,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = TxInk
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Current Stock:",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = qtyPillBg
                    ) {
                        Text(
                            text = "${formatDecimalQty(row.quantity)} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = qtyPillText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Stock Value:",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.stockValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = valueTextColor
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Category: ${row.category}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = TxInk
                            )
                            Text(
                                text = "Rate: ${formatInrExact(row.salePrice)} / ${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TxSkyDark
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "HSN: ${row.hsnCode} • GST: ${row.gstRate}%",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                            Text(
                                text = "Reorder Alert: ≤ ${formatDecimalQty(row.reorderLevel)}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                        if (row.barcode.isNotBlank()) {
                            Text(
                                text = "Barcode: ${row.barcode}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
