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
import androidx.compose.ui.text.style.TextAlign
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
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CatStockStatus {
    IN_STOCK,
    LOW_STOCK,
    ZERO_STOCK,
    NEGATIVE_STOCK
}

private data class CatStockChildProduct(
    val id: Long,
    val itemName: String,
    val unit: String,
    val openingQty: Int,
    val stockIn: Int,
    val stockOut: Int,
    val currentQty: Int,
    val minBuffer: Int,
    val unitCost: Double,
    val valuation: Double,
    val status: CatStockStatus
)

private data class CatStockCategoryRow(
    val categoryName: String,
    val products: List<CatStockChildProduct>
) {
    val itemCount: Int get() = products.size
    val openingQty: Int get() = products.sumOf { it.openingQty }
    val stockIn: Int get() = products.sumOf { it.stockIn }
    val stockOut: Int get() = products.sumOf { it.stockOut }
    val balanceQty: Int get() = products.sumOf { it.currentQty }
    val stockValue: Double get() = products.sumOf { it.valuation }
    val lowStockCount: Int get() = products.count { it.status != CatStockStatus.IN_STOCK }
    val hasActiveStock: Boolean get() = balanceQty > 0 || stockIn > 0 || stockOut > 0
    val avgUnitCost: Double
        get() {
            val posQty = products.filter { it.currentQty > 0 }.sumOf { it.currentQty }
            return if (posQty > 0) stockValue / posQty else 0.0
        }
}

private data class CatStockComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<CatStockCategoryRow>,
    val categoryOptions: List<String>
)

private fun formatSignedStockQty(qty: Int): String = when {
    qty > 0 -> "+$qty"
    else -> "$qty"
}

private fun computeStockSummaryByCategory(
    uiState: BuildXUiState,
    periodLabel: String,
    customStartIso: String,
    customEndIso: String
): CatStockComputed {
    val company = uiState.activeCompany

    fun matchesPeriodLabel(dateLabel: String): Boolean =
        matchesItemStockDate(dateLabel, periodLabel, customStartIso, customEndIso)

    val activeItems = uiState.stockItems.filter { it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }

    val inByItem = mutableMapOf<Long, Int>()
    val outByItem = mutableMapOf<Long, Int>()

    val nonOpeningMovements = uiState.stockMovements.filter {
        !it.isDeleted &&
            !it.sourceDocumentType.equals("OPENING", ignoreCase = true) &&
            matchesPeriodLabel(it.isoDate.ifBlank { it.remarks })
    }
    if (nonOpeningMovements.isNotEmpty()) {
        nonOpeningMovements.forEach { m ->
            val q = abs(m.quantity).roundToInt()
            if (m.movementType.equals("IN", ignoreCase = true)) {
                inByItem[m.itemId] = (inByItem[m.itemId] ?: 0) + q
            } else {
                outByItem[m.itemId] = (outByItem[m.itemId] ?: 0) + q
            }
        }
    } else {
        val validVouchers = uiState.vouchers
            .filter { !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriodLabel(it.isoDate.ifBlank { it.dateLabel }) }
            .associateBy { it.id }
        uiState.voucherLineItems.forEach { line ->
            val v = validVouchers[line.voucherId] ?: return@forEach
            val q = abs(line.qty + line.freeQty).roundToInt()
            when (v.voucherType) {
                VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> inByItem[line.itemId] = (inByItem[line.itemId] ?: 0) + q
                VoucherType.SALE, VoucherType.DEBIT_NOTE -> outByItem[line.itemId] = (outByItem[line.itemId] ?: 0) + q
                else -> Unit
            }
        }
        uiState.stockAdjustments
            .filter { matchesPeriodLabel(it.dateLabel) }
            .forEach { adj ->
                if (adj.deltaQty > 0) {
                    inByItem[adj.itemId] = (inByItem[adj.itemId] ?: 0) + adj.deltaQty
                } else if (adj.deltaQty < 0) {
                    outByItem[adj.itemId] = (outByItem[adj.itemId] ?: 0) + abs(adj.deltaQty)
                }
            }
    }

    val grouped = linkedMapOf<String, MutableList<CatStockChildProduct>>()

    activeItems.forEach { item ->
        val cat = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val minBuffer = item.minStockAlert.roundToInt().takeIf { it > 0 }
            ?: (uiState.itemLowStockAlerts[item.id] ?: 10).coerceAtLeast(1)
        val stockIn = inByItem[item.id] ?: 0
        val stockOut = outByItem[item.id] ?: 0
        val currentQty = item.stockQuantity.roundToInt()
        val openingQty = currentQty - stockIn + stockOut
        val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
        val valuation = if (item.stockQuantity > 0.0) item.stockQuantity * unitCost else 0.0
        val status = when {
            currentQty < 0 -> CatStockStatus.NEGATIVE_STOCK
            currentQty == 0 -> CatStockStatus.ZERO_STOCK
            currentQty <= minBuffer -> CatStockStatus.LOW_STOCK
            else -> CatStockStatus.IN_STOCK
        }
        grouped.getOrPut(cat) { mutableListOf() }.add(
            CatStockChildProduct(
                id = item.id,
                itemName = item.name,
                unit = unit,
                openingQty = openingQty,
                stockIn = stockIn,
                stockOut = stockOut,
                currentQty = currentQty,
                minBuffer = minBuffer,
                unitCost = unitCost,
                valuation = valuation,
                status = status
            )
        )
    }

    val rows = grouped.entries.map { (catName, products) ->
        val sortedProducts = products.sortedWith(
            compareByDescending<CatStockChildProduct> { it.valuation }
                .thenByDescending { it.currentQty }
                .thenBy { it.itemName.lowercase(Locale.getDefault()) }
        )
        CatStockCategoryRow(categoryName = catName, products = sortedProducts)
    }.sortedWith(
        compareByDescending<CatStockCategoryRow> { it.stockValue }
            .thenByDescending { it.balanceQty }
            .thenBy { it.categoryName.lowercase(Locale.getDefault()) }
    )

    val catOptions = rows.map { it.categoryName }.distinct().sorted()

    return CatStockComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = formatItemStockPeriodBarText(periodLabel, customStartIso, customEndIso),
        rows = rows,
        categoryOptions = ItemDisplaySanitizer.normalizeItemCategoryOptions(catOptions)
    )
}

