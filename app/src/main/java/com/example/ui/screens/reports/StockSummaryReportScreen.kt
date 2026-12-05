package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private val StockAmberBg = Color(0xFFFFFBEB)
private val StockAmberBorder = Color(0xFFFDE68A)
private val StockAmberDark = Color(0xFFB45309)
private val StockAmberDot = Color(0xFFF59E0B)
private val StockRoseDot = Color(0xFFE11D48)
private val StockEmeraldDot = Color(0xFF059669)

private enum class StockSummaryTab {
    ALL,
    LOW_STOCK,
    OUT_OF_STOCK,
    CATEGORIES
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
    val quantity: Int,
    val salePrice: Double,
    val gstRate: Int,
    val reorderLevel: Int,
    val barcode: String,
    val stockValue: Double,
    val health: StockHealthState
)

private data class StockCategorySummary(
    val name: String,
    val itemCount: Int,
    val totalQty: Int,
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
    val totalQty: Int get() = rows.sumOf { it.quantity }
    val totalValuation: Double get() = rows.sumOf { it.stockValue }
    val inStockCount: Int get() = rows.count { it.health == StockHealthState.IN_STOCK }
    val lowStockCount: Int get() = rows.count { it.health == StockHealthState.LOW_STOCK }
    val outOfStockCount: Int get() = rows.count { it.health == StockHealthState.ZERO_STOCK || it.health == StockHealthState.NEGATIVE_STOCK }
}

private fun formatStockQty(qty: Int): String {
    val absQty = kotlin.math.abs(qty)
    val sign = if (qty < 0) "-" else ""
    return when {
        absQty >= 100_000 -> String.format(Locale.US, "%s%.1fL", sign, absQty / 100_000.0)
        absQty >= 10_000 -> String.format(Locale.US, "%s%.1fK", sign, absQty / 1_000.0)
        else -> "$sign${com.example.viewmodel.formatIndianLong(absQty.toLong())}"
    }
}

