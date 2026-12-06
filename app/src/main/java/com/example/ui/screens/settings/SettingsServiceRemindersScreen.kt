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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val PREF_KEY_SERVICE_REMINDERS = "service_reminders_settings"

private val SrvPageBg = Color(0xFFF8FAFC)
private val SrvSlate900 = Color(0xFF0F172A)
private val SrvSlate700 = Color(0xFF334155)
private val SrvSlate500 = Color(0xFF64748B)
private val SrvSlate400 = Color(0xFF94A3B8)
private val SrvSlate200 = Color(0xFFE2E8F0)
private val SrvSlate100 = Color(0xFFF1F5F9)
private val SrvRose700 = Color(0xFFBE123C)
private val SrvRose600 = Color(0xFFE11D48)
private val SrvRose50 = Color(0xFFFFF1F2)
private val SrvRose200 = Color(0xFFFECDD3)
private val SrvAmber700 = Color(0xFFB45309)
private val SrvAmber600 = Color(0xFFD97706)
private val SrvAmber50 = Color(0xFFFFFBEB)
private val SrvAmber200 = Color(0xFFFDE68A)
private val SrvEmerald700 = Color(0xFF047857)
private val SrvEmerald600 = Color(0xFF059669)
private val SrvEmerald500 = Color(0xFF10B981)
private val SrvEmerald50 = Color(0xFFECFDF5)
private val SrvEmerald200 = Color(0xFFA7F3D0)
private val SrvBlue700 = Color(0xFF1D4ED8)
private val SrvBlue50 = Color(0xFFEFF6FF)
private val SrvBlue200 = Color(0xFFBFDBFE)
private val SrvWaHeader = Color(0xFF075E54)
private val SrvWaCanvas = Color(0xFFEFEAE2)

private val SERVICE_TAGS = listOf(
    "{Customer_Name}",
    "{Service_Item}",
    "{Due_Date}",
    "{Firm_Name}",
    "{Firm_Phone}",
    "{Invoice_No}"
)