private fun buildStockSummaryByCatExportPayload(
    data: CatStockComputed,
    rows: List<CatStockCategoryRow>
): ReportExportPayload {
    val totalItems = rows.sumOf { it.itemCount }
    val totalOpening = rows.sumOf { it.openingQty }
    val totalIn = rows.sumOf { it.stockIn }
    val totalOut = rows.sumOf { it.stockOut }
    val totalBalance = rows.sumOf { it.balanceQty }
    val totalLow = rows.sumOf { it.lowStockCount }
    val totalValue = rows.sumOf { it.stockValue }

    return ReportExportPayload(
        title = "Stock Summary Report By Item Category",
        subtitle = "${data.companyName} • ${data.periodLabel} • FIFO Cost Valuation",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Categories" to "${rows.size} ($totalItems Products)",
            "Total Stock Value" to formatInrExact(totalValue),
            "Net On-Hand Units" to "${formatSignedStockQty(totalBalance)} PCS",
            "Low Stock / Deficit" to "$totalLow Items"
        ),
        headers = listOf(
            "Category",
            "Products",
            "Opening Qty",
            "Stock In",
            "Stock Out",
            "Balance Qty",
            "Low Stock Items",
            "Avg Unit Cost",
            "Stock Value"
        ),
        rows = rows.map { r ->
            listOf(
                r.categoryName,
                "${r.itemCount}",
                "${r.openingQty} PCS",
                "+${r.stockIn} PCS",
                "-${r.stockOut} PCS",
                "${formatSignedStockQty(r.balanceQty)} PCS",
                "${r.lowStockCount}",
                formatInrExact(r.avgUnitCost),
                formatInrExact(r.stockValue)
            )
        } + listOf(
            listOf(
                "TOTAL",
                "$totalItems",
                "$totalOpening PCS",
                "+$totalIn PCS",
                "-$totalOut PCS",
                "${formatSignedStockQty(totalBalance)} PCS",
                "$totalLow",
                "—",
                formatInrExact(totalValue)
            )
        )
    )
}

