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
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.ceil

private const val PREF_KEY_TXN_MESSAGES = "transaction_messages_settings"

private val MsgPageBg = Color(0xFFF8FAFC)
private val MsgSlate900 = Color(0xFF0F172A)
private val MsgSlate700 = Color(0xFF334155)
private val MsgSlate500 = Color(0xFF64748B)
private val MsgSlate400 = Color(0xFF94A3B8)
private val MsgSlate200 = Color(0xFFE2E8F0)
private val MsgSlate100 = Color(0xFFF1F5F9)
private val MsgEmerald700 = Color(0xFF047857)
private val MsgEmerald600 = Color(0xFF059669)
private val MsgEmerald500 = Color(0xFF10B981)
private val MsgEmerald50 = Color(0xFFECFDF5)
private val MsgEmerald200 = Color(0xFFA7F3D0)
private val MsgAmber500 = Color(0xFFF59E0B)
private val MsgRose700 = Color(0xFFBE123C)
private val MsgRose50 = Color(0xFFFFF1F2)
private val MsgRose200 = Color(0xFFFECDD3)
private val MsgSky700 = Color(0xFF0369A1)
private val MsgSky50 = Color(0xFFF0F9FF)
private val MsgSky200 = Color(0xFFBAE6FD)
private val MsgBlue700 = Color(0xFF1D4ED8)
private val MsgBlue50 = Color(0xFFEFF6FF)
private val MsgBlue200 = Color(0xFFBFDBFE)

private val TXN_EVENT_TRIGGERS = listOf(
    "sale_invoice" to "Sales Invoices",
    "purchase_bill" to "Purchase Vouchers",
    "sale_return" to "Sales Return (CN)",
    "purchase_return" to "Purchase Return (DN)",
    "payment_in" to "Payment In (Receipt)",
    "payment_out" to "Payment Out",
    "sale_order" to "Sale Orders (SO)",
    "purchase_order" to "Purchase Orders",
    "estimate_quote" to "Quotations / Est.",
    "proforma" to "Proforma Invoices",
    "delivery_challan" to "Delivery Challans",
    "cancelled_voucher" to "Cancelled Vouchers"
)

private val TXN_SCHEMAS = listOf(
    "Tax Invoice #BX-TX-901",
    "Purchase Transaction #BX-PR-402",
    "Payment In #BX-RC-308",
    "Payment Out #BX-PO-119",
    "Credit Note #BX-CN-604"
)

private val TXN_DYNAMIC_TAGS = listOf(
    "{PartyName}",
    "{InvoiceNo}",
    "{InvoiceDate}",
    "{GrandTotal}",
    "{BalanceDue}",
    "{FirmName}",
    "{DueDate}",
    "{InvoiceLink}",
    "{UPIPayLink}"
)

