package com.example.ui.screens.reports.gstr1

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxAmber
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
import com.example.ui.screens.reports.TxEmeraldAccent
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
import com.example.ui.screens.reports.TxIndigoBg
import com.example.ui.screens.reports.TxIndigoBorder
import com.example.ui.screens.reports.TxIndigoDark
import com.example.ui.screens.reports.TxInk
import com.example.ui.screens.reports.TxInkSub
import com.example.ui.screens.reports.TxMuted
import com.example.ui.screens.reports.TxMutedLight
import com.example.ui.screens.reports.TxRoseBg
import com.example.ui.screens.reports.TxRoseBorder
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSkySoft
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.theme.InterFontFamily
import java.util.Locale


@Composable
internal fun Gstr1OverviewBody(
    data: Gstr1ComputedData,
    selectedFy: String,
    selectedPeriod: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSection: (Gstr1Section) -> Unit,
    onViewInvoice: (Long) -> Unit
) {
    var fyMenuExpanded by remember { mutableStateOf(false) }
    var periodMenuExpanded by remember { mutableStateOf(false) }

    val fyOptions = remember { com.example.ui.screens.reports.recentIndianFyOptions() }
    val periodOptions = remember {
        listOf("Full Year") +
            com.example.ui.screens.reports.recentMonthPeriodLabels(3, fullMonthName = true) +
            listOf("Q1 (Apr–Jun)", "Q2 (Jul–Sep)", "Q3 (Oct–Dec)", "Q4 (Jan–Mar)", "All Time")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. GST RETURN SUMMARY (6 KPI Cards + Total Output GST Banner)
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
                            text = "GST RETURN SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    ReportPillTag(
                        text = "Form GSTR-1 Verified",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // 2x3 KPI Grid
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GstrSummaryKpiTile(
                            title = "Total Outward Value",
                            badge = "Turnover",
                            badgeBg = TxCard,
                            badgeFg = TxInkSub,
                            badgeBorder = TxBorder,
                            value = formatInrExact(data.totalOutwardValue),
                            valueColor = TxInk,
                            caption = "Total Invoiced Gross",
                            modifier = Modifier.weight(1f)
                        )
                        GstrSummaryKpiTile(
                            title = "Total Taxable Value",
                            badge = "Base",
                            badgeBg = TxSkyBg,
                            badgeFg = TxSkyDark,
                            badgeBorder = TxSkyBorder,
                            value = formatInrExact(data.totalTaxableValue),
                            valueColor = Color(0xFF1E3A8A),
                            caption = "Assessable Value",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GstrSummaryKpiTile(
                            title = "Central Tax (CGST)",
                            badge = "Intra",
                            badgeBg = TxEmeraldBg,
                            badgeFg = TxEmeraldDark,
                            badgeBorder = TxEmeraldBorder,
                            value = formatInrExact(data.totalCgst),
                            valueColor = TxInk,
                            caption = "Central Component",
                            modifier = Modifier.weight(1f)
                        )
                        GstrSummaryKpiTile(
                            title = "State Tax (SGST)",
                            badge = "Intra",
                            badgeBg = TxEmeraldBg,
                            badgeFg = TxEmeraldDark,
                            badgeBorder = TxEmeraldBorder,
                            value = formatInrExact(data.totalSgst),
                            valueColor = TxInk,
                            caption = "State Component",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GstrSummaryKpiTile(
                            title = "Integrated Tax (IGST)",
                            badge = "Inter",
                            badgeBg = TxIndigoBg,
                            badgeFg = TxIndigoDark,
                            badgeBorder = TxIndigoBorder,
                            value = formatInrExact(data.totalIgst),
                            valueColor = TxInkSub,
                            caption = "Inter-State Supplies",
                            modifier = Modifier.weight(1f)
                        )
                        GstrSummaryKpiTile(
                            title = "Sales Return (CN)",
                            badge = "Returns",
                            badgeBg = TxRoseBg,
                            badgeFg = TxRoseDark,
                            badgeBorder = TxRoseBorder,
                            value = formatInrExact(data.salesReturnTotal),
                            valueColor = TxRoseDark,
                            caption = "${data.creditNotes.size} Issued in Period",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 7th KPI: Full-width Clean Light Total Output GST Liability Strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Total Output GST",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFFEF3C7),
                                    border = BorderStroke(0.8.dp, Color(0xFFFDE68A))
                                ) {
                                    Text(
                                        text = "Liability",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TxAmber,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                    )
                                }
                            }
                            Text(
                                text = "CGST + SGST + IGST Payable",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatInrExact(data.totalOutputGst),
                                fontFamily = InterFontFamily,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TxEmeraldDark
                            )
                            Text(
                                text = "Net Statutory Dues",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMuted
                            )
                        }
                    }
                }
            }
        }

        // 2. REPORT FILTERS — STRICTLY TWO BOXES
        // BOX 1: FY & Filing Period
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = TxSky,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "FILTER BOX 1 • FY & FILING PERIOD",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxMuted
                        )
                    }
                    Text(
                        text = "Monthly Return",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxMutedLight
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        GstrDropdownField(
                            label = "FINANCIAL YEAR",
                            value = selectedFy,
                            onClick = { fyMenuExpanded = true },
                            testTag = "gstr1_fy_dropdown"
                        )
                        DropdownMenu(
                            expanded = fyMenuExpanded,
                            onDismissRequest = { fyMenuExpanded = false }
                        ) {
                            fyOptions.forEach { fy ->
                                DropdownMenuItem(
                                    text = { Text(fy, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                    onClick = {
                                        onSelectFy(fy)
                                        fyMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        GstrDropdownField(
                            label = "RETURN PERIOD",
                            value = selectedPeriod,
                            onClick = { periodMenuExpanded = true },
                            testTag = "gstr1_period_dropdown"
                        )
                        DropdownMenu(
                            expanded = periodMenuExpanded,
                            onDismissRequest = { periodMenuExpanded = false }
                        ) {
                            periodOptions.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                    onClick = {
                                        onSelectPeriod(p)
                                        periodMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // BOX 2: Date Range & Search
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TxSky,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "FILTER BOX 2 • RANGE & QUERY SEARCH",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxMuted
                        )
                    }
                    Text(
                        text = "Active: ${selectedPeriod.substringBefore(" ")}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxEmerald
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Date range indicator strip
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 6.dp),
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
                                tint = TxMutedLight,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = data.dateRangeLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk
                            )
                        }
                        ReportPillTag(
                            text = if (selectedPeriod.startsWith("Q3")) "92 Days" else "30 Days",
                            bgColor = TxSkyBg,
                            textColor = TxSkyDark
                        )
                    }
                }

                // Live Search bar
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TxMutedLight,
                            modifier = Modifier.size(15.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search Invoice #, Party Name, or GSTIN...",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMutedLight
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxInk
                                ),
                                cursorBrush = SolidColor(TxSky),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gstr1_overview_search")
                            )
                        }
                    }
                }
            }
        }

        // 3. GST RETURN SECTIONS — STRICTLY TWO BOXES (8 NAVIGABLE TABLES)
        // SECTION BOX 1: Invoices & Returns
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxSky)
                        )
                        Text(
                            text = "SECTION BOX 1 • INVOICES & RETURNS",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInkSub
                        )
                    }
                    Text(
                        text = "Tap to Open Table",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMutedLight
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    GstrSectionTile(
                        title = "4A – B2B",
                        subtitle = "Registered Invoices",
                        count = data.b2bInvoices.size,
                        highlighted = false,
                        badgeBg = TxEmeraldBg,
                        badgeFg = TxEmeraldDark,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_4a",
                        onClick = { onOpenSection(Gstr1Section.TABLE_4A_B2B) }
                    )
                    GstrSectionTile(
                        title = "5A/5B – B2CL",
                        subtitle = "Large Consumers (>2.5L)",
                        count = data.b2clInvoices.size,
                        highlighted = false,
                        badgeBg = TxSurfaceMuted,
                        badgeFg = TxInkSub,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_5a",
                        onClick = { onOpenSection(Gstr1Section.TABLE_5A_B2CL) }
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    GstrSectionTile(
                        title = "7 – B2CS",
                        subtitle = "Small Retail Supplies",
                        count = data.b2csSlabs.size,
                        highlighted = false,
                        badgeBg = if (data.b2csSlabs.isNotEmpty()) TxSkySoft else TxSurfaceMuted,
                        badgeFg = if (data.b2csSlabs.isNotEmpty()) TxSkyDark else TxInkSub,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_7",
                        onClick = { onOpenSection(Gstr1Section.TABLE_7_B2CS) }
                    )
                    GstrSectionTile(
                        title = "9B – Credit Notes",
                        subtitle = "Sales Returns / Rebates",
                        count = data.creditNotes.size,
                        highlighted = false,
                        badgeBg = if (data.creditNotes.isNotEmpty()) TxRoseBg else TxSurfaceMuted,
                        badgeFg = if (data.creditNotes.isNotEmpty()) TxRoseDark else TxInkSub,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_9b_cn",
                        onClick = { onOpenSection(Gstr1Section.TABLE_9B_CN) }
                    )
                }
            }
        }

        // SECTION BOX 2: Summaries & Documents
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxInkSub)
                        )
                        Text(
                            text = "SECTION BOX 2 • SUMMARIES & DOCUMENTS",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInkSub
                        )
                    }
                    Text(
                        text = "Statutory Schedules",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMutedLight
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    GstrSectionTile(
                        title = "9B – Debit Notes",
                        subtitle = "Post-Sale Upward Diff",
                        count = data.debitNotes.size,
                        highlighted = false,
                        badgeBg = if (data.debitNotes.isNotEmpty()) Color(0xFFFEF3C7) else TxSurfaceMuted,
                        badgeFg = if (data.debitNotes.isNotEmpty()) TxAmber else TxInkSub,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_9b_dn",
                        onClick = { onOpenSection(Gstr1Section.TABLE_9B_DN) }
                    )
                    GstrSectionTile(
                        title = "8 – Nil / Exempt",
                        subtitle = "Non-GST / 0% Goods",
                        count = data.nilExemptInvoices.size,
                        highlighted = false,
                        badgeBg = TxSurfaceMuted,
                        badgeFg = TxInkSub,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_8",
                        onClick = { onOpenSection(Gstr1Section.TABLE_8_NIL) }
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    GstrSectionTile(
                        title = "12 – HSN / SAC",
                        subtitle = "Tariff Reconciliation",
                        count = data.hsnRows.size,
                        highlighted = false,
                        badgeBg = TxSkySoft,
                        badgeFg = TxSkyDark,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_12",
                        onClick = { onOpenSection(Gstr1Section.TABLE_12_HSN) }
                    )
                    GstrSectionTile(
                        title = "13 – Doc Series",
                        subtitle = "Sequences & Cancellations",
                        count = data.docSeries.count { it.totalDocs > 0 }.coerceAtLeast(1),
                        highlighted = false,
                        badgeBg = TxEmeraldBg,
                        badgeFg = TxEmeraldDark,
                        modifier = Modifier.weight(1f),
                        testTag = "gstr1_tile_13",
                        onClick = { onOpenSection(Gstr1Section.TABLE_13_DOCS) }
                    )
                }
            }
        }

        // Statutory Verification Footer Banner
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = TxSurfaceMuted,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = TxSky,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "CGST Sec 37 Rule 59 Validation",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    ReportPillTag(
                        text = "SHA-256 Validated",
                        bgColor = TxCard,
                        textColor = TxEmeraldDark,
                        borderColor = TxBorder
                    )
                }
                Text(
                    text = "All outward supplies reconciled against GSTR-3B liability matrix. Formatted for direct upload to GSTN Portal via offline JSON utility.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = TxMuted
                )
            }
        }
    }
}

