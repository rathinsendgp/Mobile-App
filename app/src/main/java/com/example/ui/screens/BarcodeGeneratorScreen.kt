package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerLow
import com.example.util.BarcodeCanvas
import com.example.util.BarcodeLabelPrintItem
import com.example.util.BarcodeLabelUtils
import com.example.util.BarcodePrintConfig
import com.example.util.LabelPaperPreset
import com.example.util.SpreadsheetImportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val ModalNavy = Color(0xFF1E40AF)
private val ModalBlueBtn = Color(0xFF2563EB)
private val SkyPreviewBg = Color(0xFFF8FAFC)
private val SkyPreviewBorder = Color(0xFFBFDBFE)
private val SkyAccentIcon = Color(0xFF93C5FD)
private val HeroRoyalPrimary = Color(0xFF1E40AF)
private val TealAssignedBg = Color(0xFFECFDF5)
private val TealAssignedText = Color(0xFF047857)

@Composable
fun BarcodeGeneratorScreen(
    companyName: String,
    stockItems: List<StockItemEntity>,
    itemBarcodes: Map<Long, String>,
    onBack: () -> Unit,
    onAssignBarcode: (Long, String) -> Unit,
    onBulkGenerateMissing: (List<Long>) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL CATEGORIES") }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var missingOnly by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Page 2: Assign Barcode Modal target item
    var assignTargetItem by remember { mutableStateOf<Pair<StockItemEntity, String>?>(null) }

    // Print Preview Modal targets & Print Settings Modal
    var printPreviewItems by remember { mutableStateOf<List<BarcodeLabelPrintItem>?>(null) }
    var showPrintSettings by remember { mutableStateOf(false) }
    var printConfig by remember { mutableStateOf(BarcodePrintConfig()) }

    val effectiveBarcodes = remember(stockItems, itemBarcodes) {
        buildMap<Long, String> {
            stockItems.forEach { item ->
                val code = item.barcode.trim().ifBlank { itemBarcodes[item.id].orEmpty().trim() }
                if (code.isNotBlank()) put(item.id, code)
            }
        }
    }

    val skuById = remember(stockItems) {
        stockItems.associate { item ->
            item.id to item.itemCode.trim().ifBlank { "ITEM-${item.id}" }
        }
    }

    val categories = remember(stockItems) {
        val dynamicCats = stockItems
            .map { it.category.trim().ifBlank { "General" } }
            .distinct()
            .sorted()
        listOf("ALL CATEGORIES") + dynamicCats
    }

    val filteredItems = remember(stockItems, effectiveBarcodes, searchQuery, selectedCategory, missingOnly) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        stockItems.filter { item ->
            val brand = item.category.trim().ifBlank { "General" }
            val barcode = effectiveBarcodes[item.id].orEmpty()
            val sku = skuById[item.id].orEmpty()
            val catOk = selectedCategory == "ALL CATEGORIES" ||
                brand.equals(selectedCategory, ignoreCase = true)
            val missingOk = !missingOnly || barcode.isBlank()
            val searchOk = q.isEmpty() ||
                item.name.lowercase(Locale.getDefault()).contains(q) ||
                sku.lowercase(Locale.getDefault()).contains(q) ||
                barcode.lowercase(Locale.getDefault()).contains(q) ||
                item.hsnCode.lowercase(Locale.getDefault()).contains(q)
            catOk && missingOk && searchOk
        }
    }

    val visibleIds = remember(filteredItems) { filteredItems.map { it.id }.toSet() }
    val activeSelectedIds = remember(selectedIds, visibleIds) { selectedIds.intersect(visibleIds) }
    val selectedMissingIds = remember(activeSelectedIds, effectiveBarcodes) {
        activeSelectedIds.filter { effectiveBarcodes[it].isNullOrBlank() }
    }
    val allVisibleSelected = visibleIds.isNotEmpty() && activeSelectedIds.size == visibleIds.size

    fun toggleSelectAll(checked: Boolean) {
        selectedIds = if (checked) {
            selectedIds + visibleIds
        } else {
            selectedIds - visibleIds
        }
    }

    fun openPrintPreviewFor(targetIds: Collection<Long>) {
        val labelItems = targetIds.mapNotNull { id ->
            val item = stockItems.firstOrNull { it.id == id } ?: return@mapNotNull null
            val barcode = effectiveBarcodes[id].orEmpty().ifBlank {
                BarcodeLabelUtils.generateIndianEan13(effectiveBarcodes.values.toSet())
            }
            BarcodeLabelPrintItem(
                item = item,
                sku = skuById[id] ?: "ITEM-$id",
                barcode = barcode
            )
        }
        if (labelItems.isEmpty()) {
            onShowFeedback("Select at least one item to preview & print labels")
        } else {
            printPreviewItems = labelItems
        }
    }

    // SAF Save PDF Launcher for Label Sheet
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pending = printPreviewItems
        if (uri != null && !pending.isNullOrEmpty()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            BarcodeLabelUtils.writeBarcodeLabelsPdf(
                                outputStream = out,
                                companyName = companyName,
                                items = pending,
                                config = printConfig
                            )
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onShowFeedback(
                    if (ok) "Barcode label sheet PDF saved"
                    else "Could not save barcode PDF"
                )
            }
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Sticky Header matching Barcodes Tools design
        Surface(
            color = PageSurface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("barcode_tools_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = OnSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Barcodes Tools",
                            fontSize = 16.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = companyName.uppercase(Locale.getDefault()),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HeroRoyalPrimary,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                Surface(
                    onClick = { showPrintSettings = true },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("barcode_print_settings_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Label Print Settings",
                            tint = OnSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Content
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
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("barcode_generator_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 10.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Clean Light Action Card
                item(key = "hero_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Barcode Labels & Printing",
                                    fontSize = 15.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Generate unique item barcodes, preview labels, and print in bulk.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = SlateMuted
                                )
                            }

                            // 2-Button Action Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val canGenerate = selectedMissingIds.isNotEmpty()
                                Surface(
                                    onClick = {
                                        if (canGenerate) {
                                            onBulkGenerateMissing(selectedMissingIds)
                                        } else {
                                            onShowFeedback("Select items with missing barcodes to auto-generate")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .alpha(if (canGenerate) 1f else 0.7f)
                                        .testTag("barcode_banner_gen_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = HeroRoyalPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Generate (${selectedMissingIds.size})",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = HeroRoyalPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { openPrintPreviewFor(activeSelectedIds) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = HeroRoyalPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("barcode_banner_print_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Print,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Preview & Print (${activeSelectedIds.size})",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Search, Category & Filter Controls Card
                item(key = "filter_controls") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Search Bar
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = BlueSoftBg.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = SlateMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search items by name, SKU, or barcode...",
                                                fontSize = 12.sp,
                                                lineHeight = 15.sp,
                                                color = SlateLight
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            cursorBrush = SolidColor(Primary),
                                            textStyle = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                lineHeight = 15.sp,
                                                color = OnSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("barcode_search_input")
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

                            // Category Pill Selector Row
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { categoryDropdownExpanded = true },
                                    shape = RoundedCornerShape(9.dp),
                                    color = BlueSoftBg.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .testTag("barcode_category_dropdown_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Category",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            color = OnSurfaceVariant
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = selectedCategory,
                                                fontSize = 11.5.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = HeroRoyalPrimary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = "Choose category",
                                                tint = HeroRoyalPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                DropdownMenu(
                                    expanded = categoryDropdownExpanded,
                                    onDismissRequest = { categoryDropdownExpanded = false }
                                ) {
                                    categories.forEach { cat ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = cat,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedCategory == cat) HeroRoyalPrimary else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = cat
                                                categoryDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Missing Barcodes Toggle & Selected Counter Pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { missingOnly = !missingOnly }
                                        .padding(end = 6.dp)
                                        .testTag("barcode_missing_only_toggle")
                                ) {
                                    Checkbox(
                                        checked = missingOnly,
                                        onCheckedChange = { missingOnly = it },
                                        colors = CheckboxDefaults.colors(checkedColor = HeroRoyalPrimary),
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Missing Barcodes Only",
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        color = OnSurface
                                    )
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = SurfaceContainerHigh
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            append("Selected: ")
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                append("${activeSelectedIds.size}")
                                            }
                                            append(" items")
                                        },
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HeroRoyalPrimary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Bulk Select All Inline Header
                item(key = "select_all_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { toggleSelectAll(!allVisibleSelected) }
                                .padding(end = 6.dp)
                                .testTag("barcode_select_all_inline")
                        ) {
                            Checkbox(
                                checked = allVisibleSelected,
                                onCheckedChange = { toggleSelectAll(it) },
                                colors = CheckboxDefaults.colors(checkedColor = HeroRoyalPrimary),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Select All Items (${filteredItems.size})",
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface
                            )
                        }
                        Text(
                            text = "${stockItems.size} items in Master",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SlateLight
                        )
                    }
                }

                // 4. Product Barcode Cards Feed
                if (filteredItems.isEmpty()) {
                    item(key = "empty_barcode_items") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No matching items found",
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = if (missingOnly) {
                                        "All items in this category already have barcodes assigned."
                                    } else {
                                        "Try clearing your search filter or choosing All Categories."
                                    },
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = SlateLight,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(filteredItems, key = { _, item -> item.id }) { _, item ->
                        val sku = skuById[item.id] ?: "SKU-MI-${item.id}"
                        val barcode = itemBarcodes[item.id]
                        val isChecked = item.id in activeSelectedIds
                        BarcodeItemCard(
                            item = item,
                            sku = sku,
                            barcode = barcode,
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                            },
                            onAssignClick = {
                                assignTargetItem = item to sku
                            },
                            onPrintSingleClick = {
                                openPrintPreviewFor(listOf(item.id))
                            }
                        )
                    }
                }
            }
        }

        // Sticky Floating Bottom Quick Action Dock
        Surface(
            color = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { toggleSelectAll(!allVisibleSelected) }
                            .padding(end = 8.dp)
                            .testTag("barcode_select_all_dock")
                    ) {
                        Checkbox(
                            checked = allVisibleSelected,
                            onCheckedChange = { toggleSelectAll(it) },
                            colors = CheckboxDefaults.colors(checkedColor = HeroRoyalPrimary),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "All",
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canGen = selectedMissingIds.isNotEmpty()
                        Surface(
                            onClick = {
                                if (canGen) {
                                    onBulkGenerateMissing(selectedMissingIds)
                                } else {
                                    onShowFeedback("Select items missing barcodes first")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (canGen) Secondary else Secondary.copy(alpha = 0.4f),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("barcode_dock_generate_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Generate (${selectedMissingIds.size})",
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        val canPrint = activeSelectedIds.isNotEmpty()
                        Surface(
                            onClick = { openPrintPreviewFor(activeSelectedIds) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (canPrint) HeroRoyalPrimary else HeroRoyalPrimary.copy(alpha = 0.4f),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("barcode_dock_print_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Print,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Print",
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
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

    // PAGE 2: Assign Barcode Modal Dialog (matching code_2399bad5.html)
    assignTargetItem?.let { (targetItem, targetSku) ->
        val otherBarcodes = remember(itemBarcodes, targetItem.id) {
            itemBarcodes.filterKeys { it != targetItem.id }.values.toSet()
        }
        AssignBarcodeModal(
            item = targetItem,
            sku = targetSku,
            initialBarcode = itemBarcodes[targetItem.id],
            existingOtherBarcodes = otherBarcodes,
            onDismiss = { assignTargetItem = null },
            onSave = { code ->
                onAssignBarcode(targetItem.id, code)
                assignTargetItem = null
            }
        )
    }

    // Label Preview & Print Dialog
    printPreviewItems?.let { labels ->
        BarcodeLabelPreviewDialog(
            companyName = companyName,
            items = labels,
            config = printConfig,
            onCopiesChange = { nextCopies ->
                printConfig = printConfig.copy(copiesPerItem = nextCopies.coerceIn(1, 20))
            },
            onDismiss = { printPreviewItems = null },
            onSavePdf = {
                savePdfLauncher.launch("BuildX_Barcode_Labels_${labels.size}.pdf")
            },
            onPrintNow = {
                val started = BarcodeLabelUtils.printBarcodeLabels(
                    context = context,
                    companyName = companyName,
                    items = labels,
                    config = printConfig
                )
                if (!started) {
                    onShowFeedback("Android Print service unavailable on this device")
                }
            }
        )
    }

    // Label Print Settings Dialog
    if (showPrintSettings) {
        LabelPrintSettingsDialog(
            config = printConfig,
            onUpdate = { printConfig = it },
            onDismiss = { showPrintSettings = false }
        )
    }
}

@Composable
private fun BarcodeItemCard(
    item: StockItemEntity,
    sku: String,
    barcode: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onAssignClick: () -> Unit,
    onPrintSingleClick: () -> Unit
) {
    val category = remember(item.name) { SpreadsheetImportHelper.inferBrandFromName(item.name) }
    val isAssigned = !barcode.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (checked) Secondary.copy(alpha = 0.6f) else CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("barcode_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top Row: Checkbox + Name + HSN/Category
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(checkedColor = HeroRoyalPrimary),
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("barcode_item_checkbox_${item.id}")
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.name,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "HSN: ${item.hsnCode.ifBlank { "33049930" }} • Category: $category",
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        color = SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3-Column Metrics Strip: SKU | Price | Stock
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = BlueSoftBg.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "SKU Code",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SlateLight
                        )
                        Text(
                            text = sku,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = OnSurface
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "Price",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SlateLight
                        )
                        Text(
                            text = String.format(Locale.ENGLISH, "₹%.2f", item.salePrice),
                            fontSize = 11.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "Stock",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = SlateLight
                        )
                        val stockColor = when {
                            item.quantity < 0 -> Error
                            item.quantity > 0 -> ReceivableText
                            else -> SlateMuted
                        }
                        Text(
                            text = "${item.quantity} ${item.unit.ifBlank { "PCS" }}",
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = stockColor
                        )
                    }
                }
            }

            // Footer Row: Status Pill (Left) + Assign / Print Action Button (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAssigned) {
                    Surface(
                        shape = CircleShape,
                        color = TealAssignedBg,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(CircleShape)
                            .clickable(onClick = onAssignClick)
                            .testTag("barcode_edit_pill_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = TealAssignedText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "EAN-13: $barcode",
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TealAssignedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onPrintSingleClick)
                            .testTag("barcode_print_single_btn_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                tint = HeroRoyalPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Print Label",
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HeroRoyalPrimary
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = ErrorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = OnErrorContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Missing Barcode",
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnErrorContainer
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAssignClick)
                            .testTag("barcode_assign_btn_${item.id}")
                    ) {
                        Text(
                            text = "Assign Barcode",
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HeroRoyalPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Page 2: Assign Barcode Modal Dialog matching code_2399bad5.html
 */
@Composable
private fun AssignBarcodeModal(
    item: StockItemEntity,
    sku: String,
    initialBarcode: String?,
    existingOtherBarcodes: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var barcodeValue by remember(item.id) {
        mutableStateOf(
            initialBarcode?.takeIf { it.isNotBlank() }
                ?: BarcodeLabelUtils.generateIndianEan13(existingOtherBarcodes)
        )
    }
    val trimmed = barcodeValue.trim()
    val isDuplicate = trimmed.isNotEmpty() && trimmed in existingOtherBarcodes

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
                .testTag("assign_barcode_modal")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Tactile Navy Header (#0C1A2D)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ModalNavy)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Primary.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, SecondaryContainer.copy(alpha = 0.4f)),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewWeek,
                                    contentDescription = null,
                                    tint = SkyAccentIcon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Assign Barcode",
                                fontSize = 13.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = item.name,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .testTag("assign_barcode_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close dialog",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Scrollable Modal Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Barcode Value Input Module
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "BARCODE VALUE (EAN-13 / CODE-128 / UPC)",
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceVariant,
                            letterSpacing = 0.4.sp
                        )

                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, if (isDuplicate) Error else Color(0xFFCBD5E1)),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (barcodeValue.isEmpty()) {
                                        Text(
                                            text = "Enter barcode string",
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = SlateLight
                                        )
                                    }
                                    BasicTextField(
                                        value = barcodeValue,
                                        onValueChange = { barcodeValue = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Primary),
                                        textStyle = TextStyle(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            lineHeight = 16.sp,
                                            color = OnSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("assign_barcode_input")
                                    )
                                }

                                Surface(
                                    onClick = {
                                        barcodeValue = BarcodeLabelUtils.generateIndianEan13(existingOtherBarcodes)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = ModalBlueBtn,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("assign_barcode_autogen_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Auto-Gen EAN-13",
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (isDuplicate) {
                            Text(
                                text = "This barcode is already assigned to another item. Tap Auto-Gen EAN-13 for a unique code.",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Error
                            )
                        } else {
                            Text(
                                text = "Auto-Gen creates an Indian compliant 13-digit EAN code (prefix 890) with valid checksum.",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = SlateLight
                            )
                        }
                    }

                    // 2. Live Barcode Preview Container (#F7FAFF)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SkyPreviewBg,
                        border = BorderStroke(1.dp, SkyPreviewBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "LIVE BARCODE PREVIEW",
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateLight,
                                letterSpacing = 0.6.sp
                            )

                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SlateBorder),
                                shadowElevation = 0.5.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 320.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BarcodeCanvas(
                                        code = trimmed.ifEmpty { "8900000000000" },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(58.dp)
                                    )
                                    Text(
                                        text = trimmed.ifEmpty { "-------------" },
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 3.sp,
                                        color = OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 3. Product Metadata Summary Card (#F8FAFC)
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MetadataRow("SKU:", sku, isMono = true)
                            MetadataRow("Selling Price:", String.format(Locale.ENGLISH, "₹%.2f", item.salePrice))
                            MetadataRow("Stock Qty:", "${item.quantity} ${item.unit.ifBlank { "PCS" }}")
                        }
                    }
                }

                // Footer Action Dock
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("assign_barcode_cancel_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val canSave = trimmed.isNotEmpty() && !isDuplicate
                    Surface(
                        onClick = { if (canSave) onSave(trimmed) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (canSave) ModalNavy else SlateLight,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("assign_barcode_save_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save Barcode",
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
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

@Composable
private fun MetadataRow(label: String, value: String, isMono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            color = SlateLight
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = if (isMono) FontFamily.Monospace else InterFontFamily,
            color = OnSurface
        )
    }
}

@Composable
private fun BarcodeLabelPreviewDialog(
    companyName: String,
    items: List<BarcodeLabelPrintItem>,
    config: BarcodePrintConfig,
    onCopiesChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onSavePdf: () -> Unit,
    onPrintNow: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HeroRoyalPrimary)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Barcode Label Preview",
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${items.size} item(s) • ${config.preset.label}",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = Color(0xFFDCE9FF)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Copies stepper
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Copies per item (Total: ${items.size * config.copiesPerItem} labels)",
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { onCopiesChange(config.copiesPerItem - 1) },
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease copies", modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(
                                    text = "${config.copiesPerItem}",
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Surface(
                                    onClick = { onCopiesChange(config.copiesPerItem + 1) },
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase copies", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Thermal label preview cards (max height scrollable)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (config.showCompanyName) {
                                        Text(
                                            text = companyName.uppercase(Locale.getDefault()),
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Primary
                                        )
                                    }
                                    Text(
                                        text = entry.item.name,
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    BarcodeCanvas(
                                        code = entry.barcode,
                                        modifier = Modifier
                                            .fillMaxWidth(0.8f)
                                            .height(42.dp)
                                    )
                                    Text(
                                        text = entry.barcode,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 2.sp,
                                        color = OnSurface
                                    )
                                    val metaLine = buildList {
                                        if (config.showPrice) add(String.format(Locale.ENGLISH, "MRP ₹%.2f", entry.item.salePrice))
                                        if (config.showSku) add(entry.sku)
                                    }.joinToString(" • ")
                                    if (metaLine.isNotEmpty()) {
                                        Text(
                                            text = metaLine,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlateMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Buttons: Save PDF + Print Now
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onSavePdf,
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("barcode_save_pdf_btn")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = OnSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Save PDF",
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            onClick = onPrintNow,
                            shape = RoundedCornerShape(10.dp),
                            color = HeroRoyalPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("barcode_print_now_btn")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Print,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Print Labels",
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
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

@Composable
private fun LabelPrintSettingsDialog(
    config: BarcodePrintConfig,
    onUpdate: (BarcodePrintConfig) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Label Print Settings",
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = SlateLight,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onDismiss)
                    )
                }

                Text(
                    text = "PAPER & STICKER FORMAT",
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateLight
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabelPaperPreset.entries.forEach { preset ->
                        val active = config.preset == preset
                        Surface(
                            onClick = { onUpdate(config.copy(preset = preset)) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) BlueSoftBg else SlateBg,
                            border = BorderStroke(1.dp, if (active) Secondary else SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = preset.label,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) HeroRoyalPrimary else OnSurface
                                )
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))

                SettingToggleRow("Show Company Name", config.showCompanyName) {
                    onUpdate(config.copy(showCompanyName = it))
                }
                SettingToggleRow("Show MRP / Selling Price", config.showPrice) {
                    onUpdate(config.copy(showPrice = it))
                }
                SettingToggleRow("Show SKU Code", config.showSku) {
                    onUpdate(config.copy(showSku = it))
                }

                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    color = HeroRoyalPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Done",
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            color = OnSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = HeroRoyalPrimary)
        )
    }
}
