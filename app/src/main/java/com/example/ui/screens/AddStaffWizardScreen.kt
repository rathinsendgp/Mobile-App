package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.PurpleTileBg
import com.example.ui.theme.PurpleTileTint
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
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

@Composable
fun AddStaffWizardScreen(
    companyName: String,
    companyGstin: String,
    existingMember: StaffMember? = null,
    existingCount: Int,
    onClose: () -> Unit,
    onOpenProfile: () -> Unit,
    onSaveStaff: (StaffMember, Int) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val isEditing = existingMember != null
    var currentStep by remember { mutableIntStateOf(1) }

    BackHandler {
        if (currentStep > 1) {
            currentStep -= 1
        } else {
            onClose()
        }
    }

    val firmBranches = remember(companyName, companyGstin) {
        StaffPermissionCatalog.firmBranches(companyName, companyGstin)
    }

    // Step 1 state
    var fullName by remember(existingMember) { mutableStateOf(existingMember?.name ?: "") }
    var officialEmail by remember(existingMember) { mutableStateOf(existingMember?.emailOrOrg ?: "") }
    var mobileNumber by remember(existingMember) {
        mutableStateOf(
            existingMember?.phone
                ?.removePrefix("+91")
                ?.trim()
                ?: ""
        )
    }
    var terminalRestriction by remember(existingMember) {
        mutableStateOf(
            existingMember?.terminalRestriction?.ifBlank { null }
                ?: StaffPermissionCatalog.terminalRestrictionOptions[1]
        )
    }
    var isAccountActive by remember(existingMember) {
        mutableStateOf(existingMember?.isSuspended?.not() ?: true)
    }
    var showTerminalDropdown by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // Step 2 state
    var selectedRoleKey by remember(existingMember) {
        mutableStateOf(
            existingMember?.rolePresetKey?.ifBlank { null }
                ?: existingMember?.let { StaffPermissionCatalog.inferPresetKeyFromRole(it.role) }
                ?: "billing"
        )
    }
    var selectedBranchIds by remember(existingMember, firmBranches) {
        val initial = if (existingMember != null && existingMember.authorizedBranches.isNotEmpty()) {
            existingMember.authorizedBranches.toSet() + "branch_ho"
        } else {
            firmBranches.filter { it.defaultAuthorized }.map { it.id }.toSet()
        }
        mutableStateOf(initial)
    }

    // Step 3 state
    var selectedPermissionIds by remember(existingMember) {
        val initial = if (existingMember != null && existingMember.grantedPermissionIds.isNotEmpty()) {
            existingMember.grantedPermissionIds.toSet()
        } else {
            StaffPermissionCatalog.defaultCheckedIds()
        }
        mutableStateOf(initial)
    }
    var permissionSearch by remember { mutableStateOf("") }
    var expandedModules by remember { mutableStateOf(setOf("sales")) }

    val selectedRolePreset = remember(selectedRoleKey) {
        StaffPermissionCatalog.rolePresets.firstOrNull { it.key == selectedRoleKey }
            ?: StaffPermissionCatalog.rolePresets[2]
    }

    val companyDomain = remember(companyName) {
        val slug = companyName.trim()
            .split(" ")
            .firstOrNull()
            ?.lowercase(Locale.getDefault())
            ?.filter { it.isLetterOrDigit() }
            .orEmpty()
            .ifBlank { "bluebird" }
        "@$slug.in"
    }

    val listState = rememberLazyListState()
    LaunchedEffect(currentStep) {
        listState.scrollToItem(0)
    }

    fun selectRolePreset(preset: StaffRolePreset) {
        selectedRoleKey = preset.key
        if (!preset.isCustom) {
            selectedPermissionIds = StaffPermissionCatalog.presetPermissionsFor(
                roleKey = preset.key,
                currentSelection = selectedPermissionIds
            )
        }
    }

    fun handleFinalSubmit() {
        val cleanName = fullName.trim()
        val cleanEmail = officialEmail.trim()
        if (cleanName.isEmpty()) {
            currentStep = 1
            onShowFeedback("Please enter the operator's Full Legal Name")
            return
        }
        if (cleanEmail.isEmpty()) {
            currentStep = 1
            onShowFeedback("Please enter an Official Email ID")
            return
        }
        val cleanPhoneDigits = mobileNumber.trim()
        val formattedPhone = when {
            cleanPhoneDigits.isEmpty() -> "+91 98302 44109"
            cleanPhoneDigits.startsWith("+") -> cleanPhoneDigits
            else -> "+91 $cleanPhoneDigits"
        }

        val authorizedBranchOptions = firmBranches.filter { it.id in selectedBranchIds }
        val primaryBranchSummary = when {
            authorizedBranchOptions.size >= firmBranches.size -> "Head Office (Main) +3 Hubs"
            authorizedBranchOptions.size > 1 -> "Head Office (Main) +${authorizedBranchOptions.size - 1} Hubs"
            else -> authorizedBranchOptions.firstOrNull()?.shortBranchName ?: "Head Office (Main)"
        }

        val permCount = selectedPermissionIds.size
        val scopeLabel = when {
            permCount >= 90 -> "Full GST & Root ($permCount/96)"
            else -> "${selectedRolePreset.clearanceDescription.removeSuffix(" Scope")} ($permCount/96)"
        }

        val authSummaryText = when {
            !isAccountActive -> "Revoked"
            terminalRestriction.contains("FIDO2") -> "FIDO2 Biometric • Invite Sent"
            terminalRestriction.contains("POS") -> "POS Terminal • Invite Sent"
            terminalRestriction.contains("Static IP") -> "Office Static IP • Invite Sent"
            else -> "2FA Invite Sent • 48h Link"
        }

        val nextEmpCode = existingMember?.empCode?.ifBlank { null }
            ?: "EMP-${(existingCount + 60).toString().padStart(3, '0')}"

        val member = StaffMember(
            id = existingMember?.id ?: System.currentTimeMillis(),
            name = cleanName,
            emailOrOrg = cleanEmail,
            empCode = nextEmpCode,
            role = selectedRolePreset.staffRoleLabel,
            phone = formattedPhone,
            accessScope = scopeLabel,
            branch = primaryBranchSummary,
            authSummary = authSummaryText,
            statusBadge = if (!isAccountActive) "Locked" else if (selectedRoleKey == "admin") "Active • Verified" else "Active",
            isSuspended = !isAccountActive,
            isVerified = selectedRoleKey == "admin" || (existingMember?.isVerified == true),
            isExternalAuditor = existingMember?.isExternalAuditor ?: false,
            revocationReason = if (!isAccountActive) "Paused on Creation by Admin" else "",
            revokedOn = if (!isAccountActive) "2026-11-28 by Admin" else "",
            terminalRestriction = terminalRestriction,
            authorizedBranches = selectedBranchIds.toList(),
            grantedPermissionIds = selectedPermissionIds.toList(),
            rolePresetKey = selectedRoleKey
        )
        onSaveStaff(member, permCount)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
            .imePadding()
    ) {
        // 1. Fixed Top App Header (Matches HTML + BuildX clean light chrome)
        Surface(
            color = Color.White,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            onClick = onClose,
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceContainerLow,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("add_staff_close_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Add Staff",
                                    tint = OnSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditing) "Edit Staff Account" else "Add New Staff Account",
                                fontFamily = InterFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${companyName.uppercase(Locale.getDefault())} • FY 26-27",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMuted,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = onOpenProfile,
                        shape = CircleShape,
                        color = Primary,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("add_staff_profile_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Business Profile",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = SlateBorder.copy(alpha = 0.65f))

                // 2. Stepper Indicator Header
                WizardStepperHeader(
                    currentStep = currentStep,
                    onSelectStep = { currentStep = it }
                )
            }
        }

        // 3. Scrollable Wizard Body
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
                    .testTag("add_staff_wizard_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 14.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentStep) {
                    1 -> {
                        item(key = "step1_identity_card") {
                            OperatorIdentityCard(
                                fullName = fullName,
                                onFullNameChange = { fullName = it },
                                officialEmail = officialEmail,
                                onOfficialEmailChange = { officialEmail = it },
                                mobileNumber = mobileNumber,
                                onMobileNumberChange = { mobileNumber = it },
                                companyDomain = companyDomain
                            )
                        }
                        item(key = "step1_security_card") {
                            DeviceSecurityIsolationCard(
                                terminalRestriction = terminalRestriction,
                                dropdownExpanded = showTerminalDropdown,
                                onToggleDropdown = { showTerminalDropdown = it },
                                onSelectTerminal = {
                                    terminalRestriction = it
                                    showTerminalDropdown = false
                                },
                                isAccountActive = isAccountActive,
                                onToggleActive = { isAccountActive = it }
                            )
                        }
                    }

                    2 -> {
                        item(key = "step2_presets_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Select Staff Role Preset",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = "Applies instant baseline permission templates",
                                        fontSize = 11.5.sp,
                                        color = SlateMuted
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = BlueSoftBg,
                                    border = BorderStroke(1.dp, BlueSoftBorder)
                                ) {
                                    Text(
                                        text = "6 PRESETS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = StaffPermissionCatalog.rolePresets,
                            key = { "role_${it.key}" }
                        ) { preset ->
                            RolePresetOptionCard(
                                preset = preset,
                                selected = selectedRoleKey == preset.key,
                                onSelect = { selectRolePreset(preset) }
                            )
                        }

                        item(key = "step2_branch_isolation") {
                            MultiFirmBranchIsolationCard(
                                branches = firmBranches,
                                selectedBranchIds = selectedBranchIds,
                                onToggleBranch = { branchId ->
                                    selectedBranchIds = if (branchId in selectedBranchIds) {
                                        selectedBranchIds - branchId
                                    } else {
                                        selectedBranchIds + branchId
                                    }
                                }
                            )
                        }

                        item(key = "step2_clearance_card") {
                            EffectiveClearanceCard(
                                grantedCount = selectedPermissionIds.size,
                                scopeDescription = selectedRolePreset.clearanceDescription
                            )
                        }

                        item(key = "step2_compliance_notice") {
                            Section35ComplianceCard()
                        }
                    }

                    3 -> {
                        item(key = "step3_search_bulk_card") {
                            PermissionsSearchAndBulkCard(
                                searchQuery = permissionSearch,
                                onSearchChange = { permissionSearch = it },
                                selectedCount = selectedPermissionIds.size,
                                onGrantAll = {
                                    selectedPermissionIds = StaffPermissionCatalog.allPermissionIds.toSet()
                                    selectedRoleKey = "admin"
                                },
                                onClearAll = {
                                    selectedPermissionIds = emptySet()
                                    selectedRoleKey = "custom"
                                }
                            )
                        }

                        items(
                            items = StaffPermissionCatalog.modules,
                            key = { "mod_${it.key}" }
                        ) { module ->
                            val q = permissionSearch.trim().lowercase(Locale.getDefault())
                            val visibleItems = remember(module, q) {
                                if (q.isEmpty()) {
                                    module.items
                                } else {
                                    module.items.filter { item ->
                                        item.title.lowercase(Locale.getDefault()).contains(q) ||
                                            item.description.lowercase(Locale.getDefault()).contains(q) ||
                                            item.searchKeywords.lowercase(Locale.getDefault()).contains(q) ||
                                            item.risk.label.lowercase(Locale.getDefault()).contains(q)
                                    }
                                }
                            }
                            if (q.isEmpty() || visibleItems.isNotEmpty()) {
                                val isExpanded = if (q.length > 1) true else module.key in expandedModules
                                PermissionModuleAccordionCard(
                                    module = module,
                                    visibleItems = visibleItems,
                                    selectedPermissionIds = selectedPermissionIds,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedModules = if (module.key in expandedModules) {
                                            emptySet()
                                        } else {
                                            setOf(module.key)
                                        }
                                    },
                                    onSelectAllInModule = {
                                        val modIds = module.items.map { it.id }.toSet()
                                        selectedPermissionIds = selectedPermissionIds + modIds
                                        selectedRoleKey = "custom"
                                    },
                                    onClearModule = {
                                        val modIds = module.items.map { it.id }.toSet()
                                        selectedPermissionIds = selectedPermissionIds - modIds
                                        selectedRoleKey = "custom"
                                    },
                                    onTogglePermission = { permId ->
                                        selectedPermissionIds = if (permId in selectedPermissionIds) {
                                            selectedPermissionIds - permId
                                        } else {
                                            selectedPermissionIds + permId
                                        }
                                        selectedRoleKey = "custom"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Sticky Bottom Action Dock
        Surface(
            color = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep == 1) {
                        Surface(
                            onClick = { showResetConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_staff_reset_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset Inputs",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = { currentStep -= 1 },
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceContainerHigh,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_staff_prev_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = OnSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Back",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSurface
                                )
                            }
                        }
                    }

                    val ctaText = when (currentStep) {
                        1 -> "Proceed to Role & Scope"
                        2 -> "Review Granular Permissions"
                        else -> if (isEditing) "Update Staff Profile" else "Save Profile & Create User"
                    }
                    val ctaIcon = if (currentStep < 3) {
                        Icons.AutoMirrored.Rounded.ArrowForward
                    } else {
                        Icons.Rounded.VerifiedUser
                    }

                    Button(
                        onClick = {
                            if (currentStep < 3) {
                                currentStep += 1
                            } else {
                                handleFinalSubmit()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_staff_next_submit_btn")
                    ) {
                        Text(
                            text = ctaText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = ctaIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    text = "Reset Identity Inputs?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
            },
            text = {
                Text(
                    text = "Clear the operator's full name, email ID, and mobile number fields back to empty?",
                    fontSize = 13.sp,
                    color = OnSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        fullName = ""
                        officialEmail = ""
                        mobileNumber = ""
                        showResetConfirm = false
                        onShowFeedback("Operator identity fields cleared")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun WizardStepperHeader(
    currentStep: Int,
    onSelectStep: (Int) -> Unit
) {
    val stepTitle = when (currentStep) {
        1 -> "Step 1: Identity & Credentials"
        2 -> "Step 2: Role & Multi-Firm Scope"
        else -> "Step 3: 96 Granular Modules"
    }
    val stepPercent = when (currentStep) {
        1 -> "33%"
        2 -> "66%"
        else -> "100%"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$currentStep",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Text(
                    text = stepTitle,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "PHASE $currentStep OF 3",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Secondary
                    )
                    Text(
                        text = "• $stepPercent",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted
                    )
                }
            }
        }

        // 3-Segment Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (seg in 1..3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (currentStep >= seg) Primary else SurfaceContainerHigh)
                )
            }
        }

        // Clickable Step Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WizardStepTab(
                icon = Icons.Rounded.Badge,
                label = "Identity",
                active = currentStep == 1,
                testTag = "wizard_tab_identity",
                onClick = { onSelectStep(1) }
            )
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(SurfaceContainerHigh)
            )
            WizardStepTab(
                icon = Icons.Rounded.Security,
                label = "Role & Scope",
                active = currentStep == 2,
                testTag = "wizard_tab_role_scope",
                onClick = { onSelectStep(2) }
            )
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(SurfaceContainerHigh)
            )
            WizardStepTab(
                icon = Icons.Rounded.Tune,
                label = "Permissions (96)",
                active = currentStep == 3,
                testTag = "wizard_tab_permissions",
                onClick = { onSelectStep(3) }
            )
        }
    }
}

