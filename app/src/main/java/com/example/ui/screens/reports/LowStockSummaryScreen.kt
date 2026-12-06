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

private enum class LowStockFilterBucket(val label: String) {
    ALL("All Low Stock"),
    ZERO_OR_NEG("Out / Negative"),
    BELOW_BUFFER("Below Buffer")
}

private data class LowStockProductRow(
    val id: Long,
    val name: String,
    val category: String,
    val hsnCode: String,
    val unit: String,
    val gstRate: Int,
    val purchaseRate: Double,
    val saleRate: Double,
    val currentQty: Double,
    val minReorderQty: Double
) {
    val stockValue: Double get() = roundReportMoney(currentQty.coerceAtLeast(0.0) * purchaseRate)
    val deficitUnits: Double get() = (minReorderQty - currentQty).coerceAtLeast(0.0)
    val estReplenishCost: Double get() = roundReportMoney(deficitUnits * purchaseRate)
    val statusBadge: String
        get() = when {
            currentQty < -0.0001 -> "Negative Stock"
            kotlin.math.abs(currentQty) <= 0.0001 -> "Out of Stock"
            else -> "Low Stock"
        }
}

private data class LowStockComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<LowStockProductRow>,
    val categories: List<String>
)

private fun computeLowStockSummary(
    uiState: BuildXUiState,
    periodLabel: String,
    customStartIso: String,
    customEndIso: String
): LowStockComputed {
    val company = uiState.activeCompany
    val activeItems = uiState.stockItems.filter {
        !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds
    }

    val lowRows = activeItems.mapNotNull { item ->
        val qty = if (item.stockQuantity.isFinite()) item.stockQuantity else item.quantity.toDouble()
        val minReorder = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
        if (qty > minReorder + 0.0001) return@mapNotNull null

        val category = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val purchaseRate = item.purchasePrice.takeIf { it > 0.0 && it.isFinite() } ?: item.salePrice.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        val saleRate = item.salePrice.takeIf { it.isFinite() } ?: 0.0
        LowStockProductRow(
            id = item.id,
            name = item.name,
            category = category,
            hsnCode = item.hsnCode.ifBlank { "—" },
            unit = unit,
            gstRate = item.gstRate,
            purchaseRate = purchaseRate,
            saleRate = saleRate,
            currentQty = qty,
            minReorderQty = minReorder
        )
    }.sortedWith(compareBy<LowStockProductRow> { it.currentQty }.thenByDescending { it.deficitUnits })

    val allCats = (uiState.itemCategories.values + lowRows.map { it.category })
        .filter { it.isNotBlank() }

    return LowStockComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = formatItemStockPeriodBarText(periodLabel, customStartIso, customEndIso),
        rows = lowRows,
        categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(allCats)
    )
}

private fun buildLowStockExportPayload(
    data: LowStockComputed,
    rows: List<LowStockProductRow>
): ReportExportPayload {
    val negCount = rows.count { it.currentQty < -0.0001 }
    val deficitUnits = rows.sumOf { it.deficitUnits }
    val atRiskVal = roundReportMoney(rows.sumOf { it.stockValue })
    return ReportExportPayload(
        title = "Low Stock Summary Report",
        subtitle = "${data.companyName} • ${data.periodLabel} • Real-time Reorder Buffer",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Low Stock Items" to "${rows.size} Items",
            "Negative Stock" to "$negCount Items",
            "Buffer Deficit" to "${formatDecimalQty(deficitUnits)} Units",
            "At-Risk Valuation" to formatInrExact(atRiskVal)
        ),
        headers = listOf("Product Name", "Category", "Purchase Rate", "Sale Rate", "Current", "Min Reorder", "Deficit", "Stock Value", "Status"),
        rows = rows.map { r ->
            listOf(
                r.name,
                r.category,
                formatInrExact(r.purchaseRate),
                formatInrExact(r.saleRate),
                "${formatDecimalQty(r.currentQty)} ${r.unit}",
                "${formatDecimalQty(r.minReorderQty)} ${r.unit}",
                "${formatDecimalQty(r.deficitUnits)} ${r.unit}",
                formatInrExact(r.stockValue),
                r.statusBadge
            )
        }
    )
}

