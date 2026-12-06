package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private const val PREF_KEY_PARTY = "party_settings"

private val PtyPageBg = Color(0xFFF8FAFC)
private val PtySlate900 = Color(0xFF0F172A)
private val PtySlate700 = Color(0xFF334155)
private val PtySlate500 = Color(0xFF64748B)
private val PtySlate400 = Color(0xFF94A3B8)
private val PtySlate200 = Color(0xFFE2E8F0)
private val PtySlate100 = Color(0xFFF1F5F9)
private val PtyBlue700 = Color(0xFF1D4ED8)
private val PtyBlue600 = Color(0xFF2563EB)
private val PtyBlue50 = Color(0xFFEFF6FF)
private val PtyBlue200 = Color(0xFFBFDBFE)
private val PtyEmerald700 = Color(0xFF047857)
private val PtyEmerald500 = Color(0xFF10B981)
private val PtyEmerald50 = Color(0xFFECFDF5)
private val PtyEmerald200 = Color(0xFFA7F3D0)
private val PtyAmber700 = Color(0xFFB45309)
private val PtyAmber600 = Color(0xFFD97706)
private val PtyAmber500 = Color(0xFFF59E0B)
private val PtyAmber50 = Color(0xFFFFFBEB)
private val PtyAmber200 = Color(0xFFFDE68A)
private val PtyIndigo700 = Color(0xFF4338CA)
private val PtyIndigo600 = Color(0xFF4F46E5)
private val PtyIndigo50 = Color(0xFFEEF2FF)
private val PtyIndigo200 = Color(0xFFC7D2FE)

@Immutable
private data class PartyCustomField(
    val id: String,
    val name: String,
    val fieldType: String,
    val enabled: Boolean,
    val printOnInvoice: Boolean,
    val mandatory: Boolean = false
)

