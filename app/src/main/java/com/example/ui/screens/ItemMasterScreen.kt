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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkOutline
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FirmSettingsEntity
import com.example.data.StockItemEntity
import org.json.JSONArray
import org.json.JSONObject
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.viewmodel.formatInr
import java.util.Locale

private val ItemMasterHeaderStrip = Color(0xFFE2E8F0)
private val ItemMasterRoseDot = Color(0xFFE11D48)
private val ItemMasterBluePrice = Color(0xFF2563EB)
private val ItemMasterEmeraldBorder = Color(0xFFA7F3D0)
private val ItemMasterRoseBorder = Color(0xFFFECDD3)

@Composable
fun ItemMasterScreen(
    items: List<StockItemEntity>,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onItemClick: (Long) -> Unit,
    onAddItemClick: () -> Unit,
    onAddServiceClick: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedCategory by remember { mutableStateOf("ALL") }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showGroupsDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }

    val savedItemGroups = remember(firmSettings.extraSettingsJson) {
        val list = mutableListOf<String>()
        runCatching {
            val root = JSONObject(firmSettings.extraSettingsJson.ifBlank { "{}" })
            val arr = root.optJSONArray("itemGroups")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val g = arr.optString(i).trim()
                    if (g.isNotEmpty() && !list.contains(g)) list.add(g)
                }
            }
        }
        list.toList()
    }

    fun persistItemGroups(updated: List<String>) {
        if (onUpdateFirmSettings == null) return
        val root = runCatching { JSONObject(firmSettings.extraSettingsJson.ifBlank { "{}" }) }.getOrElse { JSONObject() }
        val arr = JSONArray()
        updated.distinct().forEach { arr.put(it) }
        root.put("itemGroups", arr)
        onUpdateFirmSettings(firmSettings.copy(extraSettingsJson = root.toString(), updatedAt = System.currentTimeMillis()))
    }

    val categoryOptions = remember(items, savedItemGroups) {
        val groupedCounts = items.groupingBy { classifyItemCategory(it) }.eachCount().toMutableMap()
        savedItemGroups.forEach { grp ->
            if (!groupedCounts.containsKey(grp)) groupedCounts[grp] = 0
        }
        val dynamicCats = groupedCounts.entries
            .sortedBy { it.key }
            .map { (cat, count) -> cat to "$cat ($count)" }
        listOf("ALL" to "All Categories (${items.size})") + dynamicCats
    }

    val activeCategoryLabel = categoryOptions.firstOrNull { it.first == selectedCategory }?.second
        ?: "All Categories (${items.size})"

    val filteredItems = remember(items, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        items.filter { item ->
            val catMatch = selectedCategory == "ALL" || classifyItemCategory(item) == selectedCategory
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            val sku = deriveItemMasterSku(item).lowercase(Locale.getDefault())
            item.name.lowercase(Locale.getDefault()).contains(q) ||
                sku.contains(q) ||
                item.hsnCode.lowercase(Locale.getDefault()).contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Unified Deep Navy Top App Header
            BuildXTopBar(
                title = "Item Master",
                subtitle = "Inventory & Catalog Management",
                badgeText = "${items.size} ITEMS",
                onBack = onBack,
                backTestTag = "item_master_back_button",
                trailingContent = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showGroupsDialog = true }
                            .testTag("item_master_groups_button")
                    ) {
                        Text(
                            text = "Groups (${savedItemGroups.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            )

            // Filter & Search Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Category Dropdown
                Box {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { categoryDropdownExpanded = true }
                            .testTag("item_master_category_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = activeCategoryLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false },
                        containerColor = Color.White
                    ) {
                        categoryOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        fontSize = 14.sp,
                                        fontWeight = if (key == selectedCategory) FontWeight.Bold else FontWeight.Medium,
                                        color = if (key == selectedCategory) Secondary else OnSurface
                                    )
                                },
                                onClick = {
                                    selectedCategory = key
                                    categoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Unified Search Input
                BuildXSearchBar(
                    query = searchQuery,
                    placeholder = "Search by name, SKU, HSN...",
                    onQueryChange = { searchQuery = it },
                    testTag = "item_master_search_input"
                )
            }

            // Column Sub-Header Strip
            HorizontalDivider(color = CardStroke)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ItemMasterHeaderStrip)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ITEM DETAILS & SKU",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "STOCK STATUS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.5.sp
                )
            }
            HorizontalDivider(color = CardStroke)

            // Tactile Item Cards Feed
            val listState = rememberLazyListState()
            val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = 112.dp + navBarInset
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredItems.isEmpty()) {
                    item(key = "item_master_empty") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("No matching items found", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Try another search or tap + Add Item below.", fontSize = 11.sp, color = SlateMuted)
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        ItemMasterRowCard(
                            item = item,
                            onClick = { onItemClick(item.id) }
                        )
                    }
                }
            }
        }

        // Unified Bottom Action Dock (+ Service | + Add Item)
        Surface(
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = CardStroke, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // + Service Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onAddServiceClick)
                            .testTag("item_master_add_service_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkOutline,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+ Service",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary
                            )
                        }
                    }

                    // + Add Item Button (Unified Primary Navy)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Primary,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onAddItemClick)
                            .testTag("item_master_add_item_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Add Item",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGroupsDialog) {
        AlertDialog(
            onDismissRequest = { showGroupsDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Product / Item Groups",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = OnSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newGroupName,
                            onValueChange = { newGroupName = it },
                            label = { Text("New Group Name", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val cleaned = newGroupName.trim()
                                if (cleaned.isNotEmpty()) {
                                    persistItemGroups(savedItemGroups + cleaned)
                                    newGroupName = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            Text("Add", fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(color = CardStroke)
                    if (savedItemGroups.isEmpty()) {
                        Text(
                            text = "No custom item groups yet. Add groups like Electronics, FMCG, Hardware, etc.",
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                    } else {
                        savedItemGroups.forEach { grp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = grp,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSurface
                                )
                                IconButton(
                                    onClick = {
                                        persistItemGroups(savedItemGroups.filterNot { it == grp })
                                        if (selectedCategory == grp) selectedCategory = "ALL"
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove group",
                                        tint = PayableText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGroupsDialog = false }) {
                    Text("Done", fontWeight = FontWeight.Bold, color = Primary)
                }
            }
        )
    }
}

@Composable
private fun ItemMasterRowCard(
    item: StockItemEntity,
    onClick: () -> Unit
) {
    val isService = item.unit.equals("SRV", ignoreCase = true)
    val inStock = isService || item.quantity > 0
    val dotColor = if (inStock) ReceivableDot else ItemMasterRoseDot
    val badgeBg = if (inStock) ReceivableBg else PayableBg
    val badgeText = if (inStock) ReceivableText else PayableText
    val badgeBorder = if (inStock) ItemMasterEmeraldBorder else ItemMasterRoseBorder
    val statusCaption = when {
        isService -> "Service (SAC)"
        item.quantity > 0 -> "In Stock"
        else -> "Out of Stock"
    }
    val statusCaptionColor = if (inStock) ReceivableSubText else PayableSubText
    val sku = remember(item.id, item.name) { deriveItemMasterSku(item) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("item_master_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = sku,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                        Text(text = "•", fontSize = 12.sp, color = SlateLight)
                        Text(
                            text = formatInr(item.salePrice),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = ItemMasterBluePrice
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = if (isService) "SAC" else "${item.quantity} ${item.unit}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusCaption,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusCaptionColor
                )
                Spacer(modifier = Modifier.height(3.dp))
                com.example.ui.components.SyncStatusBadge(item.syncStatus)
            }
        }
    }
}

@Composable
private fun AddServiceSacDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, sacCode: String, price: Double, gstRate: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sacCode by remember { mutableStateOf("999722") }
    var priceText by remember { mutableStateOf("") }
    var gstText by remember { mutableStateOf("18") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Service (SAC)", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service Name") },
                    placeholder = { Text("e.g. Skin Consultation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sacCode,
                    onValueChange = { sacCode = it },
                    label = { Text("SAC Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Rate (₹)") },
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
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    val gst = gstText.toIntOrNull() ?: 18
                    if (name.isNotBlank()) {
                        onSave(name.trim(), sacCode.trim().ifBlank { "999722" }, price, gst)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Secondary)
            ) {
                Text("Save Service")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun classifyItemCategory(item: StockItemEntity): String {
    if (item.isService || item.unit.equals("SRV", ignoreCase = true)) return "Services"
    return item.category.trim().ifBlank { "General" }
}

private fun deriveItemMasterSku(item: StockItemEntity): String {
    if (item.itemCode.isNotBlank()) return item.itemCode.trim()
    return when {
        item.isService || item.unit.equals("SRV", ignoreCase = true) -> "SAC-${item.hsnCode.ifBlank { "99" }}"
        else -> "SKU-${item.id.toString().padStart(3, '0')}"
    }
}
