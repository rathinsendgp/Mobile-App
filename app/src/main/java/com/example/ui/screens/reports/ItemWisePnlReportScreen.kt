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

private val PnlAmberDark = Color(0xFFB45309)

private enum class ItemPnlFilterMode(val label: String) {
    ALL("All Items"),
    PROFITABLE("Profitable"),
    LOW_OR_LOSS("Low / Loss")
}

private enum class ItemPnlSortMode(val label: String) {
    MARGIN("Highest Margin %"),
    PROFIT("Highest Profit"),
    SALES("Highest Sales")
}

private data class ItemPnlInvoiceRef(
    val voucherId: Long,
    val docNumber: String,
    val dateLabel: String,
    val partyName: String,
    val netSales: Double
)

private data class ItemWisePnlRow(
    val key: String,
    val itemName: String,
    val category: String,
    val hsnCode: String,
    val unit: String,
    val qtySold: Double,
    val currentStock: Double,
    val grossSales: Double,
    val discountGiven: Double,
    val netSales: Double,
    val cogs: Double,
    val invoices: List<ItemPnlInvoiceRef>
) {
    val grossProfit: Double get() = roundReportMoney(netSales - cogs)
    val marginPercent: Double get() = if (kotlin.math.abs(netSales) > 0.0001) (grossProfit / netSales) * 100.0 else 0.0
    val avgSellingRate: Double get() = if (kotlin.math.abs(qtySold) > 0.0001) netSales / qtySold else 0.0
    val avgCostRate: Double get() = if (kotlin.math.abs(qtySold) > 0.0001) cogs / qtySold else 0.0
}

private data class ItemWisePnlComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val valuationMethodLabel: String,
    val rows: List<ItemWisePnlRow>,
    val categories: List<String>
)

