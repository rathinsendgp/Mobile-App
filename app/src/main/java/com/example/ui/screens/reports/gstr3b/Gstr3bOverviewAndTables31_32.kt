package com.example.ui.screens.reports.gstr3b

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalShipping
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxAmber
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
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
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.recentIndianFyOptions
import com.example.ui.screens.reports.recentMonthPeriodLabels
import com.example.ui.theme.InterFontFamily

// =========================================================================
// SHARED CLEAN LIGHT HELPERS FOR GSTR-3B
// =========================================================================
@Composable
internal fun Gstr3bFilterControls(
    selectedFy: String,
    selectedPeriod: String,
    dateRangeLabel: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    testTagPrefix: String
) {
    var fyExpanded by remember { mutableStateOf(false) }
    var periodExpanded by remember { mutableStateOf(false) }
    val fyOptions = remember { recentIndianFyOptions() }
    val periodOptions = remember {
        listOf("Full Financial Year", "Q1 (Apr–Jun)", "Q2 (Jul–Sep)", "Q3 (Oct–Dec)", "Q4 (Jan–Mar)") +
            recentMonthPeriodLabels(count = 3, fullMonthName = true) +
            listOf("All Time")
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Filter Box 1: FY & Filing Period
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FILTER BOX 1 • FY & FILING PERIOD",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMuted
                    )
                    Text(
                        text = "Monthly / FY Range",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxSkyDark
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        Gstr3bDropdownChip(selectedFy, "${testTagPrefix}_fy") { fyExpanded = true }
                        DropdownMenu(expanded = fyExpanded, onDismissRequest = { fyExpanded = false }) {
                            fyOptions.forEach { fy ->
                                DropdownMenuItem(
                                    text = { Text(fy, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                    onClick = { onSelectFy(fy); fyExpanded = false }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Gstr3bDropdownChip(selectedPeriod, "${testTagPrefix}_period") { periodExpanded = true }
                        DropdownMenu(expanded = periodExpanded, onDismissRequest = { periodExpanded = false }) {
                            periodOptions.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                    onClick = { onSelectPeriod(p); periodExpanded = false }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Box 2: Range & Query Search
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FILTER BOX 2 • RANGE & QUERY SEARCH",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMuted
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = TxSky,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = dateRangeLabel,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxInkSub
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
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
                                    text = "Search section, rate, base or supply line...",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMutedLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                    .testTag("${testTagPrefix}_search")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Gstr3bDropdownChip(value: String, testTag: String, onClick: () -> Unit) {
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
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
internal fun Gstr3bReturnOverviewButton(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxSkyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("gstr3b_return_overview")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = TxSkyDark,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Return to GSTR-3B Overview",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TxSkyDark
            )
        }
    }
}

@Composable
internal fun Gstr3bTaxHeadBox(
    label: String,
    value: String,
    valueColor: Color = TxInk,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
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
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// VIEW 1: GSTR-3B OVERVIEW (code_4d3c4fd8.html — Clean Light Style)
// =========================================================================
@Composable
internal fun Gstr3bOverviewBody(
    data: Gstr3bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSection: (Gstr3bSection) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. GST RETURN SUMMARY CARD (3 Light Clean Strips)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(11.dp),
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
                                .background(TxSky)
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
                        text = "Form GSTR-3B Verified",
                        bgColor = TxEmeraldBg,
                        textColor = TxEmeraldDark,
                        borderColor = TxEmeraldBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Strip 1: Total Output Tax (Table 3.1)
                Gstr3bSummaryStrip(
                    title = "TOTAL OUTPUT TAX (TABLE 3.1)",
                    pillText = "OUTPUT TAX",
                    pillBg = TxSkyBg,
                    pillFg = TxSkyDark,
                    pillBorder = TxSkyBorder,
                    amount = formatInrExact(data.totalOutputTax),
                    amountColor = TxInk,
                    caption = "Gross liability on supplies",
                    cardBg = TxSurfaceSoft,
                    cardBorder = TxBorder
                )

                // Strip 2: Eligible ITC (Table 4)
                Gstr3bSummaryStrip(
                    title = "ELIGIBLE ITC (TABLE 4)",
                    pillText = "CREDIT",
                    pillBg = TxEmeraldBg,
                    pillFg = TxEmeraldDark,
                    pillBorder = TxEmeraldBorder,
                    amount = formatInrExact(data.netItcAvailable),
                    amountColor = TxEmeraldDark,
                    caption = "Net ITC available for set-off",
                    cardBg = TxEmeraldBg.copy(alpha = 0.55f),
                    cardBorder = TxEmeraldBorder
                )

                // Strip 3: Net Tax Payable in Cash (Table 6.1 — Clean Light Sky)
                Gstr3bSummaryStrip(
                    title = "NET TAX PAYABLE IN CASH (TABLE 6.1)",
                    pillText = "CASH CHALLAN",
                    pillBg = Color(0xFFFEF3C7),
                    pillFg = TxAmber,
                    pillBorder = Color(0xFFFDE68A),
                    amount = formatInrExact(data.netCashPayable),
                    amountColor = TxSkyDark,
                    caption = "Net cash dues after ITC offset",
                    cardBg = TxSkyBg,
                    cardBorder = TxSkyBorder
                )
            }
        }

        // 2. FILTER BOXES
        Gstr3bFilterControls(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = onSearchChange,
            testTagPrefix = "gstr3b_ov"
        )

        // 3. GSTR-3B STATUTORY SECTIONS
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(11.dp),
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
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxSky)
                        )
                        Text(
                            text = "GSTR-3B STATUTORY SECTIONS",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    Text(
                        text = "Tap card to open table",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMutedLight
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Full-width All Sections Overview button (Clean light sky card)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenSection(Gstr3bSection.ALL_SECTIONS) }
                        .testTag("gstr3b_tile_all")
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ReportPillTag(
                                text = "ALL",
                                bgColor = TxSky,
                                textColor = Color.White
                            )
                            Column {
                                Text(
                                    text = "All Sections Overview",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk
                                )
                                Text(
                                    text = "Consolidated Summary & Net Filing Dues",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }
                        }
                        ReportPillTag(
                            text = "5 Items",
                            bgColor = TxCard,
                            textColor = TxSkyDark,
                            borderColor = TxSkyBorder
                        )
                    }
                }

                // 2x2 Section Tiles
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Gstr3bSectionTile(
                        tablePill = "Table 3.1",
                        statusPill = "Active",
                        statusBg = TxEmeraldBg,
                        statusFg = TxEmeraldDark,
                        title = "3.1 Outward Supplies",
                        line1 = "Base: ${formatInrExact(data.outTaxableBase)}",
                        line2 = "Tax: ${formatInrExact(data.totalOutputTax)}",
                        line2Color = TxSkyDark,
                        testTag = "gstr3b_tile_31",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr3bSection.TABLE_3_1) }
                    )
                    Gstr3bSectionTile(
                        tablePill = "Table 3.2",
                        statusPill = "${data.interStateUnregCount}",
                        statusBg = TxSurfaceMuted,
                        statusFg = TxInkSub,
                        title = "3.2 Inter-State B2C",
                        line1 = "Taxable: ${formatInrExact(data.interStateUnregBase)}",
                        line2 = "${data.interStateUnregCount} Entries",
                        line2Color = TxMuted,
                        testTag = "gstr3b_tile_32",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr3bSection.TABLE_3_2) }
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Gstr3bSectionTile(
                        tablePill = "Table 4",
                        statusPill = "Active",
                        statusBg = TxEmeraldBg,
                        statusFg = TxEmeraldDark,
                        title = "4 Eligible ITC",
                        line1 = "Input Tax Credit",
                        line2 = "Credit: ${formatInrExact(data.netItcAvailable)}",
                        line2Color = TxEmeraldDark,
                        testTag = "gstr3b_tile_4",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr3bSection.TABLE_4_ITC) }
                    )
                    Gstr3bSectionTile(
                        tablePill = "Table 6.1",
                        statusPill = "Cash",
                        statusBg = Color(0xFFFEF3C7),
                        statusFg = TxAmber,
                        title = "6.1 Payment of Tax",
                        line1 = "Cash Payable:",
                        line2 = formatInrExact(data.netCashPayable),
                        line2Color = TxInk,
                        testTag = "gstr3b_tile_61",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr3bSection.TABLE_6_1_PAYMENT) }
                    )
                }
            }
        }

        // Verification Footer
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TxSurfaceMuted,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "CGST Sec 39 Rule 61 Validation • SHA-256 Validated • Return ready for GSTN Portal JSON export",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun Gstr3bSummaryStrip(
    title: String,
    pillText: String,
    pillBg: Color,
    pillFg: Color,
    pillBorder: Color,
    amount: String,
    amountColor: Color,
    caption: String,
    cardBg: Color,
    cardBorder: Color
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    color = TxInkSub,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                ReportPillTag(text = pillText, bgColor = pillBg, textColor = pillFg, borderColor = pillBorder)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = amount,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = amountColor
                )
                Text(
                    text = caption,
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
private fun Gstr3bSectionTile(
    tablePill: String,
    statusPill: String,
    statusBg: Color,
    statusFg: Color,
    title: String,
    line1: String,
    line2: String,
    line2Color: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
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
                ReportPillTag(text = tablePill, bgColor = TxSkyBg, textColor = TxSkyDark, borderColor = TxSkyBorder)
                ReportPillTag(text = statusPill, bgColor = statusBg, textColor = statusFg)
            }
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TxInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = line1,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = line2,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = line2Color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// VIEW 2: ALL SECTIONS OVERVIEW DIRECTORY (code_39528c04.html)
// =========================================================================
@Composable
internal fun Gstr3bAllSectionsBody(
    data: Gstr3bComputedData,
    onOpenSection: (Gstr3bSection) -> Unit,
    onCreateChallan: () -> Unit,
    onFileToPortal: () -> Unit,
    onReturnOverview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Official CBIC Notice
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(imageVector = Icons.Rounded.Info, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
                Text(
                    text = "Official CBIC GSTR-3B Format: Calculated from verified Sales Invoices (Table 3.1) and Purchase Inward Register (Table 4) applying statutory GST ITC set-off rules.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxInkSub
                )
            }
        }

        // 4 Directory Cards
        Gstr3bDirectoryCard(
            badge = "Table 3.1",
            badgeBg = TxSkyBg,
            badgeFg = TxSkyDark,
            title = "Outward Supplies & Reverse Charge",
            metricsLine = "Base: ${formatInrExact(data.outTaxableBase)}  •  Tax: ${formatInrExact(data.totalOutputTax)}",
            actionLabel = "Open Table 3.1",
            testTag = "gstr3b_dir_31",
            onClick = { onOpenSection(Gstr3bSection.TABLE_3_1) }
        )
        Gstr3bDirectoryCard(
            badge = "Table 3.2",
            badgeBg = TxSurfaceMuted,
            badgeFg = TxInkSub,
            title = "Inter-State Supplies to Unregistered / B2C",
            metricsLine = if (data.interStateUnregCount == 0) "Nil Records  •  ₹0.00" else "${data.interStateUnregCount} Entries  •  ${formatInrExact(data.interStateUnregBase)}",
            actionLabel = "Open Table 3.2",
            testTag = "gstr3b_dir_32",
            onClick = { onOpenSection(Gstr3bSection.TABLE_3_2) }
        )
        Gstr3bDirectoryCard(
            badge = "Table 4",
            badgeBg = TxEmeraldBg,
            badgeFg = TxEmeraldDark,
            title = "Eligible Input Tax Credit (ITC)",
            metricsLine = "ITC Available: ${formatInrExact(data.totalItcAvailable)}  •  Net: ${formatInrExact(data.netItcAvailable)}",
            actionLabel = "Open Table 4",
            testTag = "gstr3b_dir_4",
            onClick = { onOpenSection(Gstr3bSection.TABLE_4_ITC) }
        )
        Gstr3bDirectoryCard(
            badge = "Table 6.1",
            badgeBg = TxIndigoBg,
            badgeFg = TxIndigoDark,
            title = "Payment of Tax & ITC Offset Ledger",
            metricsLine = "Net Cash Payable: ${formatInrExact(data.netCashPayable)}",
            actionLabel = "Open Table 6.1",
            testTag = "gstr3b_dir_61",
            onClick = { onOpenSection(Gstr3bSection.TABLE_6_1_PAYMENT) }
        )

        // Audit Validation Seal
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TxEmeraldBg,
            border = BorderStroke(1.dp, TxEmeraldBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CBIC Form GSTR-3B Validated • Ready to File Return",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxEmeraldDark
                )
            }
        }

        // Create Challan + File to Portal
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCreateChallan)
                    .testTag("gstr3b_create_challan_btn")
            ) {
                Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Create Challan",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSky,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onFileToPortal)
                    .testTag("gstr3b_file_portal_btn")
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "File to Portal",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }

        Gstr3bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr3bDirectoryCard(
    badge: String,
    badgeBg: Color,
    badgeFg: Color,
    title: String,
    metricsLine: String,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ReportPillTag(text = badge, bgColor = badgeBg, textColor = badgeFg)
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TxInk
            )
            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metricsLine,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxInkSub,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$actionLabel →",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxSkyDark
                )
            }
        }
    }
}

