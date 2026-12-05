package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableAccentRed
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerLow
import com.example.ui.theme.TertiaryContainer
import com.example.viewmodel.formatInr
import java.util.Locale

private enum class PartyStatusTab(val key: String) {
    ALL("ALL"),
    ACTIVE("ACTIVE"),
    INACTIVE("INACTIVE")
}

@Composable
fun PartyActiveInactiveScreen(
    companyName: String,
    parties: List<PartyEntity>,
    inactivePartyDates: Map<Long, String>,
    onBack: () -> Unit,
    onOpenAllParties: () -> Unit,
    onDeactivateParty: (PartyEntity) -> Unit,
    onActivateParty: (PartyEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(PartyStatusTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("ALL") }
    var groupMenuExpanded by remember { mutableStateOf(false) }

    var pendingDeactivateParty by remember { mutableStateOf<PartyEntity?>(null) }
    var pendingActivateParty by remember { mutableStateOf<PartyEntity?>(null) }

    val totalCount = parties.size
    val inactiveCount = remember(parties, inactivePartyDates) {
        parties.count { it.id in inactivePartyDates }
    }
    val activeCount = (totalCount - inactiveCount).coerceAtLeast(0)

    val availableGroups = remember(parties) {
        parties.map { it.partyGroup.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val filteredParties = remember(parties, inactivePartyDates, selectedTab, searchQuery, selectedGroup) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        parties.filter { party ->
            val isInactive = party.id in inactivePartyDates
            val tabOk = when (selectedTab) {
                PartyStatusTab.ALL -> true
                PartyStatusTab.ACTIVE -> !isInactive
                PartyStatusTab.INACTIVE -> isInactive
            }
            val groupOk = selectedGroup == "ALL" ||
                party.partyGroup.equals(selectedGroup, ignoreCase = true)
            val searchOk = q.isEmpty() ||
                party.name.lowercase(Locale.getDefault()).contains(q) ||
                party.partyGroup.lowercase(Locale.getDefault()).contains(q) ||
                party.area.lowercase(Locale.getDefault()).contains(q) ||
                party.phone.lowercase(Locale.getDefault()).contains(q)
            tabOk && groupOk && searchOk
        }.sortedWith(
            compareBy<PartyEntity> { it.id in inactivePartyDates }
                .thenBy { it.name.lowercase(Locale.getDefault()) }
        )
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        BuildXTopBar(
            title = "Party Active / Inactive Manager",
            subtitle = companyName,
            badgeText = "FY 26-27",
            companyName = companyName,
            fiscalYear = "FY 2026-27",
            onBack = onBack,
            backTestTag = "party_status_back_btn"
        )

        // Context Sub-Strip directly under header
        Surface(
            color = PageSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Secondary)
                        )
                        Text(
                            text = "${companyName.uppercase(Locale.getDefault())} • FY 2026-27 • Master Directory Guard",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "CGST §35(1)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                        }
                    }
                }
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
            }
        }

        // Scrollable Main Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("party_active_inactive_list"),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. KPI Summary Cluster (3 Compact Cards: Total, Active, Inactive)
                item(key = "kpi_cluster") {
                    val activeFraction = if (totalCount > 0) activeCount.toFloat() / totalCount.toFloat() else 0f
                    val inactiveFraction = if (totalCount > 0) inactiveCount.toFloat() / totalCount.toFloat() else 0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        PartyStatusKpiCard(
                            label = "TOTAL",
                            value = "$totalCount",
                            caption = "Counterparties",
                            containerColor = BlueSoftBg.copy(alpha = 0.65f),
                            borderColor = BlueSoftBorder,
                            titleColor = SlateMuted,
                            valueColor = Primary,
                            trackColor = Primary.copy(alpha = 0.14f),
                            fillColor = Primary,
                            progress = 1f,
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = Primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            onClick = { selectedTab = PartyStatusTab.ALL },
                            testTag = "party_kpi_total",
                            modifier = Modifier.weight(1f)
                        )
                        PartyStatusKpiCard(
                            label = "ACTIVE",
                            value = "$activeCount",
                            caption = "Open Billing",
                            containerColor = ReceivableBg,
                            borderColor = ReceivableBadgeBg,
                            titleColor = ReceivableText,
                            valueColor = ReceivableText,
                            trackColor = ReceivableBadgeBg,
                            fillColor = ReceivableSubText,
                            progress = activeFraction,
                            trailingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(ReceivableDot)
                                )
                            },
                            onClick = { selectedTab = PartyStatusTab.ACTIVE },
                            testTag = "party_kpi_active",
                            modifier = Modifier.weight(1f)
                        )
                        PartyStatusKpiCard(
                            label = "INACTIVE",
                            value = "$inactiveCount",
                            caption = "Archived",
                            containerColor = PayableBg,
                            borderColor = PayableBadgeBg,
                            titleColor = PayableText,
                            valueColor = PayableText,
                            trackColor = PayableBadgeBg,
                            fillColor = Error,
                            progress = inactiveFraction,
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = Error,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            onClick = { selectedTab = PartyStatusTab.INACTIVE },
                            testTag = "party_kpi_inactive",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Filter Segmented Controller (All / Active / Inactive)
                item(key = "segmented_tabs") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PartySegmentedTab(
                                label = "All ($totalCount)",
                                selected = selectedTab == PartyStatusTab.ALL,
                                testTag = "party_tab_all",
                                onClick = { selectedTab = PartyStatusTab.ALL },
                                modifier = Modifier.weight(1f)
                            )
                            PartySegmentedTab(
                                label = "Active ($activeCount)",
                                selected = selectedTab == PartyStatusTab.ACTIVE,
                                testTag = "party_tab_active",
                                onClick = { selectedTab = PartyStatusTab.ACTIVE },
                                modifier = Modifier.weight(1f)
                            )
                            PartySegmentedTab(
                                label = "Inactive ($inactiveCount)",
                                selected = selectedTab == PartyStatusTab.INACTIVE,
                                testTag = "party_tab_inactive",
                                onClick = { selectedTab = PartyStatusTab.INACTIVE },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Search & Group Filter Bar
                item(key = "search_and_group_filter") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Search Input
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(17.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Party Name, Group, Address...",
                                            fontSize = 12.sp,
                                            color = SlateLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.5.sp,
                                            color = OnSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("party_status_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = "Clear search",
                                        tint = SlateMuted,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }

                        // Group Dropdown + Scope Indicator
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = { groupMenuExpanded = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedGroup != "ALL") Secondary else SlateBorder
                                    ),
                                    shadowElevation = 0.5.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .testTag("party_group_filter_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (selectedGroup == "ALL") {
                                                "All Groups (${availableGroups.size})"
                                            } else {
                                                selectedGroup
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectedGroup != "ALL") Primary else OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = "Select group",
                                            tint = SlateMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = groupMenuExpanded,
                                    onDismissRequest = { groupMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "All Groups (${availableGroups.size})",
                                                fontSize = 12.5.sp,
                                                fontWeight = if (selectedGroup == "ALL") FontWeight.Bold else FontWeight.Normal,
                                                color = if (selectedGroup == "ALL") Primary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedGroup = "ALL"
                                            groupMenuExpanded = false
                                        }
                                    )
                                    availableGroups.forEach { grp ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = grp,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (selectedGroup == grp) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedGroup == grp) Primary else OnSurface
                                                )
                                            },
                                            onClick = {
                                                selectedGroup = grp
                                                groupMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onOpenAllParties,
                                shape = RoundedCornerShape(10.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("party_open_all_parties_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = "Open All Parties Directory",
                                        tint = Primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "All Parties Directory",
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Directory Cards List or Empty State
                if (filteredParties.isEmpty()) {
                    item(key = "empty_state") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonSearch,
                                        contentDescription = null,
                                        tint = SlateMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = "No counterparties found",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "No active or inactive records match your filter criteria. Try resetting the search keyword or group scope.",
                                    fontSize = 11.5.sp,
                                    color = SlateMuted,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 16.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    onClick = {
                                        selectedTab = PartyStatusTab.ALL
                                        searchQuery = ""
                                        selectedGroup = "ALL"
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = BlueSoftBg,
                                    border = BorderStroke(1.dp, BlueSoftBorder),
                                    modifier = Modifier.testTag("party_reset_filters_btn")
                                ) {
                                    Text(
                                        text = "Reset All Filters",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredParties, key = { it.id }) { party ->
                        val deactivatedDate = inactivePartyDates[party.id]
                        PartyActiveInactiveCard(
                            party = party,
                            deactivatedDate = deactivatedDate,
                            onDeactivateClick = { pendingDeactivateParty = party },
                            onActivateClick = { pendingActivateParty = party }
                        )
                    }
                }

                // 5. Statutory & Audit Compliance Banner
                item(key = "statutory_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BlueSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = Primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "GST Statutory Audit & Archival",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Deactivation safely blocks new sales and purchase voucher entry while fully preserving historical double-entry ledgers, e-way bills, and GSTR-1 filings as mandated under CGST Rule 56.",
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.5.sp,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Deactivate Confirmation Modal
    pendingDeactivateParty?.let { target ->
        DeactivatePartyModal(
            party = target,
            onDismiss = { pendingDeactivateParty = null },
            onConfirm = {
                onDeactivateParty(target)
                pendingDeactivateParty = null
            }
        )
    }

    // Reactivate Confirmation Modal
    pendingActivateParty?.let { target ->
        ActivatePartyModal(
            party = target,
            onDismiss = { pendingActivateParty = null },
            onConfirm = {
                onActivateParty(target)
                pendingActivateParty = null
            }
        )
    }
}

@Composable
private fun PartyStatusKpiCard(
    label: String,
    value: String,
    caption: String,
    containerColor: Color,
    borderColor: Color,
    titleColor: Color,
    valueColor: Color,
    trackColor: Color,
    fillColor: Color,
    progress: Float,
    trailingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300),
        label = "kpi_progress"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.5.dp,
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    letterSpacing = 0.4.sp
                )
                trailingContent()
            }
            Text(
                text = value,
                fontSize = 17.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
            Text(
                text = caption,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = titleColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(fillColor)
                )
            }
        }
    }
}

