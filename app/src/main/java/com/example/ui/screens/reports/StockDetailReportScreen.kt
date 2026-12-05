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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.text.font.FontFamily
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

private val StockDetailAmberBg = Color(0xFFFFFBEB)
private val StockDetailAmberBorder = Color(0xFFFDE68A)
private val StockDetailAmberDark = Color(0xFFB45309)
private val StockDetailRoseBorder = Color(0xFFFECACA)

private enum class StockMovementKind(
    val filterLabel: String,
    val docBadge: String,
    val footerBadge: String
) {
    INWARD("Inward", "Purchase Bill", "Inward Supply"),
    OUTWARD("Outward", "Tax Invoice (Sale)", "Outward Sale"),
    ADJUSTMENT("Adjustments", "Stock Adjustment", "Stock Inward")
}

private enum class StockDetailTypeFilter(val label: String) {
    ALL("All Movements"),
    INWARD("Inward"),
    OUTWARD("Outward"),
    ADJUSTMENT("Adjustments")
}

private data class StockMovementRecord(
    val id: String,
    val voucherId: Long?,
    val voucherNo: String,
    val dateLabel: String,
    val partyName: String,
    val itemName: String,
    val category: String,
    val hsnCode: String,
    val gstRate: Int,
    val unit: String,
    val kind: StockMovementKind,
    val docBadgeLabel: String,
    val footerBadgeLabel: String,
    val inwardQty: Int,
    val outwardQty: Int,
    val openingBalanceQty: Int,
    val closingBalanceQty: Int,
    val unitRate: Double,
    val movementValue: Double
)

private data class StockDetailComputed(
    val companyName: String,
    val periodLabel: String,
    val records: List<StockMovementRecord>,
    val categories: List<String>,
    val items: List<String>
)

