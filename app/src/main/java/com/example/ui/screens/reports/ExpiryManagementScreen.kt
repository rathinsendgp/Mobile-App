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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyType
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

private enum class BatchExpiryStatus {
    EXPIRED,
    EXPIRING_SOON,
    VALID
}

private enum class BatchStatusTab(val label: String) {
    ALL("All"),
    EXPIRED("Expired"),
    EXPIRING_SOON("Expiring Soon"),
    VALID("Valid")
}

private data class BatchExpiryRecord(
    val batchKey: String,
    val itemId: Long,
    val itemName: String,
    val category: String,
    val skuCode: String,
    val batchNumber: String,
    val mfgDateLabel: String,
    val expDateLabel: String,
    val daysRemaining: Int,
    val stockQty: Int,
    val unit: String,
    val stockValue: Double,
    val warehouseSlot: String,
    val supplierName: String,
    val status: BatchExpiryStatus
)

private data class ExpiryManagementComputed(
    val companyName: String,
    val fyLabel: String,
    val alertThresholdDays: Int,
    val batches: List<BatchExpiryRecord>,
    val categoryOptions: List<String>
)

private fun computeBatchExpiryReport(
    uiState: BuildXUiState,
    alertThresholdDays: Int
): ExpiryManagementComputed {
    val company = uiState.activeCompany
    val stockById = uiState.stockItems.associateBy { it.id }
    val voucherById = uiState.vouchers.associateBy { it.id }
    val todayMillis = System.currentTimeMillis()
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

    // Aggregate ONLY real batch/expiry lines recorded in Room VoucherLineItemEntity (zero synthetic batch dates!)
    val realBatchLines = uiState.voucherLineItems.filter { it.expDate.isNotBlank() }
    val batches = realBatchLines.mapNotNull { line ->
        val voucher = voucherById[line.voucherId]
        if (voucher != null && (voucher.isDeleted || voucher.status.equals("CANCELLED", true))) return@mapNotNull null
        val item = stockById[line.itemId]
        val isoExp = com.example.domain.DateAndSeriesUtils.toIsoDate(line.expDate)
        val parsedExp = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoExp) }.getOrNull() ?: return@mapNotNull null
        val daysRem = ((parsedExp.time - todayMillis) / 86_400_000L).toInt()
        val status = when {
            daysRem < 0 -> BatchExpiryStatus.EXPIRED
            daysRem <= alertThresholdDays -> BatchExpiryStatus.EXPIRING_SOON
            else -> BatchExpiryStatus.VALID
        }
        val qty = (item?.quantity ?: line.qty.toInt()).coerceAtLeast(0)
        val unitRate = if ((item?.purchasePrice ?: 0.0) > 0.0) item!!.purchasePrice else line.rate
        val batchNo = line.batchNo.ifBlank { "BATCH-${line.id}" }
        val cat = item?.category?.ifBlank { "General" } ?: "General"
        BatchExpiryRecord(
            batchKey = "${line.itemId}_${batchNo}_${line.id}",
            itemId = line.itemId,
            itemName = line.itemName,
            category = cat,
            skuCode = line.itemCode.ifBlank { item?.itemCode ?: "SKU-${line.itemId}" },
            batchNumber = batchNo,
            mfgDateLabel = "—",
            expDateLabel = dateFmt.format(parsedExp),
            daysRemaining = daysRem,
            stockQty = qty,
            unit = line.unit.uppercase(Locale.US).ifBlank { "PCS" },
            stockValue = qty * unitRate,
            warehouseSlot = "Main Store",
            supplierName = voucher?.partyName ?: "Opening Stock",
            status = status
        )
    }.distinctBy { "${it.itemId}_${it.batchNumber}" }.sortedBy { it.daysRemaining }

    val categories = batches.map { it.category }.distinct().sorted()

    return ExpiryManagementComputed(
        companyName = company.name,
        fyLabel = "FY ${uiState.activeFirmSettings.financialYearLabel}",
        alertThresholdDays = alertThresholdDays,
        batches = batches,
        categoryOptions = listOf("All Categories") + categories
    )
}

