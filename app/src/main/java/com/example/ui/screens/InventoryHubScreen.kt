package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StockItemEntity
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.IndigoTileBg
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
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.SerialImeiRecord
import com.example.viewmodel.StockAdjustmentRecord
import com.example.viewmodel.StockSection
import com.example.viewmodel.formatInr
import java.util.Locale

private const val LOW_STOCK_THRESHOLD = 50

@Composable
fun InventoryHubScreen(
    selectedSection: StockSection,
    items: List<StockItemEntity>,
    adjustments: List<StockAdjustmentRecord>,
    serialRecords: List<SerialImeiRecord>,
    onSelectSection: (StockSection) -> Unit,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onOpenItemDetails: (Long) -> Unit,
    onOpenAdjustStockLedger: (Long?) -> Unit,
    onAdjustStock: (item: StockItemEntity, deltaQty: Int, reason: String) -> Unit,
    onAddSerialRecord: (itemName: String, serialNumber: String, batchOrModel: String, status: String, partyOrLocation: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember(selectedSection) { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var adjustmentFilter by remember { mutableStateOf("ALL") }
    var serialFilter by remember { mutableStateOf("ALL") }
    var showAdjustDialogFor by remember { mutableStateOf<StockItemEntity?>(null) }
    var showGeneralAdjustDialog by remember { mutableStateOf(false) }
    var showAddSerialDialog by remember { mutableStateOf(false) }

    val subtitle = when (selectedSection) {
        StockSection.ITEM_AND_STOCK -> "${items.size} Active SKUs • HSN & Units"
        StockSection.ITEM_STATUS -> "Activate / Deactivate Items for Billing"
        StockSection.STOCK_ADJUSTMENT -> "${adjustments.size} Recorded Stock Logs"
        StockSection.SERIAL_IMEI -> "${serialRecords.size} Tracked Serials & IMEIs"
    }

    val actionLabel = when (selectedSection) {
        StockSection.ITEM_AND_STOCK, StockSection.ITEM_STATUS -> "Add Item"
        StockSection.STOCK_ADJUSTMENT -> "Adjust"
        StockSection.SERIAL_IMEI -> "Add Serial"
    }

    val onTopAction: () -> Unit = when (selectedSection) {
        StockSection.ITEM_AND_STOCK, StockSection.ITEM_STATUS -> onAddClick
        StockSection.STOCK_ADJUSTMENT -> {
            {
                if (items.isNotEmpty()) {
                    onOpenAdjustStockLedger(null)
                } else {
                    onAddClick()
                }
            }
        }
        StockSection.SERIAL_IMEI -> { { showAddSerialDialog = true } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        InventoryTopBar(
            title = selectedSection.title,
            subtitle = subtitle,
            actionLabel = actionLabel,
            onActionClick = onTopAction,
            onBack = onBack
        )

        InventorySectionTabs(
            selectedSection = selectedSection,
            onSelectSection = onSelectSection
        )

        val listState = rememberLazyListState()
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedSection) {
                StockSection.ITEM_AND_STOCK -> {
                    val totalValue = items.sumOf { it.quantity * it.salePrice }
                    val totalUnits = items.sumOf { it.quantity }
                    val filteredItems = items.filter { item ->
                        val q = searchQuery.trim().lowercase(Locale.getDefault())
                        q.isEmpty() ||
                            item.name.lowercase(Locale.getDefault()).contains(q) ||
                            item.hsnCode.lowercase(Locale.getDefault()).contains(q)
                    }

                    item(key = "stock_summary_card") {
                        StockSummaryBanner(
                            totalValue = totalValue,
                            skuCount = items.size,
                            totalUnits = totalUnits
                        )
                    }
                    item(key = "stock_search_bar") {
                        InventorySearchBar(
                            query = searchQuery,
                            placeholder = "Search item name or HSN code...",
                            onQueryChange = { searchQuery = it }
                        )
                    }
                    if (filteredItems.isEmpty()) {
                        item(key = "stock_empty") {
                            InventoryEmptyState(
                                title = "No matching items",
                                subtitle = "Try a different search or tap Add Item to create a SKU."
                            )
                        }
                    } else {
                        items(filteredItems, key = { "stock_${it.id}" }) { item ->
                            ItemAndStockCard(
                                item = item,
                                onCardClick = { onOpenItemDetails(item.id) },
                                onQuickAdjust = { onOpenAdjustStockLedger(item.id) }
                            )
                        }
                    }
                }

                StockSection.ITEM_STATUS -> {
                    val inStockCount = items.count { it.quantity > LOW_STOCK_THRESHOLD }
                    val lowStockCount = items.count { it.quantity in 1..LOW_STOCK_THRESHOLD }
                    val outOfStockCount = items.count { it.quantity <= 0 }

                    val filtered = items.filter { item ->
                        val matchesStatus = when (statusFilter) {
                            "IN_STOCK" -> item.quantity > LOW_STOCK_THRESHOLD
                            "LOW" -> item.quantity in 1..LOW_STOCK_THRESHOLD
                            "OUT" -> item.quantity <= 0
                            else -> true
                        }
                        val q = searchQuery.trim().lowercase(Locale.getDefault())
                        val matchesQuery = q.isEmpty() ||
                            item.name.lowercase(Locale.getDefault()).contains(q) ||
                            item.hsnCode.lowercase(Locale.getDefault()).contains(q)
                        matchesStatus && matchesQuery
                    }

                    item(key = "status_kpi_row") {
                        ItemStatusKpiRow(
                            inStockCount = inStockCount,
                            lowStockCount = lowStockCount,
                            outOfStockCount = outOfStockCount
                        )
                    }
                    item(key = "status_filter_chips") {
                        InventoryFilterChipRow(
                            options = listOf(
                                "ALL" to "All (${items.size})",
                                "IN_STOCK" to "In Stock ($inStockCount)",
                                "LOW" to "Low Stock ($lowStockCount)",
                                "OUT" to "Out of Stock ($outOfStockCount)"
                            ),
                            selectedKey = statusFilter,
                            onSelect = { statusFilter = it }
                        )
                    }
                    item(key = "status_search_bar") {
                        InventorySearchBar(
                            query = searchQuery,
                            placeholder = "Filter items by name or HSN...",
                            onQueryChange = { searchQuery = it }
                        )
                    }
                    if (filtered.isEmpty()) {
                        item(key = "status_empty") {
                            InventoryEmptyState(
                                title = "No items in this status",
                                subtitle = "Switch filter above to view other inventory levels."
                            )
                        }
                    } else {
                        items(filtered, key = { "status_${it.id}" }) { item ->
                            ItemStatusCard(
                                item = item,
                                onAdjustClick = { onOpenItemDetails(item.id) }
                            )
                        }
                    }
                }

                StockSection.STOCK_ADJUSTMENT -> {
                    val totalAdded = adjustments.filter { it.deltaQty > 0 }.sumOf { it.deltaQty }
                    val totalReduced = adjustments.filter { it.deltaQty < 0 }.sumOf { -it.deltaQty }

                    val filteredAdjustments = adjustments.filter { rec ->
                        when (adjustmentFilter) {
                            "IN" -> rec.deltaQty > 0
                            "OUT" -> rec.deltaQty < 0
                            else -> true
                        }
                    }

                    item(key = "adj_summary") {
                        AdjustmentSummaryCard(
                            totalLogs = adjustments.size,
                            totalAdded = totalAdded,
                            totalReduced = totalReduced
                        )
                    }
                    item(key = "adj_filters") {
                        InventoryFilterChipRow(
                            options = listOf(
                                "ALL" to "All Logs",
                                "IN" to "Stock In (+)",
                                "OUT" to "Stock Out (-)"
                            ),
                            selectedKey = adjustmentFilter,
                            onSelect = { adjustmentFilter = it }
                        )
                    }
                    if (filteredAdjustments.isEmpty()) {
                        item(key = "adj_empty") {
                            InventoryEmptyState(
                                title = "No stock adjustments found",
                                subtitle = "Tap Adjust in the top right to log stock-in or stock-out."
                            )
                        }
                    } else {
                        items(filteredAdjustments, key = { "adj_${it.id}" }) { rec ->
                            StockAdjustmentCard(record = rec)
                        }
                    }
                }

                StockSection.SERIAL_IMEI -> {
                    val availableCount = serialRecords.count { it.status == "AVAILABLE" }
                    val soldCount = serialRecords.count { it.status == "SOLD" }

                    val filteredSerials = serialRecords.filter { rec ->
                        val matchesStatus = when (serialFilter) {
                            "AVAILABLE" -> rec.status == "AVAILABLE"
                            "SOLD" -> rec.status == "SOLD"
                            else -> true
                        }
                        val q = searchQuery.trim().lowercase(Locale.getDefault())
                        val matchesQuery = q.isEmpty() ||
                            rec.serialNumber.lowercase(Locale.getDefault()).contains(q) ||
                            rec.itemName.lowercase(Locale.getDefault()).contains(q) ||
                            rec.partyOrLocation.lowercase(Locale.getDefault()).contains(q)
                        matchesStatus && matchesQuery
                    }

                    item(key = "serial_summary") {
                        SerialSummaryCard(
                            total = serialRecords.size,
                            available = availableCount,
                            sold = soldCount
                        )
                    }
                    item(key = "serial_search") {
                        InventorySearchBar(
                            query = searchQuery,
                            placeholder = "Search Serial / IMEI, item, or party...",
                            onQueryChange = { searchQuery = it }
                        )
                    }
                    item(key = "serial_filters") {
                        InventoryFilterChipRow(
                            options = listOf(
                                "ALL" to "All (${serialRecords.size})",
                                "AVAILABLE" to "Available ($availableCount)",
                                "SOLD" to "Sold ($soldCount)"
                            ),
                            selectedKey = serialFilter,
                            onSelect = { serialFilter = it }
                        )
                    }
                    if (filteredSerials.isEmpty()) {
                        item(key = "serial_empty") {
                            InventoryEmptyState(
                                title = "No Serial / IMEI entries",
                                subtitle = "Tap Add Serial to register a new unit serial or IMEI number."
                            )
                        }
                    } else {
                        items(filteredSerials, key = { "sn_${it.id}" }) { record ->
                            SerialImeiCard(record = record)
                        }
                    }
                }
            }
        }
    }

    val targetForAdjust = showAdjustDialogFor ?: if (showGeneralAdjustDialog) items.firstOrNull() else null
    if (targetForAdjust != null) {
        StockAdjustmentDialog(
            allItems = items,
            initialItem = targetForAdjust,
            onDismiss = {
                showAdjustDialogFor = null
                showGeneralAdjustDialog = false
            },
            onConfirm = { chosenItem, delta, reason ->
                onAdjustStock(chosenItem, delta, reason)
                showAdjustDialogFor = null
                showGeneralAdjustDialog = false
            }
        )
    }

    if (showAddSerialDialog) {
        AddSerialImeiDialog(
            stockItems = items,
            onDismiss = { showAddSerialDialog = false },
            onSave = { itemName, serial, batch, status, location ->
                onAddSerialRecord(itemName, serial, batch, status, location)
                showAddSerialDialog = false
            }
        )
    }
}

@Composable
private fun InventoryTopBar(
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    onBack: () -> Unit
) {
    BuildXTopBar(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        backTestTag = "inventory_back_button",
        trailingContent = {
            BuildXTopBarPill(
                text = actionLabel,
                icon = Icons.Rounded.Add,
                filled = true,
                onClick = onActionClick,
                testTag = "inventory_primary_action_button"
            )
        }
    )
}

@Composable
private fun InventorySectionTabs(
    selectedSection: StockSection,
    onSelectSection: (StockSection) -> Unit
) {
    Surface(
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockSection.entries.forEach { section ->
                    val selected = section == selectedSection
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) Primary else BlueSoftBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) Primary else BlueSoftBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectSection(section) }
                            .testTag("stock_tab_${section.name.lowercase(Locale.US)}")
                    ) {
                        Text(
                            text = section.shortLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else Primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun InventorySearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, fontSize = 14.sp, color = SlateLight) },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = SlateMuted, modifier = Modifier.size(16.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = Secondary,
            unfocusedBorderColor = CardStroke
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_search_input")
    )
}