private fun computeStockDetailReport(
    uiState: BuildXUiState,
    periodLabel: String
): StockDetailComputed {
    val company = uiState.activeCompany
    val activeItems = uiState.stockItems.filter { it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }
    val itemById = uiState.stockItems.associateBy { it.id }
    val voucherById = uiState.vouchers.associateBy { it.id }

    fun matchesPeriodDate(isoOrLabel: String): Boolean {
        return matchesPeriod(isoOrLabel, periodLabel)
    }

    data class RawEntry(
        val key: String,
        val voucherId: Long?,
        val voucherNo: String,
        val dateLabel: String,
        val partyName: String,
        val itemName: String,
        val category: String,
        val hsnCode: String,
        val gstRate: Int,
        val unit: String,
        val kind: StockMovementKind,
        val docBadge: String,
        val footerBadge: String,
        val inwardQty: Int,
        val outwardQty: Int,
        val unitRate: Double,
        val value: Double
    )

    val rawEntries = mutableListOf<RawEntry>()
    val itemsTouched = mutableSetOf<Long>()

    // Primary authoritative source: Room stock_movements ledger
    val movements = uiState.stockMovements
        .filter { !it.isDeleted && matchesPeriodDate(it.isoDate.ifBlank { it.remarks }) }
        .sortedBy { it.id }

    if (movements.isNotEmpty()) {
        movements.forEachIndexed { idx, m ->
            val stockItem = itemById[m.itemId]
            if (stockItem != null) itemsTouched += stockItem.id
            val linkedVoucher = if (m.sourceDocumentId > 0L) voucherById[m.sourceDocumentId] else null
            val party = linkedVoucher?.let { matchPartyForVoucher(it, uiState.parties) }
            val isInward = m.movementType.equals("IN", ignoreCase = true) ||
                m.sourceDocumentType.equals("OPENING", ignoreCase = true) ||
                m.sourceDocumentType.equals("PURCHASE_BILL", ignoreCase = true) ||
                m.sourceDocumentType.equals("CREDIT_NOTE", ignoreCase = true)
            val isAdjustment = m.sourceDocumentType.contains("ADJUST", ignoreCase = true) ||
                m.sourceDocumentType.equals("OPENING", ignoreCase = true)
            val kind = when {
                isAdjustment -> StockMovementKind.ADJUSTMENT
                isInward -> StockMovementKind.INWARD
                else -> StockMovementKind.OUTWARD
            }
            val docBadge = when (m.sourceDocumentType.uppercase(Locale.US)) {
                "PURCHASE_BILL" -> "Purchase Bill"
                "CREDIT_NOTE" -> "Credit Note"
                "DEBIT_NOTE" -> "Debit Note"
                "DELIVERY_CHALLAN" -> "Delivery Challan"
                "SALE_INVOICE" -> "Tax Invoice (Sale)"
                "OPENING" -> "Opening Stock"
                else -> StockMovementKind.ADJUSTMENT.docBadge
            }
            val footerBadge = when (m.sourceDocumentType.uppercase(Locale.US)) {
                "PURCHASE_BILL" -> "Inward Supply"
                "CREDIT_NOTE" -> "Sales Return"
                "DEBIT_NOTE" -> "Purchase Return"
                "SALE_INVOICE" -> "Outward Sale"
                else -> StockMovementKind.ADJUSTMENT.footerBadge
            }
            val qty = abs(m.quantity).roundToInt().coerceAtLeast(1)
            val unitRate = m.unitRate.takeIf { it > 0.0 }
                ?: stockItem?.purchasePrice?.takeIf { it > 0.0 }
                ?: stockItem?.salePrice
                ?: 0.0
            val cat = stockItem?.category?.takeIf { it.isNotBlank() }
                ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                ?: "General"

            rawEntries += RawEntry(
                key = "sm_${m.id}_$idx",
                voucherId = linkedVoucher?.id,
                voucherNo = m.sourceDocNumber.ifBlank { linkedVoucher?.officialDocNo ?: linkedVoucher?.voucherNumber ?: "ADJ-${m.id}" },
                dateLabel = linkedVoucher?.dateLabel?.ifBlank { m.isoDate } ?: m.isoDate.ifBlank { "Current Period" },
                partyName = party?.name ?: linkedVoucher?.partyName?.ifBlank { "INTERNAL / WAREHOUSE" } ?: "INTERNAL / WAREHOUSE",
                itemName = m.itemName.ifBlank { stockItem?.name ?: "Item #${m.itemId}" },
                category = cat,
                hsnCode = stockItem?.hsnCode?.ifBlank { "—" } ?: "—",
                gstRate = linkedVoucher?.gstPercent ?: (stockItem?.gstRate ?: 0),
                unit = stockItem?.unit?.ifBlank { "PCS" }?.uppercase(Locale.US) ?: "PCS",
                kind = kind,
                docBadge = docBadge,
                footerBadge = footerBadge,
                inwardQty = if (isInward) qty else 0,
                outwardQty = if (!isInward) qty else 0,
                unitRate = unitRate,
                value = unitRate * abs(m.quantity)
            )
        }
    } else {
        // Fallback strictly to persisted VoucherLineItemEntity rows (never modulo-assign random items)
        val validVouchers = uiState.vouchers
            .filter { v ->
                !v.isDeleted && !v.status.equals("CANCELLED", true) &&
                    v.voucherType in setOf(VoucherType.PURCHASE, VoucherType.SALE, VoucherType.CREDIT_NOTE, VoucherType.DEBIT_NOTE, VoucherType.DELIVERY_CHALLAN) &&
                    matchesPeriodDate(v.isoDate.ifBlank { v.dateLabel })
            }
            .associateBy { it.id }

        uiState.voucherLineItems
            .filter { it.voucherId in validVouchers.keys }
            .forEachIndexed { idx, line ->
                val v = validVouchers[line.voucherId] ?: return@forEachIndexed
                val stockItem = itemById[line.itemId]
                if (stockItem != null) itemsTouched += stockItem.id
                val party = matchPartyForVoucher(v, uiState.parties)
                val isInward = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
                val qty = abs(line.qty + line.freeQty).roundToInt().coerceAtLeast(1)
                val cat = stockItem?.category?.takeIf { it.isNotBlank() }
                    ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                    ?: "General"
                rawEntries += RawEntry(
                    key = "vli_${line.id}_$idx",
                    voucherId = v.id,
                    voucherNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "DOC-${v.id}" },
                    dateLabel = v.dateLabel.ifBlank { v.isoDate },
                    partyName = party?.name ?: v.partyName.ifBlank { "Ledger" },
                    itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" },
                    category = cat,
                    hsnCode = line.hsnCode.ifBlank { stockItem?.hsnCode ?: "—" },
                    gstRate = line.gstRate.roundToInt(),
                    unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US),
                    kind = if (isInward) StockMovementKind.INWARD else StockMovementKind.OUTWARD,
                    docBadge = if (isInward) "Inward Voucher" else "Outward Voucher",
                    footerBadge = if (isInward) "Inward Supply" else "Outward Sale",
                    inwardQty = if (isInward) qty else 0,
                    outwardQty = if (!isInward) qty else 0,
                    unitRate = line.rate,
                    value = line.taxableAmount.takeIf { it > 0.0 } ?: (line.rate * line.qty)
                )
            }
    }

    // Add opening balance entries for active stock items with quantity on hand and no movement entries yet
    var adjSeq = 1
    activeItems.forEach { item ->
        if (item.id !in itemsTouched && item.stockQuantity > 0.0) {
            val category = item.category.takeIf { it.isNotBlank() }
                ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
                ?: "General"
            val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            val costRate = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
            val qty = item.stockQuantity.roundToInt().coerceAtLeast(1)
            rawEntries += RawEntry(
                key = "adj_${item.id}",
                voucherId = null,
                voucherNo = "OPEN-${String.format(Locale.US, "%04d", adjSeq++)}",
                dateLabel = "Opening Stock",
                partyName = "OPENING INVENTORY",
                itemName = item.name,
                category = category,
                hsnCode = item.hsnCode.ifBlank { "—" },
                gstRate = item.gstRate,
                unit = unit,
                kind = StockMovementKind.ADJUSTMENT,
                docBadge = StockMovementKind.ADJUSTMENT.docBadge,
                footerBadge = StockMovementKind.ADJUSTMENT.footerBadge,
                inwardQty = qty,
                outwardQty = 0,
                unitRate = costRate,
                value = costRate * item.stockQuantity
            )
        }
    }

    // Compute chronological running balance per item
    val runningByItem = mutableMapOf<String, Int>()
    val records = rawEntries.map { raw ->
        val opening = runningByItem[raw.itemName] ?: 0
        val closing = opening + raw.inwardQty - raw.outwardQty
        runningByItem[raw.itemName] = closing
        StockMovementRecord(
            id = raw.key,
            voucherId = raw.voucherId,
            voucherNo = raw.voucherNo,
            dateLabel = raw.dateLabel,
            partyName = raw.partyName,
            itemName = raw.itemName,
            category = raw.category,
            hsnCode = raw.hsnCode,
            gstRate = raw.gstRate,
            unit = raw.unit,
            kind = raw.kind,
            docBadgeLabel = raw.docBadge,
            footerBadgeLabel = raw.footerBadge,
            inwardQty = raw.inwardQty,
            outwardQty = raw.outwardQty,
            openingBalanceQty = opening,
            closingBalanceQty = closing,
            unitRate = raw.unitRate,
            movementValue = raw.value
        )
    }

    val allCats = (uiState.itemCategories.values + records.map { it.category })
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    val allItems = records.map { it.itemName }.distinct().sorted()

    return StockDetailComputed(
        companyName = company.name,
        periodLabel = periodLabel,
        records = records,
        categories = listOf("All Categories") + allCats,
        items = listOf("All Items") + allItems
    )
}

