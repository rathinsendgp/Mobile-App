package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.PartyType
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.Primary
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import java.util.Locale

private val PartyPageBg = PageSurface
private val PartyFieldBg = Color.White
private val PartyDivider = Color(0xFFE2E8F0)
private val EmeraldBg = Color(0xFFECFDF5)
private val EmeraldBorder = Color(0xFFA7F3D0)
private val EmeraldText = Color(0xFF065F46)
private val EmeraldAccent = Color(0xFF10B981)
private val RoseBg = Color(0xFFFFF1F2)
private val RoseBorder = Color(0xFFFECDD3)
private val RoseText = Color(0xFF881337)
private val AmberDot = Color(0xFFF59E0B)
private val ActionBlue = Secondary

private val CustomerTierOptions = listOf(
    "Standard Tier",
    "Tier 1 - Priority",
    "Tier 2 - Stockist",
    "Tier 3 - Retail Counter"
)

private val SalesUserOptions = listOf(
    "Amit Verma (Sales Head)",
    "Neha Sen (Key Accounts)",
    "Central Corporate"
)

private val AccountStatusOptions = listOf("Active", "Suspended")

private val BalanceDirectionOptions = listOf(
    "To Receive (Dr - Debit)",
    "To Pay (Cr - Credit)"
)

private val CreditStatusOptions = listOf(
    "ACTIVE (Normal Operations)",
    "CREDIT HOLD (Freeze New Invoicing)",
    "LEGAL ACTION (Strict Block)"
)

private val GstRegTypeOptions = listOf(
    "Regular GST Registered",
    "Unregistered Business",
    "Composition Dealer",
    "Consumer / Final Customer",
    "SEZ Unit / Developer",
    "Overseas Export Customer"
)

private val StateCodeOptions = listOf(
    "19 - West Bengal",
    "27 - Maharashtra",
    "07 - Delhi",
    "29 - Karnataka",
    "33 - Tamil Nadu",
    "24 - Gujarat"
)

private val TabTitles = listOf(
    "1. Basic Info",
    "2. Opening Bal",
    "3. GST & Tax",
    "4. Address"
)

private class PartyFormState(editingParty: PartyEntity?) {
    private val initialRawPhone = editingParty?.phone?.removePrefix("+91")?.trim() ?: ""
    private val initialWhatsapp = editingParty?.whatsappPhone?.removePrefix("+91")?.trim()?.ifBlank { initialRawPhone } ?: initialRawPhone
    private val initialGstin = editingParty?.gstin?.trim() ?: ""
    private val initialStateCode = when {
        initialGstin.length >= 2 -> StateCodeOptions.firstOrNull { it.startsWith(initialGstin.substring(0, 2)) } ?: StateCodeOptions[0]
        editingParty != null && editingParty.stateCode.isNotBlank() ->
            StateCodeOptions.firstOrNull { it.startsWith(editingParty.stateCode) } ?: StateCodeOptions[0]
        else -> StateCodeOptions[0]
    }

    // Tab 1: Basic Info
    var partyName by mutableStateOf(editingParty?.name ?: "")
    var partyGroup by mutableStateOf(
        editingParty?.partyGroup?.ifBlank { "General" } ?: "General"
    )
    var customerTier by mutableStateOf(CustomerTierOptions[0])
    var contactPerson by mutableStateOf(editingParty?.contactPerson ?: "")
    var primaryPhone by mutableStateOf(initialRawPhone)
    var whatsappSameAsPhone by mutableStateOf(editingParty?.whatsappPhone.isNullOrBlank() || initialWhatsapp == initialRawPhone)
    var whatsappPhone by mutableStateOf(initialWhatsapp)
    var emailAddress by mutableStateOf(editingParty?.email ?: "")
    var assignedSalesUser by mutableStateOf(SalesUserOptions[0])
    var accountStatus by mutableStateOf(AccountStatusOptions[0])
    var zoneTag by mutableStateOf(editingParty?.area ?: "")
    var registrationDate by mutableStateOf("2026-04-01")

