package com.example.ui.screens.reports.gstr1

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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.screens.reports.TxEmeraldAccent
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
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
import com.example.ui.theme.InterFontFamily

internal val GstrPrimaryNavy = Color(0xFF1E40AF)
internal val GstrDeepNavy = Color(0xFF0F172A)
internal val GstrSurfaceLow = Color(0xFFF8FAFC)
internal val GstrSurfaceContainer = Color(0xFFF1F5F9)
internal val GstrSecondaryFixed = Color(0xFFDBEAFE)

internal data class GstrQuadMetric(
    val label: String,
    val value: String,
    val caption: String,
    val valueColor: Color = TxInk,
    val accentBg: Color = TxSurfaceSoft
)

@Composable
internal fun Gstr1TableHeroBanner(
    filingBadge: String,
    title: String,
    companyLine: String,
    leftMetricLabel: String,
    leftMetricValue: String,
    rightMetricLabel: String,
    rightMetricValue: String,
    onReturnOverview: () -> Unit
) {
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder)
                ) {
                    Text(
                        text = filingBadge.uppercase(),
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        color = TxSkyDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onReturnOverview)
                        .testTag("gstr1_hero_return_overview")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Return to GSTR-1 Overview",
                            tint = TxInkSub,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "GSTR-1 Overview",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TxInkSub
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = companyLine,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 12.5.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = leftMetricLabel,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = leftMetricValue,
                            fontFamily = InterFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = TxEmeraldBg,
                    border = BorderStroke(1.dp, TxEmeraldBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = rightMetricLabel,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = TxEmeraldDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = rightMetricValue,
                            fontFamily = InterFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxEmeraldDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun Gstr1FourQuadSummary(
    title: String,
    periodBadge: String,
    quad1: GstrQuadMetric,
    quad2: GstrQuadMetric,
    quad3: GstrQuadMetric,
    quad4: GstrQuadMetric
) {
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
                Text(
                    text = title.uppercase(),
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = TxInk,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                ReportPillTag(
                    text = periodBadge,
                    bgColor = GstrSecondaryFixed,
                    textColor = GstrPrimaryNavy
                )
            }
            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                GstrQuadTile(quad1, Modifier.weight(1f))
                GstrQuadTile(quad2, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                GstrQuadTile(quad3, Modifier.weight(1f))
                GstrQuadTile(quad4, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GstrQuadTile(metric: GstrQuadMetric, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = metric.accentBg,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = metric.label,
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metric.value,
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = metric.valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metric.caption,
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = TxMutedLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun Gstr1PeriodSearchPillsCard(
    periodLabel: String,
    dateRangeLabel: String,
    searchPlaceholder: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    pills: List<String> = emptyList(),
    selectedPill: String = "",
    onSelectPill: (String) -> Unit = {},
    testTagPrefix: String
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
                .padding(10.dp),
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
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = TxSky,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$periodLabel • $dateRangeLabel",
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInk
                    )
                }
                ReportPillTag(
                    text = "Active Period",
                    bgColor = TxEmeraldBg,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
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
                                fontSize = 11.5.sp,
                                lineHeight = 14.5.sp,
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
                                fontSize = 11.5.sp,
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

            if (pills.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pills.forEach { pill ->
                        val active = pill == selectedPill
                        Surface(
                            shape = CircleShape,
                            color = if (active) TxSkyBg else TxSurfaceSoft,
                            border = BorderStroke(
                                1.dp,
                                if (active) TxSky else TxBorder
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectPill(pill) }
                                .testTag("${testTagPrefix}_pill_${pill.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = pill,
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 13.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) TxSkyDark else TxInkSub,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Gstr1EmptyTableCard(
    icon: ImageVector,
    statusPill: String,
    title: String,
    subtitle: String,
    onReturnOverview: () -> Unit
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
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = GstrSurfaceContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = GstrPrimaryNavy,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            ReportPillTag(
                text = statusPill,
                bgColor = TxEmeraldBg,
                textColor = TxEmeraldDark,
                borderColor = TxEmeraldBorder
            )
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TxInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                lineHeight = 15.5.sp,
                color = TxMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = TxSky,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onReturnOverview)
                    .testTag("gstr1_empty_return_overview")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Return to GSTR-1 Overview",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
internal fun Gstr1InfoCalloutCard(
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = GstrSurfaceLow,
        border = BorderStroke(1.dp, TxSkyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = GstrPrimaryNavy,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = GstrPrimaryNavy
                )
                Text(
                    text = body,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TxInkSub
                )
            }
        }
    }
}

@Composable
internal fun Gstr1VerificationSealCard(
    title: String,
    body: String,
    hashCode: String
) {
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
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = TxEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = title,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                ReportPillTag(
                    text = "SHA-256 Verified",
                    bgColor = TxCard,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
                )
            }
            Text(
                text = body,
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.5.sp,
                color = TxMuted
            )
            Text(
                text = "HASH: $hashCode",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = GstrPrimaryNavy
            )
        }
    }
}