private fun buildExpiryReportExportPayload(
    data: ExpiryManagementComputed,
    rows: List<BatchExpiryRecord>
): ReportExportPayload {
    val expired = rows.filter { it.status == BatchExpiryStatus.EXPIRED }
    val expiring = rows.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }
    val valid = rows.filter { it.status == BatchExpiryStatus.VALID }
    val atRiskVal = expired.sumOf { it.stockValue } + expiring.sumOf { it.stockValue }

    return ReportExportPayload(
        title = "Expiry Management & Batch Alerts",
        subtitle = "${data.companyName} • ${data.alertThresholdDays}-Day Alert Policy • FEFO Audit",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = "Alert Window: ≤ ${data.alertThresholdDays} Days",
        kpiPairs = listOf(
            "Tracked Batches" to "${rows.size} (${valid.size} Valid)",
            "Already Expired" to "${expired.size} (${formatInrExact(expired.sumOf { it.stockValue })})",
            "Expiring Soon" to "${expiring.size} (${formatInrExact(expiring.sumOf { it.stockValue })})",
            "Total At-Risk Value" to formatInrExact(atRiskVal)
        ),
        headers = listOf(
            "Item Name",
            "Category",
            "Batch No.",
            "MFG Date",
            "EXP Date",
            "Status",
            "Days Left",
            "Stock Qty",
            "Value"
        ),
        rows = rows.map { b ->
            val statusStr = when (b.status) {
                BatchExpiryStatus.EXPIRED -> "Expired"
                BatchExpiryStatus.EXPIRING_SOON -> "Expiring Soon"
                BatchExpiryStatus.VALID -> "Valid"
            }
            listOf(
                b.itemName,
                b.category,
                b.batchNumber,
                b.mfgDateLabel,
                b.expDateLabel,
                statusStr,
                "${b.daysRemaining}d",
                "${b.stockQty} ${b.unit}",
                formatInrExact(b.stockValue)
            )
        }
    )
}

