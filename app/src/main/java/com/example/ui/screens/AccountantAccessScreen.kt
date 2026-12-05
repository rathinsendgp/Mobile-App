package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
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
import com.example.viewmodel.AccountantAccessRecord
import java.util.Locale

private val HeroLightStart = Color(0xFFEFF6FF)
private val HeroLightEnd = Color(0xFFFFFFFF)
private val HeroLightBorder = Color(0xFFBFDBFE)
private val HeroBadgeBlueBg = Color(0xFFDBEAFE)
private val HeroBadgeBlueText = Color(0xFF1E40AF)
private val HeroBadgeSlateBg = Color(0xFFFFFFFF)
private val HeroBadgeSlateText = Color(0xFF475569)

@Composable
fun AccountantAccessScreen(
    companyNames: List<String>,
    accountants: List<AccountantAccessRecord>,
    onBack: () -> Unit,
    onAddAccountant: () -> Unit,
    onEditAccountant: (AccountantAccessRecord) -> Unit,
    onToggleSuspend: (AccountantAccessRecord) -> Unit,
    onDeleteAccountant: (AccountantAccessRecord) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val clipboardManager = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFirmFilter by remember { mutableStateOf("ALL") }
    var firmMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var pendingDeleteTarget by remember { mutableStateOf<AccountantAccessRecord?>(null) }

    val availableFirms = remember(companyNames) {
        companyNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    val filteredAccountants = remember(accountants, searchQuery, selectedFirmFilter) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        accountants.filter { acc ->
            val firmOk = selectedFirmFilter == "ALL" ||
                acc.assignedFirms.any { it.equals(selectedFirmFilter, ignoreCase = true) }
            val queryOk = q.isEmpty() ||
                acc.name.lowercase(Locale.getDefault()).contains(q) ||
                acc.firmName.lowercase(Locale.getDefault()).contains(q) ||
                acc.email.lowercase(Locale.getDefault()).contains(q) ||
                acc.icaiMembershipNo.lowercase(Locale.getDefault()).contains(q)
            firmOk && queryOk
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Sticky Mobile Header
        Surface(
            color = Color.White,
            shadowElevation = 1.dp,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("accountant_access_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go Back",
                                tint = OnSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Accountant Access",
                            fontSize = 13.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "BuildX GST Security",
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            color = SlateLight
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ReceivableBg,
                        border = BorderStroke(1.dp, ReceivableBadgeBg.copy(alpha = 0.8f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ReceivableDot)
                            )
                            Text(
                                text = "RBAC Active",
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ReceivableText
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { overflowMenuExpanded = true },
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    tint = SlateLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Add Accountant", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    onAddAccountant()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Reset Filters", fontSize = 12.5.sp) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    searchQuery = ""
                                    selectedFirmFilter = "ALL"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Scrollable Main Body
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
                    .imePadding()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("accountant_access_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Clean Light Hero Card
                item(key = "hero_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HeroLightStart,
                        border = BorderStroke(1.dp, HeroLightBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = HeroBadgeBlueBg,
                                    border = BorderStroke(1.dp, HeroLightBorder),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Accountant Access",
                                        fontSize = 15.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = "Assign permissions and company access for your CA or tax consultant.",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = SlateMuted
                                    )
                                }
                            }

                            // Primary "+ Add Accountant" CTA
                            Surface(
                                onClick = onAddAccountant,
                                shape = RoundedCornerShape(10.dp),
                                color = Primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .testTag("accountant_add_banner_btn")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add Accountant",
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Registered Accountants Header + Search + Firm Filter
                item(key = "directory_controls") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = SlateMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Registered Accountants (${filteredAccountants.size})",
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                }
                                Text(
                                    text = "Quota: Unlimited",
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = SlateLight
                                )
                            }
                            Text(
                                text = "Manage external auditors, CA firms, and firm assignment boundaries",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = SlateLight
                            )
                        }

                        // Search Bar
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search name, CA firm, email...",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            color = SlateLight
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            color = OnSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("accountant_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = SlateMuted,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }

                        // Multi-Firm Filter Dropdown
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                onClick = { firmMenuExpanded = true },
                                shape = RoundedCornerShape(11.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, if (selectedFirmFilter != "ALL") Secondary else SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("accountant_firm_filter_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedFirmFilter == "ALL") {
                                            "All Assigned Firms (${availableFirms.size} active)"
                                        } else {
                                            selectedFirmFilter
                                        },
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = if (selectedFirmFilter != "ALL") FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selectedFirmFilter != "ALL") Primary else OnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select firm",
                                        tint = SlateLight,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = firmMenuExpanded,
                                onDismissRequest = { firmMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "All Assigned Firms (${availableFirms.size} active)",
                                            fontSize = 12.sp,
                                            fontWeight = if (selectedFirmFilter == "ALL") FontWeight.Bold else FontWeight.Normal,
                                            color = if (selectedFirmFilter == "ALL") Primary else OnSurface
                                        )
                                    },
                                    onClick = {
                                        selectedFirmFilter = "ALL"
                                        firmMenuExpanded = false
                                    }
                                )
                                availableFirms.forEach { firm ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = firm,
                                                fontSize = 12.sp,
                                                fontWeight = if (selectedFirmFilter == firm) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selectedFirmFilter == firm) Primary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedFirmFilter = firm
                                            firmMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Empty State Card OR Registered Accountants Cards
                if (filteredAccountants.isEmpty()) {
                    item(key = "empty_state_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            shadowElevation = 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = SlateBg,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = OnSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (accountants.isEmpty()) "No Accountants Configured" else "No Matching Accountants",
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = if (accountants.isEmpty()) {
                                        "Click \"+ Add Accountant\" to configure an accountant with granular permissions and assigned firm visibility."
                                    } else {
                                        "Try clearing your search keyword or switching the firm filter."
                                    },
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = SlateLight,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 270.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    onClick = {
                                        if (accountants.isEmpty()) {
                                            onAddAccountant()
                                        } else {
                                            searchQuery = ""
                                            selectedFirmFilter = "ALL"
                                        }
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    color = Primary,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .widthIn(max = 220.dp)
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .testTag("accountant_add_first_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (accountants.isEmpty()) "Add First Accountant" else "Reset Filters",
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredAccountants, key = { it.id }) { acc ->
                        RegisteredAccountantCard(
                            record = acc,
                            onCopyToken = {
                                clipboardManager.setText(AnnotatedString(acc.activationToken))
                                onShowFeedback("Activation token ${acc.activationToken} copied")
                            },
                            onEdit = { onEditAccountant(acc) },
                            onToggleSuspend = { onToggleSuspend(acc) },
                            onDelete = { pendingDeleteTarget = acc }
                        )
                    }
                }

                // 4. CA Security Boundaries Card
                item(key = "security_boundaries_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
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
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "CA Security Boundaries",
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = BlueSoftBg
                                ) {
                                    Text(
                                        text = "ISO 27001 Ready",
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Secondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

                            SecurityPolicyBullet("GSTR-1 & 3B audit ledger export with locked write-access.")
                            SecurityPolicyBullet("Multi-firm ledger view with auto-isolated financial years.")
                            SecurityPolicyBullet("Voucher deletion lock protects audit trail compliance.")
                        }
                    }
                }
            }
        }
    }

    pendingDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            title = {
                Text(
                    text = "Revoke Accountant Access?",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove ${target.name} (${target.email})? Their activation token will be immediately invalidated without affecting any accounting vouchers.",
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAccountant(target)
                        pendingDeleteTarget = null
                    }
                ) {
                    Text("Revoke", color = Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTarget = null }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun RegisteredAccountantCard(
    record: AccountantAccessRecord,
    onCopyToken: () -> Unit,
    onEdit: () -> Unit,
    onToggleSuspend: () -> Unit,
    onDelete: () -> Unit
) {
    val initials = record.name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "CA" }
    val hasAdminRestricted = "admin_firm_config" in record.permissions

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (record.isSuspended) PayableBadgeBg else CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registered_accountant_card_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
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
                            .background(if (record.isSuspended) ErrorContainer else BlueSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (record.isSuspended) Error else Primary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = record.name,
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = record.firmName.ifBlank { record.email },
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (record.isSuspended) ErrorContainer else ReceivableBg,
                    border = BorderStroke(1.dp, if (record.isSuspended) PayableBadgeBg else ReceivableBadgeBg)
                ) {
                    Text(
                        text = if (record.isSuspended) "SUSPENDED" else "ACTIVE",
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (record.isSuspended) OnErrorContainer else ReceivableText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                    )
                }
            }

            // Contact + Firms + Permissions Strip
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = buildString {
                            append(record.email)
                            if (record.phone.isNotBlank()) append(" • ${record.phone}")
                            if (record.icaiMembershipNo.isNotBlank()) append(" • ${record.icaiMembershipNo}")
                        },
                        fontSize = 10.5.sp,
                        lineHeight = 13.5.sp,
                        color = OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Firms: ${record.assignedFirms.joinToString(", ")}",
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${record.permissions.size}/9 Modules" + if (hasAdminRestricted) " • Admin" else "",
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasAdminRestricted) Error else ReceivableText
                        )
                    }
                }
            }

            // Token + Actions Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onCopyToken)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = record.activationToken,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Primary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy activation token",
                            tint = Primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = SurfaceContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onEdit)
                            .testTag("edit_accountant_btn_${record.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = OnSurfaceVariant, modifier = Modifier.size(13.dp))
                            Text("Edit", fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(SurfaceContainer)
                            .clickable(onClick = onToggleSuspend),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (record.isSuspended) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                            contentDescription = if (record.isSuspended) "Reactivate" else "Suspend",
                            tint = if (record.isSuspended) ReceivableSubText else SlateMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(ErrorContainer)
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Revoke access",
                            tint = Error,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityPolicyBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = ReceivableSubText,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(14.dp)
        )
        Text(
            text = text,
            fontSize = 11.sp,
            lineHeight = 14.5.sp,
            color = SlateMuted
        )
    }
}
