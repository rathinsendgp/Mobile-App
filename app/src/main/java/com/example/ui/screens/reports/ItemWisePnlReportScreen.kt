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

private val PnlAmberBg = Color(0xFFFFFBEB)
private val PnlAmberBorder = Color(0xFFFDE68A)
private val PnlAmberDark = Color(0xFFB45309)

private enum class ItemPnlFilterMode(val label: String) {
    ALL("All Items"),
    PROFITABLE("Profitable"),
    LOW_OR_LOSS("Low / Loss")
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
    val qtySold: Int,
    val currentStock: Int,
    val grossSales: Double,
    val discountGiven: Double,
    val netSales: Double,
    val cogs: Double,
    val invoices: List<ItemPnlInvoiceRef>
) {
    val grossProfit: Double get() = netSales - cogs
    val marginPercent: Double get() = if (netSales > 0.0) (grossProfit / netSales) * 100.0 else 0.0
    val avgSellingRate: Double get() = if (qtySold > 0) netSales / qtySold else 0.0
    val avgCostRate: Double get() = if (qtySold > 0) cogs / qtySold else 0.0
}

private data class ItemWisePnlComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val rows: List<ItemWisePnlRow>,
    val categories: List<String>
)

private fun computeItemWisePnl(
    uiState: BuildXUiState,
    periodLabel: String
): ItemWisePnlComputed {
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
    val stockByName = uiState.stockItems.associateBy { it.name.trim().lowercase(Locale.US) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val sales = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriod(it)
    }

    val acc = linkedMapOf<String, ItemWisePnlRow>()

    sales.forEach { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val pName = party?.name ?: v.partyName.ifBlank { "Walk-in Customer" }
        val docNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "INV-${String.format(Locale.US, "%04d", v.id)}" }.removePrefix("#")
        val storedLines = linesByVoucher[v.id].orEmpty()
        for (line in storedLines) {
            val stockItem = stockById[line.itemId] ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
            val itemKey = stockItem?.let { "sku_${it.id}" } ?: "name_${line.itemName.lowercase(Locale.US)}"
            val itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" }
            val category = stockItem?.category?.ifBlank { "General" } ?: "General"
            val hsn = line.hsnCode.ifBlank { stockItem?.hsnCode ?: "" }
            val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
            val currentStock = stockItem?.quantity ?: 0
            val qty = line.qty.roundToInt().coerceAtLeast(1)
            val netTaxable = line.taxableAmount
            val discountAmt = line.discountAmount
            val grossBeforeDisc = netTaxable + discountAmt
            val unitCost = stockItem?.purchasePrice ?: 0.0
            val cogs = line.qty * unitCost

            val invRef = ItemPnlInvoiceRef(
                voucherId = v.id,
                docNumber = docNo,
                dateLabel = v.dateLabel,
                partyName = pName,
                netSales = netTaxable
            )
            val prev = acc[itemKey]
            acc[itemKey] = if (prev == null) {
                ItemWisePnlRow(
                    key = itemKey,
                    itemName = itemName,
                    category = category,
                    hsnCode = hsn,
                    unit = unit,
                    qtySold = qty,
                    currentStock = currentStock,
                    grossSales = grossBeforeDisc,
                    discountGiven = discountAmt,
                    netSales = netTaxable,
                    cogs = cogs,
                    invoices = listOf(invRef)
                )
            } else {
                prev.copy(
                    qtySold = prev.qtySold + qty,
                    grossSales = prev.grossSales + grossBeforeDisc,
                    discountGiven = prev.discountGiven + discountAmt,
                    netSales = prev.netSales + netTaxable,
                    cogs = prev.cogs + cogs,
                    invoices = prev.invoices + invRef
                )
            }
        }
    }

    val allCategories = (uiState.itemCategories.values + acc.values.map { it.category })
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()

    return ItemWisePnlComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        rows = acc.values.toList(),
        categories = listOf("All Categories") + allCategories
    )
}