private fun computeItemWisePnl(
    uiState: BuildXUiState,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): ItemWisePnlComputed {
    val company = uiState.activeCompany
    val periodDisplay = formatItemStockHeaderPeriodPill(periodPreset, customStartIso, customEndIso)

    val activeStockItems = uiState.stockItems.filter { !it.isDeleted }
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val stockById = activeStockItems.associateBy { it.id }
    val stockByName = activeStockItems.associateBy { it.name.trim().lowercase(Locale.US) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    val valuationMethod = runCatching {
        org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
            .optString("stockValuationMethod", "FIFO")
            .ifBlank { "FIFO" }
    }.getOrDefault("FIFO")
    val valuationByItemId = if (uiState.stockMovements.isNotEmpty()) {
        com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(
            items = activeStockItems,
            movements = uiState.stockMovements,
            method = valuationMethod
        ).items.associateBy { it.itemId }
    } else {
        emptyMap()
    }

    val docs = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
            matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
    }

    val acc = linkedMapOf<String, ItemWisePnlRow>()

    docs.forEach { v ->
        val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
        val party = matchPartyForVoucher(v, activeParties)
        val pName = party?.name ?: v.partyName.ifBlank { "Walk-in Customer" }
        val defaultPrefix = if (isReturn) "CN" else "INV"
        val docNo = (v.officialDocNo ?: v.voucherNumber)
            .ifBlank { "$defaultPrefix-${String.format(Locale.US, "%04d", v.id)}" }
            .removePrefix("#")
        val storedLines = linesByVoucher[v.id].orEmpty()
        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                    ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
                val itemKey = stockItem?.let { "sku_${it.id}" } ?: "name_${line.itemName.lowercase(Locale.US)}"
                val itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" }
                val category = stockItem?.category?.takeIf { it.isNotBlank() }
                    ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                    ?: "General"
                val hsn = line.hsnCode.ifBlank { stockItem?.hsnCode ?: "" }
                val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                val currentStock = stockItem?.stockQuantity?.takeIf { it.isFinite() } ?: (stockItem?.quantity?.toDouble() ?: 0.0)
                val qty = line.qty.takeIf { it.isFinite() } ?: 0.0
                val rate = line.rate.takeIf { it.isFinite() } ?: 0.0
                val discountAmt = roundReportMoney(line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0)
                val grossLine = roundReportMoney((qty * rate).coerceAtLeast(0.0))
                val netTaxable = roundReportMoney(
                    if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount
                    else (grossLine - discountAmt).coerceAtLeast(0.0)
                )
                val valItem = stockItem?.let { valuationByItemId[it.id] }
                val unitCost = when {
                    valItem != null && valItem.closingQty > 0.0001 && valItem.closingValue > 0.0 ->
                        valItem.closingValue / valItem.closingQty
                    stockItem != null && stockItem.purchasePrice > 0.0 && stockItem.purchasePrice.isFinite() ->
                        stockItem.purchasePrice
                    else -> 0.0
                }
                val lineCogs = roundReportMoney(qty * unitCost)

                val signedQty = if (isReturn) -qty else qty
                val signedNet = if (isReturn) -netTaxable else netTaxable
                val signedCogs = if (isReturn) -lineCogs else lineCogs
                val addGross = if (isReturn) 0.0 else (netTaxable + discountAmt)
                val addDisc = if (isReturn) 0.0 else discountAmt

                val invRef = ItemPnlInvoiceRef(
                    voucherId = v.id,
                    docNumber = docNo,
                    dateLabel = v.dateLabel,
                    partyName = pName,
                    netSales = signedNet
                )
                val prev = acc[itemKey]
                acc[itemKey] = if (prev == null) {
                    ItemWisePnlRow(
                        key = itemKey,
                        itemName = itemName,
                        category = category,
                        hsnCode = hsn,
                        unit = unit,
                        qtySold = signedQty,
                        currentStock = currentStock,
                        grossSales = addGross,
                        discountGiven = addDisc,
                        netSales = signedNet,
                        cogs = signedCogs,
                        invoices = listOf(invRef)
                    )
                } else {
                    prev.copy(
                        qtySold = prev.qtySold + signedQty,
                        grossSales = roundReportMoney(prev.grossSales + addGross),
                        discountGiven = roundReportMoney(prev.discountGiven + addDisc),
                        netSales = roundReportMoney(prev.netSales + signedNet),
                        cogs = roundReportMoney(prev.cogs + signedCogs),
                        invoices = prev.invoices + invRef
                    )
                }
            }
        } else {
            val gstPct = v.gstPercent.coerceAtLeast(0)
            val safeAmt = if (v.amount.isFinite()) v.amount else 0.0
            val netTaxable = roundReportMoney(
                if (v.taxableValue > 0.0 && v.taxableValue.isFinite()) v.taxableValue
                else if (gstPct > 0) safeAmt / (1.0 + gstPct / 100.0) else safeAmt
            )
            val signedQty = if (isReturn) -1.0 else 1.0
            val signedNet = if (isReturn) -netTaxable else netTaxable
            val addGross = if (isReturn) 0.0 else netTaxable
            val itemKey = "hdr_general"
            val invRef = ItemPnlInvoiceRef(
                voucherId = v.id,
                docNumber = docNo,
                dateLabel = v.dateLabel,
                partyName = pName,
                netSales = signedNet
            )
            val prev = acc[itemKey]
            acc[itemKey] = if (prev == null) {
                ItemWisePnlRow(
                    key = itemKey,
                    itemName = "Invoice Supply (No Line Items)",
                    category = "General",
                    hsnCode = "",
                    unit = "PCS",
                    qtySold = signedQty,
                    currentStock = 0.0,
                    grossSales = addGross,
                    discountGiven = 0.0,
                    netSales = signedNet,
                    cogs = 0.0,
                    invoices = listOf(invRef)
                )
            } else {
                prev.copy(
                    qtySold = prev.qtySold + signedQty,
                    grossSales = roundReportMoney(prev.grossSales + addGross),
                    netSales = roundReportMoney(prev.netSales + signedNet),
                    invoices = prev.invoices + invRef
                )
            }
        }
    }

    val allCategories = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values + activeStockItems.map { it.category } + acc.values.map { it.category }
    )

    return ItemWisePnlComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = periodDisplay,
        valuationMethodLabel = valuationMethod,
        rows = acc.values.toList(),
        categories = allCategories
    )
}

