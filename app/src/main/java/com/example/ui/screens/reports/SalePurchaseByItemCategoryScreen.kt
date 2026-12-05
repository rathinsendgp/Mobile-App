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
import androidx.compose.material.icons.rounded.ExpandLess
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
import com.example.data.StockItemEntity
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

private data class CatSpChildItem(
    val itemName: String,
    val unit: String,
    val totalSales: Double,
    val salesReturns: Double,
    val totalPurchase: Double,
    val purchaseReturns: Double
) {
    val netSales: Double get() = (totalSales - salesReturns).coerceAtLeast(0.0)
    val netPurchase: Double get() = (totalPurchase - purchaseReturns).coerceAtLeast(0.0)
    val hasMovement: Boolean get() = totalSales > 0.0 || salesReturns > 0.0 || totalPurchase > 0.0 || purchaseReturns > 0.0
}

private data class CatSpCategoryRow(
    val categoryName: String,
    val items: List<CatSpChildItem>
) {
    val itemCount: Int get() = items.size
    val totalSales: Double get() = items.sumOf { it.totalSales }
    val salesReturns: Double get() = items.sumOf { it.salesReturns }
    val netSales: Double get() = (totalSales - salesReturns).coerceAtLeast(0.0)
    val totalPurchase: Double get() = items.sumOf { it.totalPurchase }
    val purchaseReturns: Double get() = items.sumOf { it.purchaseReturns }
    val netPurchase: Double get() = (totalPurchase - purchaseReturns).coerceAtLeast(0.0)
    val hasActivity: Boolean get() = netSales > 0.0 || netPurchase > 0.0 || totalSales > 0.0 || totalPurchase > 0.0
    val netMarginPct: Double
        get() = if (netSales > 0.0) ((netSales - netPurchase) / netSales) * 100.0 else 0.0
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
    periodLabel: String
): CatSpComputed {
    val company = uiState.activeCompany

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "FY 2026-27" || periodLabel == "This Month (Nov)" || periodLabel == "This Quarter (Q3)") {
            return true
        }
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Last Month (Oct)" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    data class ItemAcc(
        val itemName: String,
        val unit: String,
        var totalSales: Double = 0.0,
        var salesReturns: Double = 0.0,
        var totalPurchase: Double = 0.0,
        var purchaseReturns: Double = 0.0
    )

    val byCategory = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()
    val stockById = uiState.stockItems.associateBy { it.id }
    val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    // Seed every stock item under its category so zero-movement categories/items also appear
    uiState.stockItems.forEach { item ->
        val cat = item.category.takeIf { it.isNotBlank() }
            ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
            ?: "General"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val catMap = byCategory.getOrPut(cat) { linkedMapOf() }
        catMap.getOrPut("sku_${item.id}") { ItemAcc(itemName = item.name, unit = unit) }
    }

    fun taxableAmount(v: VoucherEntity): Double {
        if (v.taxableValue > 0.0) return v.taxableValue
        val gstRate = v.gstPercent.coerceAtLeast(0)
        return if (gstRate > 0) v.amount / (1.0 + gstRate / 100.0) else v.amount
    }

    val filteredVouchers = uiState.vouchers.filter { v ->
        !v.isDeleted &&
            !v.status.equals("CANCELLED", ignoreCase = true) &&
            !v.status.equals("VOID", ignoreCase = true) &&
            matchesPeriod(v)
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
                val amt = if (line.taxableAmount > 0.0) line.taxableAmount else (line.qty * line.rate - line.discountAmount).coerceAtLeast(0.0)
                val acc = byCategory.getOrPut(cat) { linkedMapOf() }.getOrPut(key) { ItemAcc(line.itemName, unit) }
                when (v.voucherType) {
                    VoucherType.SALE -> acc.totalSales += amt
                    VoucherType.CREDIT_NOTE -> acc.salesReturns += amt
                    VoucherType.PURCHASE -> acc.totalPurchase += amt
                    VoucherType.DEBIT_NOTE -> acc.purchaseReturns += amt
                }
            }
        } else {
            val amt = taxableAmount(v).coerceAtLeast(0.0)
            val acc = byCategory.getOrPut("General") { linkedMapOf() }
                .getOrPut("hdr_general") { ItemAcc("Voucher Supply (No Line Items)", "PCS") }
            when (v.voucherType) {
                VoucherType.SALE -> acc.totalSales += amt
                VoucherType.CREDIT_NOTE -> acc.salesReturns += amt
                VoucherType.PURCHASE -> acc.totalPurchase += amt
                VoucherType.DEBIT_NOTE -> acc.purchaseReturns += amt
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
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        rows = rows,
        categoryOptions = listOf("All Categories (Consolidated)") + catOptions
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
                if (netSales > 0.0) String.format(Locale.US, "%.1f%%", ((netSales - netPurch) / netSales) * 100.0) else "0.0%"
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories (Consolidated)") }
    var sortBySales by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        selectedPeriod
    ) {
        computeSalePurchaseByCategory(uiState, selectedPeriod)
    }

    // Auto-expand the top category on initial load so users immediately see the item-level breakdown
    LaunchedEffect(computed.rows.firstOrNull()?.categoryName) {
        val first = computed.rows.firstOrNull()?.categoryName
        if (first != null && expandedCategories.isEmpty()) {
            expandedCategories[first] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, sortBySales, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = selectedCategory == "All Categories (Consolidated)" ||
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

    val totalItemsCount = filteredRows.sumOf { it.itemCount }
    val totalSales = filteredRows.sumOf { it.totalSales }
    val totalSalesReturns = filteredRows.sumOf { it.salesReturns }
    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalPurchase = filteredRows.sumOf { it.totalPurchase }
    val totalPurchaseReturns = filteredRows.sumOf { it.purchaseReturns }
    val totalNetPurchase = filteredRows.sumOf { it.netPurchase }
    val purchaseReturnRate = if (totalPurchase > 0.0) (totalPurchaseReturns / totalPurchase) * 100.0 else 0.0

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
                    val payload = buildSalePurchaseByCatExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Sale/Purchase Category Report exported as Excel (CSV)") }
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
        // Sticky Clean White Header + 4-Action Export Bar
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
                            .testTag("sale_purchase_cat_back_btn"),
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
                            text = "Sale/Purchase Report By Item Category",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val catWord = if (filteredRows.size == 1) "Active Category" else "Active Categories"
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
                    CatSpExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = TxRoseBorder,
                        tag = "sale_purchase_cat_pdf_btn",
                        onClick = { pdfLauncher.launch("Sale_Purchase_By_Category_$periodSlug.pdf") }
                    )
                    CatSpExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "sale_purchase_cat_excel_btn",
                        onClick = { excelLauncher.launch("Sale_Purchase_By_Category_$periodSlug.xlsx") }
                    )
                    CatSpExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "sale_purchase_cat_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Sale / Purchase Report By Item Category — ${computed.companyName}")
                                appendLine("Period: $selectedPeriod | Categories: ${filteredRows.size} | Items: $totalItemsCount")
                                appendLine("Net Sales Turnover: ${formatInrExact(totalNetSales)} (Returns: ${formatInrExact(totalSalesReturns)})")
                                append("Net Purchase Volume: ${formatInrExact(totalNetPurchase)} (Returns: ${formatInrExact(totalPurchaseReturns)})")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Sale/Purchase Report By Item Category")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Category Sale/Purchase Report"))
                            }.onFailure {
                                onShowFeedback("No share app available")
                            }
                        }
                    )
                    CatSpExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "sale_purchase_cat_print_btn",
                        onClick = {
                            printReportPayload(context, buildSalePurchaseByCatExportPayload(computed, filteredRows), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Content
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
                    .testTag("sale_purchase_cat_list"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Top Financial Summary Section
                item(key = "hero_kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Primary Hero Card: Net Sales Turnover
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
                                            text = "Net Sales Turnover",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxEmeraldDark
                                        )
                                        ReportPillTag("Net Realized", TxCard, TxEmeraldDark)
                                    }
                                    Text(
                                        text = formatInrExact(totalNetSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        lineHeight = 28.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "Total billed customer turnover after adjustments",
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

                        // Supporting 2-Column Metric Row: Sales Returns & Net Purchase Volume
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
                                        text = "Sales Returns",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxRoseDark
                                    )
                                    Text(
                                        text = formatInrExact(totalSalesReturns),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxRoseDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Total sales returns",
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
                                        text = "Net Purchase Volume",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxInkSub,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatInrExact(totalNetPurchase),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Total purchase value",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                            }
                        }

                        // Full-Width Purchase Returns Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Purchase Returns",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxAmberDark
                                    )
                                    Text(
                                        text = formatInrExact(totalPurchaseReturns),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxAmberDark
                                    )
                                    Text(
                                        text = "Total purchase returns",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TxAmberBg,
                                    border = BorderStroke(1.dp, TxAmberBorder)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f%% Return Rate", purchaseReturnRate),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxAmberDark,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Filter Dropdowns & Search Input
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
                                        .testTag("sale_purchase_cat_category_filter")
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
                                        .testTag("sale_purchase_cat_period_filter")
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
                                    contentDescription = "Search categories",
                                    tint = TxMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Category or Item Name...",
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
                                            .testTag("sale_purchase_cat_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                            .testTag("sale_purchase_cat_search_clear"),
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
                                .clickable { sortBySales = !sortBySales }
                                .testTag("sale_purchase_cat_sort_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SwapVert,
                                    contentDescription = "Change sort",
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (sortBySales) "Ranked by Turnover" else "Ranked by Purchase",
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
                    item(key = "empty_categories") {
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
                                    text = "Try clearing the search query or selecting All Categories.",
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
                        CategorySalePurchaseCard(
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
                item(key = "grand_total_summary") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Summary Header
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

                            // Ledger Breakdown Rows
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryLedgerRow("Total Categories", "${filteredRows.size}", TxInk, FontWeight.SemiBold)
                                SummaryLedgerRow("Total Items", "$totalItemsCount", TxInk, FontWeight.SemiBold)
                                SummaryLedgerRow("Total Sales", formatInrExact(totalSales), TxInk, FontWeight.SemiBold)
                                SummaryLedgerRow("Total Sales Returns", "- ${formatInrExact(totalSalesReturns)}", TxRoseDark, FontWeight.SemiBold)
                                SummaryLedgerRow("Net Sales", formatInrExact(totalNetSales), TxEmeraldDark, FontWeight.Bold)

                                HorizontalDivider(
                                    color = TxBorder,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )

                                SummaryLedgerRow("Total Purchase", formatInrExact(totalPurchase), TxInk, FontWeight.SemiBold)
                                SummaryLedgerRow("Total Purchase Returns", "- ${formatInrExact(totalPurchaseReturns)}", TxAmberDark, FontWeight.SemiBold)
                                SummaryLedgerRow("Net Purchase", formatInrExact(totalNetPurchase), TxInk, FontWeight.Bold)
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            // Highlighted Summary Bottom Strip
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
                                        text = "Net Sales Turnover",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = formatInrExact(totalNetSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        lineHeight = 24.sp,
                                        color = TxInk
                                    )
                                    ReportPillTag("Realized", TxEmeraldBg, TxEmeraldDark)
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Net Purchase Volume",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = formatInrExact(totalNetPurchase),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "Billed Stock Basis",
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
                                text = "Calculated on Consolidated Ledger Basis",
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
                                    .testTag("sale_purchase_cat_toggle_all_btn"),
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
private fun CategorySalePurchaseCard(
    row: CatSpCategoryRow,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val marginLabel = when {
        row.netSales <= 0.0 -> "0.0% Margin"
        row.netMarginPct >= 0.0 -> String.format(Locale.US, "+%.1f%%", row.netMarginPct)
        else -> String.format(Locale.US, "%.1f%%", row.netMarginPct)
    }
    val marginBg = when {
        row.netSales <= 0.0 -> TxSurfaceSoft
        row.netMarginPct >= 0.0 -> TxEmeraldBg
        else -> TxRoseBg
    }
    val marginFg = when {
        row.netSales <= 0.0 -> TxMuted
        row.netMarginPct >= 0.0 -> TxEmeraldDark
        else -> TxRoseDark
    }
    val marginBorder = when {
        row.netSales <= 0.0 -> TxBorder
        row.netMarginPct >= 0.0 -> TxEmeraldBorder
        else -> TxRoseBorder
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sale_purchase_cat_card_${row.categoryName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}")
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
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
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = marginFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)

            // 4-Column Primary Metrics Grid + Secondary Summary Row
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

                // Secondary Purchase Return & Net Purchase Strip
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
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "-${formatInrExact(row.purchaseReturns)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = if (row.purchaseReturns > 0.0) TxAmberDark else TxInkSub
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Net Purch:",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(row.netPurchase),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxInk
                        )
                    }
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

            // Expanded Associated Items Section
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
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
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
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "Sales: ${formatInrExact(item.totalSales)}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxInkSub
                        )
                        Text(
                            text = "Net: ${formatInrExact(item.netSales)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "Purch: ${formatInrExact(item.totalPurchase)}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxInkSub
                        )
                        Text(
                            text = "Net: ${formatInrExact(item.netPurchase)}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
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
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = TxMuted
                )
                Text(
                    text = "Net Purch: ${formatInrExact(0.0)}",
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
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
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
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
            fontSize = 11.sp,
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
private fun SummaryLedgerRow(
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
private fun CatSpExportChip(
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