private fun buildStockDetailExportPayload(
    data: StockDetailComputed,
    records: List<StockMovementRecord>
): ReportExportPayload {
    val totalInQty = records.sumOf { it.inwardQty }
    val totalOutQty = records.sumOf { it.outwardQty }
    val netQty = totalInQty - totalOutQty
    val inwardVal = records.filter { it.inwardQty > 0 }.sumOf { it.movementValue }
    val outwardVal = records.filter { it.outwardQty > 0 }.sumOf { it.movementValue }
    val netVal = inwardVal - outwardVal

    return ReportExportPayload(
        title = "Stock Detail Movement Ledger",
        subtitle = "${data.companyName} • ${data.periodLabel} • FIFO Cost Basis",
        companyName = data.companyName,
        fyLabel = "FY 2026-27",
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Total Movements" to "${records.size} Records",
            "Total Inward Qty" to "+$totalInQty PCS",
            "Total Outward Qty" to "-$totalOutQty PCS",
            "Net Balance Qty" to "${if (netQty >= 0) "+" else ""}$netQty PCS",
            "Net Movement Value" to formatInrExact(netVal)
        ),
        headers = listOf("Voucher No", "Date", "Type", "Party", "Item", "Category", "Inward", "Outward", "Balance", "Rate", "Value"),
        rows = records.map { r ->
            listOf(
                r.voucherNo,
                r.dateLabel,
                r.docBadgeLabel,
                r.partyName,
                r.itemName,
                r.category,
                if (r.inwardQty > 0) "+${r.inwardQty} ${r.unit}" else "—",
                if (r.outwardQty > 0) "-${r.outwardQty} ${r.unit}" else "—",
                "${r.closingBalanceQty} ${r.unit}",
                formatInrExact(r.unitRate),
                formatInrExact(r.movementValue)
            )
        }
    )
}