@Composable
fun LowStockSummaryScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var selectedBucket by remember { mutableStateOf(LowStockFilterBucket.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedIds = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeLowStockSummary(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, selectedBucket, queryLower) {
        computed.rows.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, ignoreCase = true)
            val matchesBucket = when (selectedBucket) {
                LowStockFilterBucket.ALL -> true
                LowStockFilterBucket.ZERO_OR_NEG -> r.currentQty <= 0.0001
                LowStockFilterBucket.BELOW_BUFFER -> r.currentQty > 0.0001 && r.currentQty <= r.minReorderQty + 0.0001
            }
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.name.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.hsnCode.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesBucket && matchesSearch
        }
    }

    val outOrNegCount = filteredRows.count { it.currentQty <= 0.0001 }
    val bufferDeficitUnits = filteredRows.sumOf { it.deficitUnits }
    val atRiskValuation = roundReportMoney(filteredRows.sumOf { it.stockValue })

    val activeFilterCount = listOf(
        selectedPeriod != "This Month",
        !ItemDisplaySanitizer.isAllItemCategories(selectedCategory),
        selectedBucket != LowStockFilterBucket.ALL,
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
                    val doc = ItemStockReportPdfBuilder.buildLowStockSummaryDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        bucketLabel = selectedBucket.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Low Stock Summary PDF saved") }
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
                    val payload = buildLowStockExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open Excel stream")
                }
            }
            res.onSuccess { onShowFeedback("Low Stock Summary Excel exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Low Stock Summary",
            companyName = computed.companyName,
            periodLabel = formatItemStockHeaderPeriodPill(selectedPeriod, customStartIso, customEndIso),
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildLowStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    bucketLabel = selectedBucket.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Low_Stock_Summary_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildLowStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    bucketLabel = selectedBucket.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildLowStockSummaryDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    bucketLabel = selectedBucket.label,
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
                    periodText = computed.periodLabel,
                    activeFilterCount = activeFilterCount,
                    onOpenFilters = { showFilterSheet = true }
                )
            }

            item {
                ItemStockSummaryCard(
                    title = "Reorder Alert Summary",
                    badgeText = "${filteredRows.size} Breaches",
                    tiles = listOf(
                        ItemStockKpiTile("Low Items", "${filteredRows.size}", ItemStockKpiTone.SLATE),
                        ItemStockKpiTile("At-Risk Val", formatInrCompactMetric(atRiskValuation), ItemStockKpiTone.AMBER),
                        ItemStockKpiTile("Deficit Qty", formatDecimalQty(bufferDeficitUnits), ItemStockKpiTone.EMERALD),
                        ItemStockKpiTile("Out / Neg", "$outOrNegCount", ItemStockKpiTone.ROSE)
                    )
                )
            }

            item {
                ReportRegisterSectionTitle(
                    title = "Low Stock Product Register",
                    rightCaption = "${filteredRows.size} Items"
                )
            }

            if (filteredRows.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No low stock items match filters",
                        subtitle = "All tracked items are above reorder buffer or try resetting filters."
                    )
                }
            } else {
                items(filteredRows, key = { it.id }) { row ->
                    val isExpanded = expandedIds[row.id] == true
                    LowStockProductCard(
                        row = row,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedIds.clear()
                            } else {
                                expandedIds.clear()
                                expandedIds[row.id] = true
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
            reportTitle = "Low Stock Summary",
            subtitle = "Refine date range, category, and reorder severity",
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
                    key = "bucket",
                    label = "REORDER SEVERITY",
                    options = LowStockFilterBucket.entries.map { it.label },
                    selected = selectedBucket.label,
                    defaultValue = LowStockFilterBucket.ALL.label
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { res ->
                searchQuery = res.searchQuery
                selectedPeriod = res.periodPreset
                customStartIso = res.customStartIso
                customEndIso = res.customEndIso
                selectedCategory = res.category
                val bLabel = res.extras["bucket"] ?: LowStockFilterBucket.ALL.label
                selectedBucket = LowStockFilterBucket.entries.firstOrNull { it.label == bLabel } ?: LowStockFilterBucket.ALL
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun LowStockProductCard(
    row: LowStockProductRow,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .testTag("low_stock_card_${row.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = row.name.uppercase(Locale.getDefault()),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = TxInk
            )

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
                    LowStockMatrixCell("PURCHASE", formatInrExact(row.purchaseRate), TxInk, Modifier.weight(1f))
                    LowStockMatrixCell("SALE RATE", formatInrExact(row.saleRate), TxInk, Modifier.weight(1f))
                    LowStockMatrixCell("CURRENT", "${formatDecimalQty(row.currentQty)} ${row.unit}", TxRoseDark, Modifier.weight(1f))
                    LowStockMatrixCell("MIN REORDER", "${formatDecimalQty(row.minReorderQty)} ${row.unit}", TxInk, Modifier.weight(1f))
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Stock Value:",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.stockValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxInk
                    )
                }
                ReportPillTag(row.statusBadge, TxRoseBg, TxRoseDark)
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Category: ${row.category}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = TxInk
                            )
                            Text(
                                text = "HSN: ${row.hsnCode} • GST ${row.gstRate}%",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Deficit to Buffer: ${formatDecimalQty(row.deficitUnits)} ${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TxRoseDark
                            )
                            Text(
                                text = "Est. PO Cost: ${formatInrExact(row.estReplenishCost)}",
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

@Composable
private fun LowStockMatrixCell(
    label: String,
    value: String,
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
            fontSize = 12.sp,
            color = TxMuted,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