@Composable
private fun WizardStepTab(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Primary else SlateLight,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            color = if (active) Primary else SlateLight,
            maxLines = 1
        )
    }
}

@Composable
private fun OperatorIdentityCard(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    officialEmail: String,
    onOfficialEmailChange: (String) -> Unit,
    mobileNumber: String,
    onMobileNumberChange: (String) -> Unit,
    companyDomain: String
) {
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(BlueSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Operator Identity",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "Primary authentication credentials",
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder)
                ) {
                    Text(
                        text = "REQUIRED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Full Legal Name
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Full Legal Name",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                        Text(
                            text = "*",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Error
                        )
                    }
                    Text(
                        text = "As per PAN / Aadhaar",
                        fontSize = 10.sp,
                        color = SlateLight
                    )
                }
                WizardInputBox(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    placeholder = "e.g. Tanmoy Banerjee",
                    leadingIcon = Icons.Rounded.AccountCircle,
                    testTag = "staff_wizard_name_input"
                )
            }

            // Official Email ID
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Official Email ID",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                        Text(
                            text = "*",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Error
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TealTileBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = Tertiary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Domain: $companyDomain",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableText
                            )
                        }
                    }
                }
                WizardInputBox(
                    value = officialEmail,
                    onValueChange = onOfficialEmailChange,
                    placeholder = "e.g. tanmoy.b$companyDomain",
                    leadingIcon = Icons.Rounded.AlternateEmail,
                    keyboardType = KeyboardType.Email,
                    testTag = "staff_wizard_email_input"
                )
            }

            // Mobile / WhatsApp Number
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mobile / WhatsApp Number",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnSurface
                    )
                    Text(
                        text = "For OTP & 2FA",
                        fontSize = 10.sp,
                        color = SlateLight
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = "IN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Secondary)
                            Text(
                                text = "+91",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        WizardInputBox(
                            value = mobileNumber,
                            onValueChange = { if (it.length <= 13) onMobileNumberChange(it) },
                            placeholder = "98765 43210",
                            leadingIcon = Icons.Rounded.PhoneIphone,
                            keyboardType = KeyboardType.Phone,
                            testTag = "staff_wizard_phone_input"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceContainerLow,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = SlateLight,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.5.sp,
                        color = SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(Primary),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
        }
    }
}

