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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StockItemEntity
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerLow
import com.example.ui.theme.Tertiary
import com.example.util.SpreadsheetImportHelper
import com.example.viewmodel.BulkItemUpdateField
import java.util.Locale

private val BulkPrimaryRoyal = Color(0xFF1E40AF)
private val BulkSecondaryBlue = Color(0xFF2563EB)
private val BulkSecondaryFixed = Color(0xFFDBEAFE)
private val BulkOnSecondaryFixed = Color(0xFF1E40AF)
private val BulkTertiaryDeep = Color(0xFF047857)
private val BulkTertiaryFixed = Color(0xFFECFDF5)
private val BulkOnTertiaryFixed = Color(0xFF047857)
private val BulkSurfaceLow = Color(0xFFF8FAFC)
private val BulkSurfaceContainer = Color(0xFFF1F5F9)

private val unitOptions = listOf(
    "PCS" to "PCS (Pieces)",
    "BOX" to "BOX",
    "BTL" to "BTL (Bottles)",
    "KG" to "KG",
    "SET" to "SET"
)

private val gstOptions = listOf(
    0 to "0% (Exempt)",
    5 to "5% GST",
    12 to "12% GST",
    18 to "18% Standard GST",
    28 to "28% GST"
)

private data class BulkItemRowModel(
    val item: StockItemEntity,
    val sku: String,
    val category: String,
    val isInactive: Boolean,
    val lowStockAlert: Int,
    val discountPercent: Double
)

