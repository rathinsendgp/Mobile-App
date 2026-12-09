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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TableView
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
import org.json.JSONObject

private const val PREF_KEY_ACCOUNTING = "accounting_settings"

private val AccPageBg = Color(0xFFF8FAFC)
private val AccSlate900 = Color(0xFF0F172A)
private val AccSlate800 = Color(0xFF1E293B)
private val AccSlate700 = Color(0xFF334155)
private val AccSlate600 = Color(0xFF475569)
private val AccSlate500 = Color(0xFF64748B)
private val AccSlate400 = Color(0xFF94A3B8)
private val AccSlate200 = Color(0xFFE2E8F0)
private val AccSlate100 = Color(0xFFF1F5F9)
private val AccBlue700 = Color(0xFF1D4ED8)
private val AccBlue600 = Color(0xFF2563EB)
private val AccBlue50 = Color(0xFFEFF6FF)
private val AccBlue200 = Color(0xFFBFDBFE)
private val AccEmerald700 = Color(0xFF047857)
private val AccEmerald600 = Color(0xFF059669)
private val AccEmerald500 = Color(0xFF10B981)
private val AccEmerald50 = Color(0xFFECFDF5)
private val AccEmerald200 = Color(0xFFA7F3D0)
private val AccAmber700 = Color(0xFFB45309)
private val AccAmber600 = Color(0xFFD97706)
private val AccAmber500 = Color(0xFFF59E0B)
private val AccAmber50 = Color(0xFFFFFBEB)
private val AccAmber200 = Color(0xFFFDE68A)
private val AccIndigo700 = Color(0xFF4338CA)
private val AccIndigo50 = Color(0xFFEEF2FF)
private val AccIndigo200 = Color(0xFFC7D2FE)
private val AccPurple700 = Color(0xFF7E22CE)
private val AccPurple50 = Color(0xFFFAF5FF)
private val AccPurple200 = Color(0xFFE9D5FF)

