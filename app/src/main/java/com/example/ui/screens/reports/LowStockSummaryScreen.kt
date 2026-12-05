package com.example.ui.screens.reports

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val LowStockAmberBg = Color(0xFFFFFBEB)
private val LowStockAmberBorder = Color(0xFFFDE68A)
private val LowStockAmberDark = Color(0xFFB45309)
private val LowStockRoseBorder = Color(0xFFFECACA)

private enum class LowStockFilterBucket(val label: String) {
    ALL("All Low Stock"),
    ZERO_OR_NEG("Out / Negative"),
    BELOW_BUFFER("Below Buffer")
}

private data class LowStockProductRow(
    val id: Long,
    val name: String,
    val category: String,
    val hsnCode: String,
    val unit: String,
    val gstRate: Int,
    val purchaseRate: Double,
    val saleRate: Double,
    val currentQty: Int,
    val minReorderQty: Int
) {
    val stockValue: Double get() = (currentQty.coerceAtLeast(0)) * purchaseRate
    val deficitUnits: Int get() = (minReorderQty - currentQty).coerceAtLeast(0)
    val estReplenishCost: Double get() = deficitUnits * purchaseRate
    val statusBadge: String
        get() = when {
            currentQty < 0 -> "Negative Stock"
            currentQty == 0 -> "Out of Stock"
            else -> "Low Stock"
        }
}

private data class LowStockComputed(
    val companyName: String,
    val periodLabel: String,
    val rows: List<LowStockProductRow>,
    val categories: List<String>
)

private fun computeLowStockSummary(
    uiState: BuildXUiState,
    periodLabel: String
): LowStockComputed {
    val company = uiState.activeCompany
    val activeItems = uiState.stockItems.filterNot { it.id in uiState.inactiveItemIds }

    val lowRows = activeItems.mapNotNull { item ->
        val minReorder = (uiState.itemLowStockAlerts[item.id] ?: 10).coerceAtLeast(1)
        if (item.quantity > minReorder) return@mapNotNull null

        val category = uiState.itemCategories[item.id]?.takeIf { it.isNotBlank() } ?: "General"
        val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
        val purchaseRate = item.purchasePrice.takeIf { it > 0.0 } ?: item.salePrice.coerceAtLeast(0.0)
        LowStockProductRow(
            id = item.id,
            name = item.name,
            category = category,
            hsnCode = item.hsnCode.ifBlank { "—" },
            unit = unit,
            gstRate = item.gstRate,
            purchaseRate = purchaseRate,
            saleRate = item.salePrice,
            currentQty = item.quantity,
            minReorderQty = minReorder
        )
    }.sortedWith(compareBy<LowStockProductRow> { it.currentQty }.thenByDescending { it.deficitUnits })

    val allCats = (uiState.itemCategories.values + lowRows.map { it.category })
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()

    return LowStockComputed(
        companyName = company.name,
        periodLabel = periodLabel,
        rows = lowRows,
        categories = listOf("All Categories") + allCats
    )
}

private fun buildLowStockExportPayload(
    data: LowStockComputed,
    rows: List<LowStockProductRow>
): ReportExportPayload {
    val negCount = rows.count { it.currentQty < 0 }
    val deficitUnits = rows.sumOf { it.deficitUnits }
    val atRiskVal = rows.sumOf { it.stockValue }
    return ReportExportPayload(
        title = "Low Stock Summary Report",
        subtitle = "${data.companyName} • ${data.periodLabel} • Real-time Reorder Buffer",
        companyName = data.companyName,
        fyLabel = "FY 2026-27",
        periodLabel = data.periodLabel,
        kpiPairs = listOf(
            "Low Stock Items" to "${rows.size} Items",
            "Negative Stock" to "$negCount Items",
            "Buffer Deficit" to "$deficitUnits PCS",
            "At-Risk Valuation" to formatInrExact(atRiskVal)
        ),
        headers = listOf("Product Name", "Category", "Purchase Rate", "Sale Rate", "Current", "Min Reorder", "Deficit", "Stock Value", "Status"),
        rows = rows.map { r ->
            listOf(
                r.name,
                r.category,
                formatInrExact(r.purchaseRate),
                formatInrExact(r.saleRate),
                "${r.currentQty} ${r.unit}",
                "${r.minReorderQty} ${r.unit}",
                "${r.deficitUnits} ${r.unit}",
                formatInrExact(r.stockValue),
                r.statusBadge
            )
        }
    )
}