private fun buildItemWisePnlExportPayload(
    data: ItemWisePnlComputed,
    rows: List<ItemWisePnlRow>
): ReportExportPayload {
    val netSales = roundReportMoney(rows.sumOf { it.netSales })
    val totalCogs = roundReportMoney(rows.sumOf { it.cogs })
    val totalProfit = roundReportMoney(netSales - totalCogs)
    val marginPct = if (kotlin.math.abs(netSales) > 0.0001) (totalProfit / netSales) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Item Wise Profit And Loss",
        subtitle = "${data.companyName} • ${data.periodLabel} • ${data.valuationMethodLabel} Cost Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Net Sales Turnover" to formatInrExact(netSales),
            "Cost of Goods (COGS)" to formatInrExact(totalCogs),
            "Gross Profit" to formatInrExact(totalProfit),
            "Combined Margin" to String.format(Locale.US, "%.1f%%", marginPct)
        ),
        headers = listOf("Item Name", "Category", "Qty Sold", "Gross Sales", "Discount", "Net Sales", "COGS", "Gross Profit", "Margin %"),
        rows = rows.map { r ->
            listOf(
                r.itemName,
                r.category,
                "${formatDecimalQty(r.qtySold)} ${r.unit}",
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
fun ItemWisePnlReportScreen(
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
    var selectedFilterMode by remember { mutableStateOf(ItemPnlFilterMode.ALL) }
    var selectedSortMode by remember { mutableStateOf(ItemPnlSortMode.MARGIN) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }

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
        uiState.parties,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeItemWisePnl(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, selectedFilterMode, selectedSortMode, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.category.equals(selectedCategory, ignoreCase = true)
            val matchesMode = when (selectedFilterMode) {
                ItemPnlFilterMode.ALL -> true
                ItemPnlFilterMode.PROFITABLE -> r.grossProfit > 0.0
                ItemPnlFilterMode.LOW_OR_LOSS -> r.grossProfit <= 0.0 || r.marginPercent < 10.0
            }
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.hsnCode.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesMode && matchesSearch
        }
        when (selectedSortMode) {
            ItemPnlSortMode.MARGIN -> list.sortedByDescending { it.marginPercent }
            ItemPnlSortMode.PROFIT -> list.sortedByDescending { it.grossProfit }
            ItemPnlSortMode.SALES -> list.sortedByDescending { it.netSales }
        }
    }

    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalCogs = filteredRows.sumOf { it.cogs }
    val totalGrossProfit = totalNetSales - totalCogs
    val combinedMargin = if (totalNetSales > 0.0) (totalGrossProfit / totalNetSales) * 100.0 else 0.0

    val activeFilterCount = remember(
        searchQuery,
        selectedPeriod,
        selectedCategory,
        selectedFilterMode,
        selectedSortMode
    ) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != "This Month") count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (selectedFilterMode != ItemPnlFilterMode.ALL) count++
        if (selectedSortMode != ItemPnlSortMode.MARGIN) count++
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
                    val doc = ItemStockReportPdfBuilder.buildItemWisePnlDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        scopeMode = selectedFilterMode.label,
                        sortMode = selectedSortMode.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Wise P&L PDF saved") }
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
                    val payload = buildItemWisePnlExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Wise P&L Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Item Wise P&L",
            companyName = computed.companyName,
            periodLabel = computed.periodLabel,
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildItemWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeMode = selectedFilterMode.label,
                    sortMode = selectedSortMode.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Item_Wise_PnL_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildItemWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeMode = selectedFilterMode.label,
                    sortMode = selectedSortMode.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildItemWisePnlDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    scopeMode = selectedFilterMode.label,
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
                    ItemStockSummaryCard(
                        title = "Item P&L Summary",
                        badgeText = "${filteredRows.size} ${if (filteredRows.size == 1) "Item" else "Items"}",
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
                        title = "Detailed Item P&L Register",
                        rightCaption = "${filteredRows.size} ${if (filteredRows.size == 1) "Item" else "Items"}"
                    )
                }
            }

            if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No traded items match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
                }
            } else {
                items(filteredRows, key = { it.key }) { row ->
                    val isExpanded = expandedKeys[row.key] == true
                    ItemWisePnlCard(
                        row = row,
                        valuationMethodLabel = computed.valuationMethodLabel,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedKeys.clear()
                            } else {
                                expandedKeys.clear()
                                expandedKeys[row.key] = true
                            }
                        },
                        onOpenInvoice = onOpenInvoiceDetail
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
            reportTitle = "Item Wise P&L",
            subtitle = "Refine date range, categories, and profitability scope",
            searchPlaceholder = "Search product name, HSN, or category...",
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
                    key = "profitability",
                    label = "PROFITABILITY SCOPE",
                    options = ItemPnlFilterMode.entries.map { it.label },
                    selected = selectedFilterMode.label,
                    defaultValue = ItemPnlFilterMode.ALL.label
                ),
                ItemStockFilterSection(
                    key = "sort",
                    label = "SORT BY",
                    options = ItemPnlSortMode.entries.map { it.label },
                    selected = selectedSortMode.label,
                    defaultValue = ItemPnlSortMode.MARGIN.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { result ->
                searchQuery = result.searchQuery
                selectedPeriod = result.periodPreset
                customStartIso = result.customStartIso
                customEndIso = result.customEndIso
                selectedCategory = result.category
                selectedFilterMode = ItemPnlFilterMode.entries.firstOrNull {
                    it.label == result.extras["profitability"]
                } ?: ItemPnlFilterMode.ALL
                selectedSortMode = ItemPnlSortMode.entries.firstOrNull {
                    it.label == result.extras["sort"]
                } ?: ItemPnlSortMode.MARGIN
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun ItemWisePnlCard(
    row: ItemWisePnlRow,
    valuationMethodLabel: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onOpenInvoice: (Long) -> Unit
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
            .testTag("item_pnl_card_${row.key}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.itemName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = TxInk
                )
                Text(
                    text = "${row.category} • HSN: ${row.hsnCode.ifBlank { "-" }} • ${formatDecimalQty(row.qtySold)} ${row.unit} Sold",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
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
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PnlMatrixCell("GROSS", formatInrExact(row.grossSales), TxMuted, TxInk, Modifier.weight(1f))
                    PnlMatrixCell(
                        "DISC.",
                        formatInrExact(row.discountGiven),
                        if (row.discountGiven > 0.0) PnlAmberDark else TxMuted,
                        if (row.discountGiven > 0.0) PnlAmberDark else TxMuted,
                        Modifier.weight(1f)
                    )
                    PnlMatrixCell("NET SALES", formatInrExact(row.netSales), TxMuted, TxInk, Modifier.weight(1f))
                    PnlMatrixCell("COGS", formatInrExact(row.cogs), TxMuted, TxInk, Modifier.weight(1f))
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Avg Sale Rate: ${formatInrExact(row.avgSellingRate)}/${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = TxInk
                            )
                            Text(
                                text = "$valuationMethodLabel Cost: ${formatInrExact(row.avgCostRate)}/${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                        Text(
                            text = "Closing Stock on Hand: ${formatDecimalQty(row.currentStock)} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = TxSkyDark
                        )
                        if (row.invoices.isNotEmpty()) {
                            HorizontalDivider(color = TxBorder, thickness = 1.dp)
                            row.invoices.forEach { inv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenInvoice(inv.voucherId) }
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${inv.docNumber} • ${inv.partyName}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatInrExact(inv.netSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = TxSkyDark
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
private fun PnlMatrixCell(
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
