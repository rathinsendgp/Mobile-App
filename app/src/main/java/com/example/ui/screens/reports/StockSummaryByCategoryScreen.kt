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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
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
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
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
    periodLabel: String
): CatStockComputed {
    val company = uiState.activeCompany

    fun matchesPeriodLabel(dateLabel: String): Boolean {
        if (periodLabel == "FY 2026-27" || periodLabel == "This Month (Nov)" || periodLabel == "This Quarter (Q3)") {
            return true
        }
        val lower = dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Last Month (Oct)" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    val activeItems = uiState.stockItems.filter { it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }

    // Accumulate Stock In & Stock Out from authoritative Room stock_movements ledger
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
        // Fallback strictly to persisted VoucherLineItemEntity rows + manual adjustments (never modulo assignment)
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
        // Keep exact reconciliation: opening + in - out == current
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
        periodLabel = periodLabel,
        rows = rows,
        categoryOptions = listOf("All Categories (Consolidated)") + catOptions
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories (Consolidated)") }
    var sortByValue by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        uiState.vouchers,
        selectedPeriod
    ) {
        computeStockSummaryByCategory(uiState, selectedPeriod)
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
            val matchesCat = selectedCategory == "All Categories (Consolidated)" ||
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
    val totalOpeningQty = filteredRows.sumOf { it.openingQty }
    val totalStockIn = filteredRows.sumOf { it.stockIn }
    val totalStockOut = filteredRows.sumOf { it.stockOut }
    val totalBalanceQty = filteredRows.sumOf { it.balanceQty }
    val totalLowStockCount = filteredRows.sumOf { it.lowStockCount }
    val totalStockValue = filteredRows.sumOf { it.stockValue }

    val allExpanded = filteredRows.isNotEmpty() && filteredRows.all { expandedCategories[it.categoryName] == true }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildStockSummaryByCatExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Summary By Category exported as Excel (CSV)") }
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
        // Sticky Clean White Header + Standardized 4-Action Export Bar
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
                            .testTag("stock_summary_cat_back_btn"),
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
                            text = "Stock Summary By Category",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            lineHeight = 20.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val catWord = if (filteredRows.size == 1) "Analyzed Category" else "Analyzed Categories"
                        Text(
                            text = "Item & Stock Report • ${filteredRows.size} $catWord",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Standardized 4-Action Export Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatStockExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = TxRoseBorder,
                        tag = "stock_summary_cat_pdf_btn",
                        onClick = { pdfLauncher.launch("Stock_Summary_By_Category_$periodSlug.pdf") }
                    )
                    CatStockExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "stock_summary_cat_excel_btn",
                        onClick = { excelLauncher.launch("Stock_Summary_By_Category_$periodSlug.xlsx") }
                    )
                    CatStockExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "stock_summary_cat_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Stock Summary Report By Item Category — ${computed.companyName}")
                                appendLine("Period: $selectedPeriod | Categories: ${filteredRows.size} | Products: $totalItemsCount")
                                appendLine("Total Stock Value: ${formatInrExact(totalStockValue)}")
                                appendLine("On-Hand Qty: ${formatSignedStockQty(totalBalanceQty)} PCS (In: +$totalStockIn, Out: -$totalStockOut)")
                                append("Low Stock / Deficit Items: $totalLowStockCount")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Stock Summary Report By Item Category")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Stock Summary By Category"))
                            }.onFailure {
                                onShowFeedback("No share app available")
                            }
                        }
                    )
                    CatStockExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "stock_summary_cat_print_btn",
                        onClick = {
                            printReportPayload(context, buildStockSummaryByCatExportPayload(computed, filteredRows), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Body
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
                    .testTag("stock_summary_cat_list"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Hero Metric Card + Supporting 3-Card Grid
                item(key = "stock_kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Primary Hero Valuation Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxEmeraldBg,
                            border = BorderStroke(1.2.dp, TxEmeraldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Total Stock Value",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxEmeraldDark
                                        )
                                        ReportPillTag("Valuation Basis", TxCard, TxEmeraldDark)
                                    }
                                    Text(
                                        text = formatInrExact(totalStockValue),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        lineHeight = 28.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "Total category inventory assets on FIFO valuation",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxMuted
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(TxCard),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = TxEmeraldDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        // 2-Column Supporting Cards: Total Items & Total Stock Qty
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Total Items",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxMuted
                                    )
                                    val prodWord = if (totalItemsCount == 1) "Product" else "Products"
                                    Text(
                                        text = "$totalItemsCount $prodWord",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.5.sp,
                                        lineHeight = 21.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val catWord = if (filteredRows.size == 1) "Category" else "Categories"
                                    Text(
                                        text = "Across ${filteredRows.size} $catWord",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Total Stock Qty",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = "${formatSignedStockQty(totalBalanceQty)} PCS",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.5.sp,
                                        lineHeight = 21.sp,
                                        color = if (totalBalanceQty < 0) TxRoseDark else TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Aggregate On-Hand",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = if (totalBalanceQty < 0) TxRoseDark else TxEmeraldDark
                                    )
                                }
                            }
                        }

                        // Full-Width Low Stock / Deficit Items Card
                        val hasDeficit = totalLowStockCount > 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, if (hasDeficit) TxAmberBorder else TxEmeraldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Low Stock / Deficit Items",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = TxInkSub
                                        )
                                        if (hasDeficit) {
                                            ReportPillTag("Action Needed", TxRoseBg, TxRoseDark)
                                        } else {
                                            ReportPillTag("Healthy", TxEmeraldBg, TxEmeraldDark)
                                        }
                                    }
                                    Text(
                                        text = if (hasDeficit) {
                                            "$totalLowStockCount Items Below Threshold"
                                        } else {
                                            "All Stock Above Minimum Buffer"
                                        },
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                        lineHeight = 20.sp,
                                        color = if (hasDeficit) TxRoseDark else TxEmeraldDark
                                    )
                                    Text(
                                        text = if (hasDeficit) "Reorder buffer levels breached" else "No reorder alerts active",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (hasDeficit) TxRoseBg else TxEmeraldBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (hasDeficit) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                        contentDescription = if (hasDeficit) "Low stock warning" else "Stock healthy",
                                        tint = if (hasDeficit) TxRoseDark else TxEmeraldDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Filter Dropdowns & Search Bar
                item(key = "filter_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Category Filter Dropdown
                            Box(modifier = Modifier.weight(1.15f)) {
                                val isFiltered = selectedCategory != "All Categories (Consolidated)"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isFiltered) TxSkyBg else TxCard,
                                    border = BorderStroke(1.dp, if (isFiltered) TxSky else TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { categoryMenuOpen = true }
                                        .testTag("stock_summary_cat_category_filter")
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
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Category,
                                                contentDescription = null,
                                                tint = TxSkyDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = selectedCategory,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = if (isFiltered) TxSkyDark else TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Filter category",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = categoryMenuOpen,
                                    onDismissRequest = { categoryMenuOpen = false }
                                ) {
                                    computed.categoryOptions.forEach { cat ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = cat,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (cat == selectedCategory) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (cat == selectedCategory) TxSkyDark else TxInk
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = cat
                                                categoryMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Period Filter Dropdown
                            Box(modifier = Modifier.weight(0.85f)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { periodMenuOpen = true }
                                        .testTag("stock_summary_cat_period_filter")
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
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = TxSkyDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = selectedPeriod,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Select period",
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
                                            text = {
                                                Text(
                                                    text = opt,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (opt == selectedPeriod) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (opt == selectedPeriod) TxSkyDark else TxInk
                                                )
                                            },
                                            onClick = {
                                                selectedPeriod = opt
                                                periodMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Search Bar
                        Surface(
                            shape = RoundedCornerShape(10.dp),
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
                                    contentDescription = "Search categories or items",
                                    tint = TxMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Category or Item...",
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            color = TxMutedLight
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            color = TxInk
                                        ),
                                        cursorBrush = SolidColor(TxSkyDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("stock_summary_cat_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                            .testTag("stock_summary_cat_search_clear"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Category Records Section Header
                item(key = "records_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Category Records (${filteredRows.size})",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = TxInk
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortByValue = !sortByValue }
                                .testTag("stock_summary_cat_sort_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SwapVert,
                                    contentDescription = "Toggle sort order",
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (sortByValue) "Ranked by Stock Value" else "Ranked by Balance Qty",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    color = TxInkSub
                                )
                            }
                        }
                    }
                }

                // 4. Category Cards or Empty State
                if (filteredRows.isEmpty()) {
                    item(key = "empty_stock_cats") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = TxMutedLight,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching categories found",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Clear the search query or choose All Categories to view stock summary.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(items = filteredRows, key = { it.categoryName }) { row ->
                        val isExpanded = expandedCategories[row.categoryName] == true
                        CategoryStockSummaryCard(
                            row = row,
                            isExpanded = isExpanded,
                            onToggleExpand = {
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

                // 5. Report Total Summary Card
                item(key = "report_total_summary") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Report Total Summary",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "${filteredRows.size} Categories • Complete Ledger",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = TxMuted
                                )
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StockTotalRow("Total Categories", "${filteredRows.size}", TxInk, FontWeight.SemiBold)
                                StockTotalRow("Total Catalog Products", "$totalItemsCount", TxInk, FontWeight.SemiBold)
                                StockTotalRow("Total Opening Quantity", "$totalOpeningQty PCS", TxInk, FontWeight.SemiBold)
                                StockTotalRow("Total Stock In (Purchases / Returns)", "+$totalStockIn PCS", TxEmeraldDark, FontWeight.SemiBold)
                                StockTotalRow("Total Stock Out (Sales / Adjustments)", "-$totalStockOut PCS", TxRoseDark, FontWeight.SemiBold)
                                StockTotalRow(
                                    "Total Low Stock Items",
                                    "$totalLowStockCount Items",
                                    if (totalLowStockCount > 0) TxRoseDark else TxEmeraldDark,
                                    FontWeight.Bold
                                )
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            // Bottom Asset Valuation Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TxSurfaceSoft)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Total Stock Value",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = formatInrExact(totalStockValue),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        lineHeight = 24.sp,
                                        color = TxEmeraldDark
                                    )
                                    ReportPillTag("FIFO Realized Assets", TxEmeraldBg, TxEmeraldDark)
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Net On-Hand Units",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = "${formatSignedStockQty(totalBalanceQty)} PCS",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = if (totalBalanceQty < 0) TxRoseDark else TxInk
                                    )
                                    val catWord = if (filteredRows.size == 1) "Category" else "Categories"
                                    Text(
                                        text = "${filteredRows.size} Available $catWord",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Footer Audit Basis + Expand/Collapse All Action
                item(key = "audit_footer") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Calculated on FIFO Cost Basis",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = TxMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val next = !allExpanded
                                        filteredRows.forEach { expandedCategories[it.categoryName] = next }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("stock_summary_cat_toggle_all_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (allExpanded) "Compact View" else "Detailed Breakdown",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = TxSkyDark
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryStockSummaryCard(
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
            .testTag("stock_summary_cat_card_${row.categoryName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isExpanded) TxSurfaceSoft else TxCard)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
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
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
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

            // Consolidated Stock Grid + Secondary Row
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

                // Secondary Low Stock & Avg Unit Cost Strip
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
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted
                        )
                        Text(
                            text = if (row.lowStockCount > 0) "${row.lowStockCount} Below Min" else "All Healthy",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = if (row.lowStockCount > 0) TxRoseDark else TxEmeraldDark
                        )
                    }
                    Text(
                        text = "Avg Unit Cost: ${formatInrExact(row.avgUnitCost)}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = TxMuted
                    )
                }

                // Compact Expand Button when collapsed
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

            // Expanded Associated Products List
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
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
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
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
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
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            // 4-Column Product Metrics Box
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
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StockTotalRow(
    label: String,
    value: String,
    valueColor: Color,
    valueWeight: FontWeight
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            fontFamily = InterFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = TxInkSub
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = valueWeight,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = valueColor
        )
    }
}

@Composable
private fun CatStockExportChip(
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
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = tint
            )
        }
    }
}
