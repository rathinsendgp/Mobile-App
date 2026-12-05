package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.TagStyle
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Outline
import com.example.ui.theme.PayableAccentRed
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.PartyFilter
import com.example.viewmodel.formatInr

@Composable
fun AllPartiesScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (PartyFilter) -> Unit,
    onSelectGroup: (String) -> Unit,
    onPartyClick: (Long) -> Unit,
    onAddPartyClick: () -> Unit
) {
    BackHandler(onBack = onBack)

    var groupMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Unified Deep Navy Top Bar
            BuildXTopBar(
                title = stringResource(R.string.all_parties_title),
                subtitle = "${uiState.parties.size} Active Counterparts • ${uiState.activeCompany.name}",
                onBack = onBack,
                backTestTag = "all_parties_back_button"
            )

            // Main Scrollable Content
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
                    .testTag("all_parties_list"),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 132.dp + bottomNavInset
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 2-Column Tactile Financial Summary Cards (You'll Get / You'll Give)
                item {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Receivable Card
                        Surface(
                            onClick = { onSelectFilter(PartyFilter.RECEIVABLE) },
                            shape = RoundedCornerShape(12.dp),
                            color = ReceivableBg,
                            border = BorderStroke(1.dp, ReceivableBadgeBg),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("parties_receivable_summary_card")
                        ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.youll_get),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ReceivableText
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ReceivableBadgeBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SouthWest,
                                                contentDescription = null,
                                                tint = ReceivableText,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = formatInr(uiState.totalReceivable),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ReceivableText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${uiState.receivablePartiesCount} overdue parties",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ReceivableSubText,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }

                            // Payable Card
                            Surface(
                                onClick = { onSelectFilter(PartyFilter.PAYABLE) },
                                shape = RoundedCornerShape(12.dp),
                                color = PayableBg,
                                border = BorderStroke(1.dp, PayableBadgeBg),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("parties_payable_summary_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.youll_give),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PayableText
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PayableBadgeBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.NorthEast,
                                                contentDescription = null,
                                                tint = PayableText,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = formatInr(uiState.totalPayable),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PayableText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${uiState.unpaidSupplierBillsCount} supplier ${if (uiState.unpaidSupplierBillsCount == 1) "bill" else "bills"}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PayableSubText,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Filter & Search Area (Party Group + Search Bar + Segmented Filter Pills)
                    item {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Compact Party Group Selector
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { groupMenuExpanded = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("party_group_selector")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Category,
                                                contentDescription = null,
                                                tint = Secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.party_group_label),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = uiState.selectedPartyGroup,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Secondary
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = OnSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = groupMenuExpanded,
                                    onDismissRequest = { groupMenuExpanded = false }
                                ) {
                                    uiState.availablePartyGroups.forEach { group ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = group,
                                                    fontWeight = if (group == uiState.selectedPartyGroup) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (group == uiState.selectedPartyGroup) Secondary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                onSelectGroup(group)
                                                groupMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Search Bar
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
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
                                        tint = Secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (uiState.partySearchQuery.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.search_parties_hint),
                                                fontSize = 14.sp,
                                                color = Outline
                                            )
                                        }
                                        BasicTextField(
                                            value = uiState.partySearchQuery,
                                            onValueChange = onSearchChange,
                                            singleLine = true,
                                            cursorBrush = SolidColor(Secondary),
                                            textStyle = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("party_search_input")
                                        )
                                    }
                                    if (uiState.partySearchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSearchChange("") },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = Outline,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Filter Segmented Tabs
                            val filterScrollState = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mouseHorizontalDragScroll(filterScrollState)
                                    .horizontalScroll(filterScrollState)
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PartyFilterPill(
                                    label = "All Parties (${uiState.parties.size})",
                                    selected = uiState.partyFilter == PartyFilter.ALL,
                                    testTag = "filter_pill_all",
                                    onClick = { onSelectFilter(PartyFilter.ALL) }
                                )
                                PartyFilterPill(
                                    label = "To Receive (${uiState.receivablePartiesCount})",
                                    selected = uiState.partyFilter == PartyFilter.RECEIVABLE,
                                    testTag = "filter_pill_receivable",
                                    onClick = { onSelectFilter(PartyFilter.RECEIVABLE) }
                                )
                                PartyFilterPill(
                                    label = "To Pay (${uiState.payablePartiesCount})",
                                    selected = uiState.partyFilter == PartyFilter.PAYABLE,
                                    testTag = "filter_pill_payable",
                                    onClick = { onSelectFilter(PartyFilter.PAYABLE) }
                                )
                                PartyFilterPill(
                                    label = "Settled (₹ 0)",
                                    selected = uiState.partyFilter == PartyFilter.SETTLED,
                                    testTag = "filter_pill_settled",
                                    onClick = { onSelectFilter(PartyFilter.SETTLED) }
                                )
                            }
                        }
                    }

                    // Parties List
                    if (uiState.filteredParties.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SurfaceContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No matching parties found",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Try clearing filters or tap Add New Party below",
                                        fontSize = 12.sp,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(uiState.filteredParties, key = { it.id }) { party ->
                            PartyLedgerCard(
                                party = party,
                                onClick = { onPartyClick(party.id) }
                            )
                        }
                    }
            }
        }

        // Floating Sticky Action Button ("+ Add New Party") matching Turn 3 HTML
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Primary,
                modifier = Modifier
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        spotColor = Primary.copy(alpha = 0.4f)
                    )
                    .clip(CircleShape)
                    .clickable(onClick = onAddPartyClick)
                    .testTag("add_new_party_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.add_new_party),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PartyFilterPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Secondary else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) Secondary else SlateBorder
        ),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else OnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PartyLedgerCard(
    party: PartyEntity,
    onClick: () -> Unit
) {
    val (amountColor, badgeBg, badgeTextColor, badgeLabel) = when (party.type) {
        PartyType.RECEIVABLE -> PartyBadgePalette(ReceivableText, ReceivableBg, ReceivableText, "YOU'LL GET")
        PartyType.PAYABLE -> PartyBadgePalette(PayableText, PayableBg, PayableText, "YOU'LL GIVE")
        else -> PartyBadgePalette(Outline, SurfaceContainer, OnSurfaceVariant, "SETTLED")
    }

    val noteColor = when (party.subtitleStyle) {
        TagStyle.ACCENT -> Secondary
        TagStyle.SUCCESS -> ReceivableSubText
        TagStyle.DANGER -> PayableAccentRed
        else -> Outline
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("party_card_${party.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = party.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (party.hasActiveDot) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ReceivableDot)
                        )
                    }
                    if (party.isVerified) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Settled",
                            tint = Outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = party.lastBillLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (party.subtitleNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = party.subtitleNote,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = noteColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(party.balance),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                Spacer(modifier = Modifier.height(5.dp))
                Surface(
                    shape = CircleShape,
                    color = badgeBg
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

private data class PartyBadgePalette(
    val amountColor: Color,
    val badgeBg: Color,
    val badgeTextColor: Color,
    val badgeLabel: String
)