@Composable
fun BulkUpdateItemsScreen(
    companyName: String,
    stockItems: List<StockItemEntity>,
    inactiveItemIds: Set<Long>,
    itemCategories: Map<Long, String>,
    itemLowStockAlerts: Map<Long, Int>,
    itemDiscounts: Map<Long, Double>,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onApplyBulkUpdate: (
        itemIds: Set<Long>,
        field: BulkItemUpdateField,
        categoryValue: String,
        unitValue: String,
        gstRateValue: Int,
        statusActive: Boolean,
        lowStockAlertValue: Int,
        discountPercentValue: Double
    ) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedField by remember { mutableStateOf(BulkItemUpdateField.GST_RATE) }
    var fieldDropdownExpanded by remember { mutableStateOf(false) }

    val defaultRealCategory = remember(stockItems, itemCategories) {
        stockItems.firstNotNullOfOrNull { item ->
            item.category.trim().takeIf { it.isNotEmpty() }
                ?: itemCategories[item.id]?.trim()?.takeIf { it.isNotEmpty() }
        } ?: "General"
    }

    // Dynamic parameter values for each of the 7 operations
    var selectedCategoryValue by remember(defaultRealCategory) { mutableStateOf(defaultRealCategory) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var isAddingCustomCategory by remember { mutableStateOf(false) }
    var customCategoryInput by remember { mutableStateOf("") }

    var selectedUnitValue by remember { mutableStateOf("PCS") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    var selectedGstValue by remember { mutableStateOf(18) }
    var gstDropdownExpanded by remember { mutableStateOf(false) }

    var selectedStatusActive by remember { mutableStateOf(true) }
    var lowStockAlertInput by remember { mutableStateOf("15") }
    var discountPercentInput by remember { mutableStateOf("5") }

    // Search, Filter & Selection state
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var filterDropdownExpanded by remember { mutableStateOf(false) }

    var selectedIds by remember {
        mutableStateOf(stockItems.take(3).map { it.id }.toSet())
    }
    var showPreviewModal by remember { mutableStateOf(false) }

    // Keep selection synced if items are deleted or reloaded
    LaunchedEffect(stockItems) {
        val validIds = stockItems.map { it.id }.toSet()
        selectedIds = selectedIds.intersect(validIds)
    }

    val rowModels = remember(stockItems, inactiveItemIds, itemCategories, itemLowStockAlerts, itemDiscounts) {
        stockItems.mapIndexed { idx, item ->
            val category = item.category.trim()
                .ifBlank { itemCategories[item.id]?.trim().orEmpty() }
                .ifBlank { if (item.isService) "Services" else "General" }
            BulkItemRowModel(
                item = item,
                sku = com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(item.itemCode, item.serverId) ?: "—",
                category = category,
                isInactive = item.id in inactiveItemIds,
                lowStockAlert = itemLowStockAlerts[item.id] ?: 10,
                discountPercent = itemDiscounts[item.id] ?: 0.0
            )
        }
    }

    val categoryCounts = remember(rowModels) {
        val counts = linkedMapOf<String, Int>()
        rowModels.forEach { row ->
            counts[row.category] = (counts[row.category] ?: 0) + 1
        }
        counts
    }

    val availableCategoryOptions = remember(categoryCounts) {
        (categoryCounts.keys + listOf("General"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    val filteredRows = remember(rowModels, searchQuery, selectedCategoryFilter) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        rowModels.filter { row ->
            val matchesCat = selectedCategoryFilter == "ALL" ||
                row.category.equals(selectedCategoryFilter, ignoreCase = true)
            val matchesSearch = q.isEmpty() ||
                row.item.name.lowercase(Locale.getDefault()).contains(q) ||
                row.sku.lowercase(Locale.getDefault()).contains(q) ||
                row.item.hsnCode.lowercase(Locale.getDefault()).contains(q)
            matchesCat && matchesSearch
        }
    }

    val filteredIds = remember(filteredRows) { filteredRows.map { it.item.id }.toSet() }
    val selectedInFilteredCount = remember(filteredIds, selectedIds) {
        filteredIds.count { it in selectedIds }
    }
    val selectedModels = remember(rowModels, selectedIds) {
        rowModels.filter { it.item.id in selectedIds }
    }

    val masterToggleState = when {
        filteredIds.isEmpty() || selectedInFilteredCount == 0 -> ToggleableState.Off
        selectedInFilteredCount == filteredIds.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    val effectiveCategoryValue = if (isAddingCustomCategory) {
        customCategoryInput.trim().uppercase(Locale.getDefault())
    } else {
        selectedCategoryValue
    }

    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Fixed Top Header matching code_3588ad82.html
        Surface(
            color = Color.White.copy(alpha = 0.96f),
            shadowElevation = 2.dp,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        color = BulkSurfaceLow,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("bulk_update_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go back",
                                tint = OnSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Update Items In Bulk",
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = CircleShape,
                                color = BulkTertiaryFixed
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = BulkOnTertiaryFixed,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "CGST",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BulkOnTertiaryFixed
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${companyName.uppercase(Locale.getDefault())} • FY 2026-27",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onOpenProfile,
                    shape = CircleShape,
                    color = BulkPrimaryRoyal,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("bulk_update_profile_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Business Profile",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .imePadding()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("bulk_update_items_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 10.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section 1: Security Banner & Meta
                item(key = "security_banner") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = BulkSecondaryFixed
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Layers,
                                        contentDescription = null,
                                        tint = BulkOnSecondaryFixed,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "BULK OPERATIONS",
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BulkOnSecondaryFixed,
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(BulkSecondaryBlue)
                                )
                                Text(
                                    text = "${stockItems.size} Master Items",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BulkSurfaceLow,
                            border = BorderStroke(1.dp, BulkSurfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(9.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(BulkSurfaceContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = BulkPrimaryRoyal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Protected Fields Guard",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = "Item Name, SKU, and Current Physical Stock are strictly locked against bulk changes to ensure statutory audit integrity.",
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: Bulk Edit Parameters Card
                item(key = "bulk_edit_params") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Header row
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
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = BulkSecondaryBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Bulk Edit Parameters",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = BulkSurfaceContainer
                                ) {
                                    Text(
                                        text = "Step 1 of 2",
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            // Field Selector
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                RequiredFieldLabel("Select Field to Update")
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        onClick = { fieldDropdownExpanded = true },
                                        shape = RoundedCornerShape(9.dp),
                                        color = BulkSurfaceLow,
                                        border = BorderStroke(1.dp, BulkSurfaceContainer),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp)
                                            .testTag("bulk_field_selector")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = selectedField.indexLabel,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = OnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = "Select field",
                                                tint = OnSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = fieldDropdownExpanded,
                                        onDismissRequest = { fieldDropdownExpanded = false },
                                        modifier = Modifier.background(Color.White)
                                    ) {
                                        BulkItemUpdateField.entries.forEach { field ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = field.indexLabel,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (field == selectedField) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (field == BulkItemUpdateField.ITEM_DELETE) Error else if (field == selectedField) BulkSecondaryBlue else OnSurface
                                                    )
                                                },
                                                onClick = {
                                                    selectedField = field
                                                    fieldDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Dynamic Value Input
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                RequiredFieldLabel(
                                    if (selectedField == BulkItemUpdateField.ITEM_DELETE) {
                                        "Confirmation Action"
                                    } else {
                                        "New Value"
                                    }
                                )

                                when (selectedField) {
                                    BulkItemUpdateField.CATEGORY -> {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                onClick = { categoryDropdownExpanded = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = BulkSurfaceLow,
                                                border = BorderStroke(1.dp, BulkSurfaceContainer),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .testTag("bulk_category_value_selector")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = if (isAddingCustomCategory) "+ Add New Category" else selectedCategoryValue,
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = OnSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ExpandMore,
                                                        contentDescription = null,
                                                        tint = OnSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = categoryDropdownExpanded,
                                                onDismissRequest = { categoryDropdownExpanded = false },
                                                modifier = Modifier.background(Color.White)
                                            ) {
                                                availableCategoryOptions.forEach { cat ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = cat,
                                                                fontSize = 12.sp,
                                                                fontWeight = if (!isAddingCustomCategory && selectedCategoryValue == cat) FontWeight.Bold else FontWeight.Normal,
                                                                color = OnSurface
                                                            )
                                                        },
                                                        onClick = {
                                                            isAddingCustomCategory = false
                                                            selectedCategoryValue = cat
                                                            categoryDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "+ Add New Category",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = BulkSecondaryBlue
                                                        )
                                                    },
                                                    onClick = {
                                                        isAddingCustomCategory = true
                                                        categoryDropdownExpanded = false
                                                    }
                                                )
                                            }
                                        }

                                        if (isAddingCustomCategory) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, BulkSecondaryBlue),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 10.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    if (customCategoryInput.isEmpty()) {
                                                        Text(
                                                            text = "Enter new category / brand name...",
                                                            fontSize = 12.sp,
                                                            lineHeight = 16.sp,
                                                            color = SlateMuted
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = customCategoryInput,
                                                        onValueChange = { customCategoryInput = it },
                                                        singleLine = true,
                                                        textStyle = TextStyle(
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 12.sp,
                                                            color = OnSurface
                                                        ),
                                                        cursorBrush = SolidColor(BulkSecondaryBlue),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("bulk_custom_category_input")
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.UNIT -> {
                                        val selectedLabel = unitOptions.firstOrNull { it.first == selectedUnitValue }?.second ?: selectedUnitValue
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                onClick = { unitDropdownExpanded = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = BulkSurfaceLow,
                                                border = BorderStroke(1.dp, BulkSurfaceContainer),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .testTag("bulk_unit_value_selector")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = selectedLabel,
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = OnSurface
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ExpandMore,
                                                        contentDescription = null,
                                                        tint = OnSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = unitDropdownExpanded,
                                                onDismissRequest = { unitDropdownExpanded = false },
                                                modifier = Modifier.background(Color.White)
                                            ) {
                                                unitOptions.forEach { (code, label) ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = label,
                                                                fontSize = 12.sp,
                                                                fontWeight = if (code == selectedUnitValue) FontWeight.Bold else FontWeight.Normal,
                                                                color = OnSurface
                                                            )
                                                        },
                                                        onClick = {
                                                            selectedUnitValue = code
                                                            unitDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.GST_RATE -> {
                                        val selectedLabel = gstOptions.firstOrNull { it.first == selectedGstValue }?.second ?: "$selectedGstValue% GST"
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                onClick = { gstDropdownExpanded = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = BulkSurfaceLow,
                                                border = BorderStroke(1.dp, BulkSurfaceContainer),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .testTag("bulk_gst_value_selector")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = selectedLabel,
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = OnSurface
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ExpandMore,
                                                        contentDescription = null,
                                                        tint = OnSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = gstDropdownExpanded,
                                                onDismissRequest = { gstDropdownExpanded = false },
                                                modifier = Modifier.background(Color.White)
                                            ) {
                                                gstOptions.forEach { (rate, label) ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = label,
                                                                fontSize = 12.sp,
                                                                fontWeight = if (rate == selectedGstValue) FontWeight.Bold else FontWeight.Normal,
                                                                color = if (rate == selectedGstValue) BulkSecondaryBlue else OnSurface
                                                            )
                                                        },
                                                        onClick = {
                                                            selectedGstValue = rate
                                                            gstDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.STATUS -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                onClick = { selectedStatusActive = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (selectedStatusActive) BulkSecondaryBlue else BulkSurfaceContainer,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(38.dp)
                                                    .testTag("bulk_status_active_btn")
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = if (selectedStatusActive) Color.White else OnSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "ACTIVE",
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selectedStatusActive) Color.White else OnSurfaceVariant
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = { selectedStatusActive = false },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (!selectedStatusActive) Error else BulkSurfaceContainer,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(38.dp)
                                                    .testTag("bulk_status_inactive_btn")
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PauseCircle,
                                                        contentDescription = null,
                                                        tint = if (!selectedStatusActive) Color.White else OnSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "INACTIVE",
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (!selectedStatusActive) Color.White else OnSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.LOW_STOCK_ALERT -> {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = BulkSurfaceLow,
                                            border = BorderStroke(1.dp, BulkSurfaceContainer),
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
                                                    imageVector = Icons.Rounded.NotificationImportant,
                                                    contentDescription = null,
                                                    tint = OnSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Box(modifier = Modifier.weight(1f)) {
                                                    if (lowStockAlertInput.isEmpty()) {
                                                        Text(
                                                            text = "Alert threshold (e.g. 15)",
                                                            fontSize = 12.sp,
                                                            lineHeight = 16.sp,
                                                            color = SlateMuted
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = lowStockAlertInput,
                                                        onValueChange = { raw ->
                                                            lowStockAlertInput = raw.filter { it.isDigit() }.take(5)
                                                        },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        textStyle = TextStyle(
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 12.sp,
                                                            color = OnSurface
                                                        ),
                                                        cursorBrush = SolidColor(BulkSecondaryBlue),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("bulk_stock_alert_input")
                                                    )
                                                }
                                                Text(
                                                    text = "PCS",
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = OnSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.ITEM_DELETE -> {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = ErrorContainer,
                                            border = BorderStroke(1.dp, Error.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(9.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Warning,
                                                    contentDescription = null,
                                                    tint = Error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Selected items will undergo soft-deletion / archival with ledger transaction histories preserved.",
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    color = OnErrorContainer
                                                )
                                            }
                                        }
                                    }

                                    BulkItemUpdateField.DISCOUNT -> {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = BulkSurfaceLow,
                                            border = BorderStroke(1.dp, BulkSurfaceContainer),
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
                                                    imageVector = Icons.Rounded.Percent,
                                                    contentDescription = null,
                                                    tint = OnSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Box(modifier = Modifier.weight(1f)) {
                                                    if (discountPercentInput.isEmpty()) {
                                                        Text(
                                                            text = "Discount percentage (e.g. 5)",
                                                            fontSize = 12.sp,
                                                            lineHeight = 16.sp,
                                                            color = SlateMuted
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = discountPercentInput,
                                                        onValueChange = { raw ->
                                                            val filtered = raw.filter { it.isDigit() || it == '.' }
                                                            if (filtered.count { it == '.' } <= 1 && filtered.length <= 5) {
                                                                discountPercentInput = filtered
                                                            }
                                                        },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                        textStyle = TextStyle(
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 12.sp,
                                                            color = OnSurface
                                                        ),
                                                        cursorBrush = SolidColor(BulkSecondaryBlue),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("bulk_discount_input")
                                                    )
                                                }
                                                Text(
                                                    text = "% OFF",
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = OnSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Selection Count & Preview Action Bar
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = BulkSurfaceLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(BulkSecondaryBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = selectedIds.size.toString(),
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "Items Selected",
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OnSurface
                                            )
                                            Text(
                                                text = "${selectedIds.size} of ${stockItems.size} master",
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                color = OnSurfaceVariant
                                            )
                                        }
                                    }

                                    val canPreview = selectedIds.isNotEmpty()
                                    Surface(
                                        onClick = {
                                            if (!canPreview) {
                                                onShowFeedback("Select at least one item to preview changes")
                                            } else if (selectedField == BulkItemUpdateField.CATEGORY && effectiveCategoryValue.isBlank()) {
                                                onShowFeedback("Enter a category name before previewing")
                                            } else {
                                                showPreviewModal = true
                                            }
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (canPreview) BulkPrimaryRoyal else BulkPrimaryRoyal.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("bulk_preview_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = "Preview (${selectedIds.size} Items)",
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 3: Search, Category Filter & Select All Toolbar
                item(key = "search_and_select_toolbar") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = OnSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search item name or SKU...",
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = OnSurfaceVariant.copy(alpha = 0.6f),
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
                                                fontSize = 12.sp,
                                                color = OnSurface
                                            ),
                                            cursorBrush = SolidColor(BulkSecondaryBlue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("bulk_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = SlateMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { searchQuery = "" }
                                        )
                                    }
                                }
                            }

                            Box {
                                Surface(
                                    onClick = { filterDropdownExpanded = true },
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("bulk_category_filter_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (selectedCategoryFilter == "ALL") {
                                                com.example.util.ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL
                                            } else {
                                                selectedCategoryFilter
                                            },
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Filter by category",
                                            tint = OnSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = filterDropdownExpanded,
                                    onDismissRequest = { filterDropdownExpanded = false },
                                    modifier = Modifier.background(Color.White)
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = com.example.util.ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
                                                fontSize = 12.sp,
                                                fontWeight = if (selectedCategoryFilter == "ALL") FontWeight.Bold else FontWeight.Normal,
                                                color = if (selectedCategoryFilter == "ALL") BulkSecondaryBlue else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedCategoryFilter = "ALL"
                                            filterDropdownExpanded = false
                                        }
                                    )
                                    categoryCounts.forEach { (cat, count) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "$cat ($count)",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selectedCategoryFilter == cat) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedCategoryFilter == cat) BulkSecondaryBlue else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedCategoryFilter = cat
                                                filterDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Select All Filtered / Invert / Clear Row
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedIds = if (masterToggleState == ToggleableState.On) {
                                                selectedIds - filteredIds
                                            } else {
                                                selectedIds + filteredIds
                                            }
                                        }
                                        .padding(end = 6.dp)
                                        .testTag("bulk_select_all_row")
                                ) {
                                    TriStateCheckbox(
                                        state = masterToggleState,
                                        onClick = {
                                            selectedIds = if (masterToggleState == ToggleableState.On) {
                                                selectedIds - filteredIds
                                            } else {
                                                selectedIds + filteredIds
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = BulkSecondaryBlue,
                                            uncheckedColor = SlateMuted
                                        ),
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = "Select All Filtered",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = "Invert",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BulkSecondaryBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable {
                                                val toggled = filteredIds.filterNot { it in selectedIds }.toSet()
                                                selectedIds = (selectedIds - filteredIds) + toggled
                                            }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .testTag("bulk_invert_selection_btn")
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(SlateBorder)
                                    )
                                    Text(
                                        text = "Clear",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Error,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { selectedIds = selectedIds - filteredIds }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .testTag("bulk_clear_selection_btn")
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 4: Item Selection Cards
                if (filteredRows.isEmpty()) {
                    item(key = "empty_filtered") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No matching items found",
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Try adjusting your search query or category filter.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredRows,
                        key = { _, row -> row.item.id }
                    ) { _, row ->
                        val isChecked = row.item.id in selectedIds
                        BulkInventoryItemCard(
                            model = row,
                            checked = isChecked,
                            onToggle = {
                                selectedIds = if (isChecked) {
                                    selectedIds - row.item.id
                                } else {
                                    selectedIds + row.item.id
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Section 5: Interactive Preview Proposed Changes Modal (Step 2 of 2)
    if (showPreviewModal && selectedModels.isNotEmpty()) {
        val alertThresholdInt = lowStockAlertInput.toIntOrNull()?.coerceAtLeast(1) ?: 15
        val discountPctDouble = discountPercentInput.toDoubleOrNull()?.coerceIn(0.0, 95.0) ?: 5.0

        BulkPreviewModalDialog(
            selectedField = selectedField,
            selectedModels = selectedModels,
            categoryValue = effectiveCategoryValue,
            unitValue = selectedUnitValue,
            gstRateValue = selectedGstValue,
            statusActive = selectedStatusActive,
            lowStockAlertValue = alertThresholdInt,
            discountPercentValue = discountPctDouble,
            onDismiss = { showPreviewModal = false },
            onConfirm = {
                showPreviewModal = false
                onApplyBulkUpdate(
                    selectedIds,
                    selectedField,
                    effectiveCategoryValue,
                    selectedUnitValue,
                    selectedGstValue,
                    selectedStatusActive,
                    alertThresholdInt,
                    discountPctDouble
                )
            }
        )
    }
}

@Composable
private fun RequiredFieldLabel(text: String) {
    Text(
        text = buildAnnotatedString {
            append(text)
            append(" ")
            withStyle(SpanStyle(color = Error, fontWeight = FontWeight.Bold)) {
                append("*")
            }
        },
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = OnSurface
    )
}

@Composable
private fun BulkInventoryItemCard(
    model: BulkItemRowModel,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val item = model.item
    val cardBg = if (checked) Color(0xFFF3F6FF) else Color.White
    val cardBorder = if (checked) BulkSecondaryBlue.copy(alpha = 0.45f) else CardStroke

    val statusText: String
    val statusBg: Color
    val statusColor: Color
    when {
        model.isInactive -> {
            statusText = "INACTIVE"
            statusBg = SurfaceContainerHigh
            statusColor = OnSurfaceVariant
        }
        item.quantity <= 0 -> {
            statusText = "OUT OF STOCK"
            statusBg = ErrorContainer
            statusColor = Error
        }
        else -> {
            statusText = "ACTIVE"
            statusBg = BulkTertiaryFixed
            statusColor = BulkTertiaryDeep
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .testTag("bulk_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = BulkSecondaryBlue,
                        uncheckedColor = SlateMuted
                    ),
                    modifier = Modifier
                        .size(26.dp)
                        .testTag("bulk_item_checkbox_${item.id}")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BulkSecondaryFixed
                        ) {
                            Text(
                                text = model.category,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BulkOnSecondaryFixed,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                            )
                        }
                    }

                    Text(
                        text = item.name,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SKU: ${model.sku}",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = OnSurfaceVariant
                        )
                        if (model.discountPercent > 0.0) {
                            Text(
                                text = "• ${formatPercent(model.discountPercent)}% OFF",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ReceivableText
                            )
                        }
                        if (model.lowStockAlert != 10) {
                            Text(
                                text = "• Alert ≤ ${model.lowStockAlert}",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = BulkSecondaryBlue
                            )
                        }
                    }
                }
            }

            // 3-column Metric Strip matching HTML
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = BulkSurfaceLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricCell(
                        label = "Sale Price",
                        value = "₹${String.format(Locale.US, "%.2f", item.salePrice)}",
                        valueColor = OnSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "GST Rate",
                        value = "${item.gstRate}%",
                        valueColor = BulkSecondaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Stock",
                        value = "${item.quantity} ${item.unit}",
                        valueColor = if (item.quantity <= 0) Error else OnSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = OnSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BulkPreviewModalDialog(
    selectedField: BulkItemUpdateField,
    selectedModels: List<BulkItemRowModel>,
    categoryValue: String,
    unitValue: String,
    gstRateValue: Int,
    statusActive: Boolean,
    lowStockAlertValue: Int,
    discountPercentValue: Double,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val newSummaryBadge = when (selectedField) {
        BulkItemUpdateField.CATEGORY -> "New: $categoryValue"
        BulkItemUpdateField.UNIT -> "New: $unitValue"
        BulkItemUpdateField.GST_RATE -> "New: ${gstRateValue}%${if (gstRateValue == 18) " Standard" else ""}"
        BulkItemUpdateField.STATUS -> "New: ${if (statusActive) "ACTIVE" else "INACTIVE"}"
        BulkItemUpdateField.LOW_STOCK_ALERT -> "Alert ≤ $lowStockAlertValue PCS"
        BulkItemUpdateField.ITEM_DELETE -> "Archive / Delete"
        BulkItemUpdateField.DISCOUNT -> "New: ${formatPercent(discountPercentValue)}% OFF"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66152236))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 14.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Modal Header
                    Surface(
                        color = BulkSurfaceLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(BulkPrimaryRoyal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "Preview Proposed Changes",
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = "Statutory CGST Validation • Step 2 of 2",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(8.dp),
                                color = BulkSurfaceContainer,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("bulk_preview_close_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close preview",
                                        tint = OnSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Scrollable Modal Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Target Parameter Summary Box
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = BulkSurfaceLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "Target Parameter",
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = OnSurfaceVariant
                                    )
                                    Text(
                                        text = selectedField.displayLabel,
                                        fontSize = 14.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (selectedField == BulkItemUpdateField.ITEM_DELETE) Error else Color(0xFF316BF3)
                                ) {
                                    Text(
                                        text = newSummaryBadge,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Before & After Discrepancy Stream
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "Item-Level Discrepancy Reconciliation (${selectedModels.size})",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )

                            selectedModels.forEach { model ->
                                val (oldLabel, newLabel, isUnchanged) = when (selectedField) {
                                    BulkItemUpdateField.CATEGORY -> Triple(
                                        model.category,
                                        categoryValue,
                                        model.category.equals(categoryValue, ignoreCase = true)
                                    )
                                    BulkItemUpdateField.UNIT -> Triple(
                                        model.item.unit,
                                        unitValue,
                                        model.item.unit.equals(unitValue, ignoreCase = true)
                                    )
                                    BulkItemUpdateField.GST_RATE -> Triple(
                                        "${model.item.gstRate}%",
                                        "${gstRateValue}%",
                                        model.item.gstRate == gstRateValue
                                    )
                                    BulkItemUpdateField.STATUS -> {
                                        val oldSt = if (model.isInactive) "INACTIVE" else "ACTIVE"
                                        val newSt = if (statusActive) "ACTIVE" else "INACTIVE"
                                        Triple(oldSt, newSt, oldSt == newSt)
                                    }
                                    BulkItemUpdateField.LOW_STOCK_ALERT -> Triple(
                                        "${model.lowStockAlert} PCS",
                                        "$lowStockAlertValue PCS",
                                        model.lowStockAlert == lowStockAlertValue
                                    )
                                    BulkItemUpdateField.ITEM_DELETE -> Triple(
                                        "Active Item",
                                        "Archived",
                                        false
                                    )
                                    BulkItemUpdateField.DISCOUNT -> Triple(
                                        "${formatPercent(model.discountPercent)}%",
                                        "${formatPercent(discountPercentValue)}%",
                                        kotlin.math.abs(model.discountPercent - discountPercentValue) < 0.01
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PageSurface,
                                    border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = model.item.name,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = model.sku,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                color = OnSurfaceVariant
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = SurfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = "Old: $oldLabel",
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp,
                                                    color = OnSurfaceVariant,
                                                    textDecoration = if (!isUnchanged) TextDecoration.LineThrough else TextDecoration.None,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                tint = if (isUnchanged) OnSurfaceVariant else BulkSecondaryBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            val newPillBg = when {
                                                selectedField == BulkItemUpdateField.ITEM_DELETE -> ErrorContainer
                                                isUnchanged -> SurfaceContainerHigh
                                                else -> BulkTertiaryFixed
                                            }
                                            val newPillText = when {
                                                selectedField == BulkItemUpdateField.ITEM_DELETE -> Error
                                                isUnchanged -> OnSurfaceVariant
                                                else -> BulkOnTertiaryFixed
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = newPillBg
                                            ) {
                                                Text(
                                                    text = if (isUnchanged) "$newLabel (Unchanged)" else "New: $newLabel",
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = if (isUnchanged) FontWeight.Medium else FontWeight.Bold,
                                                    color = newPillText,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compliance Checkpoint Box
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = BulkTertiaryFixed.copy(alpha = 0.30f),
                            border = BorderStroke(1.dp, ReceivableBadgeBg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Gavel,
                                    contentDescription = null,
                                    tint = BulkTertiaryDeep,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(17.dp)
                                )
                                Text(
                                    text = "CGST statutory tax reconciliation verified. No locked ledger records, SKU identifiers, or physical batch counts have been modified.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = ReceivableText
                                )
                            }
                        }
                    }

                    // Action Dock
                    Surface(
                        color = Color.White,
                        shadowElevation = 4.dp,
                        border = BorderStroke(0.5.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(10.dp),
                                color = BulkSurfaceContainer,
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("bulk_preview_back_btn")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Back / Edit",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onConfirm,
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedField == BulkItemUpdateField.ITEM_DELETE) Error else BulkTertiaryDeep,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("bulk_preview_confirm_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DoneAll,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Confirm & Apply",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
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

private fun formatPercent(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