@Composable
private fun DeviceSecurityIsolationCard(
    terminalRestriction: String,
    dropdownExpanded: Boolean,
    onToggleDropdown: (Boolean) -> Unit,
    onSelectTerminal: (String) -> Unit,
    isAccountActive: Boolean,
    onToggleActive: (Boolean) -> Unit
) {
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(BlueSoftBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Device & Security Isolation",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = "Hardware boundary configuration",
                        fontSize = 11.sp,
                        color = SlateMuted
                    )
                }
            }

            // Terminal Restriction Dropdown
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "Terminal Restriction Level",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurface
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { onToggleDropdown(true) },
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("staff_terminal_restriction_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Devices,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = terminalRestriction,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Select restriction",
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { onToggleDropdown(false) }
                    ) {
                        StaffPermissionCatalog.terminalRestrictionOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontSize = 13.sp,
                                        fontWeight = if (option == terminalRestriction) FontWeight.Bold else FontWeight.Normal,
                                        color = if (option == terminalRestriction) Primary else OnSurface
                                    )
                                },
                                onClick = { onSelectTerminal(option) }
                            )
                        }
                    }
                }
            }

            // Login Account Status Toggle
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceContainerLow,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Login Account Status",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isAccountActive) ReceivableDot else Error)
                            )
                            Text(
                                text = if (isAccountActive) {
                                    "Active Profile (Ready for Immediate Invite)"
                                } else {
                                    "Locked Profile (Invite Paused)"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAccountActive) Tertiary else Error
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isAccountActive,
                        onCheckedChange = onToggleActive,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Primary
                        ),
                        modifier = Modifier.testTag("staff_account_status_switch")
                    )
                }
            }

            // Encrypted Activation Info Banner
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BlueSoftBg,
                border = BorderStroke(1.dp, BlueSoftBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = "User will receive an encrypted activation invitation link on their registered email valid for 48 hours with self-serve biometric onboarding.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RolePresetOptionCard(
    preset: StaffRolePreset,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val badgeBg = when (preset.key) {
        "admin", "billing" -> Primary
        "manager" -> SecondaryContainer
        "inventory" -> TealTileBg
        "sales" -> SurfaceContainerHigh
        else -> SlateBorder
    }
    val badgeFg = when (preset.key) {
        "admin", "billing", "manager" -> Color.White
        "inventory" -> ReceivableText
        else -> OnSurfaceVariant
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BlueSoftBg else Color.White,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) Primary else CardStroke),
        shadowElevation = if (selected) 1.dp else 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("role_preset_${preset.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                colors = RadioButtonDefaults.colors(
                    selectedColor = Primary,
                    unselectedColor = SlateLight
                ),
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preset.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Primary else OnSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = preset.badge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = preset.description,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = if (selected) OnSurface else SlateMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.moduleSummary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(text = "•", fontSize = 10.5.sp, color = SlateLight)
                    Text(
                        text = preset.scopeNote,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            preset.isDangerNote -> Error
                            preset.isRecommendedNote -> Tertiary
                            preset.isCustom -> Secondary
                            else -> SlateMuted
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiFirmBranchIsolationCard(
    branches: List<FirmBranchOption>,
    selectedBranchIds: Set<String>,
    onToggleBranch: (String) -> Unit
) {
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
                            tint = Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Multi-Firm Branch Isolation",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "Limit data queries to authorized branches",
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder)
                ) {
                    Text(
                        text = "${selectedBranchIds.size} of ${branches.size} Authorized",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                branches.forEach { branch ->
                    val checked = branch.isLocked || branch.id in selectedBranchIds
                    Surface(
                        onClick = { if (!branch.isLocked) onToggleBranch(branch.id) },
                        enabled = !branch.isLocked,
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, if (checked && !branch.isLocked) BlueSoftBorder else SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = if (branch.isLocked) null else { _ -> onToggleBranch(branch.id) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Primary,
                                        disabledCheckedColor = Primary.copy(alpha = 0.65f)
                                    ),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = branch.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "GSTIN: ${branch.gstin} • ${branch.subtitle}",
                                        fontSize = 10.sp,
                                        color = SlateMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            val (statusBg, statusFg, statusText) = when {
                                branch.isLocked -> Triple(SurfaceContainerHigh, SlateMuted, "LOCKED")
                                checked -> Triple(TealTileBg, ReceivableText, "ACTIVE")
                                else -> Triple(SurfaceContainerHigh, SlateLight, "RESTRICTED")
                            }
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = statusBg
                            ) {
                                Text(
                                    text = statusText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
private fun EffectiveClearanceCard(
    grantedCount: Int,
    scopeDescription: String
) {
    val targetFraction = (grantedCount.toFloat() / StaffPermissionCatalog.TOTAL_PERMISSIONS.toFloat())
        .coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300),
        label = "clearance_progress"
    )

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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calculated Effective Clearance",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurface
                )
                Text(
                    text = "$grantedCount / ${StaffPermissionCatalog.TOTAL_PERMISSIONS} Permissions Granted",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(SurfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Primary)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = scopeDescription,
                    fontSize = 11.sp,
                    color = SlateMuted
                )
                Text(
                    text = "Zero-Trust Multi-Branch Isolation",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tertiary
                )
            }
        }
    }
}