@Composable
fun LowStockSummaryScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("This Month") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var selectedBucket by remember { mutableStateOf(LowStockFilterBucket.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    val expandedIds = remember { mutableStateMapOf<Long, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.itemLowStockAlerts,
        uiState.itemBarcodes,
        uiState.vouchers,
        uiState.parties,
        selectedPeriod
    ) {
        computeLowStockSummary(uiState, selectedPeriod)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, selectedCategory, selectedBucket, queryLower) {
        computed.rows.filter { r ->
            val matchesCat = selectedCategory == "All Categories" || r.category.equals(selectedCategory, ignoreCase = true)
            val matchesBucket = when (selectedBucket) {
                LowStockFilterBucket.ALL -> true
                LowStockFilterBucket.ZERO_OR_NEG -> r.currentQty <= 0
                LowStockFilterBucket.BELOW_BUFFER -> r.currentQty > 0 && r.currentQty <= r.minReorderQty
            }
            val matchesSearch = if (queryLower.isEmpty()) true else {
                r.name.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.category.lowercase(Locale.getDefault()).contains(queryLower) ||
                    r.hsnCode.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesBucket && matchesSearch
        }
    }

    val negativeCount = filteredRows.count { it.currentQty < 0 }
    val bufferDeficitUnits = filteredRows.sumOf { it.deficitUnits }
    val atRiskValuation = filteredRows.sumOf { it.stockValue }
    val hasBreaches = filteredRows.isNotEmpty()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildLowStockExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Low Stock Summary PDF saved") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildLowStockExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Low Stock Summary Excel (CSV) exported") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodOptions = listOf("This Month", "Last Month", "This Quarter", "FY 2026-27")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Toolbar
        Surface(
            color = TxCard,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("low_stock_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TxInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Low Stock Summary",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "INVENTORY REPORT • ${filteredRows.size} Reorder Item${if (filteredRows.size == 1) "" else "s"} Required",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4-Action Export Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LowStockExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = LowStockRoseBorder,
                        tag = "low_stock_pdf_btn",
                        onClick = { pdfLauncher.launch("Low_Stock_Summary_$periodSlug.pdf") }
                    )
                    LowStockExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "low_stock_excel_btn",
                        onClick = { excelLauncher.launch("Low_Stock_Summary_$periodSlug.xlsx") }
                    )
                    LowStockExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "low_stock_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Low Stock Summary — ${computed.companyName}")
                                appendLine("Low Stock / Breached Items: ${filteredRows.size}")
                                appendLine("Negative Stock Items: $negativeCount")
                                appendLine("Buffer Deficit Units: $bufferDeficitUnits PCS")
                                append("At-Risk Stock Valuation: ${formatInrExact(atRiskValuation)}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Low Stock Summary Alert")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Low Stock Summary")) }
                                .onFailure { onShowFeedback("No share app available") }
                        }
                    )
                    LowStockExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "low_stock_print_btn",
                        onClick = {
                            printReportPayload(context, buildLowStockExportPayload(computed, filteredRows), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Body
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hero Alert Card (Clean Light Tinted Card)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasBreaches) TxRoseBg else TxEmeraldBg,
                        border = BorderStroke(1.5.dp, if (hasBreaches) LowStockRoseBorder else TxEmeraldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "LOW STOCK ITEMS",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.5.sp,
                                        color = if (hasBreaches) TxRoseDark else TxEmeraldDark
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Text(
                                            text = "${filteredRows.size} Item${if (filteredRows.size == 1) "" else "s"}",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 22.sp,
                                            color = TxInk
                                        )
                                        ReportPillTag(
                                            text = if (hasBreaches) "Critical Breach" else "All Healthy",
                                            bgColor = TxCard,
                                            textColor = if (hasBreaches) TxRoseDark else TxEmeraldDark
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(TxCard),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (hasBreaches) Icons.Rounded.TrendingDown else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (hasBreaches) TxRoseDark else TxEmeraldDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (hasBreaches) {
                                    "Products requiring immediate replenishment at or below minimum buffer reorder point"
                                } else {
                                    "All tracked inventory SKUs are currently above their minimum reorder buffer levels"
                                },
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = TxMuted
                            )
                        }
                    }

                    // 2x2 Secondary KPI Grid (Clean White Cards)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 1: Reorder Breaches
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "REORDER BREACHES",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${filteredRows.size}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        color = TxInk
                                    )
                                    if (hasBreaches) {
                                        ReportPillTag("CRITICAL", TxRoseBg, TxRoseDark)
                                    }
                                }
                                Text(
                                    text = "At or below buffer point",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted
                                )
                            }
                        }

                        // Card 2: At-Risk Valuation
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, LowStockAmberBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AT-RISK VALUATION",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = LowStockAmberDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportPillTag("OFF", LowStockAmberBg, LowStockAmberDark)
                                }
                                Text(
                                    text = formatInrExact(atRiskValuation),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = LowStockAmberDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tied capital in deficit",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Card 3: Stock Status
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "STOCK STATUS",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = if (hasBreaches) "ACTION NEEDED" else "HEALTHY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = if (hasBreaches) TxRoseDark else TxEmeraldDark
                                )
                                Text(
                                    text = if (hasBreaches) "Reorder required immediately" else "No immediate PO needed",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxMuted
                                )
                            }
                        }

                        // Card 4: Low Stock Items Deficit
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxEmeraldBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "LOW STOCK ITEMS",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = TxEmeraldDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportPillTag("DEFICIT", TxEmeraldBg, TxEmeraldDark)
                                }
                                Text(
                                    text = "${filteredRows.size} Items",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = TxEmeraldDark
                                )
                                Text(
                                    text = "Products needing PO release",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = TxEmeraldDark
                                )
                            }
                        }
                    }

                    // 2-Column Date / Period & Product Category Dropdown Row (Above Search)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { periodMenuOpen = true }
                                    .testTag("low_stock_period_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "DATE / PERIOD",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxMuted
                                            )
                                            Text(
                                                text = selectedPeriod,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = "Select period",
                                        tint = TxMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = periodMenuOpen,
                                onDismissRequest = { periodMenuOpen = false }
                            ) {
                                periodOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedPeriod = opt
                                            periodMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedCategory != "All Categories") TxSkyBorder else TxBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { categoryMenuOpen = true }
                                    .testTag("low_stock_category_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "PRODUCT CATEGORY",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxMuted
                                            )
                                            val catText = if (selectedCategory == "All Categories") {
                                                "All (${(computed.categories.size - 1).coerceAtLeast(0)})"
                                            } else selectedCategory
                                            Text(
                                                text = catText,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = "Select category",
                                        tint = TxMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = categoryMenuOpen,
                                onDismissRequest = { categoryMenuOpen = false }
                            ) {
                                computed.categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = {
                                            selectedCategory = cat
                                            categoryMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TxMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search Item Name, SKU, or Category...",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = TxMuted,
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
                                        fontSize = 12.5.sp,
                                        color = TxInk
                                    ),
                                    cursorBrush = SolidColor(TxSky),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("low_stock_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = TxMuted,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    // Filter Pills Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        LowStockFilterBucket.entries.forEach { bucket ->
                            val isActive = selectedBucket == bucket
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isActive) TxEmeraldBg else TxCard,
                                border = BorderStroke(1.dp, if (isActive) TxEmeraldBorder else TxBorder),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedBucket = bucket }
                                    .testTag("low_stock_bucket_${bucket.name.lowercase(Locale.US)}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = bucket.label,
                                        fontFamily = InterFontFamily,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = if (isActive) TxEmeraldDark else TxInk
                                    )
                                }
                            }
                        }
                    }

                    // Section Header: LOW STOCK PRODUCTS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TxEmeraldDark)
                            )
                            Text(
                                text = "LOW STOCK PRODUCTS (${filteredRows.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                letterSpacing = 0.4.sp,
                                color = TxInk
                            )
                        }
                        Text(
                            text = "Immediate Reorder Priority",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted
                        )
                    }
                }
            }

            // Product Cards or All Healthy Empty State
            if (filteredRows.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(TxEmeraldBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = TxEmeraldDark,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "No Low Stock Alerts",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = TxInk
                            )
                            Text(
                                text = "No products fall below their minimum reorder buffer for the selected category or filter.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxMuted,
                                textAlign = TextAlign.Center
                            )
                            if (searchQuery.isNotBlank() || selectedCategory != "All Categories" || selectedBucket != LowStockFilterBucket.ALL) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = TxSkyBg,
                                    border = BorderStroke(1.dp, TxSkyBorder),
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            searchQuery = ""
                                            selectedCategory = "All Categories"
                                            selectedBucket = LowStockFilterBucket.ALL
                                        }
                                        .testTag("low_stock_reset_btn")
                                ) {
                                    Text(
                                        text = "Reset Filters",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TxSkyDark,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredRows, key = { it.id }) { row ->
                    val isExpanded = expandedIds[row.id] == true
                    LowStockProductCard(
                        row = row,
                        isExpanded = isExpanded,
                        onToggle = {
                            if (isExpanded) {
                                expandedIds.clear()
                            } else {
                                expandedIds.clear()
                                expandedIds[row.id] = true
                            }
                        }
                    )
                }
            }

            // Report Total Summary Card (Clean White Card)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(top = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(TxEmeraldDark)
                                )
                                Text(
                                    text = "REPORT TOTAL SUMMARY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.4.sp,
                                    color = TxInk
                                )
                            }
                            Text(
                                text = "${filteredRows.size} Items | ${filteredRows.size} Breaches",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = TxMuted
                            )
                        }

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        LowStockSummaryRow("Total Low Stock Items:", "${filteredRows.size}", TxInk)
                        LowStockSummaryRow("Reorder Breaches:", "${filteredRows.size}", TxInk)
                        LowStockSummaryRow(
                            "Negative Stock Items:",
                            "$negativeCount Item${if (negativeCount == 1) "" else "s"}",
                            if (negativeCount > 0) TxRoseDark else TxInk
                        )
                        LowStockSummaryRow("Buffer Deficit Units:", "$bufferDeficitUnits PCS", TxInk)
                        LowStockSummaryRow("Total At-Risk Valuation:", formatInrExact(atRiskValuation), TxInk)

                        HorizontalDivider(color = TxBorder, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "STOCK STATUS",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TxMuted
                                )
                                Text(
                                    text = if (hasBreaches) "REORDER REQUIRED" else "STOCK HEALTHY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = if (hasBreaches) TxRoseDark else TxEmeraldDark
                                )
                            }
                            ReportPillTag(
                                text = if (hasBreaches) "${filteredRows.size} Critical Items" else "0 Critical Items",
                                bgColor = if (hasBreaches) TxRoseBg else TxEmeraldBg,
                                textColor = if (hasBreaches) TxRoseDark else TxEmeraldDark
                            )
                        }
                    }
                }
            }
        }

        // Sticky Clean Bottom Footer Bar
        Surface(
            color = TxCard,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmeraldDark)
                        )
                        Text(
                            text = "Calculated on Real-time Reorder Buffer Point",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val allExpanded = filteredRows.isNotEmpty() && filteredRows.all { expandedIds[it.id] == true }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val next = !allExpanded
                                filteredRows.forEach { expandedIds[it.id] = next }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("low_stock_detailed_breakdown_btn")
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse" else "Detailed Breakdown",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TxEmeraldDark
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TxEmeraldDark,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockProductCard(
    row: LowStockProductRow,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .testTag("low_stock_card_${row.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = row.name.uppercase(Locale.getDefault()),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = TxInk
            )

            // 4-Column Metric Grid
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LowStockMatrixCell("PURCHASE", formatInrExact(row.purchaseRate), TxInk, Modifier.weight(1f))
                    LowStockMatrixCell("SALE RATE", formatInrExact(row.saleRate), TxInk, Modifier.weight(1f))
                    LowStockMatrixCell("CURRENT", "${row.currentQty} ${row.unit}", TxRoseDark, Modifier.weight(1f))
                    LowStockMatrixCell("MIN REORDER", "${row.minReorderQty} ${row.unit}", TxInk, Modifier.weight(1f))
                }
            }

            HorizontalDivider(color = TxBorder, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Stock Value:",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(row.stockValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = TxInk
                    )
                }
                ReportPillTag(row.statusBadge, TxRoseBg, TxRoseDark)
            }

            AnimatedVisibility(visible = isExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Category: ${row.category}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TxInk
                            )
                            Text(
                                text = "HSN: ${row.hsnCode} • GST ${row.gstRate}%",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                color = TxMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Deficit to Buffer: ${row.deficitUnits} ${row.unit}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TxRoseDark
                            )
                            Text(
                                text = "Est. PO Cost: ${formatInrExact(row.estReplenishCost)}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TxSkyDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockMatrixCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = TxMuted,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.5.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LowStockSummaryRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            color = TxMuted
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor
        )
    }
}

@Composable
private fun LowStockExportChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = tint
            )
        }
    }
}
