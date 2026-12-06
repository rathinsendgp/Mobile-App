package com.example.ui.screens.reports.gstr9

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
import com.example.ui.screens.reports.TxInk
import com.example.ui.screens.reports.TxInkSub
import com.example.ui.screens.reports.TxMuted
import com.example.ui.screens.reports.TxMutedLight
import com.example.ui.screens.reports.TxRose
import com.example.ui.screens.reports.TxRoseBg
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.theme.InterFontFamily
import java.util.Locale

// =========================================================================
// SHARED LIGHT-CARD UI HELPERS FOR GSTR-9
// =========================================================================
@Composable
internal fun Gstr9SearchInputBox(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTagName: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = TxMutedLight, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        placeholder,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TxMutedLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(TxSky),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TxInk
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = TxMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
internal fun Gstr9ReturnOverviewButton(onBackToOverview: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxSky,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onBackToOverview)
            .testTag("gstr9_return_overview_btn")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 13.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Return to GSTR-9 Overview",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White
            )
        }
    }
}

@Composable
internal fun Gstr9EmptySearchCard(
    title: String,
    subtitle: String,
    onReset: () -> Unit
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TxSurfaceMuted),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = TxMuted, modifier = Modifier.size(22.dp))
            }
            Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
            Text(
                subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = TxMuted,
                textAlign = TextAlign.Center
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSkyBg,
                border = BorderStroke(1.dp, TxSkyBorder),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReset)
            ) {
                Text(
                    "Reset Filter",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = TxSkyDark,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun Gstr9ClauseCodeBadge(
    code: String,
    bg: Color = TxSurfaceMuted,
    textColor: Color = TxInk
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            code,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            color = textColor
        )
    }
}

