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
import com.example.data.VoucherEntity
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

private data class CatSpChildItem(
    val itemName: String,
    val unit: String,
    val totalSales: Double,
    val salesReturns: Double,
    val totalPurchase: Double,
    val purchaseReturns: Double
) {
    val netSales: Double get() = roundReportMoney(totalSales - salesReturns)
    val netPurchase: Double get() = roundReportMoney(totalPurchase - purchaseReturns)
    val hasMovement: Boolean get() = totalSales > 0.0 || salesReturns > 0.0 || totalPurchase > 0.0 || purchaseReturns > 0.0
}

private data class CatSpCategoryRow(
    val categoryName: String,
    val items: List<CatSpChildItem>
) {
    val itemCount: Int get() = items.size
    val totalSales: Double get() = roundReportMoney(items.sumOf { it.totalSales })
    val salesReturns: Double get() = roundReportMoney(items.sumOf { it.salesReturns })
    val netSales: Double get() = roundReportMoney(totalSales - salesReturns)
    val totalPurchase: Double get() = roundReportMoney(items.sumOf { it.totalPurchase })
    val purchaseReturns: Double get() = roundReportMoney(items.sumOf { it.purchaseReturns })
    val netPurchase: Double get() = roundReportMoney(totalPurchase - purchaseReturns)
    val hasActivity: Boolean
        get() = kotlin.math.abs(netSales) > 0.0001 || kotlin.math.abs(netPurchase) > 0.0001 ||
            totalSales > 0.0 || totalPurchase > 0.0 || salesReturns > 0.0 || purchaseReturns > 0.0
    val netMarginPct: Double
        get() = if (kotlin.math.abs(netSales) > 0.0001) ((netSales - netPurchase) / netSales) * 100.0 else 0.0
}

private data class CatSpComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<CatSpCategoryRow>,
    val categoryOptions: List<String>
)