@Composable
fun StockDetailReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var selectedItem by remember { mutableStateOf("All Items") }
    var selectedType by remember { mutableStateOf(StockDetailTypeFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var itemMenuOpen by remember { mutableStateOf(false) }
    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        uiState.parties,
        uiState.stockAdjustments,
        selectedPeriod
    ) {
        computeStockDetailReport(uiState, selectedPeriod)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRecords = remember(computed.records, selectedCategory, selectedItem, selectedType, queryLower) {
        computed.records.filter { r ->
            val matchesCat = selectedCategory == "All Categories" || r.category.equals(selectedCategory, ignoreCase = true)
            val matchesItem = selectedItem == "All Items" || r.itemName.equals(selectedItem, ignoreCase = true)
            val matchesType = when (selectedType) {
                StockDetailTypeFilter.ALL -> true
                StockDetailTypeFilter.INWARD -> r.kind == StockMovementKind.INWARD
                StockDetailTypeFilter.OUTWARD -> r.kind == StockMovementKind.OUTWARD
                StockDetailTypeFilter.ADJUSTMENT -> r.kind == StockMovementKind.ADJUSTMENT
            }
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.partyName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.voucherNo.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesItem && matchesType && matchesSearch
        }
    }

    val totalInwardQty = filteredRecords.sumOf { it.inwardQty }
    val totalOutwardQty = filteredRecords.sumOf { it.outwardQty }
    val netBalanceQty = totalInwardQty - totalOutwardQty
    val totalInwardValue = filteredRecords.filter { it.inwardQty > 0 }.sumOf { it.movementValue }
    val totalOutwardValue = filteredRecords.filter { it.outwardQty > 0 }.sumOf { it.movementValue }
    val netMovementValue = totalInwardValue - totalOutwardValue
    val isPositiveNet = netMovementValue >= 0.0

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
                    val payload = buildStockDetailExportPayload(computed, filteredRecords)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Detail PDF saved") }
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
                    val payload = buildStockDetailExportPayload(computed, filteredRecords)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Detail Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodOptions = listOf("This Month", "Last Month", "This Quarter", "FY 2026-27")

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
                            .testTag("stock_detail_back_btn"),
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
                            text = "Stock Detail",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "INVENTORY REPORT • ${filteredRecords.size} Movement Record${if (filteredRecords.size == 1) "" else "s"}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4-Action Export Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StockDetailExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = StockDetailRoseBorder,
                        tag = "stock_detail_pdf_btn",
                        onClick = { pdfLauncher.launch("Stock_Detail_$periodSlug.pdf") }
                    )
                    StockDetailExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "stock_detail_excel_btn",
                        onClick = { excelLauncher.launch("Stock_Detail_$periodSlug.xlsx") }
                    )
                    StockDetailExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "stock_detail_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Stock Detail Ledger — ${computed.companyName}")
                                appendLine("Movements: ${filteredRecords.size} Records")
                                appendLine("Total Inward: +$totalInwardQty PCS (${formatInrExact(totalInwardValue)})")
                                appendLine("Total Outward: -$totalOutwardQty PCS (${formatInrExact(totalOutwardValue)})")
                                append("Net Balance: ${if (netBalanceQty >= 0) "+" else ""}$netBalanceQty PCS • Net Value: ${formatInrExact(netMovementValue)}")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Stock Detail Report")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share Stock Detail")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    StockDetailExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "stock_detail_print_btn",
                        onClick = {
                            printReportPayload(context, buildStockDetailExportPayload(computed, filteredRecords), onShowFeedback)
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
                    // Hero Metric Card: Net Movement Value (Clean Light Emerald Tinted Card)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPositiveNet) TxEmeraldBg else TxRoseBg,
                        border = BorderStroke(1.5.dp, if (isPositiveNet) TxEmeraldBorder else StockDetailRoseBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NET MOVEMENT VALUE (INVENTORY)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.5.sp,
                                    color = if (isPositiveNet) TxEmeraldDark else TxRoseDark
                                )
                                ReportPillTag(
                                    text = if (isPositiveNet) "Realized Balance" else "Net Outward",
                                    bgColor = TxCard,
                                    textColor = if (isPositiveNet) TxEmeraldDark else TxRoseDark
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatInrExact(netMovementValue),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp,
                                    color = TxInk
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(TxCard),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = if (isPositiveNet) TxEmeraldDark else TxRoseDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Aggregate valuation of stock movements & inward receipts",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }
                    }

                    // 2x2 Secondary KPI Grid (Clean White Cards)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 1: Total Movements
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
                                    text = "TOTAL MOVEMENTS",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = "${filteredRecords.size} Record${if (filteredRecords.size == 1) "" else "s"}",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Recorded stock entries",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Card 2: Total Inward Qty
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, StockDetailAmberBorder),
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
                                        text = "TOTAL INWARD QTY",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = StockDetailAmberDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportPillTag("IN", StockDetailAmberBg, StockDetailAmberDark)
                                }
                                Text(
                                    text = "$totalInwardQty PCS",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    color = TxEmeraldDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Purchases & receipts",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted,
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
                        // Card 3: Total Outward Qty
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
                                    text = "TOTAL OUTWARD QTY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = "$totalOutwardQty PCS",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    color = TxRoseDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Sales, issues & deliveries",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Card 4: Net Balance Qty
                        val netQtyStr = "${if (netBalanceQty >= 0) "+" else ""}$netBalanceQty PCS"
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, if (netBalanceQty >= 0) TxEmeraldBorder else StockDetailRoseBorder),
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
                                        text = "NET BALANCE QTY",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (netBalanceQty >= 0) TxEmeraldDark else TxRoseDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportPillTag(
                                        text = netQtyStr,
                                        bgColor = if (netBalanceQty >= 0) TxEmeraldBg else TxRoseBg,
                                        textColor = if (netBalanceQty >= 0) TxEmeraldDark else TxRoseDark
                                    )
                                }
                                Text(
                                    text = netQtyStr,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    color = if (netBalanceQty >= 0) TxEmeraldDark else TxRoseDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Net running closing stock",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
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
                                    .testTag("stock_detail_period_dropdown")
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
                                    .testTag("stock_detail_category_dropdown")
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
                                        text = "Search Party, Item, or Voucher...",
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
                                        .testTag("stock_detail_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = TxMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    // Horizontal Filter Pills: Item Picker + Movement Type Buckets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Item selector pill
                        Box {
                            val itemActive = selectedItem != "All Items"
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (itemActive) TxSkyBg else TxCard,
                                border = BorderStroke(1.dp, if (itemActive) TxSkyBorder else TxBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { itemMenuOpen = true }
                                    .testTag("stock_detail_item_filter_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (itemActive) selectedItem else "All Items",
                                        fontFamily = InterFontFamily,
                                        fontWeight = if (itemActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = if (itemActive) TxSkyDark else TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 150.dp)
                                    )
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = "Select item",
                                        tint = if (itemActive) TxSkyDark else TxMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = itemMenuOpen,
                                onDismissRequest = { itemMenuOpen = false }
                            ) {
                                computed.items.forEach { itName ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = itName,
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        onClick = {
                                            selectedItem = itName
                                            itemMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        StockDetailTypeFilter.entries.forEach { bucket ->
                            val selected = selectedType == bucket
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) TxEmeraldBg else TxCard,
                                border = BorderStroke(1.dp, if (selected) TxEmeraldBorder else TxBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedType = bucket }
                                    .testTag("stock_detail_filter_${bucket.name.lowercase(Locale.US)}")
                            ) {
                                Text(
                                    text = bucket.label,
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    color = if (selected) TxEmeraldDark else TxMuted,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Section Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TxEmeraldDark)
                            )
                            Text(
                                text = "STOCK MOVEMENTS (${filteredRecords.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TxInk
                            )
                        }
                        Text(
                            text = "Chronological Order",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted
                        )
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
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
                                .padding(vertical = 28.dp, horizontal = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = TxMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No stock movements found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            Text(
                                text = "Try adjusting the period, category, item filter, or search text.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    val isExpanded = expandedIds[record.id] == true
                    StockMovementCard(
                        record = record,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedIds.clear()
                            } else {
                                expandedIds.clear()
                                expandedIds[record.id] = true
                            }
                        },
                        onOpenVoucher = record.voucherId?.let { vid ->
                            { onOpenInvoiceDetail(vid) }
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
                            Text(
                                text = "${filteredRecords.size} Records | Complete Ledger",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        StockDetailSummaryRow("Total Movements:", "${filteredRecords.size} Entries", TxInk)
                        StockDetailSummaryRow("Total Inward Quantity:", "+$totalInwardQty PCS", TxEmeraldDark)
                        StockDetailSummaryRow("Total Outward Quantity:", "-$totalOutwardQty PCS", TxRoseDark)
                        StockDetailSummaryRow("Net Balance In Stock:", "$netBalanceQty PCS", TxInk)
                        StockDetailSummaryRow("Total Inward Value:", formatInrExact(totalInwardValue), TxInk)
                        StockDetailSummaryRow("Total Outward Value:", formatInrExact(totalOutwardValue), TxInk)

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "NET MOVEMENT VALUE",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.4.sp,
                                    color = TxEmeraldDark
                                )
                                Text(
                                    text = "Closing Stock Balance",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = formatInrExact(netMovementValue),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    color = if (isPositiveNet) TxEmeraldDark else TxRoseDark
                                )
                                ReportPillTag(
                                    text = "FIFO Valuation",
                                    bgColor = TxEmeraldBg,
                                    textColor = TxEmeraldDark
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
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
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val allExpanded = filteredRecords.isNotEmpty() && filteredRecords.all { expandedIds[it.id] == true }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val next = !allExpanded
                                filteredRecords.forEach { expandedIds[it.id] = next }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("stock_detail_detailed_breakdown_btn")
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse" else "Detailed Breakdown",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TxEmeraldDark
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TxEmeraldDark,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMovementCard(
    record: StockMovementRecord,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onOpenVoucher: (() -> Unit)?
) {
    val (badgeBg, badgeBorder, badgeText) = when (record.kind) {
        StockMovementKind.INWARD -> Triple(TxEmeraldBg, TxEmeraldBorder, TxEmeraldDark)
        StockMovementKind.OUTWARD -> Triple(TxRoseBg, StockDetailRoseBorder, TxRoseDark)
        StockMovementKind.ADJUSTMENT -> Triple(StockDetailAmberBg, StockDetailAmberBorder, StockDetailAmberDark)
    }

    Surface(
        shape = RoundedCornerShape(13.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .testTag("stock_movement_card_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Voucher No + Date & Movement Type Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TxInk
                    ) {
                        Text(
                            text = record.voucherNo,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = record.dateLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        color = TxMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = record.docBadgeLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Party & Product Title
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = record.partyName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = record.itemName.uppercase(Locale.getDefault()),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    lineHeight = 16.5.sp,
                    color = TxInk
                )
            }

            // 4-Column Metric Matrix: INWARD | OUTWARD | BALANCE | RATE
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
                    StockDetailMatrixCell(
                        label = "INWARD",
                        value = if (record.inwardQty > 0) "+${record.inwardQty} ${record.unit}" else "—",
                        valueColor = if (record.inwardQty > 0) TxEmeraldDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StockDetailMatrixCell(
                        label = "OUTWARD",
                        value = if (record.outwardQty > 0) "-${record.outwardQty} ${record.unit}" else "—",
                        valueColor = if (record.outwardQty > 0) TxRoseDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StockDetailMatrixCell(
                        label = "BALANCE",
                        value = "${record.closingBalanceQty} ${record.unit}",
                        valueColor = if (record.closingBalanceQty < 0) TxRoseDark else TxInk,
                        modifier = Modifier.weight(1f)
                    )
                    StockDetailMatrixCell(
                        label = "RATE",
                        value = formatInrExact(record.unitRate),
                        valueColor = TxInk,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)

            // Bottom Summary Line: Movement Value + Direction Pill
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
                        text = "Movement Value:",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(record.movementValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = TxEmeraldDark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = record.footerBadgeLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Expandable Breakdown Details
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
                                text = "Category: ${record.category}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TxInk
                            )
                            Text(
                                text = "HSN: ${record.hsnCode} • GST ${record.gstRate}%",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stock Flow: ${record.openingBalanceQty} → ${record.closingBalanceQty} ${record.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TxInk
                            )
                            if (onOpenVoucher != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onOpenVoucher)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Open Voucher",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = TxSkyDark
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open voucher",
                                        tint = TxSkyDark,
                                        modifier = Modifier.size(13.dp)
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
private fun StockDetailMatrixCell(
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
            fontSize = 11.sp,
            color = TxMuted,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.5.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StockDetailSummaryRow(
    label: String,
    value: String,
    valueColor: Color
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
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor
        )
    }
}

@Composable
private fun StockDetailExportChip(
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