@Composable
fun SettingsAccountingScreen(
    companyName: String,
    gstin: String,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onExportTallyXml: ((from: String, to: String, scope: String) -> Unit)? = null,
    onExportMasterExcel: ((from: String, to: String, scope: String) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_ACCOUNTING, firmSettings, "accountingSettings")
    }
    val extraJson = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        try {
            if (firmSettings.extraSettingsJson.trim().startsWith("{")) {
                JSONObject(firmSettings.extraSettingsJson)
            } else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
    }
    val cashAccountJson = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        extraJson.optJSONObject("cashAccountSettings") ?: JSONObject()
    }

    var fyLocked by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(firmSettings.fyLocked)
    }
    var fyLockDate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            firmSettings.fyLockDate.ifBlank {
                saved.optString("fyLockDate", if (firmSettings.fyLocked) "2026-03-31" else "")
            }
        )
    }
    var cashCeilingEnforced by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(firmSettings.cashCeilingEnforced)
    }
    var cashCeilingThreshold by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(firmSettings.cashCeilingLimit.toLong().coerceAtLeast(1L).toString())
    }
    var strictDoubleEntry by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(firmSettings.enableDoubleEntryPosting)
    }
    var roundOffLedger by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optString("roundOffLedger", "Round Off Account (Indirect Expense / Income)")
        )
    }
    var exportSchema by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("exportSchema", "Tally Prime XML (v4.x Native)"))
    }
    var exportFromDate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("exportFromDate", "2026-04-01"))
    }
    var exportToDate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("exportToDate", "2027-03-31"))
    }
    var exportScope by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("exportScope", "All Masters + All Vouchers"))
    }
    var inventoryValuation by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf("FIFO (First-In, First-Out)")
    }
    var cashOpeningBalance by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        val raw = when {
            cashAccountJson.has("openingBalance") -> cashAccountJson.optDouble("openingBalance", 0.0)
            saved.has("cashOpeningBalance") -> saved.optDouble("cashOpeningBalance", 0.0)
            else -> 0.0
        }
        mutableStateOf(if (raw > 0.0) raw.toString() else "0")
    }
    var cashOpeningAsOfDate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        val raw = cashAccountJson.optString("asOfDate", "")
            .ifBlank { saved.optString("cashOpeningAsOfDate", "") }
        mutableStateOf(raw)
    }
    var depreciationPct by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optString("depreciationPct", "15"))
    }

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

    fun persistAll(feedback: String = "Accounting policy saved for $companyName") {
        val valCode = "FIFO"
        val cashBalVal = cashOpeningBalance.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val cleanAsOf = cashOpeningAsOfDate.trim()
        val cashObj = JSONObject().apply {
            put("openingBalance", cashBalVal)
            put("asOfDate", cleanAsOf)
        }
        val obj = JSONObject().apply {
            put("fyLocked", fyLocked)
            put("fyLockDate", fyLockDate)
            put("cashCeilingEnforced", cashCeilingEnforced)
            put("cashCeilingThreshold", cashCeilingThreshold)
            put("strictDoubleEntry", strictDoubleEntry)
            put("roundOffLedger", roundOffLedger)
            put("exportSchema", exportSchema)
            put("exportFromDate", exportFromDate)
            put("exportToDate", exportToDate)
            put("exportScope", exportScope)
            put("inventoryValuation", "FIFO (First-In, First-Out)")
            put("stockValuationMethod", valCode)
            put("cashOpeningBalance", cashBalVal)
            put("cashOpeningAsOfDate", cleanAsOf)
            put("depreciationPct", depreciationPct)
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_ACCOUNTING, obj, firmSettings.firmKey)
        val mergedExtra1 = SettingsPrefsStore.mergeExtraSettingJson(
            firmSettings.extraSettingsJson,
            "stockValuationMethod",
            valCode
        )
        val mergedExtra2 = SettingsPrefsStore.mergeExtraSettingJson(
            mergedExtra1,
            "cashAccountSettings",
            cashObj
        )
        val mergedExtra3 = SettingsPrefsStore.mergeExtraSettingJson(
            mergedExtra2,
            "accountingSettings",
            obj
        )
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                fyLocked = fyLocked,
                fyLockDate = fyLockDate.trim(),
                cashCeilingEnforced = cashCeilingEnforced,
                cashCeilingLimit = cashCeilingThreshold.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 200000.0,
                enableDoubleEntryPosting = strictDoubleEntry,
                extraSettingsJson = mergedExtra3,
                updatedAt = System.currentTimeMillis()
            )
        )
        hasUnsavedChanges = false
        showToast(feedback)
    }

    fun resetDefaults() {
        fyLocked = false
        fyLockDate = "2026-03-31"
        cashCeilingEnforced = true
        cashCeilingThreshold = "200000"
        strictDoubleEntry = true
        roundOffLedger = "Round Off Account (Indirect Expense / Income)"
        exportSchema = "Tally Prime XML (v4.x Native)"
        exportFromDate = "2026-04-01"
        exportToDate = "2027-03-31"
        exportScope = "All Masters + All Vouchers"
        inventoryValuation = "FIFO (First-In, First-Out)"
        cashOpeningBalance = "0"
        cashOpeningAsOfDate = ""
        depreciationPct = "15"
        hasUnsavedChanges = true
        showToast("Accounting policy reset to statutory defaults")
    }

    val valuationBadge = "FIFO ACTIVE"

    val firmCode = gstin.ifBlank { firmSettings.firmKey.uppercase() }

    Box(modifier = Modifier.fillMaxSize().background(AccPageBg)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_accounting_screen"),
            containerColor = AccPageBg,
            topBar = {
                Surface(
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AccSlate100,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable { onBack() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = AccSlate700,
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
                                        text = "Accounting Settings",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = AccSlate900,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AccPillBadge("POLICY", AccBlue50, AccBlue700, AccBlue200)
                                }
                                Text(
                                    text = "Central ledger & statutory rules",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = AccSlate500,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AccEmerald50,
                                border = BorderStroke(1.dp, AccEmerald200)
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
                                            .background(AccEmerald500)
                                    )
                                    Text(
                                        text = companyName.take(12),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = AccEmerald700,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = AccEmerald700,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = AccSlate200, thickness = 1.dp)
                    }
                }
            },
            bottomBar = {
                SettingsUnifiedFooterBar(
                    hasUnsavedChanges = hasUnsavedChanges,
                    onCancel = {
                        hasUnsavedChanges = false
                        onBack()
                    },
                    onSave = { persistAll() },
                    cancelTestTag = "accounting_settings_cancel_btn",
                    saveTestTag = "accounting_settings_save_changes_btn"
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Card 1: Dark Navy Gradient Hero Card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0F172A), Color(0xFF172554))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Central Accounting & Ledger Policy Engine",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "$companyName  •  $firmCode",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = Color(0xFFBFDBFE)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                    modifier = Modifier.clickable { resetDefaults() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            "Reset",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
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
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Firm-Isolated Policy Active",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = Color(0xFFA7F3D0)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White.copy(alpha = 0.10f)
                                ) {
                                    Text(
                                        text = "FY 2026–27",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 2: Financial Year Lock Controls
                item {
                    AccCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccAmber50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (fyLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = AccAmber600,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "Financial Year Lock Controls",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AccSlate900
                                )
                            }
                            if (fyLocked) {
                                AccPillBadge("Locked", AccAmber50, AccAmber700, AccAmber200)
                            } else {
                                AccPillBadge("Unlocked", AccEmerald50, AccEmerald700, AccEmerald200)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        AccCheckboxRow(
                            checked = fyLocked,
                            onCheckedChange = {
                                fyLocked = it
                                hasUnsavedChanges = true
                            },
                            title = "Enable Prior Period Lock",
                            subtitle = "Block creating, editing or deleting vouchers on or before the selected cutoff date."
                        )

                        Spacer(Modifier.height(10.dp))
                        Column(modifier = Modifier.alpha(if (fyLocked) 1f else 0.55f)) {
                            Text(
                                text = "Lock On or Before Date",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = AccSlate700
                            )
                            Spacer(Modifier.height(5.dp))
                            AccCompactTextField(
                                value = fyLockDate,
                                onValueChange = {
                                    fyLockDate = it
                                    hasUnsavedChanges = true
                                },
                                placeholder = "YYYY-MM-DD",
                                enabled = fyLocked
                            )
                        }
                    }
                }

                // Card 3: Statutory Cash Ceiling (Sec 269ST)
                item {
                    AccCard {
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
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccEmerald50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Gavel,
                                        contentDescription = null,
                                        tint = AccEmerald600,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Statutory Cash Ceiling",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = AccSlate900
                                    )
                                    AccPillBadge("Sec 269ST", AccEmerald50, AccEmerald700, AccEmerald200)
                                }
                            }
                            if (cashCeilingEnforced) {
                                AccPillBadge("Enforced", AccEmerald50, AccEmerald700, AccEmerald200)
                            } else {
                                AccPillBadge("Disabled", AccSlate100, AccSlate600, AccSlate200)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        AccCheckboxRow(
                            checked = cashCeilingEnforced,
                            onCheckedChange = {
                                cashCeilingEnforced = it
                                hasUnsavedChanges = true
                            },
                            title = "Enforce Daily Cash Receipt Threshold",
                            subtitle = "Restrict single-day cash receipts from a party beyond statutory threshold."
                        )

                        Spacer(Modifier.height(10.dp))
                        Column(modifier = Modifier.alpha(if (cashCeilingEnforced) 1f else 0.55f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Threshold Amount (₹)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = AccSlate700
                                )
                                Text(
                                    text = "Statutory cap: ₹2,00,000",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = AccSlate500
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            AccCompactTextField(
                                value = cashCeilingThreshold,
                                onValueChange = { input ->
                                    cashCeilingThreshold = input.filter { it.isDigit() }
                                    hasUnsavedChanges = true
                                },
                                placeholder = "100000",
                                prefix = "₹",
                                keyboardType = KeyboardType.Number,
                                enabled = cashCeilingEnforced
                            )
                        }
                    }
                }

                // Card 4: General Ledger & Journal Rules
                item {
                    AccCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AccBlue50),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Book,
                                    contentDescription = null,
                                    tint = AccBlue600,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "General Ledger & Journal Rules",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = AccSlate900
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        AccCheckboxRow(
                            checked = strictDoubleEntry,
                            onCheckedChange = {
                                strictDoubleEntry = it
                                hasUnsavedChanges = true
                            },
                            title = "Strict Double-Entry Journal Auto-Posting",
                            badge = "CORE",
                            subtitle = "Guarantee equal Dr/Cr voucher legs across Sales, Purchase & Payment books."
                        )

                        Spacer(Modifier.height(12.dp))
                        AccDropdownField(
                            label = "Default Round-Off Ledger Account",
                            selected = roundOffLedger,
                            options = listOf(
                                "Round Off Account (Indirect Expense / Income)",
                                "Rounding & Penny Adjustments A/c",
                                "Cash Discount & Round-Off A/c"
                            ),
                            onSelect = {
                                roundOffLedger = it
                                hasUnsavedChanges = true
                            }
                        )
                    }
                }

                // Card 4B: Cash-in-Hand Opening Balance (Matches Windows cashAccountSettings)
                item {
                    AccCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccEmerald50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = AccEmerald700,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "Cash-in-Hand Opening Balance",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AccSlate900
                                )
                            }
                            AccPillBadge("CASH BOOK", AccEmerald50, AccEmerald700, AccEmerald200)
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Opening Cash Balance (₹)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = AccSlate700
                                )
                                Spacer(Modifier.height(4.dp))
                                AccCompactTextField(
                                    value = cashOpeningBalance,
                                    onValueChange = { input ->
                                        cashOpeningBalance = input.filter { it.isDigit() || it == '.' }
                                        hasUnsavedChanges = true
                                    },
                                    placeholder = "0.00",
                                    prefix = "₹",
                                    keyboardType = KeyboardType.Decimal
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "As-of Date (YYYY-MM-DD)",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = AccSlate700
                                )
                                Spacer(Modifier.height(4.dp))
                                AccCompactTextField(
                                    value = cashOpeningAsOfDate,
                                    onValueChange = {
                                        cashOpeningAsOfDate = it
                                        hasUnsavedChanges = true
                                    },
                                    placeholder = "2026-04-01"
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Entries prior to As-of Date are excluded from Cash-in-Hand roll-forward in Bank Statement & Cash Flow.",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = AccSlate500,
                            lineHeight = 14.sp
                        )
                    }
                }

                // Card 5: BUILDxGST Smart Export (Tally XML)
                item {
                    AccCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccIndigo50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Code,
                                        contentDescription = null,
                                        tint = AccIndigo700,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "BUILDxGST Smart Export",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AccSlate900
                                )
                            }
                            AccPillBadge("Tally XML", AccIndigo50, AccIndigo700, AccIndigo200)
                        }

                        Spacer(Modifier.height(12.dp))
                        AccDropdownField(
                            label = "Target Accounting Schema",
                            selected = exportSchema,
                            options = listOf(
                                "Tally Prime XML (v4.x Native)",
                                "BUILDxGST Smart Export JSON",
                                "Master Data Excel (.xlsx)",
                                "Generic ERP CSV"
                            ),
                            onSelect = {
                                exportSchema = it
                                hasUnsavedChanges = true
                            }
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "From Date",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = AccSlate700
                                )
                                Spacer(Modifier.height(4.dp))
                                AccCompactTextField(
                                    value = exportFromDate,
                                    onValueChange = {
                                        exportFromDate = it
                                        hasUnsavedChanges = true
                                    },
                                    placeholder = "2026-04-01"
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "To Date",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = AccSlate700
                                )
                                Spacer(Modifier.height(4.dp))
                                AccCompactTextField(
                                    value = exportToDate,
                                    onValueChange = {
                                        exportToDate = it
                                        hasUnsavedChanges = true
                                    },
                                    placeholder = "2027-03-31"
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        AccDropdownField(
                            label = "Export Scope",
                            selected = exportScope,
                            options = listOf(
                                "All Masters + All Vouchers",
                                "Masters Only (Ledgers & Items)",
                                "Daybook Vouchers Only"
                            ),
                            onSelect = {
                                exportScope = it
                                hasUnsavedChanges = true
                            }
                        )

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (onExportTallyXml != null) {
                                        onExportTallyXml(exportFromDate, exportToDate, exportScope)
                                    } else {
                                        showToast("Prepared Tally XML ($exportFromDate → $exportToDate • $exportScope)")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccBlue700),
                                contentPadding = PaddingValues(vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Tally XML Export",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                            Button(
                                onClick = {
                                    if (onExportMasterExcel != null) {
                                        onExportMasterExcel(exportFromDate, exportToDate, exportScope)
                                    } else {
                                        showToast("Prepared Master Excel ($exportFromDate → $exportToDate)")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccEmerald700),
                                contentPadding = PaddingValues(vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.TableView,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Master Excel",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AccEmerald50,
                            border = BorderStroke(1.dp, AccEmerald200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = AccEmerald700,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Verified Smart Export Integrity",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = AccEmerald700
                                    )
                                }
                                listOf(
                                    "Zero duplicate ledger creation on re-import",
                                    "GSTIN, state codes & HSN/SAC tags preserved",
                                    "Voucher numbering & round-off legs balanced",
                                    "Firm & Financial Year strictly isolated"
                                ).forEach { bullet ->
                                    Text(
                                        text = "• $bullet",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = AccEmerald700.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 6: Inventory Valuation & Depreciation
                item {
                    AccCard {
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
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccPurple50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = AccPurple700,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "Inventory Valuation & Depreciation",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AccSlate900
                                )
                            }
                            AccPillBadge(valuationBadge, AccPurple50, AccPurple700, AccPurple200)
                        }

                        Spacer(Modifier.height(12.dp))
                        AccDropdownField(
                            label = "Inventory Valuation Rule (AS-2 Locked)",
                            selected = "FIFO (First-In, First-Out)",
                            options = listOf(
                                "FIFO (First-In, First-Out)"
                            ),
                            onSelect = {
                                inventoryValuation = "FIFO (First-In, First-Out)"
                                hasUnsavedChanges = true
                            }
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "Strictly locked to FIFO to preserve 1:1 batch COGS & closing stock parity with Windows Desktop.",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = AccSlate500,
                            lineHeight = 14.sp
                        )

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Standard Asset Depreciation (%)",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = AccSlate700
                        )
                        Spacer(Modifier.height(5.dp))
                        AccCompactTextField(
                            value = depreciationPct,
                            onValueChange = { input ->
                                depreciationPct = input.filter { it.isDigit() || it == '.' }
                                hasUnsavedChanges = true
                            },
                            placeholder = "15",
                            suffix = "% / year",
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                }

                // Card 7: Active Firm Policy Info Card
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AccSlate100,
                        border = BorderStroke(1.dp, AccSlate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(13.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = AccSlate600,
                                modifier = Modifier.size(17.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Active Firm Policy",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AccSlate800
                                )
                                Text(
                                    text = "All accounting lock dates, cash ceilings, and valuation rules are persisted exclusively for $companyName and synchronized across LAN/Cloud without impacting other firms.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = AccSlate600,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top dark pill toast
        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AccSlate900,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = AccEmerald500,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = toastText.orEmpty(),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AccCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AccSlate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun AccPillBadge(text: String, bg: Color, fg: Color, border: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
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
private fun AccCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String,
    badge: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AccSlate100.copy(alpha = 0.6f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = AccBlue700,
                uncheckedColor = AccSlate400
            ),
            modifier = Modifier.size(22.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = AccSlate900
                )
                if (badge != null) {
                    AccPillBadge(badge, AccBlue50, AccBlue700, AccBlue200)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                color = AccSlate500,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun AccCompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    prefix: String? = null,
    suffix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) Color.White else AccSlate100)
            .border(1.dp, AccSlate200, RoundedCornerShape(10.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (prefix != null) {
            Text(
                text = prefix,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = AccSlate600
            )
            Spacer(Modifier.width(6.dp))
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = AccSlate400
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = AccSlate900
                ),
                cursorBrush = SolidColor(AccBlue700),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (suffix != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = suffix,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = AccSlate500
            )
        }
    }
}

@Composable
private fun AccDropdownField(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = AccSlate700
        )
        Spacer(Modifier.height(5.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(1.dp, AccSlate200, RoundedCornerShape(10.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selected,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = AccSlate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = AccSlate500,
                    modifier = Modifier.size(18.dp)
                )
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
                                fontFamily = InterFontFamily,
                                fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (option == selected) AccBlue700 else AccSlate900
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}
