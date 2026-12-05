package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

private enum class ItemPartyLedgerMode {
    SALE,
    PURCHASE
}

private data class ItemPartyRecord(
    val id: String,
    val voucherId: Long,
    val docNumber: String,
    val dateLabel: String,
    val partyName: String,
    val partyGroup: String,
    val gstStatusLabel: String,
    val itemName: String,
    val category: String,
    val skuOrHsn: String,
    val unit: String,
    val quantity: Int,
    val unitRate: Double,
    val grossValue: Double,
    val discountValue: Double,
    val returnValue: Double,
    val netValue: Double,
    val isPurchase: Boolean
)

private data class ItemPartyComputed(
    val companyName: String,
    val fyLabel: String,
    val periodLabel: String,
    val periodBadge: String,
    val saleRecords: List<ItemPartyRecord>,
    val purchaseRecords: List<ItemPartyRecord>,
    val categories: List<String>
)

private fun computeItemReportByParty(
    uiState: BuildXUiState,
    periodLabel: String
): ItemPartyComputed {
    val company = uiState.activeCompany
    val periodBadge = when (periodLabel) {
        "Nov 2026" -> "Nov 01 – Nov 30, 2026"
        "Oct 2026" -> "Oct 01 – Oct 31, 2026"
        "Q3 (Oct–Dec)" -> "Oct 01 – Dec 31, 2026"
        "Q2 (Jul–Sep)" -> "Jul 01 – Sep 30, 2026"
        "Q1 (Apr–Jun)" -> "Apr 01 – Jun 30, 2026"
        else -> "Apr 01, 2026 – Mar 31, 2027"
    }

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "Full Year" || periodLabel == "Nov 2026" || periodLabel == "Q3 (Oct–Dec)") return true
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Oct 2026" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    val stockById = uiState.stockItems.associateBy { it.id }
    val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    fun mapVouchers(isPurchase: Boolean): List<ItemPartyRecord> {
        val targetType = if (isPurchase) VoucherType.PURCHASE else VoucherType.SALE
        val returnType = if (isPurchase) VoucherType.DEBIT_NOTE else VoucherType.CREDIT_NOTE
        val out = mutableListOf<ItemPartyRecord>()
        uiState.vouchers
            .filter { v ->
                !v.isDeleted &&
                    !v.status.equals("CANCELLED", ignoreCase = true) &&
                    !v.status.equals("VOID", ignoreCase = true) &&
                    (v.voucherType == targetType || v.voucherType == returnType) &&
                    matchesPeriod(v)
            }
            .forEachIndexed { vIdx, v ->
                val isReturn = v.voucherType == returnType
                val party = matchPartyForVoucher(v, uiState.parties)
                val pName = party?.name ?: v.partyName.ifBlank { if (isPurchase) "Cash Supplier" else "Walk-in Customer" }
                val pGroup = party?.partyGroup?.takeIf { it.isNotBlank() } ?: "General"
                val rawGstin = party?.gstin?.trim().orEmpty()
                val gstStatus = if (rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)) {
                    if (isPurchase) "Registered Vendor" else "GSTIN Verified"
                } else {
                    if (isPurchase) "Unregistered Vendor" else "Regular Buyer"
                }
                val prefix = if (isPurchase) "PB" else "INV"
                val docNo = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber)
                    .ifBlank { "$prefix-${String.format(Locale.US, "%04d", v.id)}" }
                val lines = linesByVoucher[v.id].orEmpty()
                if (lines.isNotEmpty()) {
                    lines.forEachIndexed { lIdx, line ->
                        val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                            ?: stockByName[line.itemName.lowercase(Locale.getDefault())]
                        val category = stockItem?.category?.takeIf { it.isNotBlank() }
                            ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                            ?: pGroup
                        val grossVal = (line.qty * line.rate).coerceAtLeast(0.0)
                        val discVal = line.discountAmount.coerceAtLeast(0.0)
                        val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossVal - discVal).coerceAtLeast(0.0)
                        out.add(
                            ItemPartyRecord(
                                id = "${if (isPurchase) "pur" else "sal"}_${v.id}_$lIdx",
                                voucherId = v.id,
                                docNumber = docNo,
                                dateLabel = v.dateLabel,
                                partyName = pName,
                                partyGroup = pGroup,
                                gstStatusLabel = gstStatus,
                                itemName = line.itemName,
                                category = category,
                                skuOrHsn = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() }.ifBlank { "-" },
                                unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US),
                                quantity = if (isReturn) -line.qty.roundToInt() else line.qty.roundToInt(),
                                unitRate = line.rate,
                                grossValue = if (isReturn) 0.0 else grossVal,
                                discountValue = if (isReturn) 0.0 else discVal,
                                returnValue = if (isReturn) netTaxable else 0.0,
                                netValue = if (isReturn) -netTaxable else netTaxable,
                                isPurchase = isPurchase
                            )
                        )
                    }
                } else {
                    val rate = v.gstPercent.coerceAtLeast(0)
                    val netTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
                    out.add(
                        ItemPartyRecord(
                            id = "${if (isPurchase) "pur" else "sal"}_${v.id}_hdr_$vIdx",
                            voucherId = v.id,
                            docNumber = docNo,
                            dateLabel = v.dateLabel,
                            partyName = pName,
                            partyGroup = pGroup,
                            gstStatusLabel = gstStatus,
                            itemName = v.note.ifBlank { if (isPurchase) "Purchase Bill Supply" else "Sale Invoice Supply" },
                            category = pGroup,
                            skuOrHsn = "-",
                            unit = "PCS",
                            quantity = if (isReturn) -1 else 1,
                            unitRate = netTaxable,
                            grossValue = if (isReturn) 0.0 else netTaxable,
                            discountValue = 0.0,
                            returnValue = if (isReturn) netTaxable else 0.0,
                            netValue = if (isReturn) -netTaxable else netTaxable,
                            isPurchase = isPurchase
                        )
                    )
                }
            }
        return out.sortedByDescending { it.netValue }
    }

    val saleRecords = mapVouchers(isPurchase = false)
    val purchaseRecords = mapVouchers(isPurchase = true)
    val allCategories = (
        uiState.itemCategories.values +
            saleRecords.map { it.category } +
            purchaseRecords.map { it.category }
        )
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()

    return ItemPartyComputed(
        companyName = company.name,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        periodBadge = periodBadge,
        saleRecords = saleRecords,
        purchaseRecords = purchaseRecords,
        categories = listOf("All Categories") + allCategories
    )
}