private const val DEFAULT_SERVICE_TEMPLATE =
    "Hello {Customer_Name}, your scheduled service / AMC renewal for {Service_Item} (Ref: {Invoice_No}) is due on {Due_Date}. Contact {Firm_Name} at {Firm_Phone} to schedule your technician visit."

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsServiceRemindersScreen(
    companyName: String,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_SERVICE_REMINDERS, firmSettings, "serviceReminders")
    }

    var periodicServiceEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("periodicServiceEnabled", true)) }
    var amcRenewalEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("amcRenewalEnabled", true)) }
    var warrantyExpiryEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("warrantyExpiryEnabled", true)) }

    var alertInAdvance by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("alertInAdvance", "7 Days Before Due")) }
    var defaultAmcPeriod by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultAmcPeriod", "12 Months (Annual)")) }
    var defaultWarranty by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultWarranty", "1 Year Standard")) }
    var templateBody by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("templateBody", DEFAULT_SERVICE_TEMPLATE)) }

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

    fun persistDraft() {
        val obj = JSONObject().apply {
            put("periodicServiceEnabled", periodicServiceEnabled)
            put("amcRenewalEnabled", amcRenewalEnabled)
            put("warrantyExpiryEnabled", warrantyExpiryEnabled)
            put("alertInAdvance", alertInAdvance)
            put("defaultAmcPeriod", defaultAmcPeriod)
            put("defaultWarranty", defaultWarranty)
            put("selectedChannel", "WhatsApp Automation")
            put("templateBody", templateBody)
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_SERVICE_REMINDERS, obj, firmSettings.firmKey)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "serviceReminders",
                    obj
                ),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    val activeWorkflowCount = listOf(periodicServiceEnabled, amcRenewalEnabled, warrantyExpiryEnabled).count { it }

    val renderedPreview = remember(templateBody, companyName) {
        templateBody
            .replace("{Customer_Name}", "Rajesh Sharma")
            .replace("{Service_Item}", "Industrial RO Purifier 50 LPH")
            .replace("{Due_Date}", "15 Dec 2026")
            .replace("{Firm_Name}", companyName)
            .replace("{Firm_Phone}", "+91 98300 44120")
            .replace("{Invoice_No}", "INV-2026-0412")
    }

    Box(modifier = Modifier.fillMaxSize().background(SrvPageBg)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_service_reminders_screen"),
            containerColor = SrvPageBg,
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
                                color = SrvSlate100,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable { onBack() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = SrvSlate700,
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
                                        text = "Service & AMC Reminders",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = SrvSlate900,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    SrvPillBadge("PRO", SrvRose50, SrvRose700, SrvRose200)
                                }
                                Text(
                                    text = "Automated warranty, service & AMC renewal alerts",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = SrvSlate500,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SrvEmerald50,
                                border = BorderStroke(1.dp, SrvEmerald200)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SrvEmerald500))
                                    Text(
                                        text = companyName.take(10),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = SrvEmerald700
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = SrvSlate200)
                    }
                }
            },
            bottomBar = {
                Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        HorizontalDivider(color = SrvSlate200)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Local Draft Active",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = SrvAmber700
                                )
                                Text(
                                    "Auto-Dispatch Requires PRO",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = SrvSlate500
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SrvSlate200),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Close", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = SrvSlate700)
                                }
                                Button(
                                    onClick = {
                                        persistDraft()
                                        showToast("Template saved locally • Auto-dispatch requires Enterprise PRO")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SrvSlate400),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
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
                // Amber / Orange System Status Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SrvAmber50,
                        border = BorderStroke(1.dp, SrvAmber200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = SrvAmber600, modifier = Modifier.size(18.dp))
                                    Text(
                                        "PRO Access Restricted",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = SrvAmber700
                                    )
                                }
                                SrvPillBadge("Read-Only Mode", SrvRose50, SrvRose700, SrvRose200)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SrvRose50,
                                    border = BorderStroke(1.dp, SrvRose200),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(9.dp)) {
                                        Text("Background Sending", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate500)
                                        Text("Disabled", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SrvRose700)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SrvEmerald50,
                                    border = BorderStroke(1.dp, SrvEmerald200),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(9.dp)) {
                                        Text("Manual Dispatch", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate500)
                                        Text("Free Click-to-Chat", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SrvEmerald700)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "External DLT SMS API: NOT CONFIGURED",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = SrvAmber700
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, SrvAmber200),
                                    modifier = Modifier.clickable {
                                        periodicServiceEnabled = true
                                        amcRenewalEnabled = true
                                        warrantyExpiryEnabled = true
                                        alertInAdvance = "7 Days Before Due"
                                        defaultAmcPeriod = "12 Months (Annual)"
                                        defaultWarranty = "1 Year Standard"
                                        templateBody = DEFAULT_SERVICE_TEMPLATE
                                        persistDraft()
                                        showToast("Service & AMC reminders reset to defaults")
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SrvAmber700, modifier = Modifier.size(13.dp))
                                        Text("Reset Defaults", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = SrvAmber700)
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 1: REMINDER WORKFLOWS & CONDITIONS
                item {
                    SrvSectionCard(
                        number = "1",
                        title = "REMINDER WORKFLOWS & CONDITIONS",
                        pillText = "$activeWorkflowCount Workflows Active",
                        pillBg = SrvEmerald50,
                        pillFg = SrvEmerald700,
                        pillBorder = SrvEmerald200
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SrvWorkflowRow(
                                title = "Periodic Service & Maintenance Reminders",
                                subtitle = "Trigger scheduled PM visits based on invoice date & service cycle.",
                                active = periodicServiceEnabled,
                                onToggle = { periodicServiceEnabled = !periodicServiceEnabled; persistDraft() }
                            )
                            SrvWorkflowRow(
                                title = "Annual Maintenance Contract (AMC) Renewal Alerts",
                                subtitle = "Auto-queue renewal reminders ahead of AMC expiry with invoice ref.",
                                active = amcRenewalEnabled,
                                onToggle = { amcRenewalEnabled = !amcRenewalEnabled; persistDraft() }
                            )
                            SrvWorkflowRow(
                                title = "Product Warranty Expiry & Extension Alerts",
                                subtitle = "Notify customers before OEM / dealer warranty window closes.",
                                active = warrantyExpiryEnabled,
                                onToggle = { warrantyExpiryEnabled = !warrantyExpiryEnabled; persistDraft() }
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Trigger Parameters & Lead Times",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = SrvSlate700
                        )
                        Spacer(Modifier.height(8.dp))
                        SrvDropdown(
                            label = "Alert in Advance",
                            selected = alertInAdvance,
                            options = listOf("3 Days Before Due", "7 Days Before Due", "15 Days Before Due", "30 Days Before Due"),
                            onSelect = { alertInAdvance = it; persistDraft() }
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SrvDropdown(
                                label = "Default AMC Period",
                                selected = defaultAmcPeriod,
                                options = listOf("6 Months", "12 Months (Annual)", "24 Months", "36 Months"),
                                modifier = Modifier.weight(1f),
                                onSelect = { defaultAmcPeriod = it; persistDraft() }
                            )
                            SrvDropdown(
                                label = "Default Warranty",
                                selected = defaultWarranty,
                                options = listOf("6 Months", "1 Year Standard", "2 Years Extended", "3 Years Comprehensive"),
                                modifier = Modifier.weight(1f),
                                onSelect = { defaultWarranty = it; persistDraft() }
                            )
                        }
                    }
                }

                // SECTION 2: NOTIFICATION CHANNELS
                item {
                    SrvSectionCard(
                        number = "2",
                        title = "NOTIFICATION CHANNELS",
                        pillText = "1 Available / 1 Offline",
                        pillBg = SrvSlate100,
                        pillFg = SrvSlate700,
                        pillBorder = SrvSlate200
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SrvEmerald50,
                            border = BorderStroke(1.5.dp, SrvEmerald500),
                            modifier = Modifier.fillMaxWidth()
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
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(SrvEmerald600),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Column {
                                        Text("WhatsApp Automation", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SrvSlate900)
                                        Text("100% Free Click-to-Chat Dispatch", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvEmerald700)
                                    }
                                }
                                SrvPillBadge("Selected", Color.White, SrvEmerald700, SrvEmerald200)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SrvSlate100,
                            border = BorderStroke(1.dp, SrvSlate200),
                            modifier = Modifier.fillMaxWidth().alpha(0.68f)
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
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(SrvSlate400),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Sms, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Column {
                                        Text("SMS Gateway", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SrvSlate700)
                                        Text("TRAI DLT Sender ID required", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate500)
                                    }
                                }
                                SrvPillBadge("NOT CONFIGURED", SrvRose50, SrvRose700, SrvRose200)
                            }
                        }
                    }
                }

                // SECTION 3: MESSAGE TEMPLATE EDITOR
                item {
                    SrvSectionCard(
                        number = "3",
                        title = "MESSAGE TEMPLATE EDITOR",
                        pillText = "WhatsApp Template",
                        pillBg = SrvEmerald50,
                        pillFg = SrvEmerald700,
                        pillBorder = SrvEmerald200
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(SrvSlate100.copy(alpha = 0.65f))
                                .border(1.dp, SrvSlate200, RoundedCornerShape(11.dp))
                                .padding(10.dp)
                        ) {
                            BasicTextField(
                                value = templateBody,
                                onValueChange = { templateBody = it },
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = SrvSlate900
                                ),
                                cursorBrush = SolidColor(SrvEmerald600),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tap a tag below to insert", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate500)
                            Text(
                                "Character Count: ${templateBody.length}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = SrvSlate700
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SERVICE_TAGS.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SrvBlue50,
                                    border = BorderStroke(1.dp, SrvBlue200),
                                    modifier = Modifier.clickable {
                                        templateBody = "$templateBody $tag"
                                    }
                                ) {
                                    Text(
                                        text = tag,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = SrvBlue700,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 4: PREVIEW SAMPLE MESSAGE
                item {
                    SrvSectionCard(
                        number = "4",
                        title = "PREVIEW SAMPLE MESSAGE",
                        pillText = "Live WhatsApp Preview",
                        pillBg = SrvEmerald50,
                        pillFg = SrvEmerald700,
                        pillBorder = SrvEmerald200
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SrvSlate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                // WhatsApp Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SrvWaHeader)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Build, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                        Column {
                                            Text(companyName, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                            Text("WhatsApp Business • Online", fontFamily = InterFontFamily, fontSize = 10.sp, color = Color(0xFFA7F3D0))
                                        }
                                    }
                                }
                                // WhatsApp Chat Canvas
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SrvWaCanvas)
                                        .padding(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                                        color = Color.White,
                                        shadowElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(11.dp)) {
                                            Text(
                                                "SERVICE RENEWAL NOTICE",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = SrvEmerald700,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = renderedPreview,
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                                color = SrvSlate900
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("10:45 AM", fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate400)
                                                Spacer(Modifier.width(3.dp))
                                                Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            persistDraft()
                                            showToast("Sample WhatsApp dispatch preview rendered for Rajesh Sharma")
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SrvEmerald600),
                                        contentPadding = PaddingValues(vertical = 9.dp)
                                    ) {
                                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Test Dispatch", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Rose PRO Callout
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SrvRose50,
                            border = BorderStroke(1.dp, SrvRose200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = SrvRose700, modifier = Modifier.size(15.dp))
                                    Text(
                                        "Access Restricted (PRO Permission Required)",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = SrvRose700
                                    )
                                }
                                Text(
                                    "Upgrade to Enterprise PRO to unlock background scheduled WhatsApp Cloud API & DLT SMS dispatches for service and AMC reminders.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = SrvSlate700,
                                    lineHeight = 16.sp
                                )
                                Button(
                                    onClick = { showToast("Enterprise PRO activation requested for $companyName") },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SrvRose600),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Upgrade to Enterprise PRO", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
            Surface(shape = RoundedCornerShape(999.dp), color = SrvSlate900, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SrvEmerald500, modifier = Modifier.size(15.dp))
                    Text(toastText.orEmpty(), fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SrvSectionCard(
    number: String,
    title: String,
    pillText: String,
    pillBg: Color,
    pillFg: Color,
    pillBorder: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SrvSlate200),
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
                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(SrvSlate900),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(number, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                    Text(
                        text = title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = SrvSlate900
                    )
                }
                Spacer(Modifier.width(6.dp))
                SrvPillBadge(pillText, pillBg, pillFg, pillBorder)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SrvPillBadge(text: String, bg: Color, fg: Color, border: Color) {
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
private fun SrvWorkflowRow(
    title: String,
    subtitle: String,
    active: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) SrvSlate100.copy(alpha = 0.55f) else Color.White,
        border = BorderStroke(1.dp, if (active) SrvEmerald200 else SrvSlate200),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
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
                    color = SrvSlate900,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SrvPillBadge(
                    if (active) "Active" else "Paused",
                    if (active) SrvEmerald50 else SrvSlate100,
                    if (active) SrvEmerald700 else SrvSlate500,
                    if (active) SrvEmerald200 else SrvSlate200
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(subtitle, fontFamily = InterFontFamily, fontSize = 10.sp, color = SrvSlate500)
            Spacer(Modifier.height(4.dp))
            Text(
                "Dispatch Mode: Manual Click-to-Chat (Free)",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = SrvEmerald700
            )
        }
    }
}

@Composable
private fun SrvDropdown(
    label: String,
    selected: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(label, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = SrvSlate700)
        Spacer(Modifier.height(4.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White)
                    .border(1.dp, SrvSlate200, RoundedCornerShape(9.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selected,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = SrvSlate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = SrvSlate500, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                        onClick = { expanded = false; onSelect(opt) }
                    )
                }
            }
        }
    }
}
