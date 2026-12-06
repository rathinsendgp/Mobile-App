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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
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
import kotlin.math.abs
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
    val inwardQty: Double,
    val outwardQty: Double,
    val openingBalanceQty: Double,
    val closingBalanceQty: Double,
    val unitRate: Double,
    val movementValue: Double
)

private data class StockDetailComputed(
    val companyName: String,
    val fyLabel: String,
    val valuationMethodLabel: String,
    val periodLabel: String,
    val records: List<StockMovementRecord>,
    val categories: List<String>,
    val items: List<String>
)

private fun computeStockDetailReport(
    uiState: BuildXUiState,
    periodLabel: String,
    customStartIso: String,
    customEndIso: String
): StockDetailComputed {
    val company = uiState.activeCompany
    val normPreset = normalizeItemStockPreset(periodLabel)
    val activeItems = uiState.stockItems.filter {
        !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds
    }
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val itemById = uiState.stockItems.filter { !it.isDeleted }.associateBy { it.id }
    val voucherById = uiState.vouchers.associateBy { it.id }

    val valuationMethod = runCatching {
        org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
            .optString("stockValuationMethod", "FIFO")
            .ifBlank { "FIFO" }
    }.getOrDefault("FIFO")

    fun matchesPeriodDate(isoOrLabel: String): Boolean =
        matchesItemStockDate(isoOrLabel, normPreset, customStartIso, customEndIso)

    fun isStrictlyBeforePeriod(isoOrLabel: String): Boolean =
        isBeforePeriodStart(isoOrLabel, normPreset, customStartIso, customEndIso)

    data class RawEntry(
        val key: String,
        val itemKey: String,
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
        val inwardQty: Double,
        val outwardQty: Double,
        val unitRate: Double,
        val value: Double
    )

    val rawEntries = mutableListOf<RawEntry>()
    val itemsTouched = mutableSetOf<Long>()
    val runningByItem = mutableMapOf<String, Double>()

    val allNonDeletedMovements = uiState.stockMovements
        .filter { !it.isDeleted }
        .sortedWith(compareBy({ it.isoDate.ifBlank { "9999-12-31" } }, { it.id }))

    if (allNonDeletedMovements.isNotEmpty()) {
        val itemsWithOpeningMove = allNonDeletedMovements
            .filter { it.sourceDocumentType.equals("OPENING", ignoreCase = true) }
            .map { it.itemId }
            .toSet()

        activeItems.forEach { item ->
            if (item.id !in itemsWithOpeningMove && item.openingStock.isFinite() && item.openingStock != 0.0) {
                runningByItem["sku_${item.id}"] = item.openingStock
            }
        }

        allNonDeletedMovements.forEachIndexed { idx, m ->
            val stockItem = itemById[m.itemId]
            val itemKey = stockItem?.let { "sku_${it.id}" }
                ?: "name_${m.itemName.trim().lowercase(Locale.US)}"
            val isInward = m.movementType.equals("IN", ignoreCase = true) ||
                m.sourceDocumentType.equals("OPENING", ignoreCase = true) ||
                m.sourceDocumentType.equals("PURCHASE_BILL", ignoreCase = true) ||
                m.sourceDocumentType.equals("CREDIT_NOTE", ignoreCase = true)
            val qty = abs(if (m.quantity.isFinite()) m.quantity else 0.0)
            val dateStr = m.isoDate.ifBlank { m.remarks }

            if (isStrictlyBeforePeriod(dateStr)) {
                val prev = runningByItem[itemKey] ?: 0.0
                runningByItem[itemKey] = prev + if (isInward) qty else -qty
                return@forEachIndexed
            }
            if (!matchesPeriodDate(dateStr)) return@forEachIndexed

            if (stockItem != null) itemsTouched += stockItem.id
            val linkedVoucher = if (m.sourceDocumentId > 0L) voucherById[m.sourceDocumentId] else null
            val party = linkedVoucher?.let { matchPartyForVoucher(it, activeParties) }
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
            val unitRate = m.unitRate.takeIf { it > 0.0 && it.isFinite() }
                ?: stockItem?.purchasePrice?.takeIf { it > 0.0 && it.isFinite() }
                ?: stockItem?.salePrice?.takeIf { it.isFinite() }
                ?: 0.0
            val cat = stockItem?.category?.takeIf { it.isNotBlank() }
                ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                ?: "General"

            rawEntries += RawEntry(
                key = "sm_${m.id}_$idx",
                itemKey = itemKey,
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
                inwardQty = if (isInward) qty else 0.0,
                outwardQty = if (!isInward) qty else 0.0,
                unitRate = unitRate,
                value = roundReportMoney(unitRate * qty)
            )
        }
    } else {
        activeItems.forEach { item ->
            if (item.openingStock.isFinite() && item.openingStock != 0.0) {
                runningByItem["sku_${item.id}"] = item.openingStock
            }
        }
        val allValidVouchers = uiState.vouchers
            .filter { v ->
                isValidReportVoucher(v) &&
                    v.voucherType in setOf(
                        VoucherType.PURCHASE,
                        VoucherType.SALE,
                        VoucherType.CREDIT_NOTE,
                        VoucherType.DEBIT_NOTE,
                        VoucherType.DELIVERY_CHALLAN
                    )
            }
            .sortedWith(compareBy({ it.isoDate.ifBlank { "9999-12-31" } }, { it.id }))
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

        allValidVouchers.forEach { v ->
            val dateStr = v.isoDate.ifBlank { v.dateLabel }
            val isBefore = isStrictlyBeforePeriod(dateStr)
            val isInPeriod = !isBefore && matchesPeriodDate(dateStr)
            if (!isBefore && !isInPeriod) return@forEach

            val isInward = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
            val lines = linesByVoucher[v.id].orEmpty()
            lines.forEachIndexed { idx, line ->
                val stockItem = itemById[line.itemId]
                val itemKey = stockItem?.let { "sku_${it.id}" }
                    ?: "name_${line.itemName.trim().lowercase(Locale.US)}"
                val qty = abs((line.qty.takeIf { it.isFinite() } ?: 0.0) + (line.freeQty.takeIf { it.isFinite() } ?: 0.0))
                if (isBefore) {
                    val prev = runningByItem[itemKey] ?: 0.0
                    runningByItem[itemKey] = prev + if (isInward) qty else -qty
                    return@forEachIndexed
                }
                if (stockItem != null) itemsTouched += stockItem.id
                val party = matchPartyForVoucher(v, activeParties)
                val cat = stockItem?.category?.takeIf { it.isNotBlank() }
                    ?: stockItem?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
                    ?: "General"
                val safeRate = if (line.rate.isFinite()) line.rate else 0.0
                val lineVal = if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount else safeRate * qty
                rawEntries += RawEntry(
                    key = "vli_${line.id}_${v.id}_$idx",
                    itemKey = itemKey,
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
                    inwardQty = if (isInward) qty else 0.0,
                    outwardQty = if (!isInward) qty else 0.0,
                    unitRate = safeRate,
                    value = roundReportMoney(lineVal)
                )
            }
        }
    }

    var adjSeq = 1
    activeItems.forEach { item ->
        val itemKey = "sku_${item.id}"
        val fallbackOpening = if (item.openingStock.isFinite() && item.openingStock > 0.0) item.openingStock else item.stockQuantity.takeIf { it.isFinite() } ?: 0.0
        if (item.id !in itemsTouched && fallbackOpening > 0.0 && (runningByItem[itemKey] ?: 0.0) == 0.0) {
            val category = item.category.takeIf { it.isNotBlank() }
                ?: uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() }
                ?: "General"
            val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            val costRate = if (item.purchasePrice > 0.0 && item.purchasePrice.isFinite()) item.purchasePrice else item.salePrice.takeIf { it.isFinite() } ?: 0.0
            rawEntries += RawEntry(
                key = "adj_${item.id}",
                itemKey = itemKey,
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
                inwardQty = fallbackOpening,
                outwardQty = 0.0,
                unitRate = costRate,
                value = roundReportMoney(costRate * fallbackOpening)
            )
        }
    }

    val records = rawEntries.map { raw ->
        val opening = runningByItem[raw.itemKey] ?: 0.0
        val closing = opening + raw.inwardQty - raw.outwardQty
        runningByItem[raw.itemKey] = closing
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
    val allItems = records.map { it.itemName }.distinct().sorted()

    return StockDetailComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        valuationMethodLabel = valuationMethod,
        periodLabel = formatItemStockPeriodBarText(periodLabel, customStartIso, customEndIso),
        records = records,
        categories = ItemDisplaySanitizer.normalizeItemCategoryOptions(allCats),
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
    val inwardVal = roundReportMoney(records.filter { it.inwardQty > 0.0 }.sumOf { it.movementValue })
    val outwardVal = roundReportMoney(records.filter { it.outwardQty > 0.0 }.sumOf { it.movementValue })
    val netVal = roundReportMoney(inwardVal - outwardVal)

    return ReportExportPayload(
        title = "Stock Detail Movement Ledger",
        subtitle = "${data.companyName} • ${data.periodLabel} • ${data.valuationMethodLabel} Cost Basis",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Total Movements" to "${records.size} Records",
            "Total Inward Qty" to "+${formatDecimalQty(totalInQty)} Units",
            "Total Outward Qty" to "-${formatDecimalQty(totalOutQty)} Units",
            "Net Balance Qty" to "${if (netQty >= 0.0) "+" else ""}${formatDecimalQty(netQty)} Units",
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
                if (r.inwardQty > 0.0) "+${formatDecimalQty(r.inwardQty)} ${r.unit}" else "—",
                if (r.outwardQty > 0.0) "-${formatDecimalQty(r.outwardQty)} ${r.unit}" else "—",
                "${formatDecimalQty(r.closingBalanceQty)} ${r.unit}",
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
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var selectedItem by remember { mutableStateOf("All Items") }
    var selectedType by remember { mutableStateOf(StockDetailTypeFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.parties,
        uiState.stockMovements,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeStockDetailReport(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRecords = remember(computed.records, selectedCategory, selectedItem, selectedType, queryLower) {
        computed.records.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, ignoreCase = true)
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
    val totalInwardValue = roundReportMoney(filteredRecords.filter { it.inwardQty > 0.0 }.sumOf { it.movementValue })
    val totalOutwardValue = roundReportMoney(filteredRecords.filter { it.outwardQty > 0.0 }.sumOf { it.movementValue })
    val netMovementValue = roundReportMoney(totalInwardValue - totalOutwardValue)

    val activeFilterCount = listOf(
        selectedPeriod != "This Month",
        !ItemDisplaySanitizer.isAllItemCategories(selectedCategory),
        selectedItem != "All Items",
        selectedType != StockDetailTypeFilter.ALL,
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
                    val doc = ItemStockReportPdfBuilder.buildStockDetailLedgerDoc(
                        uiState = uiState,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        selectedItem = selectedItem,
                        selectedType = selectedType.label,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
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
                    } ?: error("Cannot open Excel stream")
                }
            }
            res.onSuccess { onShowFeedback("Stock Detail Excel exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Stock Detail",
            companyName = computed.companyName,
            periodLabel = formatItemStockHeaderPeriodPill(selectedPeriod, customStartIso, customEndIso),
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildStockDetailLedgerDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedItem = selectedItem,
                    selectedType = selectedType.label,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Stock_Detail_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildStockDetailLedgerDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedItem = selectedItem,
                    selectedType = selectedType.label,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildStockDetailLedgerDoc(
                    uiState = uiState,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedItem = selectedItem,
                    selectedType = selectedType.label,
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
                    title = "Movement Ledger Summary",
                    badgeText = "${filteredRecords.size} Entries",
                    tiles = listOf(
                        ItemStockKpiTile("Net Value", formatInrCompactMetric(netMovementValue), ItemStockKpiTone.SLATE),
                        ItemStockKpiTile("Movements", "${filteredRecords.size}", ItemStockKpiTone.AMBER),
                        ItemStockKpiTile("Inward Qty", "+${formatDecimalQty(totalInwardQty)}", ItemStockKpiTone.EMERALD),
                        ItemStockKpiTile("Outward Qty", "-${formatDecimalQty(totalOutwardQty)}", ItemStockKpiTone.ROSE)
                    )
                )
            }

            item {
                ReportRegisterSectionTitle(
                    title = "Detailed Stock Movements",
                    rightCaption = "${filteredRecords.size} Records"
                )
            }

            if (filteredRecords.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = "No stock movements match filters",
                        subtitle = "Try resetting filters or changing the date period."
                    )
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
        }
    }

    if (showFilterSheet) {
        val productOptions = remember(uiState.stockItems, uiState.itemCategories) {
            buildReportProductOptions(uiState.stockItems, uiState.itemCategories)
        }
        val extraSections = listOf(
            ItemStockFilterSection(
                key = "type",
                label = "MOVEMENT TYPE",
                options = StockDetailTypeFilter.entries.map { it.label },
                selected = selectedType.label,
                defaultValue = StockDetailTypeFilter.ALL.label
            )
        )
        ItemStockFilterBottomSheet(
            reportTitle = "Stock Detail",
            subtitle = "Refine date range, category, product, and movement type",
            searchPlaceholder = "Search product name, voucher #, party, or category...",
            initialSearch = searchQuery,
            initialPeriodPreset = selectedPeriod,
            defaultPeriodPreset = "This Month",
            initialCustomStartIso = customStartIso,
            initialCustomEndIso = customEndIso,
            showCategoryFilter = true,
            availableCategories = computed.categories,
            initialCategory = selectedCategory,
            availableProducts = productOptions,
            initialSelectedProduct = if (selectedItem.equals("All Items", ignoreCase = true)) {
                ALL_PRODUCTS_LABEL
            } else {
                selectedItem
            },
            separateProductSelection = true,
            extraSections = extraSections,
            onDismiss = { showFilterSheet = false },
            onApply = { res ->
                searchQuery = res.searchQuery
                selectedPeriod = res.periodPreset
                customStartIso = res.customStartIso
                customEndIso = res.customEndIso
                selectedCategory = res.category
                val typeLabel = res.extras["type"] ?: StockDetailTypeFilter.ALL.label
                selectedType = StockDetailTypeFilter.entries.firstOrNull { it.label == typeLabel } ?: StockDetailTypeFilter.ALL
                selectedItem = if (res.selectedProduct.equals(ALL_PRODUCTS_LABEL, ignoreCase = true)) {
                    "All Items"
                } else {
                    res.selectedProduct
                }
                showFilterSheet = false
            }
        )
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
                        fontSize = 10.sp,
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
                        fontSize = 12.sp,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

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
                    lineHeight = 18.sp,
                    color = TxInk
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
                    StockDetailMatrixCell(
                        label = "INWARD",
                        value = if (record.inwardQty > 0.0) "+${formatDecimalQty(record.inwardQty)} ${record.unit}" else "—",
                        valueColor = if (record.inwardQty > 0.0) TxEmeraldDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StockDetailMatrixCell(
                        label = "OUTWARD",
                        value = if (record.outwardQty > 0.0) "-${formatDecimalQty(record.outwardQty)} ${record.unit}" else "—",
                        valueColor = if (record.outwardQty > 0.0) TxRoseDark else TxMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StockDetailMatrixCell(
                        label = "BALANCE",
                        value = "${formatDecimalQty(record.closingBalanceQty)} ${record.unit}",
                        valueColor = if (record.closingBalanceQty < -0.0001) TxRoseDark else TxInk,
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
                        fontSize = 12.sp,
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
                        fontSize = 12.sp,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
                                text = "Category: ${record.category}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = TxInk
                            )
                            Text(
                                text = "HSN: ${record.hsnCode} • GST ${record.gstRate}%",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stock Flow: ${formatDecimalQty(record.openingBalanceQty)} → ${formatDecimalQty(record.closingBalanceQty)} ${record.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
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
                                        fontSize = 10.sp,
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
