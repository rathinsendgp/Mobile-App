package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// 1. PARTY REPORT BY ITEM (WITH CUSTOM COLUMNS SHEET)
// ============================================================================

data class PartyItemColumnsConfig(
    val showSkuHsn: Boolean = true,
    val showQuantities: Boolean = true,
    val showDiscountReturn: Boolean = true,
    val showRealizationRate: Boolean = true,
    val showGroupBadges: Boolean = true
)

internal data class PartyItemRow(
    val index: Int,
    val partyName: String,
    val partyGroup: String,
    val itemName: String,
    val sku: String,
    val hsn: String,
    val category: String,
    val unit: String,
    val grossQty: Double,
    val returnQty: Double,
    val netQty: Double,
    val grossSales: Double,
    val discountAmount: Double,
    val returnAmount: Double,
    val netSales: Double,
    val avgNetRate: Double
)

internal fun computePartyReportByItemRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<PartyItemRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val activeVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) && matchesPeriod(v.isoDate.ifBlank { v.dateLabel }, filter)
    }
    val stockById = uiState.stockItems.associateBy { it.id }
    val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.getDefault()) }

    data class Agg(
        val partyName: String,
        val partyGroup: String,
        val itemName: String,
        val sku: String,
        val hsn: String,
        val category: String,
        val unit: String,
        var grossQty: Double = 0.0,
        var returnQty: Double = 0.0,
        var grossSales: Double = 0.0,
        var discountAmount: Double = 0.0,
        var returnAmount: Double = 0.0
    )

    val aggMap = LinkedHashMap<String, Agg>()
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    activeVouchers
        .filter { it.voucherType == VoucherType.SALE || it.voucherType == VoucherType.CREDIT_NOTE }
        .forEach { v ->
            val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
            val party = matchPartyForVoucher(v, activeParties)
            val pName = party?.name ?: v.partyName
            val pGroup = party?.partyGroup ?: "General"
            val lines = linesByVoucher[v.id].orEmpty()
            if (lines.isNotEmpty()) {
                lines.forEach { line ->
                    val stock = (if (line.itemId > 0L) stockById[line.itemId] else null)
                        ?: stockByName[line.itemName.lowercase(Locale.getDefault())]
                    val key = "${pName.lowercase(Locale.getDefault())}|${line.itemName.lowercase(Locale.getDefault())}"
                    val bucket = aggMap.getOrPut(key) {
                        Agg(
                            partyName = pName,
                            partyGroup = pGroup,
                            itemName = line.itemName,
                            sku = com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(stock?.itemCode, stock?.serverId) ?: "-",
                            hsn = line.hsnCode.ifBlank { stock?.hsnCode.orEmpty() }.ifBlank { "-" },
                            category = stock?.category?.ifBlank { uiState.itemCategories[stock.id].orEmpty() }
                                ?.ifBlank { pGroup } ?: pGroup,
                            unit = line.unit.ifBlank { stock?.unit ?: "PCS" }
                        )
                    }
                    val lineGross = (line.qty * line.rate).coerceAtLeast(0.0)
                    val lineNet = if (line.taxableAmount > 0.0) line.taxableAmount else (lineGross - line.discountAmount).coerceAtLeast(0.0)
                    if (isReturn) {
                        bucket.returnQty += line.qty
                        bucket.returnAmount += lineNet
                    } else {
                        bucket.grossQty += line.qty
                        bucket.grossSales += lineGross
                        bucket.discountAmount += line.discountAmount.coerceAtLeast(0.0)
                    }
                }
            } else {
                // Header-only voucher without line items — honest summary row without fabricating catalog items
                val key = "${pName.lowercase(Locale.getDefault())}|__header__"
                val bucket = aggMap.getOrPut(key) {
                    Agg(
                        partyName = pName,
                        partyGroup = pGroup,
                        itemName = "Invoice Supply (No Line Items)",
                        sku = "-",
                        hsn = "-",
                        category = pGroup,
                        unit = "PCS"
                    )
                }
                val taxable = if (v.taxableValue > 0.0) v.taxableValue else v.amount
                if (isReturn) {
                    bucket.returnQty += 1.0
                    bucket.returnAmount += taxable
                } else {
                    bucket.grossQty += 1.0
                    bucket.grossSales += taxable
                }
            }
        }

    return aggMap.values.mapIndexed { idx, a ->
        val netQty = a.grossQty - a.returnQty
        val netSales = roundReportMoney(a.grossSales - a.discountAmount - a.returnAmount)
        val avgRate = if (netQty > 0.0001) netSales / netQty else 0.0
        PartyItemRow(
            index = idx + 1,
            partyName = a.partyName,
            partyGroup = a.partyGroup,
            itemName = a.itemName,
            sku = a.sku,
            hsn = a.hsn,
            category = a.category,
            unit = a.unit,
            grossQty = a.grossQty,
            returnQty = a.returnQty,
            netQty = netQty,
            grossSales = roundReportMoney(a.grossSales),
            discountAmount = roundReportMoney(a.discountAmount),
            returnAmount = roundReportMoney(a.returnAmount),
            netSales = netSales,
            avgNetRate = roundReportMoney(avgRate)
        )
    }.filter { row ->
        (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.partyGroup.equals(filter.partyGroup, true)) &&
            (filter.partyName == "All Parties" || row.partyName.equals(filter.partyName, true)) &&
            (q.isEmpty() ||
                row.partyName.lowercase(Locale.getDefault()).contains(q) ||
                row.itemName.lowercase(Locale.getDefault()).contains(q) ||
                row.sku.lowercase(Locale.getDefault()).contains(q) ||
                row.hsn.lowercase(Locale.getDefault()).contains(q))
    }.mapIndexed { idx, r -> r.copy(index = idx + 1) }
}

