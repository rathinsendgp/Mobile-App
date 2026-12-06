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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

private enum class ItemDiscountScopeFilter(val label: String) {
    ALL_ITEMS("All Items"),
    DISCOUNTED_ONLY("Discounted Only"),
    WITH_SALES("With Sales")
}

private enum class ItemDiscountSortMode(val label: String) {
    HIGHEST_DISCOUNT("Highest Discount"),
    HIGHEST_NET_SALES("Highest Net Sales"),
    HIGHEST_DISC_PCT("Highest Disc %")
}

private data class DiscountInvoiceAlloc(
    val voucherId: Long,
    val invoiceNo: String,
    val discountAmount: Double,
    val netAmount: Double
)

private data class ItemDiscountRow(
    val itemId: Long,
    val itemName: String,
    val category: String,
    val skuCode: String,
    val unit: String,
    val qtySold: Double,
    val grossSales: Double,
    val discountGiven: Double,
    val netSales: Double,
    val allocations: List<DiscountInvoiceAlloc>
) {
    val avgDiscountPct: Double
        get() = if (grossSales > 0.0001) (discountGiven / grossSales) * 100.0 else 0.0
}

private data class ItemDiscountComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<ItemDiscountRow>,
    val categoryOptions: List<String>
)

private fun computeItemWiseDiscount(
    uiState: BuildXUiState,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): ItemDiscountComputed {
    val company = uiState.activeCompany
    val periodDisplay = formatItemStockHeaderPeriodPill(periodPreset, customStartIso, customEndIso)
    val activeItems = uiState.stockItems.filter {
        !it.isDeleted && it.isActive && it.id !in uiState.inactiveItemIds
    }

    data class ItemAcc(
        val itemId: Long,
        val itemName: String,
        val category: String,
        val skuCode: String,
        val unit: String,
        var qtySold: Double = 0.0,
        var grossSales: Double = 0.0,
        var discountGiven: Double = 0.0,
        var netSales: Double = 0.0,
        val allocations: MutableList<DiscountInvoiceAlloc> = mutableListOf()
    )

    val byItemId = linkedMapOf<Long, ItemAcc>()
    val unmappedIdByName = linkedMapOf<String, Long>()
    var nextSyntheticId = -1L
    activeItems.forEach { item ->
        val cat = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val sku = ItemDisplaySanitizer.sanitizeDisplaySku(
            item.itemCode.ifBlank { uiState.itemBarcodes[item.id].orEmpty() },
            item.serverId
        ) ?: "SKU-${item.id.toString().padStart(3, '0')}"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        byItemId[item.id] = ItemAcc(
            itemId = item.id,
            itemName = item.name,
            category = cat,
            skuCode = sku,
            unit = unit
        )
    }

    val docs = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
            matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
    }
    val stockByName = activeItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    docs.forEach { v ->
        val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
        val defaultPrefix = if (isReturn) "CN" else "INV"
        val invLabel = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber)
            .ifBlank { "$defaultPrefix-${v.id.toString().padStart(4, '0')}" }
        val lines = linesByVoucher[v.id].orEmpty()
        lines.forEach { line ->
            val normName = line.itemName.trim().lowercase(Locale.getDefault())
            val matchedItem = (if (line.itemId > 0L) byItemId[line.itemId] else null)
                ?: stockByName[normName]?.let { byItemId[it.id] }
                ?: run {
                    val keyName = normName.ifBlank { "item_${line.id}" }
                    val syntheticId = unmappedIdByName.getOrPut(keyName) { nextSyntheticId-- }
                    byItemId.getOrPut(syntheticId) {
                        ItemAcc(
                            itemId = syntheticId,
                            itemName = line.itemName.ifBlank { "Invoice Item" },
                            category = "General",
                            skuCode = line.itemCode.ifBlank { "UNLISTED" },
                            unit = line.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                        )
                    }
                }
            val safeQty = if (line.qty.isFinite()) line.qty else 0.0
            val safeRate = if (line.rate.isFinite()) line.rate else 0.0
            val grossAmt = roundReportMoney((safeQty * safeRate).coerceAtLeast(0.0))
            val discountAmt = roundReportMoney(line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0)
            val netTaxable = roundReportMoney(
                if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount
                else (grossAmt - discountAmt).coerceAtLeast(0.0)
            )
            val sign = if (isReturn) -1.0 else 1.0
            matchedItem.qtySold += sign * safeQty
            matchedItem.grossSales = roundReportMoney(matchedItem.grossSales + sign * grossAmt)
            matchedItem.discountGiven = roundReportMoney(matchedItem.discountGiven + sign * discountAmt)
            matchedItem.netSales = roundReportMoney(matchedItem.netSales + sign * netTaxable)

            if (discountAmt > 0.0) {
                matchedItem.allocations.add(
                    DiscountInvoiceAlloc(
                        voucherId = v.id,
                        invoiceNo = invLabel,
                        discountAmount = sign * discountAmt,
                        netAmount = sign * netTaxable
                    )
                )
            }
        }
    }

    val rows = byItemId.values.map { acc ->
        ItemDiscountRow(
            itemId = acc.itemId,
            itemName = acc.itemName,
            category = acc.category,
            skuCode = acc.skuCode,
            unit = acc.unit,
            qtySold = acc.qtySold,
            grossSales = acc.grossSales,
            discountGiven = acc.discountGiven,
            netSales = acc.netSales,
            allocations = acc.allocations.toList()
        )
    }.sortedWith(
        compareByDescending<ItemDiscountRow> { it.discountGiven }
            .thenByDescending { it.netSales }
            .thenBy { it.itemName.lowercase(Locale.getDefault()) }
    )

    val categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values + rows.map { it.category }
    )

    return ItemDiscountComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = periodDisplay,
        rows = rows,
        categoryOptions = categories
    )
}