private fun defaultPartyCustomFields(): List<PartyCustomField> = listOf(
    PartyCustomField("f1", "PAN / Reference Number", "TEXT", true, true, false),
    PartyCustomField("f2", "Zone / Territory Tag", "TAG", true, false, false),
    PartyCustomField("f3", "Payment Terms / Credit Window (Days)", "NUMBER", true, true, false),
    PartyCustomField("f4", "Licence / Reg Date", "DATE PICKER", false, false, false)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPartyScreen(
    companyName: String,
    gstin: String,
    totalPartiesCount: Int,
    initialLoyaltyEnabled: Boolean,
    initialLoyaltyAccrualPct: Double,
    initialLoyaltyPointValue: Double,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onOpenLoyaltyDashboard: () -> Unit,
    onSyncLoyaltyEngine: (enabled: Boolean, accrualPct: Double, pointValueInr: Double) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_PARTY, firmSettings, "partySettings")
    }

    // Section 1: Master Profiling & Operational Guardrails
    var partyGroupingEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("partyGroupingEnabled", true)) }
    var consigneeShippingEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("consigneeShippingEnabled", true)) }
    var rule46AutoInclude by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("rule46AutoInclude", true)) }
    var creditFreezeEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("creditFreezeEnabled", true)) }
    var paymentRemindersEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("paymentRemindersEnabled", true)) }
    var overdueRemindDays by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("overdueRemindDays", "15")) }
    var reminderTemplate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optString(
                "reminderTemplate",
                "Dear {Party_Name}, gentle reminder that ₹{Due_Amount} is overdue by {Overdue_Days} days with {Firm_Name}. Kindly clear at your earliest convenience."
            )
        )
    }

    // Section 2: Loyalty Points & Rewards Engine
    val initialEarnRupees = remember(firmSettings.firmKey, firmSettings.updatedAt, initialLoyaltyAccrualPct, initialLoyaltyPointValue) {
        if (initialLoyaltyAccrualPct > 0.0 && initialLoyaltyPointValue > 0.0) {
            ((100.0 * initialLoyaltyPointValue) / initialLoyaltyAccrualPct).roundToInt().coerceAtLeast(10).toString()
        } else "100"
    }
    var loyaltyEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("loyaltyEnabled", initialLoyaltyEnabled)) }
    var earnRupeesPerPoint by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("earnRupeesPerPoint", initialEarnRupees)) }
    var pointCashValue by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("pointCashValue", String.format("%.2f", initialLoyaltyPointValue.coerceAtLeast(0.1))))
    }
    var minBillThreshold by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("minBillThreshold", "500")) }
    var maxRedemptionCapPct by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("maxRedemptionCapPct", "25")) }
    var calcBasis by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("calcBasis", "Grand Total")) }
    var sampleInvoiceSpend by remember { mutableStateOf("5000") }

    // Section 3: Custom Master Schema
    var customSchemaEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("customSchemaEnabled", true)) }
    var customFields by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optJSONArray("customFields")?.let { arr ->
                List(arr.length()) { idx ->
                    val o = arr.optJSONObject(idx)
                    PartyCustomField(
                        id = o?.optString("id", "f${idx + 1}") ?: "f${idx + 1}",
                        name = o?.optString("name", "Custom Field ${idx + 1}") ?: "Custom Field ${idx + 1}",
                        fieldType = o?.optString("fieldType", "TEXT") ?: "TEXT",
                        enabled = o?.optBoolean("enabled", true) ?: true,
                        printOnInvoice = o?.optBoolean("printOnInvoice", false) ?: false,
                        mandatory = o?.optBoolean("mandatory", false) ?: false
                    )
                }
            }?.takeIf { it.isNotEmpty() } ?: defaultPartyCustomFields()
        )
    }

    var showTemplateDialog by remember { mutableStateOf(false) }
    var showAddFieldDialog by remember { mutableStateOf(false) }
    var newFieldName by remember { mutableStateOf("") }
    var newFieldType by remember { mutableStateOf("TEXT") }
    var newFieldPrint by remember { mutableStateOf(true) }
    var newFieldMandatory by remember { mutableStateOf(false) }

    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(2400)
            toastText = null
        }
    }

    fun showToast(msg: String) {
        toastText = msg
        onShowFeedback(msg)
    }

    // Live Loyalty Simulation
    val spendVal = sampleInvoiceSpend.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val earnStep = earnRupeesPerPoint.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
    val ptVal = pointCashValue.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 1.0
    val minBill = minBillThreshold.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 500.0
    val maxCapPct = maxRedemptionCapPct.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 25.0
    val simPointsEarned = if (spendVal >= minBill) floor(spendVal / earnStep).toInt() else 0
    val simMaxRedeemInr = (spendVal * maxCapPct / 100.0)
    val simMaxRedeemPts = floor(simMaxRedeemInr / ptVal).toInt()

    fun persistAll(feedback: String = "Party settings saved for $companyName") {
        val obj = JSONObject().apply {
            put("partyGroupingEnabled", partyGroupingEnabled)
            put("consigneeShippingEnabled", consigneeShippingEnabled)
            put("rule46AutoInclude", rule46AutoInclude)
            put("creditFreezeEnabled", creditFreezeEnabled)
            put("paymentRemindersEnabled", paymentRemindersEnabled)
            put("overdueRemindDays", overdueRemindDays)
            put("reminderTemplate", reminderTemplate)
            put("loyaltyEnabled", loyaltyEnabled)
            put("earnRupeesPerPoint", earnRupeesPerPoint)
            put("pointCashValue", pointCashValue)
            put("minBillThreshold", minBillThreshold)
            put("maxRedemptionCapPct", maxRedemptionCapPct)
            put("calcBasis", calcBasis)
            put("customSchemaEnabled", customSchemaEnabled)
            put("customFields", JSONArray().apply {
                customFields.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("name", f.name)
                        put("fieldType", f.fieldType)
                        put("enabled", f.enabled)
                        put("printOnInvoice", f.printOnInvoice)
                        put("mandatory", f.mandatory)
                    })
                }
            })
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_PARTY, obj, firmSettings.firmKey)
        val computedAccrualPct = ((100.0 / earnStep) * ptVal).coerceIn(0.1, 100.0)
        onSyncLoyaltyEngine(loyaltyEnabled, computedAccrualPct, ptVal)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "partySettings",
                    obj
                ),
                updatedAt = System.currentTimeMillis()
            )
        )
        hasUnsavedChanges = false
        showToast(feedback)
    }

    val activeCustomCount = customFields.count { it.enabled }

    Box(modifier = Modifier.fillMaxSize().background(PtyPageBg)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_party_screen"),
            containerColor = PtyPageBg,
            topBar = {
                Surface(color = Color.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PtySlate100,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable { onBack() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = PtySlate700,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Party Settings",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = PtySlate900
                                    )
                                    PtyPillBadge("MASTER", PtyBlue50, PtyBlue700, PtyBlue200)
                                }
                                Text(
                                    text = "Customer & Vendor governance & custom schema",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = PtySlate500,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PtyEmerald50,
                                border = BorderStroke(1.dp, PtyEmerald200)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(PtyEmerald500)
                                    )
                                    Text(
                                        text = companyName.take(12),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = PtyEmerald700
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = PtySlate200)
                        // Quick Stats Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PtySlate100.copy(alpha = 0.65f))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = PtyBlue600,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Total Party Directory:",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = PtySlate500
                                )
                                Text(
                                    text = "$totalPartiesCount Counterparties",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = PtySlate900
                                )
                            }
                            PtyPillBadge("$activeCustomCount Schema Active", PtyBlue50, PtyBlue700, PtyBlue200)
                        }
                        HorizontalDivider(color = PtySlate200)
                    }
                }
            },
            bottomBar = {
                Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        HorizontalDivider(color = PtySlate200)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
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
                                        .background(if (hasUnsavedChanges) PtyAmber500 else PtyEmerald500)
                                )
                                Text(
                                    text = if (hasUnsavedChanges) "Unsaved changes" else "All changes saved",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = PtySlate900
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PtySlate200),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Cancel", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = PtySlate700)
                                }
                                Button(
                                    onClick = { persistAll() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PtyBlue700),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Save Changes", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // SECTION 1: MASTER PROFILING & OPERATIONAL GUARDRAILS
                item {
                    PtySectionCard(
                        number = "1",
                        numberBg = PtyBlue700,
                        title = "MASTER PROFILING & OPERATIONAL GUARDRAILS",
                        pillText = "Active",
                        pillBg = PtyEmerald50,
                        pillFg = PtyEmerald700,
                        pillBorder = PtyEmerald200
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Card 1: Party Grouping
                            PtyGuardrailCard(
                                checked = partyGroupingEnabled,
                                onCheckedChange = { partyGroupingEnabled = it; hasUnsavedChanges = true },
                                title = "Party Grouping & Classification Hierarchy",
                                subtitle = "Organize debtors & creditors under custom trade groups for aging & ledger rollups."
                            )

                            // Card 2: Consignee Shipping + Rule 46
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PtySlate100.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, PtySlate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.clickable {
                                            consigneeShippingEnabled = !consigneeShippingEnabled
                                            hasUnsavedChanges = true
                                        }
                                    ) {
                                        Checkbox(
                                            checked = consigneeShippingEnabled,
                                            onCheckedChange = { consigneeShippingEnabled = it; hasUnsavedChanges = true },
                                            colors = CheckboxDefaults.colors(checkedColor = PtyBlue700),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                "Consignee Shipping Address Dispatch Management",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = PtySlate900
                                            )
                                            Text(
                                                "Maintain separate Bill-To and Ship-To addresses for interstate GST dispatches.",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.sp,
                                                color = PtySlate500
                                            )
                                        }
                                    }
                                    if (consigneeShippingEnabled) {
                                        Spacer(Modifier.height(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, PtyBlue200)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        rule46AutoInclude = !rule46AutoInclude
                                                        hasUnsavedChanges = true
                                                    }
                                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Checkbox(
                                                        checked = rule46AutoInclude,
                                                        onCheckedChange = { rule46AutoInclude = it; hasUnsavedChanges = true },
                                                        colors = CheckboxDefaults.colors(checkedColor = PtyBlue700),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(7.dp))
                                                    Text(
                                                        "Auto-include Shipping Details in Tax Invoice Header",
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = 12.sp,
                                                        color = PtySlate900
                                                    )
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                PtyPillBadge("Rule 46", PtyBlue50, PtyBlue700, PtyBlue200)
                                            }
                                        }
                                    }
                                }
                            }

                            // Card 3: Credit Status & Freeze Controls
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PtyAmber50.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, PtyAmber200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    creditFreezeEnabled = !creditFreezeEnabled
                                                    hasUnsavedChanges = true
                                                }
                                        ) {
                                            Checkbox(
                                                checked = creditFreezeEnabled,
                                                onCheckedChange = { creditFreezeEnabled = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = PtyAmber600),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "Counterparty Credit Status & Freeze Controls",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = PtySlate900
                                            )
                                        }
                                        PtyPillBadge(
                                            if (creditFreezeEnabled) "Enforced" else "Off",
                                            PtyAmber50,
                                            PtyAmber700,
                                            PtyAmber200
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, PtyAmber200),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text("Hard Stop on Limit", fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
                                                Text(
                                                    if (creditFreezeEnabled) "Enabled" else "Bypassed",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = PtyAmber700
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, PtyAmber200),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text("Grace Period", fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
                                                Text(
                                                    "7 Days Past Due",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = PtySlate900
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Card 4: Payment Reminders
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PtySlate100.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, PtySlate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            paymentRemindersEnabled = !paymentRemindersEnabled
                                            hasUnsavedChanges = true
                                        }
                                    ) {
                                        Checkbox(
                                            checked = paymentRemindersEnabled,
                                            onCheckedChange = { paymentRemindersEnabled = it; hasUnsavedChanges = true },
                                            colors = CheckboxDefaults.colors(checkedColor = PtyBlue700),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Payment Reminders & Aging Notification Triggers",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = PtySlate900
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                "Remind when overdue past:",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                color = PtySlate700
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(46.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White)
                                                    .border(1.dp, PtySlate200, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 7.dp, vertical = 5.dp)
                                            ) {
                                                BasicTextField(
                                                    value = overdueRemindDays,
                                                    onValueChange = {
                                                        overdueRemindDays = it.filter { c -> c.isDigit() }.take(3)
                                                        hasUnsavedChanges = true
                                                    },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    textStyle = TextStyle(
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = PtySlate900
                                                    ),
                                                    cursorBrush = SolidColor(PtyBlue700)
                                                )
                                            }
                                            Text("Days", fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate700)
                                        }
                                        OutlinedButton(
                                            onClick = { showTemplateDialog = true },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, PtyBlue200),
                                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = PtyBlue700, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit Template", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = PtyBlue700)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 2: LOYALTY POINTS & REWARDS ENGINE
                item {
                    PtySectionCard(
                        number = "2",
                        numberBg = PtyAmber600,
                        title = "LOYALTY POINTS & REWARDS ENGINE",
                        pillText = "Retention",
                        pillBg = PtyAmber50,
                        pillFg = PtyAmber700,
                        pillBorder = PtyAmber200,
                        trailingToggle = {
                            Switch(
                                checked = loyaltyEnabled,
                                onCheckedChange = { loyaltyEnabled = it; hasUnsavedChanges = true },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PtyAmber600)
                            )
                        }
                    ) {
                        Column(modifier = Modifier.alpha(if (loyaltyEnabled) 1f else 0.5f)) {
                            // 2x2 config grid
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PtyMetricInput(
                                    label = "Earning Rate",
                                    helper = "1 Point per ₹",
                                    value = earnRupeesPerPoint,
                                    onValueChange = { earnRupeesPerPoint = it.filter { c -> c.isDigit() || c == '.' }; hasUnsavedChanges = true },
                                    modifier = Modifier.weight(1f)
                                )
                                PtyMetricInput(
                                    label = "Point Cash Value",
                                    helper = "1 Point = ₹",
                                    value = pointCashValue,
                                    onValueChange = { pointCashValue = it.filter { c -> c.isDigit() || c == '.' }; hasUnsavedChanges = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PtyMetricInput(
                                    label = "Min. Bill Threshold",
                                    helper = "₹ Minimum",
                                    value = minBillThreshold,
                                    onValueChange = { minBillThreshold = it.filter { c -> c.isDigit() }; hasUnsavedChanges = true },
                                    modifier = Modifier.weight(1f)
                                )
                                PtyMetricInput(
                                    label = "Max Redemption Cap",
                                    helper = "% of Bill",
                                    value = maxRedemptionCapPct,
                                    onValueChange = { maxRedemptionCapPct = it.filter { c -> c.isDigit() }.take(3); hasUnsavedChanges = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Calculation Basis", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PtySlate700)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Grand Total" to "Incl. GST & Round-Off", "Taxable Subtotal" to "Pre-Tax Value Only").forEach { (title, sub) ->
                                    val selected = calcBasis == title
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PtyAmber50 else Color.White,
                                        border = BorderStroke(1.5.dp, if (selected) PtyAmber600 else PtySlate200),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(enabled = loyaltyEnabled) {
                                                calcBasis = title
                                                hasUnsavedChanges = true
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                title,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = if (selected) PtyAmber700 else PtySlate900
                                            )
                                            Text(sub, fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
                                        }
                                    }
                                }
                            }

                            // Reward Simulation Matrix
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PtySlate100,
                                border = BorderStroke(1.dp, PtySlate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Reward Simulation Matrix",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = PtySlate900
                                        )
                                        PtyPillBadge("Live Model", PtyEmerald50, PtyEmerald700, PtyEmerald200)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Sample Invoice Spend:", fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate700)
                                        Box(
                                            modifier = Modifier
                                                .width(90.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White)
                                                .border(1.dp, PtySlate200, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("₹", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PtySlate500)
                                                Spacer(Modifier.width(4.dp))
                                                BasicTextField(
                                                    value = sampleInvoiceSpend,
                                                    onValueChange = { sampleInvoiceSpend = it.filter { c -> c.isDigit() }.take(7) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    textStyle = TextStyle(
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = PtySlate900
                                                    ),
                                                    cursorBrush = SolidColor(PtyAmber600)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(shape = RoundedCornerShape(9.dp), color = Color.White, modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.padding(9.dp)) {
                                                Text("Points Earned", fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
                                                Text(
                                                    "$simPointsEarned pts (₹${String.format("%.2f", simPointsEarned * ptVal)})",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = PtyEmerald700
                                                )
                                            }
                                        }
                                        Surface(shape = RoundedCornerShape(9.dp), color = Color.White, modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.padding(9.dp)) {
                                                Text("Max Redeem Allowed", fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
                                                Text(
                                                    "₹${String.format("%.0f", simMaxRedeemInr)} ($simMaxRedeemPts pts)",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = PtyBlue700
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Gradient Open Loyalty Dashboard Button
                            Spacer(Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Brush.horizontalGradient(listOf(PtyBlue700, PtyIndigo700)))
                                    .clickable { onOpenLoyaltyDashboard() }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Text(
                                            "Open Loyalty Points Dashboard & Ledger",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color.White
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // SECTION 3: CUSTOM MASTER SCHEMA & INVOICE PRINTING FIELDS
                item {
                    PtySectionCard(
                        number = "3",
                        numberBg = PtyIndigo600,
                        title = "CUSTOM MASTER SCHEMA & INVOICE PRINTING FIELDS",
                        pillText = if (customSchemaEnabled) "Active" else "Off",
                        pillBg = if (customSchemaEnabled) PtyIndigo50 else PtySlate100,
                        pillFg = if (customSchemaEnabled) PtyIndigo700 else PtySlate500,
                        pillBorder = if (customSchemaEnabled) PtyIndigo200 else PtySlate200,
                        trailingToggle = {
                            Switch(
                                checked = customSchemaEnabled,
                                onCheckedChange = { customSchemaEnabled = it; hasUnsavedChanges = true },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PtyIndigo600)
                            )
                        }
                    ) {
                        Column(modifier = Modifier.alpha(if (customSchemaEnabled) 1f else 0.5f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Configured Fields: ${customFields.size} Defined",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = PtySlate700
                                )
                                OutlinedButton(
                                    onClick = { showAddFieldDialog = true },
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PtyIndigo200),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = PtyIndigo700, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Custom Field", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PtyIndigo700)
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                customFields.forEachIndexed { idx, field ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (field.enabled) Color.White else PtySlate100.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, if (field.enabled) PtyIndigo200 else PtySlate200),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(11.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = field.enabled,
                                                        onCheckedChange = { c ->
                                                            customFields = customFields.map {
                                                                if (it.id == field.id) it.copy(enabled = c) else it
                                                            }
                                                            hasUnsavedChanges = true
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = PtyIndigo600),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        "#${(idx + 1).toString().padStart(2, '0')}",
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = PtySlate500
                                                    )
                                                    PtyPillBadge(field.fieldType, PtyIndigo50, PtyIndigo700, PtyIndigo200)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        customFields = customFields.filterNot { it.id == field.id }
                                                        hasUnsavedChanges = true
                                                    },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = PtySlate400, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(PtySlate100.copy(alpha = 0.5f))
                                                    .border(1.dp, PtySlate200, RoundedCornerShape(9.dp))
                                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                            ) {
                                                BasicTextField(
                                                    value = field.name,
                                                    onValueChange = { txt ->
                                                        customFields = customFields.map {
                                                            if (it.id == field.id) it.copy(name = txt) else it
                                                        }
                                                        hasUnsavedChanges = true
                                                    },
                                                    singleLine = true,
                                                    textStyle = TextStyle(
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                        color = PtySlate900
                                                    ),
                                                    cursorBrush = SolidColor(PtyIndigo600),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            Spacer(Modifier.height(7.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.clickable {
                                                    customFields = customFields.map {
                                                        if (it.id == field.id) it.copy(printOnInvoice = !it.printOnInvoice) else it
                                                    }
                                                    hasUnsavedChanges = true
                                                }
                                            ) {
                                                Checkbox(
                                                    checked = field.printOnInvoice,
                                                    onCheckedChange = { p ->
                                                        customFields = customFields.map {
                                                            if (it.id == field.id) it.copy(printOnInvoice = p) else it
                                                        }
                                                        hasUnsavedChanges = true
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = PtyBlue700),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "Print on Tax Invoice",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 12.sp,
                                                    color = PtySlate700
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

        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(shape = RoundedCornerShape(999.dp), color = PtySlate900, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PtyEmerald500, modifier = Modifier.size(15.dp))
                    Text(toastText.orEmpty(), fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }

    // Reminder Template Modal
    if (showTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            containerColor = Color.White,
            title = {
                Text("Payment Reminder Template", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PtySlate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("{Party_Name}", "{Due_Amount}", "{Overdue_Days}", "{Firm_Name}").forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PtyBlue50,
                                border = BorderStroke(1.dp, PtyBlue200),
                                modifier = Modifier.clickable {
                                    reminderTemplate = "$reminderTemplate $tag"
                                    hasUnsavedChanges = true
                                }
                            ) {
                                Text(
                                    "+$tag",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = PtyBlue700,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PtySlate100)
                            .border(1.dp, PtySlate200, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        BasicTextField(
                            value = reminderTemplate,
                            onValueChange = { reminderTemplate = it; hasUnsavedChanges = true },
                            textStyle = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate900),
                            cursorBrush = SolidColor(PtyBlue700),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showTemplateDialog = false; showToast("Reminder template updated") },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PtyBlue700)
                ) {
                    Text("Save Template", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        )
    }

    // Add Custom Field Modal
    if (showAddFieldDialog) {
        var typeExpanded by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddFieldDialog = false },
            containerColor = Color.White,
            title = {
                Text("Add Custom Party Field", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PtySlate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White)
                            .border(1.dp, PtySlate200, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        if (newFieldName.isEmpty()) {
                            Text("Field Label (e.g. Drug Licence No.)", fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate400)
                        }
                        BasicTextField(
                            value = newFieldName,
                            onValueChange = { newFieldName = it },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = PtySlate900),
                            cursorBrush = SolidColor(PtyIndigo600),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(PtySlate100)
                                .border(1.dp, PtySlate200, RoundedCornerShape(9.dp))
                                .clickable { typeExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Type: $newFieldType", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = PtySlate900)
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = PtySlate500, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            listOf("TEXT", "TAG", "NUMBER", "DATE PICKER").forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                    onClick = { typeExpanded = false; newFieldType = t }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { newFieldPrint = !newFieldPrint }) {
                        Checkbox(checked = newFieldPrint, onCheckedChange = { newFieldPrint = it }, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Print on Tax Invoice", fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate900)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { newFieldMandatory = !newFieldMandatory }) {
                        Checkbox(checked = newFieldMandatory, onCheckedChange = { newFieldMandatory = it }, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Mandatory on Party Creation", fontFamily = InterFontFamily, fontSize = 12.sp, color = PtySlate900)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFieldDialog = false }) {
                    Text("Cancel", fontFamily = InterFontFamily, color = PtySlate500)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newFieldName.trim()
                        if (trimmed.isNotEmpty()) {
                            customFields = customFields + PartyCustomField(
                                id = "f_${System.currentTimeMillis()}",
                                name = trimmed,
                                fieldType = newFieldType,
                                enabled = true,
                                printOnInvoice = newFieldPrint,
                                mandatory = newFieldMandatory
                            )
                            newFieldName = ""
                            showAddFieldDialog = false
                            hasUnsavedChanges = true
                        }
                    },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PtyIndigo600)
                ) {
                    Text("Add Field", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        )
    }
}

@Composable
private fun PtySectionCard(
    number: String,
    numberBg: Color,
    title: String,
    pillText: String,
    pillBg: Color,
    pillFg: Color,
    pillBorder: Color,
    trailingToggle: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, PtySlate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(numberBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(number, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                    Text(
                        text = title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = PtySlate900,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PtyPillBadge(pillText, pillBg, pillFg, pillBorder)
                    trailingToggle?.invoke()
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PtyPillBadge(text: String, bg: Color, fg: Color, border: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg, border = BorderStroke(1.dp, border)) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PtyGuardrailCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PtySlate100.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, PtySlate200),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(modifier = Modifier.padding(11.dp), verticalAlignment = Alignment.Top) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = PtyBlue700),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PtySlate900)
                Text(subtitle, fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
            }
        }
    }
}

@Composable
private fun PtyMetricInput(
    label: String,
    helper: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = PtySlate100.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, PtySlate200),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Text(label, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = PtySlate900)
            Text(helper, fontFamily = InterFontFamily, fontSize = 10.sp, color = PtySlate500)
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(1.dp, PtySlate200, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = PtySlate900
                    ),
                    cursorBrush = SolidColor(PtyAmber600),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
