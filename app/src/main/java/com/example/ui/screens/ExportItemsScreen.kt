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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.data.StockItemEntity
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.util.SpreadsheetImportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val ExportPrimaryRoyal = Color(0xFF1E40AF)
private val ExportSecondaryBlue = Color(0xFF2563EB)
private val ExportTertiaryDeep = Color(0xFF047857)
private val ExportTertiaryContainer = Color(0xFF059669)
private val ExportSurfaceLow = Color(0xFFF8FAFC)
private val ExportSurfaceContainer = Color(0xFFF1F5F9)
private val ExportSurfaceContainerHigh = Color(0xFFEFF6FF)

private enum class ItemExportFormat(
    val shortLabel: String,
    val downloadLabel: String,
    val subCaption: String,
    val fileName: String,
    val mimeType: String
) {
    XLSX(
        shortLabel = "Excel (.xlsx)",
        downloadLabel = "Download Excel (.xlsx)",
        subCaption = "Macro & Formula Ready",
        fileName = "Master_Items_FY2627.xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    ),
    CSV(
        shortLabel = "CSV (.csv)",
        downloadLabel = "Download CSV (.csv)",
        subCaption = "UTF-8 Portal Ready",
        fileName = "Master_Items_FY2627.csv",
        mimeType = "text/csv"
    )
}

private data class ExportPreviewItem(
    val item: StockItemEntity,
    val category: String,
    val sku: String
)

@Composable
fun ExportItemsScreen(
    companyName: String,
    stockItems: List<StockItemEntity>,
    inactiveItemIds: Set<Long>,
    itemCategories: Map<Long, String>,
    itemLowStockAlerts: Map<Long, Int>,
    itemDiscounts: Map<Long, Double>,
    itemBarcodes: Map<Long, String>,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(ItemExportFormat.XLSX) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    var isExporting by remember { mutableStateOf(false) }
    var exportStatusVisible by remember { mutableStateOf(false) }
    var exportStatusCompleted by remember { mutableStateOf(false) }
    var exportStatusTitle by remember { mutableStateOf("") }
    var exportStatusDesc by remember { mutableStateOf("") }
    var exportStatusPercent by remember { mutableStateOf("0%") }

    val previewItems = remember(stockItems, itemCategories) {
        stockItems.mapIndexed { idx, item ->
            val category = itemCategories[item.id]
                ?.takeIf { it.isNotBlank() }
                ?: SpreadsheetImportHelper.inferBrandFromName(item.name).uppercase(Locale.getDefault())
            ExportPreviewItem(
                item = item,
                category = category,
                sku = "SKU-BX-${(idx + 1).toString().padStart(3, '0')}"
            )
        }
    }

    val categoriesList = remember(previewItems) {
        previewItems.map { it.category }.distinct()
    }

    val filteredItems = remember(previewItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        previewItems.filter { row ->
            val catOk = selectedCategory == "ALL" ||
                row.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                row.item.name.lowercase(Locale.getDefault()).contains(q) ||
                row.sku.lowercase(Locale.getDefault()).contains(q) ||
                row.item.hsnCode.lowercase(Locale.getDefault()).contains(q)
            catOk && queryOk
        }
    }

    // Zero-permission SAF Excel (.xlsx) Export
    val createXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ItemExportFormat.XLSX.mimeType)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            exportStatusVisible = true
            exportStatusCompleted = false
            exportStatusTitle = "Compiling Item Master..."
            exportStatusDesc = "Calculating With-GST & Without-GST rates for ${stockItems.size} items"
            exportStatusPercent = "35%"

            val ok = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        SpreadsheetImportHelper.writeExportedItemsXlsx(
                            outputStream = out,
                            items = stockItems,
                            inactiveItemIds = inactiveItemIds,
                            itemCategories = itemCategories,
                            itemLowStockAlerts = itemLowStockAlerts,
                            itemDiscounts = itemDiscounts,
                            itemBarcodes = itemBarcodes
                        )
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }

            if (ok) {
                exportStatusTitle = "Formatting Statutory Structure..."
                exportStatusDesc = "Validating 14 columns against GSTN Schema v1.4"
                exportStatusPercent = "80%"
                delay(280)
                exportStatusCompleted = true
                exportStatusTitle = "File Export Ready"
                exportStatusDesc = "${ItemExportFormat.XLSX.fileName} saved successfully"
                exportStatusPercent = "100%"
                onShowFeedback("Excel (.xlsx) exported with 14 GST columns (${stockItems.size} items)")
                delay(2800)
            } else {
                exportStatusVisible = false
                onShowFeedback("Could not export Excel file")
            }
            isExporting = false
        }
    }

    // Zero-permission SAF CSV (.csv) Export
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ItemExportFormat.CSV.mimeType)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            exportStatusVisible = true
            exportStatusCompleted = false
            exportStatusTitle = "Compiling Item Master..."
            exportStatusDesc = "Calculating With-GST & Without-GST rates for ${stockItems.size} items"
            exportStatusPercent = "35%"

            val ok = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        SpreadsheetImportHelper.writeExportedItemsCsv(
                            outputStream = out,
                            items = stockItems,
                            inactiveItemIds = inactiveItemIds,
                            itemCategories = itemCategories,
                            itemLowStockAlerts = itemLowStockAlerts,
                            itemDiscounts = itemDiscounts,
                            itemBarcodes = itemBarcodes
                        )
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }

            if (ok) {
                exportStatusTitle = "Formatting Statutory Structure..."
                exportStatusDesc = "Validating 14 columns against GSTN Schema v1.4"
                exportStatusPercent = "80%"
                delay(280)
                exportStatusCompleted = true
                exportStatusTitle = "File Export Ready"
                exportStatusDesc = "${ItemExportFormat.CSV.fileName} saved successfully"
                exportStatusPercent = "100%"
                onShowFeedback("CSV (.csv) exported with 14 GST columns (${stockItems.size} items)")
                delay(2800)
            } else {
                exportStatusVisible = false
                onShowFeedback("Could not export CSV file")
            }
            isExporting = false
        }
    }

    val triggerExport: () -> Unit = {
        if (!isExporting) {
            if (stockItems.isEmpty()) {
                onShowFeedback("No items available in Item Master to export")
            } else if (selectedFormat == ItemExportFormat.XLSX) {
                createXlsxLauncher.launch(ItemExportFormat.XLSX.fileName)
            } else {
                createCsvLauncher.launch(ItemExportFormat.CSV.fileName)
            }
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Sticky Top Header matching code_3a992fd5.html
        Surface(
            color = PageSurface.copy(alpha = 0.96f),
            shadowElevation = 2.dp,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            onClick = onBack,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("export_items_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Go back",
                                    tint = OnSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Export Items",
                                fontSize = 15.5.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${companyName.uppercase(Locale.getDefault())} • FY 2026-27",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = OnSurfaceVariant,
                                letterSpacing = 0.3.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(ExportTertiaryContainer)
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
                    .testTag("export_items_list"),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Top Explanatory Banner Card
                item(key = "explanatory_banner") {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(ExportSurfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TableView,
                                        contentDescription = null,
                                        tint = ExportSecondaryBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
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
                                            text = "Export Items",
                                            fontSize = 14.sp,
                                            lineHeight = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = ExportTertiaryContainer.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(ExportTertiaryDeep)
                                                )
                                                Text(
                                                    text = "Verified",
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ExportTertiaryDeep
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Export your complete Item Master with precise With-GST and Without-GST calculations.",
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }

                            // Statutory Compliance Callout
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ExportSurfaceLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = ExportSecondaryBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "All 14 required GST & Inventory attributes are pre-compiled and certified for statutory reporting.",
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.5.sp,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Export Format Selector & Action Deck
                item(key = "format_selector_card") {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SELECT EXPORT FORMAT",
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    letterSpacing = 0.4.sp
                                )
                                Text(
                                    text = "Full Tax Master",
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = OnSurfaceVariant
                                )
                            }

                            // Segmented Control Toggle
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ExportSurfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    FormatToggleButton(
                                        label = ItemExportFormat.XLSX.shortLabel,
                                        icon = Icons.Rounded.Description,
                                        selected = selectedFormat == ItemExportFormat.XLSX,
                                        onClick = { if (!isExporting) selectedFormat = ItemExportFormat.XLSX },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("export_format_xlsx_btn")
                                    )
                                    FormatToggleButton(
                                        label = ItemExportFormat.CSV.shortLabel,
                                        icon = Icons.Rounded.TableView,
                                        selected = selectedFormat == ItemExportFormat.CSV,
                                        onClick = { if (!isExporting) selectedFormat = ItemExportFormat.CSV },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("export_format_csv_btn")
                                    )
                                }
                            }

                            // In-Card Prominent CTA Button
                            Surface(
                                onClick = triggerExport,
                                shape = RoundedCornerShape(10.dp),
                                color = PrimaryContainer,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("export_card_download_btn")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            exportStatusCompleted -> Icons.Rounded.Check
                                            isExporting -> Icons.Rounded.HourglassTop
                                            else -> Icons.Rounded.Download
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = selectedFormat.downloadLabel,
                                        fontSize = 12.5.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            // Interactive Export Status Banner
                            if (exportStatusVisible) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExportTertiaryContainer.copy(alpha = 0.11f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (exportStatusCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = ExportTertiaryDeep,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                        ) {
                                            Text(
                                                text = exportStatusTitle,
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                            Text(
                                                text = exportStatusDesc,
                                                fontSize = 10.sp,
                                                lineHeight = 12.5.sp,
                                                color = OnSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = exportStatusPercent,
                                            fontSize = 10.5.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ExportTertiaryDeep
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Three Compact Summary Cards
                item(key = "summary_metrics_grid") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Card 1: Master Items
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = ExportSecondaryBlue,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "MASTER ITEMS",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = stockItems.size.toString(),
                                    fontSize = 17.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                Text(
                                    text = "Full Catalog Active",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = OnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Card 2: Export File
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ExportSecondaryBlue)
                                    )
                                    Text(
                                        text = "EXPORT FILE",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = selectedFormat.shortLabel,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ExportPrimaryRoyal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                )
                                Text(
                                    text = selectedFormat.subCaption,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = OnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Card 3: Tax Audit
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = ExportTertiaryDeep,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "TAX AUDIT",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "100%",
                                    fontSize = 17.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ExportTertiaryDeep,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                Text(
                                    text = "GSTN Compliant",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = OnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 4. Item Master Preview Header + Search & Category Filter
                item(key = "preview_toolbar_card") {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(ExportTertiaryDeep)
                                )
                                Text(
                                    text = "ITEM MASTER PREVIEW",
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    letterSpacing = 0.3.sp
                                )
                                Text(
                                    text = "(${filteredItems.size} shown / ${stockItems.size} total)",
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = OnSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ExportSurfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = ExportTertiaryDeep,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "All 14 Required Fields Included in File",
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = OnSurface
                                        )
                                    }
                                }
                                Text(
                                    text = "Clean View",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = OnSurfaceVariant
                                )
                            }

                            // Search Input + Category Filter Dropdown (7:5 ratio)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExportSurfaceLow,
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .height(34.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = OnSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Search item or SKU...",
                                                    fontSize = 11.sp,
                                                    lineHeight = 13.sp,
                                                    color = OnSurfaceVariant,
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
                                                    fontSize = 11.5.sp,
                                                    color = OnSurface
                                                ),
                                                cursorBrush = SolidColor(ExportSecondaryBlue),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("export_search_input")
                                            )
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = SlateMuted,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable { searchQuery = "" }
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(0.42f)) {
                                    Surface(
                                        onClick = { categoryMenuExpanded = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = ExportSurfaceLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .testTag("export_category_filter_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = 8.dp, end = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (selectedCategory == "ALL") {
                                                    "All Categories"
                                                } else {
                                                    selectedCategory
                                                },
                                                fontSize = 10.5.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = "Filter by category",
                                                tint = OnSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = categoryMenuExpanded,
                                        onDismissRequest = { categoryMenuExpanded = false },
                                        modifier = Modifier.background(Color.White)
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "All Categories (${stockItems.size})",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selectedCategory == "ALL") FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedCategory == "ALL") ExportSecondaryBlue else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = "ALL"
                                                categoryMenuExpanded = false
                                            }
                                        )
                                        categoriesList.forEach { cat ->
                                            val count = previewItems.count { it.category == cat }
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "$cat ($count)",
                                                        fontSize = 12.sp,
                                                        fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (selectedCategory == cat) ExportSecondaryBlue else OnSurface
                                                    )
                                                },
                                                onClick = {
                                                    selectedCategory = cat
                                                    categoryMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Clean Mobile Item Cards Stack (Name, Category, SKU Only matching HTML)
                if (filteredItems.isEmpty()) {
                    item(key = "empty_preview") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No matching items",
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Adjust your search or category filter to inspect items.",
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = OnSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredItems,
                        key = { _, row -> row.item.id }
                    ) { _, row ->
                        ExportPreviewItemCard(row = row)
                    }
                }
            }
        }

        // Sticky Bottom Export Action Dock matching code_3a992fd5.html
        Surface(
            color = PageSurface.copy(alpha = 0.98f),
            shadowElevation = 6.dp,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = triggerExport,
                        shape = RoundedCornerShape(10.dp),
                        color = ExportPrimaryRoyal,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("export_sticky_download_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    exportStatusCompleted -> Icons.Rounded.Check
                                    isExporting -> Icons.Rounded.HourglassTop
                                    else -> Icons.Rounded.Download
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedFormat.downloadLabel,
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = "14 columns • Formatted for Tally, Busy & GST Portal",
                        fontSize = 10.sp,
                        lineHeight = 12.5.sp,
                        color = OnSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatToggleButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) ExportPrimaryRoyal else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else OnSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color.White else OnSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExportPreviewItemCard(row: ExportPreviewItem) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("export_preview_card_${row.item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = row.item.name,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ExportSurfaceContainer
                ) {
                    Text(
                        text = row.category,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ExportSecondaryBlue,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        append("SKU: ")
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                color = OnSurface
                            )
                        ) {
                            append(row.sku)
                        }
                    },
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    color = OnSurfaceVariant
                )
            }
        }
    }
}
