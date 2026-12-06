package com.example.ui.screens.reports

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Store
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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

private enum class ItemPartyLedgerMode(val label: String) {
    SALE("Sale Ledger"),
    PURCHASE("Purchase Ledger")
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
    val quantity: Double,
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
    val categories: List<String>,
    val partyGroups: List<String>
)

private fun computeItemReportByParty(
    uiState: BuildXUiState,
    periodPreset: String,
    customStartIso: String,
    customEndIso: String
): ItemPartyComputed {
    val company = uiState.activeCompany
    val periodDisplay = formatItemStockHeaderPeriodPill(periodPreset, customStartIso, customEndIso)
    val periodBadge = formatItemStockPeriodBarText(periodPreset, customStartIso, customEndIso)

    val activeItems = uiState.stockItems.filter { !it.isDeleted }
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val stockById = activeItems.associateBy { it.id }
    val stockByName = activeItems.associateBy { it.name.lowercase(Locale.getDefault()) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    fun mapVouchers(isPurchase: Boolean): List<ItemPartyRecord> {
        val targetType = if (isPurchase) VoucherType.PURCHASE else VoucherType.SALE
        val returnType = if (isPurchase) VoucherType.DEBIT_NOTE else VoucherType.CREDIT_NOTE
        val out = mutableListOf<ItemPartyRecord>()
        uiState.vouchers
            .filter { v ->
                isValidReportVoucher(v) &&
                    (v.voucherType == targetType || v.voucherType == returnType) &&
                    matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
            }
            .forEachIndexed { vIdx, v ->
                val isReturn = v.voucherType == returnType
                val party = matchPartyForVoucher(v, activeParties)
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
                            ?: "General"
                        val safeQty = if (line.qty.isFinite()) line.qty else 0.0
                        val safeRate = if (line.rate.isFinite()) line.rate else 0.0
                        val grossVal = roundReportMoney((safeQty * safeRate).coerceAtLeast(0.0))
                        val discVal = roundReportMoney(line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0)
                        val rawNetTaxable = if (line.taxableAmount > 0.0 && line.taxableAmount.isFinite()) line.taxableAmount else (grossVal - discVal).coerceAtLeast(0.0)
                        val netTaxable = roundReportMoney(rawNetTaxable)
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
                                quantity = if (isReturn) -safeQty else safeQty,
                                unitRate = safeRate,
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
                    val safeAmt = if (v.amount.isFinite()) v.amount else 0.0
                    val rawNetTaxable = if (v.taxableValue > 0.0 && v.taxableValue.isFinite()) v.taxableValue else if (rate > 0) safeAmt / (1.0 + rate / 100.0) else safeAmt
                    val netTaxable = roundReportMoney(rawNetTaxable)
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
                            category = "General",
                            skuOrHsn = "-",
                            unit = "PCS",
                            quantity = if (isReturn) -1.0 else 1.0,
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
    val allCategories = ItemDisplaySanitizer.normalizeItemCategoryOptions(
        uiState.itemCategories.values +
            activeItems.map { it.category } +
            saleRecords.map { it.category } +
            purchaseRecords.map { it.category }
    )
    val allPartyGroups = ItemDisplaySanitizer.normalizePartyGroupOptions(
        activeParties.map { it.partyGroup } +
            saleRecords.map { it.partyGroup } +
            purchaseRecords.map { it.partyGroup }
    )

    return ItemPartyComputed(
        companyName = company.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = periodDisplay,
        periodBadge = periodBadge,
        saleRecords = saleRecords,
        purchaseRecords = purchaseRecords,
        categories = allCategories,
        partyGroups = allPartyGroups
    )
}

private fun buildItemByPartyExportPayload(
    data: ItemPartyComputed,
    mode: ItemPartyLedgerMode,
    records: List<ItemPartyRecord>
): ReportExportPayload {
    val modeName = mode.label
    return ReportExportPayload(
        title = "Item Report By Party ($modeName)",
        subtitle = "${data.companyName} • ${data.periodBadge}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            (if (mode == ItemPartyLedgerMode.SALE) "Customers" else "Suppliers") to "${records.map { it.partyName }.distinct().size}",
            "Total Volume" to "${formatDecimalQty(records.sumOf { it.quantity })} Units",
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
                "${formatDecimalQty(r.quantity)} ${r.unit}",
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
    var selectedPeriod by remember { mutableStateOf("This Month") }
    var customStartIso by remember { mutableStateOf("") }
    var customEndIso by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var selectedPartyGroup by remember { mutableStateOf(ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.parties,
        selectedPeriod,
        customStartIso,
        customEndIso
    ) {
        computeItemReportByParty(uiState, selectedPeriod, customStartIso, customEndIso)
    }

    val modeRecords = if (selectedMode == ItemPartyLedgerMode.SALE) computed.saleRecords else computed.purchaseRecords
    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRecords = remember(modeRecords, selectedCategory, selectedPartyGroup, queryLower) {
        modeRecords.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                r.category.equals(selectedCategory, ignoreCase = true)
            val matchesGroup = ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) ||
                r.partyGroup.equals(selectedPartyGroup, ignoreCase = true)
            val matchesQuery = if (queryLower.isEmpty()) true else {
                r.partyName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.skuOrHsn.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.docNumber.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.partyGroup.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesGroup && matchesQuery
        }
    }

    val isSaleMode = selectedMode == ItemPartyLedgerMode.SALE
    val distinctParties = filteredRecords.map { it.partyName }.distinct().size
    val totalQty = filteredRecords.sumOf { it.quantity }
    val grossTotal = filteredRecords.sumOf { it.grossValue }
    val discountTotal = filteredRecords.sumOf { it.discountValue }
    val netTotal = filteredRecords.sumOf { it.netValue }

    val activeFilterCount = remember(
        searchQuery,
        selectedPeriod,
        selectedCategory,
        selectedPartyGroup,
        selectedMode
    ) {
        var count = 0
        if (searchQuery.isNotBlank()) count++
        if (selectedPeriod != "This Month") count++
        if (!ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) count++
        if (!ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup)) count++
        if (selectedMode != ItemPartyLedgerMode.SALE) count++
        count
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val periodSlug = computed.periodLabel.replace(Regex("[^A-Za-z0-9]+"), "_")
    val modeSlug = if (isSaleMode) "Sale" else "Purchase"

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
                        uiState = uiState,
                        isPurchase = selectedMode == ItemPartyLedgerMode.PURCHASE,
                        periodPreset = selectedPeriod,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        selectedCategory = selectedCategory,
                        selectedPartyGroup = selectedPartyGroup,
                        searchQuery = searchQuery
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TransactionReportPdfEngine.writeDocumentToStream(context, doc, out)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        ItemStockReportHeader(
            title = "Item Report By Party",
            companyName = computed.companyName,
            periodLabel = computed.periodLabel,
            onBack = onBack,
            onExportPdf = {
                val doc = ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
                    uiState = uiState,
                    isPurchase = selectedMode == ItemPartyLedgerMode.PURCHASE,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedPartyGroup = selectedPartyGroup,
                    searchQuery = searchQuery
                )
                pdfLauncher.launch("${doc.fileBaseName}.pdf")
            },
            onExportExcel = { excelLauncher.launch("Item_Report_By_Party_${modeSlug}_$periodSlug.xlsx") },
            onShare = {
                val doc = ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
                    uiState = uiState,
                    isPurchase = selectedMode == ItemPartyLedgerMode.PURCHASE,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedPartyGroup = selectedPartyGroup,
                    searchQuery = searchQuery
                )
                TransactionReportPdfEngine.shareDocumentPdf(context, doc)
                    .onFailure { onShowFeedback("Share failed: ${it.message ?: "Unknown error"}") }
            },
            onPrint = {
                val doc = ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
                    uiState = uiState,
                    isPurchase = selectedMode == ItemPartyLedgerMode.PURCHASE,
                    periodPreset = selectedPeriod,
                    customStartIso = customStartIso,
                    customEndIso = customEndIso,
                    selectedCategory = selectedCategory,
                    selectedPartyGroup = selectedPartyGroup,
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
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ItemStockFilterBar(
                        periodText = computed.periodBadge,
                        activeFilterCount = activeFilterCount,
                        onOpenFilters = { showFilterSheet = true }
                    )

                    val partyUnit = if (isSaleMode) {
                        if (distinctParties == 1) "Customer" else "Customers"
                    } else {
                        if (distinctParties == 1) "Supplier" else "Suppliers"
                    }
                    ItemStockSummaryCard(
                        title = if (isSaleMode) "Sale Ledger Summary" else "Purchase Ledger Summary",
                        badgeText = "$distinctParties $partyUnit",
                        tiles = listOf(
                            ItemStockKpiTile(
                                label = "Volume",
                                value = "${formatDecimalQty(totalQty)} Units",
                                tone = ItemStockKpiTone.SLATE
                            ),
                            ItemStockKpiTile(
                                label = "Gross",
                                value = formatInrCompactMetric(grossTotal),
                                tone = ItemStockKpiTone.AMBER
                            ),
                            ItemStockKpiTile(
                                label = if (isSaleMode) "Discount" else "Rebate",
                                value = formatInrCompactMetric(discountTotal),
                                tone = ItemStockKpiTone.ROSE
                            ),
                            ItemStockKpiTile(
                                label = if (isSaleMode) "Net Sale" else "Net Cost",
                                value = formatInrCompactMetric(netTotal),
                                tone = if (isSaleMode) ItemStockKpiTone.EMERALD else ItemStockKpiTone.SKY
                            )
                        )
                    )

                    ReportRegisterSectionTitle(
                        title = if (isSaleMode) "Party Sale Item Register" else "Party Purchase Item Register",
                        rightCaption = "${filteredRecords.size} ${if (filteredRecords.size == 1) "Record" else "Records"}"
                    )
                }
            }

            if (filteredRecords.isEmpty()) {
                item {
                    ReportEmptyCard(
                        title = if (isSaleMode) "No party sale records match filters" else "No party purchase records match filters",
                        subtitle = "Try resetting filters, switching ledger type, or changing the date period."
                    )
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    ItemPartyTransactionCard(
                        record = record,
                        onClick = { onOpenInvoiceDetail(record.voucherId) }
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
            reportTitle = "Item Report By Party",
            subtitle = "Refine date range, ledger type, party group, and item category",
            searchPlaceholder = "Search product name, party, HSN, or invoice #...",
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
                    key = "ledger_type",
                    label = "LEDGER TYPE",
                    options = ItemPartyLedgerMode.entries.map { it.label },
                    selected = selectedMode.label,
                    defaultValue = ItemPartyLedgerMode.SALE.label
                ),
                ItemStockFilterSection(
                    key = "party_group",
                    label = "PARTY GROUP",
                    options = computed.partyGroups,
                    selected = selectedPartyGroup,
                    defaultValue = ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
                    useDropdown = true
                )
            ),
            onDismiss = { showFilterSheet = false },
            onApply = { result ->
                searchQuery = result.searchQuery
                selectedPeriod = result.periodPreset
                customStartIso = result.customStartIso
                customEndIso = result.customEndIso
                selectedCategory = result.category
                selectedMode = ItemPartyLedgerMode.entries.firstOrNull {
                    it.label == result.extras["ledger_type"]
                } ?: ItemPartyLedgerMode.SALE
                selectedPartyGroup = result.extras["party_group"] ?: ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
                showFilterSheet = false
            }
        )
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
                                fontSize = 14.sp,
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
                            fontSize = 12.sp,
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
                        text = "${formatDecimalQty(record.quantity)} ${record.unit}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxSkyDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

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
                            fontSize = 10.sp,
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
                            fontSize = 12.sp,
                            color = TxInk
                        )
                    }
                }
            }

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
                fontSize = 10.sp,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