private fun computeStockSummary(
    uiState: BuildXUiState,
    periodLabel: String
): StockSummaryComputed {
    val company = uiState.activeCompany
    val periodDisplay = when (periodLabel) {
        "This Month (Nov)" -> "This Month (Nov 01 - Nov 30)"
        "Last Month (Oct)" -> "Last Month (Oct 01 - Oct 31)"
        "This Quarter (Q3)" -> "This Quarter (Oct 01 - Dec 31)"
        else -> "FY 2026-27 (Apr 01 - Mar 31)"
    }

    val activeItems = uiState.stockItems.filter { it.isActive && it.id !in uiState.inactiveItemIds && !it.isService }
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
        val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert.toInt() else (uiState.itemLowStockAlerts[item.id] ?: 10)).coerceAtLeast(1)
        val barcode = item.barcode.ifBlank { uiState.itemBarcodes[item.id].orEmpty() }
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        // Windows stockValuationEngine parity: value stock at FIFO/Weighted Avg cost (fallback purchasePrice, then salePrice)
        val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
        val stockValue = fifoResult[item.id]?.closingValue ?: (item.stockQuantity.coerceAtLeast(0.0) * unitCost)
        val health = when {
            item.quantity < 0 -> StockHealthState.NEGATIVE_STOCK
            item.quantity == 0 -> StockHealthState.ZERO_STOCK
            item.quantity <= reorder -> StockHealthState.LOW_STOCK
            else -> StockHealthState.IN_STOCK
        }
        StockSummaryRow(
            id = item.id,
            name = item.name,
            category = category,
            hsnCode = item.hsnCode.ifBlank { "—" },
            unit = unit,
            quantity = item.quantity,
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
            totalValue = catRows.sumOf { it.stockValue },
            lowOrOutCount = catRows.count { it.health != StockHealthState.IN_STOCK }
        )
    }.sortedByDescending { it.totalValue }

    return StockSummaryComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        periodDisplay = periodDisplay,
        rows = rows,
        categories = listOf("All Categories") + distinctCategories,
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
                "${row.quantity}",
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(StockSummaryTab.ALL) }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedItems = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        uiState.itemBarcodes,
        selectedPeriod
    ) {
        computeStockSummary(uiState, selectedPeriod)
    }

    val categoryScopedRows = remember(computed.rows, selectedCategory) {
        if (selectedCategory == "All Categories") computed.rows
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
        selectedCategory != "All Categories",
        activeTab != StockSummaryTab.ALL,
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
                    val payload = buildStockSummaryExportPayload(computed, filteredRows, selectedCategory)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodOptions = listOf(
        "This Month (Nov)",
        "Last Month (Oct)",
        "This Quarter (Q3)",
        "FY 2026-27"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Action Bar
        Surface(
            color = TxCard,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("stock_summary_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TxInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stock Summary",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${computed.companyName} • ${computed.fyLabel}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ReportPillTag("${computed.totalItems} Items", TxSkyBg, TxSkyDark)
                }

                // Export Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StockActionChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = Color(0xFFFECACA),
                        tag = "stock_summary_pdf_btn",
                        onClick = { pdfLauncher.launch("BuildX_Stock_Summary_$periodSlug.pdf") }
                    )
                    StockActionChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "stock_summary_excel_btn",
                        onClick = { excelLauncher.launch("BuildX_Stock_Summary_$periodSlug.xlsx") }
                    )
                    StockActionChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "stock_summary_whatsapp_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Stock Summary — ${computed.companyName}")
                                appendLine("Period: ${computed.periodDisplay}")
                                appendLine("Total Items: ${filteredRows.size} | Total Qty: ${formatStockQty(filteredRows.sumOf { it.quantity })}")
                                appendLine("Stock Valuation: ${formatInrExact(filteredRows.sumOf { it.stockValue })}")
                                append("In Stock: ${computed.inStockCount} | Low Stock: ${computed.lowStockCount} | Out of Stock: ${computed.outOfStockCount}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Stock Summary Report")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Stock Summary")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    StockActionChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "stock_summary_print_btn",
                        onClick = {
                            printReportPayload(context, buildStockSummaryExportPayload(computed, filteredRows, selectedCategory), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Content
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Controls & KPI Matrix
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Period Bar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Period: ${computed.periodDisplay}",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (activeFilterCount > 0) {
                                            selectedCategory = "All Categories"
                                            activeTab = StockSummaryTab.ALL
                                            searchQuery = ""
                                            onShowFeedback("Stock filters cleared")
                                        } else {
                                            periodMenuOpen = true
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .testTag("stock_summary_filters_btn")
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (activeFilterCount > 0) "Reset ($activeFilterCount)" else "Filters",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxSkyDark
                                )
                            }
                        }
                    }

                    // Stock Summary Overview KPI Matrix (Clean White Card)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(TxSkyBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Inventory2,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = "STOCK SUMMARY OVERVIEW",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.4.sp,
                                        color = TxInk
                                    )
                                }
                                ReportPillTag("${computed.totalItems} Items", TxSkyBg, TxSkyDark)
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Total Quantity
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "TOTAL QUANTITY",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = TxMuted
                                        )
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = formatStockQty(computed.totalQty),
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 17.sp,
                                                color = TxInk
                                            )
                                            Text(
                                                text = "PCS",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = TxMuted,
                                                modifier = Modifier.padding(bottom = 2.dp)
                                            )
                                        }
                                    }
                                }

                                // Stock Valuation
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "STOCK VALUATION",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = TxMuted
                                        )
                                        Text(
                                            text = formatInrExact(computed.totalValuation),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp,
                                            color = TxSkyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // In Stock
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxEmeraldBg,
                                    border = BorderStroke(1.dp, TxEmeraldBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "IN STOCK",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxEmeraldDark
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(StockEmeraldDot)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${computed.inStockCount}",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 16.sp,
                                                color = TxEmeraldDark
                                            )
                                            Text(
                                                text = "Items",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 10.sp,
                                                color = TxEmeraldDark,
                                                modifier = Modifier.padding(bottom = 1.dp)
                                            )
                                        }
                                    }
                                }

                                // Low / Reorder
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StockAmberBg,
                                    border = BorderStroke(1.dp, StockAmberBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "LOW / REORDER",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = StockAmberDark
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(StockAmberDot)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${computed.lowStockCount}",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 16.sp,
                                                color = StockAmberDark
                                            )
                                            Text(
                                                text = "Items",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 10.sp,
                                                color = StockAmberDark,
                                                modifier = Modifier.padding(bottom = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Date & Category Dropdown Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Date / Period Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { periodMenuOpen = true }
                                    .testTag("stock_summary_period_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "DATE / PERIOD",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxMuted
                                            )
                                            Text(
                                                text = selectedPeriod,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = TxMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = periodMenuOpen,
                                onDismissRequest = { periodMenuOpen = false }
                            ) {
                                periodOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedPeriod = opt
                                            periodMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        // Product Category Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, if (selectedCategory != "All Categories") TxSkyBorder else TxBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { categoryMenuOpen = true }
                                    .testTag("stock_summary_category_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "PRODUCT CATEGORY",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxMuted
                                            )
                                            val catText = if (selectedCategory == "All Categories") {
                                                "All (${(computed.categories.size - 1).coerceAtLeast(0)})"
                                            } else selectedCategory
                                            Text(
                                                text = catText,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = TxMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = categoryMenuOpen,
                                onDismissRequest = { categoryMenuOpen = false }
                            ) {
                                computed.categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedCategory = cat
                                            if (activeTab == StockSummaryTab.CATEGORIES) {
                                                activeTab = StockSummaryTab.ALL
                                            }
                                            categoryMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TxMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search Item Name, HSN, or Category...",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.5.sp,
                                        color = TxInk
                                    ),
                                    cursorBrush = SolidColor(TxSky),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stock_summary_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = TxMuted,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    // Filter Pills Strip (Clean Light Pills)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        StockFilterPill(
                            label = "All Items (${categoryScopedRows.size})",
                            isActive = activeTab == StockSummaryTab.ALL,
                            dotColor = null,
                            leadingIcon = null,
                            tag = "stock_tab_all",
                            onClick = { activeTab = StockSummaryTab.ALL }
                        )
                        StockFilterPill(
                            label = "Low Stock (${categoryScopedRows.count { it.health == StockHealthState.LOW_STOCK }})",
                            isActive = activeTab == StockSummaryTab.LOW_STOCK,
                            dotColor = StockAmberDot,
                            leadingIcon = null,
                            tag = "stock_tab_low",
                            onClick = { activeTab = StockSummaryTab.LOW_STOCK }
                        )
                        StockFilterPill(
                            label = "Out of Stock (${categoryScopedRows.count { it.health == StockHealthState.ZERO_STOCK || it.health == StockHealthState.NEGATIVE_STOCK }})",
                            isActive = activeTab == StockSummaryTab.OUT_OF_STOCK,
                            dotColor = StockRoseDot,
                            leadingIcon = null,
                            tag = "stock_tab_out",
                            onClick = { activeTab = StockSummaryTab.OUT_OF_STOCK }
                        )
                        StockFilterPill(
                            label = "Categories (${computed.categoryBreakdown.size})",
                            isActive = activeTab == StockSummaryTab.CATEGORIES,
                            dotColor = null,
                            leadingIcon = Icons.Rounded.Category,
                            tag = "stock_tab_categories",
                            onClick = { activeTab = StockSummaryTab.CATEGORIES }
                        )
                    }

                    // Register Section Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (activeTab == StockSummaryTab.CATEGORIES) "CATEGORY VALUATION" else "ITEM REGISTER",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TxInk
                            )
                            Text(
                                text = if (activeTab == StockSummaryTab.CATEGORIES) {
                                    "(${computed.categoryBreakdown.size} Groups)"
                                } else {
                                    "(${filteredRows.size} Items)"
                                },
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }
                        Text(
                            text = formatInrExact(filteredRows.sumOf { it.stockValue }),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TxSkyDark
                        )
                    }
                }
            }

            // Category View or Item Cards
            if (activeTab == StockSummaryTab.CATEGORIES) {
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
                                    fontSize = 13.5.sp,
                                    color = TxInk
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ReportPillTag("${cat.itemCount} Items", TxSurfaceSoft, TxMuted)
                                    ReportPillTag("${formatStockQty(cat.totalQty)} PCS", TxEmeraldBg, TxEmeraldDark)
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
                                    fontSize = 13.5.sp,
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
            } else if (filteredRows.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(TxSurfaceSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = TxMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "No Stock Items Found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            Text(
                                text = "Try clearing your category filter, status tab, or search term.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxMuted,
                                textAlign = TextAlign.Center
                            )
                            if (activeFilterCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = TxSkyBg,
                                    border = BorderStroke(1.dp, TxSkyBorder),
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            selectedCategory = "All Categories"
                                            activeTab = StockSummaryTab.ALL
                                            searchQuery = ""
                                        }
                                        .testTag("stock_summary_reset_empty_btn")
                                ) {
                                    Text(
                                        text = "Reset Filters",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TxSkyDark,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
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

            // Bottom Footer Summary + Return Button
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "VISIBLE STOCK VALUATION",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = TxSkyDark
                                )
                                Text(
                                    text = "${filteredRows.size} Items • ${formatStockQty(filteredRows.sumOf { it.quantity })} Units",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TxMuted
                                )
                            }
                            Text(
                                text = formatInrExact(filteredRows.sumOf { it.stockValue }),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = TxSkyDark
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack)
                            .testTag("stock_summary_return_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = TxSkyDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Return to Reports Overview",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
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
                fontSize = 13.5.sp,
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
                        fontSize = 11.5.sp,
                        color = TxMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = qtyPillBg
                    ) {
                        Text(
                            text = "${row.quantity} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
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
                        fontSize = 11.5.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.stockValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp,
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
                                fontSize = 11.sp,
                                color = TxInk
                            )
                            Text(
                                text = "Rate: ${formatInrExact(row.salePrice)} / ${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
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
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                            Text(
                                text = "Reorder Alert: ≤ ${row.reorderLevel}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                        }
                        if (row.barcode.isNotBlank()) {
                            Text(
                                text = "Barcode: ${row.barcode}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockFilterPill(
    label: String,
    isActive: Boolean,
    dotColor: Color?,
    leadingIcon: ImageVector?,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isActive) TxSkyBg else TxCard,
        border = BorderStroke(1.dp, if (isActive) TxSkyBorder else TxBorder),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isActive) TxSkyDark else TxMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                color = if (isActive) TxSkyDark else TxInk
            )
        }
    }
}

@Composable
private fun StockActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = tint
            )
        }
    }
}
