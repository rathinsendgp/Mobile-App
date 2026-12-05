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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.FilterList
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

private enum class ItemDiscountScopeFilter(val label: String) {
    ALL_ITEMS("All Items"),
    DISCOUNTED_ONLY("Discounted Only"),
    WITH_SALES("With Sales")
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
    val qtySold: Int,
    val grossSales: Double,
    val discountGiven: Double,
    val netSales: Double,
    val allocations: List<DiscountInvoiceAlloc>
) {
    val avgDiscountPct: Double
        get() = if (grossSales > 0.0) (discountGiven / grossSales) * 100.0 else 0.0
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
    periodLabel: String
): ItemDiscountComputed {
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

    val activeItems = uiState.stockItems.filterNot { it.id in uiState.inactiveItemIds }

    data class ItemAcc(
        val itemId: Long,
        val itemName: String,
        val category: String,
        val skuCode: String,
        val unit: String,
        var qtySold: Int = 0,
        var grossSales: Double = 0.0,
        var discountGiven: Double = 0.0,
        var netSales: Double = 0.0,
        val allocations: MutableList<DiscountInvoiceAlloc> = mutableListOf()
    )

    val byItemId = linkedMapOf<Long, ItemAcc>()
    activeItems.forEach { item ->
        val cat = uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() } ?: "General"
        val sku = uiState.itemBarcodes[item.id]?.takeIf { it.isNotBlank() }
            ?: "SKU-${item.id.toString().padStart(3, '0')}"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        byItemId[item.id] = ItemAcc(
            itemId = item.id,
            itemName = item.name,
            category = cat,
            skuCode = sku,
            unit = unit
        )
    }

    val sales = uiState.vouchers.filter { v ->
        !v.isDeleted &&
            !v.status.equals("CANCELLED", ignoreCase = true) &&
            !v.status.equals("VOID", ignoreCase = true) &&
            v.voucherType == VoucherType.SALE &&
            matchesPeriod(v)
    }
    val stockByName = activeItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    sales.forEach { v ->
        val invLabel = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber)
            .ifBlank { "INV-${v.id.toString().padStart(4, '0')}" }
        val lines = linesByVoucher[v.id].orEmpty()
        lines.forEach { line ->
            val matchedItem = (if (line.itemId > 0L) byItemId[line.itemId] else null)
                ?: stockByName[line.itemName.lowercase(Locale.getDefault())]?.let { byItemId[it.id] }
                ?: return@forEach
            val grossAmt = (line.qty * line.rate).coerceAtLeast(0.0)
            val discountAmt = line.discountAmount.coerceAtLeast(0.0)
            val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossAmt - discountAmt).coerceAtLeast(0.0)

            matchedItem.qtySold += line.qty.roundToInt()
            matchedItem.grossSales += grossAmt
            matchedItem.discountGiven += discountAmt
            matchedItem.netSales += netTaxable

            if (discountAmt > 0.0) {
                matchedItem.allocations.add(
                    DiscountInvoiceAlloc(
                        voucherId = v.id,
                        invoiceNo = invLabel,
                        discountAmount = discountAmt,
                        netAmount = netTaxable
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

    val categories = rows.map { it.category }.distinct().sorted()

    return ItemDiscountComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        rows = rows,
        categoryOptions = listOf("All Categories") + categories
    )
}

private fun buildItemWiseDiscountExportPayload(
    data: ItemDiscountComputed,
    rows: List<ItemDiscountRow>
): ReportExportPayload {
    val totalQty = rows.sumOf { it.qtySold }
    val totalGross = rows.sumOf { it.grossSales }
    val totalDisc = rows.sumOf { it.discountGiven }
    val totalNet = rows.sumOf { it.netSales }
    val overallPct = if (totalGross > 0.0) (totalDisc / totalGross) * 100.0 else 0.0

    return ReportExportPayload(
        title = "Item Wise Discount Report",
        subtitle = "${data.companyName} • ${data.periodLabel} • Invoice Concession Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Items Evaluated" to "${rows.size} ($totalQty PCS Sold)",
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
                "${r.qtySold} ${r.unit}",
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
                "$totalQty PCS",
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var scopeFilter by remember { mutableStateOf(ItemDiscountScopeFilter.ALL_ITEMS) }
    var sortByDiscount by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var scopeMenuOpen by remember { mutableStateOf(false) }
    val expandedItems = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemDiscounts,
        uiState.vouchers,
        selectedPeriod
    ) {
        computeItemWiseDiscount(uiState, selectedPeriod)
    }

    // Auto-expand the top item on initial load
    LaunchedEffect(computed.rows.firstOrNull()?.itemId) {
        val firstId = computed.rows.firstOrNull()?.itemId
        if (firstId != null && expandedItems.isEmpty()) {
            expandedItems[firstId] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, scopeFilter, sortByDiscount, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = selectedCategory == "All Categories" ||
                r.category.equals(selectedCategory, ignoreCase = true)
            val matchesScope = when (scopeFilter) {
                ItemDiscountScopeFilter.ALL_ITEMS -> true
                ItemDiscountScopeFilter.DISCOUNTED_ONLY -> r.discountGiven > 0.0
                ItemDiscountScopeFilter.WITH_SALES -> r.qtySold > 0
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
        if (sortByDiscount) {
            list.sortedWith(compareByDescending<ItemDiscountRow> { it.discountGiven }.thenByDescending { it.netSales })
        } else {
            list.sortedWith(compareByDescending<ItemDiscountRow> { it.netSales }.thenByDescending { it.discountGiven })
        }
    }

    val totalQtySold = filteredRows.sumOf { it.qtySold }
    val totalGrossSales = filteredRows.sumOf { it.grossSales }
    val totalDiscountGiven = filteredRows.sumOf { it.discountGiven }
    val totalNetRealized = filteredRows.sumOf { it.netSales }
    val overallDiscountPct = if (totalGrossSales > 0.0) (totalDiscountGiven / totalGrossSales) * 100.0 else 0.0

    val allExpanded = filteredRows.isNotEmpty() && filteredRows.all { expandedItems[it.itemId] == true }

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
                    val payload = buildItemWiseDiscountExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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
                            .testTag("item_discount_back_btn"),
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
                            text = "Item Wise Discount",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            lineHeight = 20.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val itemWord = if (filteredRows.size == 1) "Evaluated Item" else "Evaluated Items"
                        Text(
                            text = "Item & Stock Report • ${filteredRows.size} $itemWord",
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
                    ItemDiscExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = TxRoseBorder,
                        tag = "item_discount_pdf_btn",
                        onClick = { pdfLauncher.launch("Item_Wise_Discount_$periodSlug.pdf") }
                    )
                    ItemDiscExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "item_discount_excel_btn",
                        onClick = { excelLauncher.launch("Item_Wise_Discount_$periodSlug.xlsx") }
                    )
                    ItemDiscExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "item_discount_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Item Wise Discount Report — ${computed.companyName}")
                                appendLine("Period: $selectedPeriod | Items: ${filteredRows.size} | Sold: $totalQtySold PCS")
                                appendLine("Total Gross Sales: ${formatInrExact(totalGrossSales)}")
                                appendLine("Total Discount Given: ${formatInrExact(totalDiscountGiven)} (${String.format(Locale.US, "%.2f%%", overallDiscountPct)})")
                                append("Net Realized Value: ${formatInrExact(totalNetRealized)}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Item Wise Discount Report")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Item Wise Discount Report"))
                            }.onFailure {
                                onShowFeedback("No share app available")
                            }
                        }
                    )
                    ItemDiscExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "item_discount_print_btn",
                        onClick = {
                            printReportPayload(context, buildItemWiseDiscountExportPayload(computed, filteredRows), onShowFeedback)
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
                    .testTag("item_discount_list"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Summary Section
                item(key = "discount_summary_kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Primary Hero Card: Net Realized Value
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
                                            text = "Net Realized Value",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxEmeraldDark
                                        )
                                        ReportPillTag("Realized", TxCard, TxEmeraldDark)
                                    }
                                    Text(
                                        text = formatInrExact(totalNetRealized),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        lineHeight = 28.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "Actual collected revenue after item concessions",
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

                        // Supporting 2-Column Metric Cards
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
                                        text = "Total Gross Sales",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = formatInrExact(totalGrossSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Billed before discount",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxAmberBg,
                                border = BorderStroke(1.dp, TxAmberBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Total Discount Given",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxAmberDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatInrExact(totalDiscountGiven),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxAmberDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Customer concessions",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                            }
                        }

                        // Full-Width Card: Overall Discount %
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
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Overall Discount %",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "Effective overall discount margin",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TxEmeraldBg,
                                    border = BorderStroke(1.dp, TxEmeraldBorder)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.2f%%", overallDiscountPct),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        color = TxEmeraldDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Filter Row & Search Input
                item(key = "filter_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Category Dropdown Chip
                            Box {
                                val catActive = selectedCategory != "All Categories"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (catActive) TxSkyBg else TxCard,
                                    border = BorderStroke(1.dp, if (catActive) TxSky else TxBorder),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { categoryMenuOpen = true }
                                        .testTag("item_discount_category_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = selectedCategory,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = if (catActive) TxSkyDark else TxInk
                                        )
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Select category",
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

                            // Scope Filter Dropdown Chip
                            Box {
                                val scopeActive = scopeFilter != ItemDiscountScopeFilter.ALL_ITEMS
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (scopeActive) TxSkyBg else TxCard,
                                    border = BorderStroke(1.dp, if (scopeActive) TxSky else TxBorder),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { scopeMenuOpen = true }
                                        .testTag("item_discount_scope_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.FilterList,
                                            contentDescription = null,
                                            tint = if (scopeActive) TxSkyDark else TxMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = scopeFilter.label,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = if (scopeActive) TxSkyDark else TxInk
                                        )
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Select item filter",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = scopeMenuOpen,
                                    onDismissRequest = { scopeMenuOpen = false }
                                ) {
                                    ItemDiscountScopeFilter.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (option == scopeFilter) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (option == scopeFilter) TxSkyDark else TxInk
                                                )
                                            },
                                            onClick = {
                                                scopeFilter = option
                                                scopeMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Period Dropdown Chip
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { periodMenuOpen = true }
                                        .testTag("item_discount_period_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = selectedPeriod,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInk
                                        )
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
                                    contentDescription = "Search items",
                                    tint = TxMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Item Name, SKU, or Category...",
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
                                            .testTag("item_discount_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                            .testTag("item_discount_search_clear"),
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

                // 3. Item Discount Records Header
                item(key = "records_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Item Discount Records (${filteredRows.size})",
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
                                .clickable { sortByDiscount = !sortByDiscount }
                                .testTag("item_discount_sort_toggle")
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
                                    text = if (sortByDiscount) "Highest Discount" else "Highest Net Sales",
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

                // 4. Item Discount Cards or Empty State
                if (filteredRows.isEmpty()) {
                    item(key = "empty_discount_items") {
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
                                    text = "No matching items found",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Try resetting filters or clearing your search query.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(items = filteredRows, key = { it.itemId }) { row ->
                        val isExpanded = expandedItems[row.itemId] == true
                        ItemDiscountCard(
                            row = row,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                if (isExpanded) {
                                    expandedItems.clear()
                                } else {
                                    expandedItems.clear()
                                    expandedItems[row.itemId] = true
                                }
                            },
                            onOpenInvoiceDetail = onOpenInvoiceDetail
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
                                    text = "${filteredRows.size} Items • Concession Ledger",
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
                                DiscountSummaryRow("Total Items Evaluated", "${filteredRows.size}", TxInk, FontWeight.SemiBold)
                                DiscountSummaryRow("Total Sale Quantity", "$totalQtySold PCS", TxInk, FontWeight.SemiBold)
                                DiscountSummaryRow("Total Gross Sales", formatInrExact(totalGrossSales), TxInk, FontWeight.SemiBold)
                                DiscountSummaryRow("Total Discounts Given", "- ${formatInrExact(totalDiscountGiven)}", TxAmberDark, FontWeight.Bold)
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            // Highlighted Net Realized Footer Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TxSurfaceSoft)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Net Realized Value",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        color = TxEmeraldDark
                                    )
                                    Text(
                                        text = "Overall Discount Percentage",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatInrExact(totalNetRealized),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        lineHeight = 24.sp,
                                        color = TxEmeraldDark
                                    )
                                    ReportPillTag(
                                        text = String.format(Locale.US, "%.2f%%", overallDiscountPct),
                                        bgColor = TxEmeraldBg,
                                        textColor = TxEmeraldDark
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Audit Footer + Expand/Collapse All Action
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
                                text = "Calculated on Invoice Concession Basis",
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
                                        filteredRows.forEach { expandedItems[it.itemId] = next }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("item_discount_toggle_all_btn"),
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
private fun ItemDiscountCard(
    row: ItemDiscountRow,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit
) {
    val hasDiscount = row.discountGiven > 0.0
    val hasSales = row.qtySold > 0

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
            // Item Title + Category & SKU Subtitle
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
                    fontSize = 13.5.sp,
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
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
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
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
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
                            text = "Qty: ${row.qtySold} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = if (hasSales) TxSkyDark else TxMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // 4-Column Compact Metrics Grid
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
                            fontSize = 11.sp,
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
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = if (hasDiscount) TxAmberDark else TxMuted,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Expandable Invoice & Quantity Details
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
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    } else {
                        if (!hasDiscount) {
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
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxInkSub
                                    )
                                    Text(
                                        text = "No discounts applied",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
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
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.sp,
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
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 15.sp,
                                                    color = TxInk
                                                )
                                                Text(
                                                    text = "•",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 11.5.sp,
                                                    color = TxMuted
                                                )
                                                Text(
                                                    text = formatInrExact(alloc.discountAmount),
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 15.sp,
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
            }

            // Expand / Collapse Toggle Button
            HorizontalDivider(color = TxBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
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
private fun DiscountSummaryRow(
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
private fun ItemDiscExportChip(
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