internal fun buildPartyReportByItemExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computePartyReportByItemRows(uiState, filter)
    val grossQty = rows.sumOf { it.grossQty }
    val returnQty = rows.sumOf { it.returnQty }
    val netQty = rows.sumOf { it.netQty }
    val grossSales = rows.sumOf { it.grossSales }
    val netSales = rows.sumOf { it.netSales }
    val avgRate = if (netQty > 0.0001) netSales / netQty else 0.0
    return ReportExportPayload(
        title = "Party Report By Item",
        subtitle = "Item-Wise Party Sales & Realization Register",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Unique Items" to "${rows.map { it.itemName }.distinct().size}",
            "Gross / Net Qty" to "${formatDecimalQty(grossQty)} / ${formatDecimalQty(netQty)} Units",
            "Gross Sales" to formatInrExact(grossSales),
            "Net Sales" to formatInrExact(netSales),
            "Avg Net Rate" to formatInrExact(avgRate)
        ),
        headers = listOf("#", "Party", "Item", "HSN", "Net Qty", "Gross Sales", "Net Sales", "Avg Rate"),
        rows = rows.map {
            listOf(
                "${it.index}",
                it.partyName,
                it.itemName,
                it.hsn,
                "${formatDecimalQty(it.netQty)} ${it.unit}",
                formatInrExact(it.grossSales),
                formatInrExact(it.netSales),
                formatInrExact(it.avgNetRate)
            )
        },
        footerNote = "Net Sales = Gross Sales − Discount − Return Amount • Return Qty ${formatDecimalQty(returnQty)} • BuildX GST"
    )
}