@Composable
internal fun Gstr9MiniMetricCell(
    label: String,
    value: String,
    valueColor: Color = TxInk,
    bg: Color = TxCard,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

// =========================================================================
// SCREEN 1: GSTR-9 ANNUAL RETURN OVERVIEW (CLEAN WHITE & LIGHT CARDS)
// =========================================================================
@Composable
internal fun Gstr9OverviewBody(
    data: Gstr9ComputedData,
    selectedFy: String,
    selectedPeriod: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSection: (Gstr9Section) -> Unit,
    onExportJson: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())

    // Section 1 Header: GST Return Summary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(TxEmerald)
            )
            Text(
                "GST RETURN SUMMARY",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = TxInk,
            )
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = TxEmeraldBg,
            border = BorderStroke(1.dp, TxEmeraldBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(12.dp))
                Text(
                    "Form GSTR-9 Verified",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = TxEmeraldDark
                )
            }
        }
    }

    // 5 Summary Metric Cards (2x2 + full-width Net Cash Liability)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Gstr9SummaryKpiCard(
            title = "Gross Turnover",
            pill = "Turnover",
            pillBg = TxSurfaceMuted,
            pillText = TxInkSub,
            value = formatInrExact(data.grossTurnover),
            valueColor = TxInk,
            subtitle = "Taxable + Exempt",
            modifier = Modifier.weight(1f)
        )
        Gstr9SummaryKpiCard(
            title = "Assessable Base",
            pill = "Assessable",
            pillBg = TxSkyBg,
            pillText = TxSkyDark,
            value = formatInrExact(data.net4NTaxable),
            valueColor = TxInk,
            subtitle = "Net Taxable Supplies",
            modifier = Modifier.weight(1f)
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Gstr9SummaryKpiCard(
            title = "Total Output Tax",
            pill = "Liability",
            pillBg = TxRoseBg,
            pillText = TxRoseDark,
            value = formatInrExact(data.totalOutputTax),
            valueColor = TxRose,
            subtitle = "C: ${formatInrExact(data.net4NCgst)} | S: ${formatInrExact(data.net4NSgst)}",
            modifier = Modifier.weight(1f)
        )
        Gstr9SummaryKpiCard(
            title = "Total ITC Availed",
            pill = "Credit",
            pillBg = TxEmeraldBg,
            pillText = TxEmeraldDark,
            value = formatInrExact(data.totalItcAvailed),
            valueColor = TxEmeraldDark,
            subtitle = "2B Reconciled Credit",
            modifier = Modifier.weight(1f)
        )
    }

    // 5th Card: Net Cash Liability (Full Width White Card)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxSkyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Net Cash Liability",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    ReportPillTag("Cash Challan", TxSkyBg, TxSkyDark)
                }
                Text(
                    "Post-ITC adjustment statutory cash outflow",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TxInkSub,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatInrExact(data.totalPaidCash),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = TxSkyDark
                )
                Text(
                    "DRC-03 / PMT-06",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = TxMuted
                )
            }
        }
    }

    // Consolidated Tax Strip (Clean Light White Card)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TxSkyBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Total Output GST Payable",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ReportPillTag("Liability", TxSkyBg, TxSkyDark)
                    }
                    Text(
                        "Reconciled statutory closure",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatInrExact(data.totalOutputTax),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = TxInk
                )
                Text(
                    "Net Statutory Dues",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TxMuted
                )
            }
        }
    }

    // Section 2: Compact Filter Card (FY, Period, Date Range & Live Search)
    Gstr9OverviewFilterCard(
        selectedFy = selectedFy,
        selectedPeriod = selectedPeriod,
        dateRangeLabel = data.dateRangeLabel,
        daysCountLabel = data.daysCountLabel,
        searchQuery = searchQuery,
        onSelectFy = onSelectFy,
        onSelectPeriod = onSelectPeriod,
        onSearchChange = onSearchChange
    )

    // Section 3: GSTR-9 Statutory Tables (6 Cards Grid)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(TxSky)
            )
            Text(
                "GSTR-9 STATUTORY TABLES",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = TxInk,
            )
        }
        Text(
            "Tap card to open table",
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            color = TxMuted
        )
    }

    data class TableTileSpec(
        val section: Gstr9Section,
        val title: String,
        val subtitle: String,
        val metricLine: String,
        val metricColor: Color,
        val highlighted: Boolean,
        val searchTags: String
    )

    val allTiles = listOf(
        TableTileSpec(
            section = Gstr9Section.TABLE_4_OUTWARD,
            title = "Table 4 – Outward",
            subtitle = "Taxable & Non-Taxable Supplies",
            metricLine = "Base: ${formatInrExact(data.net4NTaxable)} • Tax: ${formatInrExact(data.totalOutputTax)}",
            metricColor = TxSkyDark,
            highlighted = true,
            searchTags = "table 4 outward supplies b2b b2c taxable 4a 4b 4n"
        ),
        TableTileSpec(
            section = Gstr9Section.TABLE_6_ITC_AVAILED,
            title = "Table 6 – ITC Availed",
            subtitle = "Inputs, Capital & Services",
            metricLine = "Total Availed: ${formatInrExact(data.totalItcAvailed)}",
            metricColor = TxEmeraldDark,
            highlighted = false,
            searchTags = "table 6 itc availed inputs capital services 6a 6b 6o"
        ),
        TableTileSpec(
            section = Gstr9Section.TABLE_8_RECONCILIATION,
            title = "Table 8 – 2B Match",
            subtitle = "GSTR-2B vs T6 ITC Match",
            metricLine = "Reconciled: ${formatInrExact(data.table8BSum6B6H)} (${data.table8MatchPercent}%)",
            metricColor = TxEmeraldDark,
            highlighted = false,
            searchTags = "table 8 2b match reconciliation variance 8a 8b 8d 8k"
        ),
        TableTileSpec(
            section = Gstr9Section.TABLE_9_TAX_PAID,
            title = "Table 9 – Tax Paid",
            subtitle = "Cash & Credit Offset",
            metricLine = "Cash: ${formatInrExact(data.totalPaidCash)} • ITC: ${formatInrExact(data.totalPaidItc)}",
            metricColor = TxInkSub,
            highlighted = false,
            searchTags = "table 9 tax paid cash challan pmt-06 cgst sgst igst"
        ),
        TableTileSpec(
            section = Gstr9Section.TABLE_17_HSN_OUTWARD,
            title = "Table 17 – HSN Out",
            subtitle = "HSN Summary Outward",
            metricLine = "${data.hsnOutwardRows.size} HSN Codes • ${formatInrExact(data.hsnOutwardTaxable)}",
            metricColor = TxInk,
            highlighted = false,
            searchTags = "table 17 hsn outward tariff sac sales"
        ),
        TableTileSpec(
            section = Gstr9Section.TABLE_18_HSN_INWARD,
            title = "Table 18 – HSN In",
            subtitle = "HSN Summary Inward",
            metricLine = "${data.hsnInwardDistinctCount} HSN Code • ${formatInrExact(data.hsnInwardTaxable)}",
            metricColor = TxInk,
            highlighted = false,
            searchTags = "table 18 hsn inward purchase supplier bills"
        )
    )

    val filteredTiles = allTiles.filter {
        q.isEmpty() || it.title.lowercase(Locale.getDefault()).contains(q) ||
            it.subtitle.lowercase(Locale.getDefault()).contains(q) ||
            it.searchTags.contains(q)
    }

    if (filteredTiles.isEmpty()) {
        Gstr9EmptySearchCard(
            title = "No GSTR-9 Table Matched",
            subtitle = "Try searching 'Table 4', 'ITC', '2B', 'Tax Paid', or 'HSN'.",
            onReset = { onSearchChange("") }
        )
    } else {
        filteredTiles.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { tile ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(if (tile.highlighted) 1.5.dp else 1.dp, if (tile.highlighted) TxSky else TxBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenSection(tile.section) }
                            .testTag("gstr9_tile_${tile.section.code.lowercase(Locale.getDefault())}")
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
                                Text(
                                    tile.title,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (tile.highlighted) TxSkyDark else TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (tile.highlighted) TxSky else TxMutedLight,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    tile.subtitle,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    tile.metricLine,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = tile.metricColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    // Section 4: Generate Official Portal JSON Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(16.dp))
                    Text(
                        "Section 44 Annual Filing Ready",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxInk
                    )
                }
                ReportPillTag("JSON v2.4", TxSkyBg, TxSkyDark)
            }
            Button(
                onClick = onExportJson,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TxSky, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("gstr9_generate_portal_json_btn")
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Generate Official Portal JSON",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun Gstr9SummaryKpiCard(
    title: String,
    pill: String,
    pillBg: Color,
    pillText: Color,
    value: String,
    valueColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ReportPillTag(pill, pillBg, pillText)
            }
            Column {
                Text(
                    value,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun Gstr9OverviewFilterCard(
    selectedFy: String,
    selectedPeriod: String,
    dateRangeLabel: String,
    daysCountLabel: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit
) {
    var fyMenuExpanded by remember { mutableStateOf(false) }
    var periodMenuExpanded by remember { mutableStateOf(false) }
    val fyOptions = remember { com.example.ui.screens.reports.recentIndianFyOptions() }
    val periodOptions = listOf(
        "Full Year (Consolidated)",
        "H1 (Apr–Sep)",
        "H2 (Oct–Mar)",
        "Q1 (Apr–Jun)",
        "Q2 (Jul–Sep)",
        "Q3 (Oct–Dec)",
        "Q4 (Jan–Mar)",
        "All Time"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Financial Year", fontFamily = InterFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxMuted)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { fyMenuExpanded = true }
                                .testTag("gstr9_fy_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedFy, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = TxMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    DropdownMenu(expanded = fyMenuExpanded, onDismissRequest = { fyMenuExpanded = false }) {
                        fyOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                onClick = {
                                    onSelectFy(opt)
                                    fyMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Return Period", fontFamily = InterFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxMuted)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { periodMenuExpanded = true }
                                .testTag("gstr9_period_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    selectedPeriod,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = TxMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    DropdownMenu(expanded = periodMenuExpanded, onDismissRequest = { periodMenuExpanded = false }) {
                        periodOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                onClick = {
                                    onSelectPeriod(opt)
                                    periodMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TxMuted, modifier = Modifier.size(13.dp))
                    Text(dateRangeLabel, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxInkSub)
                }
                ReportPillTag(daysCountLabel, TxSurfaceMuted, TxInkSub)
            }

            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Search GSTR-9 tables, descriptions or tax values...",
                testTagName = "gstr9_overview_search"
            )
        }
    }
}

// =========================================================================
// SCREEN 2: TABLE 4 – OUTWARD SUPPLIES (CLAUSES 4A TO 4N)
// =========================================================================
@Composable
internal fun Gstr9Table4OutwardBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase(Locale.getDefault()).contains(q) }

    // Scope & Audit Bounds Filter Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TxSky))
                    Text("SCOPE & AUDIT BOUNDS", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                }
                ReportPillTag(data.dateRangeLabel, TxSurfaceMuted, TxInkSub)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Tax Year Scope", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                        Text(data.fyLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Aggregation Level", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                        Text(data.periodLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Filter by clause code (4A-4N) or description...",
                testTagName = "gstr9_table4_search"
            )
        }
    }

    // Executive KPI Grid
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("NET TAXABLE (4N)", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted)
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
                }
                Text(formatInrExact(data.net4NTaxable), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk)
                Text("100% Taxable Base", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = TxSkyDark)
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TOTAL OUTPUT TAX", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxSkyDark)
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(16.dp))
                }
                Text(formatInrExact(data.totalOutputTax), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxSkyDark)
                Text(
                    "CGST ${formatInrExact(data.net4NCgst)} + SGST ${formatInrExact(data.net4NSgst)}",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // Section Label
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Statutory Ledger Breakdown", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
        Text("Clause 4A to 4N", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
    }

    var anyVisible = false

    // 4A: B2C
    if (matches("4A", "B2C", "un-registered", "unregistered")) {
        anyVisible = true
        Gstr9Table4GridClauseCard(
            code = "4A",
            title = "Supplies to Un-registered Persons",
            subtitle = "B2C outward taxable turnover",
            badgeText = if (data.b2cCount > 0) "ACTIVE • ${data.b2cCount} INVS" else "NIL",
            isActive = data.b2cCount > 0,
            taxable = data.b2cTaxable,
            igst = data.b2cIgst,
            cgst = data.b2cCgst,
            sgst = data.b2cSgst
        )
    }

    // 4B: B2B (with Included Invoices Breakdown)
    if (matches("4B", "B2B", "registered", data.b2bInvoices.joinToString(" ") { "${it.invoiceNo} ${it.partyName}" })) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.2.dp, if (data.b2bInvoices.isNotEmpty()) TxSkyBorder else TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Gstr9ClauseCodeBadge("4B", bg = TxSky, textColor = Color.White)
                        Column {
                            Text("Supplies to Registered Persons", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                            Text("B2B regular outward taxable supplies", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                        }
                    }
                    ReportPillTag(
                        if (data.b2bInvoices.isNotEmpty()) "ACTIVE • ${data.b2bInvoices.size} INVS" else "NIL",
                        if (data.b2bInvoices.isNotEmpty()) TxSkyBg else TxSurfaceMuted,
                        if (data.b2bInvoices.isNotEmpty()) TxSkyDark else TxMuted
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr9MiniMetricCell("Taxable", formatInrExact(data.b2bTaxable), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                    Gstr9MiniMetricCell("IGST", formatInrExact(data.b2bIgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                    Gstr9MiniMetricCell("CGST", formatInrExact(data.b2bCgst), TxSkyDark, TxSurfaceSoft, Modifier.weight(1f))
                    Gstr9MiniMetricCell("SGST", formatInrExact(data.b2bSgst), TxSkyDark, TxSurfaceSoft, Modifier.weight(1f))
                }

                if (data.b2bInvoices.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("INCLUDED INVOICES BREAKDOWN", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted)
                                Text("Total Tax: ${formatInrExact(data.b2bCgst + data.b2bSgst + data.b2bIgst)}", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxSkyDark)
                            }
                            data.b2bInvoices.forEach { inv ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpenInvoiceDetail(inv.voucherId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
                                            Column {
                                                Text(inv.invoiceNo, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                                                Text(
                                                    "Taxable ${formatInrExact(inv.taxableValue)} • C ${formatInrExact(inv.cgst)} / S ${formatInrExact(inv.sgst)}",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 10.sp,
                                                    color = TxMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(formatInrExact(inv.grossTotal), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 4C–4G Compact Nil / Statutory Clauses
    data class SimpleClause(val code: String, val title: String, val sub: String, val label: String, val value: Double, val tags: String)
    val midClauses = listOf(
        SimpleClause("4C", "Zero Rated Supply (Export)", "Exports made on payment of IGST", "Declared Taxable Amount", 0.0, "4C zero rated export"),
        SimpleClause("4D", "Supply to SEZ Units/Developers", "On direct payment of integrated tax", "Declared Taxable Amount", 0.0, "4D sez developer"),
        SimpleClause("4E", "Deemed Exports", "Notified supplies treated as exports", "Declared Taxable Amount", 0.0, "4E deemed exports"),
        SimpleClause("4F", "Advances on Tax Paid", "Tax paid but invoice not issued during FY", "Uninvoiced Advance Base", 0.0, "4F advances received"),
        SimpleClause("4G", "Inward Reverse Charge (RCM)", "Supplies with tax payable by recipient", "RCM Inward Base", 0.0, "4G reverse charge rcm")
    )
    midClauses.forEach { c ->
        if (matches(c.code, c.title, c.tags)) {
            anyVisible = true
            Gstr9CompactClauseCard(c.code, c.title, c.sub, c.label, c.value)
        }
    }

    // 4H Sub-total (A to G)
    if (matches("4H", "sub-total", "subtotal", "aggregate")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Gstr9ClauseCodeBadge("4H", bg = TxSky, textColor = Color.White)
                        Column {
                            Text("Sub-total (A to G)", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxSkyDark)
                            Text("Gross outward statutory aggregate", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxInkSub)
                        }
                    }
                    ReportPillTag("SUB-SUM", TxCard, TxSkyDark)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr9MiniMetricCell("Taxable Sub-total", formatInrExact(data.subTotal4HTaxable), TxInk, TxCard, Modifier.weight(1f))
                    Gstr9MiniMetricCell("CGST + SGST", formatInrExact(data.subTotal4HCgst + data.subTotal4HSgst), TxSkyDark, TxCard, Modifier.weight(1f))
                    Gstr9MiniMetricCell("IGST Total", formatInrExact(data.subTotal4HIgst), TxInk, TxCard, Modifier.weight(1f))
                }
            }
        }
    }

    // 4I Credit Notes & 4J Debit Notes
    if (matches("4I", "credit notes", "reduction")) {
        anyVisible = true
        Gstr9CompactClauseCard("4I", "Credit Notes Issued", "In respect of transactions (B) to (E)", "Value Reduction Applied", data.creditNotesTaxable)
    }
    if (matches("4J", "debit notes", "addition")) {
        anyVisible = true
        Gstr9CompactClauseCard("4J", "Debit Notes Issued", "In respect of transactions (B) to (E)", "Value Addition Applied", data.debitNotesTaxable)
    }

    // 4N Final Net Taxable Supplies
    if (matches("4N", "net taxable", "final", "supplies")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.5.dp, TxSky),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Gstr9ClauseCodeBadge("4N", bg = TxSky, textColor = Color.White)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Net Taxable Supplies", fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = TxInk)
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = TxSky, modifier = Modifier.size(15.dp))
                            }
                            Text("Final Computed Base (H - I + J)", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                        }
                    }
                    ReportPillTag("FINAL 4N", TxSkyBg, TxSkyDark)
                }

                HorizontalDivider(color = TxBorder)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Net Annual Taxable Turnover", fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = TxInkSub)
                    Text(formatInrExact(data.net4NTaxable), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Central Tax (CGST)", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                            Text(formatInrExact(data.net4NCgst), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxSkyDark, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("State Tax (SGST)", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                            Text(formatInrExact(data.net4NSgst), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxSkyDark, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = TxSkyBg, border = BorderStroke(1.dp, TxSkyBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cumulative Tax Liability", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                        Text(formatInrExact(data.totalOutputTax), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = TxSkyDark)
                    }
                }
            }
        }
    }

    if (!anyVisible) {
        Gstr9EmptySearchCard(
            title = "No Table 4 Clauses Found",
            subtitle = "Try searching with '4B', 'B2B', 'advance', or 'notes'.",
            onReset = { onSearchChange("") }
        )
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}