private fun buildItemWisePnlExportPayload(
    data: ItemWisePnlComputed,
    rows: List<ItemWisePnlRow>
): ReportExportPayload {
    val netSales = rows.sumOf { it.netSales }
    val totalCogs = rows.sumOf { it.cogs }
    val totalProfit = netSales - totalCogs
    val marginPct = if (netSales > 0.0) (totalProfit / netSales) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Item Wise Profit And Loss",
        subtitle = "${data.companyName} • ${data.periodLabel} • FIFO Cost Basis",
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
                "${r.qtySold} ${r.unit}",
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

    var selectedPeriod by remember { mutableStateOf("This Month (Nov)") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var selectedFilterMode by remember { mutableStateOf(ItemPnlFilterMode.ALL) }
    var sortByMargin by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemDiscounts,
        uiState.vouchers,
        selectedPeriod
    ) {
        computeItemWisePnl(uiState, selectedPeriod)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, selectedFilterMode, sortByMargin, queryLower) {
        val list = computed.rows.filter { r ->
            val matchesCat = selectedCategory == "All Categories" || r.category.equals(selectedCategory, ignoreCase = true)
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
        if (sortByMargin) list.sortedByDescending { it.marginPercent }
        else list.sortedByDescending { it.grossProfit }
    }

    val totalUnitsSold = filteredRows.sumOf { it.qtySold }
    val totalGrossSales = filteredRows.sumOf { it.grossSales }
    val totalDiscount = filteredRows.sumOf { it.discountGiven }
    val totalNetSales = filteredRows.sumOf { it.netSales }
    val totalCogs = filteredRows.sumOf { it.cogs }
    val totalGrossProfit = totalNetSales - totalCogs
    val combinedMargin = if (totalNetSales > 0.0) (totalGrossProfit / totalNetSales) * 100.0 else 0.0
    val profitableCount = filteredRows.count { it.grossProfit > 0.0 }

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
                    val payload = buildItemWisePnlExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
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

    val periodOptions = listOf("This Month (Nov)", "Last Month (Oct)", "This Quarter (Q3)", "FY 2026-27")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Toolbar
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
                            .testTag("item_pnl_back_btn"),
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
                            text = "Item Wise Profit And Loss",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ITEM / STOCK REPORT • ${filteredRows.size} Traded Items • $totalUnitsSold Units Sold",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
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
                    ItemPnlExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = Color(0xFFFECACA),
                        tag = "item_pnl_pdf_btn",
                        onClick = { pdfLauncher.launch("Item_Wise_PnL_$periodSlug.pdf") }
                    )
                    ItemPnlExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "item_pnl_excel_btn",
                        onClick = { excelLauncher.launch("Item_Wise_PnL_$periodSlug.xlsx") }
                    )
                    ItemPnlExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "item_pnl_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Item Wise Profit And Loss — ${computed.companyName}")
                                appendLine("Period: $selectedPeriod | Items: ${filteredRows.size} | Units Sold: $totalUnitsSold")
                                appendLine("Net Sales (Tax Excl.): ${formatInrExact(totalNetSales)}")
                                appendLine("COGS: ${formatInrExact(totalCogs)}")
                                append("Gross Profit: ${formatInrExact(totalGrossProfit)} (${String.format(Locale.US, "%.1f%%", combinedMargin)} Margin)")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Item Wise Profit And Loss")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Item Wise P&L")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    ItemPnlExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "item_pnl_print_btn",
                        onClick = {
                            printReportPayload(context, buildItemWisePnlExportPayload(computed, filteredRows), onShowFeedback)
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
            // Summary Cards + Filters
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hero Metric: Net Sales Turnover (Tax Excl.) — Soft Emerald Light Card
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
                                        color = TxEmeraldDark
                                    )
                                    ReportPillTag("Net Realized", TxCard, TxEmeraldDark)
                                }
                                Text(
                                    text = "Gross sales minus discount & adjustments",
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

                    // 2x2 Secondary Financial Summary Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 1: Total Items & Qty
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "TOTAL ITEMS & QTY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = "${filteredRows.size} Items",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "$totalUnitsSold Units Sold",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TxMuted
                                )
                            }
                        }

                        // Card 2: Total Discount
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, PnlAmberBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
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
                                        color = PnlAmberDark
                                    )
                                    ReportPillTag("OFF", PnlAmberBg, PnlAmberDark)
                                }
                                Text(
                                    text = formatInrExact(totalDiscount),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = PnlAmberDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Invoice discounts",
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
                        // Card 3: Cost of Goods (COGS)
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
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

                        // Card 4: Gross Profit & Margin
                        val isOverallProfit = totalGrossProfit >= 0.0
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = if (isOverallProfit) TxEmeraldBg else TxRoseBg,
                            border = BorderStroke(1.dp, if (isOverallProfit) TxEmeraldBorder else Color(0xFFFECACA)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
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
                                        color = if (isOverallProfit) TxEmeraldDark else TxRoseDark
                                    )
                                    ReportPillTag(
                                        text = String.format(Locale.US, "%.1f%%", combinedMargin),
                                        bgColor = TxCard,
                                        textColor = if (isOverallProfit) TxEmeraldDark else TxRoseDark
                                    )
                                }
                                Text(
                                    text = formatInrExact(totalGrossProfit),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = if (isOverallProfit) TxEmeraldDark else TxRoseDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$profitableCount Items Profitable",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (isOverallProfit) TxEmeraldDark else TxRoseDark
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
                                    .testTag("item_pnl_period_dropdown")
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
                                    .testTag("item_pnl_category_dropdown")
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
                                computed.categories.forEach { cat ->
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

                    // Search Input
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
                                        text = "Search Item, SKU, or Category...",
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
                                        .testTag("item_pnl_search_input")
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

                    // Filter Pills Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ItemPnlFilterMode.entries.forEach { mode ->
                            val isActive = selectedFilterMode == mode
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isActive) TxEmeraldBg else TxCard,
                                border = BorderStroke(1.dp, if (isActive) TxEmeraldBorder else TxBorder),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedFilterMode = mode }
                                    .testTag("item_pnl_filter_${mode.name.lowercase(Locale.US)}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontFamily = InterFontFamily,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = if (isActive) TxEmeraldDark else TxInk
                                    )
                                }
                            }
                        }
                    }

                    // Records Header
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
                                text = "ITEM RECORDS (${filteredRows.size})",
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
                                .testTag("item_pnl_sort_toggle")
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

            // Item Profit & Loss Cards or Empty State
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
                                text = "No Traded Items Found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            Text(
                                text = "No item profit records matched the active period, category, or search filter.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxMuted,
                                textAlign = TextAlign.Center
                            )
                            if (searchQuery.isNotBlank() || selectedCategory != "All Categories" || selectedFilterMode != ItemPnlFilterMode.ALL) {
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
                                            selectedFilterMode = ItemPnlFilterMode.ALL
                                        }
                                        .testTag("item_pnl_reset_btn")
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
                items(filteredRows, key = { it.key }) { row ->
                    val isExpanded = expandedKeys[row.key] == true
                    ItemWisePnlCard(
                        row = row,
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            Text(
                                text = "${filteredRows.size} Items | $totalUnitsSold PCS Sold",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        PnlSummaryRow("Total Gross Sales:", formatInrExact(totalGrossSales), TxInk, FontWeight.SemiBold)
                        PnlSummaryRow(
                            "Total Discounts Given:",
                            "− ${formatInrExact(totalDiscount)}",
                            PnlAmberDark,
                            FontWeight.SemiBold
                        )
                        PnlSummaryRow("Net Sales Turnover:", formatInrExact(totalNetSales), TxInk, FontWeight.Bold)
                        PnlSummaryRow("Cost of Goods Sold (COGS):", formatInrExact(totalCogs), TxInk, FontWeight.SemiBold)

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL GROSS PROFIT",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = if (totalGrossProfit >= 0.0) TxEmeraldDark else TxRoseDark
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
                                    fontSize = 18.sp,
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
                    val allExpanded = filteredRows.isNotEmpty() && filteredRows.all { expandedKeys[it.key] == true }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val next = !allExpanded
                                filteredRows.forEach { expandedKeys[it.key] = next }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("item_pnl_detailed_breakdown_btn")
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
private fun ItemWisePnlCard(
    row: ItemWisePnlRow,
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
            // Item Title & Subtitle
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.itemName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = TxInk
                )
                Text(
                    text = "${row.category} • HSN: ${row.hsnCode} • ${row.qtySold} ${row.unit} Sold",
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    color = TxMuted
                )
            }

            // Financial 4-Box Matrix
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

            // Bottom Profit Highlight Strip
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

            // Expandable FIFO & Invoice Breakdown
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
                                fontSize = 10.5.sp,
                                color = TxInk
                            )
                            Text(
                                text = "FIFO Cost: ${formatInrExact(row.avgCostRate)}/${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                        }
                        Text(
                            text = "Closing Stock on Hand: ${row.currentStock} ${row.unit}",
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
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
                                        fontSize = 10.5.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatInrExact(inv.netSales),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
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
private fun PnlSummaryRow(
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
private fun ItemPnlExportChip(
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
