package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockItemEntity
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.QuickStockPickerBottomSheet
import com.example.ui.components.SaleLineItem
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.Tertiary
import com.example.viewmodel.formatInr
import java.util.Locale
import kotlin.math.roundToInt

private val AddItemPageBg = PageSurface
private val AddItemFieldBg = Color(0xFFF3F6FF)
private val AddItemDivider = Color(0xFFE2E8F0)

private const val ALL_CATEGORIES_LABEL = "All Categories"

private val UnitOptions = listOf(
    "PCS" to "PCS (Pieces)",
    "BOX" to "BOX (Boxes)",
    "BTL" to "BTL (Bottles)",
    "UNT" to "UNT (Units)",
    "KG" to "KG (Kilograms)"
)

private val GstSlabs = listOf(0, 5, 12, 18, 28)

@Composable
fun AddItemToSaleScreen(
    invoiceNumber: String,
    editingItem: SaleLineItem?,
    stockItems: List<StockItemEntity>,
    isPurchase: Boolean = false,
    initialCategory: String = ALL_CATEGORIES_LABEL,
    onCategoryChange: (String) -> Unit = {},
    onBack: () -> Unit,
    onAddItemToInvoice: (SaleLineItem) -> Unit
) {
    BackHandler(onBack = onBack)

    // Load real Item Categories / Product Groups from database records (Windows EXE parity)
    val categoryOptions = remember(stockItems) {
        val dynamicCats = stockItems
            .asSequence()
            .filter { !it.isDeleted }
            .mapNotNull { item ->
                item.category.trim().ifBlank { item.brand.trim() }.takeIf { it.isNotBlank() }
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .toList()
        listOf(ALL_CATEGORIES_LABEL) + dynamicCats
    }

    val editingStockMatch = remember(editingItem?.id, stockItems) {
        editingItem?.let { ei ->
            stockItems.firstOrNull { (ei.stockItemId > 0L && it.id == ei.stockItemId) || it.name.equals(ei.name, ignoreCase = true) }
        }
    }

    // Empty Product Selection parity: when editingItem == null, pre-select linked voucher Item Category if chosen
    var selectedBrand by remember(editingItem?.id, initialCategory, categoryOptions) {
        val initialCat = if (editingItem != null) {
            editingStockMatch?.let { st ->
                st.category.trim().ifBlank { st.brand.trim() }
            }?.takeIf { it.isNotBlank() }
        } else {
            categoryOptions.firstOrNull { it.equals(initialCategory.trim(), ignoreCase = true) }
        }
        mutableStateOf(initialCat ?: ALL_CATEGORIES_LABEL)
    }
    var selectedStockItemId by remember(editingItem?.id) {
        mutableStateOf(editingItem?.stockItemId ?: editingStockMatch?.id ?: 0L)
    }
    var itemName by remember(editingItem?.id) {
        mutableStateOf(editingItem?.name ?: "")
    }
    var hsnCode by remember(editingItem?.id) {
        mutableStateOf(editingItem?.hsnCode ?: "")
    }
    var batchCode by remember(editingItem?.id) {
        mutableStateOf(editingItem?.batch ?: "")
    }
    var expiryLabel by remember(editingItem?.id) {
        mutableStateOf("")
    }
    var inStockQty by remember(editingItem?.id) {
        mutableIntStateOf(editingStockMatch?.quantity ?: 0)
    }

    var qtyText by remember(editingItem?.id) {
        mutableStateOf(ItemEntryFormLogic.defaultQuantity(editingItem).toString())
    }
    var selectedUnitCode by remember(editingItem?.id) {
        val raw = editingItem?.unit?.uppercase(Locale.getDefault()) ?: "PCS"
        val normalized = when {
            raw.startsWith("PC") -> "PCS"
            raw.startsWith("BOX") -> "BOX"
            raw.startsWith("BTL") -> "BTL"
            raw.startsWith("UNT") -> "UNT"
            raw.startsWith("KG") -> "KG"
            else -> "PCS"
        }
        mutableStateOf(normalized)
    }

    var taxWithInclusive by remember(editingItem?.id, isPurchase) {
        mutableStateOf(
            if (isPurchase) {
                editingItem?.isTaxInclusive ?: false
            } else {
                editingItem?.isTaxInclusive ?: editingStockMatch?.isTaxInclusive ?: false
            }
        )
    }
    var gstRate by remember(editingItem?.id) {
        mutableIntStateOf(editingItem?.gstPercent ?: editingStockMatch?.gstRate ?: 18)
    }

    // Exact stored MRP (never auto-multiplied by GST, blank when no product selected)
    var mrpText by remember(editingItem?.id) {
        val initMrp = editingItem?.mrp?.takeIf { it > 0.0 } ?: editingStockMatch?.mrp?.takeIf { it > 0.0 }
        mutableStateOf(initMrp?.let { String.format(Locale.US, "%.2f", it) } ?: "")
    }
    var rateText by remember(editingItem?.id) {
        val initRate = editingItem?.rate?.takeIf { it > 0.0 }
        mutableStateOf(initRate?.let { String.format(Locale.US, "%.2f", it) } ?: "")
    }

    var discountPercentText by remember(editingItem?.id) {
        val initDiscPct = editingItem?.discountPercent ?: 0.0
        val formatted = if (initDiscPct > 0.009) {
            if (initDiscPct % 1.0 == 0.0) initDiscPct.toInt().toString() else String.format(Locale.US, "%.1f", initDiscPct)
        } else {
            ""
        }
        mutableStateOf(formatted)
    }
    var discountAmountText by remember(editingItem?.id) {
        val initDiscPct = editingItem?.discountPercent ?: 0.0
        val formatted = if (editingItem != null && initDiscPct > 0.009) {
            val initDiscAmt = (editingItem.rate * editingItem.quantity * initDiscPct) / 100.0
            if (initDiscAmt > 0.009) String.format(Locale.US, "%.2f", initDiscAmt) else ""
        } else {
            ""
        }
        mutableStateOf(formatted)
    }

    // Dropdown & picker states
    var brandMenuExpanded by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var taxModeMenuExpanded by remember { mutableStateOf(false) }
    var gstMenuExpanded by remember { mutableStateOf(false) }
    var showStockScannerSheet by remember { mutableStateOf(false) }

    val parsedQty = ItemEntryFormLogic.parseQuantity(qtyText)
    val parsedRate = (rateText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val hasValidProductPricing = itemName.isNotBlank() && parsedRate > 0.0
    val grossBeforeDisc = parsedRate * parsedQty
    val parsedDiscountAmt = if (hasValidProductPricing) {
        (discountAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grossBeforeDisc)
    } else {
        0.0
    }

    // Exact Windows EXE invoiceMathEngine.ts calculation parity
    val baseRatePerUnit = if (taxWithInclusive && gstRate > 0) {
        parsedRate / (1.0 + gstRate / 100.0)
    } else {
        parsedRate
    }
    val subtotalBase = baseRatePerUnit * parsedQty
    val effectiveDiscountBase = if (taxWithInclusive && gstRate > 0) {
        parsedDiscountAmt / (1.0 + gstRate / 100.0)
    } else {
        parsedDiscountAmt
    }
    val taxableAmount = (subtotalBase - effectiveDiscountBase).coerceAtLeast(0.0)
    val taxAmount = (taxableAmount * gstRate) / 100.0
    val totalItemAmount = taxableAmount + taxAmount
    val halfTaxLabel = String.format(Locale.US, "%.1f", gstRate / 2.0)

    fun syncDiscountAmountFromPercent(newQty: Int = parsedQty, newRate: Double = parsedRate, pctVal: Double? = discountPercentText.toDoubleOrNull()) {
        if (newRate <= 0.0 || discountPercentText.isBlank() || (pctVal ?: 0.0) <= 0.009) {
            discountAmountText = ""
            return
        }
        val pct = (pctVal ?: 0.0).coerceIn(0.0, 100.0)
        val amt = (newRate * newQty * pct) / 100.0
        discountAmountText = if (amt > 0.009) String.format(Locale.US, "%.2f", amt) else ""
    }

    fun clearSelectedProductPricing() {
        selectedStockItemId = 0L
        itemName = ""
        hsnCode = ""
        batchCode = ""
        expiryLabel = ""
        inStockQty = 0
        mrpText = ""
        rateText = ""
        discountPercentText = ""
        discountAmountText = ""
    }

    fun applyStockItem(stock: StockItemEntity) {
        selectedStockItemId = stock.id
        itemName = stock.name
        hsnCode = stock.hsnCode
        batchCode = stock.itemCode.ifBlank { "STK-${stock.id}" }
        inStockQty = stock.quantity
        gstRate = stock.gstRate
        // Purchase Bill strictly uses Purchase Price + Exclusive default; Sale uses Sale Price + Sale Tax Type
        taxWithInclusive = if (isPurchase) false else stock.isTaxInclusive
        val unitUpper = stock.unit.uppercase(Locale.getDefault())
        selectedUnitCode = when {
            unitUpper.startsWith("BOX") -> "BOX"
            unitUpper.startsWith("BTL") -> "BTL"
            unitUpper.startsWith("UNT") -> "UNT"
            unitUpper.startsWith("KG") -> "KG"
            else -> "PCS"
        }
        // EXACT Windows EXE MRP parity: display stored product MRP verbatim (never multiply rate by GST!)
        mrpText = if (stock.mrp > 0.0) String.format(Locale.US, "%.2f", stock.mrp) else ""
        val exactRate = (if (isPurchase) stock.purchasePrice else stock.salePrice).coerceAtLeast(0.0)
        rateText = if (exactRate > 0.0) String.format(Locale.US, "%.2f", exactRate) else ""
        val itemCat = stock.category.trim().ifBlank { stock.brand.trim() }
        if (itemCat.isNotBlank()) selectedBrand = itemCat
        syncDiscountAmountFromPercent(newQty = parsedQty, newRate = exactRate)
    }

    // Products filtered by selected Item Category / Product Group
    val categoryFilteredStockItems = remember(selectedBrand, stockItems) {
        ItemEntryFormLogic.filterByCategory(stockItems, selectedBrand)
    }

    // Matching catalog suggestions within selected category (returns ALL matching items, never capped at 6)
    val matchingStockSuggestions = remember(itemName, categoryFilteredStockItems, selectedBrand, selectedStockItemId, stockItems) {
        ItemEntryFormLogic.searchCatalogItems(
            stockItems = stockItems,
            selectedCategory = selectedBrand,
            query = itemName,
            selectedStockItemId = selectedStockItemId,
            allCategoriesSource = stockItems
        )
    }
    var searchVisibleLimit by remember(itemName.trim(), selectedBrand, matchingStockSuggestions.size) {
        mutableIntStateOf(ITEM_SEARCH_PAGE_SIZE)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AddItemPageBg)
            .imePadding()
    ) {
        // Unified Clean Light Accounting Top Bar matching code_ef668b0a.html
        BuildXTopBar(
            title = when {
                editingItem == null && isPurchase -> "Add Items to Purchase"
                editingItem == null -> "Add Items to Sale"
                isPurchase -> "Edit Purchase Item"
                else -> "Edit Sale Item"
            },
            badgeText = "ITEM LINE ENTRY",
            onBack = onBack,
            backTestTag = "add_item_back_button",
            trailingContent = {
                BuildXTopBarPill(
                    text = invoiceNumber,
                    icon = Icons.Rounded.ReceiptLong
                )
            }
        )

        // Scrollable Body with Mouse Drag Scroll + Scrollbar
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .testTag("add_item_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // CARD 1: Brand / Product Group
                AddItemSectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Brand / Product Group",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                        Text(
                            text = "*",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Error
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AddItemFieldBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { brandMenuExpanded = true }
                                .testTag("add_item_brand_selector")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Category,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = selectedBrand,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Select brand",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = brandMenuExpanded,
                            onDismissRequest = { brandMenuExpanded = false },
                            containerColor = Color.White
                        ) {
                            categoryOptions.forEach { brand ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = brand,
                                            fontWeight = if (brand == selectedBrand) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        selectedBrand = brand
                                        onCategoryChange(brand)
                                        brandMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // CARD 2: Item Name / SKU
                AddItemSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Item Name / SKU",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "*",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Error
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceContainer
                            ) {
                                Text(
                                    text = "HSN: $hsnCode",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceContainerHigh,
                                border = BorderStroke(1.dp, Secondary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showStockScannerSheet = true }
                                    .testTag("add_item_scan_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = "Scan barcode",
                                        tint = Primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Scan",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary
                                    )
                                }
                            }
                        }
                    }

                    // Search / SKU input field
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = AddItemFieldBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (itemName.isEmpty()) {
                                    Text(
                                        text = "Type or scan item name / SKU",
                                        fontSize = 14.sp,
                                        color = SlateMuted.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = itemName,
                                    onValueChange = { itemName = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_item_name_input")
                                )
                            }
                            if (itemName.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .clickable { clearSelectedProductPricing() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear item name",
                                        tint = SlateMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Paginated, scrollable catalog search results (all matching items accessible)
                    if (matchingStockSuggestions.isNotEmpty()) {
                        val totalMatches = matchingStockSuggestions.size
                        val effectiveCount = minOf(searchVisibleLimit, totalMatches)
                        val visibleSuggestions = remember(matchingStockSuggestions, effectiveCount) {
                            matchingStockSuggestions.take(effectiveCount)
                        }
                        val suggestionListState = rememberLazyListState()
                        val shouldLoadMore by remember {
                            derivedStateOf {
                                val layoutInfo = suggestionListState.layoutInfo
                                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                layoutInfo.totalItemsCount > 0 && lastVisible >= layoutInfo.totalItemsCount - 3
                            }
                        }
                        LaunchedEffect(shouldLoadMore, totalMatches) {
                            if (shouldLoadMore && searchVisibleLimit < totalMatches) {
                                searchVisibleLimit = (searchVisibleLimit + ITEM_SEARCH_PAGE_SIZE).coerceAtMost(totalMatches)
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("add_item_search_results_container")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Showing $effectiveCount of $totalMatches matching item${if (totalMatches == 1) "" else "s"}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted,
                                    modifier = Modifier.testTag("add_item_search_count")
                                )
                                if (effectiveCount < totalMatches) {
                                    Text(
                                        text = "Show All ($totalMatches)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { searchVisibleLimit = totalMatches }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("add_item_search_show_all")
                                    )
                                }
                            }

                            LazyColumn(
                                state = suggestionListState,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp)
                                    .testTag("add_item_search_results_list")
                            ) {
                                items(visibleSuggestions, key = { it.id }) { suggestion ->
                                    val displayPrice = ItemEntryFormLogic.relevantDisplayPrice(suggestion, isPurchase)
                                    val subMeta = buildString {
                                        if (suggestion.itemCode.isNotBlank()) append("SKU: ${suggestion.itemCode}")
                                        if (suggestion.barcode.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append("BC: ${suggestion.barcode}")
                                        }
                                        if (isNotEmpty()) append(" • ")
                                        append("Stock: ${suggestion.quantity}")
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = SurfaceContainer.copy(alpha = 0.75f),
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { applyStockItem(suggestion) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = suggestion.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = subMeta,
                                                    fontSize = 10.sp,
                                                    color = SlateMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = formatInr(displayPrice),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Primary
                                            )
                                        }
                                    }
                                }
                                if (effectiveCount < totalMatches) {
                                    item(key = "load_more_catalog_items") {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = AddItemFieldBg,
                                            border = BorderStroke(1.dp, Primary.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    searchVisibleLimit = (searchVisibleLimit + ITEM_SEARCH_PAGE_SIZE).coerceAtMost(totalMatches)
                                                }
                                                .testTag("add_item_search_load_more")
                                        ) {
                                            Text(
                                                text = "Load More (${totalMatches - effectiveCount} more matching items)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Primary,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Info Pills Row: In Stock, Batch, Expiry
                    val pillScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mouseHorizontalDragScroll(pillScroll)
                            .horizontalScroll(pillScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Tertiary)
                                )
                                Text(
                                    text = "In Stock: $inStockQty pcs",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateMuted
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = "Batch #$batchCode",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = "Exp: $expiryLabel",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // ROW 3: Quantity & Unit 2-Column Tactile Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quantity Card
                    AddItemSectionCard(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quantity",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            Text(
                                text = "Step: 1",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = AddItemFieldBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .size(29.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable(enabled = parsedQty > 0) {
                                            val next = ItemEntryFormLogic.stepQuantity(parsedQty, -1)
                                            qtyText = next.toString()
                                            syncDiscountAmountFromPercent(newQty = next)
                                        }
                                        .testTag("add_item_qty_minus")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = "Decrease quantity",
                                            tint = if (parsedQty > 0) MaterialTheme.colorScheme.onSurface else SlateMuted.copy(alpha = 0.45f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (qtyText.isEmpty()) {
                                        Text(
                                            text = "0",
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateMuted.copy(alpha = 0.55f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    BasicTextField(
                                        value = qtyText,
                                        onValueChange = { raw ->
                                            val normalized = ItemEntryFormLogic.normalizeQuantityInput(raw)
                                            qtyText = normalized
                                            val q = ItemEntryFormLogic.parseQuantity(normalized)
                                            syncDiscountAmountFromPercent(newQty = q)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("add_item_qty_input")
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .size(29.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            val next = ItemEntryFormLogic.stepQuantity(parsedQty, 1)
                                            qtyText = next.toString()
                                            syncDiscountAmountFromPercent(newQty = next)
                                        }
                                        .testTag("add_item_qty_plus")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Increase quantity",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Unit Card
                    AddItemSectionCard(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unit",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )

                        Box(modifier = Modifier.fillMaxWidth()) {
                            val activeUnitLabel = UnitOptions.firstOrNull { it.first == selectedUnitCode }?.second
                                ?: "PCS (Pieces)"
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = AddItemFieldBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { unitMenuExpanded = true }
                                    .testTag("add_item_unit_selector")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = activeUnitLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select unit",
                                        tint = SlateMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = unitMenuExpanded,
                                onDismissRequest = { unitMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                UnitOptions.forEach { (code, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                fontWeight = if (code == selectedUnitCode) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedUnitCode = code
                                            unitMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // CARD 4: Pricing Details (MRP & Rate / Unit + Tax Mode)
                AddItemSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sell,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Pricing Details",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = AddItemFieldBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { taxModeMenuExpanded = true }
                                    .testTag("add_item_tax_mode_selector")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Tax:",
                                        fontSize = 12.sp,
                                        color = SlateMuted
                                    )
                                    Text(
                                        text = if (taxWithInclusive) "With Tax" else "Without Tax",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Secondary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Tax mode",
                                        tint = Secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = taxModeMenuExpanded,
                                onDismissRequest = { taxModeMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Without Tax", fontWeight = if (!taxWithInclusive) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        taxWithInclusive = false
                                        taxModeMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("With Tax", fontWeight = if (taxWithInclusive) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        taxWithInclusive = true
                                        taxModeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // MRP
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "MRP",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            PrefixNumberInputBox(
                                prefix = "₹",
                                value = mrpText,
                                testTag = "add_item_mrp_input",
                                onValueChange = { mrpText = it }
                            )
                        }

                        // Rate / Unit
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Rate / Unit",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateMuted
                                )
                                Text(
                                    text = if (taxWithInclusive) "Incl." else "Base",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Primary
                                )
                            }
                            PrefixNumberInputBox(
                                prefix = "₹",
                                value = rateText,
                                testTag = "add_item_rate_input",
                                onValueChange = { raw ->
                                    rateText = raw
                                    val newRate = raw.toDoubleOrNull() ?: 0.0
                                    syncDiscountAmountFromPercent(newRate = newRate)
                                }
                            )
                        }
                    }
                }

                // CARD 5: Trade Discount
                AddItemSectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Percent,
                            contentDescription = null,
                            tint = Tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Trade Discount",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Discount %
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Discount %",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            SuffixNumberInputBox(
                                suffix = "%",
                                value = discountPercentText,
                                testTag = "add_item_discount_pct_input",
                                onValueChange = { raw ->
                                    discountPercentText = raw
                                    if (raw.isBlank()) {
                                        discountAmountText = ""
                                    } else {
                                        val pct = (raw.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                                        val amt = (parsedRate * parsedQty * pct) / 100.0
                                        discountAmountText = if (amt > 0.009) String.format(Locale.US, "%.2f", amt) else ""
                                    }
                                }
                            )
                        }

                        // Discount Amount
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Discount Amount",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            PrefixNumberInputBox(
                                prefix = "₹",
                                value = discountAmountText,
                                testTag = "add_item_discount_amt_input",
                                onValueChange = { raw ->
                                    discountAmountText = raw
                                    if (raw.isBlank()) {
                                        discountPercentText = ""
                                    } else {
                                        val amt = raw.toDoubleOrNull() ?: 0.0
                                        if (grossBeforeDisc > 0.0) {
                                            val pct = ((amt / grossBeforeDisc) * 100.0).coerceIn(0.0, 100.0)
                                            discountPercentText = if (pct > 0.009) String.format(Locale.US, "%.1f", pct) else ""
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // CARD 6: GST Tax Slab & Calculation Breakdown
                AddItemSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "GST Tax Slab",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = SurfaceContainer,
                                border = BorderStroke(1.dp, Primary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { gstMenuExpanded = true }
                                    .testTag("add_item_gst_selector")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "GST @ $gstRate%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select GST slab",
                                        tint = Primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = gstMenuExpanded,
                                onDismissRequest = { gstMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                GstSlabs.forEach { slab ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "GST @ $slab%",
                                                fontWeight = if (slab == gstRate) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            gstRate = slab
                                            gstMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Calculation Breakdown Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AddItemFieldBg)
                            .border(1.dp, SlateBorder, RoundedCornerShape(9.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subtotal (Base Rate × Qty)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            Text(
                                text = formatInr(subtotalBase),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Discount Applied",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            Text(
                                text = "- ${formatInr(effectiveDiscountBase)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableSubText
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tax Amount",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateMuted
                                )
                                Text(
                                    text = "(CGST $halfTaxLabel% + SGST $halfTaxLabel%)",
                                    fontSize = 12.sp,
                                    color = SlateMuted.copy(alpha = 0.85f)
                                )
                            }
                            Text(
                                text = "+ ${formatInr(taxAmount)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        HorizontalDivider(color = AddItemDivider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL ITEM AMOUNT",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Rounded Final Price",
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                            }
                            Text(
                                text = formatInr(totalItemAmount),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary,
                                modifier = Modifier.testTag("add_item_total_amount")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Bottom Sticky Action Bar matching code_ef668b0a.html & BuildX Design System
        BuildXBottomBarContainer {
            Button(
                onClick = {
                    if (!ItemEntryFormLogic.canAddItemToInvoice(itemName, parsedQty, parsedRate)) {
                        return@Button
                    }
                    val finalName = itemName.trim()
                    val finalRate = (parsedRate * 100.0).roundToInt() / 100.0
                    val enteredPct = discountPercentText.trim().toDoubleOrNull()?.coerceIn(0.0, 99.9)
                    val finalDiscPct = when {
                        enteredPct != null && enteredPct > 0.0 -> (enteredPct * 100.0).roundToInt() / 100.0
                        grossBeforeDisc > 0.0 && parsedDiscountAmt > 0.0 ->
                            ((((parsedDiscountAmt / grossBeforeDisc) * 100.0).coerceIn(0.0, 99.9)) * 100.0).roundToInt() / 100.0
                        else -> 0.0
                    }
                    val unitDisplay = when (selectedUnitCode) {
                        "PCS" -> if (parsedQty == 1) "pc" else "pcs"
                        else -> selectedUnitCode.lowercase(Locale.getDefault())
                    }
                    val matchedStock = stockItems.firstOrNull {
                        (selectedStockItemId > 0L && it.id == selectedStockItemId) ||
                            it.name.equals(finalName, ignoreCase = true)
                    }
                    val finalMrp = mrpText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: matchedStock?.mrp ?: 0.0
                    onAddItemToInvoice(
                        SaleLineItem(
                            id = editingItem?.id ?: System.currentTimeMillis(),
                            name = finalName,
                            hsnCode = hsnCode.trim().ifBlank { matchedStock?.hsnCode ?: "" },
                            batch = batchCode.trim(),
                            quantity = parsedQty,
                            unit = unitDisplay,
                            rate = finalRate,
                            discountPercent = finalDiscPct,
                            gstPercent = gstRate,
                            stockItemId = matchedStock?.id ?: editingItem?.stockItemId ?: 0L,
                            fractionalQty = parsedQty.toDouble(),
                            isTaxInclusive = taxWithInclusive,
                            mrp = finalMrp
                        )
                    )
                },
                enabled = ItemEntryFormLogic.canAddItemToInvoice(itemName, parsedQty, parsedRate),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Secondary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("add_item_confirm_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editingItem == null) "Add to Invoice" else "Update Item",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Barcode / Stock quick picker sheet triggered from the Scan button
    if (showStockScannerSheet) {
        QuickStockPickerBottomSheet(
            stockItems = categoryFilteredStockItems,
            isPurchase = isPurchase,
            onDismiss = { showStockScannerSheet = false },
            onPickStockItem = { picked ->
                applyStockItem(picked)
                showStockScannerSheet = false
            }
        )
    }
}

@Composable
private fun AddItemSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, SlateBorder, shape)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }
}

@Composable
private fun PrefixNumberInputBox(
    prefix: String,
    value: String,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = AddItemFieldBg,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = prefix,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateMuted
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(Secondary),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
        }
    }
}

@Composable
private fun SuffixNumberInputBox(
    suffix: String,
    value: String,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = AddItemFieldBg,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(Secondary),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
            Text(
                text = suffix,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateMuted
            )
        }
    }
}
