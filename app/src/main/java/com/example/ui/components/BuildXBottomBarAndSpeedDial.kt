package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.VoucherType
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.TealTileBg
import com.example.viewmodel.AppScreen

/** Visible height of the global bottom nav bar (excluding the system navigation bar inset). */
val BuildXBottomNavBarHeight = 66.dp

/** Full visual height of the global bottom nav bar including the elevated center Add FAB. */
val BuildXBottomNavTotalHeight = 78.dp

/**
 * Reserves space for the global bottom nav bar (including elevated center Add button) on the
 * screen host: system navigation bar inset + [BuildXBottomNavTotalHeight]. windowInsetsPadding
 * consumes the bottom navigation-bar inset so nested bottom docks don't double-pad.
 */
@Composable
fun Modifier.buildXBottomNavContentPadding(): Modifier = this
    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    .padding(bottom = BuildXBottomNavTotalHeight)

@Composable
fun BuildXBottomNavBar(
    currentScreen: AppScreen,
    quickCreateOpen: Boolean,
    onSelectScreen: (AppScreen) -> Unit,
    onToggleQuickCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fabRotation by animateFloatAsState(
        targetValue = if (quickCreateOpen) 45f else 0f,
        animationSpec = spring(),
        label = "quick_create_rotation"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, SurfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .height(BuildXBottomNavBarHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    icon = Icons.Rounded.ReceiptLong,
                    label = stringResource(R.string.nav_sale),
                    selected = currentScreen == AppScreen.DASHBOARD || currentScreen == AppScreen.SALE_LIST,
                    testTag = "bottom_nav_sale",
                    onClick = { onSelectScreen(AppScreen.SALE_LIST) }
                )
                BottomNavItem(
                    icon = Icons.Rounded.ArrowDownward,
                    label = stringResource(R.string.nav_pay_in),
                    selected = currentScreen == AppScreen.PAY_IN,
                    testTag = "bottom_nav_pay_in",
                    onClick = { onSelectScreen(AppScreen.PAY_IN) }
                )

                // Equal-width centre slot reserved for the elevated FAB (never overlaps items)
                Spacer(modifier = Modifier.weight(1f))

                BottomNavItem(
                    icon = Icons.Rounded.ShoppingBag,
                    label = stringResource(R.string.nav_purchase),
                    selected = currentScreen == AppScreen.PURCHASE_LIST,
                    testTag = "bottom_nav_purchase",
                    onClick = { onSelectScreen(AppScreen.PURCHASE_LIST) }
                )
                BottomNavItem(
                    icon = Icons.Rounded.ArrowUpward,
                    label = stringResource(R.string.nav_pay_out),
                    selected = currentScreen == AppScreen.PAY_OUT,
                    testTag = "bottom_nav_pay_out",
                    onClick = { onSelectScreen(AppScreen.PAY_OUT) }
                )
            }
        }

        // Elevated Center Quick Create FAB (sits cleanly inside center slot without overlapping nav tabs)
        Box(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(bottom = 22.dp)
                .size(54.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, spotColor = Secondary)
                .clip(CircleShape)
                .background(if (quickCreateOpen) Primary else Secondary)
                .clickable(onClick = onToggleQuickCreate)
                .testTag("quick_create_fab"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_quick_create),
                tint = Color.White,
                modifier = Modifier
                    .size(28.dp)
                    .rotate(fabRotation)
            )
        }
    }
}

@Composable
private fun RowScope.BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tint = if (selected) Secondary else OnSurfaceVariant
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QuickCreateSpeedDialOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSelectVoucher: (String) -> Unit,
    onSelectNewItem: () -> Unit,
    onSelectExpense: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x660F172A))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.94f) + slideInVertically { it / 4 },
        exit = fadeOut() + scaleOut(targetScale = 0.94f) + slideOutVertically { it / 4 },
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(bottom = 90.dp, start = 16.dp, end = 16.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.quick_create_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.quick_create_subtitle),
                                fontSize = 11.sp,
                                color = SlateMuted
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close_menu),
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickCreateTile(
                                title = "Sale Invoice",
                                subtitle = "New Sale",
                                icon = Icons.Rounded.ReceiptLong,
                                iconBg = Secondary,
                                cardBg = BlueSoftBg,
                                borderColor = BlueSoftBorder,
                                testTag = "quick_create_sale",
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectVoucher(VoucherType.SALE) }
                            )
                            QuickCreateTile(
                                title = "Payment-In",
                                subtitle = "Collect Cash",
                                icon = Icons.Rounded.Payments,
                                iconBg = ReceivableSubText,
                                cardBg = Color(0xFFF0FDFA),
                                borderColor = TealTileBg,
                                testTag = "quick_create_pay_in",
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectVoucher(VoucherType.PAY_IN) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickCreateTile(
                                title = "Payment-Out",
                                subtitle = "Vendor Pay",
                                icon = Icons.Rounded.Payments,
                                iconBg = Error,
                                cardBg = Color(0xFFFFF5F5),
                                borderColor = ErrorContainer,
                                testTag = "quick_create_pay_out",
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectVoucher(VoucherType.PAY_OUT) }
                            )
                            QuickCreateTile(
                                title = "New Item",
                                subtitle = "Stock/Service",
                                icon = Icons.Rounded.Inventory2,
                                iconBg = Primary,
                                cardBg = BlueSoftBg,
                                borderColor = BlueSoftBorder,
                                testTag = "quick_create_item",
                                modifier = Modifier.weight(1f),
                                onClick = onSelectNewItem
                            )
                        }
                        if (onSelectExpense != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QuickCreateTile(
                                    title = "Purchase Bill",
                                    subtitle = "Supplier Stock",
                                    icon = Icons.Rounded.ReceiptLong,
                                    iconBg = Secondary,
                                    cardBg = BlueSoftBg,
                                    borderColor = BlueSoftBorder,
                                    testTag = "quick_create_purchase",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onSelectVoucher(VoucherType.PURCHASE) }
                                )
                                QuickCreateTile(
                                    title = "Expense",
                                    subtitle = "Rent / Utility",
                                    icon = Icons.Rounded.Payments,
                                    iconBg = Color(0xFFD97706),
                                    cardBg = Color(0xFFFFFBEB),
                                    borderColor = Color(0xFFFDE68A),
                                    testTag = "quick_create_expense",
                                    modifier = Modifier.weight(1f),
                                    onClick = onSelectExpense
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
private fun QuickCreateTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    cardBg: Color,
    borderColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