    // Tab 2: Opening Balance & Credit (MUST read openingBalance, NOT running balance!)
    var openingAmountText by mutableStateOf(
        editingParty?.openingBalance?.let { bal ->
            if (bal > 0.0) String.format(Locale.US, "%.2f", bal) else ""
        } ?: ""
    )
    var balanceDirection by mutableStateOf(
        when {
            editingParty != null && editingParty.openingBalanceType.equals("TO_PAY", ignoreCase = true) -> BalanceDirectionOptions[1]
            editingParty?.type == PartyType.PAYABLE -> BalanceDirectionOptions[1]
            else -> BalanceDirectionOptions[0]
        }
    )
    var asOfDate by mutableStateOf("2026-04-01")
    var creditLimitText by mutableStateOf(
        editingParty?.creditLimit?.toLong()?.toString() ?: "50000"
    )
    var creditPeriodText by mutableStateOf(
        editingParty?.creditPeriodDays?.takeIf { it > 0 }?.toString() ?: "30"
    )
    var creditStatus by mutableStateOf(CreditStatusOptions[0])
    var creditHoldReason by mutableStateOf(editingParty?.subtitleNote ?: "")

    // Tab 3: GST & Tax
    var gstRegType by mutableStateOf(GstRegTypeOptions[0])
    var gstinText by mutableStateOf(editingParty?.gstin ?: "")
    var panText by mutableStateOf(
        editingParty?.pan?.ifBlank { if (initialGstin.length >= 12) initialGstin.substring(2, 12) else "" }
            ?: if (initialGstin.length >= 12) initialGstin.substring(2, 12) else ""
    )
    var stateCode by mutableStateOf(initialStateCode)
    var placeOfSupply by mutableStateOf(initialStateCode)

    // Tab 4: Address & Consignee
    var billingAddress by mutableStateOf(editingParty?.billingAddress ?: "")
    var sameAsBilling by mutableStateOf(editingParty?.shippingAddress.isNullOrBlank() || editingParty?.shippingAddress == editingParty?.billingAddress)
    var shippingAddress by mutableStateOf(editingParty?.shippingAddress ?: "")
    var consigneeName by mutableStateOf("")
    var consigneeGstin by mutableStateOf(editingParty?.gstin ?: "")
    var dispatchStreet by mutableStateOf("")
    var destinationCity by mutableStateOf(editingParty?.area ?: "")
    var destinationState by mutableStateOf(editingParty?.state?.ifBlank { "West Bengal" } ?: "West Bengal")
    var destinationPincode by mutableStateOf("")
}

