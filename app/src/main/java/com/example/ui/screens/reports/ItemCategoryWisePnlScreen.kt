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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherType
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

private val CatPnlAmberDark = Color(0xFFB45309)

private enum class CatPnlSortMode(val label: String) {
    MARGIN("Highest Margin %"),
    PROFIT("Highest Profit"),
    SALES("Highest Sales")
}

private data class CatPnlChildItem(
    val itemName: String,
    val unit: String,
    val qtySold: Double,
    val netSales: Double,
    val cogs: Double
) {
    val grossProfit: Double get() = roundReportMoney(netSales - cogs)
    val marginPct: Double get() = if (kotlin.math.abs(netSales) > 0.0001) (grossProfit / netSales) * 100.0 else 0.0
}

private data class CategoryPnlRow(
    val categoryName: String,
    val distinctItemsCount: Int,
    val totalQtySold: Double,
    val grossSales: Double,
    val discountGiven: Double,
    val salesReturns: Double,
    val netSales: Double,
    val cogs: Double,
    val childItems: List<CatPnlChildItem>
) {
    val grossProfit: Double get() = roundReportMoney(netSales - cogs)
    val marginPercent: Double get() = if (kotlin.math.abs(netSales) > 0.0001) (grossProfit / netSales) * 100.0 else 0.0
}

private data class CategoryPnlComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val valuationMethodLabel: String,
    val rows: List<CategoryPnlRow>,
    val categoryOptions: List<String>
)