private fun buildItemWiseDiscountExportPayload(
    data: ItemDiscountComputed,
    rows: List<ItemDiscountRow>
): ReportExportPayload {
    val totalQty = rows.sumOf { it.qtySold }
    val totalGross = roundReportMoney(rows.sumOf { it.grossSales })
    val totalDisc = roundReportMoney(rows.sumOf { it.discountGiven })
    val totalNet = roundReportMoney(rows.sumOf { it.netSales })
    val overallPct = if (totalGross > 0.0001) (totalDisc / totalGross) * 100.0 else 0.0

    return ReportExportPayload(
        title = "Item Wise Discount Report",
        subtitle = "${data.companyName} • ${data.periodLabel} • Invoice Concession Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Items Evaluated" to "${rows.size} (${formatDecimalQty(totalQty)} Units Sold)",
            "Total Gross Sales" to formatInrExact(totalGross),
            "Total Discount Given" to formatInrExact(totalDisc),
            "Net Realized Value" to "${formatInrExact(totalNet)} (${String.format(Locale.US, "%.2f%%", overallPct)} Avg Disc.)"
        ),
        headers = listOf(
            "Item Name",
            "Category",
            "SKU",
            "Qty Sold",
            "Gross Sales",
            "Discount Given",
            "Net Sales",
            "Avg Discount %"
        ),
        rows = rows.map { r ->
            listOf(
                r.itemName,
                r.category,
                r.skuCode,
                "${formatDecimalQty(r.qtySold)} ${r.unit}",
                formatInrExact(r.grossSales),
                formatInrExact(r.discountGiven),
                formatInrExact(r.netSales),
                String.format(Locale.US, "%.2f%%", r.avgDiscountPct)
            )
        } + listOf(
            listOf(
                "TOTAL",
                "—",
                "${rows.size} Items",
                "${formatDecimalQty(totalQty)} Units",
                formatInrExact(totalGross),
                formatInrExact(totalDisc),
                formatInrExact(totalNet),
                String.format(Locale.US, "%.2f%%", overallPct)
            )
        )
    )
}