@Composable
internal fun PartyReportByItemBody(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    columnsConfig: PartyItemColumnsConfig
) {
    val rows = remember(
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.parties,
        uiState.stockItems,
        uiState.itemCategories,
        uiState.itemDiscounts,
        filter
    ) {
        computePartyReportByItemRows(uiState, filter)
    }
    val uniqueItems = rows.map { it.itemName }.distinct().size
    val uniqueParties = rows.map { it.partyName.lowercase(Locale.getDefault()) }.distinct().size
    val grossQty = rows.sumOf { it.grossQty }
    val returnQty = rows.sumOf { it.returnQty }
    val netQty = rows.sumOf { it.netQty }
    val grossSales = rows.sumOf { it.grossSales }
    val totalDiscount = rows.sumOf { it.discountAmount }
    val returnValue = rows.sumOf { it.returnAmount }
    val netSales = rows.sumOf { it.netSales }
    val avgNetRate = if (netQty > 0.0001) netSales / netQty else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 3x3 Party Item Sales Summary Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmerald)
                        )
                        Text(
                            text = "PARTY ITEM SALES SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    ReportPillTag(
                        text = "$uniqueItems Unique Products",
                        bgColor = TxSurfaceMuted,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // 3x3 Metric Grid (9 Metrics)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportKpiCell("Unique Items", "$uniqueItems", Modifier.weight(1f))
                        ReportKpiCell("Gross Qty", "${formatDecimalQty(grossQty)} Units", Modifier.weight(1f))
                        ReportKpiCell(
                            "Return Qty",
                            "${formatDecimalQty(returnQty)} Units",
                            Modifier.weight(1f),
                            valueColor = TxRoseDark,
                            bgColor = TxRoseBg,
                            borderColor = TxRoseBorder
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportKpiCell(
                            "Net Qty",
                            "${formatDecimalQty(netQty)} Units",
                            Modifier.weight(1f),
                            valueColor = TxEmeraldDark,
                            bgColor = TxEmeraldBg,
                            borderColor = TxEmeraldBorder
                        )
                        ReportKpiCell("Gross Sales", formatInrCompactMetric(grossSales), Modifier.weight(1f))
                        ReportKpiCell(
                            "Total Discount",
                            formatInrCompactMetric(totalDiscount),
                            Modifier.weight(1f),
                            valueColor = TxAmberDark,
                            bgColor = TxAmberBg,
                            borderColor = TxAmberBorder
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportKpiCell(
                            "Return Value",
                            formatInrCompactMetric(returnValue),
                            Modifier.weight(1f),
                            valueColor = TxRoseDark
                        )
                        ReportKpiCell(
                            "Net Sales",
                            formatInrCompactMetric(netSales),
                            Modifier.weight(1f),
                            valueColor = TxEmeraldDark,
                            bgColor = TxEmeraldBg,
                            borderColor = TxEmeraldBorder
                        )
                        ReportKpiCell("Avg Net Rate", formatInrCompactMetric(avgNetRate), Modifier.weight(1f))
                    }
                }
            }
        }

        // Active Party Strip
        ActiveContextStrip(
            label = "ACTIVE PARTY:",
            value = filter.partyName,
            trailing = "Showing ${rows.size} unique entries"
        )

        ReportRegisterSectionTitle(
            title = "Item-Wise Transaction Breakdown",
            rightCaption = "${rows.size} Entries Found"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No item-wise party records found",
                subtitle = "Try resetting party filters or record a sale invoice with inventory items."
            )
        } else {
            rows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Party Header with index badge
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = TxSurfaceMuted,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${row.index}",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxInkSub
                                        )
                                    }
                                }
                                Text(
                                    text = row.partyName.uppercase(Locale.getDefault()),
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (columnsConfig.showGroupBadges) {
                                    ReportPillTag(
                                        text = row.partyGroup.uppercase(Locale.getDefault()),
                                        bgColor = TxSkyBg,
                                        textColor = TxSkyDark,
                                        borderColor = TxSkyBorder
                                    )
                                }
                            }
                            Text(
                                text = "Customer Account • Inward Sales Supply",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMuted,
                                modifier = Modifier.padding(start = 24.dp)
                            )
                        }

                        // Product Details Sub-box
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ITEM NAME",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxMutedLight
                                        )
                                        Text(
                                            text = row.itemName,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    ReportPillTag(
                                        text = row.unit,
                                        bgColor = TxCard,
                                        textColor = TxInkSub,
                                        borderColor = TxBorder
                                    )
                                }
                                if (columnsConfig.showSkuHsn) {
                                    HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    Text(
                                        text = "SKU: ${row.sku}  •  HSN: ${row.hsn}  •  Cat: ${row.category}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Quantity Matrix Strip
                        if (columnsConfig.showQuantities) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReportMetricBox("Gross Qty", "${formatDecimalQty(row.grossQty)} ${row.unit}", Modifier.weight(1f))
                                ReportMetricBox(
                                    "Return Qty",
                                    "${formatDecimalQty(row.returnQty)} ${row.unit}",
                                    Modifier.weight(1f),
                                    valueColor = TxRoseDark
                                )
                                ReportMetricBox(
                                    "Net Qty",
                                    "${formatDecimalQty(row.netQty)} ${row.unit}",
                                    Modifier.weight(1f),
                                    valueColor = TxEmeraldDark,
                                    bgColor = TxEmeraldBg
                                )
                            }
                        }

                        // Financial Breakdown Quadrant
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                KeyValLine("Gross Sales", formatInrExact(row.grossSales), TxInk, bold = true)
                                if (columnsConfig.showDiscountReturn) {
                                    KeyValLine("Return Amt", formatInrExact(row.returnAmount), TxInkSub)
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (columnsConfig.showDiscountReturn) {
                                    KeyValLine("Discount", formatInrExact(row.discountAmount), TxInkSub)
                                }
                                KeyValLine("Net Sales", formatInrExact(row.netSales), TxEmeraldDark, bold = true)
                            }
                        }

                        // Realization Footer
                        if (columnsConfig.showRealizationRate) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Avg Net Rate: ${formatInrExact(row.avgNetRate)} / ${row.unit}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TxInkSub
                                )
                                val realizationPct = if (row.grossSales > 0.01) {
                                    ((row.netSales / row.grossSales) * 100.0).roundToInt().coerceIn(0, 100)
                                } else 100
                                ReportPillTag(
                                    text = "$realizationPct% Realized",
                                    bgColor = TxEmeraldBg,
                                    textColor = TxEmeraldDark,
                                    borderColor = TxEmeraldBorder
                                )
                            }
                        }
                    }
                }
            }

            // Grand Total Item Summary Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(TxEmeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = TxEmeraldDark,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = "GRAND TOTAL ITEM SUMMARY",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk
                            )
                        }
                        ReportPillTag(
                            text = "$uniqueParties Parties • $uniqueItems Items",
                            bgColor = TxEmeraldBg,
                            textColor = TxEmeraldDark,
                            borderColor = TxEmeraldBorder
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ReportMetricBox("Total Gross", formatInrCompactMetric(grossSales), Modifier.weight(1f))
                        ReportMetricBox("Discount", formatInrCompactMetric(totalDiscount), Modifier.weight(1f))
                        ReportMetricBox(
                            "Total Net",
                            formatInrCompactMetric(netSales),
                            Modifier.weight(1f),
                            valueColor = TxEmeraldDark,
                            bgColor = TxEmeraldBg
                        )
                        ReportMetricBox("Avg Rate", formatInrCompactMetric(avgNetRate), Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Gross Qty: ${formatDecimalQty(grossQty)} Units • Return: ${formatDecimalQty(returnQty)} Units",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxInkSub
                        )
                        Text(
                            text = "Net Billed: ${formatDecimalQty(netQty)} Units",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxEmeraldDark
                        )
                    }
                }
            }

            // Statutory Rules Footer Card
            RulesFooterCard(
                title = "Item Supply & Valuation Rules",
                formula = "Net Sales = Gross Sales − Total Discount − Return Amount • Avg Net Rate = Net Sales / Net Qty",
                leftMeta = "BuildX GST Party Item Engine",
                rightMeta = "100% Loaded • ${rows.size} Records"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PartyItemColumnsBottomSheet(
    config: PartyItemColumnsConfig,
    onChange: (PartyItemColumnsConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TxCard,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Custom Columns",
                        fontFamily = InterFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = "Toggle visible data parameters on item cards",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = TxSurfaceMuted,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = TxInkSub,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            ColumnToggleRow("SKU & HSN Codes", config.showSkuHsn) {
                onChange(config.copy(showSkuHsn = it))
            }
            ColumnToggleRow("Gross & Return Quantities", config.showQuantities) {
                onChange(config.copy(showQuantities = it))
            }
            ColumnToggleRow("Discount & Return Value", config.showDiscountReturn) {
                onChange(config.copy(showDiscountReturn = it))
            }
            ColumnToggleRow("Avg Net Realization Rate", config.showRealizationRate) {
                onChange(config.copy(showRealizationRate = it))
            }
            ColumnToggleRow("Party Group Badges", config.showGroupBadges) {
                onChange(config.copy(showGroupBadges = it))
            }

            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TxInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Save Column Preferences",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun ColumnToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TxInk
            )
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = TxSky)
            )
        }
    }
}