@Composable
private fun PartySegmentedTab(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Color.White else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Primary else SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartyActiveInactiveCard(
    party: PartyEntity,
    deactivatedDate: String?,
    onDeactivateClick: () -> Unit,
    onActivateClick: () -> Unit
) {
    val isInactive = deactivatedDate != null
    val initialChar = party.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    val roleSummary = when {
        party.partyGroup.equals("Suppliers", ignoreCase = true) || party.type == PartyType.PAYABLE ->
            "Supplier"
        party.type == PartyType.RECEIVABLE ->
            "Customer (Wholesale)"
        else ->
            "Customer (Settled)"
    }
    val subtitleMeta = buildString {
        append(roleSummary)
        if (party.phone.isNotBlank()) {
            append(" • ")
            append(party.phone)
        }
    }

    val balanceLabel = formatPartySignedBalance(party)
    val balanceColor = when {
        party.type == PartyType.SETTLED || party.balance <= 0.009 -> SlateMuted
        party.type == PartyType.PAYABLE -> PayableAccentRed
        else -> ReceivableSubText
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (isInactive) PayableBadgeBg else CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isInactive) 0.96f else 1f)
            .testTag("party_status_card_${party.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Header Row: Avatar + Name + Status Pill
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
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isInactive) ErrorContainer else BlueSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initialChar,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isInactive) Error else Primary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = party.name,
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleMeta,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (isInactive) {
                    Surface(
                        shape = CircleShape,
                        color = ErrorContainer,
                        border = BorderStroke(1.dp, PayableBadgeBg)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = OnErrorContainer,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "INACTIVE",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnErrorContainer
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = ReceivableBg,
                        border = BorderStroke(1.dp, ReceivableBadgeBg)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(ReceivableSubText)
                            )
                            Text(
                                text = "ACTIVE",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableText
                            )
                        }
                    }
                }
            }

            // Compact 2-Column Group & Balance Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isInactive) PayableBg.copy(alpha = 0.65f) else SlateBg,
                border = BorderStroke(
                    1.dp,
                    if (isInactive) PayableBadgeBg.copy(alpha = 0.7f) else SlateBorder.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "GROUP",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateLight,
                            letterSpacing = 0.4.sp
                        )
                        Text(
                            text = party.partyGroup.uppercase(Locale.getDefault()),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "BALANCE",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateLight,
                            letterSpacing = 0.4.sp
                        )
                        Text(
                            text = balanceLabel,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = balanceColor
                        )
                    }
                }
            }

            // Compact Inactive Archival Info Strip
            if (isInactive) {
                val hasUnpaidBalance = party.balance > 0.009 && party.type != PartyType.SETTLED
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = PayableBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (hasUnpaidBalance) Icons.Rounded.LockClock else Icons.Rounded.Info,
                            contentDescription = null,
                            tint = PayableText,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(12.dp)
                        )
                        Text(
                            text = if (hasUnpaidBalance) {
                                "Deactivated on $deactivatedDate by Admin. Safe archival active with unpaid ledger balance intact."
                            } else {
                                "Deactivated on $deactivatedDate. Hidden from new sales vouchers. Historical ledger preserved."
                            },
                            fontSize = 11.sp,
                            lineHeight = 12.5.sp,
                            color = PayableText
                        )
                    }
                }
            }

            // Compact Footer Row: Address Only (Left) + Action Button (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = party.area.ifBlank { "Durgapur, West Bengal" },
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        color = OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isInactive) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = TertiaryContainer,
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onActivateClick)
                            .testTag("party_activate_btn_${party.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HowToReg,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Activate Party",
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Error.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onDeactivateClick)
                            .testTag("party_deactivate_btn_${party.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonOff,
                                contentDescription = null,
                                tint = Error,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Deactivate Party",
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeactivatePartyModal(
    party: PartyEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val formattedBalance = formatPartySignedBalance(party)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 400.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ErrorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = Error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deactivate Party?",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "${party.name} • ${party.area}",
                            fontSize = 11.5.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PayableBg,
                    border = BorderStroke(1.dp, PayableBadgeBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = PayableText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Operating Impact:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PayableText
                            )
                        }
                        Text(
                            text = "This party will be hidden immediately from new Sales Invoices, Purchase entries, and Debit/Credit Note selectors.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = PayableText
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceContainerLow,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ledger Safeguard: All existing vouchers, pending balance ($formattedBalance), and GST audit logs will remain 100% intact.",
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                        color = OnSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Error,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("confirm_deactivate_party_btn")
                    ) {
                        Text(
                            text = "Confirm Deactivate",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivatePartyModal(
    party: PartyEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 400.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ReceivableBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HowToReg,
                            contentDescription = null,
                            tint = ReceivableSubText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reactivate Party?",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "${party.name} • ${party.area}",
                            fontSize = 11.5.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ReceivableBg,
                    border = BorderStroke(1.dp, ReceivableBadgeBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ReceivableText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Immediate Restoration:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableText
                            )
                        }
                        Text(
                            text = "This counterparty will reappear immediately in active voucher creation, POS dropdowns, and GSTR transaction workflows.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = ReceivableText
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TertiaryContainer,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("confirm_activate_party_btn")
                    ) {
                        Text(
                            text = "Confirm Reactivation",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun formatPartySignedBalance(party: PartyEntity): String {
    if (party.type == PartyType.SETTLED || party.balance <= 0.009) {
        return "₹0.00 (Settled)"
    }
    val suffix = if (party.type == PartyType.PAYABLE) "Cr" else "Dr"
    return "${formatInr(party.balance)} $suffix"
}