private fun computeItemCategoryWisePnl(
    uiState: BuildXUiState,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): CategoryPnlComputed {
    val company = uiState.activeCompany
    val periodDisplay = formatItemStockHeaderPeriodPill(periodPreset, customStartIso, customEndIso)

    val activeItems = uiState.stockItems.filter { !it.isDeleted }
    val stockById = activeItems.associateBy { it.id }
    val stockByName = activeItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    val valuationMethod = runCatching {
        org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
            .optString("stockValuationMethod", "FIFO")
            .ifBlank { "FIFO" }
    }.getOrDefault("FIFO")
    val valuationByItemId = if (uiState.stockMovements.isNotEmpty()) {
        com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(
            items = activeItems,
            movements = uiState.stockMovements,
            method = valuationMethod
        ).items.associateBy { it.itemId }
    } else {
        emptyMap()
    }

    val activeDocs = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
            matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
    }

    data class ItemAcc(
        val itemName: String,
        val unit: String,
        var qtySold: Double = 0.0,
        var grossSales: Double = 0.0,
        var discount: Double = 0.0,
        var returns: Double = 0.0,
        var netSales: Double = 0.0,
        var cogs: Double = 0.0
    )

    val byCategory = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()

    activeDocs.forEach { v ->
        val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
        val lines = linesByVoucher[v.id].orEmpty()
        if (lines.isNotEmpty()) {
            lines.forEach { line ->
                val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                    ?: stockByName[line.itemName.lowercase(Locale.getDefault())]
                val itemKey = stockItem?.let { "sku_${it.id}" } ?: "line_${line.itemName.lowercase(Locale.getDefault())}"
                val category = stockItem?.category?.takeIf { it.isNotBlank() }
                    ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                    ?: "General"
                val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                val safeQty = if (line.qty.isFinite()) line.qty else 0.0
                val safeRate = if (line.rate.isFinite()) line.rate else 0.0
                val grossLine = roundReportMoney((safeQty * safeRate).coerceAtLeast(0.0))
                val discAmt = roundReportMoney(line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0)
                val netTaxable = roundReportMoney(
                    if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount
                    else (grossLine - discAmt).coerceAtLeast(0.0)
                )
                val valItem = stockItem?.let { valuationByItemId[it.id] }
                val unitCost = when {
                    valItem != null && valItem.closingQty > 0.0001 && valItem.closingValue > 0.0 ->
                        valItem.closingValue / valItem.closingQty
                    stockItem != null && stockItem.purchasePrice > 0.0 && stockItem.purchasePrice.isFinite() ->
                        stockItem.purchasePrice
                    else -> 0.0
                }
                val lineCogs = roundReportMoney(safeQty * unitCost)

                val catMap = byCategory.getOrPut(category) { linkedMapOf() }
                val acc = catMap.getOrPut(itemKey) { ItemAcc(itemName = line.itemName, unit = unit) }
                if (isReturn) {
                    acc.qtySold -= safeQty
                    acc.returns = roundReportMoney(acc.returns + netTaxable)
                    acc.netSales = roundReportMoney(acc.netSales - netTaxable)
                    acc.cogs = roundReportMoney(acc.cogs - lineCogs)
                } else {
                    acc.qtySold += safeQty
                    acc.grossSales = roundReportMoney(acc.grossSales + grossLine)
                    acc.discount = roundReportMoney(acc.discount + discAmt)
                    acc.netSales = roundReportMoney(acc.netSales + netTaxable)
                    acc.cogs = roundReportMoney(acc.cogs + lineCogs)
                }
            }
        } else {
            val rate = v.gstPercent.coerceAtLeast(0)
            val safeAmt = if (v.amount.isFinite()) v.amount else 0.0
            val netTaxable = roundReportMoney(
                if (v.taxableValue > 0.0 && v.taxableValue.isFinite()) v.taxableValue
                else if (rate > 0) safeAmt / (1.0 + rate / 100.0) else safeAmt
            )
            val catMap = byCategory.getOrPut("General") { linkedMapOf() }
            val acc = catMap.getOrPut("hdr_general") { ItemAcc(itemName = "Invoice Supply (No Line Items)", unit = "PCS") }
            if (isReturn) {
                acc.qtySold -= 1.0
                acc.returns = roundReportMoney(acc.returns + netTaxable)
                acc.netSales = roundReportMoney(acc.netSales - netTaxable)
            } else {
                acc.qtySold += 1.0
                acc.grossSales = roundReportMoney(acc.grossSales + netTaxable)
                acc.netSales = roundReportMoney(acc.netSales + netTaxable)
            }
        }
    }

    val rows = byCategory.entries.map { (catName, itemsMap) ->
        val children = itemsMap.values.map {
            CatPnlChildItem(
                itemName = it.itemName,
                unit = it.unit,
                qtySold = it.qtySold,
                netSales = roundReportMoney(it.netSales),
                cogs = roundReportMoney(it.cogs)
            )
        }.sortedByDescending { it.netSales }

        CategoryPnlRow(
            categoryName = catName,
            distinctItemsCount = itemsMap.size,
            totalQtySold = itemsMap.values.sumOf { it.qtySold },
            grossSales = roundReportMoney(itemsMap.values.sumOf { it.grossSales }),
            discountGiven = roundReportMoney(itemsMap.values.sumOf { it.discount }),
            salesReturns = roundReportMoney(itemsMap.values.sumOf { it.returns }),
            netSales = roundReportMoney(itemsMap.values.sumOf { it.netSales }),
            cogs = roundReportMoney(itemsMap.values.sumOf { it.cogs }),
            childItems = children
        )
    }

    val catOptions = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values + activeItems.map { it.category } + rows.map { it.categoryName }
    )

    return CategoryPnlComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = periodDisplay,
        valuationMethodLabel = valuationMethod,
        rows = rows,
        categoryOptions = catOptions
    )
}