@Composable
private fun InventoryFilterChipRow(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label) ->
            val active = key == selectedKey
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) Secondary else Color.White,
                border = BorderStroke(1.dp, if (active) Secondary else CardStroke),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(key) }
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) Color.White else OnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun StockSummaryBanner(
    totalValue: Double,
    skuCount: Int,
    totalUnits: Int
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = IndigoTileBg,
        border = BorderStroke(1.dp, BlueSoftBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("TOTAL INVENTORY VALUE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Primary)
                Text(formatInr(totalValue), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Primary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$skuCount SKUs • $totalUnits Total Units",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Secondary
                )
            }
            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = Primary, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun ItemAndStockCard(
    item: StockItemEntity,
    onCardClick: () -> Unit,
    onQuickAdjust: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Text(
                        text = "HSN: ${item.hsnCode} • GST ${item.gstRate}%",
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatInr(item.salePrice), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                    Text(
                        text = "Per ${item.unit}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFF1F5F9))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val qtyColor = when {
                    item.quantity <= 0 -> PayableText
                    item.quantity <= LOW_STOCK_THRESHOLD -> AmberText
                    else -> ReceivableText
                }
                Text(
                    text = "Stock: ${item.quantity} ${item.unit} • Val ${formatInr(item.quantity * item.salePrice, includeDecimals = false)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = qtyColor
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onQuickAdjust)
                        .testTag("adjust_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = Secondary, modifier = Modifier.size(13.dp))
                        Text("Adjust", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemStatusKpiRow(
    inStockCount: Int,
    lowStockCount: Int,
    outOfStockCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusKpiTile(
            label = "In Stock",
            value = inStockCount.toString(),
            bgColor = ReceivableBg,
            textColor = ReceivableText,
            modifier = Modifier.weight(1f)
        )
        StatusKpiTile(
            label = "Low Stock",
            value = lowStockCount.toString(),
            bgColor = AmberSoftBg,
            textColor = AmberText,
            modifier = Modifier.weight(1f)
        )
        StatusKpiTile(
            label = "Out of Stock",
            value = outOfStockCount.toString(),
            bgColor = PayableBg,
            textColor = PayableText,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatusKpiTile(
    label: String,
    value: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
        }
    }
}

@Composable
private fun ItemStatusCard(
    item: StockItemEntity,
    onAdjustClick: () -> Unit
) {
    val (statusLabel, badgeBg, badgeText, icon) = when {
        item.quantity <= 0 -> Quadruple("OUT OF STOCK", PayableBadgeBg, PayableText, Icons.Rounded.ErrorOutline)
        item.quantity <= LOW_STOCK_THRESHOLD -> Quadruple("LOW STOCK", AmberBadgeBg, AmberText, Icons.Rounded.WarningAmber)
        else -> Quadruple("IN STOCK", ReceivableBadgeBg, ReceivableText, Icons.Rounded.CheckCircle)
    }
    val progress = (item.quantity.toFloat() / 200f).coerceIn(0.03f, 1f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAdjustClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Text("HSN ${item.hsnCode} • Rate ${formatInr(item.salePrice)}", fontSize = 12.sp, color = SlateMuted)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = badgeText, modifier = Modifier.size(13.dp))
                        Text(statusLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeText)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = badgeText,
                trackColor = Color(0xFFF1F5F9),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Available: ${item.quantity} ${item.unit}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurfaceVariant
                )
                Text(
                    text = "Stock Val: ${formatInr(item.quantity * item.salePrice, includeDecimals = false)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }
        }
    }
}

@Composable
private fun AdjustmentSummaryCard(
    totalLogs: Int,
    totalAdded: Int,
    totalReduced: Int
) {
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
            Column {
                Text("TOTAL LOGS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SlateMuted)
                Text("$totalLogs Entries", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Primary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("STOCK IN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ReceivableText)
                Text("+$totalAdded", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ReceivableText)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("STOCK OUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PayableText)
                Text("-$totalReduced", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PayableText)
            }
        }
    }
}

@Composable
private fun StockAdjustmentCard(record: StockAdjustmentRecord) {
    val isAddition = record.deltaQty >= 0
    val badgeBg = if (isAddition) ReceivableBg else PayableBg
    val badgeText = if (isAddition) ReceivableText else PayableText
    val qtyLabel = if (isAddition) "+${record.deltaQty} ${record.unit}" else "${record.deltaQty} ${record.unit}"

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = badgeText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.itemName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Text(record.reason, fontSize = 12.sp, color = OnSurfaceVariant)
                    Text(
                        text = "${record.dateLabel} • Closing: ${record.resultingQty} ${record.unit}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }
            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                Text(
                    text = qtyLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SerialSummaryCard(
    total: Int,
    available: Int,
    sold: Int
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AmberSoftBg,
        border = BorderStroke(1.dp, AmberBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("SERIAL / IMEI REGISTER", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AmberText)
                Text("$total Tracked Units", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                Text("$available Available • $sold Sold", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AmberText)
            }
            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = AmberIcon, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun SerialImeiCard(record: SerialImeiRecord) {
    val isAvailable = record.status == "AVAILABLE"
    val statusBg = if (isAvailable) ReceivableBg else BlueSoftBg
    val statusText = if (isAvailable) ReceivableText else Secondary

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.serialNumber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Primary
                )
                Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                    Text(
                        text = record.status,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(record.itemName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnSurface)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Batch: ${record.batchOrModel}", fontSize = 12.sp, color = SlateMuted)
                Text(record.dateLabel, fontSize = 12.sp, color = SlateMuted)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isAvailable) "Location: ${record.partyOrLocation}" else "Assigned: ${record.partyOrLocation}",
                fontSize = 12.sp,
                color = OnSurfaceVariant
            )
        }
    }
}

@Composable
private fun InventoryEmptyState(
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnSurface)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, fontSize = 12.sp, color = SlateMuted)
        }
    }
}

@Composable
private fun StockAdjustmentDialog(
    allItems: List<StockItemEntity>,
    initialItem: StockItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (StockItemEntity, Int, String) -> Unit
) {
    var selectedItem by remember(initialItem.id) { mutableStateOf(initialItem) }
    var isAddStock by remember { mutableStateOf(true) }
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (allItems.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allItems.forEach { item ->
                            val active = item.id == selectedItem.id
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) Primary else BlueSoftBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedItem = item }
                            ) {
                                Text(
                                    text = item.name.take(18),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) Color.White else Primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "${selectedItem.name} • Current: ${selectedItem.quantity} ${selectedItem.unit}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { isAddStock = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isAddStock) ReceivableBg else Color.Transparent,
                            contentColor = if (isAddStock) ReceivableText else SlateMuted
                        ),
                        border = BorderStroke(1.dp, if (isAddStock) ReceivableText else CardStroke),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Add Stock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { isAddStock = false },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (!isAddStock) PayableBg else Color.Transparent,
                            contentColor = if (!isAddStock) PayableText else SlateMuted
                        ),
                        border = BorderStroke(1.dp, if (!isAddStock) PayableText else CardStroke),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("- Reduce", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Quantity (${selectedItem.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (e.g. Godown Audit / Damage)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toIntOrNull() ?: 0
                    if (qty > 0) {
                        val delta = if (isAddStock) qty else -qty
                        onConfirm(selectedItem, delta, reason)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Save Adjustment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddSerialImeiDialog(
    stockItems: List<StockItemEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var itemName by remember { mutableStateOf(stockItems.firstOrNull()?.name ?: "") }
    var serialNumber by remember { mutableStateOf("") }
    var batchOrModel by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("AVAILABLE") }
    var partyOrLocation by remember { mutableStateOf("Main Godown") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Serial / IMEI", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                    label = { Text("Serial / IMEI Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = batchOrModel,
                    onValueChange = { batchOrModel = it },
                    label = { Text("Batch / Model Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("AVAILABLE", "SOLD").forEach { option ->
                        val active = status == option
                        OutlinedButton(
                            onClick = { status = option },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) BlueSoftBg else Color.Transparent,
                                contentColor = if (active) Secondary else SlateMuted
                            ),
                            border = BorderStroke(1.dp, if (active) Secondary else CardStroke),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(option, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedTextField(
                    value = partyOrLocation,
                    onValueChange = { partyOrLocation = it },
                    label = { Text("Location / Party Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (itemName.isNotBlank() && serialNumber.isNotBlank()) {
                        onSave(itemName, serialNumber, batchOrModel, status, partyOrLocation)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Register")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