// ============================================================================
// 2. SALE PURCHASE BY PARTY
// ============================================================================

internal data class SalePurchasePartyRow(
    val partyName: String,
    val partyGroup: String,
    val gstin: String,
    val phone: String,
    val totalSales: Double,
    val creditNote: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val debitNote: Double,
    val netPurchase: Double,
    val txCount: Int
)

internal fun computeSalePurchaseByPartyRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<SalePurchasePartyRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val scopedVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) && matchesPeriod(v.isoDate.ifBlank { v.dateLabel }, filter)
    }

    val map = linkedMapOf<String, MutableList<com.example.data.VoucherEntity>>()
    scopedVouchers.filter {
        it.voucherType in setOf(VoucherType.SALE, VoucherType.PURCHASE, VoucherType.CREDIT_NOTE, VoucherType.DEBIT_NOTE)
    }.forEach { v ->
        val key = v.partyName.lowercase(Locale.getDefault())
        map.getOrPut(key) { mutableListOf() }.add(v)
    }

    return map.values.map { list ->
        val sample = list.first()
        val party = matchPartyForVoucher(sample, activeParties)
        val totalSales = list.filter { it.voucherType == VoucherType.SALE }.sumOf { it.amount }
        val creditNote = list.filter { it.voucherType == VoucherType.CREDIT_NOTE }.sumOf { it.amount }
        val totalPurchase = list.filter { it.voucherType == VoucherType.PURCHASE }.sumOf { it.amount }
        val debitNote = list.filter { it.voucherType == VoucherType.DEBIT_NOTE }.sumOf { it.amount }
        SalePurchasePartyRow(
            partyName = party?.name ?: sample.partyName,
            partyGroup = party?.partyGroup ?: "General",
            gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: "URP",
            phone = party?.phone?.takeIf { it.isNotBlank() } ?: "N/A",
            totalSales = roundReportMoney(totalSales),
            creditNote = roundReportMoney(creditNote),
            netSales = roundReportMoney(totalSales - creditNote),
            totalPurchase = roundReportMoney(totalPurchase),
            debitNote = roundReportMoney(debitNote),
            netPurchase = roundReportMoney(totalPurchase - debitNote),
            txCount = list.size
        )
    }.filter { row ->
        (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.partyGroup.equals(filter.partyGroup, true)) &&
            (filter.partyName == "All Parties" || row.partyName.equals(filter.partyName, true)) &&
            (q.isEmpty() ||
                row.partyName.lowercase(Locale.getDefault()).contains(q) ||
                row.gstin.lowercase(Locale.getDefault()).contains(q) ||
                row.partyGroup.lowercase(Locale.getDefault()).contains(q))
    }.sortedBy { it.partyName }
}

internal fun buildSalePurchaseByPartyExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computeSalePurchaseByPartyRows(uiState, filter)
    val netSales = rows.sumOf { it.netSales }
    val netPurchase = rows.sumOf { it.netPurchase }
    return ReportExportPayload(
        title = "Sale Purchase By Party",
        subtitle = "Consolidated Party-Wise Outward & Inward Summary",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Evaluated Parties" to "${rows.size}",
            "Total Net Sales" to formatInrExact(netSales),
            "Total Net Purchase" to formatInrExact(netPurchase),
            "Gross Turnover" to formatInrExact(netSales + netPurchase)
        ),
        headers = listOf("Party", "Group", "Total Sales", "Credit Note", "Net Sales", "Total Purchase", "Debit Note", "Net Purchase"),
        rows = rows.map {
            listOf(
                it.partyName,
                it.partyGroup,
                formatInrExact(it.totalSales),
                formatInrExact(it.creditNote),
                formatInrExact(it.netSales),
                formatInrExact(it.totalPurchase),
                formatInrExact(it.debitNote),
                formatInrExact(it.netPurchase)
            )
        },
        footerNote = "Consolidated across ${rows.size} party accounts • BuildX GST"
    )
}

@Composable
internal fun SalePurchaseByPartyBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val rows = remember(uiState.vouchers, uiState.parties, filter) {
        computeSalePurchaseByPartyRows(uiState, filter)
    }
    val totalSales = rows.sumOf { it.totalSales }
    val totalCreditNote = rows.sumOf { it.creditNote }
    val totalNetSales = rows.sumOf { it.netSales }
    val totalPurchase = rows.sumOf { it.totalPurchase }
    val totalDebitNote = rows.sumOf { it.debitNote }
    val totalNetPurchase = rows.sumOf { it.netPurchase }
    val avgNetTurnover = if (rows.isNotEmpty()) (totalNetSales + totalNetPurchase) / rows.size else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // SALE PURCHASE SUMMARY (4x2 Matrix)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmerald)
                        )
                        Text(
                            text = "SALE PURCHASE SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    ReportPillTag(
                        text = "${rows.size} Evaluated Parties",
                        bgColor = TxSurfaceMuted,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ReportKpiCell("TOTAL SALES", formatInrCompactMetric(totalSales), Modifier.weight(1f))
                        ReportKpiCell("CREDIT NOTE", formatInrCompactMetric(totalCreditNote), Modifier.weight(1f), valueColor = TxRoseDark)
                        ReportKpiCell(
                            "NET SALES",
                            formatInrCompactMetric(totalNetSales),
                            Modifier.weight(1f),
                            valueColor = TxEmeraldDark,
                            bgColor = TxEmeraldBg,
                            borderColor = TxEmeraldBorder
                        )
                        ReportKpiCell("PURCHASE", formatInrCompactMetric(totalPurchase), Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ReportKpiCell("DEBIT NOTE", formatInrCompactMetric(totalDebitNote), Modifier.weight(1f), valueColor = TxAmberDark)
                        ReportKpiCell("NET PURCH.", formatInrCompactMetric(totalNetPurchase), Modifier.weight(1f))
                        ReportKpiCell("PARTIES", "${rows.size}", Modifier.weight(1f))
                        ReportKpiCell("STATUS", "Active", Modifier.weight(1f), valueColor = TxEmeraldDark)
                    }
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avg Net Turnover: ${formatInrExact(avgNetTurnover)}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInkSub
                    )
                    ReportPillTag(
                        text = "All Registered Parties",
                        bgColor = TxEmeraldBg,
                        textColor = TxEmeraldDark,
                        borderColor = TxEmeraldBorder
                    )
                }
            }
        }

        ActiveContextStrip(
            label = "ACTIVE PARTY:",
            value = if (filter.partyName == "All Parties") "All Registered Parties (Consolidated)" else filter.partyName,
            trailing = "${rows.size} Summaries"
        )

        ReportRegisterSectionTitle(
            title = "Party-Wise Sale & Purchase Register",
            rightCaption = "${rows.size} Parties Found"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No party sale or purchase records found",
                subtitle = "Reset filters or record sales/purchases to view party totals."
            )
        } else {
            rows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = row.partyName.uppercase(Locale.getDefault()),
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                ReportPillTag(
                                    text = row.partyGroup.uppercase(Locale.getDefault()),
                                    bgColor = TxSkyBg,
                                    textColor = TxSkyDark,
                                    borderColor = TxSkyBorder
                                )
                            }
                            Text(
                                text = "GSTIN: ${row.gstin} • Ph: ${row.phone}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.weight(1f)) { KeyValLine("Total Sales:", formatInrExact(row.totalSales), TxInk, bold = true) }
                                    Box(Modifier.weight(1f)) { KeyValLine("Total Purchase:", formatInrExact(row.totalPurchase), TxInk, bold = true) }
                                }
                                HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.weight(1f)) { KeyValLine("Credit Note:", formatInrExact(row.creditNote), TxRoseDark) }
                                    Box(Modifier.weight(1f)) { KeyValLine("Debit Note:", formatInrExact(row.debitNote), TxAmberDark) }
                                }
                                HorizontalDivider(color = TxBorder, thickness = 1.dp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(TxCard)
                                            .padding(horizontal = 5.dp, vertical = 3.dp)
                                    ) {
                                        KeyValLine(
                                            "Net Sales:",
                                            formatInrExact(row.netSales),
                                            if (row.netSales > 0.0) TxEmeraldDark else TxInk,
                                            bold = true
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(TxCard)
                                            .padding(horizontal = 5.dp, vertical = 3.dp)
                                    ) {
                                        KeyValLine("Net Purchase:", formatInrExact(row.netPurchase), TxInk, bold = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // GRAND TOTAL SUMMARY Card
            GrandTotalSalePurchaseCard(
                badgeText = "${rows.size} Parties Billed",
                grossSales = totalSales,
                creditNote = totalCreditNote,
                netSales = totalNetSales,
                grossPurchase = totalPurchase,
                debitNote = totalDebitNote,
                netPurchase = totalNetPurchase
            )

            ReportEndFooter("Party-wise outward & inward register • BuildX GST")
        }
    }
}