private fun buildCategoryPnlExportPayload(
    data: CategoryPnlComputed,
    rows: List<CategoryPnlRow>
): ReportExportPayload {
    val netSales = roundReportMoney(rows.sumOf { it.netSales })
    val cogs = roundReportMoney(rows.sumOf { it.cogs })
    val profit = roundReportMoney(netSales - cogs)
    val margin = if (kotlin.math.abs(netSales) > 0.0001) (profit / netSales) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Item Category Wise Profit And Loss",
        subtitle = "${data.companyName} • ${data.periodLabel} • ${data.valuationMethodLabel} Cost Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Categories" to "${rows.size}",
            "Net Sales Turnover" to formatInrExact(netSales),
            "Cost of Goods (COGS)" to formatInrExact(cogs),
            "Gross Profit" to "${formatInrExact(profit)} (${String.format(Locale.US, "%.1f%%", margin)})"
        ),
        headers = listOf("Category", "Items", "Qty Sold", "Gross Sales", "Discount", "Net Sales", "COGS", "Gross Profit", "Margin %"),
        rows = rows.map { r ->
            listOf(
                r.categoryName,
                "${r.distinctItemsCount}",
                "${formatDecimalQty(r.totalQtySold)} Units",
                formatInrExact(r.grossSales),
                formatInrExact(r.discountGiven),
                formatInrExact(r.netSales),
                formatInrExact(r.cogs),
                formatInrExact(r.grossProfit),
                String.format(Locale.US, "%.1f%%", r.marginPercent)
            )
        }
    )
}