@Composable
fun AddNewPartyScreen(
    editingParty: PartyEntity? = null,
    partyGroups: List<PartyGroupEntity> = emptyList(),
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onCreatePartyGroup: (String, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "Unavailable") },
    onUpdatePartyGroup: (PartyGroupEntity, String, (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(false, "Unavailable") },
    onDeletePartyGroup: (PartyGroupEntity, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "Unavailable") },
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onSavePartyExtended: ((
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        openingBalance: Double,
        openingBalanceType: String,
        type: String,
        note: String,
        gstin: String,
        creditLimit: Double,
        pan: String,
        email: String,
        whatsappPhone: String,
        contactPerson: String,
        state: String,
        stateCode: String,
        billingAddress: String,
        shippingAddress: String,
        creditPeriodDays: Int,
        partyRole: String
    ) -> Unit)? = null,
    onSaveParty: (
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        balance: Double,
        type: String,
        note: String,
        gstin: String,
        creditLimit: Double
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val partyPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "party_settings", firmSettings, "partySettings")
    }
    val partyGroupingEnabled = partyPrefs.optBoolean("partyGroupingEnabled", true)
    val consigneeShippingEnabled = partyPrefs.optBoolean("consigneeShippingEnabled", true)
    val gstinMandatory = firmSettings.partyGstinMandatory

    val isEditMode = editingParty != null
    var selectedTab by remember { mutableIntStateOf(0) }
    var showPartyGroupSetupDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val tabScrollState = rememberScrollState()
    val form = remember(editingParty?.id) { PartyFormState(editingParty) }

    val dynamicGroupOptions = remember(partyGroups, form.partyGroup) {
        val list = linkedSetOf<String>()
        list.add("General")
        partyGroups.forEach { g ->
            if (g.name.isNotBlank() && !g.isDeleted) list.add(g.name)
        }
        if (form.partyGroup.isNotBlank()) list.add(form.partyGroup)
        list.toList()
    }

    LaunchedEffect(selectedTab) {
        scrollState.scrollTo(0)
    }

    fun handleSave() {
        val cleanName = form.partyName.trim()
        if (cleanName.isEmpty()) {
            selectedTab = 0
            onShowFeedback("Please enter Party / Business Name")
            return
        }
        val rawPhone = form.primaryPhone.trim()
        if (rawPhone.isNotEmpty()) {
            val digits = rawPhone.filter(Char::isDigit)
            if (digits.length !in 7..15) {
                selectedTab = 0
                onShowFeedback("Enter a valid Phone Number (7–15 digits)")
                return
            }
        }
        val rawWhatsapp = (if (form.whatsappSameAsPhone) form.primaryPhone else form.whatsappPhone).trim()
        if (!form.whatsappSameAsPhone && rawWhatsapp.isNotEmpty()) {
            val waDigits = rawWhatsapp.filter(Char::isDigit)
            if (waDigits.length !in 7..15) {
                selectedTab = 0
                onShowFeedback("Enter a valid WhatsApp Number (7–15 digits)")
                return
            }
        }
        val cleanEmail = form.emailAddress.trim()
        if (cleanEmail.isNotEmpty() && !Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(cleanEmail)) {
            selectedTab = 0
            onShowFeedback("Enter a valid Email Address")
            return
        }
        val cleanGstin = form.gstinText.trim().uppercase(Locale.getDefault())
        if (gstinMandatory && cleanGstin.isEmpty()) {
            selectedTab = 2
            onShowFeedback("15-character Party GSTIN is mandatory by firm settings")
            return
        }
        if (cleanGstin.isNotEmpty() && !Regex("^\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$").matches(cleanGstin)) {
            selectedTab = 2
            onShowFeedback("Invalid GSTIN format (expected 15-char GSTIN e.g. 19AABCA1234F1Z5)")
            return
        }
        val cleanPan = form.panText.trim().uppercase(Locale.US)
        if (cleanPan.isNotEmpty() && !Regex("^[A-Z]{5}\\d{4}[A-Z]$").matches(cleanPan)) {
            selectedTab = 2
            onShowFeedback("Invalid PAN format (expected 10-char PAN e.g. AABCA1234F)")
            return
        }
        val parsedOpening = (form.openingAmountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val isPayableDir = form.balanceDirection.startsWith("To Pay") || form.partyGroup.equals("Suppliers", ignoreCase = true)
        val openingBalType = if (isPayableDir) "TO_PAY" else "TO_RECEIVE"
        val partyType = when {
            parsedOpening <= 0.009 -> PartyType.SETTLED
            isPayableDir -> PartyType.PAYABLE
            else -> PartyType.RECEIVABLE
        }
        val cleanPhone = rawPhone.let { raw ->
            if (raw.isEmpty()) "" else if (raw.startsWith("+")) raw else "+91 $raw"
        }
        val cleanWhatsapp = rawWhatsapp.let { raw ->
            if (raw.isEmpty()) "" else if (raw.startsWith("+")) raw else "+91 $raw"
        }
        val resolvedArea = form.destinationCity.trim()
            .ifBlank { form.zoneTag.trim() }
        val resolvedBilling = form.billingAddress.trim().ifBlank { resolvedArea }
        val resolvedShipping = if (form.sameAsBilling) resolvedBilling else form.shippingAddress.trim()
        val resolvedCreditLimit = (form.creditLimitText.toDoubleOrNull() ?: 50000.0).coerceAtLeast(0.0)
        val resolvedCreditDays = (form.creditPeriodText.toIntOrNull() ?: 30).coerceAtLeast(0)
        val resolvedStateCode = when {
            cleanGstin.length >= 2 && cleanGstin[0].isDigit() && cleanGstin[1].isDigit() -> cleanGstin.substring(0, 2)
            form.stateCode.length >= 2 && form.stateCode[0].isDigit() -> form.stateCode.take(2)
            else -> ""
        }
        val resolvedStateName = form.stateCode.substringAfter("-").trim().ifBlank { form.destinationState.trim() }
        val resolvedRole = if (isPayableDir) "SUPPLIER" else "CUSTOMER"
        val resolvedNote = buildString {
            if (form.creditHoldReason.isNotBlank()) {
                append(form.creditHoldReason.trim())
            } else if (cleanGstin.length == 15) {
                append("GSTIN Verified")
            } else if (resolvedCreditDays > 0) {
                append("${resolvedCreditDays}d Credit")
            }
        }
        if (onSavePartyExtended != null) {
            onSavePartyExtended(
                cleanName,
                resolvedArea,
                form.partyGroup,
                cleanPhone,
                parsedOpening,
                openingBalType,
                partyType,
                resolvedNote,
                cleanGstin,
                resolvedCreditLimit,
                cleanPan,
                cleanEmail,
                cleanWhatsapp,
                form.contactPerson.trim(),
                resolvedStateName,
                resolvedStateCode,
                resolvedBilling,
                resolvedShipping,
                resolvedCreditDays,
                resolvedRole
            )
        } else {
            onSaveParty(
                cleanName,
                resolvedArea,
                form.partyGroup,
                cleanPhone,
                parsedOpening,
                partyType,
                resolvedNote,
                cleanGstin,
                resolvedCreditLimit
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartyPageBg)
            .imePadding()
    ) {
        BuildXTopBar(
            title = if (isEditMode) "Edit Party" else "Add New Party",
            subtitle = "GSTIN, Contact, Credit & Ledger Details",
            onBack = onBack,
            backTestTag = "add_new_party_back_button",
            trailingContent = {
                BuildXTopBarPill(
                    text = "Save",
                    icon = Icons.Rounded.Check,
                    filled = true,
                    onClick = { handleSave() },
                    testTag = "add_new_party_top_save_btn"
                )
            }
        )

        Surface(
            color = Color.White,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mouseHorizontalDragScroll(tabScrollState)
                        .horizontalScroll(tabScrollState)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabTitles.forEachIndexed { index, title ->
                        val active = selectedTab == index
                        Surface(
                            onClick = { selectedTab = index },
                            shape = CircleShape,
                            color = if (active) ActionBlue else SurfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (active) ActionBlue else SlateBorder
                            ),
                            modifier = Modifier.testTag("add_party_tab_$index")
                        ) {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (active) Color.White else SlateMuted,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .testTag("add_new_party_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> PartyBasicInfoTab(
                        form = form,
                        groupOptions = dynamicGroupOptions,
                        partyGroupingEnabled = partyGroupingEnabled,
                        onOpenGroupSetup = { showPartyGroupSetupDialog = true },
                        onShowFeedback = onShowFeedback
                    )
                    1 -> PartyOpeningBalanceTab(form = form)
                    2 -> PartyGstTaxTab(
                        form = form,
                        gstinMandatory = gstinMandatory,
                        onShowFeedback = onShowFeedback
                    )
                    else -> PartyAddressTab(
                        form = form,
                        consigneeShippingEnabled = consigneeShippingEnabled
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        Surface(
            color = Color.White,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("add_new_party_cancel_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMuted
                            )
                        }
                    }

                    Button(
                        onClick = { handleSave() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ActionBlue,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("add_new_party_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEditMode) "Update Party" else "Save Party",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showPartyGroupSetupDialog) {
        PartyGroupSetupDialog(
            partyGroups = partyGroups,
            selectedGroupName = form.partyGroup,
            onDismiss = { showPartyGroupSetupDialog = false },
            onSelectGroup = { chosen ->
                form.partyGroup = chosen
                showPartyGroupSetupDialog = false
            },
            onCreateGroup = { newName, cb ->
                onCreatePartyGroup(newName) { ok, msg ->
                    if (ok) {
                        form.partyGroup = newName.trim().replace(Regex("\\s+"), " ")
                    }
                    cb(ok, msg)
                }
            },
            onUpdateGroup = { group, newName, cb ->
                val oldName = group.name
                onUpdatePartyGroup(group, newName) { ok, msg ->
                    if (ok && form.partyGroup.equals(oldName, ignoreCase = true)) {
                        form.partyGroup = newName.trim().replace(Regex("\\s+"), " ")
                    }
                    cb(ok, msg)
                }
            },
            onDeleteGroup = { group, cb ->
                val deletedName = group.name
                onDeletePartyGroup(group) { ok, msg ->
                    if (ok && form.partyGroup.equals(deletedName, ignoreCase = true)) {
                        form.partyGroup = "General"
                    }
                    cb(ok, msg)
                }
            }
        )
    }
}

@Composable
private fun PartyGroupSetupDialog(
    partyGroups: List<PartyGroupEntity>,
    selectedGroupName: String,
    onDismiss: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (String, (Boolean, String) -> Unit) -> Unit,
    onUpdateGroup: (PartyGroupEntity, String, (Boolean, String) -> Unit) -> Unit,
    onDeleteGroup: (PartyGroupEntity, (Boolean, String) -> Unit) -> Unit
) {
    var newGroupName by remember { mutableStateOf("") }
    var editingGroupId by remember { mutableStateOf<Long?>(null) }
    var editingGroupName by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Party Groups Setup",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
                Text(
                    text = "Create, rename, or remove party groups (synced with Windows Host)",
                    fontSize = 12.sp,
                    color = SlateMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = {
                            newGroupName = it
                            statusError = null
                        },
                        placeholder = { Text("New group name...", fontSize = 14.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("party_group_new_input")
                    )
                    Button(
                        onClick = {
                            val clean = newGroupName.trim()
                            if (clean.isEmpty()) {
                                statusError = "Enter a party group name."
                            } else {
                                onCreateGroup(clean) { ok, msg ->
                                    if (ok) {
                                        newGroupName = ""
                                        statusError = null
                                    } else {
                                        statusError = msg
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActionBlue, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("party_group_add_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                statusError?.takeIf { it.isNotBlank() }?.let { errText ->
                    Text(
                        text = errText,
                        fontSize = 12.sp,
                        color = Error,
                        fontWeight = FontWeight.Medium
                    )
                }

                HorizontalDivider(color = PartyDivider)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (partyGroups.isEmpty()) {
                        Text(
                            text = "No custom party groups yet. Add one above or sync from Windows Host.",
                            fontSize = 12.sp,
                            color = SlateMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        partyGroups.forEach { group ->
                            val isEditing = editingGroupId == group.id
                            val isSelected = selectedGroupName.equals(group.name, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) EmeraldBg else SurfaceContainer,
                                border = BorderStroke(1.dp, if (isSelected) EmeraldBorder else PartyDivider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isEditing) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = editingGroupName,
                                            onValueChange = {
                                                editingGroupName = it
                                                statusError = null
                                            },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val clean = editingGroupName.trim()
                                                if (clean.isEmpty()) {
                                                    statusError = "Group name cannot be empty."
                                                } else {
                                                    onUpdateGroup(group, clean) { ok, msg ->
                                                        if (ok) {
                                                            editingGroupId = null
                                                            editingGroupName = ""
                                                            statusError = null
                                                        } else {
                                                            statusError = msg
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Save", tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                editingGroupId = null
                                                editingGroupName = ""
                                                statusError = null
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = SlateMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectGroup(group.name) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = group.name,
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) EmeraldText else Primary
                                            )
                                            if (isSelected) {
                                                Text(
                                                    text = "Selected",
                                                    fontSize = 10.sp,
                                                    color = EmeraldAccent,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    editingGroupId = group.id
                                                    editingGroupName = group.name
                                                    statusError = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit group", tint = ActionBlue, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    onDeleteGroup(group) { ok, msg ->
                                                        statusError = if (ok) null else msg
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete group", tint = Error, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = ActionBlue)
            }
        }
    )
}

@Composable
private fun PartyBasicInfoTab(
    form: PartyFormState,
    groupOptions: List<String>,
    partyGroupingEnabled: Boolean = true,
    onOpenGroupSetup: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    PartyFormCard {
        SectionCardHeader(
            dotColor = ActionBlue,
            title = "PRIMARY BUSINESS IDENTITY",
            trailingBadge = {
                Text(
                    text = "* Required Fields",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Error
                )
            }
        )

        PartyTextField(
            label = "Party / Business Name",
            required = true,
            value = form.partyName,
            placeholder = "e.g. Apex Industrial Supplies",
            uppercase = true,
            testTag = "add_party_name_field",
            onValueChange = { form.partyName = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (partyGroupingEnabled) {
                PartyDropdownField(
                    label = "Party Group",
                    trailingActionText = "Setup",
                    onTrailingActionClick = onOpenGroupSetup,
                    selectedValue = form.partyGroup,
                    options = groupOptions,
                    onSelect = { form.partyGroup = it },
                    modifier = Modifier.weight(1f)
                )
            }
            PartyDropdownField(
                label = "Customer Tier",
                selectedValue = form.customerTier,
                options = CustomerTierOptions,
                onSelect = { form.customerTier = it },
                modifier = Modifier.weight(1f)
            )
        }

        PartyTextField(
            label = "Contact Person Name",
            value = form.contactPerson,
            placeholder = "e.g. Rajesh Prasanna",
            onValueChange = { form.contactPerson = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyPrefixField(
                label = "Primary Mobile",
                prefix = "+91",
                value = form.primaryPhone,
                placeholder = "98765 43210",
                keyboardType = KeyboardType.Phone,
                testTag = "add_party_phone_field",
                onValueChange = {
                    form.primaryPhone = it
                    if (form.whatsappSameAsPhone) form.whatsappPhone = it
                },
                modifier = Modifier.weight(1f)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WhatsApp",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateMuted
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                form.whatsappSameAsPhone = !form.whatsappSameAsPhone
                                if (form.whatsappSameAsPhone) form.whatsappPhone = form.primaryPhone
                            }
                    ) {
                        Checkbox(
                            checked = form.whatsappSameAsPhone,
                            onCheckedChange = { checked ->
                                form.whatsappSameAsPhone = checked
                                if (checked) form.whatsappPhone = form.primaryPhone
                            },
                            colors = CheckboxDefaults.colors(checkedColor = ActionBlue),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Same",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                    }
                }
                PartyPrefixFieldBox(
                    prefix = "+91",
                    value = if (form.whatsappSameAsPhone) form.primaryPhone else form.whatsappPhone,
                    placeholder = "98765 43210",
                    keyboardType = KeyboardType.Phone,
                    onValueChange = {
                        form.whatsappSameAsPhone = false
                        form.whatsappPhone = it
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyTextField(
                label = "Email Address",
                value = form.emailAddress,
                placeholder = "billing@party.com",
                keyboardType = KeyboardType.Email,
                onValueChange = { form.emailAddress = it },
                modifier = Modifier.weight(1f)
            )
            PartyDropdownField(
                label = "Assigned Sales User",
                selectedValue = form.assignedSalesUser,
                options = SalesUserOptions,
                onSelect = { form.assignedSalesUser = it },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(EmeraldBg)
                .border(1.dp, EmeraldBorder, RoundedCornerShape(10.dp))
                .padding(11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Operational Account Status",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldText
                )
                Text(
                    text = "Open for active invoicing and dispatch orders",
                    fontSize = 12.sp,
                    color = EmeraldText.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            CompactStatusDropdown(
                selectedValue = form.accountStatus,
                options = AccountStatusOptions,
                borderColor = EmeraldBorder,
                textColor = EmeraldText,
                onSelect = { form.accountStatus = it }
            )
        }
    }

    PartyFormCard {
        SectionCardHeader(
            dotColor = Primary,
            title = "PROFILING & INVOICE PARAMETERS",
            trailingBadge = {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Text(
                        text = "Custom Schema",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyTextField(
                label = "Zone / Territory Tag",
                value = form.zoneTag,
                placeholder = "e.g. North Zone",
                onValueChange = { form.zoneTag = it },
                modifier = Modifier.weight(1f)
            )
            PartyTextField(
                label = "Registration Date",
                value = form.registrationDate,
                placeholder = "YYYY-MM-DD",
                onValueChange = { form.registrationDate = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PartyOpeningBalanceTab(form: PartyFormState) {
    PartyFormCard {
        SectionCardHeader(
            dotColor = AmberDot,
            title = "OPENING BALANCE PARAMETERS"
        )

        PartyPrefixField(
            label = "Opening Amount (₹)",
            prefix = "₹",
            value = form.openingAmountText,
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            testTag = "add_party_opening_amount_field",
            onValueChange = { form.openingAmountText = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyDropdownField(
                label = "Balance Direction",
                selectedValue = form.balanceDirection,
                options = BalanceDirectionOptions,
                onSelect = { form.balanceDirection = it },
                modifier = Modifier.weight(1.25f)
            )
            PartyTextField(
                label = "As of Date",
                value = form.asOfDate,
                placeholder = "YYYY-MM-DD",
                onValueChange = { form.asOfDate = it },
                modifier = Modifier.weight(0.95f)
            )
        }
    }

    PartyFormCard {
        SectionCardHeader(
            dotColor = ActionBlue,
            title = "CREDIT TERMS & LIMITS",
            trailingBadge = {
                Text(
                    text = "Risk Control",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyPrefixField(
                label = "Credit Limit (₹)",
                prefix = "₹",
                value = form.creditLimitText,
                placeholder = "250000",
                keyboardType = KeyboardType.Number,
                onValueChange = { form.creditLimitText = it },
                modifier = Modifier.weight(1f)
            )
            PartyTextField(
                label = "Credit Period (Days)",
                value = form.creditPeriodText,
                placeholder = "30",
                keyboardType = KeyboardType.Number,
                onValueChange = { form.creditPeriodText = it },
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(RoseBg)
                .border(1.dp, RoseBorder, RoundedCornerShape(10.dp))
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "COUNTERPARTY CREDIT STATUS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = RoseText
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFFFFE4E6)
                ) {
                    Text(
                        text = "Alert Policy",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = RoseText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            PartyDropdownField(
                label = "",
                selectedValue = form.creditStatus,
                options = CreditStatusOptions,
                containerColor = Color.White,
                borderColor = RoseBorder,
                onSelect = { form.creditStatus = it }
            )

            PartyTextField(
                label = "",
                value = form.creditHoldReason,
                placeholder = "Reason for hold or special terms (optional)...",
                containerColor = Color.White,
                borderColor = RoseBorder,
                onValueChange = { form.creditHoldReason = it }
            )
        }
    }
}

@Composable
private fun PartyGstTaxTab(
    form: PartyFormState,
    gstinMandatory: Boolean = false,
    onShowFeedback: (String) -> Unit
) {
    PartyFormCard {
        SectionCardHeader(
            dotColor = ActionBlue,
            title = "GST TAX CLASSIFICATION",
            trailingBadge = {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = EmeraldBg,
                    border = BorderStroke(1.dp, EmeraldBorder)
                ) {
                    Text(
                        text = if (gstinMandatory) "GSTIN Required" else "Compliance Ready",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        )

        PartyDropdownField(
            label = "GST Registration Type",
            selectedValue = form.gstRegType,
            options = GstRegTypeOptions,
            onSelect = { form.gstRegType = it }
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (gstinMandatory) "GSTIN (15 Digits) *" else "GSTIN (15 Digits)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (gstinMandatory) Error else SlateMuted
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val clean = form.gstinText.trim().uppercase(Locale.getDefault())
                            val regex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")
                            if (regex.matches(clean)) {
                                form.panText = clean.substring(2, 12)
                                val codePrefix = clean.substring(0, 2)
                                StateCodeOptions.firstOrNull { it.startsWith(codePrefix) }?.let {
                                    form.stateCode = it
                                    form.placeOfSupply = it
                                }
                                onShowFeedback("Valid GSTIN format • PAN auto-filled")
                            } else {
                                onShowFeedback("Enter a valid 15-character GSTIN (e.g. 19AABCU9603R1ZM)")
                            }
                        }
                        .testTag("verify_gstin_btn")
                ) {
                    Text(
                        text = "Verify GSTIN",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            PartyTextField(
                label = "",
                value = form.gstinText,
                placeholder = "e.g. 19AABCU9603R1ZM",
                uppercase = true,
                monospace = true,
                testTag = "add_party_gstin_field",
                onValueChange = { form.gstinText = it.take(15).uppercase(Locale.getDefault()) }
            )
        }

        PartyTextField(
            label = "PAN Number (10 Digits)",
            value = form.panText,
            placeholder = "e.g. AABCU9603R",
            uppercase = true,
            monospace = true,
            onValueChange = { form.panText = it.take(10).uppercase(Locale.getDefault()) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyDropdownField(
                label = "State / Code",
                selectedValue = form.stateCode,
                options = StateCodeOptions,
                onSelect = { form.stateCode = it },
                modifier = Modifier.weight(1f)
            )
            PartyDropdownField(
                label = "Place of Supply",
                selectedValue = form.placeOfSupply,
                options = StateCodeOptions,
                onSelect = { form.placeOfSupply = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PartyAddressTab(
    form: PartyFormState,
    consigneeShippingEnabled: Boolean = true
) {
    PartyFormCard {
        SectionCardHeader(
            dotColor = ActionBlue,
            title = "LOGISTICS & POSTAL RECORDS",
            trailingBadge = {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFEFF6FF)
                ) {
                    Text(
                        text = "Primary",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        )

        PartyMultiLineField(
            label = "Billing Address",
            value = form.billingAddress,
            placeholder = "Street, shop no, building, locality, city, pincode...",
            onValueChange = {
                form.billingAddress = it
                if (form.sameAsBilling) form.shippingAddress = it
            }
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shipping / Godown Address",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlateMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            form.sameAsBilling = !form.sameAsBilling
                            if (form.sameAsBilling) form.shippingAddress = form.billingAddress
                        }
                ) {
                    Checkbox(
                        checked = form.sameAsBilling,
                        onCheckedChange = { checked ->
                            form.sameAsBilling = checked
                            if (checked) form.shippingAddress = form.billingAddress
                        },
                        colors = CheckboxDefaults.colors(checkedColor = ActionBlue),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Same as Billing",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            PartyMultiLineField(
                label = "",
                value = if (form.sameAsBilling) form.billingAddress else form.shippingAddress,
                placeholder = "Dispatch warehouse or destination site address...",
                onValueChange = {
                    form.sameAsBilling = false
                    form.shippingAddress = it
                }
            )
        }
    }

    if (consigneeShippingEnabled) PartyFormCard(borderColor = EmeraldBorder) {
        SectionCardHeader(
            dotColor = EmeraldAccent,
            title = "CONSIGNEE & DISPATCH DESTINATION",
            titleColor = EmeraldText,
            dividerColor = EmeraldBorder.copy(alpha = 0.6f),
            trailingBadge = {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = EmeraldBg
                ) {
                    Text(
                        text = "ACTIVE DISPATCH",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        )

        PartyTextField(
            label = "Consignee Party Name",
            value = form.consigneeName,
            placeholder = "Consignee Firm / Site Contact",
            containerColor = EmeraldBg.copy(alpha = 0.55f),
            borderColor = EmeraldBorder,
            onValueChange = { form.consigneeName = it }
        )

        PartyTextField(
            label = "Consignee GSTIN (If distinct)",
            value = form.consigneeGstin,
            placeholder = "e.g. 19AABCU9603R1ZM",
            uppercase = true,
            monospace = true,
            containerColor = EmeraldBg.copy(alpha = 0.55f),
            borderColor = EmeraldBorder,
            onValueChange = { form.consigneeGstin = it.take(15).uppercase(Locale.getDefault()) }
        )

        PartyTextField(
            label = "Dispatch Street / Plot Line",
            value = form.dispatchStreet,
            placeholder = "Plot No / Godown Street...",
            containerColor = EmeraldBg.copy(alpha = 0.55f),
            borderColor = EmeraldBorder,
            onValueChange = { form.dispatchStreet = it }
        )

        PartyTextField(
            label = "Destination City",
            value = form.destinationCity,
            placeholder = "City / Town",
            containerColor = EmeraldBg.copy(alpha = 0.55f),
            borderColor = EmeraldBorder,
            onValueChange = { form.destinationCity = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PartyTextField(
                label = "Destination State",
                value = form.destinationState,
                placeholder = "West Bengal",
                containerColor = EmeraldBg.copy(alpha = 0.55f),
                borderColor = EmeraldBorder,
                onValueChange = { form.destinationState = it },
                modifier = Modifier.weight(1f)
            )
            PartyTextField(
                label = "Destination Pincode",
                value = form.destinationPincode,
                placeholder = "e.g. 712311",
                keyboardType = KeyboardType.Number,
                containerColor = EmeraldBg.copy(alpha = 0.55f),
                borderColor = EmeraldBorder,
                onValueChange = { form.destinationPincode = it.take(6) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PartyFormCard(
    borderColor: Color = SlateBorder,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, borderColor, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun SectionCardHeader(
    dotColor: Color,
    title: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    dividerColor: Color = PartyDivider,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailingBadge?.invoke()
        }
        HorizontalDivider(color = dividerColor)
    }
}

@Composable
private fun PartyTextField(
    label: String,
    value: String,
    placeholder: String,
    required: Boolean = false,
    uppercase: Boolean = false,
    monospace: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    containerColor: Color = PartyFieldBg,
    borderColor: Color = SlateBorder,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (required) {
                    Text(
                        text = "*",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Error
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = SlateMuted.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val baseModifier = Modifier.fillMaxWidth()
                BasicTextField(
                    value = value,
                    onValueChange = { raw ->
                        onValueChange(if (uppercase) raw.uppercase(Locale.getDefault()) else raw)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = if (uppercase) KeyboardCapitalization.Characters else KeyboardCapitalization.Words,
                        keyboardType = keyboardType
                    ),
                    cursorBrush = SolidColor(Secondary),
                    textStyle = TextStyle(
                        fontFamily = if (monospace) FontFamily.Monospace else InterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (monospace || uppercase) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = if (testTag != null) baseModifier.testTag(testTag) else baseModifier
                )
            }
        }
    }
}

@Composable
private fun PartyMultiLineField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = SlateMuted
            )
        }
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = PartyFieldBg,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = SlateMuted.copy(alpha = 0.7f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    cursorBrush = SolidColor(Secondary),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PartyPrefixField(
    label: String,
    prefix: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = SlateMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        PartyPrefixFieldBox(
            prefix = prefix,
            value = value,
            placeholder = placeholder,
            keyboardType = keyboardType,
            testTag = testTag,
            onValueChange = onValueChange
        )
    }
}

@Composable
private fun PartyPrefixFieldBox(
    prefix: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    testTag: String? = null,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = PartyFieldBg,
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = prefix,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SlateMuted
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = SlateMuted.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val baseModifier = Modifier.fillMaxWidth()
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(Secondary),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = if (testTag != null) baseModifier.testTag(testTag) else baseModifier
                )
            }
        }
    }
}

@Composable
private fun PartyDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    trailingActionText: String? = null,
    onTrailingActionClick: (() -> Unit)? = null,
    containerColor: Color = PartyFieldBg,
    borderColor: Color = SlateBorder,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (trailingActionText != null && onTrailingActionClick != null) {
                    Text(
                        text = trailingActionText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ActionBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onTrailingActionClick)
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { expanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedValue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatusDropdown(
    selectedValue: String,
    options: List<String>,
    borderColor: Color,
    textColor: Color,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color.White,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = selectedValue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