// ============================================================================
// 3. SALE PURCHASE BY PARTY GROUP
// ============================================================================

internal data class SalePurchaseGroupRow(
    val groupName: String,
    val partyCount: Int,
    val invoiceCount: Int,
    val totalSales: Double,
    val creditNote: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val debitNote: Double,
    val netPurchase: Double
) {
    val tradingBalance: Double get() = netSales - netPurchase
    val turnover: Double get() = netSales + netPurchase
}

internal fun computeSalePurchaseByGroupRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<SalePurchaseGroupRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val partyRows = computeSalePurchaseByPartyRows(uiState, filter.copy(searchQuery = "", partyName = "All Parties"))

    val grouped = partyRows.groupBy { it.partyGroup }
        .map { (grp, list) ->
            SalePurchaseGroupRow(
                groupName = grp,
                partyCount = list.size,
                invoiceCount = list.sumOf { it.txCount },
                totalSales = list.sumOf { it.totalSales },
                creditNote = list.sumOf { it.creditNote },
                netSales = list.sumOf { it.netSales },
                totalPurchase = list.sumOf { it.totalPurchase },
                debitNote = list.sumOf { it.debitNote },
                netPurchase = list.sumOf { it.netPurchase }
            )
        }
        .filter { row ->
            (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.groupName.equals(filter.partyGroup, true)) &&
                (q.isEmpty() || row.groupName.lowercase(Locale.getDefault()).contains(q))
        }

    return when (filter.sortBy) {
        "Highest Turnover" -> grouped.sortedByDescending { it.turnover }
        "Lowest Turnover" -> grouped.sortedBy { it.turnover }
        else -> grouped.sortedBy { it.groupName }
    }
}

internal fun buildSalePurchaseByGroupExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computeSalePurchaseByGroupRows(uiState, filter)
    val netSales = rows.sumOf { it.netSales }
    val netPurchase = rows.sumOf { it.netPurchase }
    return ReportExportPayload(
        title = "Sale Purchase By Party Group",
        subtitle = "Consolidated Classification Group Summary",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Active Groups" to "${rows.size}",
            "Total Net Sales" to formatInrExact(netSales),
            "Total Net Purchase" to formatInrExact(netPurchase),
            "Net Trading Surplus" to formatInrExact(netSales - netPurchase, showSign = true)
        ),
        headers = listOf("Party Group", "Parties", "Txns", "Total Sales", "Net Sales", "Total Purchase", "Net Purchase", "Balance"),
        rows = rows.map {
            listOf(
                it.groupName,
                "${it.partyCount}",
                "${it.invoiceCount}",
                formatInrExact(it.totalSales),
                formatInrExact(it.netSales),
                formatInrExact(it.totalPurchase),
                formatInrExact(it.netPurchase),
                formatInrExact(it.tradingBalance, showSign = true)
            )
        },
        footerNote = "Net Sales = Total Sales − Credit Note • Net Purchase = Total Purchase − Debit Note • BuildX GST"
    )
}

@Composable
internal fun SalePurchaseByGroupBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val rows = remember(uiState.vouchers, uiState.parties, filter) {
        computeSalePurchaseByGroupRows(uiState, filter)
    }
    val totalSales = rows.sumOf { it.totalSales }
    val totalCreditNote = rows.sumOf { it.creditNote }
    val totalNetSales = rows.sumOf { it.netSales }
    val totalPurchase = rows.sumOf { it.totalPurchase }
    val totalDebitNote = rows.sumOf { it.debitNote }
    val totalNetPurchase = rows.sumOf { it.netPurchase }
    val totalParties = rows.sumOf { it.partyCount }
    val totalTxns = rows.sumOf { it.invoiceCount }
    val avgGroupTurnover = if (rows.isNotEmpty()) (totalNetSales + totalNetPurchase) / rows.size else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Party Group Sales & Purchase Summary Card (7 Metrics)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .background(TxEmerald)
                        )
                        Text(
                            text = "PARTY GROUP SALES & PURCHASE SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    ReportPillTag(
                        text = "${rows.size} Active Group${if (rows.size == 1) "" else "s"}",
                        bgColor = TxSurfaceMuted,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Row 1: 4 columns
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReportKpiCell("Party Groups", "${rows.size}", Modifier.weight(1f))
                    ReportKpiCell("Total Sales", formatInrCompactMetric(totalSales), Modifier.weight(1f))
                    ReportKpiCell("Credit Note", formatInrCompactMetric(totalCreditNote), Modifier.weight(1f), valueColor = TxRoseDark)
                    ReportKpiCell(
                        "Net Sales",
                        formatInrCompactMetric(totalNetSales),
                        Modifier.weight(1f),
                        valueColor = TxEmeraldDark,
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder
                    )
                }

                // Row 2: 3 columns
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportKpiCell("Total Purchase", formatInrCompactMetric(totalPurchase), Modifier.weight(1f))
                    ReportKpiCell("Debit Note", formatInrCompactMetric(totalDebitNote), Modifier.weight(1f), valueColor = TxAmberDark)
                    ReportKpiCell("Net Purchase", formatInrCompactMetric(totalNetPurchase), Modifier.weight(1f))
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avg Group Turnover: ${formatInrExact(avgGroupTurnover)}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInkSub
                    )
                    ReportPillTag(
                        text = "Consolidated View",
                        bgColor = TxEmeraldBg,
                        textColor = TxEmeraldDark,
                        borderColor = TxEmeraldBorder
                    )
                }
            }
        }

        // Active Scope Strip + Sub-line
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ActiveContextStrip(
                label = "ACTIVE SCOPE:",
                value = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)) {
                    com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
                } else {
                    filter.partyGroup
                },
                trailing = "${rows.size} Groups Evaluated"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Covering $totalParties unique parties across $totalTxns transactions",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxMuted
                )
                Text(
                    text = "INR (₹)",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxMutedLight
                )
            }
        }

        ReportRegisterSectionTitle(
            title = "Party Group Register",
            rightCaption = "${rows.size} Party Group${if (rows.size == 1) "" else "s"}"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No party groups match current filters",
                subtitle = "Reset group search or date period to inspect group turnover."
            )
        } else {
            rows.forEach { row ->
                val surplus = row.tradingBalance >= 0.0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        // Group Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TxSkyBg,
                                border = BorderStroke(1.dp, TxSkyBorder),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Layers,
                                        contentDescription = null,
                                        tint = TxSkyDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = row.groupName.uppercase(Locale.getDefault()),
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    ReportPillTag(
                                        text = "MASTER GROUP",
                                        bgColor = TxSkyBg,
                                        textColor = TxSkyDark,
                                        borderColor = TxSkyBorder
                                    )
                                }
                                Text(
                                    text = "${row.partyCount} Counterpart${if (row.partyCount == 1) "" else "s"} • ${row.invoiceCount} Recorded Invoice${if (row.invoiceCount == 1) "" else "s"}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = TxMuted
                                )
                            }
                        }

                        HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                        // Dual 2-Column Responsive Cards: Outward Sales | Inward Purchase
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = TxSurfaceSoft,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "OUTWARD SALES",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxInkSub
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(TxEmerald)
                                        )
                                    }
                                    HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    KeyValLine("Total Sales:", formatInrWhole(row.totalSales), TxInk)
                                    KeyValLine("Credit Note:", formatInrWhole(row.creditNote), TxRoseDark)
                                    HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    KeyValLine("Net Sales:", formatInrWhole(row.netSales), TxEmeraldDark, bold = true)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = TxSurfaceSoft,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "INWARD PURCHASE",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxInkSub
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(TxSky)
                                        )
                                    }
                                    HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    KeyValLine("Total Purch.:", formatInrWhole(row.totalPurchase), TxInk)
                                    KeyValLine("Debit Note:", formatInrWhole(row.debitNote), TxAmberDark)
                                    HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    KeyValLine("Net Purch.:", formatInrWhole(row.netPurchase), TxInk, bold = true)
                                }
                            }
                        }

                        // Trading Balance Pill
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TxSkyBg,
                            border = BorderStroke(1.dp, TxSkyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 9.dp, vertical = 6.5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Trading Balance: ${formatInrExact(row.tradingBalance, showSign = true)} ${if (surplus) "Net Surplus" else "Net Outflow"}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (surplus) TxEmeraldDark else TxRoseDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "100% Tracked",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TxSkyDark
                                )
                            }
                        }
                    }
                }
            }

            // GRAND TOTAL SUMMARY Card
            GrandTotalSalePurchaseCard(
                badgeText = "${rows.size} Group${if (rows.size == 1) "" else "s"} Consolidated",
                grossSales = totalSales,
                creditNote = totalCreditNote,
                netSales = totalNetSales,
                grossPurchase = totalPurchase,
                debitNote = totalDebitNote,
                netPurchase = totalNetPurchase
            )

            // Calculation Footer
            RulesFooterCard(
                title = "Group Aggregation Accounting Rules",
                formula = "Net Sales = Total Sales − Credit Note • Net Purchase = Total Purchase − Debit Note",
                leftMeta = "BuildX GST Group Accounting Engine",
                rightMeta = "100% Loaded • ${rows.size} Group${if (rows.size == 1) "" else "s"}"
            )
        }
    }
}