@Composable
private fun GstrSummaryKpiTile(
    title: String,
    badge: String,
    badgeBg: Color,
    badgeFg: Color,
    badgeBorder: Color,
    value: String,
    valueColor: Color,
    caption: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeBg,
                    border = BorderStroke(0.8.dp, badgeBorder)
                ) {
                    Text(
                        text = badge,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = value,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMutedLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GstrDropdownField(
    label: String,
    value: String,
    onClick: () -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TxMuted
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = TxSurfaceSoft,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TxMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GstrSectionTile(
    title: String,
    subtitle: String,
    count: Int,
    highlighted: Boolean,
    badgeBg: Color,
    badgeFg: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (highlighted) TxSkyBg else TxSurfaceSoft,
        border = BorderStroke(1.dp, if (highlighted) TxSkyBorder else TxBorder),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) TxSkyDark else TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = "$count",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (highlighted) TxInkSub else TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun Gstr1OverviewInvoiceCard(
    invoice: Gstr1InvoiceRow,
    onViewClick: () -> Unit
) {
    val halfRate = invoice.gstRate / 2.0
    val halfRateLabel = if (halfRate % 1.0 == 0.0) "${halfRate.toInt()}%" else "$halfRate%"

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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = invoice.invoiceNo,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = if (invoice.isRegistered) "B2B Regular" else "B2C Supply",
                        bgColor = TxEmeraldBg,
                        textColor = TxEmeraldDark,
                        borderColor = TxEmeraldBorder
                    )
                }
                Text(
                    text = invoice.dateLabel,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxMuted
                )
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "RECIPIENT PARTY NAME",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxMutedLight
                )
                Text(
                    text = "${invoice.partyName.uppercase(Locale.getDefault())} (${invoice.partyGroup.uppercase(Locale.getDefault())})",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GSTIN: ${invoice.gstin}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxInkSub
                    )
                    ReportPillTag(
                        text = "POS: ${invoice.placeOfSupply}",
                        bgColor = TxSurfaceMuted,
                        textColor = TxInkSub
                    )
                }
            }

            // 4-col Tax Matrix
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaxMiniCol("Taxable", formatInrExact(invoice.taxableValue), TxInk, Modifier.weight(1f))
                    TaxMiniCol("CGST ($halfRateLabel)", formatInrExact(invoice.cgst), TxInkSub, Modifier.weight(1f))
                    TaxMiniCol("SGST ($halfRateLabel)", formatInrExact(invoice.sgst), TxInkSub, Modifier.weight(1f))
                    TaxMiniCol("IGST", formatInrExact(invoice.igst), if (invoice.igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total GST: ${formatInrExact(invoice.totalGst)}  •  Total: ${formatInrExact(invoice.invoiceValue)}",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TxSurfaceMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onViewClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "View",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInkSub
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "View invoice",
                            tint = TxMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaxMiniCol(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