@Composable
fun ItemCategoryWisePnlScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var selectedSortMode by remember { mutableStateOf(CatPnlSortMode.MARGIN) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemDiscounts,
        uiState.vouchers,
        uiState.voucherLineItems,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeItemCategoryWisePnl(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, selectedSortMode, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.categoryName.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.categoryName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.childItems.any { it.itemName.lowercase(Locale.getDefault()).contains(queryLower) }
            }
            matchesCat && matchesSearch
        }
        when (selectedSortMode) {
            CatPnlSortMode.MARGIN -> list.sortedByDescending { it.marginPercent }
            CatPnlSortMode.PROFIT -> list.sortedByDescending { it.grossProfit }
            CatPnlSortMode.SALES -> list.sortedByDescending { it.netSales }
        }
    }

    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalCogs = filteredRows.sumOf { it.cogs }
    val totalGrossProfit = totalNetSales - totalCogs
    val combinedMargin = if (totalNetSales > 0.0) (totalGrossProfit / totalNetSales) * 100.0 else 0.0

    val activeFilterCount = remember(searchQuery, selectedPeriod, selectedCategory, selectedSortMode) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != "This Month") count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (selectedSortMode != CatPnlSortMode.MARGIN) count++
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
                    val doc = ItemStockReportPdfBuilder.buildCategoryWisePnlDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        sortMode = selectedSortMode.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Category Wise P&L PDF saved") }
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
                    val payload = buildCategoryPnlExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Category Wise P&L Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Category Wise P&L",
            companyName = computed.companyName,
            periodLabel = computed.periodLabel,
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildCategoryWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortMode = selectedSortMode.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Category_Wise_PnL_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildCategoryWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortMode = selectedSortMode.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildCategoryWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortMode = selectedSortMode.label,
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
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ItemStockFilterBar(
                        periodText = formatItemStockPeriodBarText(selectedPeriod, customStartIso, customEndIso),
                        activeFilterCount = activeFilterCount,
                        onOpenFilters = { showFilterSheet = true }
                    )

                    val isProfitable = totalGrossProfit >= 0.0
                    val catWord = if (filteredRows.size == 1) "Category" else "Categories"
                    ItemStockSummaryCard(
                        title = "Category P&L Summary",
                        badgeText = "${filteredRows.size} $catWord",
                        tiles = listOf(
                            ItemStockKpiTile(
                                label = "Net Sales",
                                value = formatInrCompactMetric(totalNetSales),
                                tone = ItemStockKpiTone.SLATE
                            ),
                            ItemStockKpiTile(
                                label = "COGS",
                                value = formatInrCompactMetric(totalCogs),
                                tone = ItemStockKpiTone.AMBER
                            ),
                            ItemStockKpiTile(
                                label = "Gross Profit",
                                value = formatInrCompactMetric(totalGrossProfit),
                                tone = if (isProfitable) ItemStockKpiTone.EMERALD else ItemStockKpiTone.ROSE
                            ),
                            ItemStockKpiTile(
                                label = "Margin",
                                value = String.format(Locale.US, "%.1f%%", combinedMargin),
                                tone = if (isProfitable) ItemStockKpiTone.SKY else ItemStockKpiTone.ROSE
                            )
                        )
                    )

                    ReportRegisterSectionTitle(
                        title = "Category Profitability Register",
                        rightCaption = "${filteredRows.size} $catWord"
                    )
                }
            }

            if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No product categories match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
                }
            } else {
                items(filteredRows, key = { it.categoryName }) { row ->
                    val isExpanded = expandedCategories[row.categoryName] == true
                    CategoryWisePnlCard(
                        row = row,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedCategories.clear()
                            } else {
                                expandedCategories.clear()
                                expandedCategories[row.categoryName] = true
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
            reportTitle = "Category Wise P&L",
            subtitle = "Refine date range, product categories, and sorting",
            searchPlaceholder = "Search product name or category...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = "This Month",
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categoryOptions,
            initialCategory = selectedCategory,
            availableProducts = productOptions,
            extraSections = listOf(
                ItemStockFilterSection(
                    key = "sort",
                    label = "SORT BY",
                    options = CatPnlSortMode.entries.map { it.label },
                    selected = selectedSortMode.label,
                    defaultValue = CatPnlSortMode.MARGIN.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { result ->
                searchQuery = result.searchQuery
                selectedPeriod = result.periodPreset
                customStartIso = result.customStartIso
                customEndIso = result.customEndIso
                selectedCategory = result.category
                selectedSortMode = CatPnlSortMode.entries.firstOrNull {
                    it.label == result.extras["sort"]
                } ?: CatPnlSortMode.MARGIN
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun CategoryWisePnlCard(
    row: CategoryPnlRow,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val isProfitable = row.grossProfit >= 0.0
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .testTag("cat_pnl_card_${row.categoryName}")
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.categoryName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = TxInk
                )
                Text(
                    text = "${row.distinctItemsCount} Item${if (row.distinctItemsCount == 1) "" else "s"} • ${formatDecimalQty(row.totalQtySold)} Units Sold",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = TxMuted
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CatPnlMatrixCell("GROSS", formatInrExact(row.grossSales), TxMuted, TxInk, Modifier.weight(1f))
                    CatPnlMatrixCell(
                        "DISC.",
                        formatInrExact(row.discountGiven),
                        if (row.discountGiven > 0.0) CatPnlAmberDark else TxMuted,
                        if (row.discountGiven > 0.0) CatPnlAmberDark else TxMuted,
                        Modifier.weight(1f)
                    )
                    CatPnlMatrixCell("NET SALES", formatInrExact(row.netSales), TxMuted, TxInk, Modifier.weight(1f))
                    CatPnlMatrixCell("COGS", formatInrExact(row.cogs), TxMuted, TxInk, Modifier.weight(1f))
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)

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
                        text = "Gross Profit:",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.grossProfit),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = if (isProfitable) TxEmeraldDark else TxRoseDark
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Margin:",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        color = TxMuted
                    )
                    ReportPillTag(
                        text = String.format(Locale.US, "%.1f%%", row.marginPercent),
                        bgColor = if (isProfitable) TxEmeraldBg else TxRoseBg,
                        textColor = if (isProfitable) TxEmeraldDark else TxRoseDark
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SKU BREAKDOWN IN ${row.categoryName.uppercase(Locale.getDefault())}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TxMuted
                        )
                        HorizontalDivider(color = TxBorder, thickness = 1.dp)
                        row.childItems.forEach { child ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = child.itemName,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatDecimalQty(child.qtySold)} ${child.unit} • Net: ${formatInrExact(child.netSales)}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = TxMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatInrExact(child.grossProfit),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (child.grossProfit >= 0.0) TxEmeraldDark else TxRoseDark
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", child.marginPct),
                                        fontFamily = InterFontFamily,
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
    }
}

@Composable
private fun CatPnlMatrixCell(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = labelColor,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
