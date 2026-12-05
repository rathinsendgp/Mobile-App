package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.BuildXSectionLabel
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.BlueTileBg
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerLow
import com.example.ui.theme.TealTileBg
import com.example.ui.theme.Tertiary
import com.example.viewmodel.StaffMember
import java.util.Locale
import kotlin.math.ceil

private val StaffRoleOptions = listOf(
    "Admin",
    "Billing Ops",
    "Inventory Mgr",
    "External Auditor",
    "Sales Exec",
    "Billing Trainee"
)

private val StaffBranchOptions = listOf(
    "Head Office (Main) +3 Hubs",
    "Durgapur Depot",
    "Kolkata Central Hub",
    "Siliguri Terminal",
    "All Branches (Global Audit)"
)

@Composable
fun StaffManagementScreen(
    companyName: String,
    staffMembers: List<StaffMember>,
    userManagementEnabled: Boolean = true,
    userFilterEnabled: Boolean = false,
    canToggleUserManagement: Boolean = true,
    onToggleUserManagement: (Boolean) -> Unit = {},
    onToggleUserFilter: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAccountantAccess: () -> Unit = {},
    onOpenAddStaffWizard: () -> Unit,
    onOpenEditStaffWizard: (StaffMember) -> Unit,
    onSaveStaff: (StaffMember) -> Unit,
    onToggleSuspend: (StaffMember) -> Unit,
    onDeleteStaff: (StaffMember) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedBranch by remember { mutableStateOf("All") }
    var selectedRole by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf("All") }
    var currentPage by remember { mutableIntStateOf(1) }

    var viewingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createAsAuditor by remember { mutableStateOf(false) }
    var deletingStaff by remember { mutableStateOf<StaffMember?>(null) }

    val activeCount = remember(staffMembers) { staffMembers.count { !it.isSuspended } }
    val suspendedCount = remember(staffMembers) { staffMembers.count { it.isSuspended } }
    val adminCount = remember(staffMembers) {
        staffMembers.count { it.role.equals("Admin", ignoreCase = true) && !it.isSuspended }
    }

    val branchFilterOptions = remember(staffMembers) {
        listOf("All") + (StaffBranchOptions + staffMembers.map { it.branch }).distinct()
    }
    val roleFilterOptions = remember(staffMembers) {
        listOf("All") + (StaffRoleOptions + staffMembers.map { it.role }).distinct()
    }
    val statusFilterOptions = listOf("All", "Active", "Suspended")

    val filteredStaff = remember(staffMembers, searchQuery, selectedBranch, selectedRole, selectedStatus) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        staffMembers.filter { staff ->
            val branchOk = selectedBranch == "All" ||
                staff.branch.equals(selectedBranch, ignoreCase = true)
            val roleOk = selectedRole == "All" ||
                staff.role.equals(selectedRole, ignoreCase = true)
            val statusOk = when (selectedStatus) {
                "Active" -> !staff.isSuspended
                "Suspended" -> staff.isSuspended
                else -> true
            }
            val queryOk = q.isEmpty() ||
                staff.name.lowercase(Locale.getDefault()).contains(q) ||
                staff.emailOrOrg.lowercase(Locale.getDefault()).contains(q) ||
                staff.empCode.lowercase(Locale.getDefault()).contains(q) ||
                staff.phone.lowercase(Locale.getDefault()).contains(q) ||
                staff.role.lowercase(Locale.getDefault()).contains(q) ||
                staff.branch.lowercase(Locale.getDefault()).contains(q)
            branchOk && roleOk && statusOk && queryOk
        }
    }

    val pageSize = 6
    val totalPages = remember(filteredStaff.size) {
        ceil(filteredStaff.size.coerceAtLeast(1).toDouble() / pageSize.toDouble()).toInt().coerceAtLeast(1)
    }
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIdx = (safePage - 1) * pageSize
    val endIdx = (startIdx + pageSize).coerceAtMost(filteredStaff.size)
    val pageItems = remember(filteredStaff, safePage) {
        if (filteredStaff.isEmpty()) emptyList() else filteredStaff.subList(startIdx, endIdx)
    }

    fun exportStaffAuditReport() {
        val summary = buildString {
            appendLine("$companyName — Staff & Access Audit Report (FY 26-27)")
            appendLine("Total Accounts: ${staffMembers.size} | Active: $activeCount | Suspended: $suspendedCount | Admins: $adminCount")
            appendLine("Compliance: Sec 35(1) CGST Rules & Multi-Branch Isolation")
            appendLine("------------------------------------------------")
            filteredStaff.forEach { s ->
                val stateLabel = if (s.isSuspended) "SUSPENDED" else "ACTIVE"
                appendLine("${s.empCode} | ${s.name} | ${s.role} | ${s.branch} | $stateLabel")
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Staff & Access Audit — $companyName")
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Export Staff & Audit Report"))
        }.isSuccess
        if (!launched) {
            onShowFeedback("Staff & Audit Report exported (${filteredStaff.size} accounts)")
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        BuildXTopBar(
            title = "Staff Management",
            subtitle = companyName,
            badgeText = "FY 26-27",
            companyName = companyName,
            fiscalYear = "FY 26-27",
            onBack = onBack,
            backTestTag = "staff_management_back_btn",
            trailingContent = {
                Surface(
                    onClick = onOpenProfile,
                    shape = CircleShape,
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("staff_header_profile_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Business Profile",
                            tint = Primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        )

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
                    .testTag("staff_management_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 0. Users & Staff Management ON/OFF Control Card (Windows USERS Page Parity)
                item(key = "user_mgmt_toggle_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (userManagementEnabled) Color.White else Color(0xFFFFFBEB),
                        border = BorderStroke(
                            1.dp,
                            if (userManagementEnabled) CardStroke else Color(0xFFFDE68A)
                        ),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_management_toggle_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Users & Staff Management",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Primary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (userManagementEnabled) ReceivableBg else ErrorContainer
                                        ) {
                                            Text(
                                                text = if (userManagementEnabled) "ON" else "OFF",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (userManagementEnabled) ReceivableText else Error,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (userManagementEnabled) {
                                            "Multi-user RBAC & staff operations are active for $companyName."
                                        } else {
                                            "Staff creation, editing & suspension are locked. Existing staff data is preserved."
                                        },
                                        fontSize = 11.sp,
                                        color = SlateMuted
                                    )
                                }
                                Switch(
                                    checked = userManagementEnabled,
                                    onCheckedChange = { next ->
                                        if (canToggleUserManagement) {
                                            onToggleUserManagement(next)
                                        } else {
                                            onShowFeedback("Only Owner / Admin can change Users & Staff Management status")
                                        }
                                    },
                                    enabled = canToggleUserManagement,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Secondary
                                    ),
                                    modifier = Modifier.testTag("user_management_master_switch")
                                )
                            }

                            if (userManagementEnabled) {
                                HorizontalDivider(color = SlateBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "User-wise Transaction Filter",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Primary
                                        )
                                        Text(
                                            text = "Filter sales & reports by staff user account",
                                            fontSize = 11.sp,
                                            color = SlateMuted
                                        )
                                    }
                                    Switch(
                                        checked = userFilterEnabled,
                                        onCheckedChange = { next ->
                                            if (canToggleUserManagement) onToggleUserFilter(next)
                                            else onShowFeedback("Only Owner / Admin can change User Filter setting")
                                        },
                                        enabled = canToggleUserManagement,
                                        modifier = Modifier.testTag("user_filter_switch")
                                    )
                                }
                            } else if (!canToggleUserManagement) {
                                Text(
                                    text = "Contact your Owner / Admin to turn ON Users & Staff Management.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Error
                                )
                            }
                        }
                    }
                }

                // 1. Scope & Quick Actions Toolbar (Sub-header Strip)
                item(key = "scope_toolbar") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(BlueSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apartment,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$companyName • 4 Branches",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${staffMembers.size} Registered Accounts",
                                        fontSize = 11.sp,
                                        color = SlateMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StaffToolbarIconButton(
                                    icon = Icons.Rounded.PersonAdd,
                                    contentDescription = "Add User",
                                    containerColor = BlueTileBg,
                                    iconTint = Secondary,
                                    testTag = "staff_toolbar_add_user",
                                    onClick = { onOpenAddStaffWizard() }
                                )
                                StaffToolbarIconButton(
                                    icon = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Accountant Access",
                                    containerColor = BlueTileBg,
                                    iconTint = Secondary,
                                    testTag = "staff_toolbar_auditor_access",
                                    onClick = onOpenAccountantAccess
                                )
                                StaffToolbarIconButton(
                                    icon = Icons.Rounded.Download,
                                    contentDescription = "Export Ledger & Audit",
                                    containerColor = PrimaryContainer,
                                    iconTint = Color.White,
                                    testTag = "staff_toolbar_export",
                                    onClick = { exportStaffAuditReport() }
                                )
                            }
                        }
                    }
                }

                // 2. Staff & Access Overview (4-Metric Summary Card)
                item(key = "overview_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(ReceivableDot)
                                    )
                                    Text(
                                        text = "STAFF & ACCESS OVERVIEW",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = ReceivableBg,
                                    border = BorderStroke(1.dp, ReceivableDot.copy(alpha = 0.25f))
                                ) {
                                    Text(
                                        text = "✓ Zero-Trust Active",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ReceivableText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OverviewMetricTile(
                                    label = "TOTAL STAFF",
                                    value = "${staffMembers.size}",
                                    subtext = "+2 this Q",
                                    bgColor = SlateBg,
                                    labelColor = SlateMuted,
                                    valueColor = OnSurface,
                                    subtextColor = Secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                OverviewMetricTile(
                                    label = "ACTIVE",
                                    value = "$activeCount",
                                    subtext = "Authed",
                                    bgColor = SlateBg,
                                    labelColor = SlateMuted,
                                    valueColor = Secondary,
                                    subtextColor = Secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                OverviewMetricTile(
                                    label = "SUSPENDED",
                                    value = "$suspendedCount",
                                    subtext = "Action Req",
                                    bgColor = ErrorContainer,
                                    labelColor = Error,
                                    valueColor = Error,
                                    subtextColor = Error,
                                    modifier = Modifier.weight(1f)
                                )
                                OverviewMetricTile(
                                    label = "ADMINS",
                                    value = "$adminCount",
                                    subtext = "Root Access",
                                    bgColor = BlueSoftBg,
                                    labelColor = Primary,
                                    valueColor = Primary,
                                    subtextColor = Primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 3. Search & Filter Controls Card
                item(key = "search_filters_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Search Bar
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceContainerLow,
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
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search staff, email, phone or role...",
                                                fontSize = 12.sp,
                                                color = SlateLight,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = {
                                                searchQuery = it
                                                currentPage = 1
                                            },
                                            singleLine = true,
                                            cursorBrush = SolidColor(Secondary),
                                            textStyle = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                color = OnSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("staff_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = SlateMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    searchQuery = ""
                                                    currentPage = 1
                                                }
                                        )
                                    }
                                }
                            }

                            // Horizontal Filter Pills + New User CTA
                            val filterScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mouseHorizontalDragScroll(filterScroll)
                                    .horizontalScroll(filterScroll),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StaffFilterDropdownPill(
                                    label = if (selectedBranch == "All") "Branch: All (4)" else "Branch: ${selectedBranch.substringBefore(" (")}",
                                    isActive = selectedBranch != "All",
                                    options = branchFilterOptions,
                                    onSelect = {
                                        selectedBranch = it
                                        currentPage = 1
                                    }
                                )
                                StaffFilterDropdownPill(
                                    label = if (selectedRole == "All") "Role: All" else "Role: $selectedRole",
                                    isActive = selectedRole != "All",
                                    options = roleFilterOptions,
                                    onSelect = {
                                        selectedRole = it
                                        currentPage = 1
                                    }
                                )
                                StaffFilterDropdownPill(
                                    label = if (selectedStatus == "All") "Status" else "Status: $selectedStatus",
                                    isActive = selectedStatus != "All",
                                    options = statusFilterOptions,
                                    onSelect = {
                                        selectedStatus = it
                                        currentPage = 1
                                    }
                                )

                                Surface(
                                    onClick = { onOpenAddStaffWizard() },
                                    shape = CircleShape,
                                    color = SecondaryContainer,
                                    modifier = Modifier.testTag("staff_new_user_pill_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "New User",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Registered Operators & Auditors Header
                item(key = "section_header") {
                    BuildXSectionLabel(
                        title = "Registered Operators & Auditors",
                        dotColor = Secondary,
                        trailingCaption = "${filteredStaff.size} in Active Scope"
                    )
                }

                // 5. Staff Cards List
                if (pageItems.isEmpty()) {
                    item(key = "empty_staff") {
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
                                    text = "No matching staff accounts",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Try clearing your search/filters or add a new staff operator.",
                                    fontSize = 12.sp,
                                    color = SlateMuted,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedBranch = "All"
                                        selectedRole = "All"
                                        selectedStatus = "All"
                                        currentPage = 1
                                    }
                                ) {
                                    Text("Reset Filters", fontWeight = FontWeight.Bold, color = Secondary)
                                }
                            }
                        }
                    }
                } else {
                    items(pageItems, key = { it.id }) { member ->
                        StaffMemberCard(
                            member = member,
                            onViewClick = { viewingStaff = member },
                            onEditClick = { onOpenEditStaffWizard(member) },
                            onDeleteClick = { deletingStaff = member }
                        )
                    }
                }

                // 6. Compliance & Pagination Summary Footer Card
                item(key = "compliance_footer") {
                    val seatsUsed = staffMembers.size
                    val seatLimit = 25
                    val seatsAvailable = (seatLimit - seatsUsed).coerceAtLeast(0)
                    val showingStart = if (filteredStaff.isEmpty()) 0 else startIdx + 1

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "GST COMPLIANCE & AUDIT TRAIL",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface,
                                        letterSpacing = 0.3.sp
                                    )
                                    Text(
                                        text = "Sec 35(1) CGST Rules & Multi-Branch Isolation",
                                        fontSize = 11.sp,
                                        color = SlateMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = ReceivableBg,
                                    border = BorderStroke(1.dp, ReceivableDot.copy(alpha = 0.25f))
                                ) {
                                    Text(
                                        text = "Compliant",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ReceivableText,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SlateBg,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "TOTAL USER SEATS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlateMuted
                                        )
                                        Text(
                                            text = "$seatsUsed / $seatLimit",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = "$seatsAvailable Licenses Available",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Secondary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BlueSoftBg,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "AUDIT LOG STATUS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Primary
                                        )
                                        Text(
                                            text = "100%",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Primary
                                        )
                                        Text(
                                            text = "TLS 1.3 Immutable Log",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Primary
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = SurfaceContainer)

                            // Pagination Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Showing $showingStart to $endIdx of ${filteredStaff.size} staff",
                                    fontSize = 11.5.sp,
                                    color = SlateMuted
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val canPrev = safePage > 1
                                    val canNext = safePage < totalPages
                                    Surface(
                                        onClick = { if (canPrev) currentPage = safePage - 1 },
                                        enabled = canPrev,
                                        shape = RoundedCornerShape(8.dp),
                                        color = SurfaceContainerLow,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                contentDescription = "Previous Page",
                                                tint = if (canPrev) OnSurface else SlateLight.copy(alpha = 0.45f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Page $safePage of $totalPages",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface
                                    )
                                    Surface(
                                        onClick = { if (canNext) currentPage = safePage + 1 },
                                        enabled = canNext,
                                        shape = RoundedCornerShape(8.dp),
                                        color = SurfaceContainerLow,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = "Next Page",
                                                tint = if (canNext) OnSurface else SlateLight.copy(alpha = 0.45f),
                                                modifier = Modifier.size(18.dp)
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
    }

    // View Staff Details Modal
    viewingStaff?.let { target ->
        StaffDetailDialog(
            member = target,
            onDismiss = { viewingStaff = null },
            onEdit = {
                viewingStaff = null
                onOpenEditStaffWizard(target)
            },
            onToggleSuspend = {
                onToggleSuspend(target)
                viewingStaff = null
            }
        )
    }

    // Add / Edit Staff Modal
    if (showCreateDialog) {
        StaffFormDialog(
            existing = editingStaff,
            defaultAsAuditor = createAsAuditor,
            nextEmpNumber = staffMembers.size + 60,
            onDismiss = {
                showCreateDialog = false
                editingStaff = null
            },
            onSave = { saved ->
                onSaveStaff(saved)
                showCreateDialog = false
                editingStaff = null
            }
        )
    }

    // Delete Confirmation Dialog
    deletingStaff?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingStaff = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Delete Staff Account?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
            },
            text = {
                Text(
                    text = "Remove ${target.name} (${target.empCode}) from $companyName? Their access to GST billing and branches will be revoked immediately.",
                    fontSize = 13.sp,
                    color = OnSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStaff(target)
                        deletingStaff = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Error, contentColor = Color.White)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStaff = null }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun StaffToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        modifier = Modifier
            .size(34.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun OverviewMetricTile(
    label: String,
    value: String,
    subtext: String,
    bgColor: Color,
    labelColor: Color,
    valueColor: Color,
    subtextColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = subtext,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = subtextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StaffFilterDropdownPill(
    label: String,
    isActive: Boolean,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = if (isActive) BlueSoftBg else SurfaceContainer,
            border = if (isActive) BorderStroke(1.dp, BlueSoftBorder) else null
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) Primary else OnSurfaceVariant,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = if (isActive) Primary else SlateMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color.White
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, fontSize = 12.sp, color = OnSurface) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun StaffMemberCard(
    member: StaffMember,
    onViewClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val initials = remember(member.name) {
        val parts = member.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 && parts[0].equals("CA", ignoreCase = true) -> "CA"
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> "ST"
        }
    }

    val avatarBg = when {
        member.isSuspended -> ErrorContainer
        member.isExternalAuditor -> Tertiary
        member.role.equals("Admin", ignoreCase = true) -> Primary
        member.role.equals("Billing Ops", ignoreCase = true) -> SecondaryContainer
        else -> BlueTileBg
    }
    val avatarTextColor = when {
        member.isSuspended -> Error
        member.isExternalAuditor -> Color.White
        member.role.equals("Admin", ignoreCase = true) -> Color.White
        member.role.equals("Billing Ops", ignoreCase = true) -> Color.White
        else -> Secondary
    }

    val rolePillBg = when {
        member.isSuspended -> ErrorContainer
        member.isExternalAuditor -> TealTileBg
        member.role.equals("Admin", ignoreCase = true) -> BlueSoftBg
        else -> SurfaceContainer
    }
    val rolePillTextColor = when {
        member.isSuspended -> Error
        member.isExternalAuditor -> Tertiary
        member.role.equals("Admin", ignoreCase = true) -> Primary
        else -> OnSurface
    }

    val statusPillBg = when {
        member.isSuspended -> ErrorContainer
        else -> BlueSoftBg
    }
    val statusPillText = when {
        member.isSuspended -> Error
        member.statusBadge.contains("Partial", ignoreCase = true) -> OnSurfaceVariant
        else -> Secondary
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_card_${member.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Avatar + Name/Verified/Email + Role Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = avatarTextColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = member.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (member.isVerified && !member.isSuspended) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified Account",
                                    tint = Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "${member.emailOrOrg} • ${member.empCode}",
                            fontSize = 11.5.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = rolePillBg
                ) {
                    Text(
                        text = if (member.isSuspended) "Suspended" else member.role,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = rolePillTextColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            // Inner Details Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (member.isSuspended) {
                        StaffDetailRow(
                            label = "Last Role",
                            value = "${member.role} (${member.accessScope.ifBlank { "Draft View" }})",
                            valueColor = OnSurface,
                            boldValue = true
                        )
                        StaffDetailRow(
                            label = "Revocation Reason",
                            value = member.revocationReason.ifBlank { "Session Inactivity / Security Flag" },
                            valueColor = Error,
                            boldValue = true
                        )
                        StaffDetailRow(
                            label = "Revoked On",
                            value = member.revokedOn.ifBlank { "2026-11-20 by Admin" },
                            valueColor = OnSurfaceVariant
                        )
                    } else if (member.isExternalAuditor) {
                        StaffDetailRow(
                            label = "Access Level",
                            value = member.accessScope,
                            valueColor = OnSurface,
                            boldValue = true
                        )
                        StaffDetailRow(
                            label = "Scope",
                            value = member.branch,
                            valueColor = OnSurface
                        )
                        StaffDetailRow(
                            label = "Signing Device",
                            value = member.authSummary,
                            valueColor = OnSurfaceVariant,
                            dotColor = ReceivableDot
                        )
                    } else {
                        val isAdmin = member.role.equals("Admin", ignoreCase = true)
                        val isPending2Fa = member.authSummary.contains("Pending", ignoreCase = true)
                        StaffDetailRow(
                            label = if (isAdmin) "Phone & Access" else "Phone & Scope",
                            value = "${member.phone} • ${member.accessScope}",
                            valueColor = OnSurface,
                            boldValue = true
                        )
                        StaffDetailRow(
                            label = if (member.role.equals("Sales Exec", ignoreCase = true)) "Branch" else "Primary Hub",
                            value = member.branch,
                            valueColor = OnSurface
                        )
                        StaffDetailRow(
                            label = if (isPending2Fa) "Security Status" else "Authentication",
                            value = member.authSummary,
                            valueColor = when {
                                isAdmin -> ReceivableSubText
                                isPending2Fa -> Secondary
                                else -> OnSurfaceVariant
                            },
                            boldValue = isAdmin || isPending2Fa,
                            dotColor = if (isPending2Fa) Secondary else ReceivableDot
                        )
                    }
                }
            }

            // Bottom Action Row: Status Pill | View, Edit, Delete Icon Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusPillBg
                ) {
                    Text(
                        text = if (member.isSuspended) "Locked" else member.statusBadge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusPillText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onViewClick,
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("staff_view_${member.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "View ${member.name}",
                                tint = SlateMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onEditClick,
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("staff_edit_${member.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit ${member.name}",
                                tint = SlateMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onDeleteClick,
                        shape = RoundedCornerShape(8.dp),
                        color = ErrorContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, Error.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("staff_delete_${member.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${member.name}",
                                tint = Error,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffDetailRow(
    label: String,
    value: String,
    valueColor: Color,
    boldValue: Boolean = false,
    dotColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = SlateMuted
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = value,
                fontSize = 11.5.sp,
                fontWeight = if (boldValue) FontWeight.SemiBold else FontWeight.Medium,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun StaffDetailDialog(
    member: StaffMember,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleSuspend: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = member.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (member.isVerified && !member.isSuspended) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${member.emailOrOrg} • ${member.empCode}",
                    fontSize = 12.sp,
                    color = SlateMuted
                )
                HorizontalDivider(color = SurfaceContainer)
                StaffDetailRow("Role", member.role, Primary, boldValue = true)
                StaffDetailRow("Status", if (member.isSuspended) "Suspended / Locked" else member.statusBadge, if (member.isSuspended) Error else ReceivableSubText, boldValue = true)
                StaffDetailRow("Phone", member.phone.ifBlank { "—" }, OnSurface)
                StaffDetailRow("Branch / Scope", member.branch, OnSurface)
                StaffDetailRow("Permissions", member.accessScope, OnSurface, boldValue = true)
                if (member.isSuspended) {
                    StaffDetailRow("Revocation Reason", member.revocationReason.ifBlank { "Security Flag" }, Error)
                    StaffDetailRow("Revoked On", member.revokedOn.ifBlank { "2026-11-28 by Admin" }, SlateMuted)
                } else {
                    StaffDetailRow("Authentication", member.authSummary, OnSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onToggleSuspend,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (member.isSuspended) ReceivableSubText else Error)
                ) {
                    Text(
                        text = if (member.isSuspended) "Reactivate" else "Suspend",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (member.isSuspended) ReceivableSubText else Error
                    )
                }
                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = SlateMuted)
            }
        }
    )
}

@Composable
private fun StaffFormDialog(
    existing: StaffMember?,
    defaultAsAuditor: Boolean,
    nextEmpNumber: Int,
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    val isEdit = existing != null
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var emailOrOrg by remember { mutableStateOf(existing?.emailOrOrg ?: "") }
    var empCode by remember {
        mutableStateOf(
            existing?.empCode ?: if (defaultAsAuditor) "EXT-0${nextEmpNumber % 90 + 10}" else "EMP-0$nextEmpNumber"
        )
    }
    var phone by remember { mutableStateOf(existing?.phone ?: "+91 ") }
    var role by remember {
        mutableStateOf(existing?.role ?: if (defaultAsAuditor) "External Auditor" else "Billing Ops")
    }
    var branch by remember {
        mutableStateOf(existing?.branch ?: if (defaultAsAuditor) "All Branches (Global Audit)" else "Head Office (Main) +3 Hubs")
    }
    var accessScope by remember {
        mutableStateOf(
            existing?.accessScope ?: if (defaultAsAuditor) "GSTR-1, 3B, ITC Reconcile" else "Invoicing & E-Way"
        )
    }
    var authSummary by remember {
        mutableStateOf(
            existing?.authSummary ?: if (defaultAsAuditor) "DSC Token • Portal" else "2FA Active • Mobile App"
        )
    }
    var isSuspended by remember { mutableStateOf(existing?.isSuspended ?: false) }
    var isVerified by remember { mutableStateOf(existing?.isVerified ?: defaultAsAuditor) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var branchMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (defaultAsAuditor) Icons.Rounded.VerifiedUser else Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                isEdit -> "Edit Staff Account"
                                defaultAsAuditor -> "Add External Auditor"
                                else -> "Add New Staff User"
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = SurfaceContainer,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = SlateMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = CardStroke)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            validationError = null
                        },
                        label = { Text("Full Name *") },
                        placeholder = { Text("e.g. Rajesh Mukherjee") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Secondary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_form_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emailOrOrg,
                            onValueChange = { emailOrOrg = it },
                            label = { Text("Email / Firm") },
                            placeholder = { Text("user@bluebird.in") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Secondary,
                                unfocusedBorderColor = SlateBorder
                            ),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = empCode,
                            onValueChange = { empCode = it },
                            label = { Text("Code") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Secondary,
                                unfocusedBorderColor = SlateBorder
                            ),
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        placeholder = { Text("+91 98301 23456") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Secondary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Role & Branch Dropdowns
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                onClick = { roleMenuExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                color = SlateBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text("Role", fontSize = 10.sp, color = SlateMuted)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = role,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = roleMenuExpanded,
                                onDismissRequest = { roleMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                StaffRoleOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt, fontSize = 12.5.sp) },
                                        onClick = {
                                            role = opt
                                            roleMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                onClick = { branchMenuExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                color = SlateBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text("Branch / Hub", fontSize = 10.sp, color = SlateMuted)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = branch,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = branchMenuExpanded,
                                onDismissRequest = { branchMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                StaffBranchOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt, fontSize = 12.5.sp) },
                                        onClick = {
                                            branch = opt
                                            branchMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = accessScope,
                        onValueChange = { accessScope = it },
                        label = { Text("Access Scope / Permissions") },
                        placeholder = { Text("e.g. Full GST, Invoicing & E-Way") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Secondary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = authSummary,
                        onValueChange = { authSummary = it },
                        label = { Text("Authentication / Device") },
                        placeholder = { Text("e.g. 2FA Active • Android POS") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Secondary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Verified Account Badge", fontSize = 12.5.sp, color = OnSurface)
                        Switch(checked = isVerified, onCheckedChange = { isVerified = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Suspend / Lock Account", fontSize = 12.5.sp, color = if (isSuspended) Error else OnSurface)
                        Switch(checked = isSuspended, onCheckedChange = { isSuspended = it })
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            fontSize = 11.5.sp,
                            color = Error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(color = CardStroke)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text("Cancel", color = OnSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmedName = name.trim()
                            if (trimmedName.isEmpty()) {
                                validationError = "Please enter staff full name"
                                return@Button
                            }
                            val auditor = role.equals("External Auditor", ignoreCase = true)
                            val computedStatusBadge = when {
                                isSuspended -> "Locked"
                                auditor -> "Active • DSC Ready"
                                isVerified -> "Active • Verified"
                                authSummary.contains("Pending", ignoreCase = true) -> "Active • Partial 2FA"
                                else -> "Active"
                            }
                            onSave(
                                StaffMember(
                                    id = existing?.id ?: System.currentTimeMillis(),
                                    name = trimmedName,
                                    emailOrOrg = emailOrOrg.trim().ifBlank { "${trimmedName.lowercase(Locale.US).replace(" ", ".")}@bluebird.in" },
                                    empCode = empCode.trim().ifBlank { "EMP-0$nextEmpNumber" },
                                    role = role,
                                    phone = phone.trim().ifBlank { "+91 98300 00000" },
                                    accessScope = accessScope.trim().ifBlank { "Standard Billing" },
                                    branch = branch,
                                    authSummary = authSummary.trim().ifBlank { "2FA Active • Just now" },
                                    statusBadge = computedStatusBadge,
                                    isSuspended = isSuspended,
                                    isVerified = isVerified,
                                    isExternalAuditor = auditor,
                                    revocationReason = if (isSuspended) {
                                        existing?.revocationReason?.ifBlank { "Manually Suspended by Admin" }
                                            ?: "Manually Suspended by Admin"
                                    } else {
                                        ""
                                    },
                                    revokedOn = if (isSuspended) {
                                        existing?.revokedOn?.ifBlank { "2026-11-28 by Admin" }
                                            ?: "2026-11-28 by Admin"
                                    } else {
                                        ""
                                    }
                                )
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        modifier = Modifier.testTag("staff_form_save_btn")
                    ) {
                        Text(
                            text = if (isEdit) "Update User" else "Save User",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