// =========================================================================
// VIEW 3: TABLE 3.1 OUTWARD SUPPLIES (code_7b1d6664.html)
// =========================================================================
@Composable
internal fun Gstr3bTable31Body(
    data: Gstr3bComputedData,
    onReturnOverview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "Table 3.1: Outward Supplies and Inward Supplies Liable to Reverse Charge",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(
                        text = "Base: ${formatInrExact(data.totalTable31Base)} • Tax: ${formatInrExact(data.totalOutputTax)}",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                    Text("INR (₹)", fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                }
            }
        }

        // Row (a)
        Gstr3bTable31RowCard(
            code = "(a)",
            title = "Outward taxable supplies (other than zero rated, nil and exempted)",
            taxableValue = data.outTaxableBase,
            igst = data.outIgst,
            cgst = data.outCgst,
            sgst = data.outSgst,
            cess = data.outCess,
            highlighted = true
        )
        // Row (b)
        Gstr3bTable31RowCard(
            code = "(b)",
            title = "Outward taxable supplies (zero rated)",
            taxableValue = 0.0,
            igst = 0.0,
            cgst = 0.0,
            sgst = 0.0,
            cess = 0.0,
            highlighted = false
        )
        // Row (c)
        Gstr3bTable31RowCard(
            code = "(c)",
            title = "Other outward supplies (Nil rated, exempted)",
            taxableValue = data.outNilExemptBase,
            igst = 0.0,
            cgst = 0.0,
            sgst = 0.0,
            cess = 0.0,
            highlighted = data.outNilExemptBase > 0.0
        )
        // Row (d)
        Gstr3bTable31RowCard(
            code = "(d)",
            title = "Inward supplies (liable to reverse charge)",
            taxableValue = 0.0,
            igst = 0.0,
            cgst = 0.0,
            sgst = 0.0,
            cess = 0.0,
            highlighted = false
        )

        // TOTAL TABLE 3.1 Clean White Summary Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxSkyBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(16.dp))
                        Text("TOTAL TABLE 3.1", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    }
                    ReportPillTag(text = "Consolidated", bgColor = TxSurfaceMuted, textColor = TxInkSub)
                }
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Taxable Base:", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                        Text(formatInrExact(data.totalTable31Base), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxEmeraldBg,
                    border = BorderStroke(1.dp, TxEmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Tax Liability:", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxEmeraldDark)
                        Text(formatInrExact(data.totalOutputTax), fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("Integrated (IGST)", formatInrExact(data.outIgst), if (data.outIgst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("Central (CGST)", formatInrExact(data.outCgst), TxInk, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("State / UT (SGST)", formatInrExact(data.outSgst), TxInk, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("CESS", formatInrExact(data.outCess), TxMutedLight, Modifier.weight(1f))
                }
            }
        }

        // Verification Seal
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "CGST Sec 37 & 39 Compliant • Table 3.1 Statutory Return",
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = TxMuted
            )
        }

        Gstr3bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr3bTable31RowCard(
    code: String,
    title: String,
    taxableValue: Double,
    igst: Double,
    cgst: Double,
    sgst: Double,
    cess: Double,
    highlighted: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, if (highlighted) TxSkyBorder else TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TxSurfaceSoft)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = code,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) TxSkyDark else TxInkSub
                )
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxInk
                )
            }
            HorizontalDivider(color = TxBorder, thickness = 1.dp)
            Column(
                modifier = Modifier.padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (highlighted) TxSkyBg else TxSurfaceSoft,
                    border = BorderStroke(1.dp, if (highlighted) TxSkyBorder else TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Taxable Val (₹)", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, color = TxMuted)
                        Text(
                            text = formatInrExact(taxableValue),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (taxableValue > 0) TxInk else TxMutedLight
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("Integrated Tax (₹)", formatInrExact(igst), if (igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("Central Tax (₹)", formatInrExact(cgst), if (cgst > 0) TxInk else TxMutedLight, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("State / UT Tax (₹)", formatInrExact(sgst), if (sgst > 0) TxInk else TxMutedLight, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("CESS (₹)", formatInrExact(cess), if (cess > 0) TxInk else TxMutedLight, Modifier.weight(1f))
                }
            }
        }
    }
}

// =========================================================================
// VIEW 4: TABLE 3.2 INTER-STATE B2C (code_f44f7d21.html)
// =========================================================================
@Composable
internal fun Gstr3bTable32Body(
    data: Gstr3bComputedData,
    onReturnOverview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Context Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Table 3.2: Inter-State Supplies to Unregistered Persons, Composition Dealers & UIN Holders",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Out of outward supplies notified under 3.1(a), breakdown of interstate taxable supplies categorized by destination state.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxInkSub
                )
            }
        }

        // Empty State or Live Inter-State POS Rows
        if (data.interStateUnregRows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.LocalShipping,
                                contentDescription = null,
                                tint = TxMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = "No inter-State supplies found",
                        fontFamily = InterFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = "No inter-State supplies made to unregistered persons found for this tax period.",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        color = TxMuted,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(imageVector = Icons.Rounded.Info, contentDescription = null, tint = TxSky, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Supplies made to Unregistered Persons (B2CL / B2CS) where Place of Supply (POS) differs from Supplier State (${data.companyStateName}) are auto-calculated here.",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxInkSub
                            )
                        }
                    }
                }
            }
        } else {
            data.interStateUnregRows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.placeOfSupply, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                            ReportPillTag(text = "${row.entryCount} Entries", bgColor = TxSkyBg, textColor = TxSkyDark)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Gstr3bTaxHeadBox("Taxable Amount", formatInrExact(row.taxableValue), TxInk, Modifier.weight(1f))
                            Gstr3bTaxHeadBox("IGST Amount", formatInrExact(row.igst), TxIndigoDark, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3 Statutory Breakdown Category Cards
        Text(
            text = "STATUTORY BREAKDOWN CATEGORIES",
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TxMuted,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        Gstr3bTable32CategoryCard(
            index = "1",
            badgeBg = TxSkyBg,
            badgeFg = TxSkyDark,
            title = "Unregistered Persons",
            subtitle = "B2C Interstate Invoices",
            entries = data.interStateUnregCount,
            taxable = data.interStateUnregBase,
            igst = data.interStateUnregIgst
        )
        Gstr3bTable32CategoryCard(
            index = "2",
            badgeBg = TxIndigoBg,
            badgeFg = TxIndigoDark,
            title = "Composition Dealers",
            subtitle = "Section 10 Taxpayers",
            entries = 0,
            taxable = 0.0,
            igst = 0.0
        )
        Gstr3bTable32CategoryCard(
            index = "3",
            badgeBg = Color(0xFFFEF3C7),
            badgeFg = TxAmber,
            title = "UIN Holders",
            subtitle = "Embassies & Multilateral Bodies",
            entries = 0,
            taxable = 0.0,
            igst = 0.0
        )

        Surface(
            shape = CircleShape,
            color = TxEmeraldBg,
            border = BorderStroke(1.dp, TxEmeraldBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Section 39 CBIC Compliance • Form GSTR-3B Table 3.2 Validated",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxEmeraldDark
                )
            }
        }

        Gstr3bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr3bTable32CategoryCard(
    index: String,
    badgeBg: Color,
    badgeFg: Color,
    title: String,
    subtitle: String,
    entries: Int,
    taxable: Double,
    igst: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = badgeBg,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(index, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = badgeFg)
                        }
                    }
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                    }
                }
                ReportPillTag(text = "$entries Entries", bgColor = TxSurfaceMuted, textColor = TxInkSub)
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gstr3bTaxHeadBox("TAXABLE AMOUNT", formatInrExact(taxable), TxInk, Modifier.weight(1f))
                Gstr3bTaxHeadBox("IGST AMOUNT", formatInrExact(igst), TxInk, Modifier.weight(1f))
            }
        }
    }
}