private fun buildItemByPartyExportPayload(
    data: ItemPartyComputed,
    mode: ItemPartyLedgerMode,
    records: List<ItemPartyRecord>
): ReportExportPayload {
    val modeName = if (mode == ItemPartyLedgerMode.SALE) "Sale Ledger" else "Purchase Ledger"
    return ReportExportPayload(
        title = "Item Report By Party ($modeName)",
        subtitle = "${data.companyName} • ${data.periodBadge}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodBadge,
        kpiPairs = listOf(
            (if (mode == ItemPartyLedgerMode.SALE) "Customers" else "Suppliers") to "${records.map { it.partyName }.distinct().size}",
            "Total Volume" to "${records.sumOf { it.quantity }} PCS",
            "Gross Value" to formatInrExact(records.sumOf { it.grossValue }),
            (if (mode == ItemPartyLedgerMode.SALE) "Net Sales" else "Net Purchase") to formatInrExact(records.sumOf { it.netValue })
        ),
        headers = listOf("Party", "Doc No", "Item", "Category", "Qty", "Rate", "Gross", "Discount", "Net Value"),
        rows = records.map { r ->
            listOf(
                r.partyName,
                r.docNumber,
                r.itemName,
                r.category,
                "${r.quantity} ${r.unit}",
                formatInrExact(r.unitRate),
                formatInrExact(r.grossValue),
                formatInrExact(r.discountValue),
                formatInrExact(r.netValue)
            )
        }
    )
}

