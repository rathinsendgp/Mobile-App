package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerLow
import com.example.viewmodel.formatInr

/**
 * Reusable vertical Party Search input + full-width scrollable results list
 * shared by New Payment-In and New Payment-Out.
 *
 * Replaces horizontal party chips with a vertical, full-width, unclipped list
 * directly below the search box supporting large numbers of parties.
 */
@Composable
fun VerticalPartySearchSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filteredParties: List<PartyEntity>,
    selectedPartyId: Long?,
    selectedGroup: String,
    placeholder: String,
    onSelectParty: (PartyEntity) -> Unit,
    modifier: Modifier = Modifier,
    selectedPartyName: String = "",
    onClearSearch: (() -> Unit)? = null,
    searchFieldTestTag: String = "payment_in_party_search",
    resultsListTestTag: String = "party_search_results_list"
) {
    val isShowingSelectedParty = selectedPartyName.isNotBlank() &&
        searchQuery.equals(selectedPartyName, ignoreCase = true)
    val showResultsPanel = searchQuery.isNotBlank() && !isShowingSelectedParty

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Search Input Box (shows selected party name directly when picked)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isShowingSelectedParty) BlueSoftBg.copy(alpha = 0.45f) else Color.White,
            border = BorderStroke(
                width = 1.dp,
                color = if (searchQuery.isNotBlank()) Secondary else SlateBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isShowingSelectedParty) Icons.Rounded.Check else Icons.Rounded.Search,
                    contentDescription = if (isShowingSelectedParty) "Selected party" else "Search party",
                    tint = if (searchQuery.isNotBlank()) Secondary else SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(Secondary),
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = if (isShowingSelectedParty) FontWeight.Bold else FontWeight.Medium,
                            color = if (isShowingSelectedParty) Primary else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(searchFieldTestTag)
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                if (onClearSearch != null) onClearSearch() else onSearchQueryChange("")
                            }
                            .testTag("party_search_clear_btn"),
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

        // Vertical Full-Width Results Panel directly below the Search Box
        if (showResultsPanel) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party_search_results_panel")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Results count + active group header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (filteredParties.isEmpty()) {
                                "No matching parties"
                            } else {
                                "${filteredParties.size} matching ${if (filteredParties.size == 1) "party" else "parties"}"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceVariant
                        )
                        if (!com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedGroup)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BlueSoftBg
                            ) {
                                Text(
                                    text = selectedGroup,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SlateBorder, thickness = 0.8.dp)

                    if (filteredParties.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedGroup)) {
                                    "No parties match \"$searchQuery\"."
                                } else {
                                    "No parties in $selectedGroup match \"$searchQuery\"."
                                },
                                fontSize = 12.sp,
                                color = SlateMuted
                            )
                        }
                    } else {
                        val resultsListState = rememberLazyListState()
                        LazyColumn(
                            state = resultsListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 264.dp)
                                .testTag(resultsListTestTag)
                        ) {
                            itemsIndexed(
                                items = filteredParties,
                                key = { _, party -> party.id }
                            ) { index, party ->
                                VerticalPartySearchResultRow(
                                    party = party,
                                    isSelected = party.id == selectedPartyId,
                                    onClick = {
                                        onSelectParty(party)
                                    }
                                )
                                if (index < filteredParties.lastIndex) {
                                    HorizontalDivider(
                                        color = SlateBorder.copy(alpha = 0.65f),
                                        thickness = 0.8.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalPartySearchResultRow(
    party: PartyEntity,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val (amountColor, badgeBg, badgeLabel) = when (party.type) {
        PartyType.PAYABLE -> Triple(PayableText, PayableBg, "YOU'LL GIVE")
        PartyType.RECEIVABLE -> Triple(ReceivableText, ReceivableBg, "YOU'LL GET")
        else -> Triple(SlateMuted, SurfaceContainer, "SETTLED")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .background(if (isSelected) BlueSoftBg.copy(alpha = 0.6f) else Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("party_search_result_row_${party.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = party.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    softWrap = true,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected party",
                        tint = Secondary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                }
            }

            if (party.partyGroup.isNotBlank() || party.area.isNotBlank() || party.phone.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (party.partyGroup.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = party.partyGroup,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val subInfo = listOfNotNull(
                        party.area.takeIf { it.isNotBlank() },
                        party.phone.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (subInfo.isNotBlank()) {
                        Text(
                            text = subInfo,
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = formatInr(party.balance),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = badgeBg
            ) {
                Text(
                    text = badgeLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                )
            }
        }
    }
}
