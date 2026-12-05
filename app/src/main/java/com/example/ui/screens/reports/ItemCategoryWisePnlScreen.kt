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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableView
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
import kotlin.math.max
import kotlin.math.roundToInt

private val CatPnlAmberBg = Color(0xFFFFFBEB)
private val CatPnlAmberBorder = Color(0xFFFDE68A)
private val CatPnlAmberDark = Color(0xFFB45309)

private data class CatPnlChildItem(
    val itemName: String,
    val unit: String,
    val qtySold: Int,
    val netSales: Double,
    val cogs: Double
) {
    val grossProfit: Double get() = netSales - cogs
    val marginPct: Double get() = if (netSales > 0.0) (grossProfit / netSales) * 100.0 else 0.0
}

private data class CategoryPnlRow(
    val categoryName: String,
    val distinctItemsCount: Int,
    val totalQtySold: Int,
    val grossSales: Double,
    val discountGiven: Double,
    val salesReturns: Double,
    val netSales: Double,
    val cogs: Double,
    val childItems: List<CatPnlChildItem>
) {
    val grossProfit: Double get() = netSales - cogs
    val marginPercent: Double get() = if (netSales > 0.0) (grossProfit / netSales) * 100.0 else 0.0
}

private data class CategoryPnlComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<CategoryPnlRow>,
    val categoryOptions: List<String>
)

private fun computeItemCategoryWisePnl(
    uiState: BuildXUiState,
    periodLabel: String
): CategoryPnlComputed {
    val company = uiState.activeCompany

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "FY 2026-27" || periodLabel == "This Month (Nov)" || periodLabel == "This Quarter (Q3)") return true
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Last Month (Oct)" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    val stockById = uiState.stockItems.associateBy { it.id }
    val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val activeDocs = uiState.vouchers.filter { v ->
        !v.isDeleted &&
            !v.status.equals("CANCELLED", ignoreCase = true) &&
            !v.status.equals("VOID", ignoreCase = true) &&
            (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
            matchesPeriod(v)
    }

    data class ItemAcc(
        val itemName: String,
        val unit: String,
        var qtySold: Int = 0,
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
                val grossLine = (line.qty * line.rate).coerceAtLeast(0.0)
                val discAmt = line.discountAmount.coerceAtLeast(0.0)
                val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossLine - discAmt).coerceAtLeast(0.0)
                val unitCost = (stockItem?.purchasePrice ?: 0.0).coerceAtLeast(0.0)
                val lineCogs = line.qty * unitCost

                val catMap = byCategory.getOrPut(category) { linkedMapOf() }
                val acc = catMap.getOrPut(itemKey) { ItemAcc(itemName = line.itemName, unit = unit) }
                if (isReturn) {
                    acc.qtySold = (acc.qtySold - line.qty.roundToInt()).coerceAtLeast(0)
                    acc.returns += netTaxable
                    acc.netSales = (acc.netSales - netTaxable).coerceAtLeast(0.0)
                    acc.cogs = (acc.cogs - lineCogs).coerceAtLeast(0.0)
                } else {
                    acc.qtySold += line.qty.roundToInt()
                    acc.grossSales += grossLine
                    acc.discount += discAmt
                    acc.netSales += netTaxable
                    acc.cogs += lineCogs
                }
            }
        } else {
            val rate = v.gstPercent.coerceAtLeast(0)
            val netTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            val catMap = byCategory.getOrPut("General") { linkedMapOf() }
            val acc = catMap.getOrPut("hdr_general") { ItemAcc(itemName = "Invoice Supply (No Line Items)", unit = "PCS") }
            if (isReturn) {
                acc.returns += netTaxable
                acc.netSales = (acc.netSales - netTaxable).coerceAtLeast(0.0)
            } else {
                acc.qtySold += 1
                acc.grossSales += netTaxable
                acc.netSales += netTaxable
            }
        }
    }

    val rows = byCategory.entries.map { (catName, itemsMap) ->
        val children = itemsMap.values.map {
            CatPnlChildItem(
                itemName = it.itemName,
                unit = it.unit,
                qtySold = it.qtySold,
                netSales = it.netSales,
                cogs = it.cogs
            )
        }.sortedByDescending { it.netSales }

        CategoryPnlRow(
            categoryName = catName,
            distinctItemsCount = itemsMap.size,
            totalQtySold = itemsMap.values.sumOf { it.qtySold },
            grossSales = itemsMap.values.sumOf { it.grossSales },
            discountGiven = itemsMap.values.sumOf { it.discount },
            salesReturns = itemsMap.values.sumOf { it.returns },
            netSales = itemsMap.values.sumOf { it.netSales },
            cogs = itemsMap.values.sumOf { it.cogs },
            childItems = children
        )
    }

    val catOptions = (uiState.itemCategories.values + rows.map { it.categoryName })
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()

    return CategoryPnlComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        rows = rows,
        categoryOptions = listOf("All Categories") + catOptions
    )
}