@Composable
private fun Gstr9Table4GridClauseCard(
    code: String,
    title: String,
    subtitle: String,
    badgeText: String,
    isActive: Boolean,
    taxable: Double,
    igst: Double,
    cgst: Double,
    sgst: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, if (isActive) TxSkyBorder else TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Gstr9ClauseCodeBadge(code, bg = if (isActive) TxSky else TxSurfaceMuted, textColor = if (isActive) Color.White else TxInk)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    }
                }
                ReportPillTag(badgeText, if (isActive) TxSkyBg else TxSurfaceMuted, if (isActive) TxSkyDark else TxMuted)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr9MiniMetricCell("Taxable", formatInrExact(taxable), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("IGST", formatInrExact(igst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("CGST", formatInrExact(cgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("SGST", formatInrExact(sgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Gstr9CompactClauseCard(
    code: String,
    title: String,
    subtitle: String,
    valueLabel: String,
    amount: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Gstr9ClauseCodeBadge(code)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    }
                }
                ReportPillTag(if (amount > 0.0) formatInrExact(amount) else "NIL", TxSurfaceMuted, TxMuted)
            }
            Surface(shape = RoundedCornerShape(8.dp), color = TxSurfaceSoft, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(valueLabel, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    Text(formatInrExact(amount), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                }
            }
        }
    }
}

// =========================================================================
// SCREEN 3: TABLE 6 – ITC AVAILED (CLAUSES 6A TO 6O)
// =========================================================================
@Composable
internal fun Gstr9Table6ItcBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase(Locale.getDefault()).contains(q) }

    // Filter & Search Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReportPillTag(data.fyLabel, TxSkyBg, TxSkyDark)
                ReportPillTag("Full Year Return", TxEmeraldBg, TxEmeraldDark)
                ReportPillTag("Sec. 44", TxSurfaceMuted, TxInkSub)
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Filter clauses (e.g. 6B, Reverse Charge, ISD)...",
                testTagName = "gstr9_table6_search"
            )
        }
    }

    // Reconciled Master Status Hero Card (Clean White + Soft Emerald Accent)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxEmeraldBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TxEmerald))
                    Text("TABLE 6 STATUS", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxEmeraldDark)
                }
                Surface(shape = RoundedCornerShape(999.dp), color = TxEmeraldBg, border = BorderStroke(1.dp, TxEmeraldBorder)) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(12.dp))
                        Text("100% RECONCILED", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxEmeraldDark)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Text("Net ITC Difference (6A - 6O)", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    Text(formatInrExact(data.table6Variance), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = TxInk)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Variance Tolerance", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                    Text("Zero Variance (Pass)", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxEmeraldDark)
                }
            }
        }
    }

    var anyVisible = false

    // 6A: GSTR-3B Auto-Populated Benchmark
    if (matches("6A", "gstr-3b", "3b", "benchmark")) {
        anyVisible = true
        Gstr9ItcTotalCard(
            code = "6A",
            codeBg = TxSkyBg,
            codeColor = TxSkyDark,
            title = "ITC Availed via GSTR-3B",
            subtitle = "Sum total of Table 4A of FORM GSTR-3B",
            pillText = "Auto",
            pillBg = TxSkyBg,
            pillColor = TxSkyDark,
            totalLabel = "Gross ITC Availed",
            totalValue = data.totalItcAvailed,
            cgst = data.totalItcCgst,
            sgst = data.totalItcSgst,
            igst = data.totalItcIgst,
            accentBorder = false
        )
    }

    // 6B: Inward Supplies Breakdown (Inputs / Capital Goods / Input Services)
    if (matches("6B", "inward", "inputs", "capital goods", "services")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Gstr9ClauseCodeBadge("6B", bg = TxSkyBg, textColor = TxSkyDark)
                        Column {
                            Text("Inward Supplies (Standard)", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                            Text("Excl. imports & RCM; includes SEZ services", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                        }
                    }
                    ReportPillTag("100% Eligible", TxEmeraldBg, TxEmeraldDark)
                }

                // 1. Inputs
                Gstr9Table6CategorySubCard(
                    icon = Icons.Rounded.Inventory2,
                    iconTint = TxSky,
                    label = "Inputs",
                    totalText = "Total: ${formatInrExact(data.totalItcAvailed)}",
                    totalColor = TxSkyDark,
                    leftDetail = "Taxable: ${formatInrExact(data.itcInputsTaxable)}",
                    rightDetail = "CGST: ${formatInrExact(data.itcInputsCgst)} | SGST: ${formatInrExact(data.itcInputsSgst)}"
                )

                // 2. Capital Goods
                Gstr9Table6CategorySubCard(
                    icon = Icons.Rounded.PrecisionManufacturing,
                    iconTint = TxMuted,
                    label = "Capital Goods",
                    totalText = formatInrExact(data.itcCapitalTax),
                    totalColor = TxMuted,
                    leftDetail = "Taxable: ${formatInrExact(data.itcCapitalTaxable)}",
                    rightDetail = "Tax: ${formatInrExact(data.itcCapitalTax)}"
                )

                // 3. Input Services
                Gstr9Table6CategorySubCard(
                    icon = Icons.Rounded.SupportAgent,
                    iconTint = TxMuted,
                    label = "Input Services",
                    totalText = formatInrExact(data.itcServicesTax),
                    totalColor = TxMuted,
                    leftDetail = "Taxable: ${formatInrExact(data.itcServicesTaxable)}",
                    rightDetail = "Tax: ${formatInrExact(data.itcServicesTax)}"
                )
            }
        }
    }

    // 6C–6H Compact Rows
    val otherItcRows = listOf(
        Triple("6C", "Unregistered Persons (RCM)" to "Supplies liable to reverse charge", "Nil Inward"),
        Triple("6D", "Registered Persons (RCM)" to "Specified supplier reverse tax", "Nil Inward"),
        Triple("6E", "Import of Goods" to "Includes SEZ overseas bill of entry", "Nil Inward"),
        Triple("6F", "Import of Services" to "Excludes inward supplies from SEZ units", "Nil Inward"),
        Triple("6G", "ITC Received from ISD" to "Inward credit distribution ledger", "Nil ISD"),
        Triple("6H", "ITC Reclaimed under Act" to "Sec. 16(2) rule compliant repayments", "Nil Reclaimed")
    )
    otherItcRows.forEach { (code, titles, status) ->
        if (matches(code, titles.first, titles.second)) {
            anyVisible = true
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Gstr9ClauseCodeBadge(code)
                        Column {
                            Text(titles.first, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                            Text(titles.second, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatInrExact(0.0), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                        Text(status, fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                    }
                }
            }
        }
    }

    // 6O: Total ITC Availed
    if (matches("6O", "total", "availed", "cumulative")) {
        anyVisible = true
        Gstr9ItcTotalCard(
            code = "6O",
            codeBg = TxSky,
            codeColor = Color.White,
            title = "Total ITC Availed",
            subtitle = "Aggregate of clauses (6B through 6H)",
            pillText = "Cumulative",
            pillBg = TxSkyBg,
            pillColor = TxSkyDark,
            totalLabel = "Total Verified ITC",
            totalValue = data.totalItcAvailed,
            cgst = data.totalItcCgst,
            sgst = data.totalItcSgst,
            igst = data.totalItcIgst,
            accentBorder = true
        )
    }

    if (!anyVisible) {
        Gstr9EmptySearchCard(
            title = "No Table 6 Clauses Matched",
            subtitle = "Try searching '6A', '6B', 'Inputs', 'RCM', or 'ISD'.",
            onReset = { onSearchChange("") }
        )
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}

@Composable
private fun Gstr9Table6CategorySubCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    totalText: String,
    totalColor: Color,
    leftDetail: String,
    rightDetail: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                    Text(label, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                }
                Text(totalText, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = totalColor)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(leftDetail, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                Text(rightDetail, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TxInkSub)
            }
        }
    }
}

@Composable
private fun Gstr9ItcTotalCard(
    code: String,
    codeBg: Color,
    codeColor: Color,
    title: String,
    subtitle: String,
    pillText: String,
    pillBg: Color,
    pillColor: Color,
    totalLabel: String,
    totalValue: Double,
    cgst: Double,
    sgst: Double,
    igst: Double,
    accentBorder: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(if (accentBorder) 1.5.dp else 1.dp, if (accentBorder) TxSky else TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Gstr9ClauseCodeBadge(code, bg = codeBg, textColor = codeColor)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    }
                }
                ReportPillTag(pillText, pillBg, pillColor)
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(totalLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                        Text(formatInrExact(totalValue), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxSkyDark)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gstr9MiniMetricCell("CGST", formatInrExact(cgst), TxInk, TxCard, Modifier.weight(1f))
                        Gstr9MiniMetricCell("SGST", formatInrExact(sgst), TxInk, TxCard, Modifier.weight(1f))
                        Gstr9MiniMetricCell("IGST", formatInrExact(igst), TxInk, TxCard, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