// ============================================================================
// SHARED MINI HELPERS FOR PARTY REPORTS
// ============================================================================

@Composable
private fun ActiveContextStrip(
    label: String,
    value: String,
    trailing: String
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = TxSurfaceMuted,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = TxMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$label $value",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = trailing,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TxMuted
            )
        }
    }
}

@Composable
private fun KeyValLine(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun GrandTotalSalePurchaseCard(
    badgeText: String,
    grossSales: Double,
    creditNote: Double,
    netSales: Double,
    grossPurchase: Double,
    debitNote: Double,
    netPurchase: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TxEmeraldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = TxEmeraldDark,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = "GRAND TOTAL SUMMARY",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                }
                ReportPillTag(
                    text = badgeText,
                    bgColor = TxEmeraldBg,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TxSurfaceSoft)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("GROSS SALES", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxMuted)
                    Text(formatInrExact(grossSales), fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    Text("Credit Note: ${formatInrExact(creditNote)}", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxRoseDark)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TxSurfaceSoft)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("GROSS PURCHASE", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxMuted)
                    Text(formatInrExact(grossPurchase), fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    Text("Debit Note: ${formatInrExact(debitNote)}", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxAmberDark)
                }
            }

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
                    Column {
                        Text("TOTAL NET SALES", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxMuted)
                        Text(formatInrExact(netSales), fontFamily = InterFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TOTAL NET PURCHASE", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxMuted)
                        Text(formatInrExact(netPurchase), fontFamily = InterFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = TxInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesFooterCard(
    title: String,
    formula: String,
    leftMeta: String,
    rightMeta: String
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = TxSky,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
            }
            Text(
                text = formula,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted
            )
            HorizontalDivider(color = TxBorder.copy(alpha = 0.6f), thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(leftMeta, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMutedLight)
                Text(rightMeta, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMutedLight)
            }
        }
    }
}
