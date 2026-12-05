package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LoyaltyCustomerAccount
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXSectionLabel
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.BlueTileBg
import com.example.ui.theme.CardStroke
import com.example.ui.theme.EmeraldBorderStrong
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableAccentRed
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SkyBadgeBg
import com.example.ui.theme.SkyBadgeBorder
import com.example.ui.theme.SkyBadgeText
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.formatInr
import java.util.Locale

private enum class LoyaltyTab(val label: String) {
    CUSTOMERS("Customer Wise"),
    TRANSACTIONS("Point Transactions"),
    REDEMPTIONS("Redemptions"),
    ANALYTICS("Reports & Analytics")
}

private enum class LoyaltyStatusFilter(val label: String) {
    ACTIVE("Active Only"),
    ALL("All Statuses"),
    INACTIVE("Inactive Only")
}

private enum class LoyaltySortMode(val label: String) {
    DEFAULT("Default"),
    HIGHEST_POINTS("Highest Points"),
    NAME_AZ("Name A-Z")
}

@Composable
fun LoyaltyPointsScreen(
    accounts: List<LoyaltyCustomerAccount>,
    engineEnabled: Boolean,
    accrualPercent: Double,
    pointValueInr: Double,
    companyName: String = "BLUEBIRD ENTERPRISE",
    onBack: () -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    onCreditOrRedeemPoints: (partyId: Long, points: Int, isRedeem: Boolean, reason: String) -> Unit,
    onTogglePartyActive: (Long) -> Unit,
    onToggleGlobalEngine: () -> Unit,
    onUpdateSettings: (accrualPercent: Double, pointValueInr: Double) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val listState = rememberLazyListState()

    var selectedTab by remember { mutableStateOf(LoyaltyTab.CUSTOMERS) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("All Groups") }
    var statusFilter by remember { mutableStateOf(LoyaltyStatusFilter.ACTIVE) }
    var sortMode by remember { mutableStateOf(LoyaltySortMode.DEFAULT) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    var currentPage by remember { mutableIntStateOf(1) }
    var pageSize by remember { mutableIntStateOf(20) }
    var pageSizeExpanded by remember { mutableStateOf(false) }

    var showRulebookDialog by remember { mutableStateOf(false) }
    var quickPointsTarget by remember { mutableStateOf<LoyaltyCustomerAccount?>(null) }

    val availableGroups = remember(accounts) {
        listOf("All Groups") + accounts.map { it.partyGroup }.distinct().sorted()
    }
    val distinctGroupCount = (availableGroups.size - 1).coerceAtLeast(1)

    val withPointsCount = remember(accounts) { accounts.count { it.availablePoints > 0 || it.earnedPoints > 0 } }
    val totalEarned = remember(accounts) { accounts.sumOf { it.earnedPoints } }
    val totalRedeemed = remember(accounts) { accounts.sumOf { it.redeemedPoints } }
    val totalAvailable = remember(accounts) { accounts.sumOf { it.availablePoints } }

    val allTransactions = remember(accounts) {
        accounts.flatMap { it.transactions }.sortedByDescending { it.id }
    }
    val redemptionTransactions = remember(allTransactions) {
        allTransactions.filter { it.pointsDelta < 0 || it.type == "REDEMPTION" }
    }

    val filteredAccounts = remember(accounts, searchQuery, selectedGroup, statusFilter, sortMode) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        val base = accounts.filter { acc ->
            val matchesStatus = when (statusFilter) {
                LoyaltyStatusFilter.ALL -> true
                LoyaltyStatusFilter.ACTIVE -> acc.isActive
                LoyaltyStatusFilter.INACTIVE -> !acc.isActive
            }
            val matchesGroup = selectedGroup == "All Groups" || acc.partyGroup == selectedGroup
            val matchesQuery = q.isEmpty() ||
                acc.partyName.lowercase(Locale.getDefault()).contains(q) ||
                acc.area.lowercase(Locale.getDefault()).contains(q) ||
                acc.phone.lowercase(Locale.getDefault()).contains(q) ||
                acc.gstin.lowercase(Locale.getDefault()).contains(q) ||
                acc.partyGroup.lowercase(Locale.getDefault()).contains(q)
            matchesStatus && matchesGroup && matchesQuery
        }
        when (sortMode) {
            LoyaltySortMode.DEFAULT -> base
            LoyaltySortMode.HIGHEST_POINTS -> base.sortedByDescending { it.availablePoints }
            LoyaltySortMode.NAME_AZ -> base.sortedBy { it.partyName }
        }
    }

    val totalPages = ((filteredAccounts.size - 1).coerceAtLeast(0) / pageSize) + 1
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIdx = (safePage - 1) * pageSize
    val pagedAccounts = remember(filteredAccounts, safePage, pageSize) {
        if (filteredAccounts.isEmpty()) emptyList()
        else filteredAccounts.subList(startIdx, (startIdx + pageSize).coerceAtMost(filteredAccounts.size))
    }

    fun shareAccountStatement(acc: LoyaltyCustomerAccount) {
        val worth = acc.availablePoints * pointValueInr
        val msg = "Loyalty Statement (${acc.accountCode})\n${acc.partyName}\nAvailable: ${acc.availablePoints} pts (${formatInr(worth)})\nEarned: ${acc.earnedPoints} pts • Redeemed: ${acc.redeemedPoints} pts"
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            context.startActivity(Intent.createChooser(intent, "Share Statement"))
        }.onFailure {
            onShowFeedback("Statement prepared for ${acc.partyName}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // 1. Unified Clean Light Top Bar matching Payment-In, E-Way Bills & Invoices
        BuildXTopBar(
            title = "Loyalty Points",
            subtitle = "Auto ${String.format(Locale.US, "%.1f", accrualPercent)}% • 1 pt = ${formatInr(pointValueInr).replace("₹ ", "₹")} • $companyName",
            badgeText = if (engineEnabled) "ENGINE ACTIVE" else "ENGINE PAUSED",
            onBack = onBack,
            backTestTag = "loyalty_back_btn",
            trailingContent = {
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Loyalty Settings",
                    onClick = { showRulebookDialog = true },
                    testTag = "loyalty_settings_btn"
                )
                BuildXTopBarPill(
                    text = "Add Points",
                    icon = Icons.Rounded.Add,
                    filled = true,
                    testTag = "loyalty_top_add_btn",
                    onClick = {
                        val target = pagedAccounts.firstOrNull() ?: accounts.firstOrNull()
                        if (target != null) {
                            quickPointsTarget = target
                        } else {
                            onShowFeedback("Add a customer party first to credit loyalty points")
                        }
                    }
                )
            }
        )

        // 2. Scrollable Clean Light Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("loyalty_lazy_list"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Rulebook / Engine Action Chips Strip
                item {
                    val actionScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mouseHorizontalDragScroll(actionScroll)
                            .horizontalScroll(actionScroll),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleGlobalEngine,
                            shape = RoundedCornerShape(8.dp),
                            color = if (engineEnabled) ReceivableBg else PayableBg,
                            border = BorderStroke(
                                1.dp,
                                if (engineEnabled) ReceivableBadgeBg else PayableBadgeBg
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (engineEnabled) ReceivableSubText else PayableAccentRed)
                                )
                                Text(
                                    text = if (engineEnabled) {
                                        "Auto-Accrual ${String.format(Locale.US, "%.1f", accrualPercent)}% ON"
                                    } else {
                                        "Auto-Accrual Paused"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (engineEnabled) ReceivableText else PayableText
                                )
                            }
                        }

                        Surface(
                            onClick = { showRulebookDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Rulebook & Rates",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSurface
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BlueSoftBg,
                            border = BorderStroke(1.dp, BlueSoftBorder)
                        ) {
                            Text(
                                text = "1 pt = ${formatInr(pointValueInr).replace("₹ ", "₹")}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 2x2 Compact Bordered KPI Grid (matching Payment-In & E-Way Bills)
                item {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 600.dp
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LoyaltyKpiCard(
                                    label = "WITH POINTS",
                                    value = "$withPointsCount",
                                    unit = null,
                                    subtitle = "Of ${accounts.size} customers",
                                    icon = Icons.Rounded.Group,
                                    iconBg = BlueTileBg,
                                    iconTint = Secondary,
                                    valueColor = OnSurface,
                                    subtitleColor = SlateLight,
                                    borderColor = CardStroke,
                                    modifier = Modifier.weight(1f)
                                )
                                LoyaltyKpiCard(
                                    label = "POINTS EARNED",
                                    value = "$totalEarned",
                                    unit = "pts",
                                    subtitle = "Till date accrual",
                                    icon = Icons.Rounded.Loyalty,
                                    iconBg = ReceivableBg,
                                    iconTint = ReceivableSubText,
                                    valueColor = OnSurface,
                                    subtitleColor = ReceivableSubText,
                                    borderColor = EmeraldBorderStrong,
                                    modifier = Modifier.weight(1f)
                                )
                                LoyaltyKpiCard(
                                    label = "REDEEMED",
                                    value = "$totalRedeemed",
                                    unit = "pts",
                                    subtitle = "${formatInr(totalRedeemed * pointValueInr).replace("₹ ", "₹")} applied",
                                    icon = Icons.Rounded.Redeem,
                                    iconBg = PayableBg,
                                    iconTint = PayableAccentRed,
                                    valueColor = PayableAccentRed,
                                    subtitleColor = PayableText,
                                    borderColor = PayableBadgeBg,
                                    modifier = Modifier.weight(1f)
                                )
                                LoyaltyKpiCard(
                                    label = "AVAILABLE",
                                    value = "$totalAvailable",
                                    unit = "pts",
                                    subtitle = "Net active liability",
                                    icon = Icons.Rounded.Verified,
                                    iconBg = BlueSoftBg,
                                    iconTint = Secondary,
                                    valueColor = Secondary,
                                    subtitleColor = SlateLight,
                                    borderColor = SkyBadgeBorder,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LoyaltyKpiCard(
                                        label = "WITH POINTS",
                                        value = "$withPointsCount",
                                        unit = null,
                                        subtitle = "Of ${accounts.size} customers",
                                        icon = Icons.Rounded.Group,
                                        iconBg = BlueTileBg,
                                        iconTint = Secondary,
                                        valueColor = OnSurface,
                                        subtitleColor = SlateLight,
                                        borderColor = CardStroke,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LoyaltyKpiCard(
                                        label = "POINTS EARNED",
                                        value = "$totalEarned",
                                        unit = "pts",
                                        subtitle = "Till date accrual",
                                        icon = Icons.Rounded.Loyalty,
                                        iconBg = ReceivableBg,
                                        iconTint = ReceivableSubText,
                                        valueColor = OnSurface,
                                        subtitleColor = ReceivableSubText,
                                        borderColor = EmeraldBorderStrong,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LoyaltyKpiCard(
                                        label = "REDEEMED",
                                        value = "$totalRedeemed",
                                        unit = "pts",
                                        subtitle = "${formatInr(totalRedeemed * pointValueInr).replace("₹ ", "₹")} applied",
                                        icon = Icons.Rounded.Redeem,
                                        iconBg = PayableBg,
                                        iconTint = PayableAccentRed,
                                        valueColor = PayableAccentRed,
                                        subtitleColor = PayableText,
                                        borderColor = PayableBadgeBg,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LoyaltyKpiCard(
                                        label = "AVAILABLE",
                                        value = "$totalAvailable",
                                        unit = "pts",
                                        subtitle = "Net active liability",
                                        icon = Icons.Rounded.Verified,
                                        iconBg = BlueSoftBg,
                                        iconTint = Secondary,
                                        valueColor = Secondary,
                                        subtitleColor = SlateLight,
                                        borderColor = SkyBadgeBorder,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Horizontal Filter Tabs
                item {
                    val tabScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mouseHorizontalDragScroll(tabScroll)
                            .horizontalScroll(tabScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LoyaltyTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            Surface(
                                onClick = { selectedTab = tab },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Secondary else Color.White,
                                border = BorderStroke(1.dp, if (isSelected) Secondary else CardStroke),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else SlateMuted
                                    )
                                    if (tab == LoyaltyTab.CUSTOMERS) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelected) Color.White.copy(alpha = 0.22f) else SurfaceContainer
                                        ) {
                                            Text(
                                                text = "${accounts.size}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else Primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab-specific content
                when (selectedTab) {
                    LoyaltyTab.CUSTOMERS -> {
                        // Search & Filter Controls
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BuildXSearchBar(
                                    query = searchQuery,
                                    placeholder = "Search customer, mobile, GSTIN...",
                                    onQueryChange = {
                                        searchQuery = it
                                        currentPage = 1
                                    },
                                    testTag = "loyalty_search_input"
                                )

                                // Filter & Sort Strip
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box {
                                        Surface(
                                            onClick = { groupMenuExpanded = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, CardStroke)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = Secondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (selectedGroup == "All Groups") "All Groups ($distinctGroupCount)" else selectedGroup,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = OnSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 118.dp)
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = SlateMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = groupMenuExpanded,
                                            onDismissRequest = { groupMenuExpanded = false }
                                        ) {
                                            availableGroups.forEach { grp ->
                                                DropdownMenuItem(
                                                    text = { Text(grp, fontSize = 12.5.sp) },
                                                    onClick = {
                                                        selectedGroup = grp
                                                        currentPage = 1
                                                        groupMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Box {
                                        Surface(
                                            onClick = { statusMenuExpanded = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, CardStroke)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = ReceivableSubText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = statusFilter.label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = OnSurface
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = SlateMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = statusMenuExpanded,
                                            onDismissRequest = { statusMenuExpanded = false }
                                        ) {
                                            LoyaltyStatusFilter.entries.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = { Text(opt.label, fontSize = 12.5.sp) },
                                                    onClick = {
                                                        statusFilter = opt
                                                        currentPage = 1
                                                        statusMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.weight(1f))

                                    Surface(
                                        onClick = {
                                            sortMode = when (sortMode) {
                                                LoyaltySortMode.DEFAULT -> LoyaltySortMode.HIGHEST_POINTS
                                                LoyaltySortMode.HIGHEST_POINTS -> LoyaltySortMode.NAME_AZ
                                                LoyaltySortMode.NAME_AZ -> LoyaltySortMode.DEFAULT
                                            }
                                            onShowFeedback("Sorted: ${sortMode.label}")
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, CardStroke),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SwapVert,
                                                contentDescription = "Sort Customers",
                                                tint = SlateMuted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (pagedAccounts.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "No matching loyalty customers",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = "Try clearing your search or status filter.",
                                            fontSize = 12.sp,
                                            color = SlateLight
                                        )
                                    }
                                }
                            }
                        } else {
                            items(pagedAccounts, key = { it.partyId }) { acc ->
                                LoyaltyCustomerCard(
                                    account = acc,
                                    onOpenStatement = { onOpenCustomerDetail(acc.partyId) },
                                    onAddRedeemPoints = { quickPointsTarget = acc },
                                    onToggleActive = { onTogglePartyActive(acc.partyId) },
                                    onPrintStatement = { shareAccountStatement(acc) },
                                    onWhatsAppShare = {
                                        val digits = acc.phone.filter { it.isDigit() }.takeLast(10)
                                        val msg = Uri.encode("Hi ${acc.partyName}, your Loyalty Balance is ${acc.availablePoints} pts (worth ${formatInr(acc.availablePoints * pointValueInr)}).")
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$digits?text=$msg"))
                                            )
                                        }.onFailure {
                                            onShowFeedback("WhatsApp link ready for ${acc.partyName}")
                                        }
                                    },
                                    onPdfDownload = {
                                        shareAccountStatement(acc)
                                    }
                                )
                            }

                            // Pagination Footer
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val fromNum = startIdx + 1
                                        val toNum = (startIdx + pagedAccounts.size).coerceAtMost(filteredAccounts.size)
                                        Text(
                                            text = buildAnnotatedString {
                                                append("Showing ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                                    append("$fromNum to $toNum")
                                                }
                                                append(" of ${filteredAccounts.size} customers")
                                            },
                                            fontSize = 11.5.sp,
                                            color = SlateLight
                                        )

                                        Box {
                                            Surface(
                                                onClick = { pageSizeExpanded = true },
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, CardStroke)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = "Per Page: ",
                                                        fontSize = 11.sp,
                                                        color = SlateLight
                                                    )
                                                    Text(
                                                        text = "$pageSize",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = OnSurface
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ExpandMore,
                                                        contentDescription = null,
                                                        tint = SlateMuted,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = pageSizeExpanded,
                                                onDismissRequest = { pageSizeExpanded = false }
                                            ) {
                                                listOf(10, 20, 50).forEach { sz ->
                                                    DropdownMenuItem(
                                                        text = { Text("$sz per page", fontSize = 12.sp) },
                                                        onClick = {
                                                            pageSize = sz
                                                            currentPage = 1
                                                            pageSizeExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = { if (safePage > 1) currentPage = safePage - 1 },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, CardStroke),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                    contentDescription = "Previous Page",
                                                    tint = if (safePage > 1) OnSurface else SlateLight.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        for (pageNo in 1..totalPages) {
                                            val active = pageNo == safePage
                                            Surface(
                                                onClick = { currentPage = pageNo },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (active) Secondary else Color.White,
                                                border = BorderStroke(1.dp, if (active) Secondary else CardStroke),
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "$pageNo",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (active) Color.White else OnSurface
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Surface(
                                            onClick = { if (safePage < totalPages) currentPage = safePage + 1 },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, CardStroke),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                    contentDescription = "Next Page",
                                                    tint = if (safePage < totalPages) OnSurface else SlateLight.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LoyaltyTab.TRANSACTIONS -> {
                        if (allTransactions.isEmpty()) {
                            item {
                                LoyaltyEmptyFeedCard("No point transactions recorded yet.")
                            }
                        } else {
                            items(allTransactions, key = { it.id }) { tx ->
                                LoyaltyHistoryItemCard(tx = tx, showCustomerName = true)
                            }
                        }
                    }

                    LoyaltyTab.REDEMPTIONS -> {
                        if (redemptionTransactions.isEmpty()) {
                            item {
                                LoyaltyEmptyFeedCard("No point redemptions recorded yet.")
                            }
                        } else {
                            items(redemptionTransactions, key = { it.id }) { tx ->
                                LoyaltyHistoryItemCard(tx = tx, showCustomerName = true)
                            }
                        }
                    }

                    LoyaltyTab.ANALYTICS -> {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BuildXSectionLabel(
                                    title = "Loyalty Liability & Tier Summary",
                                    dotColor = Secondary,
                                    trailingCaption = "${accounts.size} Enrolled"
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LoyaltyAnalyticRow("Active Enrolled Customers", "${accounts.count { it.isActive }}")
                                        HorizontalDivider(color = SurfaceContainer)
                                        LoyaltyAnalyticRow("Platinum / Gold Members", "${accounts.count { it.tier != "Silver" }}")
                                        HorizontalDivider(color = SurfaceContainer)
                                        LoyaltyAnalyticRow("Net Outstanding Points", "$totalAvailable pts")
                                        HorizontalDivider(color = SurfaceContainer)
                                        LoyaltyAnalyticRow("Net Liability Worth (₹)", formatInr(totalAvailable * pointValueInr))
                                        HorizontalDivider(color = SurfaceContainer)
                                        LoyaltyAnalyticRow("Point Conversion Rate", "1 pt = ${formatInr(pointValueInr)}")
                                    }
                                }

                                val topMembers = accounts.sortedByDescending { it.availablePoints }.take(5)
                                BuildXSectionLabel(
                                    title = "Top Loyalty Counterparties",
                                    dotColor = ReceivableSubText,
                                    trailingCaption = "Top ${topMembers.size}"
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        topMembers.forEachIndexed { idx, acc ->
                                            if (idx > 0) HorizontalDivider(color = SurfaceContainer)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onOpenCustomerDetail(acc.partyId) }
                                                    .padding(vertical = 5.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(acc.partyName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                                                    Text("${acc.tier} Tier • ${acc.partyGroup}", fontSize = 11.sp, color = SlateLight)
                                                }
                                                Text("${acc.availablePoints} pts", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Secondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Rulebook / Engine Settings Dialog
    if (showRulebookDialog) {
        LoyaltyRulebookDialog(
            engineEnabled = engineEnabled,
            accrualPercent = accrualPercent,
            pointValueInr = pointValueInr,
            onToggleEngine = onToggleGlobalEngine,
            onSaveSettings = { pct, valInr ->
                onUpdateSettings(pct, valInr)
                showRulebookDialog = false
            },
            onDismiss = { showRulebookDialog = false }
        )
    }

    // Quick Credit/Redeem Modal
    val targetAcc = quickPointsTarget
    if (targetAcc != null) {
        CreditCustomPointsDialog(
            customerName = targetAcc.partyName,
            availablePoints = targetAcc.availablePoints,
            initialIsRedeem = false,
            onDismiss = { quickPointsTarget = null },
            onConfirm = { pts, isRedeem, reason ->
                onCreditOrRedeemPoints(targetAcc.partyId, pts, isRedeem, reason)
                quickPointsTarget = null
            }
        )
    }
}

@Composable
private fun LoyaltyKpiCard(
    label: String,
    value: String,
    unit: String?,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    valueColor: Color,
    subtitleColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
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
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = value,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = valueColor,
                    lineHeight = 22.sp
                )
                if (unit != null) {
                    Text(
                        text = unit,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (valueColor == Secondary) Secondary else SlateLight,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoyaltyCustomerCard(
    account: LoyaltyCustomerAccount,
    onOpenStatement: () -> Unit,
    onAddRedeemPoints: () -> Unit,
    onToggleActive: () -> Unit,
    onPrintStatement: () -> Unit,
    onWhatsAppShare: () -> Unit,
    onPdfDownload: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hasAvailable = account.availablePoints > 0
    val hasHistory = account.transactions.isNotEmpty() || account.earnedPoints > 0
    val isPremiumTier = account.tier.equals("Gold", ignoreCase = true) ||
        account.tier.equals("Platinum", ignoreCase = true)

    Surface(
        onClick = onOpenStatement,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loyalty_customer_card_${account.partyId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Avatar + Name + Tier + Active Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (hasAvailable) ReceivableBg else BlueSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.partyName.firstOrNull()?.uppercase() ?: "C",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAvailable) ReceivableSubText else Secondary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = account.partyName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = if (isPremiumTier) AmberSoftBg else SkyBadgeBg,
                                border = BorderStroke(1.dp, if (isPremiumTier) AmberBorder else SkyBadgeBorder)
                            ) {
                                Text(
                                    text = account.tier.uppercase(Locale.getDefault()),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPremiumTier) AmberText else SkyBadgeText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "${account.area.uppercase(Locale.getDefault())} • Group: ${account.partyGroup}",
                            fontSize = 11.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (account.isActive) ReceivableBg else PayableBg,
                    border = BorderStroke(1.dp, if (account.isActive) ReceivableBadgeBg else PayableBadgeBg)
                ) {
                    Text(
                        text = if (account.isActive) "ACTIVE" else "INACTIVE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (account.isActive) ReceivableText else PayableText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            // GSTIN + Mobile Micro-Bar
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = Secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = account.gstin.ifBlank { "No GSTIN Linked" },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (account.gstin.isNotBlank()) OnSurface else SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = SlateLight,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = account.phone,
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                    }
                }
            }

            // 3-Column Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("EARNED", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SlateLight)
                        Text(
                            text = "${account.earnedPoints} ${if (account.earnedPoints == 1) "pt" else "pts"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (account.earnedPoints > 0) ReceivableSubText else OnSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("REDEEMED", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SlateLight)
                        Text(
                            text = "${account.redeemedPoints} pts",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateMuted
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasAvailable) BlueSoftBg else SlateBg,
                    border = BorderStroke(1.dp, if (hasAvailable) BlueSoftBorder else CardStroke),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAIL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAvailable) Primary else SlateLight
                        )
                        Text(
                            text = "${account.availablePoints} ${if (account.availablePoints == 1) "pt" else "pts"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAvailable) Secondary else OnSurface
                        )
                    }
                }
            }

            // Bottom Action Row: View Statement + More Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenStatement,
                    shape = RoundedCornerShape(8.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasHistory) Icons.Rounded.Visibility else Icons.Rounded.History,
                            contentDescription = null,
                            tint = Secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (hasHistory) "View Statement" else "View History",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary
                        )
                    }
                }

                Box {
                    Surface(
                        onClick = { menuExpanded = true },
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More options",
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = Secondary, modifier = Modifier.size(18.dp)) },
                            text = { Text("Add / Redeem Points", color = Secondary, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                menuExpanded = false
                                onAddRedeemPoints()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = if (account.isActive) PayableAccentRed else ReceivableSubText,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = if (account.isActive) "Deactivate Loyalty" else "Reactivate Loyalty",
                                    color = if (account.isActive) PayableAccentRed else ReceivableSubText
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleActive()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("View Ledger") },
                            onClick = {
                                menuExpanded = false
                                onOpenStatement()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Print Statement") },
                            onClick = {
                                menuExpanded = false
                                onPrintStatement()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = ReceivableSubText, modifier = Modifier.size(18.dp)) },
                            text = { Text("WhatsApp Share", color = ReceivableSubText) },
                            onClick = {
                                menuExpanded = false
                                onWhatsAppShare()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Secondary, modifier = Modifier.size(18.dp)) },
                            text = { Text("PDF Download", color = Secondary) },
                            onClick = {
                                menuExpanded = false
                                onPdfDownload()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoyaltyEmptyFeedCard(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(28.dp)
        ) {
            Text(message, fontSize = 13.sp, color = SlateLight)
        }
    }
}

@Composable
private fun LoyaltyAnalyticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.5.sp, color = SlateMuted)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
    }
}

@Composable
private fun LoyaltyRulebookDialog(
    engineEnabled: Boolean,
    accrualPercent: Double,
    pointValueInr: Double,
    onToggleEngine: () -> Unit,
    onSaveSettings: (Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var pctText by remember { mutableStateOf(String.format(Locale.US, "%.1f", accrualPercent)) }
    var valText by remember { mutableStateOf(String.format(Locale.US, "%.2f", pointValueInr)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text("Loyalty Engine & Rulebook", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = OnSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Global Loyalty Engine", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = OnSurface)
                        Text("Auto-accrue points on GST Sale Invoices", fontSize = 11.5.sp, color = SlateLight)
                    }
                    Switch(
                        checked = engineEnabled,
                        onCheckedChange = { onToggleEngine() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Secondary
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Accrual Percentage (%)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = SlateMuted)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            BasicTextField(
                                value = pctText,
                                onValueChange = { pctText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(fontFamily = InterFontFamily, fontSize = 13.5.sp, color = OnSurface),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Point Redemption Value (1 pt = ₹)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = SlateMuted)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            BasicTextField(
                                value = valText,
                                onValueChange = { valText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(fontFamily = InterFontFamily, fontSize = 13.5.sp, color = OnSurface),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pct = pctText.toDoubleOrNull() ?: accrualPercent
                    val valInr = valText.toDoubleOrNull() ?: pointValueInr
                    onSaveSettings(pct, valInr)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Secondary)
            ) {
                Text("Save Rules", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlateMuted)
            }
        }
    )
}