@Composable
fun StockSummaryByCategoryScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var sortByValue by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.stockMovements,
        uiState.stockAdjustments,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeStockSummaryByCategory(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    LaunchedEffect(computed.rows.firstOrNull()?.categoryName) {
        val first = computed.rows.firstOrNull()?.categoryName
        if (first != null && expandedCategories.isEmpty()) {
            expandedCategories[first] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, sortByValue, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.categoryName.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                r.categoryName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.products.any { it.itemName.lowercase(Locale.getDefault()).contains(queryLower) }
            }
            matchesCat && matchesSearch
        }
        if (sortByValue) {
            list.sortedWith(compareByDescending<CatStockCategoryRow> { it.stockValue }.thenByDescending { it.balanceQty })
        } else {
            list.sortedWith(compareByDescending<CatStockCategoryRow> { it.balanceQty }.thenByDescending { it.stockValue })
        }
    }

    val totalItemsCount = filteredRows.sumOf { it.itemCount }
    val totalBalanceQty = filteredRows.sumOf { it.balanceQty }
    val totalLowStockCount = filteredRows.sumOf { it.lowStockCount }
    val totalStockValue = filteredRows.sumOf { it.stockValue }

    val activeFilterCount = listOf(
        selectedPeriod != "This Month",
        !ItemDisplaySanitizer.isAllItemCategories(selectedCategory),
        !sortByValue,
        searchQuery.isNotBlank()
    ).count { it }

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
                    val doc = ItemStockReportPdfBuilder.buildStockSummaryByCategoryDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        sortByValue = sortByValue,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary By Category saved as PDF") }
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
                    val payload = buildStockSummaryByCatExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open Excel stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary By Category exported as Excel") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Stock Summary By Category",
            companyName = computed.companyName,
            periodLabel = formatItemStockHeaderPeriodPill(selectedPeriod, customStartIso, customEndIso),
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortByValue = sortByValue,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Stock_Summary_By_Category_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortByValue = sortByValue,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildStockSummaryByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortByValue = sortByValue,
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
                .lazyColumnScrollbar(listState)
                .testTag("stock_summary_cat_list"),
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
                    periodText = computed.periodLabel,
                    activeFilterCount = activeFilterCount,
                    onOpenFilters = { showFilterSheet = true }
                )
            }

            item {
                ItemStockSummaryCard(
                    title = "Category Stock Summary",
                    badgeText = "${filteredRows.size} Categories",
                    tiles = listOf(
                        ItemStockKpiTile("Total Items", "$totalItemsCount", ItemStockKpiTone.SLATE),
                        ItemStockKpiTile("Stock Qty", "${formatSignedStockQty(totalBalanceQty)}", ItemStockKpiTone.AMBER),
                        ItemStockKpiTile("Stock Value", formatInrCompactMetric(totalStockValue), ItemStockKpiTone.EMERALD),
                        ItemStockKpiTile("Low / Out", "$totalLowStockCount", ItemStockKpiTone.ROSE)
                    )
                )
            }

            item {
                ReportRegisterSectionTitle(
                    title = "Category Valuation Register",
                    rightCaption = "${filteredRows.size} Categories"
                )
            }

            if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No stock categories match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
                }
            } else {
                items(filteredRows, key = { it.categoryName }) { row ->
                    val isExpanded = expandedCategories[row.categoryName] == true
                    CatStockCategoryCard(
                        row = row,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedCategories[row.categoryName] = !isExpanded
                        }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        ItemStockFilterBottomSheet(
            reportTitle = "Stock By Category",
            subtitle = "Refine date range, category, and sorting",
            searchPlaceholder = "Search category or product name...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = "This Month",
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categoryOptions,
            initialCategory = selectedCategory,
            extraSections = listOf(
                ItemStockFilterSection(
                    key = "sort",
                    label = "SORT CATEGORIES BY",
                    options = listOf("Highest Value", "Highest Quantity"),
                    selected = if (sortByValue) "Highest Value" else "Highest Quantity",
                    defaultValue = "Highest Value"
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { res ->
                searchQuery = res.searchQuery
                selectedPeriod = res.periodPreset
                customStartIso = res.customStartIso
                customEndIso = res.customEndIso
                selectedCategory = res.category
                sortByValue = (res.extras["sort"] ?: "Highest Value") == "Highest Value"
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun CatStockCategoryCard(
    row: CatStockCategoryRow,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .testTag("cat_stock_card_${row.categoryName}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = row.categoryName,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val itemWord = if (row.itemCount == 1) "Item" else "Items"
                    val badgeText = if (row.hasActiveStock) "${row.itemCount} $itemWord • Active" else "${row.itemCount} $itemWord"
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (row.hasActiveStock) TxSkyBg else TxSurfaceSoft,
                        border = BorderStroke(1.dp, if (row.hasActiveStock) TxSkyBorder else TxBorder)
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (row.hasActiveStock) TxSkyDark else TxMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Stock Value",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (row.stockValue > 0.0) TxEmeraldBg else TxSurfaceSoft,
                        border = BorderStroke(1.dp, if (row.stockValue > 0.0) TxEmeraldBorder else TxBorder)
                    ) {
                        Text(
                            text = formatInrExact(row.stockValue),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (row.stockValue > 0.0) TxEmeraldDark else TxMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CatStockMetricCol(
                            label = "Opening",
                            value = "${row.openingQty} PCS",
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                        CatStockMetricCol(
                            label = "Stock In",
                            value = "+${row.stockIn} PCS",
                            valueColor = if (row.stockIn > 0) TxEmeraldDark else TxMuted,
                            modifier = Modifier.weight(1f)
                        )
                        CatStockMetricCol(
                            label = "Stock Out",
                            value = if (row.stockOut > 0) "-${row.stockOut} PCS" else "0 PCS",
                            valueColor = if (row.stockOut > 0) TxRoseDark else TxMuted,
                            modifier = Modifier.weight(1f)
                        )
                        CatStockMetricCol(
                            label = "Balance Qty",
                            value = "${formatSignedStockQty(row.balanceQty)} PCS",
                            valueColor = if (row.balanceQty < 0) TxRoseDark else TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Low Stock:",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = if (row.lowStockCount > 0) "${row.lowStockCount} Below Min" else "All Healthy",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (row.lowStockCount > 0) TxRoseDark else TxEmeraldDark
                        )
                    }
                    Text(
                        text = "Avg Unit Cost: ${formatInrExact(row.avgUnitCost)}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }

                if (!isExpanded) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleExpand)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "View ${row.itemCount} Associated Products",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxInkSub
                            )
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = "Expand associated products",
                                tint = TxMuted,
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .size(17.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = TxSkyBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TxSkyBg)
                            .clickable(onClick = onToggleExpand)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Associated Products (${row.itemCount} Records)",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxSkyDark
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Hide Items",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxSkyDark
                            )
                            Icon(
                                Icons.Rounded.ExpandLess,
                                contentDescription = "Collapse associated products",
                                tint = TxSkyDark,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = TxSkyBorder, thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.products.forEach { product ->
                            AssociatedProductStockCard(product)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssociatedProductStockCard(product: CatStockChildProduct) {
    val isNegative = product.status == CatStockStatus.NEGATIVE_STOCK
    val cardBg = if (isNegative) TxRoseBg else TxSurfaceSoft
    val cardBorder = if (isNegative) TxRoseBorder else TxBorder

    val (badgeLabel, badgeBg, badgeFg, badgeBorder) = when (product.status) {
        CatStockStatus.NEGATIVE_STOCK -> QuadStyle("Negative Stock", TxRoseBg, TxRoseDark, TxRoseBorder)
        CatStockStatus.LOW_STOCK -> QuadStyle("Low Stock", TxAmberBg, TxAmberDark, TxAmberBorder)
        CatStockStatus.ZERO_STOCK -> QuadStyle("Zero Stock", TxCard, TxMuted, TxBorder)
        CatStockStatus.IN_STOCK -> QuadStyle("In Stock", TxEmeraldBg, TxEmeraldDark, TxEmeraldBorder)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = product.itemName,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = TxInk,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxCard,
                border = BorderStroke(1.dp, if (isNegative) TxRoseBorder else TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val inOutText = "${if (product.stockIn > 0) "+${product.stockIn}" else "0"} / ${if (product.stockOut > 0) "-${product.stockOut}" else "0"}"
                    CatStockMetricCol(
                        label = "In / Out",
                        value = inOutText,
                        valueColor = TxInkSub,
                        modifier = Modifier.weight(1f)
                    )
                    CatStockMetricCol(
                        label = "Current",
                        value = "${product.currentQty} ${product.unit}",
                        valueColor = if (isNegative) TxRoseDark else TxInk,
                        modifier = Modifier.weight(1f)
                    )
                    CatStockMetricCol(
                        label = "Min Buffer",
                        value = "${product.minBuffer} ${product.unit}",
                        valueColor = TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    CatStockMetricCol(
                        label = "Valuation",
                        value = formatInrExact(product.valuation),
                        valueColor = if (product.valuation > 0.0) TxEmeraldDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private data class QuadStyle(
    val label: String,
    val bg: Color,
    val fg: Color,
    val border: Color
)

@Composable
private fun CatStockMetricCol(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
