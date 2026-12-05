package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueTileBg
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.IndigoTileBg
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Outline
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableCornerTint
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableCornerTint
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SkyBadgeBg
import com.example.ui.theme.SkyBadgeBorder
import com.example.ui.theme.SkyBadgeText
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerLow
import com.example.ui.theme.TealTileBg
import com.example.ui.theme.TertiaryContainer
import androidx.compose.material3.HorizontalDivider
import com.example.viewmodel.AppScreen
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.PartyFilter
import com.example.viewmodel.formatInr

@Composable
fun DashboardScreen(
    uiState: BuildXUiState,
    onOpenDrawer: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onShareClick: () -> Unit,
    onProfileClick: () -> Unit,
    onOpenParties: (PartyFilter) -> Unit,
    onNavigateScreen: (AppScreen) -> Unit,
    onVoucherClick: (VoucherEntity) -> Unit = {},
    onPartyClick: (Long) -> Unit = {},
    onItemClick: (Long) -> Unit = {}
) {
    BackHandler(enabled = uiState.dashboardSearchActive) {
        onToggleSearch()
    }

    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(uiState.dashboardSearchActive) {
        if (uiState.dashboardSearchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    val trimmedQuery = uiState.dashboardSearchQuery.trim()
    val isSearching = uiState.dashboardSearchActive && trimmedQuery.isNotEmpty()

    val matchedParties = remember(uiState.parties, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else uiState.parties.filter { p ->
            p.name.contains(trimmedQuery, ignoreCase = true) ||
                p.phone.contains(trimmedQuery, ignoreCase = true) ||
                p.gstin.contains(trimmedQuery, ignoreCase = true) ||
                p.area.contains(trimmedQuery, ignoreCase = true) ||
                p.partyGroup.contains(trimmedQuery, ignoreCase = true)
        }
    }

    val matchedItems = remember(uiState.stockItems, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else uiState.stockItems.filter { item ->
            item.name.contains(trimmedQuery, ignoreCase = true) ||
                item.hsnCode.contains(trimmedQuery, ignoreCase = true) ||
                item.unit.contains(trimmedQuery, ignoreCase = true)
        }
    }

    val displayedVouchers = remember(uiState.vouchers, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            uiState.vouchers.take(5)
        } else {
            uiState.vouchers.filter { v ->
                v.partyName.contains(trimmedQuery, ignoreCase = true) ||
                    v.voucherNumber.contains(trimmedQuery, ignoreCase = true) ||
                    v.voucherType.contains(trimmedQuery, ignoreCase = true) ||
                    v.status.contains(trimmedQuery, ignoreCase = true) ||
                    v.dateLabel.contains(trimmedQuery, ignoreCase = true) ||
                    v.note.contains(trimmedQuery, ignoreCase = true) ||
                    v.amount.toString().contains(trimmedQuery)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light Sticky Top Header
        Surface(
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Menu + Brand Title & Sky Tag
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            BuildXTopBarIconButton(
                                icon = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.cd_open_menu),
                                onClick = onOpenDrawer,
                                containerColor = SlateBg,
                                iconTint = SlateMuted,
                                testTag = "dashboard_menu_button"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.brand_name),
                                    color = OnSurface,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp
                                )
                                Text(
                                    text = "${uiState.activeCompany.name} • FY 2026-27",
                                    color = SlateMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Right: Crisp Slate-Bordered Action Icons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BuildXTopBarIconButton(
                                icon = if (uiState.dashboardSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                onClick = onToggleSearch,
                                testTag = "dashboard_search_button"
                            )
                            Box(contentAlignment = Alignment.Center) {
                                BuildXTopBarIconButton(
                                    icon = Icons.Rounded.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications),
                                    onClick = onNotificationsClick
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-6).dp, y = 6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Error)
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                            }
                            BuildXTopBarIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.cd_share),
                                onClick = onShareClick
                            )
                            BuildXTopBarIconButton(
                                icon = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.cd_profile),
                                onClick = onProfileClick,
                                containerColor = SkyBadgeBg,
                                borderColor = SkyBadgeBorder,
                                iconTint = SkyBadgeText
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.dashboardSearchActive) {
                        BuildXSearchBar(
                            query = uiState.dashboardSearchQuery,
                            placeholder = "Search invoices, parties, items...",
                            onQueryChange = onSearchQueryChange,
                            testTag = "dashboard_search_input",
                            focusRequester = searchFocusRequester
                        )
                    }
                }
                HorizontalDivider(color = CardStroke, thickness = 1.dp)
            }
        }

        // Scrollable Dashboard Body
        val listState = rememberLazyListState()
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState)
                .testTag("dashboard_list"),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isSearching) {
                val totalMatches = matchedParties.size + displayedVouchers.size + matchedItems.size
                item(key = "search_summary") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Search Results ($totalMatches)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "Clear",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSearchQueryChange("") }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                if (totalMatches == 0) {
                    item(key = "search_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "No results found for \"$trimmedQuery\"",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Try searching by party name, invoice no., phone, or item name.",
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                                TextButton(onClick = { onSearchQueryChange("") }) {
                                    Text("Clear Search", fontWeight = FontWeight.Bold, color = Secondary)
                                }
                            }
                        }
                    }
                } else {
                    if (matchedParties.isNotEmpty()) {
                        item(key = "search_parties_hdr") {
                            Text(
                                text = "Parties (${matchedParties.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                            )
                        }
                        items(matchedParties, key = { "sp_${it.id}" }) { party ->
                            SearchPartyRow(
                                party = party,
                                onClick = { onPartyClick(party.id) }
                            )
                        }
                    }

                    if (displayedVouchers.isNotEmpty()) {
                        item(key = "search_vouchers_hdr") {
                            Text(
                                text = "Transactions & Invoices (${displayedVouchers.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                            )
                        }
                        items(displayedVouchers, key = { "sv_${it.id}" }) { voucher ->
                            RecentVoucherRow(
                                voucher = voucher,
                                onClick = { onVoucherClick(voucher) }
                            )
                        }
                    }

                    if (matchedItems.isNotEmpty()) {
                        item(key = "search_items_hdr") {
                            Text(
                                text = "Stock Items (${matchedItems.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                            )
                        }
                        items(matchedItems, key = { "si_${it.id}" }) { stockItem ->
                            SearchStockItemRow(
                                item = stockItem,
                                onClick = { onItemClick(stockItem.id) }
                            )
                        }
                    }
                }
            } else {
                // Summary Section: TO RECEIVE & TO PAY
                item {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SummaryMetricCard(
                            label = stringResource(R.string.summary_to_receive),
                            amount = formatInr(uiState.totalReceivable),
                            footerText = stringResource(R.string.summary_receive_trend),
                            badgeIcon = Icons.Rounded.ArrowDownward,
                            footerIcon = Icons.AutoMirrored.Rounded.TrendingUp,
                            badgeBg = ReceivableBg,
                            accentTint = ReceivableSubText,
                            cornerCircleColor = ReceivableCornerTint,
                            testTag = "summary_to_receive_card",
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenParties(PartyFilter.RECEIVABLE) }
                        )
                        SummaryMetricCard(
                            label = stringResource(R.string.summary_to_pay),
                            amount = formatInr(uiState.totalPayable),
                            footerText = stringResource(R.string.summary_pay_due),
                            badgeIcon = Icons.Rounded.ArrowUpward,
                            footerIcon = Icons.Rounded.Schedule,
                            badgeBg = PayableBg,
                            accentTint = Error,
                            cornerCircleColor = PayableCornerTint,
                            testTag = "summary_to_pay_card",
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenParties(PartyFilter.PAYABLE) }
                        )
                    }
                }

                // Live Business Health Strip (Cash & Bank • Total Sales • Low Stock) — Windows EXE Dashboard parity
                item {
                    val totalCashBank = remember(uiState.bankAccounts) {
                        uiState.bankAccounts.sumOf { it.openingBalance }
                    }
                    val totalSalesAmt = remember(uiState.vouchers) {
                        uiState.vouchers.filter { it.voucherType == VoucherType.SALE }.sumOf { it.amount }
                    }
                    val lowStockCount = remember(uiState.stockItems) {
                        uiState.stockItems.count { it.isActive && !it.isService && it.stockQuantity <= it.minStockAlert }
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateScreen(AppScreen.ACCOUNTING_VOUCHERS) }
                                .testTag("dashboard_kpi_cash_bank")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "CASH & BANK",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatInr(totalCashBank, includeDecimals = false),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateScreen(AppScreen.SALE_LIST) }
                                .testTag("dashboard_kpi_total_sales")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "TOTAL SALES",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatInr(totalSalesAmt, includeDecimals = false),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateScreen(AppScreen.ITEM_MASTER) }
                                .testTag("dashboard_kpi_low_stock")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "LOW STOCK",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$lowStockCount item${if (lowStockCount == 1) "" else "s"}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lowStockCount > 0) Error else ReceivableText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Main 2x2 Quick Action Grid (Exact HTML Cards)
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickModuleCard(
                                title = stringResource(R.string.card_sale_list),
                                subtitle = stringResource(R.string.card_sale_subtitle),
                                icon = Icons.Rounded.ReceiptLong,
                                iconBg = BlueTileBg,
                                iconTint = Secondary,
                                testTag = "dashboard_sale_list_card",
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateScreen(AppScreen.SALE_LIST) }
                            )
                            QuickModuleCard(
                                title = stringResource(R.string.card_purchase_list),
                                subtitle = stringResource(R.string.card_purchase_subtitle),
                                icon = Icons.Rounded.ShoppingCart,
                                iconBg = TealTileBg,
                                iconTint = TertiaryContainer,
                                testTag = "dashboard_purchase_list_card",
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateScreen(AppScreen.PURCHASE_LIST) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickModuleCard(
                                title = stringResource(R.string.card_stock_items),
                                subtitle = stringResource(R.string.card_stock_subtitle),
                                icon = Icons.Rounded.Inventory2,
                                iconBg = IndigoTileBg,
                                iconTint = Primary,
                                testTag = "dashboard_stock_items_card",
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateScreen(AppScreen.STOCK_ITEMS) }
                            )
                            QuickModuleCard(
                                title = stringResource(R.string.card_parties),
                                subtitle = stringResource(R.string.card_parties_subtitle),
                                icon = Icons.Rounded.Group,
                                iconBg = BlueTileBg,
                                iconTint = Secondary,
                                testTag = "dashboard_parties_card",
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenParties(PartyFilter.ALL) }
                            )
                        }
                    }
                }

                // Recent Vouchers section
                if (displayedVouchers.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Transactions",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "View Parties",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenParties(PartyFilter.ALL) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    items(displayedVouchers, key = { it.id }) { voucher ->
                        RecentVoucherRow(
                            voucher = voucher,
                            onClick = { onVoucherClick(voucher) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    amount: String,
    footerText: String,
    badgeIcon: ImageVector,
    footerIcon: ImageVector,
    badgeBg: Color,
    accentTint: Color,
    cornerCircleColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateMuted
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = amount,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = footerIcon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = footerText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = accentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier
            .heightIn(min = 120.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SlateLight,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun RecentVoucherRow(
    voucher: VoucherEntity,
    onClick: () -> Unit
) {
    val isOutflow = voucher.voucherType == VoucherType.PURCHASE ||
        voucher.voucherType == VoucherType.PAY_OUT ||
        voucher.voucherType == VoucherType.CREDIT_NOTE ||
        voucher.note.startsWith("[EXPENSE]", ignoreCase = true)
    val badgeBg = if (isOutflow) PayableBg else ReceivableBg
    val badgeText = if (isOutflow) PayableText else ReceivableText

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = voucher.partyName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${voucher.voucherNumber} • ${voucher.dateLabel}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = SlateMuted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(voucher.amount),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeText
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = voucher.status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPartyRow(
    party: PartyEntity,
    onClick: () -> Unit
) {
    val isPayable = party.type == PartyType.PAYABLE
    val badgeBg = if (isPayable) PayableBg else ReceivableBg
    val badgeText = if (isPayable) PayableText else ReceivableText
    val statusLabel = when (party.type) {
        PartyType.RECEIVABLE -> "Receivable"
        PartyType.PAYABLE -> "Payable"
        else -> "Settled"
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = party.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        party.partyGroup.takeIf { it.isNotBlank() },
                        party.phone.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { party.area },
                    fontSize = 12.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(party.balance),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeText
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchStockItemRow(
    item: StockItemEntity,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "HSN: ${item.hsnCode} • Stock: ${item.quantity} ${item.unit}",
                    fontSize = 12.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(item.salePrice),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SkyBadgeBg,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "GST ${item.gstRate}%",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkyBadgeText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
