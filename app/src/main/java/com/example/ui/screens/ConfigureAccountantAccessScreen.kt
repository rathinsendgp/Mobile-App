package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.viewmodel.AccountantAccessRecord
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ACCOUNTANT_EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val ACCOUNTANT_ICAI_REGEX = Regex("^\\d{6}$")
private val activationTokenRng = SecureRandom()

private val ConfigHeaderNavy = Color(0xFF0C1A2E)
private val FirmPillNavy = Color(0xFF10243E)
private val FirmPillBorder = Color(0xFF1B385E)
private val SaveButtonNavy = Color(0xFF0F2137)

private data class AccountantModulePermission(
    val key: String,
    val title: String,
    val description: String,
    val defaultEnabled: Boolean,
    val isRestricted: Boolean = false
)

private val accountantModulePermissions = listOf(
    AccountantModulePermission(
        key = "reports_pnl_bs",
        title = "Reports, P&L & Balance Sheet",
        description = "Full access to financial statements & audits",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "gst_returns_itc",
        title = "GSTR-1, GSTR-3B & ITC Reports",
        description = "Direct GST data exports for government portal",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "view_purchase",
        title = "View Purchase Bills",
        description = "Inspect supplier bills and ITC inward supplies",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "edit_purchase",
        title = "Record / Edit Purchase Bills",
        description = "Allow booking purchase invoices & expenses",
        defaultEnabled = false
    ),
    AccountantModulePermission(
        key = "view_sales",
        title = "View Sales Invoices & Day Book",
        description = "Audit sales registers and outward registers",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "edit_sales",
        title = "Create / Edit Sales Invoices",
        description = "Issue sales invoices or credit adjustments",
        defaultEnabled = false
    ),
    AccountantModulePermission(
        key = "bank_payments",
        title = "Bank Accounts & Payment-In/Out",
        description = "Review payment vouchers & reconciliations",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "parties_ledger",
        title = "Parties Ledger & Statements",
        description = "Party ledgers, opening balance & adjustments",
        defaultEnabled = true
    ),
    AccountantModulePermission(
        key = "admin_firm_config",
        title = "Admin Settings & Firm Config (Restricted)",
        description = "Warning: Allows modifying firm GSTIN, invoice sequence, and tax configuration.",
        defaultEnabled = false,
        isRestricted = true
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigureAccountantAccessScreen(
    activeCompanyName: String,
    availableCompanyNames: List<String>,
    existingRecord: AccountantAccessRecord?,
    onCancel: () -> Unit,
    onSave: (AccountantAccessRecord) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onCancel)

    val allFirms = remember(activeCompanyName, availableCompanyNames) {
        (listOf(activeCompanyName) + availableCompanyNames)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val defaultPermissions = remember {
        accountantModulePermissions.filter { it.defaultEnabled }.map { it.key }.toSet()
    }

    var name by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.name ?: "")
    }
    var firmName by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.firmName ?: "")
    }
    var email by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.email ?: "")
    }
    var phone by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.phone ?: "")
    }
    var icaiMembershipNo by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.icaiMembershipNo ?: "")
    }
    var selectedFirms by remember(existingRecord?.id) {
        mutableStateOf(
            existingRecord?.assignedFirms?.toSet()?.takeIf { it.isNotEmpty() }
                ?: setOf(activeCompanyName)
        )
    }
    var selectedPermissions by remember(existingRecord?.id) {
        mutableStateOf(
            existingRecord?.permissions ?: defaultPermissions
        )
    }
    var auditNotes by remember(existingRecord?.id) {
        mutableStateOf(existingRecord?.auditNotes ?: "")
    }

    val standardPermissions = remember { accountantModulePermissions.filterNot { it.isRestricted } }
    val restrictedPermission = remember { accountantModulePermissions.first { it.isRestricted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
            .imePadding()
    ) {
        // Deep Navy Header (#0C1A2E)
        Surface(
            color = ConfigHeaderNavy,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (existingRecord == null) "Configure Accountant Access" else "Edit Accountant Access",
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Set up credentials, multi-firm assignments, and role-based permissions",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onCancel,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("configure_accountant_close_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Content Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Basic Identity Form Card
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    shadowElevation = 0.5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        AccountantFormField(
                            label = "Accountant / CA Name",
                            required = true,
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "e.g. CA Amit Mukherjee",
                            testTag = "configure_acc_name_input"
                        )
                        AccountantFormField(
                            label = "CA Firm / Consultancy Name",
                            required = false,
                            value = firmName,
                            onValueChange = { firmName = it },
                            placeholder = "e.g. Mukherjee & Co. Chartered Accountants",
                            testTag = "configure_acc_firm_input"
                        )
                        AccountantFormField(
                            label = "Accountant Email Address",
                            required = true,
                            value = email,
                            onValueChange = { email = it },
                            placeholder = "accountant@ca-firm.in",
                            leadingIcon = Icons.Rounded.Email,
                            keyboardType = KeyboardType.Email,
                            helperText = "Invitation token and credential link will be bound to this email.",
                            testTag = "configure_acc_email_input"
                        )
                        AccountantFormField(
                            label = "Mobile Number / WhatsApp",
                            required = false,
                            value = phone,
                            onValueChange = { phone = it },
                            placeholder = "+91 98765 43210",
                            leadingIcon = Icons.Rounded.Call,
                            keyboardType = KeyboardType.Phone,
                            testTag = "configure_acc_phone_input"
                        )
                        AccountantFormField(
                            label = "ICAI / Professional Membership No.",
                            optionalTag = "(Optional)",
                            value = icaiMembershipNo,
                            onValueChange = { icaiMembershipNo = it },
                            placeholder = "e.g. ICAI-048214",
                            testTag = "configure_acc_icai_input"
                        )
                    }
                }

                // 2. Assigned Firms Visibility Card
                Surface(
                    shape = RoundedCornerShape(13.dp),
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
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                    append("Assigned Firms Visibility ")
                                }
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Error)) {
                                    append("*")
                                }
                            },
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            allFirms.forEach { firm ->
                                val isSelected = firm in selectedFirms
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSelected) FirmPillNavy else SlateBg,
                                    border = BorderStroke(1.dp, if (isSelected) FirmPillBorder else SlateBorder),
                                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            selectedFirms = if (isSelected) {
                                                selectedFirms - firm
                                            } else {
                                                selectedFirms + firm
                                            }
                                        }
                                        .testTag("configure_acc_firm_pill_${firm.lowercase(Locale.ENGLISH)}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Apartment,
                                            contentDescription = null,
                                            tint = if (isSelected) Color(0xFFCBD5E1) else SlateLight,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = firm.uppercase(Locale.getDefault()),
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else OnSurfaceVariant,
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = ReceivableDot,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Accountant will only be able to view or edit books for selected firms.",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = SlateLight
                        )
                    }
                }

                // 3. Granular Module Permissions Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Granular Module Permissions",
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "Define what this accountant is authorized to view or edit",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = SlateLight
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Select All",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        selectedPermissions = accountantModulePermissions.map { it.key }.toSet()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("configure_acc_select_all_perms")
                            )
                            Text(
                                text = "|",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = SlateBorder
                            )
                            Text(
                                text = "Reset Defaults",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        selectedPermissions = defaultPermissions
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("configure_acc_reset_perms")
                            )
                        }
                    }

                    // 8 Standard Permission Cards
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        standardPermissions.forEach { perm ->
                            val checked = perm.key in selectedPermissions
                            PermissionOptionCard(
                                title = perm.title,
                                description = perm.description,
                                checked = checked,
                                isRestricted = false,
                                testTag = "perm_card_${perm.key}",
                                onToggle = {
                                    selectedPermissions = if (checked) {
                                        selectedPermissions - perm.key
                                    } else {
                                        selectedPermissions + perm.key
                                    }
                                }
                            )
                        }
                    }

                    // Restricted Admin Warning Box
                    val adminChecked = restrictedPermission.key in selectedPermissions
                    PermissionOptionCard(
                        title = restrictedPermission.title,
                        description = restrictedPermission.description,
                        checked = adminChecked,
                        isRestricted = true,
                        testTag = "perm_card_${restrictedPermission.key}",
                        onToggle = {
                            selectedPermissions = if (adminChecked) {
                                selectedPermissions - restrictedPermission.key
                            } else {
                                selectedPermissions + restrictedPermission.key
                            }
                        }
                    )
                }

                // 4. Internal Audit Notes Card
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    shadowElevation = 0.5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Audit Notes / Internal Memo",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                if (auditNotes.isEmpty()) {
                                    Text(
                                        text = "e.g. Authorized to conduct quarterly audit and GST reconciliation for FY 2026–27.",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = SlateLight
                                    )
                                }
                                BasicTextField(
                                    value = auditNotes,
                                    onValueChange = { auditNotes = it },
                                    minLines = 2,
                                    maxLines = 4,
                                    cursorBrush = SolidColor(ConfigHeaderNavy),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = OnSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("configure_acc_notes_input")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        // Sticky Bottom Action Dock
        HorizontalDivider(color = SlateBorder)
        Surface(
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onCancel,
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("configure_accountant_cancel_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Surface(
                        onClick = {
                            val trimmedName = name.trim()
                            val trimmedEmail = email.trim()
                            val trimmedPhone = phone.trim()
                            val phoneDigits = trimmedPhone.filter(Char::isDigit)
                            val trimmedIcai = icaiMembershipNo.trim().uppercase(Locale.getDefault())
                            when {
                                trimmedName.isEmpty() -> {
                                    onShowFeedback("Please enter Accountant / CA Name")
                                    return@Surface
                                }
                                trimmedEmail.isEmpty() || !ACCOUNTANT_EMAIL_REGEX.matches(trimmedEmail) -> {
                                    onShowFeedback("Please enter a valid Accountant Email Address")
                                    return@Surface
                                }
                                trimmedPhone.isNotEmpty() && phoneDigits.length !in 7..15 -> {
                                    onShowFeedback("Please enter a valid Accountant Phone Number (7–15 digits)")
                                    return@Surface
                                }
                                trimmedIcai.isNotEmpty() && !ACCOUNTANT_ICAI_REGEX.matches(trimmedIcai) -> {
                                    onShowFeedback("ICAI Membership Number must be 6 digits")
                                    return@Surface
                                }
                                selectedFirms.isEmpty() -> {
                                    onShowFeedback("Select at least one Assigned Firm")
                                    return@Surface
                                }
                                selectedPermissions.isEmpty() -> {
                                    onShowFeedback("Enable at least one module permission")
                                    return@Surface
                                }
                            }
                            val token = existingRecord?.activationToken?.ifBlank { null }
                                ?: generateActivationToken()
                            val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
                            val record = AccountantAccessRecord(
                                id = existingRecord?.id ?: System.currentTimeMillis(),
                                name = trimmedName,
                                firmName = firmName.trim(),
                                email = trimmedEmail,
                                phone = trimmedPhone,
                                icaiMembershipNo = trimmedIcai,
                                assignedFirms = selectedFirms.toList(),
                                permissions = selectedPermissions,
                                auditNotes = auditNotes.trim(),
                                activationToken = token,
                                isSuspended = existingRecord?.isSuspended ?: false,
                                createdAtLabel = existingRecord?.createdAtLabel ?: today
                            )
                            onSave(record)
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = SaveButtonNavy,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("configure_accountant_save_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (existingRecord == null) {
                                    "Save & Issue Activation Token"
                                } else {
                                    "Update Access & Permissions"
                                },
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountantFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    required: Boolean = false,
    optionalTag: String? = null,
    leadingIcon: ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    helperText: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurfaceVariant)) {
                    append(label)
                }
                if (required) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Error)) {
                        append(" *")
                    }
                }
                if (!optionalTag.isNullOrBlank()) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = SlateLight)) {
                        append(" $optionalTag")
                    }
                }
            },
            fontSize = 12.sp,
            lineHeight = 16.sp
        )

        Surface(
            shape = RoundedCornerShape(9.dp),
            color = SlateBg,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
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
                        cursorBrush = SolidColor(ConfigHeaderNavy),
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = OnSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(testTag)
                    )
                }
            }
        }

        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = SlateLight
            )
        }
    }
}

@Composable
private fun PermissionOptionCard(
    title: String,
    description: String,
    checked: Boolean,
    isRestricted: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (isRestricted) PayableBg.copy(alpha = 0.65f) else Color.White,
        border = BorderStroke(
            1.dp,
            when {
                isRestricted -> PayableBadgeBg
                checked -> ConfigHeaderNavy.copy(alpha = 0.35f)
                else -> CardStroke
            }
        ),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onToggle)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = if (isRestricted) Error else ConfigHeaderNavy,
                    uncheckedColor = if (isRestricted) Error.copy(alpha = 0.55f) else SlateLight
                ),
                modifier = Modifier.size(24.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRestricted) PayableText else OnSurface
                )
                Text(
                    text = description,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = if (isRestricted) Error.copy(alpha = 0.85f) else SlateLight
                )
            }
        }
    }
}

private fun generateActivationToken(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix = buildString(10) {
        repeat(10) {
            append(chars[activationTokenRng.nextInt(chars.length)])
        }
    }
    return "CA-BX-$suffix"
}