private fun defaultMsgTemplateForSchema(schema: String): String = when {
    schema.contains("BX-PR-402") ->
        "Purchase Voucher {InvoiceNo} dated {InvoiceDate} for {GrandTotal} has been recorded with {PartyName} in {FirmName}. Ledger Balance: {BalanceDue}."
    schema.contains("BX-RC-308") ->
        "Dear {PartyName}, thank you! Payment receipt {InvoiceNo} dated {InvoiceDate} for {GrandTotal} has been credited by {FirmName}. Remaining Balance: {BalanceDue}."
    schema.contains("BX-PO-119") ->
        "Payment Advice: {FirmName} has released {GrandTotal} against {InvoiceNo} dated {InvoiceDate} to {PartyName}. Updated Payable: {BalanceDue}."
    schema.contains("BX-CN-604") ->
        "Credit Note {InvoiceNo} dated {InvoiceDate} for {GrandTotal} has been issued to {PartyName} by {FirmName}. Adjusted Balance: {BalanceDue}."
    else ->
        "Dear {PartyName}, your Tax Invoice {InvoiceNo} dated {InvoiceDate} for {GrandTotal} has been generated by {FirmName}. Current Ledger Outstanding: {BalanceDue}."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTransactionMessagesScreen(
    companyName: String,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(
            context = context,
            key = PREF_KEY_TXN_MESSAGES,
            firmSettings = firmSettings,
            extraSubKey = "txnMessages",
            legacyAltKey = "txn_messages_settings"
        )
    }

    // Section 1: Automated Event Triggers (12)
    var enabledTriggers by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            TXN_EVENT_TRIGGERS.associate { (id, _) ->
                val defaultOn = id in setOf(
                    "sale_invoice", "purchase_bill", "sale_return",
                    "payment_in", "payment_out", "estimate_quote",
                    "proforma", "cancelled_voucher"
                )
                id to saved.optBoolean("trg_$id", defaultOn)
            }
        )
    }

    // Section 2: Transmission Channels
    var primaryChannel by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("primaryChannel", "WhatsApp Meta Cloud API"))
    }

    // Section 3: Delivery Rules & Governance
    var dispatchToParty by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("autoSendOnSave", true)) }
    var dispatchAuditCopy by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("sendCopyToOwner", true)) }
    var continuousStatusAlerts by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("silentNightMode", true)) }
    var federatedAutoSync by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("auditLogDispatch", true)) }
    var supervisorPhone by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("supervisorPhone", "9830044120")) }
    var supervisorVerified by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("supervisorVerified", false)) }

    // Section 4: Dynamic Payload Inclusions
    var includeItemSummary by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("includeItemSummary", true)) }
    var includeSignedPdf by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("includeSignedPdf", true)) }
    var includeUpiQr by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("includeUpiQr", true)) }
    var includeClosingBalance by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("includeClosingBalance", true)) }

    // Section 5: Template Schema & Drafting
    var selectedSchema by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("selectedSchema", TXN_SCHEMAS.first())) }
    var templateBody by remember(selectedSchema, firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("tpl_$selectedSchema", defaultMsgTemplateForSchema(selectedSchema)))
    }
    var sampleVariant by remember { mutableIntStateOf(0) }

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

    fun persistAll(feedback: String = "Transaction message rules saved for $companyName") {
        val obj = JSONObject().apply {
            enabledTriggers.forEach { (id, on) -> put("trg_$id", on) }
            put("primaryChannel", primaryChannel)
            put("autoSendOnSave", dispatchToParty)
            put("sendCopyToOwner", dispatchAuditCopy)
            put("silentNightMode", continuousStatusAlerts)
            put("auditLogDispatch", federatedAutoSync)
            put("supervisorPhone", supervisorPhone)
            put("supervisorVerified", supervisorVerified)
            put("includeItemSummary", includeItemSummary)
            put("includeSignedPdf", includeSignedPdf)
            put("includeUpiQr", includeUpiQr)
            put("includeClosingBalance", includeClosingBalance)
            put("selectedSchema", selectedSchema)
            put("tpl_$selectedSchema", templateBody)
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_TXN_MESSAGES, obj, firmSettings.firmKey)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "txnMessages",
                    obj
                ),
                updatedAt = System.currentTimeMillis()
            )
        )
        hasUnsavedChanges = false
        showToast(feedback)
    }

    val activeTriggerCount = enabledTriggers.values.count { it }
    val schemaIdCode = selectedSchema.substringAfter("#", "BX-TX-901")
    val smsParts = ceil(templateBody.length.coerceAtLeast(1) / 160.0).toInt()

    val sampleParty = if (sampleVariant % 2 == 0) "DEV AGENCY (PLUM)" else "APEX HARDWARE TRADERS"
    val sampleInvNo = if (sampleVariant % 2 == 0) "INV-2026-0148" else "INV-2026-0149"
    val sampleAmount = if (sampleVariant % 2 == 0) "₹12,321.69" else "₹8,450.00"
    val renderedPreview = remember(
        templateBody, companyName, sampleVariant, includeItemSummary, includeClosingBalance
    ) {
        val base = templateBody
            .replace("{PartyName}", sampleParty)
            .replace("{InvoiceNo}", sampleInvNo)
            .replace("{InvoiceDate}", "04 Dec 2026")
            .replace("{GrandTotal}", sampleAmount)
            .replace("{BalanceDue}", sampleAmount)
            .replace("{FirmName}", companyName)
            .replace("{DueDate}", "19 Dec 2026")
            .replace("{InvoiceLink}", "https://bxg.in/inv/$sampleInvNo")
            .replace("{UPIPayLink}", "upi://pay?pa=firm@okicici&am=12321.69")
        buildString {
            append(base)
            if (includeItemSummary) {
                append("\n\nItems: 2x Industrial Valve • 4x Brass Coupler")
            }
            if (includeClosingBalance) {
                append("\nLedger Closing Dr: $sampleAmount")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MsgPageBg)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_transaction_messages_screen"),
            containerColor = MsgPageBg,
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
                                color = MsgSlate100,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable { onBack() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MsgSlate700,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Transaction Messages",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MsgSlate900
                                )
                                Text(
                                    text = "WhatsApp & SMS dispatches & rules",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = MsgSlate500
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MsgEmerald50,
                                border = BorderStroke(1.dp, MsgEmerald200)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MsgEmerald500))
                                    Text(
                                        text = companyName.take(12),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = MsgEmerald700
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MsgSlate200)
                    }
                }
            },
            bottomBar = {
                Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        HorizontalDivider(color = MsgSlate200)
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
                                        .background(if (hasUnsavedChanges) MsgAmber500 else MsgEmerald500)
                                )
                                Column {
                                    Text(
                                        text = if (hasUnsavedChanges) "Unsaved changes" else "All changes saved",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = MsgSlate900
                                    )
                                    Text(
                                        text = "Auto-sync with cloud ledger",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = MsgSlate500
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MsgSlate200),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Cancel", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MsgSlate700)
                                }
                                Button(
                                    onClick = { persistAll() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MsgSlate900),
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
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                // SECTION 1: AUTOMATED EVENT TRIGGERS (12)
                item {
                    MsgCard(
                        title = "AUTOMATED EVENT TRIGGERS",
                        trailingBadge = {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MsgSlate100,
                                border = BorderStroke(1.dp, MsgSlate200)
                            ) {
                                Text(
                                    text = "$activeTriggerCount/12 Active",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = MsgSlate900,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            TXN_EVENT_TRIGGERS.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    pair.forEach { (id, label) ->
                                        val checked = enabledTriggers[id] == true
                                        val isCancelled = id == "cancelled_voucher"
                                        val bg = when {
                                            isCancelled -> MsgRose50
                                            checked -> MsgSlate100
                                            else -> Color.White
                                        }
                                        val border = when {
                                            isCancelled -> MsgRose200
                                            checked -> MsgSlate900
                                            else -> MsgSlate200
                                        }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bg)
                                                .border(1.dp, border, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    enabledTriggers = enabledTriggers.toMutableMap().apply {
                                                        put(id, !checked)
                                                    }
                                                    hasUnsavedChanges = true
                                                }
                                                .padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { c ->
                                                    enabledTriggers = enabledTriggers.toMutableMap().apply { put(id, c) }
                                                    hasUnsavedChanges = true
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = if (isCancelled) MsgRose700 else MsgSlate900
                                                ),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = label,
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp,
                                                color = if (isCancelled) MsgRose700 else MsgSlate900,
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

                // SECTION 2: TRANSMISSION CHANNELS
                item {
                    MsgCard(
                        title = "TRANSMISSION CHANNELS",
                        trailingBadge = {
                            MsgPillBadge("High Delivery", MsgEmerald50, MsgEmerald700, MsgEmerald200)
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isWa = primaryChannel.contains("WhatsApp", ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isWa) MsgEmerald50 else Color.White,
                                border = BorderStroke(if (isWa) 1.5.dp else 1.dp, if (isWa) MsgEmerald500 else MsgSlate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { primaryChannel = "WhatsApp Meta Cloud API"; hasUnsavedChanges = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(MsgEmerald600),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text("WhatsApp Meta Cloud API", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate900)
                                                MsgPillBadge("OFFICIAL", Color.White, MsgEmerald700, MsgEmerald200)
                                            }
                                            Text("99.4% Delivered • Signed PDF & UPI Buttons", fontFamily = InterFontFamily, fontSize = 10.sp, color = MsgEmerald700)
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (!isWa) MsgBlue50 else Color.White,
                                border = BorderStroke(if (!isWa) 1.5.dp else 1.dp, if (!isWa) MsgBlue700 else MsgSlate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { primaryChannel = "Telecom SMS Gateway"; hasUnsavedChanges = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(MsgSlate900),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Sms, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text("Telecom SMS Gateway", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate900)
                                                MsgPillBadge("DLT: BIRDGS", MsgSlate100, MsgSlate700, MsgSlate200)
                                            }
                                            Text("Transactional Route • Instant Fallback", fontFamily = InterFontFamily, fontSize = 10.sp, color = MsgSlate500)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 3: DELIVERY RULES & GOVERNANCE
                item {
                    MsgCard(title = "DELIVERY RULES & GOVERNANCE") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MsgSwitchRow("Dispatch to Party / Client Phone", "Auto-send upon voucher save", dispatchToParty) {
                                dispatchToParty = it; hasUnsavedChanges = true
                            }
                            MsgSwitchRow("Dispatch Management Audit Copy", "CC owner / supervisor on every bill", dispatchAuditCopy) {
                                dispatchAuditCopy = it; hasUnsavedChanges = true
                            }
                            MsgSwitchRow("Continuous Voucher Status Alerts", "Notify on payment receipt & cancellation", continuousStatusAlerts) {
                                continuousStatusAlerts = it; hasUnsavedChanges = true
                            }
                            MsgSwitchRow("Federated Network Auto-Sync", "Mirror message rules to Windows LAN host", federatedAutoSync) {
                                federatedAutoSync = it; hasUnsavedChanges = true
                            }

                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Supervisor / Internal Audit WhatsApp Number",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MsgSlate700
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .border(1.dp, MsgSlate200, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🇮🇳 +91", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate700)
                                    Spacer(Modifier.width(8.dp))
                                    BasicTextField(
                                        value = supervisorPhone,
                                        onValueChange = {
                                            supervisorPhone = it.filter { c -> c.isDigit() }.take(10)
                                            supervisorVerified = false
                                            hasUnsavedChanges = true
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MsgSlate900
                                        ),
                                        cursorBrush = SolidColor(MsgSlate900),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (supervisorPhone.length == 10) {
                                            supervisorVerified = true
                                            hasUnsavedChanges = true
                                            showToast("Audit WhatsApp +91 $supervisorPhone verified")
                                        } else {
                                            showToast("Enter a valid 10-digit WhatsApp number")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (supervisorVerified) MsgEmerald600 else MsgSlate900
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = if (supervisorVerified) "Verified ✓" else "Verify",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 4: DYNAMIC PAYLOAD INCLUSIONS
                item {
                    MsgCard(title = "DYNAMIC PAYLOAD INCLUSIONS") {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            MsgPayloadCard("📋", "Voucher Itemized Summary", "Append line-item qty & rate breakdown", includeItemSummary) {
                                includeItemSummary = it; hasUnsavedChanges = true
                            }
                            MsgPayloadCard("🔗", "Public Digital Invoice Link", "Signed PDF download button in chat", includeSignedPdf) {
                                includeSignedPdf = it; hasUnsavedChanges = true
                            }
                            MsgPayloadCard("⚡", "Direct UPI Deep-Link & Intent", "One-tap Pay Now button for balance due", includeUpiQr) {
                                includeUpiQr = it; hasUnsavedChanges = true
                            }
                            MsgPayloadCard("📊", "Party Ledger Total Outstanding", "Include closing Dr/Cr balance footer", includeClosingBalance) {
                                includeClosingBalance = it; hasUnsavedChanges = true
                            }
                        }
                    }
                }

                // SECTION 5: TEMPLATE SCHEMA & DRAFTING
                item {
                    var schemaExpanded by remember { mutableStateOf(false) }
                    MsgCard(
                        title = "TEMPLATE SCHEMA & DRAFTING",
                        trailingBadge = { MsgPillBadge("DLT Valid", MsgEmerald50, MsgEmerald700, MsgEmerald200) }
                    ) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .border(1.dp, MsgSlate200, RoundedCornerShape(10.dp))
                                    .clickable { schemaExpanded = true }
                                    .padding(horizontal = 11.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(selectedSchema, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate900)
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = MsgSlate500, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = schemaExpanded, onDismissRequest = { schemaExpanded = false }) {
                                TXN_SCHEMAS.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                        onClick = { schemaExpanded = false; selectedSchema = s }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(MsgSlate100)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ID: #$schemaIdCode",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = MsgSlate900
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = MsgEmerald600, modifier = Modifier.size(13.dp))
                                Text("Regulatory Cloud Approved", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = MsgEmerald700)
                            }
                        }

                        Spacer(Modifier.height(9.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TXN_DYNAMIC_TAGS.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MsgBlue50,
                                    border = BorderStroke(1.dp, MsgBlue200),
                                    modifier = Modifier.clickable {
                                        templateBody = "$templateBody $tag"
                                        hasUnsavedChanges = true
                                    }
                                ) {
                                    Text(
                                        "+$tag",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = MsgBlue700,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(9.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MsgSlate100.copy(alpha = 0.65f))
                                .border(1.dp, MsgSlate200, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            BasicTextField(
                                value = templateBody,
                                onValueChange = { templateBody = it; hasUnsavedChanges = true },
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MsgSlate900
                                ),
                                cursorBrush = SolidColor(MsgSlate900),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(
                                "${templateBody.length} chars ($smsParts SMS Parts)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = MsgSlate500
                            )
                        }
                    }
                }

                // SECTION 6: LIVE SIMULATION PREVIEW
                item {
                    MsgCard(
                        title = "LIVE SIMULATION PREVIEW",
                        trailingBadge = { MsgPillBadge("Interactive", MsgSky50, MsgSky700, MsgSky200) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MsgSlate100)
                                .border(1.dp, MsgSlate200, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, MsgSlate200)
                            ) {
                                Text(
                                    "TODAY",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = MsgSlate500,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                shadowElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            companyName,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MsgEmerald700
                                        )
                                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = MsgEmerald600, modifier = Modifier.size(13.dp))
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = renderedPreview,
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MsgSlate900
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("11:38 AM", fontFamily = InterFontFamily, fontSize = 10.sp, color = MsgSlate400)
                                        Spacer(Modifier.width(3.dp))
                                        Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                                    }

                                    if (includeSignedPdf) {
                                        Spacer(Modifier.height(8.dp))
                                        HorizontalDivider(color = MsgSlate200)
                                        Spacer(Modifier.height(7.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, tint = MsgBlue700, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                "View Signed Digital Tax Invoice",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = MsgBlue700
                                            )
                                        }
                                    }
                                    if (includeUpiQr) {
                                        Spacer(Modifier.height(7.dp))
                                        HorizontalDivider(color = MsgSlate200)
                                        Spacer(Modifier.height(7.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MsgEmerald700, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                "Pay $sampleAmount via Instant UPI QR",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = MsgEmerald700
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    sampleVariant += 1
                                    showToast("Preview re-rendered with sample voucher")
                                },
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, MsgSlate200),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MsgSlate700, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Re-render Sample", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate700)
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
            Surface(shape = RoundedCornerShape(999.dp), color = MsgSlate900, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MsgEmerald500, modifier = Modifier.size(15.dp))
                    Text(toastText.orEmpty(), fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun MsgCard(
    title: String,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MsgSlate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MsgSlate700
                )
                trailingBadge?.invoke()
            }
            Spacer(Modifier.height(11.dp))
            content()
        }
    }
}

@Composable
private fun MsgPillBadge(text: String, bg: Color, fg: Color, border: Color) {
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
private fun MsgSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MsgSlate100.copy(alpha = 0.6f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate900)
            Text(subtitle, fontFamily = InterFontFamily, fontSize = 10.sp, color = MsgSlate500)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MsgSlate900
            )
        )
    }
}

@Composable
private fun MsgPayloadCard(
    emoji: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (checked) MsgSlate100 else Color.White)
            .border(1.dp, if (checked) MsgSlate900 else MsgSlate200, RoundedCornerShape(11.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(emoji, fontSize = 18.sp)
            Column {
                Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MsgSlate900)
                Text(subtitle, fontFamily = InterFontFamily, fontSize = 10.sp, color = MsgSlate500)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MsgSlate900
            )
        )
    }
}