private fun buildCategoryPnlExportPayload(
    data: CategoryPnlComputed,
    rows: List<CategoryPnlRow>
): ReportExportPayload {
    val netSales = rows.sumOf { it.netSales }
    val cogs = rows.sumOf { it.cogs }
    val profit = netSales - cogs
    val margin = if (netSales > 0.0) (profit / netSales) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Item Category Wise Profit And Loss",
        subtitle = "${data.companyName} • ${data.periodLabel} • FIFO Cost Basis",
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
                "${r.totalQtySold} PCS",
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var sortByMargin by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemDiscounts,
        uiState.vouchers,
        selectedPeriod
    ) {
        computeItemCategoryWisePnl(uiState, selectedPeriod)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, sortByMargin, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = selectedCategory == "All Categories" || r.categoryName.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.categoryName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.childItems.any { it.itemName.lowercase(Locale.getDefault()).contains(queryLower) }
            }
            matchesCat && matchesSearch
        }
        if (sortByMargin) list.sortedByDescending { it.marginPercent }
        else list.sortedByDescending { it.grossProfit }
    }

    val totalItemsCount = filteredRows.sumOf { it.distinctItemsCount }
    val totalQtySold = filteredRows.sumOf { it.totalQtySold }
    val totalGrossSales = filteredRows.sumOf { it.grossSales }
    val totalDiscount = filteredRows.sumOf { it.discountGiven }
    val totalReturns = filteredRows.sumOf { it.salesReturns }
    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalCogs = filteredRows.sumOf { it.cogs }
    val totalGrossProfit = totalNetSales - totalCogs
    val combinedMargin = if (totalNetSales > 0.0) (totalGrossProfit / totalNetSales) * 100.0 else 0.0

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
                    val payload = buildCategoryPnlExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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

    val periodOptions = listOf("This Month (Nov)", "Last Month (Oct)", "This Quarter (Q3)", "FY 2026-27")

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
                            .testTag("item_cat_pnl_back_btn"),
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
                            text = "Item Category Wise Profit And Loss",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val catWord = if (filteredRows.size == 1) "Active Product Category" else "Active Product Categories"
                        Text(
                            text = "ITEM / STOCK REPORT • ${filteredRows.size} $catWord",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4-Action Export Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatPnlExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = Color(0xFFFECACA),
                        tag = "cat_pnl_pdf_btn",
                        onClick = { pdfLauncher.launch("Category_Wise_PnL_$periodSlug.pdf") }
                    )
                    CatPnlExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "cat_pnl_excel_btn",
                        onClick = { excelLauncher.launch("Category_Wise_PnL_$periodSlug.xlsx") }
                    )
                    CatPnlExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "cat_pnl_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Item Category Wise Profit And Loss — ${computed.companyName}")
                                appendLine("Period: $selectedPeriod | Categories: ${filteredRows.size} | Sold: $totalQtySold PCS")
                                appendLine("Net Sales (Tax Excl.): ${formatInrExact(totalNetSales)}")
                                appendLine("COGS: ${formatInrExact(totalCogs)}")
                                append("Gross Profit: ${formatInrExact(totalGrossProfit)} (${String.format(Locale.US, "%.1f%%", combinedMargin)} Margin)")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Item Category Wise Profit And Loss")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Category P&L")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    CatPnlExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "cat_pnl_print_btn",
                        onClick = {
                            printReportPayload(context, buildCategoryPnlExportPayload(computed, filteredRows), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Body
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hero Metric Card: Net Sales Turnover (Tax Excl.) — Soft Emerald Light Card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.5.dp, TxEmeraldBorder),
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
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "NET SALES TURNOVER (TAX EXCL.)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.4.sp,
                                    color = TxEmeraldDark
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = formatInrExact(totalNetSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 21.sp,
                                        color = TxInk
                                    )
                                    ReportPillTag("Net Realized", TxCard, TxEmeraldDark)
                                }
                                Text(
                                    text = "Revenue realized after sales discounts and returns",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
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

                    // 2x2 Summary Metrics Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 1: Total Categories
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "TOTAL CATEGORIES",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                val catUnit = if (filteredRows.size == 1) "Category" else "Categories"
                                Text(
                                    text = "${filteredRows.size} $catUnit",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "${filteredRows.size} $catUnit Recorded",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TxMuted
                                )
                            }
                        }

                        // Card 2: Cost of Goods (COGS)
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "COST OF GOODS (COGS)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = formatInrExact(totalCogs),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Purchase cost basis",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TxMuted
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 3: Gross Profit
                        val isProfit = totalGrossProfit >= 0.0
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, if (isProfit) TxEmeraldBorder else Color(0xFFFECACA)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "GROSS PROFIT",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (isProfit) TxEmeraldDark else TxRoseDark
                                    )
                                    ReportPillTag(
                                        text = String.format(Locale.US, "%.1f%%", combinedMargin),
                                        bgColor = if (isProfit) TxEmeraldBg else TxRoseBg,
                                        textColor = if (isProfit) TxEmeraldDark else TxRoseDark
                                    )
                                }
                                Text(
                                    text = formatInrExact(totalGrossProfit),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = if (isProfit) TxEmeraldDark else TxRoseDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Net trading surplus",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (isProfit) TxEmeraldDark else TxRoseDark
                                )
                            }
                        }

                        // Card 4: Total Discount
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, CatPnlAmberBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "TOTAL DISCOUNT",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = CatPnlAmberDark
                                    )
                                    ReportPillTag("OFF", CatPnlAmberBg, CatPnlAmberDark)
                                }
                                Text(
                                    text = formatInrExact(totalDiscount),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = CatPnlAmberDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Weighted category margin",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TxMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 2-Column Date / Period & Product Category Dropdown Row (Above Search)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { periodMenuOpen = true }
                                    .testTag("cat_pnl_period_dropdown")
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
                                        text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedPeriod = opt
                                            periodMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedCategory != "All Categories") TxSkyBorder else TxBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { categoryMenuOpen = true }
                                    .testTag("cat_pnl_category_dropdown")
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
                                                "All (${(computed.categoryOptions.size - 1).coerceAtLeast(0)})"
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
                                        contentDescription = "Select product category",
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
                                        text = { Text(cat, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedCategory = cat
                                            categoryMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                        text = "Search Category Name...",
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
                                        .testTag("cat_pnl_search_input")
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

                    // Category Records Section Header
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
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TxEmeraldDark)
                            )
                            Text(
                                text = "CATEGORY RECORDS (${filteredRows.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                letterSpacing = 0.4.sp,
                                color = TxInk
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortByMargin = !sortByMargin }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("cat_pnl_sort_toggle")
                        ) {
                            Icon(
                                Icons.Rounded.SwapVert,
                                contentDescription = "Toggle sort order",
                                tint = TxSkyDark,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (sortByMargin) "Ranked by Margin" else "Ranked by Profit",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = TxSkyDark
                            )
                        }
                    }
                }
            }

            // Category Cards or Empty State
            if (filteredRows.isEmpty()) {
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
                                text = "No Product Categories Found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            Text(
                                text = "No category profit records matched your selected period, category, or search term.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxMuted,
                                textAlign = TextAlign.Center
                            )
                            if (searchQuery.isNotBlank() || selectedCategory != "All Categories") {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = TxSkyBg,
                                    border = BorderStroke(1.dp, TxSkyBorder),
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            searchQuery = ""
                                            selectedCategory = "All Categories"
                                        }
                                        .testTag("cat_pnl_reset_btn")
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

            // Report Total Summary Card (Clean White Card)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(top = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(TxEmeraldDark)
                                )
                                Text(
                                    text = "REPORT TOTAL SUMMARY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.4.sp,
                                    color = TxInk
                                )
                            }
                            val catWord = if (filteredRows.size == 1) "Category" else "Categories"
                            Text(
                                text = "${filteredRows.size} $catWord | $totalQtySold PCS Sold",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        CatPnlSummaryLine("Total Categories:", "${filteredRows.size}", TxInk, FontWeight.Medium)
                        CatPnlSummaryLine("Total Items:", "$totalItemsCount", TxInk, FontWeight.Medium)
                        CatPnlSummaryLine("Total Sold Quantity:", "$totalQtySold PCS", TxInk, FontWeight.Medium)
                        CatPnlSummaryLine("Total Gross Sales:", formatInrExact(totalGrossSales), TxInk, FontWeight.SemiBold)
                        CatPnlSummaryLine(
                            "Total Discounts Given:",
                            "– ${formatInrExact(totalDiscount)}",
                            CatPnlAmberDark,
                            FontWeight.SemiBold
                        )
                        CatPnlSummaryLine("Sales Returns:", formatInrExact(totalReturns), TxInk, FontWeight.Medium)
                        CatPnlSummaryLine("Net Sales Turnover:", formatInrExact(totalNetSales), TxInk, FontWeight.Bold)
                        CatPnlSummaryLine("Cost of Goods Sold (COGS):", formatInrExact(totalCogs), TxInk, FontWeight.SemiBold)

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL GROSS PROFIT",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Combined Margin",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TxMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatInrExact(totalGrossProfit),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    color = if (totalGrossProfit >= 0.0) TxEmeraldDark else TxRoseDark
                                )
                                ReportPillTag(
                                    text = String.format(Locale.US, "%.1f%% Margin", combinedMargin),
                                    bgColor = if (totalGrossProfit >= 0.0) TxEmeraldBg else TxRoseBg,
                                    textColor = if (totalGrossProfit >= 0.0) TxEmeraldDark else TxRoseDark
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Clean Bottom Footer Bar
        Surface(
            color = TxCard,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmeraldDark)
                        )
                        Text(
                            text = "Calculated on FIFO Cost Basis",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TxMuted
                        )
                    }
                    val allExpanded = filteredRows.isNotEmpty() && filteredRows.all { expandedCategories[it.categoryName] == true }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val next = !allExpanded
                                filteredRows.forEach { expandedCategories[it.categoryName] = next }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("cat_pnl_detailed_breakdown_btn")
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse Breakdown" else "Detailed Breakdown",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TxEmeraldDark
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TxEmeraldDark,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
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
            // Category Title & Subtext
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.categoryName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = TxInk
                )
                Text(
                    text = "${row.distinctItemsCount} Item${if (row.distinctItemsCount == 1) "" else "s"} • ${row.totalQtySold} Units Sold",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = TxMuted
                )
            }

            // Financial 4-Metric Grid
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

            // Card Profit Footer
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
                        fontSize = 11.5.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.grossProfit),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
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
                        fontSize = 10.5.sp,
                        color = TxMuted
                    )
                    ReportPillTag(
                        text = String.format(Locale.US, "%.1f%%", row.marginPercent),
                        bgColor = if (isProfitable) TxEmeraldBg else TxRoseBg,
                        textColor = if (isProfitable) TxEmeraldDark else TxRoseDark
                    )
                }
            }

            // Expandable Child Item Breakdown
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
                            fontSize = 11.sp,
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
                                        fontSize = 11.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${child.qtySold} ${child.unit} • Net: ${formatInrExact(child.netSales)}",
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
                                        fontSize = 11.sp,
                                        color = if (child.grossProfit >= 0.0) TxEmeraldDark else TxRoseDark
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", child.marginPct),
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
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
            fontSize = 11.sp,
            color = labelColor,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CatPnlSummaryLine(
    label: String,
    value: String,
    valueColor: Color,
    weight: FontWeight
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            color = TxMuted
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = weight,
            fontSize = 12.sp,
            color = valueColor
        )
    }
}

@Composable
private fun CatPnlExportChip(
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