@Composable
fun ExpiryManagementScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var alertThresholdDays by remember { mutableIntStateOf(30) }
    var selectedTab by remember { mutableStateOf(BatchStatusTab.ALL) }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var sortByUrgency by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var thresholdMenuOpen by remember { mutableStateOf(false) }
    val expandedBatches = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.stockItems,
        uiState.inactiveItemIds,
        uiState.itemCategories,
        uiState.stockAdjustments,
        alertThresholdDays
    ) {
        computeBatchExpiryReport(uiState, alertThresholdDays)
    }

    // Auto-expand the most urgent (first) batch on initial load
    LaunchedEffect(computed.batches.firstOrNull()?.batchKey) {
        val firstKey = computed.batches.firstOrNull()?.batchKey
        if (firstKey != null && expandedBatches.isEmpty()) {
            expandedBatches[firstKey] = true
        }
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())

    // Category + search scoped list for accurate tab badge counts
    val scopedBatches = remember(computed.batches, selectedCategory, queryLower) {
        computed.batches.filter { b ->
            val matchesCat = selectedCategory == "All Categories" ||
                b.category.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                b.itemName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.batchNumber.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.skuCode.lowercase(Locale.getDefault()).contains(queryLower) ||
                    b.category.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesCat && matchesSearch
        }
    }

    val expiredCount = scopedBatches.count { it.status == BatchExpiryStatus.EXPIRED }
    val expiringSoonCount = scopedBatches.count { it.status == BatchExpiryStatus.EXPIRING_SOON }
    val validCount = scopedBatches.count { it.status == BatchExpiryStatus.VALID }

    val expiredValue = scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRED }.sumOf { it.stockValue }
    val expiringSoonValue = scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }.sumOf { it.stockValue }
    val totalAtRiskValue = expiredValue + expiringSoonValue

    val filteredBatches = remember(scopedBatches, selectedTab, sortByUrgency) {
        val tabFiltered = when (selectedTab) {
            BatchStatusTab.ALL -> scopedBatches
            BatchStatusTab.EXPIRED -> scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRED }
            BatchStatusTab.EXPIRING_SOON -> scopedBatches.filter { it.status == BatchExpiryStatus.EXPIRING_SOON }
            BatchStatusTab.VALID -> scopedBatches.filter { it.status == BatchExpiryStatus.VALID }
        }
        if (sortByUrgency) {
            tabFiltered.sortedBy { it.daysRemaining }
        } else {
            tabFiltered.sortedByDescending { it.stockValue }
        }
    }

    val totalTrackedStockQty = scopedBatches.sumOf { it.stockQty }
    val allExpanded = filteredBatches.isNotEmpty() && filteredBatches.all { expandedBatches[it.batchKey] == true }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildExpiryReportExportPayload(computed, filteredBatches)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Expiry Management Report saved as PDF") }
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
                    val payload = buildExpiryReportExportPayload(computed, filteredBatches)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Expiry Management Report exported as Excel (CSV)") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val thresholdOptions = listOf(15, 30, 60, 90)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Standardized 4-Action Export Bar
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
                            .testTag("expiry_mgmt_back_btn"),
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
                            text = "Expiry Management & Batch Alerts",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val batchWord = if (scopedBatches.size == 1) "Tracked Batch" else "Tracked Batches"
                        Text(
                            text = "Item & Stock Report • ${scopedBatches.size} $batchWord • ${alertThresholdDays}d Alert",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Standardized 4-Action Export Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpiryExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = TxRoseBorder,
                        tag = "expiry_mgmt_pdf_btn",
                        onClick = { pdfLauncher.launch("Expiry_Batch_Alerts_${alertThresholdDays}d.pdf") }
                    )
                    ExpiryExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "expiry_mgmt_excel_btn",
                        onClick = { excelLauncher.launch("Expiry_Batch_Alerts_${alertThresholdDays}d.xlsx") }
                    )
                    ExpiryExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "expiry_mgmt_share_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("Expiry Management & Batch Alerts — ${computed.companyName}")
                                appendLine("Policy: ≤ $alertThresholdDays Days | Tracked: ${scopedBatches.size} Batches")
                                appendLine("Expired: $expiredCount (${formatInrExact(expiredValue)})")
                                appendLine("Expiring Soon: $expiringSoonCount (${formatInrExact(expiringSoonValue)})")
                                append("Total At-Risk Value: ${formatInrExact(totalAtRiskValue)}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Expiry Management & Batch Alerts")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Expiry Report"))
                            }.onFailure {
                                onShowFeedback("No share app available")
                            }
                        }
                    )
                    ExpiryExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "expiry_mgmt_print_btn",
                        onClick = {
                            printReportPayload(context, buildExpiryReportExportPayload(computed, filteredBatches), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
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
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("expiry_mgmt_list"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. 2x2 Metric Summary Cards
                item(key = "expiry_kpi_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Card 1: Already Expired
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxRoseBg,
                                border = BorderStroke(1.dp, TxRoseBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTab = BatchStatusTab.EXPIRED }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Already Expired",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = TxRoseDark
                                        )
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = TxRoseDark,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    val word = if (expiredCount == 1) "Batch" else "Batches"
                                    Text(
                                        text = "$expiredCount $word",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxRoseDark
                                    )
                                    Text(
                                        text = "${formatInrExact(expiredValue)} Expired loss",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Card 2: Expiring Soon
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxAmberBg,
                                border = BorderStroke(1.dp, TxAmberBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTab = BatchStatusTab.EXPIRING_SOON }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Expiring Soon",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = TxAmberDark
                                        )
                                        ReportPillTag("${alertThresholdDays}d", TxCard, TxAmberDark)
                                    }
                                    val word = if (expiringSoonCount == 1) "Batch" else "Batches"
                                    Text(
                                        text = "$expiringSoonCount $word",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxAmberDark
                                    )
                                    Text(
                                        text = "${formatInrExact(expiringSoonValue)} In jeopardy",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Card 3: Total Tracked
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTab = BatchStatusTab.ALL }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Total Tracked",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = TxInkSub
                                        )
                                        ReportPillTag("Active", TxSurfaceSoft, TxMuted)
                                    }
                                    val word = if (scopedBatches.size == 1) "Batch" else "Batches"
                                    Text(
                                        text = "${scopedBatches.size} $word",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "$validCount Valid / Normal status",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Card 4: At-Risk Value (Soft Royal Blue BuildX Accent)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxSkyBg,
                                border = BorderStroke(1.dp, TxSkyBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "At-Risk Value",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = TxSkyDark
                                        )
                                        ReportPillTag("Action", TxCard, TxSkyDark)
                                    }
                                    Text(
                                        text = formatInrExact(totalAtRiskValue),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp,
                                        color = TxSkyDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Expired + Expiring",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Status Filter Tabs + Category & Alert Threshold Dropdowns + Search
                item(key = "filter_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Status Tabs Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            BatchStatusTabChip(
                                label = "All (${scopedBatches.size})",
                                selected = selectedTab == BatchStatusTab.ALL,
                                activeBg = TxInk,
                                activeFg = Color.White,
                                inactiveBg = TxCard,
                                inactiveFg = TxInkSub,
                                inactiveBorder = TxBorder,
                                tag = "expiry_tab_all",
                                onClick = { selectedTab = BatchStatusTab.ALL }
                            )
                            BatchStatusTabChip(
                                label = "Expired ($expiredCount)",
                                selected = selectedTab == BatchStatusTab.EXPIRED,
                                activeBg = TxRoseDark,
                                activeFg = Color.White,
                                inactiveBg = TxRoseBg,
                                inactiveFg = TxRoseDark,
                                inactiveBorder = TxRoseBorder,
                                tag = "expiry_tab_expired",
                                onClick = { selectedTab = BatchStatusTab.EXPIRED }
                            )
                            BatchStatusTabChip(
                                label = "Expiring Soon ($expiringSoonCount)",
                                selected = selectedTab == BatchStatusTab.EXPIRING_SOON,
                                activeBg = TxAmberDark,
                                activeFg = Color.White,
                                inactiveBg = TxAmberBg,
                                inactiveFg = TxAmberDark,
                                inactiveBorder = TxAmberBorder,
                                tag = "expiry_tab_expiring",
                                onClick = { selectedTab = BatchStatusTab.EXPIRING_SOON }
                            )
                            BatchStatusTabChip(
                                label = "Valid ($validCount)",
                                selected = selectedTab == BatchStatusTab.VALID,
                                activeBg = TxEmeraldDark,
                                activeFg = Color.White,
                                inactiveBg = TxEmeraldBg,
                                inactiveFg = TxEmeraldDark,
                                inactiveBorder = TxEmeraldBorder,
                                tag = "expiry_tab_valid",
                                onClick = { selectedTab = BatchStatusTab.VALID }
                            )
                        }

                        // Category + Alert Threshold Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Category Dropdown
                            Box(modifier = Modifier.weight(1.05f)) {
                                val catFiltered = selectedCategory != "All Categories"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (catFiltered) TxSkyBg else TxCard,
                                    border = BorderStroke(1.dp, if (catFiltered) TxSky else TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { categoryMenuOpen = true }
                                        .testTag("expiry_mgmt_category_filter")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Category,
                                                contentDescription = null,
                                                tint = TxSkyDark,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = selectedCategory,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = if (catFiltered) TxSkyDark else TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                    computed.categoryOptions.forEach { cat ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = cat,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (cat == selectedCategory) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (cat == selectedCategory) TxSkyDark else TxInk
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = cat
                                                categoryMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Alert Threshold Dropdown
                            Box(modifier = Modifier.weight(0.95f)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { thresholdMenuOpen = true }
                                        .testTag("expiry_mgmt_threshold_filter")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = TxSkyDark,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Alert: ≤ $alertThresholdDays Days",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Select alert window",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = thresholdMenuOpen,
                                    onDismissRequest = { thresholdMenuOpen = false }
                                ) {
                                    thresholdOptions.forEach { days ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Alert: ≤ $days Days",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (days == alertThresholdDays) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (days == alertThresholdDays) TxSkyDark else TxInk
                                                )
                                            },
                                            onClick = {
                                                alertThresholdDays = days
                                                thresholdMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Search Bar
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Search batches",
                                    tint = TxMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Batch No, Item Name, SKU...",
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            color = TxMutedLight
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            color = TxInk
                                        ),
                                        cursorBrush = SolidColor(TxSkyDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("expiry_mgmt_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                            .testTag("expiry_mgmt_search_clear"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Batch Expiry Records Header
                item(key = "records_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Batch Expiry Records (${filteredBatches.size})",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = TxInk
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortByUrgency = !sortByUrgency }
                                .testTag("expiry_mgmt_sort_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SwapVert,
                                    contentDescription = "Change sort",
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (sortByUrgency) "Ranked by Urgency" else "Ranked by Value",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    color = TxInkSub
                                )
                            }
                        }
                    }
                }

                // 4. Batch Cards or Empty State
                if (filteredBatches.isEmpty()) {
                    item(key = "empty_batches") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = TxMutedLight,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching batch records",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Try switching status tabs or clearing your search filter.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(items = filteredBatches, key = { it.batchKey }) { batch ->
                        val isExpanded = expandedBatches[batch.batchKey] == true
                        BatchExpiryCard(
                            batch = batch,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                if (isExpanded) {
                                    expandedBatches.clear()
                                } else {
                                    expandedBatches.clear()
                                    expandedBatches[batch.batchKey] = true
                                }
                            }
                        )
                    }
                }

                // 5. Batch Expiry Summary Card
                item(key = "batch_expiry_summary") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Batch Expiry Summary",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "${scopedBatches.size} Batches • ${alertThresholdDays}-Day Policy",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = TxMuted
                                )
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpirySummaryRow("Total Batches Tracked", "${scopedBatches.size} Batches", TxInk, FontWeight.SemiBold)
                                ExpirySummaryRow("Total Expired Batches", "$expiredCount Batch${if (expiredCount == 1) "" else "es"}", TxRoseDark, FontWeight.Bold)
                                ExpirySummaryRow("Expiring Soon (≤$alertThresholdDays Days)", "$expiringSoonCount Batch${if (expiringSoonCount == 1) "" else "es"}", TxAmberDark, FontWeight.Bold)
                                ExpirySummaryRow("Total Valid Batches", "$validCount Batch${if (validCount == 1) "" else "es"}", TxEmeraldDark, FontWeight.Bold)
                                ExpirySummaryRow("Current Stock on Batches", "$totalTrackedStockQty PCS", TxInk, FontWeight.SemiBold)

                                HorizontalDivider(
                                    color = TxBorder,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                ExpirySummaryRow("Total At-Risk Stock Value", formatInrExact(totalAtRiskValue), TxSkyDark, FontWeight.Bold)
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            // Bottom At-Risk Loss Potential Strip
                            val hasRisk = totalAtRiskValue > 0.0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TxSurfaceSoft)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Total At-Risk Loss Potential",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = formatInrExact(totalAtRiskValue),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        lineHeight = 24.sp,
                                        color = if (hasRisk) TxRoseDark else TxEmeraldDark
                                    )
                                }
                                ReportPillTag(
                                    text = if (hasRisk) "Urgent Action" else "All Clear",
                                    bgColor = if (hasRisk) TxRoseBg else TxEmeraldBg,
                                    textColor = if (hasRisk) TxRoseDark else TxEmeraldDark
                                )
                            }
                        }
                    }
                }

                // 6. Audit Footer + Expand/Collapse All Action
                item(key = "audit_footer") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Calculated on ${alertThresholdDays}-Day Expiry Window",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = TxMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val next = !allExpanded
                                        filteredBatches.forEach { expandedBatches[it.batchKey] = next }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("expiry_mgmt_toggle_all_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (allExpanded) "Compact View" else "Detailed Batch Ledger",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = TxSkyDark
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(16.dp)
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
private fun BatchExpiryCard(
    batch: BatchExpiryRecord,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val cardBorder = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseBorder
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBorder
        BatchExpiryStatus.VALID -> TxBorder
    }

    val statusPillText = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> "Expired ${abs(batch.daysRemaining)}d Ago"
        BatchExpiryStatus.EXPIRING_SOON -> "${batch.daysRemaining}d Remaining"
        BatchExpiryStatus.VALID -> "${batch.daysRemaining}d (Valid)"
    }
    val statusPillBg = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseBg
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBg
        BatchExpiryStatus.VALID -> TxEmeraldBg
    }
    val statusPillFg = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseDark
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
        BatchExpiryStatus.VALID -> TxEmeraldDark
    }
    val statusSubLabel = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> "${batch.daysRemaining}d Overdue"
        BatchExpiryStatus.EXPIRING_SOON -> "Expiring Soon"
        BatchExpiryStatus.VALID -> "Normal"
    }

    val valueLabel = if (batch.status == BatchExpiryStatus.VALID) "Value:" else "At-Risk:"
    val valueColor = when (batch.status) {
        BatchExpiryStatus.EXPIRED -> TxRoseDark
        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
        BatchExpiryStatus.VALID -> TxEmeraldDark
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expiry_batch_card_${batch.batchKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Item Title, Metadata, & Status Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = batch.itemName,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        color = TxInk
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder)
                        ) {
                            Text(
                                text = batch.category,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = TxInkSub,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                            )
                        }
                        Text(
                            text = "${batch.skuCode} • ${batch.batchNumber}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ReportPillTag(statusPillText, statusPillBg, statusPillFg)
            }

            // MFG / EXP Date Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MFG: ${batch.mfgDateLabel}  |  EXP: ${batch.expDateLabel}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = TxInkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = statusSubLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = statusPillFg,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // Stock & Value Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Stock:",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted
                        )
                        Text(
                            text = "${batch.stockQty} ${batch.unit}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = if (batch.status == BatchExpiryStatus.EXPIRED) TxRoseDark else TxInk
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = valueLabel,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(batch.stockValue),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = valueColor
                        )
                    }
                }
            }

            // Expandable Warehouse, Supplier & Action Advice
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HorizontalDivider(color = TxBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Warehouse: ${batch.warehouseSlot}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxInkSub,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Supplier: ${batch.supplierName}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = TxInkSub,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val actionText = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> "Action: Move batch to quarantine or process stock write-off."
                        BatchExpiryStatus.EXPIRING_SOON -> "Action: Prioritize FEFO dispatch or apply clearance discount."
                        BatchExpiryStatus.VALID -> "Status: Healthy shelf life — continue standard FEFO rotation."
                    }
                    val actionBg = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseBg
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBg
                        BatchExpiryStatus.VALID -> TxEmeraldBg
                    }
                    val actionBorder = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseBorder
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberBorder
                        BatchExpiryStatus.VALID -> TxEmeraldBorder
                    }
                    val actionFg = when (batch.status) {
                        BatchExpiryStatus.EXPIRED -> TxRoseDark
                        BatchExpiryStatus.EXPIRING_SOON -> TxAmberDark
                        BatchExpiryStatus.VALID -> TxEmeraldDark
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = actionBg,
                        border = BorderStroke(1.dp, actionBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = actionText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = actionFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Expand / Collapse Toggle
            HorizontalDivider(color = TxBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isExpanded) "Hide Details" else "View Details",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = if (isExpanded) TxSkyDark else TxInkSub
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Hide details" else "View details",
                    tint = if (isExpanded) TxSkyDark else TxMuted,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun BatchStatusTabChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color,
    inactiveBg: Color,
    inactiveFg: Color,
    inactiveBorder: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) activeBg else inactiveBg,
        border = BorderStroke(1.dp, if (selected) activeBg else inactiveBorder),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (selected) activeFg else inactiveFg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExpirySummaryRow(
    label: String,
    value: String,
    valueColor: Color,
    valueWeight: FontWeight
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            fontFamily = InterFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = TxInkSub
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = valueWeight,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = valueColor
        )
    }
}

@Composable
private fun ExpiryExportChip(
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
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = tint
            )
        }
    }
}
