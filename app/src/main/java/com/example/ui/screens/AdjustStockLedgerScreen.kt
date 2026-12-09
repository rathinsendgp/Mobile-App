package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.app.DatePickerDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockItemEntity
import com.example.util.ItemDisplaySanitizer
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val LedgerSurface = PageSurface
private val LedgerFieldBg = Color.White
private val LedgerSummaryBarBg = BlueSoftBg
private val LedgerPrimaryFixed = Color(0xFFDBEAFE)
private val LedgerMintActive = ReceivableBg
private val LedgerOnMint = ReceivableText
private val LedgerTealLabel = ReceivableText
private val LedgerBadgeBg = Color(0xFFDBEAFE)
private val LedgerOutline = SlateMuted

private val AdjustmentReasonOptions = ItemDisplaySanitizer.ADJUSTMENT_REASON_OPTIONS

private val BatchPrefixOptions = listOf("BATCH-", "LOT-", "MFG-", "STK-")

@Composable
fun AdjustStockLedgerScreen(
    initialItem: StockItemEntity?,
    allItems: List<StockItemEntity>,
    onClose: () -> Unit,
    onConfirmAdjustment: (
        item: StockItemEntity,
        deltaQty: Int,
        valuationRate: Double,
        reason: String,
        batchNumber: String,
        remarks: String
    ) -> Unit,
    godownManagementEnabled: Boolean = false,
    godowns: List<com.example.data.GodownEntity> = emptyList(),
    defaultGodownId: String = "",
    onConfirmAdjustmentWithGodown: ((
        item: StockItemEntity,
        deltaQty: Int,
        valuationRate: Double,
        reason: String,
        batchNumber: String,
        remarks: String,
        godownId: String
    ) -> Unit)? = null
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val categoryOptions = remember(allItems) {
        ItemDisplaySanitizer.normalizeItemCategoryOptions(allItems.map { it.category })
    }

    val defaultItem = initialItem ?: allItems.firstOrNull()
    var selectedItem by remember(defaultItem?.id) { mutableStateOf(defaultItem) }
    var selectedCategory by remember { mutableStateOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var searchQuery by remember(defaultItem?.id) { mutableStateOf(defaultItem?.name ?: "") }
    var isAddStock by remember { mutableStateOf(true) }
    var qtyText by remember { mutableStateOf("1") }
    var rateText by remember(defaultItem?.id) {
        mutableStateOf(
            ItemDisplaySanitizer.formatValuationRateInput(
                ItemDisplaySanitizer.resolveItemValuationRate(defaultItem)
            )
        )
    }
    var selectedReason by remember { mutableStateOf(AdjustmentReasonOptions.first()) }
    var batchPrefix by remember { mutableStateOf("BATCH-") }
    var batchNumber by remember(defaultItem?.id) { mutableStateOf("") }
    var mfgDate by remember(defaultItem?.id) { mutableStateOf("") }
    var expiryDate by remember(defaultItem?.id) { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    var categoryMenuOpen by remember { mutableStateOf(false) }
    var reasonMenuOpen by remember { mutableStateOf(false) }
    var prefixMenuOpen by remember { mutableStateOf(false) }
    var showSearchDropdown by remember { mutableStateOf(false) }
    val activeGodowns = remember(godowns) { godowns.filter { it.isActive && !it.isDeleted } }
    var selectedGodownId by remember(defaultGodownId, activeGodowns) {
        val initId = defaultGodownId.takeIf { id -> activeGodowns.any { it.id == id } }
            ?: activeGodowns.firstOrNull { it.isDefault }?.id
            ?: activeGodowns.firstOrNull()?.id
            ?: ""
        mutableStateOf(initId)
    }
    var godownMenuOpen by remember { mutableStateOf(false) }

    val matchingItems = remember(allItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        allItems.filter { item ->
            val catOk = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                item.category.equals(selectedCategory, ignoreCase = true)
            val cleanSku = ItemDisplaySanitizer.sanitizeDisplaySku(item.itemCode, item.serverId).orEmpty()
            val qOk = q.isEmpty() ||
                item.name.lowercase(Locale.getDefault()).contains(q) ||
                item.hsnCode.lowercase(Locale.getDefault()).contains(q) ||
                cleanSku.lowercase(Locale.getDefault()).contains(q) ||
                item.barcode.lowercase(Locale.getDefault()).contains(q)
            catOk && qOk
        }
    }

    val activeItem = selectedItem ?: matchingItems.firstOrNull() ?: allItems.firstOrNull()
    LaunchedEffect(activeItem?.id, activeItem?.purchasePrice, activeItem?.salePrice) {
        rateText = ItemDisplaySanitizer.formatValuationRateInput(
            ItemDisplaySanitizer.resolveItemValuationRate(activeItem)
        )
    }

    val currentStockDouble = activeItem?.let {
        ItemDisplaySanitizer.resolveStockDouble(it.stockQuantity, it.quantity)
    } ?: 0.0
    val currentStockDisplay = ItemDisplaySanitizer.formatQuantityValue(currentStockDouble)
    val unit = activeItem?.unit?.ifBlank { "PCS" } ?: "PCS"
    val parsedQty = (qtyText.toIntOrNull() ?: 0).coerceAtLeast(0)
    val newStockBalanceDouble = if (isAddStock) {
        currentStockDouble + parsedQty
    } else {
        (currentStockDouble - parsedQty).coerceAtLeast(0.0)
    }
    val newStockBalanceDisplay = ItemDisplaySanitizer.formatQuantityValue(newStockBalanceDouble)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LedgerSurface)
            .imePadding()
    ) {
        // Unified Deep Navy Top Banner Header
        BuildXTopBar(
            title = "Adjust Stock Ledger",
            subtitle = "Update stock quantity, valuation & batch audit",
            onBack = onClose,
            backIcon = Icons.Rounded.Close,
            backContentDescription = "Close",
            backTestTag = "adjust_ledger_close_button"
        )

        // Scrollable Main Form Body
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Item Category Dropdown
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerFieldLabel("Item Category")
                Box {
                    LedgerSelectBox(
                        text = selectedCategory,
                        onClick = { categoryMenuOpen = true },
                        testTag = "adjust_category_dropdown"
                    )
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        containerColor = Color.White
                    ) {
                        categoryOptions.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Search by Product Name / SKU
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerFieldLabel("Search by Product Name / SKU")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LedgerFieldBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = LedgerOutline,
                            modifier = Modifier.size(17.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search by Product Name / SKU", fontSize = 12.sp, color = SlateLight)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    showSearchDropdown = true
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = OnSurface, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(Secondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adjust_product_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = "Clear search",
                                tint = LedgerOutline,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable {
                                        searchQuery = ""
                                        showSearchDropdown = true
                                    }
                            )
                        }
                    }
                }

                // Quick matching products selector when searching
                if (showSearchDropdown && matchingItems.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, LedgerSummaryBarBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            matchingItems.take(4).forEach { candidate ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedItem = candidate
                                            searchQuery = candidate.name
                                            rateText = ItemDisplaySanitizer.formatValuationRateInput(
                                                ItemDisplaySanitizer.resolveItemValuationRate(candidate)
                                            )
                                            showSearchDropdown = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = candidate.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val candQty = ItemDisplaySanitizer.formatQuantityValue(
                                        ItemDisplaySanitizer.resolveStockDouble(candidate.stockQuantity, candidate.quantity)
                                    )
                                    Text(
                                        text = "$candQty ${candidate.unit}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active Selected Product Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, BlueSoftBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeItem?.name ?: "No item selected",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            lineHeight = 20.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Current Stock:", fontSize = 12.sp, color = OnSurfaceVariant)
                            Text(
                                text = "$currentStockDisplay $unit",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LedgerPrimaryFixed
                    ) {
                        Text(
                            text = unit.uppercase(Locale.getDefault()),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Adjustment Action Toggle
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerFieldLabel("Adjustment Action")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAddStock) LedgerMintActive else Color.White,
                        border = BorderStroke(if (isAddStock) 1.5.dp else 1.dp, if (isAddStock) ReceivableBadgeBg else CardStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isAddStock = true }
                            .testTag("adjust_mode_add_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NorthEast,
                                contentDescription = null,
                                tint = if (isAddStock) LedgerOnMint else OnSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Stock (+)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAddStock) LedgerOnMint else OnSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (!isAddStock) PayableBg else Color.White,
                        border = BorderStroke(if (!isAddStock) 1.5.dp else 1.dp, if (!isAddStock) PayableBadgeBg else CardStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isAddStock = false }
                            .testTag("adjust_mode_reduce_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SouthEast,
                                contentDescription = null,
                                tint = if (!isAddStock) PayableText else OnSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reduce Stock (-)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!isAddStock) PayableText else OnSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Dual Input Row: Qty & Valuation Rate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerFieldLabel("Adjust Quantity")
                    LedgerSuffixNumberField(
                        value = qtyText,
                        suffix = unit,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        testTag = "adjust_qty_input"
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerFieldLabel("Valuation Rate (₹)")
                    LedgerSuffixNumberField(
                        value = rateText,
                        suffix = "INR",
                        keyboardType = KeyboardType.Decimal,
                        onValueChange = { raw ->
                            val filtered = raw.filter { ch -> ch.isDigit() || ch == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                rateText = filtered
                            }
                        },
                        testTag = "adjust_rate_input"
                    )
                }
            }

            // Godown Selector (strictly visible only when Godown Management is ON)
            if (godownManagementEnabled && activeGodowns.isNotEmpty()) {
                val activeGodown = activeGodowns.firstOrNull { it.id == selectedGodownId } ?: activeGodowns.first()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedgerFieldLabel("Target Godown / Warehouse")
                    Box {
                        LedgerSelectBox(
                            text = "${activeGodown.name} (${activeGodown.code})",
                            onClick = { godownMenuOpen = true },
                            testTag = "adjust_godown_dropdown"
                        )
                        DropdownMenu(
                            expanded = godownMenuOpen,
                            onDismissRequest = { godownMenuOpen = false },
                            containerColor = Color.White
                        ) {
                            activeGodowns.forEach { g ->
                                val isSelectedG = g.id == activeGodown.id
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${g.name} (${g.code})",
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelectedG) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelectedG) Secondary else OnSurface
                                        )
                                    },
                                    modifier = Modifier.background(if (isSelectedG) BlueSoftBg else Color.White),
                                    onClick = {
                                        selectedGodownId = g.id
                                        godownMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Reason for Adjustment
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerFieldLabel("Reason for Adjustment")
                Box {
                    LedgerSelectBox(
                        text = selectedReason,
                        onClick = { reasonMenuOpen = true },
                        testTag = "adjust_reason_dropdown"
                    )
                    DropdownMenu(
                        expanded = reasonMenuOpen,
                        onDismissRequest = { reasonMenuOpen = false },
                        containerColor = Color.White
                    ) {
                        AdjustmentReasonOptions.forEach { reason ->
                            val isSelectedReason = reason == selectedReason
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = reason,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelectedReason) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelectedReason) Secondary else OnSurface
                                    )
                                },
                                modifier = Modifier.background(if (isSelectedReason) BlueSoftBg else Color.White),
                                onClick = {
                                    selectedReason = reason
                                    reasonMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Batch-Level Tracking & Expiry Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Batch-Level Tracking & Expiry",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = LedgerBadgeBg
                        ) {
                            Text(
                                text = "ENTRY BATCH",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Batch Prefix & Number Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Batch Prefix & Number",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val yymm = SimpleDateFormat("yyMM", Locale.US).format(Date())
                                    val suffix = (100..999).random()
                                    batchNumber = "${batchPrefix}20$yymm-$suffix"
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("adjust_gen_batch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Gen New Batch #",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary
                            )
                        }
                    }

                    // Prefix + Batch Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(0.36f)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { prefixMenuOpen = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(batchPrefix, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnSurface)
                                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = LedgerOutline, modifier = Modifier.size(16.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = prefixMenuOpen,
                                onDismissRequest = { prefixMenuOpen = false },
                                containerColor = Color.White
                            ) {
                                BatchPrefixOptions.forEach { pref ->
                                    DropdownMenuItem(
                                        text = { Text(pref, fontSize = 12.sp) },
                                        onClick = {
                                            batchPrefix = pref
                                            if (batchNumber.isNotBlank()) {
                                                val suffix = batchNumber.substringAfter("-", batchNumber)
                                                batchNumber = "$pref$suffix"
                                            }
                                            prefixMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .weight(0.64f)
                                .height(40.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (batchNumber.isEmpty()) {
                                    Text(
                                        text = "Optional batch #",
                                        fontSize = 12.sp,
                                        color = SlateLight
                                    )
                                }
                                BasicTextField(
                                    value = batchNumber,
                                    onValueChange = { batchNumber = it },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnSurface),
                                    cursorBrush = SolidColor(Secondary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("adjust_batch_input")
                                )
                            }
                        }
                    }

                    // Mfg. Date & Expiry Date Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Mfg. Date", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = OnSurfaceVariant)
                            LedgerWhiteDateField(
                                value = mfgDate,
                                placeholder = "mm/dd/yyyy",
                                onValueChange = { mfgDate = it },
                                trailingIcon = Icons.Rounded.CalendarMonth,
                                onPickDate = {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            mfgDate = String.format(Locale.US, "%02d/%02d/%04d", month + 1, dayOfMonth, year)
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                testTag = "adjust_mfg_date_input"
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = LedgerTealLabel, modifier = Modifier.size(13.dp))
                                Text("Expiry Date", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LedgerTealLabel)
                            }
                            LedgerWhiteDateField(
                                value = expiryDate,
                                placeholder = "mm/dd/yyyy",
                                onValueChange = { expiryDate = it },
                                trailingIcon = Icons.Rounded.CalendarMonth,
                                onPickDate = {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            expiryDate = String.format(Locale.US, "%02d/%02d/%04d", month + 1, dayOfMonth, year)
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                testTag = "adjust_expiry_date_input"
                            )
                        }
                    }

                    // Quick Expiry Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Quick Expiry:", fontSize = 12.sp, color = OnSurfaceVariant)
                        listOf(
                            "+3M" to 3,
                            "+6M" to 6,
                            "+1Y" to 12,
                            "+2Y" to 24
                        ).forEach { (label, months) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cal = Calendar.getInstance()
                                        cal.add(Calendar.MONTH, months)
                                        expiryDate = SimpleDateFormat("MM/dd/yyyy", Locale.US).format(cal.time)
                                    }
                                    .testTag("adjust_quick_expiry_${label.lowercase(Locale.US)}")
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Secondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Remarks Input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerFieldLabel("Remarks (Optional)")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LedgerFieldBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (remarks.isEmpty()) {
                            Text("e.g. Verified by Store Manager", fontSize = 12.sp, color = SlateLight)
                        }
                        BasicTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = OnSurface),
                            cursorBrush = SolidColor(Secondary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Live Calculated Stock Balance Summary Bar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LedgerSummaryBarBg,
                border = BorderStroke(1.dp, BlueSoftBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "New Stock Balance:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = newStockBalanceDisplay,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.testTag("adjust_new_balance_text")
                        )
                        Text(
                            text = unit,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }
        }

        // Unified Bottom Action Buttons (Cancel | Confirm Adjustment)
        BuildXBottomBarContainer {
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardStroke),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = OnSurfaceVariant
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
                    .testTag("adjust_cancel_button")
            ) {
                Text("Cancel", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = {
                    val target = activeItem ?: return@Button
                    if (parsedQty > 0) {
                        val delta = if (isAddStock) parsedQty else -parsedQty
                        val rate = rateText.toDoubleOrNull() ?: ItemDisplaySanitizer.resolveItemValuationRate(target)
                        val combinedRemarks = buildList {
                            if (remarks.isNotBlank()) add(remarks.trim())
                            if (mfgDate.isNotBlank()) add("Mfg: ${mfgDate.trim()}")
                            if (expiryDate.isNotBlank()) add("Exp: ${expiryDate.trim()}")
                        }.joinToString(" • ")
                        if (onConfirmAdjustmentWithGodown != null) {
                            onConfirmAdjustmentWithGodown(target, delta, rate, selectedReason, batchNumber.trim(), combinedRemarks, selectedGodownId)
                        } else {
                            onConfirmAdjustment(target, delta, rate, selectedReason, batchNumber.trim(), combinedRemarks)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
                    .testTag("adjust_confirm_button")
            ) {
                Text("Confirm Adjustment", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LedgerFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = OnSurfaceVariant
    )
}

@Composable
private fun LedgerSelectBox(
    text: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LedgerFieldBg,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = LedgerOutline,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LedgerSuffixNumberField(
    value: String,
    suffix: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    keyboardType: KeyboardType = KeyboardType.Number
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LedgerFieldBg,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OnSurface),
                cursorBrush = SolidColor(Secondary),
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
            Text(
                text = suffix,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = LedgerOutline
            )
        }
    }
}

@Composable
private fun LedgerWhiteDateField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onPickDate: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = SlateLight,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnSurface),
                    cursorBrush = SolidColor(Secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onPickDate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = "Select date",
                    tint = LedgerOutline,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
