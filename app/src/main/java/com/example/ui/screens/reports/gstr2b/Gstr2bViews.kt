package com.example.ui.screens.reports.gstr2b

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportEmptyCard
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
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
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.theme.InterFontFamily
import java.util.Locale

// =========================================================================
// SHARED CLEAN LIGHT COMPONENTS (MATCHING OTHER BUILDX REPORT PAGES)
// =========================================================================
@Composable
internal fun Gstr2bPeriodAndSearchCard(
    selectedFy: String,
    selectedPeriod: String,
    dateRangeLabel: String,
    searchQuery: String,
    searchPlaceholder: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    testTagPrefix: String
) {
    var fyExpanded by remember { mutableStateOf(false) }
    var periodExpanded by remember { mutableStateOf(false) }
    val fyOptions = remember { com.example.ui.screens.reports.recentIndianFyOptions() }
    val periodOptions = remember {
        listOf("Full FY") +
            com.example.ui.screens.reports.recentMonthPeriodLabels(3, fullMonthName = false) +
            listOf("Q1 (Apr–Jun)", "Q2 (Jul–Sep)", "Q3 (Oct–Dec)", "Q4 (Jan–Mar)", "All Time")
    }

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { fyExpanded = true }
                            .testTag("${testTagPrefix}_fy_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = selectedFy,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TxInk
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TxMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = fyExpanded, onDismissRequest = { fyExpanded = false }) {
                        fyOptions.forEach { fy ->
                            DropdownMenuItem(
                                text = { Text(fy, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                onClick = {
                                    onSelectFy(fy)
                                    fyExpanded = false
                                }
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { periodExpanded = true }
                            .testTag("${testTagPrefix}_period_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = selectedPeriod,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxSkyDark
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TxSkyDark,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = periodExpanded, onDismissRequest = { periodExpanded = false }) {
                        periodOptions.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                onClick = {
                                    onSelectPeriod(p)
                                    periodExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = dateRangeLabel,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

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
                                text = searchPlaceholder,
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
                                .testTag("${testTagPrefix}_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = TxMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onSearchChange("") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun Gstr2bKpiRibbon(
    leftLabel: String,
    rightMetric1Label: String,
    rightMetric1Value: String,
    rightMetric2Label: String,
    rightMetric2Value: String,
    rightMetric2Color: Color = TxSkyDark
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxSkyBg,
        border = BorderStroke(1.dp, TxSkyBorder),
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
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(TxSky)
                )
                Text(
                    text = leftLabel,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(rightMetric1Label, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                    Text(rightMetric1Value, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(rightMetric2Label, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                    Text(rightMetric2Value, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = rightMetric2Color)
                }
            }
        }
    }
}

@Composable
internal fun Gstr2bReturnOverviewButton(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxSkyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("gstr2b_return_overview_button")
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
                text = "Return to GSTR-2B Overview",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TxSkyDark
            )
        }
    }
}

// =========================================================================
// VIEW 1: GSTR-2B / ITC OVERVIEW (code_c9b7018d.html)
// =========================================================================
@Composable
internal fun Gstr2bOverviewBody(
    data: Gstr2bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    searchQuery: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSection: (Gstr2bSection) -> Unit
) {
    val topSupplier = data.supplierSummaries.firstOrNull()?.supplierName ?: "No Suppliers"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr2bPeriodAndSearchCard(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            searchPlaceholder = "Search supplier, bill number, GSTIN...",
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = onSearchChange,
            testTagPrefix = "gstr2b_overview"
        )

        // Rule 36(4) Inward ITC Limit Alert Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSky,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Rule 36(4) Inward ITC Limit",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                        ReportPillTag(
                            text = "Active ${selectedFy.replace("20", "")}",
                            bgColor = TxCard,
                            textColor = TxSkyDark,
                            borderColor = TxSkyBorder
                        )
                    }
                    Text(
                        text = "ITC claim restricted to auto-drafted GSTR-2B inward statement. Unmatched claims flagged for verification.",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxInkSub
                    )
                }
            }
        }

        // SECTION BOX • STATUTORY MODULES (4 Navigable Tiles)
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
                                .background(TxSky)
                        )
                        Text(
                            text = "SECTION BOX • STATUTORY MODULES",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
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

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gstr2bModuleTile(
                        title = "Inward ITC Register",
                        badgeText = "${data.eligibleBills.size} Bill${if (data.eligibleBills.size == 1) "" else "s"}",
                        badgeBg = TxSkyBg,
                        badgeFg = TxSkyDark,
                        badgeBorder = TxSkyBorder,
                        subtitle = "Table 4A Filing",
                        metricLine = "${formatInrExact(data.eligibleTaxable)} • ${formatInrExact(data.eligibleItc)} ITC",
                        metricColor = TxInkSub,
                        testTag = "gstr2b_tile_inward",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr2bSection.INWARD_REGISTER) }
                    )
                    Gstr2bModuleTile(
                        title = "Supplier-wise Summary",
                        badgeText = "${data.supplierSummaries.size} Active",
                        badgeBg = TxSkyBg,
                        badgeFg = TxSkyDark,
                        badgeBorder = TxSkyBorder,
                        subtitle = "Consolidated Accumulation",
                        metricLine = topSupplier,
                        metricColor = TxInkSub,
                        testTag = "gstr2b_tile_supplier",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr2bSection.SUPPLIER_SUMMARY) }
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gstr2bModuleTile(
                        title = "Ineligible & Blocked ITC",
                        badgeText = "${data.blockedBills.size}",
                        badgeBg = TxSurfaceMuted,
                        badgeFg = TxInkSub,
                        badgeBorder = TxBorder,
                        subtitle = "Sec 17(5) Audit & Credits",
                        metricLine = "${formatInrExact(data.blockedItc)} Disallowed",
                        metricColor = TxInkSub,
                        testTag = "gstr2b_tile_blocked",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr2bSection.INELIGIBLE_ITC) }
                    )
                    Gstr2bModuleTile(
                        title = "GSTR-2B Statement",
                        badgeText = if (data.pendingMatchCount > 0) "${data.pendingMatchCount} Pending" else "Matched",
                        badgeBg = if (data.pendingMatchCount > 0) TxRoseBg else TxEmeraldBg,
                        badgeFg = if (data.pendingMatchCount > 0) TxRoseDark else TxEmeraldDark,
                        badgeBorder = if (data.pendingMatchCount > 0) TxRoseBorder else TxEmeraldBorder,
                        subtitle = "Books vs Portal 2B Matching",
                        metricLine = if (data.pendingMatchCount > 0) "${data.pendingMatchCount} Voucher Pending Match" else "100% Reconciled",
                        metricColor = if (data.pendingMatchCount > 0) TxSkyDark else TxEmeraldDark,
                        testTag = "gstr2b_tile_recon",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSection(Gstr2bSection.RECONCILIATION) }
                    )
                }
            }
        }

        // Ledger Snapshot Strip
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = TxSky,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Eligible ITC Pool:",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(data.eligibleItc),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxEmeraldDark
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Taxable:",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(data.eligibleTaxable),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                }
            }
        }

        // Statutory Footer
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = TxSurfaceMuted,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = TxEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "CGST Sec 16(2)(aa) & Rule 36(4) Ready",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInkSub
                    )
                }
                ReportPillTag(
                    text = "GSTR-3B Sync",
                    bgColor = TxCard,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
                )
            }
        }
    }
}