private fun computeSalePurchaseByCategory(
    uiState: BuildXUiState,
    periodLabel: String,
    customStartIso: String,
    customEndIso: String
): CatSpComputed {
    val company = uiState.activeCompany

    fun matchesVoucherPeriod(v: VoucherEntity): Boolean =
        matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodLabel, customStartIso, customEndIso)

    data class ItemAcc(
        val itemName: String,
        val unit: String,
        var totalSales: Double = 0.0,
        var salesReturns: Double = 0.0,
        var totalPurchase: Double = 0.0,
        var purchaseReturns: Double = 0.0
    )

    val byCategory = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()
    val activeStockItems = uiState.stockItems.filter {
        !it.isDeleted && it.isActive && it.id !in uiState.inactiveItemIds
    }
    val stockById = activeStockItems.associateBy { it.id }
    val stockByName = activeStockItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    activeStockItems.forEach { item ->
        val cat = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val catMap = byCategory.getOrPut(cat) { linkedMapOf() }
        catMap.getOrPut("sku_${item.id}") { ItemAcc(itemName = item.name, unit = unit) }
    }

    fun taxableAmount(v: VoucherEntity): Double {
        if (v.taxableValue > 0.0 && v.taxableValue.isFinite()) return roundReportMoney(v.taxableValue)
        val safeAmt = if (v.amount.isFinite()) v.amount else 0.0
        val gstRate = v.gstPercent.coerceAtLeast(0)
        return roundReportMoney(if (gstRate > 0) safeAmt / (1.0 + gstRate / 100.0) else safeAmt)
    }

    val filteredVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) && matchesVoucherPeriod(v)
    }

    filteredVouchers.forEach { v ->
        if (v.voucherType !in setOf(VoucherType.SALE, VoucherType.CREDIT_NOTE, VoucherType.PURCHASE, VoucherType.DEBIT_NOTE)) {
            return@forEach
        }
        val lines = linesByVoucher[v.id].orEmpty()
        if (lines.isNotEmpty()) {
            lines.forEach { line ->
                val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                    ?: stockByName[line.itemName.lowercase(Locale.getDefault())]
                val cat = stockItem?.category?.takeIf { it.isNotBlank() }
                    ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                    ?: "General"
                val key = stockItem?.let { "sku_${it.id}" } ?: "line_${line.itemName.lowercase(Locale.getDefault())}"
                val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                val safeQty = if (line.qty.isFinite()) line.qty else 0.0
                val safeRate = if (line.rate.isFinite()) line.rate else 0.0
                val safeDisc = if (line.discountAmount.isFinite()) line.discountAmount else 0.0
                val rawAmt = if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount else (safeQty * safeRate - safeDisc).coerceAtLeast(0.0)
                val amt = roundReportMoney(rawAmt)
                val acc = byCategory.getOrPut(cat) { linkedMapOf() }.getOrPut(key) { ItemAcc(line.itemName, unit) }
                when (v.voucherType) {
                    VoucherType.SALE -> acc.totalSales = roundReportMoney(acc.totalSales + amt)
                    VoucherType.CREDIT_NOTE -> acc.salesReturns = roundReportMoney(acc.salesReturns + amt)
                    VoucherType.PURCHASE -> acc.totalPurchase = roundReportMoney(acc.totalPurchase + amt)
                    VoucherType.DEBIT_NOTE -> acc.purchaseReturns = roundReportMoney(acc.purchaseReturns + amt)
                    else -> Unit
                }
            }
        } else {
            val amt = taxableAmount(v).coerceAtLeast(0.0)
            val acc = byCategory.getOrPut("General") { linkedMapOf() }
                .getOrPut("hdr_general") { ItemAcc("Voucher Supply (No Line Items)", "PCS") }
            when (v.voucherType) {
                VoucherType.SALE -> acc.totalSales = roundReportMoney(acc.totalSales + amt)
                VoucherType.CREDIT_NOTE -> acc.salesReturns = roundReportMoney(acc.salesReturns + amt)
                VoucherType.PURCHASE -> acc.totalPurchase = roundReportMoney(acc.totalPurchase + amt)
                VoucherType.DEBIT_NOTE -> acc.purchaseReturns = roundReportMoney(acc.purchaseReturns + amt)
                else -> Unit
            }
        }
    }

    val rows = byCategory.entries.map { (catName, itemMap) ->
        val childItems = itemMap.values.map { acc ->
            CatSpChildItem(
                itemName = acc.itemName,
                unit = acc.unit,
                totalSales = acc.totalSales,
                salesReturns = acc.salesReturns,
                totalPurchase = acc.totalPurchase,
                purchaseReturns = acc.purchaseReturns
            )
        }.sortedWith(
            compareByDescending<CatSpChildItem> { it.netSales }
                .thenByDescending { it.netPurchase }
                .thenBy { it.itemName.lowercase(Locale.getDefault()) }
        )
        CatSpCategoryRow(categoryName = catName, items = childItems)
    }.sortedWith(
        compareByDescending<CatSpCategoryRow> { it.netSales }
            .thenByDescending { it.netPurchase }
            .thenBy { it.categoryName.lowercase(Locale.getDefault()) }
    )

    val catOptions = rows.map { it.categoryName }.distinct().sorted()

    return CatSpComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = formatItemStockPeriodBarText(periodLabel, customStartIso, customEndIso),
        rows = rows,
        categoryOptions = ItemDisplaySanitizer.normalizeItemCategoryOptions(catOptions)
    )
}

private fun buildSalePurchaseByCatExportPayload(
    data: CatSpComputed,
    rows: List<CatSpCategoryRow>
): ReportExportPayload {
    val totalSales = rows.sumOf { it.totalSales }
    val totalSalesRet = rows.sumOf { it.salesReturns }
    val netSales = rows.sumOf { it.netSales }
    val totalPurch = rows.sumOf { it.totalPurchase }
    val totalPurchRet = rows.sumOf { it.purchaseReturns }
    val netPurch = rows.sumOf { it.netPurchase }

    return ReportExportPayload(
        title = "Sale / Purchase Report By Item Category",
        subtitle = "${data.companyName} • ${data.periodLabel} • Consolidated Ledger Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Categories" to "${rows.size} (${rows.sumOf { it.itemCount }} Items)",
            "Net Sales Turnover" to formatInrExact(netSales),
            "Sales Returns" to formatInrExact(totalSalesRet),
            "Net Purchase Volume" to formatInrExact(netPurch),
            "Purchase Returns" to formatInrExact(totalPurchRet)
        ),
        headers = listOf(
            "Category",
            "Items",
            "Total Sales",
            "Sales Returns",
            "Net Sales",
            "Total Purchase",
            "Purchase Returns",
            "Net Purchase",
            "Net Margin %"
        ),
        rows = rows.map { r ->
            listOf(
                r.categoryName,
                "${r.itemCount}",
                formatInrExact(r.totalSales),
                formatInrExact(r.salesReturns),
                formatInrExact(r.netSales),
                formatInrExact(r.totalPurchase),
                formatInrExact(r.purchaseReturns),
                formatInrExact(r.netPurchase),
                String.format(Locale.US, "%.1f%%", r.netMarginPct)
            )
        } + listOf(
            listOf(
                "TOTAL",
                "${rows.sumOf { it.itemCount }}",
                formatInrExact(totalSales),
                formatInrExact(totalSalesRet),
                formatInrExact(netSales),
                formatInrExact(totalPurch),
                formatInrExact(totalPurchRet),
                formatInrExact(netPurch),
                if (kotlin.math.abs(netSales) > 0.0001) String.format(Locale.US, "%.1f%%", ((netSales - netPurch) / netSales) * 100.0) else "0.0%"
            )
        )
    )
}