@Composable
private fun Section35ComplianceCard() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BlueSoftBg,
        border = BorderStroke(1.dp, BlueSoftBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Policy,
                contentDescription = null,
                tint = Secondary,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sec 35(1) CGST Compliance Mandate",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Text(
                    text = "Every billing modification, credit note void, and GST filing action triggered by this user will be cryptographically signed with immutable timestamped audit logs.",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun PermissionsSearchAndBulkCard(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCount: Int,
    onGrantAll: () -> Unit,
    onClearAll: () -> Unit
) {
    val pct = String.format(
        Locale.US,
        "%.1f",
        (selectedCount * 100.0) / StaffPermissionCatalog.TOTAL_PERMISSIONS.toDouble()
    )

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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceContainerLow,
                border = BorderStroke(1.dp, SlateBorder),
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
                        modifier = Modifier.size(18.dp)
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search across all 96 permissions or codes...",
                                fontSize = 12.sp,
                                color = SlateLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            cursorBrush = SolidColor(Primary),
                            textStyle = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = OnSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_permissions_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = SlateMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onSearchChange("") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "$selectedCount Selected",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = "($pct% Coverage)",
                        fontSize = 10.5.sp,
                        color = SlateMuted
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onGrantAll,
                        shape = RoundedCornerShape(7.dp),
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder),
                        modifier = Modifier.testTag("staff_perm_grant_all_btn")
                    ) {
                        Text(
                            text = "Grant All (96)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = onClearAll,
                        shape = RoundedCornerShape(7.dp),
                        color = SurfaceContainer,
                        modifier = Modifier.testTag("staff_perm_clear_all_btn")
                    ) {
                        Text(
                            text = "Clear All (0)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionModuleAccordionCard(
    module: StaffPermissionModule,
    visibleItems: List<StaffPermissionItem>,
    selectedPermissionIds: Set<String>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectAllInModule: () -> Unit,
    onClearModule: () -> Unit,
    onTogglePermission: (String) -> Unit
) {
    val selectedInModule = remember(module.items, selectedPermissionIds) {
        module.items.count { it.id in selectedPermissionIds }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "accordion_chevron"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBg)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 11.dp)
                    .testTag("accordion_header_${module.key}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${module.index}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = module.title,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = module.subtitle,
                            fontSize = 10.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueSoftBorder)
                    ) {
                        Text(
                            text = "$selectedInModule/${module.items.size} Selected",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = SlateMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            // Accordion Body
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select All",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onSelectAllInModule)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = " • ",
                            fontSize = 10.5.sp,
                            color = SlateLight
                        )
                        Text(
                            text = "None",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onClearModule)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    HorizontalDivider(color = SurfaceContainer)

                    visibleItems.forEachIndexed { idx, item ->
                        val checked = item.id in selectedPermissionIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTogglePermission(item.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onTogglePermission(item.id) },
                                    colors = CheckboxDefaults.colors(checkedColor = Primary),
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(20.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = OnSurface,
                                        lineHeight = 16.sp
                                    )
                                    Text(
                                        text = item.description,
                                        fontSize = 11.sp,
                                        color = SlateMuted,
                                        lineHeight = 15.sp
                                    )
                                }
                            }

                            if (item.risk != PermissionRiskBadge.NONE) {
                                Spacer(modifier = Modifier.width(6.dp))
                                val (badgeBg, badgeFg) = when (item.risk) {
                                    PermissionRiskBadge.SENSITIVE -> AmberBadgeBg to AmberText
                                    PermissionRiskBadge.DANGER -> ErrorContainer to OnErrorContainer
                                    PermissionRiskBadge.APPROVAL -> PurpleTileBg to PurpleTileTint
                                    PermissionRiskBadge.NONE -> Color.Transparent to Color.Transparent
                                }
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = item.risk.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (idx < visibleItems.lastIndex) {
                            HorizontalDivider(color = SurfaceContainer.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }
    }
}
