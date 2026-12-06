package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.util.ItemDisplaySanitizer
import com.example.viewmodel.StockAdjustmentRecord
import com.example.viewmodel.formatInr
import java.util.Locale

private val ItemActionBlue = Secondary
private val EmeraldBorder = Color(0xFFA7F3D0)
private val RoseBorder = Color(0xFFFECDD3)

private data class ItemMovementEntry(
    val id: String,
    val refNumber: String,
    val type: String, // "SALE", "PURCHASE", "ADJUSTMENT"
    val typeLabel: String,
    val isCancelled: Boolean = false,
    val partyOrReason: String,
    val dateAndRate: String,
    val deltaText: String,
    val isPositive: Boolean,
    val balanceLabel: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailsScreen(
    item: StockItemEntity?,
    allItems: List<StockItemEntity>,
    adjustments: List<StockAdjustmentRecord>,
    stockMovements: List<com.example.data.StockMovementEntity> = emptyList(),
    vouchers: List<VoucherEntity> = emptyList(),
    onBack: () -> Unit,
    onSelectItem: (Long) -> Unit,
    onAdjustClick: () -> Unit,
    onAddItemClick: () -> Unit,
    onEditItemClick: (asService: Boolean) -> Unit,
    onDeleteItem: (StockItemEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("ALL") }
    var editMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showItemPickerDialog by remember { mutableStateOf(false) }

    val activeItem = item ?: StockItemEntity(
        id = 0L,
        name = "No Item Selected",
        hsnCode = "",
        unit = "PCS",
        quantity = 0,
        salePrice = 0.0,
        gstRate = 0
    )

    val itemAdjustments = remember(adjustments, activeItem.id, activeItem.name) {
        adjustments.filter {
            (it.itemId != 0L && it.itemId == activeItem.id) ||
                it.itemName.equals(activeItem.name, ignoreCase = true)
        }
    }

    val itemMovements = remember(stockMovements, activeItem.id, activeItem.name) {
        stockMovements.filter {
            !it.isDeleted && (
                (it.itemId != 0L && it.itemId == activeItem.id) ||
                    it.itemName.equals(activeItem.name, ignoreCase = true)
            )
        }
    }

    val movements = remember(activeItem, itemAdjustments, itemMovements, vouchers) {
        buildItemMovements(activeItem, itemAdjustments, itemMovements, vouchers)
    }

    val salesCount = movements.count { it.type == "SALE" }
    val purchasesCount = movements.count { it.type == "PURCHASE" }
    val adjCount = movements.count { it.type == "ADJUSTMENT" }

    val filteredMovements = remember(movements, selectedFilter) {
        when (selectedFilter) {
            "SALE" -> movements.filter { it.type == "SALE" }
            "PURCHASE" -> movements.filter { it.type == "PURCHASE" }
            "ADJUSTMENT" -> movements.filter { it.type == "ADJUSTMENT" }
            else -> movements
        }
    }

    val displaySku = remember(activeItem.itemCode, activeItem.serverId) {
        ItemDisplaySanitizer.sanitizeDisplaySku(activeItem.itemCode, activeItem.serverId)
    }
    val categoryLabel = remember(activeItem.category, activeItem.isService) {
        activeItem.category.trim().ifBlank { if (activeItem.isService) "Services" else "General" }
    }
    val topBarSubtitle = remember(displaySku, activeItem.hsnCode, categoryLabel) {
        buildList {
            if (!displaySku.isNullOrBlank()) {
                add(displaySku)
            } else if (activeItem.hsnCode.isNotBlank()) {
                add("HSN ${activeItem.hsnCode}")
            }
            add(categoryLabel)
        }.joinToString(" • ")
    }
    val purchasePrice = remember(activeItem.purchasePrice) { activeItem.purchasePrice.coerceAtLeast(0.0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Unified Deep Navy Top App Bar
        BuildXTopBar(
            title = "Item Details",
            subtitle = topBarSubtitle,
            onBack = onBack,
            backTestTag = "item_details_back_button",
            trailingContent = if (allItems.size > 1) {
                {
                    BuildXTopBarPill(
                        text = "Items (${allItems.size})",
                        trailingIcon = Icons.Rounded.ExpandMore,
                        onClick = { showItemPickerDialog = true },
                        testTag = "item_details_switch_item"
                    )
                }
            } else null
        )

        // Scrollable Body
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Action Buttons Bar (Adjust | Edit v | Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Adjust Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAdjustClick)
                        .testTag("item_details_adjust_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = ItemActionBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Adjust",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ItemActionBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Edit Dropdown Button
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { editMenuExpanded = true }
                            .testTag("item_details_edit_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Edit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = SlateLight,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = editMenuExpanded,
                        onDismissRequest = { editMenuExpanded = false },
                        containerColor = Color.White
                    ) {
                        Text(
                            text = "EDIT CONFIGURATION",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateLight,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                        HorizontalDivider(color = Color(0xFFF1F5F9))
                        DropdownMenuItem(
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(BlueSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = ItemActionBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            },
                            text = {
                                Column {
                                    Text("Edit as Item (Goods)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnSurface)
                                    Text("Inventory & stock parameters", fontSize = 10.sp, color = SlateMuted)
                                }
                            },
                            onClick = {
                                editMenuExpanded = false
                                onEditItemClick(false)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFFEEF2FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DesignServices,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            },
                            text = {
                                Column {
                                    Text("Edit as Service (SAC)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnSurface)
                                    Text("Non-inventory SAC rate structure", fontSize = 10.sp, color = SlateMuted)
                                }
                            },
                            onClick = {
                                editMenuExpanded = false
                                onEditItemClick(true)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Delete Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PayableBg,
                    border = BorderStroke(1.dp, RoseBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { if (item != null) showDeleteConfirm = true }
                        .testTag("item_details_delete_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = PayableSubText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Delete",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PayableSubText
                        )
                    }
                }
            }

            // Product Summary Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeItem.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (activeItem.isActive) ReceivableBg else PayableBg,
                                border = BorderStroke(1.dp, if (activeItem.isActive) EmeraldBorder else RoseBorder)
                            ) {
                                Text(
                                    text = if (activeItem.isActive) "ACTIVE" else "INACTIVE",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeItem.isActive) ReceivableSubText else PayableSubText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder)
                            ) {
                                Text(
                                    text = if (activeItem.isService) "SERVICE (SAC)" else "PHYSICAL GOODS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = buildAnnotatedString {
                                append("SKU: ")
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = if (displaySku != null) OnSurface else SlateLight
                                    )
                                ) {
                                    append(displaySku ?: "—")
                                }
                                append("  •  Category: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append(categoryLabel) }
                                append("\nHSN: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                    append(activeItem.hsnCode.ifBlank { "—" })
                                }
                                append("  •  Unit: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                    append(activeItem.unit.ifBlank { "PCS" })
                                }
                            },
                            fontSize = 14.sp,
                            color = SlateMuted,
                            lineHeight = 20.sp
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = CardStroke.copy(alpha = 0.7f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    append("Sale Price: ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Secondary)) {
                                        append(formatInr(activeItem.salePrice))
                                    }
                                },
                                fontSize = 14.sp,
                                color = SlateMuted
                            )
                            Text(
                                text = buildAnnotatedString {
                                    append("Purchase: ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                        append(formatInr(purchasePrice))
                                    }
                                },
                                fontSize = 14.sp,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }

            // 4-Column Horizontal Micro Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val inHandDouble = ItemDisplaySanitizer.resolveStockDouble(activeItem.stockQuantity, activeItem.quantity)
                val minAlertDouble = activeItem.minStockAlert.coerceAtLeast(0.0)
                val inHandColor = when {
                    inHandDouble <= 0.0 -> PayableSubText
                    minAlertDouble > 0.0 && inHandDouble <= minAlertDouble -> AmberText
                    else -> ReceivableText
                }
                MicroMetricCard(
                    label = "IN-HAND",
                    value = ItemDisplaySanitizer.formatQuantityValue(inHandDouble),
                    unit = activeItem.unit.ifBlank { "PCS" },
                    valueColor = inHandColor,
                    modifier = Modifier.weight(1f)
                )
                MicroMetricCard(
                    label = "RESERVED",
                    value = "0",
                    unit = null,
                    valueColor = OnSurface,
                    modifier = Modifier.weight(1f)
                )
                MicroMetricCard(
                    label = "ON-ORDER",
                    value = "0",
                    unit = null,
                    valueColor = ItemActionBlue,
                    modifier = Modifier.weight(1f)
                )
                MicroMetricCard(
                    label = "MIN ALERT",
                    value = ItemDisplaySanitizer.formatQuantityValue(minAlertDouble),
                    unit = null,
                    valueColor = OnSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            // Item Transactions History Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Header + Filter Tabs
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ITEM TRANSACTIONS HISTORY (${movements.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                )
                                Text(
                                    text = "Audit ledger of Sales, Purchases & Adjustments",
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder)
                            ) {
                                Text(
                                    text = "Batch Ledger",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ItemActionBlue,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            LedgerFilterChip("All (${movements.size})", selectedFilter == "ALL") { selectedFilter = "ALL" }
                            LedgerFilterChip("Sales ($salesCount)", selectedFilter == "SALE") { selectedFilter = "SALE" }
                            LedgerFilterChip("Purchases ($purchasesCount)", selectedFilter == "PURCHASE") { selectedFilter = "PURCHASE" }
                            LedgerFilterChip("Adjustments ($adjCount)", selectedFilter == "ADJUSTMENT") { selectedFilter = "ADJUSTMENT" }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Tactile Movement Cards
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredMovements.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No movements recorded for this filter yet.",
                                    fontSize = 12.sp,
                                    color = SlateMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            filteredMovements.forEach { entry ->
                                ItemMovementCard(entry = entry)
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                append("Showing ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                    append("${filteredMovements.size}")
                                }
                                append(" recorded stock movements")
                            },
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                        Text(
                            text = "Updated just now",
                            fontSize = 10.sp,
                            color = SlateLight
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Unified Bottom Action Dock (+ Add Item)
        BuildXBottomBarContainer {
            Button(
                onClick = onAddItemClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("item_details_add_item_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Item", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Switch Item Picker Dialog
    if (showItemPickerDialog) {
        AlertDialog(
            onDismissRequest = { showItemPickerDialog = false },
            title = { Text("Select Stock Item", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allItems.forEach { stockItem ->
                        val isCurrent = stockItem.id == activeItem.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCurrent) BlueSoftBg else Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, if (isCurrent) BlueSoftBorder else SlateBorder.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelectItem(stockItem.id)
                                    showItemPickerDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stockItem.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) Primary else OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "HSN ${stockItem.hsnCode} • ${formatInr(stockItem.salePrice)}",
                                        fontSize = 10.sp,
                                        color = SlateMuted
                                    )
                                }
                                Text(
                                    text = "${stockItem.quantity} ${stockItem.unit}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (stockItem.quantity <= 0) PayableSubText else ReceivableText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showItemPickerDialog = false }) { Text("Close") }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirm && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Item?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove \"${item.name}\" from inventory? This cannot be undone.", fontSize = 14.sp, color = SlateMuted)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteItem(item)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PayableSubText)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MicroMetricCard(
    label: String,
    value: String,
    unit: String?,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = SlateMuted,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = valueColor)) {
                        append(value)
                    }
                    if (!unit.isNullOrBlank()) {
                        append(" ")
                        withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = SlateMuted)) {
                            append(unit)
                        }
                    }
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LedgerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Primary else Color.White,
        border = if (selected) null else BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) Color.White else OnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ItemMovementCard(entry: ItemMovementEntry) {
    val (badgeBg, badgeText, badgeBorder) = when {
        entry.isCancelled -> Triple(PayableBg, PayableSubText, RoseBorder)
        entry.type == "SALE" -> Triple(BlueSoftBg, Secondary, BlueSoftBorder)
        entry.type == "PURCHASE" -> Triple(ReceivableBg, ReceivableSubText, EmeraldBorder)
        else -> Triple(AmberBadgeBg, AmberText, AmberBorder)
    }
    val deltaColor = if (entry.isPositive) ReceivableSubText else PayableSubText

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.refNumber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeBorder)
                    ) {
                        Text(
                            text = entry.typeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeText,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = entry.partyOrReason,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.dateAndRate,
                    fontSize = 12.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.deltaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = entry.balanceLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun EditStockItemDialog(
    item: StockItemEntity,
    isServiceMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Int) -> Unit
) {
    var name by remember(item.id) { mutableStateOf(item.name) }
    var hsn by remember(item.id) { mutableStateOf(item.hsnCode) }
    var unit by remember(item.id) { mutableStateOf(if (isServiceMode) "SRV" else item.unit) }
    var priceText by remember(item.id) { mutableStateOf(String.format(Locale.US, "%.2f", item.salePrice)) }
    var gstText by remember(item.id) { mutableStateOf(item.gstRate.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isServiceMode) "Edit as Service (SAC)" else "Edit Item (Goods)",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hsn,
                        onValueChange = { hsn = it },
                        label = { Text(if (isServiceMode) "SAC Code" else "HSN Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.uppercase(Locale.getDefault()) },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Sale Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull() ?: item.salePrice
                    val gst = gstText.toIntOrNull() ?: item.gstRate
                    onSave(name, hsn, unit, price, gst)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Secondary)
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun buildItemMovements(
    item: StockItemEntity,
    adjustments: List<StockAdjustmentRecord>,
    stockMovements: List<com.example.data.StockMovementEntity> = emptyList(),
    vouchers: List<VoucherEntity> = emptyList()
): List<ItemMovementEntry> {
    val unit = item.unit.ifBlank { "PCS" }
    val defaultRate = formatInr(ItemDisplaySanitizer.resolveItemValuationRate(item))

    val voucherByServerId = vouchers.mapNotNull { v ->
        v.serverId?.trim()?.takeIf { it.isNotEmpty() }?.let { it to v }
    }.toMap()
    val voucherById = vouchers.associateBy { it.id }
    val voucherByNumber = vouchers.mapNotNull { v ->
        v.voucherNumber.trim().takeIf { it.isNotEmpty() }?.let { it to v }
    }.toMap()

    val ledgerEntries = stockMovements.map { mv ->
        val src = mv.sourceDocumentType.uppercase(Locale.getDefault())
        val isCancelled = src.contains("CANCEL") || src.contains("REVERSAL") || mv.remarks.contains("Reversed", ignoreCase = true)
        val isIn = mv.movementType.equals("IN", ignoreCase = true) ||
            mv.movementType.contains("IN", ignoreCase = true)
        val catType = when {
            src.contains("SALE") || src.contains("CREDIT_NOTE") || mv.remarks.contains("SALE", ignoreCase = true) -> "SALE"
            src.contains("PURCHASE") || src.contains("DEBIT_NOTE") || mv.remarks.contains("PURCHASE", ignoreCase = true) -> "PURCHASE"
            else -> "ADJUSTMENT"
        }
        val catLabel = when {
            isCancelled -> "Cancelled"
            src.contains("CREDIT_NOTE") || src.contains("SALE_RETURN") -> "Sale Return"
            src.contains("DEBIT_NOTE") || src.contains("PURCHASE_RETURN") -> "Purchase Return"
            catType == "SALE" -> "Sale"
            catType == "PURCHASE" -> "Purchase"
            else -> "Adjustment"
        }

        val rawDocRef = mv.sourceDocNumber.trim()
        val matchedVoucher = voucherByServerId[rawDocRef]
            ?: voucherByNumber[rawDocRef]
            ?: mv.sourceDocumentId.takeIf { it > 0L }?.let { voucherById[it] }

        val cleanRefNumber = ItemDisplaySanitizer.formatMovementRefNumber(
            rawRef = rawDocRef,
            matchedVoucherNo = matchedVoucher?.voucherNumber,
            sourceDocType = mv.sourceDocumentType,
            fallbackId = mv.id
        )

        val formattedDocType = ItemDisplaySanitizer.formatMovementDocTypeLabel(mv.sourceDocumentType)
        val formattedRemarks = ItemDisplaySanitizer.formatMovementDocTypeLabel(mv.remarks)
        val partyName = matchedVoucher?.partyName?.trim().orEmpty()
        val subtitleText = when {
            partyName.isNotEmpty() && isCancelled -> "$partyName • $formattedDocType"
            partyName.isNotEmpty() -> partyName
            mv.remarks.isNotBlank() -> formattedRemarks
            else -> formattedDocType
        }

        val qtyStr = ItemDisplaySanitizer.formatQuantityValue(mv.quantity)
        val balStr = ItemDisplaySanitizer.formatQuantityValue(mv.balanceAfter)
        val rateText = if (mv.unitRate > 0.0) formatInr(mv.unitRate) else defaultRate
        ItemMovementEntry(
            id = "mov_${mv.id}",
            refNumber = cleanRefNumber,
            type = catType,
            typeLabel = catLabel,
            isCancelled = isCancelled,
            partyOrReason = subtitleText,
            dateAndRate = "${mv.isoDate.ifBlank { "Recent" }} • $rateText/unit",
            deltaText = if (isIn) "+$qtyStr $unit" else "-$qtyStr $unit",
            isPositive = isIn,
            balanceLabel = "Bal: $balStr $unit"
        )
    }

    val seenDocs = ledgerEntries.map { it.refNumber.lowercase(Locale.ROOT) }.toSet()
    val adjEntries = adjustments
        .filter { rec ->
            val cleanVoucher = rec.voucherNumber.trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            val cleanBatch = rec.batchNumber.trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            val refNo = cleanBatch.ifBlank { cleanVoucher.ifBlank { "#ADJ-${rec.id % 10000}" } }
            refNo.lowercase(Locale.ROOT) !in seenDocs && "adj_${rec.id}".lowercase(Locale.ROOT) !in seenDocs
        }
        .map { rec ->
            val cleanVoucher = rec.voucherNumber.trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            val cleanBatch = rec.batchNumber.trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            val refNo = cleanBatch.ifBlank { cleanVoucher.ifBlank { "#ADJ-${rec.id % 10000}" } }
            val cleanReason = rec.reason.trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
                .ifBlank { "Stock Adjustment" }
            val isPos = rec.deltaQty >= 0
            val sign = if (isPos) "+${rec.deltaQty} $unit" else "${rec.deltaQty} $unit"
            val rateText = if (rec.valuationRate > 0.0) formatInr(rec.valuationRate) else defaultRate
            ItemMovementEntry(
                id = "adj_${rec.id}",
                refNumber = refNo,
                type = "ADJUSTMENT",
                typeLabel = "Adjustment",
                isCancelled = false,
                partyOrReason = cleanReason,
                dateAndRate = "${rec.dateLabel} • $rateText/unit",
                deltaText = sign,
                isPositive = isPos,
                balanceLabel = "Bal: ${rec.resultingQty} $unit"
            )
        }

    return ledgerEntries + adjEntries
}