@Composable
fun SalePurchaseByItemCategoryScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var sortBySales by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        uiState.voucherLineItems,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeSalePurchaseByCategory(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    LaunchedEffect(computed.rows.firstOrNull()?.categoryName) {
        val first = computed.rows.firstOrNull()?.categoryName
        if (first != null && expandedCategories.isEmpty()) {
            expandedCategories[first] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, sortBySales, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.categoryName.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                r.categoryName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.items.any { it.itemName.lowercase(Locale.getDefault()).contains(queryLower) }
            }
            matchesCat && matchesSearch
        }
        if (sortBySales) {
            list.sortedWith(compareByDescending<CatSpCategoryRow> { it.netSales }.thenByDescending { it.netPurchase })
        } else {
            list.sortedWith(compareByDescending<CatSpCategoryRow> { it.netPurchase }.thenByDescending { it.netSales })
        }
    }

    val totalSalesReturns = filteredRows.sumOf { it.salesReturns }
    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalPurchaseReturns = filteredRows.sumOf { it.purchaseReturns }
    val totalNetPurchase = filteredRows.sumOf { it.netPurchase }

    val activeFilterCount = listOf(
        selectedPeriod != "This Month",
        !ItemDisplaySanitizer.isAllItemCategories(selectedCategory),
        !sortBySales,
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
                    val doc = ItemStockReportPdfBuilder.buildSalePurchaseByCategoryDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        sortBySales = sortBySales,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Sale/Purchase Category Report saved as PDF") }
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
                    val payload = buildSalePurchaseByCatExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open Excel stream")
                }
            }
            res.onSuccess { onShowFeedback("Sale/Purchase Category Report exported as Excel") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Sale / Purchase By Category",
            companyName = computed.companyName,
            periodLabel = formatItemStockHeaderPeriodPill(selectedPeriod, customStartIso, customEndIso),
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildSalePurchaseByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortBySales = sortBySales,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Sale_Purchase_By_Category_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildSalePurchaseByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortBySales = sortBySales,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildSalePurchaseByCategoryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    sortBySales = sortBySales,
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
                .testTag("sale_purchase_cat_list"),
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
                    title = "Category Trade Summary",
                    badgeText = "${filteredRows.size} Categories",
                    tiles = listOf(
                        ItemStockKpiTile("Net Purchase", formatInrCompactMetric(totalNetPurchase), ItemStockKpiTone.SLATE),
                        ItemStockKpiTile("Purch Ret", formatInrCompactMetric(totalPurchaseReturns), ItemStockKpiTone.AMBER),
                        ItemStockKpiTile("Net Sales", formatInrCompactMetric(totalNetSales), ItemStockKpiTone.EMERALD),
                        ItemStockKpiTile("Sales Ret", formatInrCompactMetric(totalSalesReturns), ItemStockKpiTone.ROSE)
                    )
                )
            }

            item {
                ReportRegisterSectionTitle(
                    title = "Detailed Category Register",
                    rightCaption = "${filteredRows.size} Categories"
                )
            }

            if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No category sales or purchases match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
                }
            } else {
                items(filteredRows, key = { it.categoryName }) { row ->
                    val isExpanded = expandedCategories[row.categoryName] == true
                    CatSpCategoryCard(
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
        val productOptions = remember(uiState.stockItems, uiState.itemCategories) {
            buildReportProductOptions(uiState.stockItems, uiState.itemCategories)
        }
        ItemStockFilterBottomSheet(
            reportTitle = "Sale / Purchase By Category",
            subtitle = "Refine date range, category, and sorting",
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
                    label = "SORT CATEGORIES BY",
                    options = listOf("Highest Sales", "Highest Purchase"),
                    selected = if (sortBySales) "Highest Sales" else "Highest Purchase",
                    defaultValue = "Highest Sales"
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { res ->
                searchQuery = res.searchQuery
                selectedPeriod = res.periodPreset
                customStartIso = res.customStartIso
                customEndIso = res.customEndIso
                selectedCategory = res.category
                sortBySales = (res.extras["sort"] ?: "Highest Sales") == "Highest Sales"
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun CatSpCategoryCard(
    row: CatSpCategoryRow,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val marginPositive = row.netMarginPct >= 0.0
    val marginBg = when {
        row.netSales <= 0.0 -> TxSurfaceSoft
        marginPositive -> TxEmeraldBg
        else -> TxRoseBg
    }
    val marginBorder = when {
        row.netSales <= 0.0 -> TxBorder
        marginPositive -> TxEmeraldBorder
        else -> TxRoseBorder
    }
    val marginFg = when {
        row.netSales <= 0.0 -> TxMuted
        marginPositive -> TxEmeraldDark
        else -> TxRoseDark
    }
    val marginLabel = if (row.netSales > 0.0) {
        String.format(Locale.US, "%+.1f%%", row.netMarginPct)
    } else {
        "No Sales"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .testTag("cat_sp_card_${row.categoryName}")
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
                    val badgeText = if (row.hasActivity) "${row.itemCount} $itemWord • Active" else "${row.itemCount} $itemWord"
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (row.hasActivity) TxSkyBg else TxSurfaceSoft,
                        border = BorderStroke(1.dp, if (row.hasActivity) TxSkyBorder else TxBorder)
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (row.hasActivity) TxSkyDark else TxMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (row.netSales > 0.0) {
                        Text(
                            text = "Net Margin",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = marginBg,
                        border = BorderStroke(1.dp, marginBorder)
                    ) {
                        Text(
                            text = marginLabel,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = marginFg,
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
                        CatMetricColumn(
                            label = "Tot Sales",
                            value = formatInrExact(row.totalSales),
                            labelColor = TxMuted,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                        CatMetricColumn(
                            label = "Sales Ret",
                            value = "-${formatInrExact(row.salesReturns)}",
                            labelColor = TxMuted,
                            valueColor = if (row.salesReturns > 0.0) TxRoseDark else TxMuted,
                            modifier = Modifier.weight(1f)
                        )
                        CatMetricColumn(
                            label = "Net Sales",
                            value = formatInrExact(row.netSales),
                            labelColor = if (row.netSales > 0.0) TxEmeraldDark else TxMuted,
                            valueColor = if (row.netSales > 0.0) TxEmeraldDark else TxInkSub,
                            modifier = Modifier.weight(1f)
                        )
                        CatMetricColumn(
                            label = "Tot Purch",
                            value = formatInrExact(row.totalPurchase),
                            labelColor = TxMuted,
                            valueColor = TxInk,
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
                            text = "Purch Ret:",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "-${formatInrExact(row.purchaseReturns)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (row.purchaseReturns > 0.0) TxAmberDark else TxInkSub
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Net Purch:",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(row.netPurchase),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInk
                        )
                    }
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
                                text = "View ${row.itemCount} Associated Items",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxInkSub
                            )
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = "Expand associated items",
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
                            text = "Associated Items (${row.itemCount} Records)",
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
                                contentDescription = "Collapse associated items",
                                tint = TxSkyDark,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = TxSkyBorder, thickness = 1.dp)

                    row.items.forEachIndexed { index, child ->
                        if (index > 0) {
                            HorizontalDivider(color = TxBorder, thickness = 1.dp)
                        }
                        AssociatedItemRow(child)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssociatedItemRow(item: CatSpChildItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TxCard)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = item.itemName,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = TxInk
        )

        if (item.hasMovement) {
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Sales Breakdown",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "Sales: ${formatInrExact(item.totalSales)}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub
                        )
                        Text(
                            text = "Net: ${formatInrExact(item.netSales)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxEmeraldDark
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Purchase Breakdown",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "Purch: ${formatInrExact(item.totalPurchase)}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub
                        )
                        Text(
                            text = "Net: ${formatInrExact(item.netPurchase)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInk
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Net Sales: ${formatInrExact(0.0)}",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = TxMuted
                )
                Text(
                    text = "Net Purch: ${formatInrExact(0.0)}",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = TxMuted
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder)
                ) {
                    Text(
                        text = "No Movement",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CatMetricColumn(
    label: String,
    value: String,
    labelColor: Color,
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
            color = labelColor,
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
