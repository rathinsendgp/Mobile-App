package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockItemEntity
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.BlueTileBg
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.util.ImportItemRow
import com.example.util.SpreadsheetImportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class ImportItemMode { SPREADSHEET, BARCODE_FAST }
private enum class ImportItemFilter { ALL, NEW, UPDATES }

@Composable
fun ImportItemsScreen(
    companyName: String,
    existingItems: List<StockItemEntity>,
    onBack: () -> Unit,
    onCommitImport: (List<ImportItemRow>) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeMode by remember { mutableStateOf(ImportItemMode.SPREADSHEET) }
    var guidelinesExpanded by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    var activeFileName by remember { mutableStateOf<String?>(null) }
    var previewRows by remember { mutableStateOf<List<ImportItemRow>>(emptyList()) }

    var selectedFilter by remember { mutableStateOf(ImportItemFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    // Barcode Fast inline entry state (zero bogus auto-fill)
    var fastBarcode by remember { mutableStateOf("") }
    var fastName by remember { mutableStateOf("") }
    var fastSalePrice by remember { mutableStateOf("") }
    var fastHsn by remember { mutableStateOf("") }
    var fastGst by remember { mutableStateOf(0) }
    var fastStock by remember { mutableStateOf("") }

    // Storage Access Framework: Open Excel / CSV file (zero storage permissions)
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val resolvedName = withContext(Dispatchers.IO) {
                    SpreadsheetImportHelper.resolveDisplayName(context.contentResolver, uri)
                }
                val parsed = withContext(Dispatchers.IO) {
                    SpreadsheetImportHelper.parseItemsFromUri(
                        contentResolver = context.contentResolver,
                        uri = uri,
                        fileName = resolvedName,
                        existingItems = existingItems
                    )
                }
                if (parsed.isEmpty()) {
                    onShowFeedback("No valid item rows found in $resolvedName")
                } else {
                    activeFileName = resolvedName
                    previewRows = parsed
                    selectedFilter = ImportItemFilter.ALL
                    onShowFeedback("Loaded ${parsed.size} item(s) from $resolvedName")
                }
            }
        }
    }

    // Storage Access Framework: Save Excel (.xlsx) Template
    val saveXlsxTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SpreadsheetImportHelper.writeItemsXlsxTemplate(out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onShowFeedback(
                    if (ok) "Excel template (.xlsx) saved successfully"
                    else "Could not save Excel template"
                )
            }
        }
    }

    // Storage Access Framework: Save CSV Template
    val saveCsvTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SpreadsheetImportHelper.writeItemsCsvTemplate(out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onShowFeedback(
                    if (ok) "CSV template saved successfully"
                    else "Could not save CSV template"
                )
            }
        }
    }

    val totalCount = previewRows.size
    val newCount = remember(previewRows) { previewRows.count { !it.isUpdate } }
    val updateCount = remember(previewRows) { previewRows.count { it.isUpdate } }

    val filteredRows = remember(previewRows, selectedFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        previewRows.filter { row ->
            val filterOk = when (selectedFilter) {
                ImportItemFilter.ALL -> true
                ImportItemFilter.NEW -> !row.isUpdate
                ImportItemFilter.UPDATES -> row.isUpdate
            }
            val queryOk = q.isEmpty() ||
                row.name.lowercase(Locale.getDefault()).contains(q) ||
                row.sku.lowercase(Locale.getDefault()).contains(q) ||
                row.category.lowercase(Locale.getDefault()).contains(q) ||
                row.hsnCode.lowercase(Locale.getDefault()).contains(q)
            filterOk && queryOk
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Top Navigation Header + Source Mode Selector Tabs
        Surface(
            color = PageSurface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            onClick = onBack,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("import_items_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Go back",
                                    tint = OnSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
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
                                    text = "Import Items",
                                    fontSize = 15.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = BlueSoftBg,
                                    border = BorderStroke(1.dp, BlueSoftBorder)
                                ) {
                                    Text(
                                        text = "ITEM MASTER",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryContainer,
                                        letterSpacing = 0.4.sp,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = companyName.uppercase(Locale.getDefault()),
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                color = SlateLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { menuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("import_items_options_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    tint = OnSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Download Excel Template (.xlsx)", fontSize = 12.5.sp) },
                                onClick = {
                                    menuExpanded = false
                                    saveXlsxTemplateLauncher.launch("BuildX_Item_Master_Template.xlsx")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Download CSV Template", fontSize = 12.5.sp) },
                                onClick = {
                                    menuExpanded = false
                                    saveCsvTemplateLauncher.launch("BuildX_Item_Master_Template.csv")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Preview Queue", fontSize = 12.5.sp, color = Error) },
                                onClick = {
                                    menuExpanded = false
                                    previewRows = emptyList()
                                    activeFileName = null
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

                // Quick Mode Source Selector Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImportModeTabButton(
                        label = "Spreadsheet (Excel)",
                        icon = Icons.Rounded.Description,
                        selected = activeMode == ImportItemMode.SPREADSHEET,
                        testTag = "import_items_mode_spreadsheet",
                        onClick = { activeMode = ImportItemMode.SPREADSHEET },
                        modifier = Modifier.weight(1f)
                    )
                    ImportModeTabButton(
                        label = "Barcode Fast",
                        icon = Icons.Rounded.QrCodeScanner,
                        selected = activeMode == ImportItemMode.BARCODE_FAST,
                        testTag = "import_items_mode_barcode",
                        onClick = { activeMode = ImportItemMode.BARCODE_FAST },
                        modifier = Modifier.weight(1f)
                    )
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
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("import_items_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section 1: Upload Card OR Barcode Fast Quick Add Card
                item(key = "source_card") {
                    if (activeMode == ImportItemMode.SPREADSHEET) {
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
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                // Dashed Upload Dropzone
                                val dashColor = BlueSoftBorder
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BlueSoftBg.copy(alpha = 0.55f))
                                        .drawBehind {
                                            drawRoundRect(
                                                color = dashColor,
                                                cornerRadius = CornerRadius(10.dp.toPx()),
                                                style = Stroke(
                                                    width = 1.6.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                                )
                                            )
                                        }
                                        .clickable {
                                            openFileLauncher.launch(
                                                arrayOf(
                                                    "text/csv",
                                                    "text/comma-separated-values",
                                                    "text/plain",
                                                    "application/vnd.ms-excel",
                                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                    "*/*"
                                                )
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(BlueTileBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudUpload,
                                            contentDescription = null,
                                            tint = PrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = "Upload Excel / CSV Spreadsheet",
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = "Supports .xlsx, .xls, .csv files",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = SlateLight
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Primary,
                                        shadowElevation = 1.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                openFileLauncher.launch(
                                                    arrayOf(
                                                        "text/csv",
                                                        "text/comma-separated-values",
                                                        "text/plain",
                                                        "application/vnd.ms-excel",
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                        "*/*"
                                                    )
                                                )
                                            }
                                            .testTag("import_items_select_file_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Upload,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Select & Upload File",
                                                fontSize = 12.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                // Active Loaded File Banner
                                activeFileName?.let { loadedName ->
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = ReceivableBg,
                                        border = BorderStroke(1.dp, ReceivableBadgeBg),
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
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = ReceivableSubText,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = loadedName,
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ReceivableText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove active file",
                                                tint = SlateLight,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        activeFileName = null
                                                        previewRows = emptyList()
                                                    }
                                                    .padding(2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Barcode Fast Quick-Queue Card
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(BlueSoftBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCodeScanner,
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Fast Barcode / SKU Entry",
                                            fontSize = 12.5.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = "Queue new or updated items rapidly before committing",
                                            fontSize = 10.5.sp,
                                            lineHeight = 13.sp,
                                            color = SlateLight
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CompactImportInput(
                                        value = fastBarcode,
                                        onValueChange = { fastBarcode = it },
                                        placeholder = "Barcode / SKU (e.g. SKU-901)",
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactImportInput(
                                        value = fastHsn,
                                        onValueChange = { fastHsn = it },
                                        placeholder = "HSN Code",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.width(105.dp)
                                    )
                                }

                                CompactImportInput(
                                    value = fastName,
                                    onValueChange = { fastName = it },
                                    placeholder = "Item Name (Mandatory)",
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CompactImportInput(
                                        value = fastSalePrice,
                                        onValueChange = { fastSalePrice = it },
                                        placeholder = "Sale Price (₹)",
                                        keyboardType = KeyboardType.Decimal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactImportInput(
                                        value = fastStock,
                                        onValueChange = { fastStock = it },
                                        placeholder = "Qty",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.width(72.dp)
                                    )
                                    // GST slab selector cycle button
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BlueSoftBg,
                                        border = BorderStroke(1.dp, BlueSoftBorder),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val slabs = listOf(0, 5, 12, 18, 28)
                                                val nextIdx = (slabs.indexOf(fastGst) + 1) % slabs.size
                                                fastGst = slabs[nextIdx]
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "GST $fastGst%",
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Primary
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val trimmed = fastName.trim()
                                            if (trimmed.isEmpty()) {
                                                onShowFeedback("Please enter an Item Name")
                                                return@clickable
                                            }
                                            val price = fastSalePrice.trim().toDoubleOrNull() ?: 0.0
                                            val qty = fastStock.trim().toIntOrNull() ?: 0
                                            val matched = existingItems.any {
                                                it.name.equals(trimmed, ignoreCase = true)
                                            }
                                            val row = ImportItemRow(
                                                rowId = System.currentTimeMillis(),
                                                name = trimmed,
                                                category = "General",
                                                itemType = "GOODS",
                                                hsnCode = fastHsn.trim(),
                                                unit = "PCS",
                                                mrp = price,
                                                salePrice = price,
                                                purchasePrice = 0.0,
                                                gstRate = fastGst,
                                                sku = fastBarcode.trim(),
                                                openingStock = qty.coerceAtLeast(0),
                                                isUpdate = matched,
                                                barcode = fastBarcode.trim()
                                            )
                                            previewRows = listOf(row) + previewRows
                                            fastBarcode = ""
                                            fastName = ""
                                            fastSalePrice = ""
                                            onShowFeedback("Added \"$trimmed\" to import queue")
                                        }
                                        .testTag("barcode_fast_add_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Add to Import Queue",
                                            fontSize = 12.sp,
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

                // Section 2: Collapsible Import Guidelines & Template Card
                item(key = "guidelines_card") {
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
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { guidelinesExpanded = !guidelinesExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(BlueTileBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = PrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = "Import Guidelines & Template",
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                }
                                Icon(
                                    imageVector = if (guidelinesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle guidelines",
                                    tint = SlateLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = guidelinesExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                                    GuidelineBullet(
                                        boldPrefix = "Required Columns: ",
                                        body = "Item Name (Mandatory), Sale Price, Unit (Defaults to PCS)."
                                    )
                                    GuidelineBullet(
                                        boldPrefix = "Supported GST Slabs: ",
                                        body = "0%, 5%, 12%, 18%, 28% automatically validated."
                                    )
                                    GuidelineBullet(
                                        boldPrefix = "Duplicate Rule: ",
                                        body = "Existing items matching Barcode, SKU, or Name update safely."
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TemplateDownloadMiniButton(
                                            label = "Template (.xlsx)",
                                            icon = Icons.Rounded.Download,
                                            testTag = "import_items_dl_xlsx",
                                            onClick = {
                                                saveXlsxTemplateLauncher.launch("BuildX_Item_Master_Template.xlsx")
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TemplateDownloadMiniButton(
                                            label = "CSV Template",
                                            icon = Icons.Rounded.Download,
                                            testTag = "import_items_dl_csv",
                                            onClick = {
                                                saveCsvTemplateLauncher.launch("BuildX_Item_Master_Template.csv")
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 3: Preview Header, Filter Chips & Search Bar
                item(key = "preview_controls") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preview Items for Import",
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "$totalCount Total Rows",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = SlateLight
                            )
                        }

                        // Filter Pill Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImportFilterPill(
                                label = "All ($totalCount)",
                                selected = selectedFilter == ImportItemFilter.ALL,
                                accentTextColor = OnSurfaceVariant,
                                onClick = { selectedFilter = ImportItemFilter.ALL }
                            )
                            ImportFilterPill(
                                label = "New ($newCount)",
                                selected = selectedFilter == ImportItemFilter.NEW,
                                accentTextColor = ReceivableText,
                                onClick = { selectedFilter = ImportItemFilter.NEW }
                            )
                            ImportFilterPill(
                                label = "Updates ($updateCount)",
                                selected = selectedFilter == ImportItemFilter.UPDATES,
                                accentTextColor = PrimaryContainer,
                                onClick = { selectedFilter = ImportItemFilter.UPDATES }
                            )
                        }

                        // Search Bar
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White,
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
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search preview items or SKU...",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            color = SlateLight
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            color = OnSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("import_items_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = SlateMuted,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 4: Compact Preview Item Cards Feed
                if (filteredRows.isEmpty()) {
                    item(key = "empty_preview") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No items in import preview",
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Upload an Excel/CSV file above or switch to Barcode Fast to queue items.",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = SlateLight,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredRows, key = { it.rowId }) { row ->
                        ImportItemPreviewCard(
                            row = row,
                            onDelete = {
                                previewRows = previewRows.filterNot { it.rowId == row.rowId }
                            }
                        )
                    }
                    item(key = "summary_footer") {
                        Text(
                            text = "Showing ${filteredRows.size} of $totalCount preview rows • $totalCount item(s) ready to sync",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = SlateLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Sticky Bottom Action Dock: Clear All + Commit & Import
        Surface(
            color = Color.White,
            shadowElevation = 6.dp,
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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            previewRows = emptyList()
                            activeFileName = null
                            onShowFeedback("Import preview cleared")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("import_items_clear_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Clear All",
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (previewRows.isEmpty()) {
                                onShowFeedback("Select an Excel/CSV file first")
                            } else {
                                val validRows = previewRows.filter { it.validationError == null }
                                val invalidCount = previewRows.size - validRows.size
                                if (validRows.isEmpty()) {
                                    onShowFeedback("Cannot import: all $invalidCount row(s) have validation errors")
                                } else {
                                    if (invalidCount > 0) {
                                        onShowFeedback("Skipped $invalidCount invalid row(s); importing ${validRows.size} valid item(s)")
                                    }
                                    onCommitImport(validRows)
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (previewRows.isNotEmpty()) Primary else SlateLight,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("import_items_commit_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Commit & Import ($totalCount Items)",
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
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
}

@Composable
private fun ImportModeTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Primary else Color.White,
        border = if (selected) null else BorderStroke(1.dp, SlateBorder),
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .height(36.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BlueSoftBorder else SlateLight,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuidelineBullet(boldPrefix: String, body: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "✓",
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ReceivableSubText
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurfaceVariant)) {
                    append(boldPrefix)
                }
                withStyle(SpanStyle(color = SlateMuted)) {
                    append(body)
                }
            },
            fontSize = 11.5.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun TemplateDownloadMiniButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = SlateBg,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
            .height(36.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SlateMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = OnSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ImportFilterPill(
    label: String,
    selected: Boolean,
    accentTextColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) Primary else Color.White,
        border = if (selected) null else BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) Color.White else accentTextColor,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ImportItemPreviewCard(
    row: ImportItemRow,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_item_card_${row.rowId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Header Row: Name + GOODS Badge + Delete Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = row.name,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text(
                            text = row.itemType,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateMuted,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDelete)
                        .testTag("delete_import_item_${row.rowId}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove item from preview",
                        tint = SlateLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Category / HSN / Unit line
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = SlateLight)) { append("${row.category} • HSN: ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)) { append(row.hsnCode) }
                    withStyle(SpanStyle(color = SlateLight)) { append(" • Unit: ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)) { append(row.unit) }
                },
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // 4-Column Compact Metrics Grid
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricMiniCol("MRP", formatPlainRupee(row.mrp), OnSurface, Modifier.weight(1f))
                    MetricMiniCol("Sale (Incl.)", formatPlainRupee(row.salePrice), ReceivableText, Modifier.weight(1f))
                    MetricMiniCol("Purchase", formatPlainRupee(row.purchasePrice), OnSurface, Modifier.weight(1f))
                    MetricMiniCol("GST %", "${row.gstRate}%", PrimaryContainer, Modifier.weight(1f))
                }
            }

            // Footer Row: SKU + Stock & UPDATE/NEW badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = SlateLight)) { append("SKU: ") }
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = OnSurface)) { append(row.sku) }
                        withStyle(SpanStyle(color = SlateLight)) { append(" • Stock: ${row.openingStock}") }
                    },
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (row.isUpdate) {
                    Surface(
                        shape = CircleShape,
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "UPDATE",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryContainer
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = ReceivableBg,
                        border = BorderStroke(1.dp, ReceivableBadgeBg)
                    ) {
                        Text(
                            text = "NEW",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = ReceivableText,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCol(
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
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = SlateLight,
            maxLines = 1
        )
        Text(
            text = value,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactImportInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateBg,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier.height(36.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = SlateLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                cursorBrush = SolidColor(Secondary),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = OnSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatPlainRupee(amount: Double): String =
    String.format(Locale.ENGLISH, "₹%.2f", amount)