@Composable
fun ItemWiseDiscountScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var scopeFilter by remember { mutableStateOf(ItemDiscountScopeFilter.ALL_ITEMS) }
    var sortMode by remember { mutableStateOf(ItemDiscountSortMode.HIGHEST_DISCOUNT) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedItems = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemDiscounts,
        uiState.itemBarcodes,
        uiState.vouchers,
        uiState.voucherLineItems,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeItemWiseDiscount(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    LaunchedEffect(computed.rows.firstOrNull()?.itemId) {
        val firstId = computed.rows.firstOrNull()?.itemId
        if (firstId != null && expandedItems.isEmpty()) {
            expandedItems[firstId] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, scopeFilter, sortMode, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.category.equals(selectedCategory, ignoreCase = true)
            val matchesScope = when (scopeFilter) {
                ItemDiscountScopeFilter.ALL_ITEMS -> true
                ItemDiscountScopeFilter.DISCOUNTED_ONLY -> r.discountGiven > 0.0001
                ItemDiscountScopeFilter.WITH_SALES -> kotlin.math.abs(r.qtySold) > 0.0001 || kotlin.math.abs(r.netSales) > 0.0001
            }
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                r.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.skuCode.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesScope && matchesSearch
        }
        when (sortMode) {
            ItemDiscountSortMode.HIGHEST_DISCOUNT -> list.sortedWith(
                compareByDescending<ItemDiscountRow> { it.discountGiven }.thenByDescending { it.netSales }
            )
            ItemDiscountSortMode.HIGHEST_NET_SALES -> list.sortedWith(
                compareByDescending<ItemDiscountRow> { it.netSales }.thenByDescending { it.discountGiven }
            )
            ItemDiscountSortMode.HIGHEST_DISC_PCT -> list.sortedWith(
                compareByDescending<ItemDiscountRow> { it.avgDiscountPct }.thenByDescending { it.discountGiven }
            )
        }
    }

    val totalGrossSales = filteredRows.sumOf { it.grossSales }
    val totalDiscountGiven = filteredRows.sumOf { it.discountGiven }
    val totalNetRealized = filteredRows.sumOf { it.netSales }
    val overallDiscountPct = if (totalGrossSales > 0.0) (totalDiscountGiven / totalGrossSales) * 100.0 else 0.0

    val activeFilterCount = remember(
        searchQuery,
        selectedPeriod,
        selectedCategory,
        scopeFilter,
        sortMode
    ) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != "This Month") count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (scopeFilter != ItemDiscountScopeFilter.ALL_ITEMS) count++
        if (sortMode != ItemDiscountSortMode.HIGHEST_DISCOUNT) count++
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
                    val doc = ItemStockReportPdfBuilder.buildItemWiseDiscountDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        scopeFilter = scopeFilter.label,
                        sortMode = sortMode.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Wise Discount Report saved as PDF") }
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
                    val payload = buildItemWiseDiscountExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Wise Discount Report exported as Excel (CSV)") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Item Wise Discount",
            companyName = computed.companyName,
            periodLabel = computed.periodLabel,
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildItemWiseDiscountDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeFilter = scopeFilter.label,
                    sortMode = sortMode.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Item_Wise_Discount_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildItemWiseDiscountDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeFilter = scopeFilter.label,
                    sortMode = sortMode.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildItemWiseDiscountDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeFilter = scopeFilter.label,
                    sortMode = sortMode.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.printDocument(context, doc)
                    .onFailure { onShowFeedback("Print failed: ${it.message ?: "Unknown error"}") }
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
                    .testTag("item_discount_list"),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = bottomNavInset + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "discount_header_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ItemStockFilterBar(
                            periodText = formatItemStockPeriodBarText(selectedPeriod, customStartIso, customEndIso),
                            activeFilterCount = activeFilterCount,
                            onOpenFilters = { showFilterSheet = true }
                        )

                        val itemWord = if (filteredRows.size == 1) "Item" else "Items"
                        ItemStockSummaryCard(
                            title = "Item Discount Summary",
                            badgeText = "${filteredRows.size} $itemWord",
                            tiles = listOf(
                                ItemStockKpiTile(
                                    label = "Gross Sales",
                                    value = formatInrCompactMetric(totalGrossSales),
                                    tone = ItemStockKpiTone.SLATE
                                ),
                                ItemStockKpiTile(
                                    label = "Discount",
                                    value = formatInrCompactMetric(totalDiscountGiven),
                                    tone = ItemStockKpiTone.AMBER
                                ),
                                ItemStockKpiTile(
                                    label = "Net Sales",
                                    value = formatInrCompactMetric(totalNetRealized),
                                    tone = ItemStockKpiTone.EMERALD
                                ),
                                ItemStockKpiTile(
                                    label = "Avg Disc.",
                                    value = String.format(Locale.US, "%.1f%%", overallDiscountPct),
                                    tone = ItemStockKpiTone.ROSE
                                )
                            )
                        )

                        ReportRegisterSectionTitle(
                            title = "Item Concession Register",
                            rightCaption = "${filteredRows.size} $itemWord"
                        )
                    }
                }

                if (filteredRows.isEmpty()) {
                    item(key = "empty_state") {
                        ReportEmptyCard(
                            title = "No items match discount filters",
                            subtitle = "Try resetting filters or changing the date period."
                        )
                    }
                } else {
                    items(filteredRows, key = { it.itemId }) { row ->
                        val isExpanded = expandedItems[row.itemId] == true
                        ItemDiscountCard(
                            row = row,
                            isExpanded = isExpanded,
                            onToggleExpand = { expandedItems[row.itemId] = !isExpanded },
                            onOpenInvoiceDetail = onOpenInvoiceDetail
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
            reportTitle = "Item Wise Discount",
            subtitle = "Refine date range, categories, and concession scope",
            searchPlaceholder = "Search product name, SKU, or category...",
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
                    key = "scope",
                    label = "ITEM SCOPE",
                    options = ItemDiscountScopeFilter.entries.map { it.label },
                    selected = scopeFilter.label,
                    defaultValue = ItemDiscountScopeFilter.ALL_ITEMS.label
                ),
                ItemStockFilterSection(
                    key = "sort",
                    label = "SORT BY",
                    options = ItemDiscountSortMode.entries.map { it.label },
                    selected = sortMode.label,
                    defaultValue = ItemDiscountSortMode.HIGHEST_DISCOUNT.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { result ->
                searchQuery = result.searchQuery
                selectedPeriod = result.periodPreset
                customStartIso = result.customStartIso
                customEndIso = result.customEndIso
                selectedCategory = result.category
                scopeFilter = ItemDiscountScopeFilter.entries.firstOrNull {
                    it.label == result.extras["scope"]
                } ?: ItemDiscountScopeFilter.ALL_ITEMS
                sortMode = ItemDiscountSortMode.entries.firstOrNull {
                    it.label == result.extras["sort"]
                } ?: ItemDiscountSortMode.HIGHEST_DISCOUNT
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun ItemDiscountCard(
    row: ItemDiscountRow,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit
) {
    val hasDiscount = kotlin.math.abs(row.discountGiven) > 0.0001
    val hasSales = kotlin.math.abs(row.qtySold) > 0.0001 || kotlin.math.abs(row.netSales) > 0.0001

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("item_discount_card_${row.itemId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = row.itemName,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = TxInk
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder)
                    ) {
                        Text(
                            text = row.category,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "SKU: ${row.skuCode}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (hasSales) TxSkyBg else TxSurfaceSoft,
                        border = BorderStroke(1.dp, if (hasSales) TxSkyBorder else TxBorder)
                    ) {
                        Text(
                            text = "Qty: ${formatDecimalQty(row.qtySold)} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (hasSales) TxSkyDark else TxMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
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
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ItemDiscMetricCol(
                        label = "Gross",
                        value = formatInrExact(row.grossSales),
                        labelColor = TxMuted,
                        valueColor = TxInk,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(TxBorder)
                    )
                    ItemDiscMetricCol(
                        label = "Discount",
                        value = formatInrExact(row.discountGiven),
                        labelColor = if (hasDiscount) TxAmberDark else TxMuted,
                        valueColor = if (hasDiscount) TxAmberDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(TxBorder)
                    )
                    ItemDiscMetricCol(
                        label = "Net Sales",
                        value = formatInrExact(row.netSales),
                        labelColor = if (hasSales) TxEmeraldDark else TxMuted,
                        valueColor = if (hasSales) TxEmeraldDark else TxInkSub,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(TxBorder)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Avg Disc.",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxMuted,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasDiscount) TxAmberBg else TxCard,
                            border = BorderStroke(1.dp, if (hasDiscount) TxAmberBorder else TxBorder)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2f%%", row.avgDiscountPct),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = if (hasDiscount) TxAmberDark else TxMuted,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = TxBorder, thickness = 1.dp)
                    if (!hasSales) {
                        Text(
                            text = "No sales recorded in this period (0 ${row.unit})",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    } else if (!hasDiscount) {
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
                                Text(
                                    text = "Invoice Allocation:",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxInkSub
                                )
                                Text(
                                    text = "No discounts applied",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.allocations.forEach { alloc ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpenInvoiceDetail(alloc.voucherId) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Invoice Allocation:",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInkSub
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = alloc.invoiceNo,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = TxInk
                                            )
                                            Text(
                                                text = "•",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                color = TxMuted
                                            )
                                            Text(
                                                text = formatInrExact(alloc.discountAmount),
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = TxAmberDark
                                            )
                                        }
                                    }
                                }
                            }
                        }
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

@Composable
private fun ItemDiscMetricCol(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 14.sp,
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