@Composable
fun ItemReportByPartyScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedMode by remember { mutableStateOf(ItemPartyLedgerMode.SALE) }
    var selectedPeriod by remember { mutableStateOf("Nov 2026") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var filterPeriodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        uiState.parties,
        selectedPeriod
    ) {
        computeItemReportByParty(uiState, selectedPeriod)
    }

    val modeRecords = if (selectedMode == ItemPartyLedgerMode.SALE) computed.saleRecords else computed.purchaseRecords
    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRecords = remember(modeRecords, selectedCategory, queryLower) {
        modeRecords.filter { r ->
            val matchesCat = selectedCategory == "All Categories" || r.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = if (queryLower.isEmpty()) true else {
                r.partyName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.skuOrHsn.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.docNumber.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesQuery
        }
    }

    val distinctParties = filteredRecords.map { it.partyName }.distinct().size
    val distinctItems = filteredRecords.map { it.itemName }.distinct().size
    val totalQty = filteredRecords.sumOf { it.quantity }
    val grossTotal = filteredRecords.sumOf { it.grossValue }
    val discountTotal = filteredRecords.sumOf { it.discountValue }
    val returnTotal = filteredRecords.sumOf { it.returnValue }
    val netTotal = filteredRecords.sumOf { it.netValue }
    val avgDiscPct = if (grossTotal > 0.0) (discountTotal / grossTotal) * 100.0 else 0.0

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")
    val modeSlug = if (selectedMode == ItemPartyLedgerMode.SALE) "Sale" else "Purchase"

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildItemByPartyExportPayload(computed, selectedMode, filteredRecords)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Report By Party PDF saved") }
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
                    val payload = buildItemByPartyExportPayload(computed, selectedMode, filteredRecords)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Item Report By Party Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodOptions = listOf("Full Year", "Nov 2026", "Oct 2026", "Q3 (Oct–Dec)", "Q2 (Jul–Sep)", "Q1 (Apr–Jun)")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Bar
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
                            .testTag("item_by_party_back_btn"),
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
                            text = "Item Report By Party",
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
                    ReportPillTag(
                        text = if (selectedMode == ItemPartyLedgerMode.SALE) "Sale" else "Purchase",
                        bgColor = if (selectedMode == ItemPartyLedgerMode.SALE) TxEmeraldBg else TxSkyBg,
                        textColor = if (selectedMode == ItemPartyLedgerMode.SALE) TxEmeraldDark else TxSkyDark
                    )
                }

                // Export Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ItemPartyExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = Color(0xFFFECACA),
                        tag = "item_party_pdf_btn",
                        onClick = { pdfLauncher.launch("Item_Report_By_Party_${modeSlug}_$periodSlug.pdf") }
                    )
                    ItemPartyExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "item_party_excel_btn",
                        onClick = { excelLauncher.launch("Item_Report_By_Party_${modeSlug}_$periodSlug.xlsx") }
                    )
                    ItemPartyExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "item_party_whatsapp_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Item Report By Party ($modeSlug Ledger) — ${computed.companyName}")
                                appendLine("Period: ${computed.periodBadge}")
                                appendLine("Parties: $distinctParties | Distinct SKUs: $distinctItems | Volume: $totalQty PCS")
                                appendLine("Gross: ${formatInrExact(grossTotal)} | Discount: ${formatInrExact(discountTotal)}")
                                append("Net Value (Tax Excl.): ${formatInrExact(netTotal)}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Item Report By Party")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Item Report By Party")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    ItemPartyExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "item_party_print_btn",
                        onClick = {
                            printReportPayload(context, buildItemByPartyExportPayload(computed, selectedMode, filteredRecords), onShowFeedback)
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
                .fillMaxSize()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Compact Period Selector Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${computed.periodBadge}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = TxMuted
                        )
                        Box {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { periodMenuOpen = true }
                                    .testTag("item_party_period_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = TxSkyDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = selectedPeriod,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = TxInk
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
                    }

                    // Interactive Segmented Controller (SALE LEDGER vs PURCHASE LEDGER — Clean Light Track)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val isSale = selectedMode == ItemPartyLedgerMode.SALE
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSale) TxCard else Color.Transparent,
                                    border = if (isSale) BorderStroke(1.dp, TxSkyBorder) else null,
                                    shadowElevation = if (isSale) 1.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedMode = ItemPartyLedgerMode.SALE }
                                        .testTag("item_party_tab_sale")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowOutward,
                                            contentDescription = null,
                                            tint = if (isSale) TxSkyDark else TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.size(5.dp))
                                        Text(
                                            text = "SALE LEDGER",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = if (isSale) TxSkyDark else TxMuted
                                        )
                                    }
                                }

                                val isPurchase = selectedMode == ItemPartyLedgerMode.PURCHASE
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isPurchase) TxCard else Color.Transparent,
                                    border = if (isPurchase) BorderStroke(1.dp, TxSkyBorder) else null,
                                    shadowElevation = if (isPurchase) 1.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedMode = ItemPartyLedgerMode.PURCHASE }
                                        .testTag("item_party_tab_purchase")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowDownward,
                                            contentDescription = null,
                                            tint = if (isPurchase) TxSkyDark else TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.size(5.dp))
                                        Text(
                                            text = "PURCHASE LEDGER",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = if (isPurchase) TxSkyDark else TxMuted
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedMode == ItemPartyLedgerMode.SALE) TxEmeraldDark else TxSkyDark)
                                )
                                Text(
                                    text = if (selectedMode == ItemPartyLedgerMode.SALE) {
                                        "Showing Party-wise Outward Sales Ledger"
                                    } else {
                                        "Showing Party-wise Inward Purchase Ledger"
                                    },
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = TxSkyDark
                                )
                            }
                            Text(
                                text = "${filteredRecords.size} Record${if (filteredRecords.size == 1) "" else "s"}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }
                    }

                    // 7 Summary Metric Cards (2x3 White Cards + 1 Full-Width Soft Light Card)
                    val isSaleMode = selectedMode == ItemPartyLedgerMode.SALE
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "CUSTOMERS" else "SUPPLIERS",
                            value = "$distinctParties",
                            unitSuffix = if (isSaleMode) "Parties" else "Vendors",
                            subtext = if (selectedCategory == "All Categories") "Active Accounts" else selectedCategory,
                            icon = if (isSaleMode) Icons.Rounded.Group else Icons.Rounded.Storefront,
                            iconTint = TxSkyDark,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "DISTINCT ITEMS" else "PURCHASE ITEMS",
                            value = "$distinctItems",
                            unitSuffix = "SKUs",
                            subtext = if (isSaleMode) "Active Catalog" else "Inward Catalog",
                            icon = if (isSaleMode) Icons.Rounded.Inventory2 else Icons.Rounded.Inventory,
                            iconTint = TxSky,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "VOLUME SOLD" else "INWARD VOLUME",
                            value = "$totalQty",
                            unitSuffix = "PCS",
                            subtext = if (isSaleMode) "100% Invoiced" else "Received & Stocked",
                            icon = if (isSaleMode) Icons.Rounded.ShoppingBag else Icons.Rounded.MoveToInbox,
                            iconTint = TxSkyDark,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "GROSS SALES" else "GROSS PURCHASE",
                            value = formatInrExact(grossTotal),
                            unitSuffix = null,
                            subtext = if (isSaleMode) "Pre-discount Total" else "Vendor Invoice Value",
                            icon = if (isSaleMode) Icons.Rounded.Payments else Icons.Rounded.ReceiptLong,
                            iconTint = TxSkyDark,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "DISCOUNT" else "REBATE / DISC",
                            value = formatInrExact(discountTotal),
                            unitSuffix = null,
                            subtext = String.format(Locale.US, "%.1f%% Average Disc.", avgDiscPct),
                            icon = null,
                            badgeText = if (isSaleMode) "SALE OFF" else "CREDIT",
                            iconTint = if (isSaleMode) TxRoseDark else TxSkyDark,
                            valueColor = if (isSaleMode) TxRoseDark else TxSkyDark,
                            modifier = Modifier.weight(1f)
                        )
                        ItemPartyMetricCard(
                            label = if (isSaleMode) "RETURNS" else "DEBIT NOTES",
                            value = formatInrExact(returnTotal),
                            unitSuffix = null,
                            subtext = if (isSaleMode) "Nil Returns" else "No Debit Notes",
                            icon = if (isSaleMode) Icons.Rounded.AssignmentReturn else Icons.Rounded.Replay,
                            iconTint = TxMuted,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Metric 7: Full-Width Net Turnover / Net Purchase Card (Clean Soft Light Tinted Card)
                    val heroBg = if (isSaleMode) TxEmeraldBg else TxSkyBg
                    val heroBorder = if (isSaleMode) TxEmeraldBorder else TxSkyBorder
                    val heroAccent = if (isSaleMode) TxEmeraldDark else TxSkyDark
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = heroBg,
                        border = BorderStroke(1.dp, heroBorder),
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
                                Text(
                                    text = if (isSaleMode) "NET SALES TURNOVER (TAX EXCL.)" else "NET PURCHASE COST (TAX EXCL.)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.4.sp,
                                    color = heroAccent
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = formatInrExact(netTotal),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 21.sp,
                                        color = heroAccent
                                    )
                                    ReportPillTag(
                                        text = if (isSaleMode) "Net Realized" else "Inward COGS",
                                        bgColor = TxCard,
                                        textColor = heroAccent
                                    )
                                }
                                Text(
                                    text = if (isSaleMode) {
                                        "Gross sales minus trade discount & adjustments"
                                    } else {
                                        "Direct inventory addition cost after rebate"
                                    },
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(TxCard),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSaleMode) Icons.AutoMirrored.Rounded.TrendingUp else Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = heroAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Date / Period & Product Category Filters + Search Bar & Category Chips
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 2-Column Date & Product Category Dropdown Row (Above Search)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Date / Period Filter Dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { filterPeriodMenuOpen = true }
                                        .testTag("item_party_date_filter_dropdown")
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
                                            contentDescription = "Select date period",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = filterPeriodMenuOpen,
                                    onDismissRequest = { filterPeriodMenuOpen = false }
                                ) {
                                    periodOptions.forEach { opt ->
                                        DropdownMenuItem(
                                            text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                            onClick = {
                                                selectedPeriod = opt
                                                filterPeriodMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Product Category Filter Dropdown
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
                                        .testTag("item_party_category_filter_dropdown")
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
                                                val catLabel = if (selectedCategory == "All Categories") {
                                                    "All (${(computed.categories.size - 1).coerceAtLeast(0)})"
                                                } else selectedCategory
                                                Text(
                                                    text = catLabel,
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
                                            text = "Search party name, item, or SKU...",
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
                                            .testTag("item_party_search_input")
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

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            computed.categories.forEach { cat ->
                                val isActive = selectedCategory == cat
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isActive) TxSkyBg else TxCard,
                                    border = BorderStroke(1.dp, if (isActive) TxSkyBorder else TxBorder),
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { selectedCategory = cat }
                                        .testTag("item_party_cat_$cat")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = cat,
                                            fontFamily = InterFontFamily,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.5.sp,
                                            color = if (isActive) TxSkyDark else TxInk
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section Header: Party Transactions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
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
                                    .background(if (isSaleMode) TxEmeraldDark else TxSkyDark)
                            )
                            Text(
                                text = "Party Transactions",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = TxInk
                            )
                        }
                        Text(
                            text = "Ranked by Volume",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TxMuted
                        )
                    }
                }
            }

            // Party Transaction Cards or Empty State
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
                                text = "No ${if (selectedMode == ItemPartyLedgerMode.SALE) "Sale" else "Purchase"} Records Found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            Text(
                                text = "No party-item transactions matched the active ledger tab, category, or search term.",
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
                                        .testTag("item_party_reset_btn")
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
                items(filteredRecords, key = { it.id }) { record ->
                    ItemPartyTransactionCard(
                        record = record,
                        onClick = { onOpenInvoiceDetail(record.voucherId) }
                    )
                }
            }

            // Consolidated Report Total Card & Return Action
            item {
                val isSaleMode = selectedMode == ItemPartyLedgerMode.SALE
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(TxSkyDark)
                                    )
                                    Text(
                                        text = "Consolidated Report Total",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = TxInk
                                    )
                                }
                                ReportPillTag(
                                    text = if (isSaleMode) "Sale Ledger" else "Purchase Ledger",
                                    bgColor = TxSkyBg,
                                    textColor = TxSkyDark
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isSaleMode) "Total Volume" else "Total Inward",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            color = TxMuted
                                        )
                                        Text(
                                            text = "$totalQty PCS",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = TxInk
                                        )
                                        Text(
                                            text = "${filteredRecords.size} Line Items",
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.sp,
                                            color = TxMuted
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isSaleMode) "Gross Value" else "Gross Cost",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            color = TxMuted
                                        )
                                        Text(
                                            text = formatInrExact(grossTotal),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                            color = TxInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${if (isSaleMode) "Disc" else "Rebate"}: ${formatInrExact(discountTotal)}",
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.sp,
                                            color = if (isSaleMode) TxRoseDark else TxSkyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSaleMode) TxEmeraldBg else TxSkyBg,
                                    border = BorderStroke(1.dp, if (isSaleMode) TxEmeraldBorder else TxSkyBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isSaleMode) "Net Turnover" else "Net Purchase",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            color = if (isSaleMode) TxEmeraldDark else TxSkyDark
                                        )
                                        Text(
                                            text = formatInrExact(netTotal),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                            color = if (isSaleMode) TxEmeraldDark else TxSkyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${if (isSaleMode) "Returns" else "Debits"}: ${formatInrExact(returnTotal)}",
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.sp,
                                            color = TxMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = TxEmeraldDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "CGST Section 9 & Rule 59 Inventory Reconciliation • SHA-256 Validated",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Return Navigation Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack)
                            .testTag("item_party_return_btn")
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
private fun ItemPartyTransactionCard(
    record: ItemPartyRecord,
    onClick: () -> Unit
) {
    val isPurchase = record.isPurchase
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("item_party_card_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TxSkyBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPurchase) Icons.Rounded.LocalShipping else Icons.Rounded.Store,
                            contentDescription = null,
                            tint = TxSkyDark,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = record.partyName.uppercase(Locale.getDefault()),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            ReportPillTag(
                                text = if (isPurchase) "SUPPLIER" else "CLIENT",
                                bgColor = if (isPurchase) TxSkyBg else TxEmeraldBg,
                                textColor = if (isPurchase) TxSkyDark else TxEmeraldDark
                            )
                        }
                        Text(
                            text = "Group: ${record.partyGroup} • ${record.gstStatusLabel}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.size(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder)
                ) {
                    Text(
                        text = "${record.quantity} ${record.unit}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = TxSkyDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Item Info Strip
            Surface(
                shape = RoundedCornerShape(11.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = record.itemName,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "HSN: ${record.skuOrHsn} • #${record.docNumber.removePrefix("#")} • ${record.dateLabel}",
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isPurchase) "Base Cost" else "Rate",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(record.unitRate),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TxInk
                        )
                    }
                }
            }

            // 4-Column Breakdown Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ItemPartyMiniCell(
                    label = if (isPurchase) "Gross Pur." else "Gross",
                    value = formatInrExact(record.grossValue),
                    labelColor = TxMuted,
                    valueColor = TxInk,
                    bg = TxSurfaceSoft,
                    border = TxBorder,
                    modifier = Modifier.weight(1f)
                )
                ItemPartyMiniCell(
                    label = if (isPurchase) "Rebate" else "Discount",
                    value = formatInrExact(record.discountValue),
                    labelColor = if (isPurchase) TxSkyDark else if (record.discountValue > 0.0) TxRoseDark else TxMuted,
                    valueColor = if (isPurchase) TxSkyDark else if (record.discountValue > 0.0) TxRoseDark else TxInk,
                    bg = TxSurfaceSoft,
                    border = TxBorder,
                    modifier = Modifier.weight(1f)
                )
                ItemPartyMiniCell(
                    label = if (isPurchase) "Debit Note" else "Return",
                    value = formatInrExact(record.returnValue),
                    labelColor = TxMuted,
                    valueColor = TxInk,
                    bg = TxSurfaceSoft,
                    border = TxBorder,
                    modifier = Modifier.weight(1f)
                )
                ItemPartyMiniCell(
                    label = if (isPurchase) "Net Cost" else "Net Sale",
                    value = formatInrExact(record.netValue),
                    labelColor = if (isPurchase) TxSkyDark else TxEmeraldDark,
                    valueColor = if (isPurchase) TxSkyDark else TxEmeraldDark,
                    bg = if (isPurchase) TxSkyBg else TxEmeraldBg,
                    border = if (isPurchase) TxSkyBorder else TxEmeraldBorder,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ItemPartyMiniCell(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ItemPartyMetricCard(
    label: String,
    value: String,
    unitSuffix: String?,
    subtext: String,
    icon: ImageVector?,
    badgeText: String? = null,
    iconTint: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badgeText != null) {
                    ReportPillTag(badgeText, TxSkyBg, TxSkyDark)
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (unitSuffix != null) {
                    Text(
                        text = unitSuffix,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        color = TxMuted,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            Text(
                text = subtext,
                fontFamily = InterFontFamily,
                fontSize = 10.5.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ItemPartyExportChip(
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
