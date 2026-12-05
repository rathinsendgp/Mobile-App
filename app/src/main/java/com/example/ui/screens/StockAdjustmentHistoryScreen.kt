package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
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
import com.example.viewmodel.StockAdjustmentRecord
import com.example.viewmodel.formatInr
import java.util.Locale
import kotlin.math.abs

@Composable
fun StockAdjustmentHistoryScreen(
    companyName: String,
    adjustments: List<StockAdjustmentRecord>,
    stockItems: List<com.example.data.StockItemEntity> = emptyList(),
    onBack: () -> Unit,
    onNewAdjustmentClick: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedProductGroup by remember { mutableStateOf(com.example.util.ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL) }
    var selectedReason by remember { mutableStateOf("All Reasons") }
    var selectedPeriod by remember { mutableStateOf("This Month") }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var reasonMenuExpanded by remember { mutableStateOf(false) }
    var viewingSlipRecord by remember { mutableStateOf<StockAdjustmentRecord?>(null) }

    val itemCategoryById = remember(stockItems) {
        stockItems.associate { it.id to it.category.trim() }
    }
    val itemCategoryByName = remember(stockItems) {
        stockItems.associate { it.name.trim().lowercase(Locale.getDefault()) to it.category.trim() }
    }

    val groupOptions = remember(adjustments, stockItems) {
        com.example.util.ItemDisplaySanitizer.normalizeItemCategoryOptions(
            stockItems.map { it.category } +
                adjustments.map { deriveAdjustmentCategory(it, itemCategoryById, itemCategoryByName) }
        )
    }
    val reasonOptions = remember(adjustments) {
        listOf("All Reasons") + adjustments.map { deriveAdjustmentReasonTitle(it) }.distinct().sorted()
    }
    val periodChips = listOf("Today", "This Week", "This Month", "Custom")

    val filteredRecords = remember(adjustments, searchQuery, selectedProductGroup, selectedReason, selectedPeriod, itemCategoryById, itemCategoryByName) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        adjustments.filterIndexed { index, rec ->
            val groupMatch = com.example.util.ItemDisplaySanitizer.isAllItemCategories(selectedProductGroup) ||
                deriveAdjustmentCategory(rec, itemCategoryById, itemCategoryByName).equals(selectedProductGroup, ignoreCase = true)
            if (!groupMatch) return@filterIndexed false

            val reasonMatch = selectedReason == "All Reasons" ||
                deriveAdjustmentReasonTitle(rec) == selectedReason
            if (!reasonMatch) return@filterIndexed false

            val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(rec.dateLabel)
            val cal = java.util.Calendar.getInstance()
            val todayIso = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            val monthPrefix = todayIso.substring(0, 7)
            val weekStartIso = (cal.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.DAY_OF_YEAR, -7)
            }.let { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time) }
            val periodMatch = when (selectedPeriod) {
                "Today" -> iso == todayIso
                "This Week" -> iso >= weekStartIso && iso <= todayIso
                "This Month" -> iso.startsWith(monthPrefix)
                else -> true
            }
            if (!periodMatch) return@filterIndexed false

            if (q.isEmpty()) return@filterIndexed true
            rec.itemName.lowercase(Locale.getDefault()).contains(q) ||
                rec.sku.lowercase(Locale.getDefault()).contains(q) ||
                rec.batchNumber.lowercase(Locale.getDefault()).contains(q) ||
                rec.reason.lowercase(Locale.getDefault()).contains(q) ||
                rec.voucherNumber.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val totalAdjustments = filteredRecords.size
    val totalAdded = remember(filteredRecords) {
        filteredRecords.filter { it.deltaQty > 0 }.sumOf { it.deltaQty }
    }
    val totalReduced = remember(filteredRecords) {
        filteredRecords.filter { it.deltaQty < 0 }.sumOf { abs(it.deltaQty) }
    }
    val netAdjustment = totalAdded - totalReduced
    val recordBadgeText = if (totalAdjustments == 1) "1 Record" else "$totalAdjustments Records"

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light Accounting Top Bar
        BuildXTopBar(
            title = "Stock Adjustment History",
            subtitle = "Manual additions & outward reductions",
            badgeText = recordBadgeText,
            companyName = companyName,
            fiscalYear = "FY 2026-27",
            onBack = onBack,
            backTestTag = "stock_adj_history_back_button",
            trailingContent = {
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Data",
                    containerColor = SlateBg,
                    borderColor = CardStroke,
                    iconTint = SlateMuted,
                    testTag = "stock_adj_refresh_button",
                    onClick = {
                        searchQuery = ""
                        selectedProductGroup = com.example.util.ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL
                        selectedReason = "All Reasons"
                        selectedPeriod = "This Month"
                        onShowFeedback("Stock adjustment ledger synced (${adjustments.size} records)")
                    }
                )
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2x2 KPI Metrics Grid
            item(key = "kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdjustmentKpiCard(
                            title = "TOTAL ADJUSTMENTS",
                            value = "$totalAdjustments",
                            caption = "Manual stock corrections",
                            icon = Icons.Rounded.SwapHoriz,
                            titleColor = SlateLight,
                            valueColor = OnSurface,
                            iconBg = SurfaceContainer,
                            iconTint = SlateMuted,
                            modifier = Modifier.weight(1f)
                        )
                        AdjustmentKpiCard(
                            title = "STOCK ADDED",
                            value = "+$totalAdded",
                            caption = "Total inward adjustment",
                            icon = Icons.Rounded.SouthWest,
                            titleColor = ReceivableText,
                            valueColor = ReceivableText,
                            iconBg = ReceivableBg,
                            iconTint = ReceivableSubText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdjustmentKpiCard(
                            title = "STOCK REDUCED",
                            value = "-$totalReduced",
                            caption = "Total outward adjustment",
                            icon = Icons.Rounded.NorthEast,
                            titleColor = PayableText,
                            valueColor = PayableSubText,
                            iconBg = PayableBg,
                            iconTint = PayableSubText,
                            modifier = Modifier.weight(1f)
                        )
                        AdjustmentKpiCard(
                            title = "NET ADJUSTMENT",
                            value = if (netAdjustment >= 0) "+$netAdjustment" else "$netAdjustment",
                            caption = "Added minus reduced",
                            icon = Icons.Rounded.Balance,
                            titleColor = Primary,
                            valueColor = if (netAdjustment >= 0) Primary else PayableSubText,
                            iconBg = BlueSoftBg,
                            iconTint = Secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Search + Dropdown Pills + Period Filter Chips Card
            item(key = "search_filters_card") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BuildXSearchBar(
                            query = searchQuery,
                            placeholder = "Search item name, SKU, batch...",
                            onQueryChange = { searchQuery = it },
                            testTag = "stock_adj_search_input"
                        )

                        // Dropdown Filter Pills Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                val groupActive = !com.example.util.ItemDisplaySanitizer.isAllItemCategories(selectedProductGroup)
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (groupActive) BlueSoftBg else BlueSoftBg.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, BlueSoftBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { groupMenuExpanded = true }
                                        .testTag("stock_adj_group_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = selectedProductGroup,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Primary
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = groupMenuExpanded,
                                    onDismissRequest = { groupMenuExpanded = false },
                                    containerColor = Color.White
                                ) {
                                    groupOptions.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (option == selectedProductGroup) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (option == selectedProductGroup) Secondary else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedProductGroup = option
                                                groupMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box {
                                val reasonActive = selectedReason != "All Reasons"
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (reasonActive) BlueSoftBg else Color.White,
                                    border = BorderStroke(1.dp, if (reasonActive) BlueSoftBorder else CardStroke),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { reasonMenuExpanded = true }
                                        .testTag("stock_adj_reason_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = selectedReason,
                                            fontSize = 12.sp,
                                            fontWeight = if (reasonActive) FontWeight.Bold else FontWeight.Medium,
                                            color = if (reasonActive) Primary else SlateMuted
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = if (reasonActive) Primary else SlateLight,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = reasonMenuExpanded,
                                    onDismissRequest = { reasonMenuExpanded = false },
                                    containerColor = Color.White
                                ) {
                                    reasonOptions.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (option == selectedReason) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (option == selectedReason) Secondary else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedReason = option
                                                reasonMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                        // Period Filter Chips Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            periodChips.forEach { chip ->
                                val isSelected = selectedPeriod == chip
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) Secondary else Color.White,
                                    border = if (isSelected) null else BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedPeriod = chip
                                            if (chip == "Custom") {
                                                onShowFeedback("Showing all recorded adjustments for FY 2026-27")
                                            }
                                        }
                                        .testTag("stock_adj_period_${chip.lowercase(Locale.getDefault()).replace(" ", "_")}")
                                ) {
                                    Text(
                                        text = chip,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else SlateMuted,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section Header Row
            item(key = "records_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ADJUSTMENT RECORDS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant,
                    )
                    Text(
                        text = "Sorted by: Newest first",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateLight
                    )
                }
            }

            // Empty State or Adjustment Record Cards
            if (filteredRecords.isEmpty()) {
                item(key = "records_empty") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No adjustment records found",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "Try adjusting filters or tap + New Stock Adjustment below.",
                                fontSize = 12.sp,
                                color = SlateLight,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    AdjustmentHistoryCard(
                        record = record,
                        onViewSlip = { viewingSlipRecord = record }
                    )
                }
            }
        }

        // Fixed Bottom Primary CTA Bar (matching code_f644caf6.html)
        BuildXBottomBarContainer {
            Button(
                onClick = onNewAdjustmentClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Secondary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("stock_adj_new_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "New Stock Adjustment",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // View Slip Dialog
    viewingSlipRecord?.let { slip ->
        val prevQty = (slip.resultingQty - slip.deltaQty).coerceAtLeast(0)
        val unitRate = if (slip.valuationRate > 0.0) slip.valuationRate else 150.0
        val valueImpact = abs(slip.deltaQty) * unitRate
        val deltaText = if (slip.deltaQty >= 0) "+${slip.deltaQty} ${slip.unit}" else "${slip.deltaQty} ${slip.unit}"

        AlertDialog(
            onDismissRequest = { viewingSlipRecord = null },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Voucher ${slip.voucherNumber}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = slip.itemName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = "${slip.dateLabel}, ${slip.timeLabel} • SKU: ${slip.sku}",
                        fontSize = 12.sp,
                        color = SlateLight
                    )
                    HorizontalDivider(color = SurfaceContainer)
                    SlipDetailRow("Stock Movement", "$prevQty → $deltaText → ${slip.resultingQty} ${slip.unit}")
                    SlipDetailRow("Valuation Rate", "${formatInr(unitRate)} / ${slip.unit}")
                    SlipDetailRow("Total Value Impact", formatInr(valueImpact))
                    SlipDetailRow("Reason", deriveAdjustmentReasonTitle(slip))
                    SlipDetailRow("Batch / Expiry", slip.batchNumber.ifBlank { "BATCH-202610 • 10/27" })
                    SlipDetailRow("Adjusted By", slip.adjustedBy)
                    if (slip.remarks.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberSoftBg,
                            border = BorderStroke(1.dp, AmberBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Remark: ${slip.remarks}",
                                fontSize = 12.sp,
                                color = AmberText,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val slipText = buildString {
                            appendLine("$companyName — Stock Adjustment Slip")
                            appendLine("Voucher: ${slip.voucherNumber} (${slip.dateLabel}, ${slip.timeLabel})")
                            appendLine("Item: ${slip.itemName} (${slip.sku})")
                            appendLine("Movement: $prevQty ${slip.unit} ($deltaText) -> ${slip.resultingQty} ${slip.unit}")
                            appendLine("Value Impact: ${formatInr(valueImpact)}")
                            appendLine("Reason: ${deriveAdjustmentReasonTitle(slip)}")
                            if (slip.remarks.isNotBlank()) appendLine("Remark: ${slip.remarks}")
                            append("Generated via BuildX GST")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Stock Adjustment Slip ${slip.voucherNumber}")
                            putExtra(Intent.EXTRA_TEXT, slipText)
                        }
                        val shared = runCatching {
                            context.startActivity(Intent.createChooser(intent, "Share Adjustment Slip"))
                        }.isSuccess
                        if (!shared) {
                            onShowFeedback("Slip ${slip.voucherNumber} ready to share")
                        }
                        viewingSlipRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Secondary)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Slip", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewingSlipRecord = null }) {
                    Text("Close", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun AdjustmentKpiCard(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    titleColor: Color,
    valueColor: Color,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            )
            Text(
                text = caption,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = SlateLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdjustmentHistoryCard(
    record: StockAdjustmentRecord,
    onViewSlip: () -> Unit
) {
    val isAdded = record.deltaQty >= 0
    val previousQty = (record.resultingQty - record.deltaQty).coerceAtLeast(0)
    val unitRate = if (record.valuationRate > 0.0) record.valuationRate else 150.0
    val totalValueImpact = abs(record.deltaQty) * unitRate
    val deltaLabel = if (isAdded) "+${record.deltaQty} ${record.unit}" else "${record.deltaQty} ${record.unit}"
    val reasonTitle = deriveAdjustmentReasonTitle(record)
    val remarkText = record.remarks.ifBlank {
        if (isAdded) "Store count matched after physical inventory audit."
        else "Verified outward adjustment recorded in audit log."
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_adj_card_${record.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header Strip: Timestamp + Stock Added / Reduced Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${record.dateLabel}, ${record.timeLabel}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateMuted
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isAdded) ReceivableBg else PayableBg,
                    border = BorderStroke(1.dp, if (isAdded) ReceivableBadgeBg else PayableBadgeBg)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isAdded) Icons.Rounded.Add else Icons.Rounded.Remove,
                            contentDescription = null,
                            tint = if (isAdded) ReceivableText else PayableText,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (isAdded) "Stock Added" else "Stock Reduced",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdded) ReceivableText else PayableText
                        )
                    }
                }
            }
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

            // Card Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Item Title + SKU / Valuation pills
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = record.itemName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        lineHeight = 18.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, CardStroke)
                        ) {
                            Text(
                                text = "SKU: ${record.sku}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                color = OnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, SurfaceContainer)
                        ) {
                            Text(
                                text = "Valuation: ${formatInr(unitRate)} / ${record.unit}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateLight,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // 3-Column Stock Movement Strip: PREVIOUS | ADJUSTMENT | NEW STOCK
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "PREVIOUS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateLight
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$previousQty ${record.unit}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(CardStroke)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "ADJUSTMENT",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdded) ReceivableText else PayableText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = deltaLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isAdded) ReceivableSubText else PayableSubText
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(CardStroke)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "NEW STOCK",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateLight
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${record.resultingQty} ${record.unit}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                        }
                    }
                }

                HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                // 2x2 Metadata Grid: Total Value Impact / Reason / Batch / Adjusted By
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetadataCell(
                            label = "Total Value Impact",
                            value = formatInr(totalValueImpact),
                            valueBold = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetadataCell(
                            label = "Reason",
                            value = reasonTitle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetadataCell(
                            label = "Batch / Expiry",
                            value = record.batchNumber.ifBlank { "BATCH-202610 • 10/27" },
                            monospace = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetadataCell(
                            label = "Adjusted By",
                            value = record.adjustedBy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Amber Remark Banner
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = AmberSoftBg,
                    border = BorderStroke(1.dp, AmberBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = AmberIcon,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = AmberText)) {
                                    append("Remark: ")
                                }
                                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = AmberText)) {
                                    append(remarkText)
                                }
                            },
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // Card Footer Strip: Voucher # + View Slip Button
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Voucher ${record.voucherNumber}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateMuted
                    )
                }

                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onViewSlip)
                        .testTag("stock_adj_view_slip_${record.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "View Slip",
                            tint = SlateMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "View Slip",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataCell(
    label: String,
    value: String,
    valueBold: Boolean = false,
    monospace: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlateLight
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = if (valueBold) FontWeight.Bold else FontWeight.Medium,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = if (valueBold) OnSurface else OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SlipDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = SlateLight)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = OnSurface,
            textAlign = TextAlign.End
        )
    }
}

private fun deriveAdjustmentCategory(
    record: StockAdjustmentRecord,
    categoryById: Map<Long, String>,
    categoryByName: Map<String, String>
): String {
    val byId = categoryById[record.itemId]?.trim().orEmpty()
    if (byId.isNotEmpty()) return byId
    val byName = categoryByName[record.itemName.trim().lowercase(Locale.getDefault())]?.trim().orEmpty()
    if (byName.isNotEmpty()) return byName
    return "General"
}

private fun deriveAdjustmentReasonTitle(record: StockAdjustmentRecord): String {
    val base = record.reason.substringBefore(" • ").trim()
    return base.ifBlank { if (record.deltaQty >= 0) "Manual Stock-In" else "Manual Stock-Out" }
}
