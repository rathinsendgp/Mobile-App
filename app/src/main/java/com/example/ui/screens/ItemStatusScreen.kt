package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockItemEntity
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.viewmodel.formatInr
import java.util.Locale

@Composable
fun ItemStatusScreen(
    companyName: String,
    items: List<StockItemEntity>,
    inactiveItemIds: Set<Long>,
    onBack: () -> Unit,
    onItemClick: (Long) -> Unit,
    onToggleItemStatus: (StockItemEntity) -> Unit,
    onActivateAll: () -> Unit,
    onDeactivateSelected: (Set<Long>) -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("All Status") }
    var selectedCategoryFilter by remember { mutableStateOf("All Categories") }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    val totalCount = items.size
    val inactiveCount = remember(items, inactiveItemIds) {
        items.count { it.id in inactiveItemIds }
    }
    val activeCount = (totalCount - inactiveCount).coerceAtLeast(0)

    val categoryOptions = remember(items) {
        listOf("All Categories") + items.map { deriveStatusBrandCategory(it) }.distinct().sorted()
    }

    val filteredItems = remember(items, inactiveItemIds, searchQuery, selectedStatusFilter, selectedCategoryFilter) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        items.filter { item ->
            val isInactive = item.id in inactiveItemIds
            val statusMatch = when (selectedStatusFilter) {
                "Active" -> !isInactive
                "Deactivated" -> isInactive
                else -> true
            }
            if (!statusMatch) return@filter false

            val category = deriveStatusBrandCategory(item)
            val categoryMatch = selectedCategoryFilter == "All Categories" || category == selectedCategoryFilter
            if (!categoryMatch) return@filter false

            if (q.isEmpty()) return@filter true
            val sku = deriveStatusSku(item).lowercase(Locale.getDefault())
            item.name.lowercase(Locale.getDefault()).contains(q) ||
                sku.contains(q) ||
                item.hsnCode.lowercase(Locale.getDefault()).contains(q) ||
                category.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val visibleIds = remember(filteredItems) { filteredItems.map { it.id }.toSet() }
    val selectedVisibleCount = remember(selectedIds, visibleIds) {
        selectedIds.count { it in visibleIds }
    }
    val allVisibleSelected = visibleIds.isNotEmpty() && selectedVisibleCount == visibleIds.size

    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light Accounting Top Bar (exact title + subtitle from code_fe89acbd.html)
        BuildXTopBar(
            title = "Item Status",
            subtitle = "Activate / Deactivate Items for Billing",
            companyName = companyName,
            fiscalYear = "FY 2026-27",
            onBack = onBack,
            backTestTag = "item_status_back_button"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 3-Column KPI Metric Cards Strip
            item {
                Surface(
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusKpiCard(
                                title = "TOTAL",
                                count = totalCount,
                                caption = "All items",
                                icon = Icons.Rounded.Checklist,
                                containerColor = SlateBg,
                                borderColor = if (selectedStatusFilter == "All Status") Secondary else CardStroke,
                                iconBg = SurfaceContainerHigh,
                                iconTint = SlateMuted,
                                titleColor = SlateLight,
                                countColor = OnSurface,
                                captionColor = SlateLight,
                                testTag = "item_status_kpi_total",
                                onClick = { selectedStatusFilter = "All Status" },
                                modifier = Modifier.weight(1f)
                            )
                            StatusKpiCard(
                                title = "ACTIVE",
                                count = activeCount,
                                caption = "For billing",
                                icon = Icons.Rounded.Check,
                                containerColor = ReceivableBg,
                                borderColor = if (selectedStatusFilter == "Active") ReceivableSubText else ReceivableBadgeBg,
                                iconBg = ReceivableBadgeBg.copy(alpha = 0.7f),
                                iconTint = ReceivableSubText,
                                titleColor = ReceivableText,
                                countColor = ReceivableText,
                                captionColor = ReceivableText,
                                testTag = "item_status_kpi_active",
                                onClick = { selectedStatusFilter = "Active" },
                                modifier = Modifier.weight(1f)
                            )
                            StatusKpiCard(
                                title = "INACTIVE",
                                count = inactiveCount,
                                caption = "Excluded",
                                icon = Icons.Rounded.Block,
                                containerColor = SlateBg,
                                borderColor = if (selectedStatusFilter == "Deactivated") PayableSubText else CardStroke,
                                iconBg = SurfaceContainerHigh,
                                iconTint = SlateLight,
                                titleColor = SlateLight,
                                countColor = OnSurfaceVariant,
                                captionColor = SlateLight,
                                testTag = "item_status_kpi_inactive",
                                onClick = { selectedStatusFilter = "Deactivated" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = CardStroke, thickness = 1.dp)
                    }
                }
            }

            // Search, Bulk Actions, Filter Dropdowns & Select All Row
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BuildXSearchBar(
                            query = searchQuery,
                            placeholder = "Search item, SKU, HSN...",
                            onQueryChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            testTag = "item_status_search_input"
                        )
                        val hasActiveFilter = searchQuery.isNotBlank() ||
                            selectedStatusFilter != "All Status" ||
                            selectedCategoryFilter != "All Categories"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasActiveFilter) Secondary.copy(alpha = 0.08f) else Color.White,
                            border = BorderStroke(1.dp, if (hasActiveFilter) Secondary else CardStroke),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    searchQuery = ""
                                    selectedStatusFilter = "All Status"
                                    selectedCategoryFilter = "All Categories"
                                }
                                .testTag("item_status_reset_filters_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Reset filters",
                                    tint = if (hasActiveFilter) Secondary else SlateMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Bulk Action Row: Active All + Deactivate Selected
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ReceivableBg,
                            border = BorderStroke(1.dp, ReceivableBadgeBg),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    onActivateAll()
                                    selectedIds = emptySet()
                                }
                                .testTag("item_status_activate_all_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = ReceivableText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Active All ($totalCount)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableText
                                )
                            }
                        }

                        val hasSelection = selectedIds.isNotEmpty()
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = PayableBg,
                            border = BorderStroke(1.dp, PayableBadgeBg),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    val targets = if (hasSelection) selectedIds else visibleIds
                                    if (targets.isNotEmpty()) {
                                        onDeactivateSelected(targets)
                                        selectedIds = emptySet()
                                    }
                                }
                                .testTag("item_status_deactivate_selected_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = null,
                                    tint = PayableSubText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (hasSelection) {
                                        "Deactivate Selected (${selectedIds.size})"
                                    } else {
                                        "Deactivate Selected"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PayableSubText
                                )
                            }
                        }
                    }

                    // 2-Column Filter Dropdowns: Status & Category
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusFilterDropdown(
                            label = "STATUS",
                            selectedValue = selectedStatusFilter,
                            options = listOf("All Status", "Active", "Deactivated"),
                            expanded = statusMenuExpanded,
                            onExpandedChange = { statusMenuExpanded = it },
                            onSelect = {
                                selectedStatusFilter = it
                                statusMenuExpanded = false
                            },
                            testTag = "item_status_filter_dropdown",
                            modifier = Modifier.weight(1f)
                        )
                        StatusFilterDropdown(
                            label = "CATEGORY",
                            selectedValue = selectedCategoryFilter,
                            options = categoryOptions,
                            expanded = categoryMenuExpanded,
                            onExpandedChange = { categoryMenuExpanded = it },
                            onSelect = {
                                selectedCategoryFilter = it
                                categoryMenuExpanded = false
                            },
                            testTag = "item_status_category_dropdown",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Select All & Showing Counter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    selectedIds = if (allVisibleSelected) {
                                        selectedIds - visibleIds
                                    } else {
                                        selectedIds + visibleIds
                                    }
                                }
                                .padding(end = 6.dp)
                                .testTag("item_status_select_all_row")
                        ) {
                            Checkbox(
                                checked = allVisibleSelected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + visibleIds
                                    } else {
                                        selectedIds - visibleIds
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Secondary,
                                    uncheckedColor = SlateLight,
                                    checkmarkColor = Color.White
                                ),
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Select All (${filteredItems.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                        }

                        Text(
                            text = if (filteredItems.isEmpty()) {
                                "Showing 0 of $totalCount"
                            } else {
                                "Showing 1-${filteredItems.size} of $totalCount"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateLight
                        )
                    }
                }
            }

            // Empty State or Item Status Cards
            if (filteredItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No matching items",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "Try clearing your search or switching Status / Category filters.",
                                fontSize = 12.sp,
                                color = SlateLight
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    val isActive = item.id !in inactiveItemIds
                    val isChecked = item.id in selectedIds
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                        ItemStatusCard(
                            item = item,
                            isActive = isActive,
                            isChecked = isChecked,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                            },
                            onCardClick = { onItemClick(item.id) },
                            onToggleStatus = { onToggleItemStatus(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusKpiCard(
    title: String,
    count: Int,
    caption: String,
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    iconBg: Color,
    iconTint: Color,
    titleColor: Color,
    countColor: Color,
    captionColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    letterSpacing = 0.4.sp
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Text(
                text = "$count",
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                color = countColor
            )
            Text(
                text = caption,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = captionColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusFilterDropdown(
    label: String,
    selectedValue: String,
    options: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = SlateLight,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(start = 2.dp)
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onExpandedChange(true) }
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedValue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                containerColor = Color.White
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontSize = 12.sp,
                                fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Medium,
                                color = if (option == selectedValue) Secondary else OnSurface
                            )
                        },
                        onClick = { onSelect(option) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemStatusCard(
    item: StockItemEntity,
    isActive: Boolean,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onCardClick: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val sku = remember(item.id, item.name, item.hsnCode, item.unit) { deriveStatusSku(item) }
    val brandCategory = remember(item.name, item.unit) { deriveStatusBrandCategory(item) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) Color.White else SlateBg,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isActive) 1f else 0.78f)
            .testTag("item_status_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Top Row: Checkbox + Item Name + SKU / Brand / HSN metadata chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = Secondary,
                        uncheckedColor = SlateLight,
                        checkmarkColor = Color.White
                    ),
                    modifier = Modifier.size(30.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onCardClick),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = item.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = "SKU: $sku",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = SlateMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = brandCategory,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "HSN: ${item.hsnCode}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlateLight,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)
            Spacer(modifier = Modifier.height(9.dp))

            // Bottom Row: Sale Price & Stock | Status Pill + Activate/Deactivate Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SALE PRICE & STOCK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight,
                        letterSpacing = 0.3.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatInr(item.salePrice),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OnSurface
                        )
                        if (item.quantity <= 0) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = AmberSoftBg
                            ) {
                                Text(
                                    text = "${item.quantity} ${item.unit}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberText,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "${item.quantity} ${item.unit}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateLight
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Status Badge: ACTIVE or INACTIVE
                    Surface(
                        shape = CircleShape,
                        color = if (isActive) ReceivableBg else SurfaceContainer,
                        border = BorderStroke(1.dp, if (isActive) ReceivableBadgeBg else CardStroke)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.Check else Icons.Rounded.Block,
                                contentDescription = null,
                                tint = if (isActive) ReceivableText else SlateLight,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (isActive) "ACTIVE" else "INACTIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) ReceivableText else SlateMuted,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }

                    // Toggle Button: Deactivate or Activate
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isActive) PayableBg else ReceivableBg,
                        border = BorderStroke(1.dp, if (isActive) PayableBadgeBg else ReceivableBadgeBg),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleStatus)
                            .testTag("item_status_toggle_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.Cancel else Icons.Rounded.Replay,
                                contentDescription = if (isActive) "Deactivate item" else "Activate item",
                                tint = if (isActive) PayableSubText else ReceivableText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isActive) "Deactivate" else "Activate",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) PayableSubText else ReceivableText
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun deriveStatusBrandCategory(item: StockItemEntity): String {
    val upper = item.name.uppercase(Locale.getDefault())
    return when {
        upper.contains("DOT & KEY") -> "DOT & KEY"
        upper.contains("LOUIS") -> "LOUIS"
        upper.contains("PLUM") -> "PLUM"
        item.unit.equals("SRV", ignoreCase = true) || upper.contains("SERVICE") -> "SERVICES"
        else -> "GENERAL"
    }
}

private fun deriveStatusSku(item: StockItemEntity): String {
    val lower = item.name.lowercase(Locale.getDefault())
    return when {
        lower.contains("rice water serum 10ml") -> "SKU-JQ-001"
        lower.contains("rice water serum 15ml") -> "SKU-SM-002"
        lower.contains("rice water serum 20ml") -> "SKU-MI-013"
        lower.contains("rice water serum 30ml") -> "SRV-IT-101"
        lower.contains("10% vitamin c glow serum 10ml") -> "SKU-MI-003"
        lower.contains("10% vitamin c glow serum 30ml") -> "SKU-MI-004"
        lower.contains("15% vitamin c serum 10ml") -> "SKU-MI-005"
        lower.contains("15% vitamin c serum 20ml") -> "SKU-MI-006"
        lower.contains("toner 200ml") -> "SKU-MI-007"
        lower.contains("toner 80ml") -> "SKU-MI-008"
        lower.contains("face wash 100ml") -> "SKU-MI-009"
        lower.contains("face mask 60gm") -> "SKU-MI-010"
        item.unit.equals("SRV", ignoreCase = true) -> "SAC-${item.hsnCode}"
        else -> "SKU-BX-${item.id.toString().padStart(3, '0')}"
    }
}