@Composable
private fun Gstr2bModuleTile(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    badgeBorder: Color,
    subtitle: String,
    metricLine: String,
    metricColor: Color,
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
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = badgeBg,
                    border = BorderStroke(0.8.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metricLine,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = metricColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// VIEW 2: INWARD ITC REGISTER (code_a33dc351.html)
// =========================================================================
@Composable
internal fun Gstr2bInwardRegisterBody(
    data: Gstr2bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.eligibleBills, q) {
        if (q.isEmpty()) data.eligibleBills
        else data.eligibleBills.filter {
            it.billNo.lowercase(Locale.getDefault()).contains(q) ||
                it.supplierName.lowercase(Locale.getDefault()).contains(q) ||
                it.supplierGstin.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val taxableSum = filtered.sumOf { it.taxableValue }
    val cgstSum = filtered.sumOf { it.cgst }
    val sgstSum = filtered.sumOf { it.sgst }
    val igstSum = filtered.sumOf { it.igst }
    val itcSum = filtered.sumOf { it.totalItc }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Title Summary Card (Clean white)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(
                        text = "Table 4A Filing • Inward ITC",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                    Text(
                        text = "${filtered.size} Purchase Bill${if (filtered.size == 1) "" else "s"}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxSkyDark
                    )
                }
                Text(
                    text = "GSTR-2B / ITC – Inward ITC Register",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
            }
        }

        // Rule 36(4) Statutory Notice
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = TxSkyBg,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Policy,
                    contentDescription = null,
                    tint = TxSky,
                    modifier = Modifier.size(17.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Statutory Compliance Note • Rule 36(4)",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = "Availment restricted strictly to ITC auto-populated in GSTR-2B. Unreflected inward supplies cannot be claimed in Table 4(A)(5).",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxInkSub
                    )
                }
            }
        }

        Gstr2bPeriodAndSearchCard(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            searchPlaceholder = "Search supplier, GSTIN or bill no...",
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = { searchQuery = it },
            testTagPrefix = "gstr2b_inward"
        )

        Gstr2bKpiRibbon(
            leftLabel = "${filtered.size} Inward Purchase Bill${if (filtered.size == 1) "" else "s"}",
            rightMetric1Label = "Purchases",
            rightMetric1Value = formatInrExact(taxableSum),
            rightMetric2Label = "Eligible ITC",
            rightMetric2Value = formatInrExact(itcSum),
            rightMetric2Color = TxEmeraldDark
        )

        if (filtered.isEmpty()) {
            ReportEmptyCard(
                title = "No eligible inward purchase bills",
                subtitle = "Record a GST purchase voucher with supplier GSTIN to populate your GSTR-2B Inward ITC Register."
            )
        } else {
            filtered.forEach { bill ->
                Gstr2bBillCard(bill = bill)
            }
        }

        // Clean Light Total Register Summary Card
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
                    Text(
                        text = "TOTAL REGISTER SUMMARY",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = "${filtered.size} Bill${if (filtered.size == 1) "" else "s"}",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark
                    )
                }
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Total Taxable Value", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                            Text(formatInrExact(taxableSum), fontFamily = InterFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = TxInk)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Total Tax Credit (ITC)", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxEmeraldDark)
                            Text(formatInrExact(itcSum), fontFamily = InterFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = TxEmeraldDark)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("CGST: ${formatInrExact(cgstSum)}", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = TxInkSub)
                    Text("SGST: ${formatInrExact(sgstSum)}", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = TxInkSub)
                    Text("IGST: ${formatInrExact(igstSum)}", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = TxIndigoDark)
                }
            }
        }

        Gstr2bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr2bBillCard(bill: Gstr2bBillRow) {
    val halfRate = bill.gstRate / 2.0
    val halfLabel = if (halfRate % 1.0 == 0.0) "${halfRate.toInt()}%" else "$halfRate%"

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
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxSkyBg,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Bill # ${bill.billNo}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                        Text(
                            text = "Dated ${bill.dateLabel}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                    }
                }
                ReportPillTag(
                    text = "Eligible",
                    bgColor = TxEmeraldBg,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
                )
            }

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = bill.supplierName.uppercase(Locale.getDefault()),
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
                            text = "GSTIN: ${bill.supplierGstin}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxInkSub
                        )
                        ReportPillTag(
                            text = if (bill.isRegisteredSupplier) "Active GSTIN" else "URP",
                            bgColor = TxSurfaceMuted,
                            textColor = TxInkSub
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Gstr2bTaxQuadCell("Taxable Val", formatInrExact(bill.taxableValue), TxInk, Modifier.weight(1f))
                Gstr2bTaxQuadCell("CGST $halfLabel", formatInrExact(bill.cgst), TxInkSub, Modifier.weight(1f))
                Gstr2bTaxQuadCell("SGST $halfLabel", formatInrExact(bill.sgst), TxInkSub, Modifier.weight(1f))
                Gstr2bTaxQuadCell("IGST", formatInrExact(bill.igst), if (bill.igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = TxSky,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Valid B2B Inward ITC",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxMuted
                        )
                    }
                    Text(
                        text = "100% Assessed • Total ${formatInrExact(bill.totalItc)}",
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
}

// =========================================================================
// VIEW 3: SUPPLIER-WISE SUMMARY (code_d3c12631.html)
// =========================================================================
@Composable
internal fun Gstr2bSupplierSummaryBody(
    data: Gstr2bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.supplierSummaries, q) {
        if (q.isEmpty()) data.supplierSummaries
        else data.supplierSummaries.filter {
            it.supplierName.lowercase(Locale.getDefault()).contains(q) ||
                it.gstin.lowercase(Locale.getDefault()).contains(q) ||
                it.category.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val inwardTotal = filtered.sumOf { it.taxableValue }
    val cgstTotal = filtered.sumOf { it.cgst }
    val sgstTotal = filtered.sumOf { it.sgst }
    val igstTotal = filtered.sumOf { it.igst }
    val itcTotal = filtered.sumOf { it.totalItc }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(
                        text = "Statutory Notice • Rule 36(4)",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                    ReportPillTag(
                        text = "${data.eligibleBills.size} Purchase Bill${if (data.eligibleBills.size == 1) "" else "s"}",
                        bgColor = TxSurfaceSoft,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }
                Text(
                    text = "GSTR-2B / ITC – Supplier-wise Summary",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Supplier-wise consolidated inward supplies and input tax credit accumulation.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxMuted
                )
            }
        }

        Gstr2bPeriodAndSearchCard(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            searchPlaceholder = "Search supplier, trade name or GSTIN...",
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = { searchQuery = it },
            testTagPrefix = "gstr2b_supplier"
        )

        Gstr2bKpiRibbon(
            leftLabel = "${filtered.size} Supplier Record${if (filtered.size == 1) "" else "s"}",
            rightMetric1Label = "Inward",
            rightMetric1Value = formatInrExact(inwardTotal),
            rightMetric2Label = "Eligible ITC",
            rightMetric2Value = formatInrExact(itcTotal),
            rightMetric2Color = TxEmeraldDark
        )

        if (filtered.isEmpty()) {
            ReportEmptyCard(
                title = "No supplier inward records matched",
                subtitle = "Try clearing the supplier search filter or record a purchase bill."
            )
        } else {
            filtered.forEach { sup ->
                Gstr2bSupplierCard(supplier = sup)
            }
        }

        // Period Cumulative Totals Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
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
                    Text(
                        text = "PERIOD CUMULATIVE TOTALS",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = selectedFy,
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxMuted
                    )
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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Inward Purchases", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted)
                        Text(formatInrExact(inwardTotal), fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr2bTaxQuadCell("Total CGST", formatInrExact(cgstTotal), TxInk, Modifier.weight(1f))
                    Gstr2bTaxQuadCell("Total SGST", formatInrExact(sgstTotal), TxInk, Modifier.weight(1f))
                    Gstr2bTaxQuadCell("Total IGST", formatInrExact(igstTotal), if (igstTotal > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Available ITC", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    Text(formatInrExact(itcTotal), fontFamily = InterFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                }
            }
        }

        Gstr2bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr2bSupplierCard(supplier: Gstr2bSupplierRow) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = supplier.initials,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxSkyDark
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = supplier.supplierName.uppercase(Locale.getDefault()),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${supplier.category}  •  ${supplier.billCount} Inward Bill${if (supplier.billCount == 1) "" else "s"}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxSkyDark,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = supplier.gstin,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = TxEmerald,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Eligible - Valid B2B Inward",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxEmeraldDark
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Gstr2bTaxQuadCell("Taxable", formatInrExact(supplier.taxableValue), TxInk, Modifier.weight(1f))
                Gstr2bTaxQuadCell("CGST", formatInrExact(supplier.cgst), TxInkSub, Modifier.weight(1f))
                Gstr2bTaxQuadCell("SGST", formatInrExact(supplier.sgst), TxInkSub, Modifier.weight(1f))
                Gstr2bTaxQuadCell("IGST", formatInrExact(supplier.igst), if (supplier.igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tax Accumulation:", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, color = TxMuted)
                Text(
                    text = "${formatInrExact(supplier.totalItc)} (Eligible ITC)",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxSkyDark
                )
            }
        }
    }
}

@Composable
internal fun Gstr2bTaxQuadCell(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = TxSurfaceSoft,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = TxMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
