package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SkyBadgeBg
import com.example.ui.theme.SkyBadgeBorder
import com.example.ui.theme.SkyBadgeText
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceContainer
import java.util.Locale

/**
 * Unified Clean Light Accounting Top Bar shared across all existing and future screens
 * in BuildX GST (matching the clean white header + rounded slate back button +
 * sky-blue category badge + right-aligned company/FY metadata or contextual actions).
 */
@Composable
fun BuildXTopBar(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    companyName: String = "BLUEBIRD ENTERPRISE",
    fiscalYear: String = "FY 2026-27",
    onBack: () -> Unit,
    backIcon: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
    backContentDescription: String = stringResource(R.string.cd_go_back),
    backTestTag: String? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val resolvedSubtitle = when {
        !subtitle.isNullOrBlank() -> subtitle.trim()
        !badgeText.isNullOrBlank() -> badgeText.trim()
        else -> null
    }

    Surface(
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BuildXTopBarIconButton(
                        icon = backIcon,
                        contentDescription = backContentDescription,
                        onClick = onBack,
                        containerColor = SlateBg,
                        iconTint = OnSurfaceVariant,
                        testTag = backTestTag
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!resolvedSubtitle.isNullOrBlank()) {
                            Text(
                                text = resolvedSubtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (trailingContent != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            content = trailingContent
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = companyName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fiscalYear,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateLight,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (bottomContent != null) {
                    bottomContent()
                }
            }
            HorizontalDivider(color = CardStroke, thickness = 1.dp)
        }
    }
}

@Composable
fun BuildXTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    containerColor: Color = Color.White,
    borderColor: Color = CardStroke,
    iconTint: Color = SlateMuted,
    testTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun BuildXTopBarPill(
    text: String,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    filled: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null
) {
    val bgColor = if (filled) Secondary else SkyBadgeBg
    val contentColor = if (filled) Color.White else SkyBadgeText
    val borderColor = if (filled) Secondary else SkyBadgeBorder

    val baseModifier = Modifier
        .clip(RoundedCornerShape(9.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = baseModifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun BuildXSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    focusRequester: FocusRequester? = null
) {
    val activeFocusRequester = focusRequester ?: remember { FocusRequester() }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable { activeFocusRequester.requestFocus() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = SlateLight,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.5.sp,
                        color = SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurface
                    ),
                    cursorBrush = SolidColor(Secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(activeFocusRequester)
                        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Signature dotted section heading (e.g. "● STATEMENT PARTICULARS   5 Accounting Groups").
 */
@Composable
fun BuildXSectionLabel(
    title: String,
    dotColor: Color = Secondary,
    trailingCaption: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = OnSurface
        )
        if (!trailingCaption.isNullOrBlank()) {
            Text(
                text = trailingCaption,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = SlateMuted
            )
        }
    }
}

/**
 * Reusable Clean Light Section Card:
 * white 12dp card, subtle border, clean tinted header with icon + title + caption,
 * divided ledger rows, and optional subtotal footer strip.
 */
@Composable
fun BuildXSectionCard(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    sectionBadge: String,
    modifier: Modifier = Modifier,
    footerContent: (@Composable RowScope.() -> Unit)? = null,
    footerBg: Color = SlateBg,
    footerBorderColor: Color = CardStroke,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }

                Text(
                    text = sectionBadge,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlateMuted
                )
            }
            HorizontalDivider(color = CardStroke, thickness = 1.dp)

            // Body Rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                content = content
            )

            // Optional Subtotal Footer Strip
            if (footerContent != null) {
                HorizontalDivider(color = footerBorderColor, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(footerBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    content = footerContent
                )
            }
        }
    }
}

@Composable
fun BuildXSignLedgerRow(
    label: String,
    amountText: String,
    isPositive: Boolean,
    amountColor: Color = OnSurface,
    isZeroMuted: Boolean = false,
    showDivider: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (isPositive) ReceivableBg else PayableBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPositive) "+" else "-",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPositive) ReceivableSubText else PayableSubText
                    )
                }
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = amountText,
                fontSize = 13.sp,
                fontWeight = if (isZeroMuted) FontWeight.Medium else FontWeight.Bold,
                color = if (isZeroMuted) SlateLight else amountColor
            )
        }
        if (showDivider) {
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)
        }
    }
}

@Composable
fun BuildXBottomBarContainer(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        color = Color.White,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = CardStroke, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}
