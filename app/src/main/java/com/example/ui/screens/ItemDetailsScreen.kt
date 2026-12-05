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
        name = "Plum 10% Rice Water Serum 30ml @100",
        hsnCode = "33049930",
        unit = "PCS",
        quantity = 0,
        salePrice = 100.0,
        gstRate = 18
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

    val movements = remember(activeItem, itemAdjustments, itemMovements) {
        buildItemMovements(activeItem, itemAdjustments, itemMovements)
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

    val skuCode = remember(activeItem.id, activeItem.itemCode, activeItem.name) {
        activeItem.itemCode.ifBlank { deriveSku(activeItem) }
    }
    val categoryLabel = remember(activeItem.category, activeItem.isService, activeItem.name) {
        activeItem.category.ifBlank { if (activeItem.isService) "Services" else "General" }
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
            subtitle = "$skuCode • $categoryLabel",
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
                                color = ReceivableBg,
                                border = BorderStroke(1.dp, EmeraldBorder)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableSubText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder)
                            ) {
                                Text(
                                    text = "PHYSICAL GOODS",
                                    fontSize = 11.sp,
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
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append(skuCode) }
                                append("  •  Category: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append(categoryLabel) }
                                append("\nHSN: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append(activeItem.hsnCode) }
                                append("  •  Unit: ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append(activeItem.unit) }
                            },
                            fontSize = 13.sp,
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
                                fontSize = 13.sp,
                                color = SlateMuted
                            )
                            Text(
                                text = buildAnnotatedString {
                                    append("Purchase: ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                        append(formatInr(purchasePrice))
                                    }
                                },
                                fontSize = 13.sp,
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
                val inHandColor = when {
                    activeItem.quantity <= 0 -> PayableSubText
                    activeItem.quantity <= 10 -> AmberText
                    else -> ReceivableText
                }
                MicroMetricCard(
                    label = "IN-HAND",
                    value = activeItem.quantity.toString(),
                    unit = activeItem.unit,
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
                    value = "50",
                    unit = activeItem.unit,
                    valueColor = ItemActionBlue,
                    modifier = Modifier.weight(1f)
                )
                MicroMetricCard(
                    label = "MIN ALERT",
                    value = "10",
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
                                    letterSpacing = 0.3.sp
                                )
                                Text(
                                    text = "Audit ledger of Sales, Purchases & Adjustments",
                                    fontSize = 11.sp,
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
                            fontSize = 11.sp,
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
                                    fontSize = 11.sp,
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
                Text("Remove \"${item.name}\" from inventory? This cannot be undone.", fontSize = 13.sp, color = SlateMuted)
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
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = valueColor)) {
                        append(value)
                    }
                    if (!unit.isNullOrBlank()) {
                        append(" ")
                        withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SlateMuted)) {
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
    val (badgeBg, badgeText, badgeBorder) = when (entry.type) {
        "SALE" -> Triple(BlueSoftBg, Secondary, BlueSoftBorder)
        "PURCHASE" -> Triple(ReceivableBg, ReceivableSubText, EmeraldBorder)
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
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = entry.refNumber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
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
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.partyOrReason,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.dateAndRate,
                    fontSize = 12.sp,
                    color = SlateMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.deltaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.balanceLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateMuted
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

private fun deriveSku(item: StockItemEntity): String {
    return item.itemCode.trim().ifBlank { "BX-IT-${(100 + item.id).toString().padStart(3, '0')}" }
}

private fun deriveCategory(name: String, itemCategory: String = ""): String {
    return itemCategory.trim().ifBlank { "GENERAL STOCK" }
}

private fun buildItemMovements(
    item: StockItemEntity,
    adjustments: List<StockAdjustmentRecord>,
    stockMovements: List<com.example.data.StockMovementEntity> = emptyList()
): List<ItemMovementEntry> {
    val unit = item.unit.ifBlank { "PCS" }
    val saleRate = formatInr(item.salePrice)

    val ledgerEntries = stockMovements.map { mv ->
        val src = mv.sourceDocumentType.uppercase(Locale.getDefault())
        val isIn = mv.movementType.equals("IN", ignoreCase = true) ||
            mv.movementType.contains("IN", ignoreCase = true)
        val catType = when {
            src.contains("SALE") || src.contains("CREDIT_NOTE") -> "SALE"
            src.contains("PURCHASE") || src.contains("DEBIT_NOTE") -> "PURCHASE"
            else -> "ADJUSTMENT"
        }
        val catLabel = when {
            src.contains("CREDIT_NOTE") || src.contains("SALE_RETURN") -> "Sale Return"
            src.contains("DEBIT_NOTE") || src.contains("PURCHASE_RETURN") -> "Purchase Return"
            catType == "SALE" -> "Sale"
            catType == "PURCHASE" -> "Purchase"
            else -> "Adjustment"
        }
        val qtyStr = if (mv.quantity % 1.0 == 0.0) mv.quantity.toInt().toString() else String.format(Locale.US, "%.2f", mv.quantity)
        val balStr = if (mv.balanceAfter % 1.0 == 0.0) mv.balanceAfter.toInt().toString() else String.format(Locale.US, "%.2f", mv.balanceAfter)
        val rateText = if (mv.unitRate > 0.0) formatInr(mv.unitRate) else saleRate
        ItemMovementEntry(
            id = "mov_${mv.id}",
            refNumber = mv.sourceDocNumber.ifBlank { "#MOV-${mv.id}" },
            type = catType,
            typeLabel = catLabel,
            partyOrReason = mv.remarks.ifBlank { "$catLabel (${mv.sourceDocNumber})" },
            dateAndRate = "${mv.isoDate.ifBlank { "Recent" }} • $rateText/unit",
            deltaText = if (isIn) "+$qtyStr $unit" else "-$qtyStr $unit",
            isPositive = isIn,
            balanceLabel = "Bal: $balStr $unit"
        )
    }

    val seenDocs = ledgerEntries.map { it.refNumber }.toSet()
    val adjEntries = adjustments
        .filter { rec ->
            val refNo = rec.batchNumber.ifBlank { "#ADJ-${rec.id % 10000}" }
            refNo !in seenDocs
        }
        .map { rec ->
            val isPos = rec.deltaQty >= 0
            val sign = if (isPos) "+${rec.deltaQty} $unit" else "${rec.deltaQty} $unit"
            val rateText = if (rec.valuationRate > 0.0) formatInr(rec.valuationRate) else saleRate
            val refNo = rec.batchNumber.ifBlank { "#ADJ-${rec.id % 10000}" }
            ItemMovementEntry(
                id = "adj_${rec.id}",
                refNumber = refNo,
                type = "ADJUSTMENT",
                typeLabel = "Adjustment",
                partyOrReason = rec.reason,
                dateAndRate = "${rec.dateLabel} • $rateText/unit",
                deltaText = sign,
                isPositive = isPos,
                balanceLabel = "Bal: ${rec.resultingQty} $unit"
            )
        }

    return ledgerEntries + adjEntries
}
