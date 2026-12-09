package com.example.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

const val PREF_KEY_GENERAL_TAXES = "general_taxes_settings"
private const val PREF_KEY_MASTER_TAX_RATES = "master_tax_rates"

// Exact Palette from Uploaded HTML Design
private val Brand50 = Color(0xFFF0F5FA)
private val Brand100 = Color(0xFFE1ECF5)
private val Brand200 = Color(0xFFC3D9EB)
private val Brand500 = Color(0xFF1E5A8A)
private val Brand700 = Color(0xFF153B63)
private val Brand800 = Color(0xFF0F2B48)

private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate300 = Color(0xFFCBD5E1)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate600 = Color(0xFF475569)
private val Slate700 = Color(0xFF334155)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)

private val Emerald50 = Color(0xFFECFDF5)
private val Emerald100 = Color(0xFFD1FAE5)
private val Emerald200 = Color(0xFFA7F3D0)
private val Emerald400 = Color(0xFF34D399)
private val Emerald500 = Color(0xFF10B981)
private val Emerald600 = Color(0xFF059669)
private val Emerald700 = Color(0xFF047857)
private val Emerald800 = Color(0xFF065F46)

private val Amber50 = Color(0xFFFFFBEB)
private val Amber100 = Color(0xFFFEF3C7)
private val Amber200 = Color(0xFFFDE68A)
private val Amber300 = Color(0xFFFCD34D)
private val Amber500 = Color(0xFFF59E0B)
private val Amber600 = Color(0xFFD97706)
private val Amber700 = Color(0xFFB45309)
private val Amber800 = Color(0xFF92400E)
private val Amber900 = Color(0xFF78350F)

private val Blue50 = Color(0xFFEFF6FF)
private val Blue200 = Color(0xFFBFDBFE)
private val Blue600 = Color(0xFF2563EB)
private val Blue700 = Color(0xFF1D4ED8)

private val Indigo50 = Color(0xFFEEF2FF)
private val Indigo700 = Color(0xFF4338CA)

private val Teal50 = Color(0xFFF0FDFA)
private val Teal100 = Color(0xFFCCFBF1)
private val Teal700 = Color(0xFF0F766E)
private val Teal800 = Color(0xFF115E59)

private val Rose100 = Color(0xFFFFE4E6)
private val Rose500 = Color(0xFFF43F5E)
private val Rose600 = Color(0xFFE11D48)

// Master Tax Rate structured model (parity with Windows taxGstSettingsService)
data class MasterTaxRate(
    val id: String,
    val rate: Double,
    val name: String,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val isActive: Boolean,
    val isStandard: Boolean = false,
    val description: String = ""
)

private val DEFAULT_MASTER_TAX_RATES = listOf(
    MasterTaxRate("rate-0", 0.0, "0% (Exempted / Nil)", 0.0, 0.0, 0.0, true, true, "Exempted / Nil rated essential supplies"),
    MasterTaxRate("rate-0-25", 0.25, "0.25% (Precious Stones)", 0.125, 0.125, 0.25, true, false, "Precious stones & rough diamonds"),
    MasterTaxRate("rate-5", 5.0, "5% (GST Lower Rate)", 2.5, 2.5, 5.0, true, true, "Essential items, packaged food, textiles"),
    MasterTaxRate("rate-12", 12.0, "12% (GST Standard-1)", 6.0, 6.0, 12.0, true, true, "Processed food, medical equipment, hardware"),
    MasterTaxRate("rate-18", 18.0, "18% (Standard GST Rate)", 9.0, 9.0, 18.0, true, true, "Most manufactured goods & commercial services (Default)"),
    MasterTaxRate("rate-28", 28.0, "28% (Luxury & Demerit Goods)", 14.0, 14.0, 28.0, true, true, "Automobiles, air conditioners, aerated drinks"),
    MasterTaxRate("rate-0-1", 0.1, "0.1% (Export / Merchant)", 0.0, 0.0, 0.1, true, false, "Reduced rate for inter-state export supply"),
    MasterTaxRate("rate-1", 1.0, "1% (Afford. / Composition)", 0.5, 0.5, 1.0, true, false, "Special rate for specific notified goods")
)

fun loadMasterTaxRates(
    context: Context,
    firmKey: String,
    firmSettings: FirmSettingsEntity? = null
): List<MasterTaxRate> {
    val saved = SettingsPrefsStore.loadJson(context, PREF_KEY_MASTER_TAX_RATES, firmKey)
    var raw = saved.optString("rates", "")
    if (raw.isNullOrBlank()) {
        val taxJson = if (firmSettings != null) {
            SettingsPrefsStore.loadMergedJson(context, PREF_KEY_GENERAL_TAXES, firmSettings, "taxSettings")
        } else {
            SettingsPrefsStore.loadJson(context, PREF_KEY_GENERAL_TAXES, firmKey)
        }
        val syncedArr = taxJson.optJSONArray("masterTaxRatesFull")
        if (syncedArr != null && syncedArr.length() > 0) {
            raw = syncedArr.toString()
        }
    }
    if (raw.isNullOrBlank()) return DEFAULT_MASTER_TAX_RATES
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.getJSONObject(i)
            MasterTaxRate(
                id = obj.optString("id", ""),
                rate = obj.optDouble("rate", 0.0),
                name = obj.optString("name", ""),
                cgst = obj.optDouble("cgst", 0.0),
                sgst = obj.optDouble("sgst", 0.0),
                igst = obj.optDouble("igst", 0.0),
                isActive = obj.optBoolean("isActive", true),
                isStandard = obj.optBoolean("isStandard", false),
                description = obj.optString("description", "")
            )
        }.ifEmpty { DEFAULT_MASTER_TAX_RATES }
    } catch (_: Exception) {
        DEFAULT_MASTER_TAX_RATES
    }
}

fun saveMasterTaxRates(context: Context, firmKey: String, rates: List<MasterTaxRate>) {
    val arr = JSONArray()
    rates.forEach { r ->
        arr.put(
            JSONObject().apply {
                put("id", r.id)
                put("rate", r.rate)
                put("name", r.name)
                put("cgst", r.cgst)
                put("sgst", r.sgst)
                put("igst", r.igst)
                put("isActive", r.isActive)
                put("isStandard", r.isStandard)
                put("description", r.description)
            }
        )
    }
    val payload = JSONObject().put("rates", arr.toString())
    SettingsPrefsStore.saveJson(context, PREF_KEY_MASTER_TAX_RATES, payload, firmKey)
}

@Composable
fun SettingsGeneralTaxesScreen(
    activeCompany: CompanyProfile,
    companies: List<CompanyProfile>,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    godowns: List<com.example.data.GodownEntity> = emptyList(),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onSwitchCompany: (Int) -> Unit,
    onOpenAddFirmProfile: () -> Unit,
    onOpenBusinessProfile: () -> Unit,
    onOpenUsersScreen: () -> Unit,
    canToggleUserManagement: Boolean = true,
    onToggleUserManagement: ((Boolean) -> Unit)? = null,
    onExportBackupJson: (() -> Unit)? = null,
    onExportEncryptedBackup: ((String) -> Unit)? = null,
    onDeleteCompany: ((Int) -> Unit)? = null,
    onSyncLanNow: (() -> Unit)? = null,
    onRestoreBackupJson: ((String) -> Unit)? = null,
    onRestoreEncryptedBackup: ((ByteArray, String) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showEncryptExportDialog by remember { mutableStateOf(false) }
    var useEncryptionPassphrase by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportPassphraseConfirm by remember { mutableStateOf("") }
    var exportBackupSourceDrive by remember { mutableStateOf(false) }

    var pendingEncryptedRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var restorePassphrase by remember { mutableStateOf("") }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val maxBytes = 5 * 1024 * 1024
                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val buf = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) {
                            throw IllegalArgumentException("Backup file exceeds 5 MB safety limit")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
                if (bytes == null || bytes.isEmpty()) {
                    onShowFeedback("Selected backup file is empty")
                } else if (com.example.util.LocalBackupManager.isEncryptedBackupBytes(bytes)) {
                    pendingEncryptedRestoreBytes = bytes
                    restorePassphrase = ""
                } else {
                    val jsonText = bytes.toString(Charsets.UTF_8)
                    if (onRestoreEncryptedBackup != null) {
                        onRestoreEncryptedBackup(bytes, "")
                    } else {
                        onRestoreBackupJson?.invoke(jsonText)
                    }
                }
            } catch (e: Exception) {
                onShowFeedback("Could not read backup file: ${e.message ?: "Invalid file"}")
            }
        }
    }

    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_GENERAL_TAXES, firmSettings, "taxSettings")
    }

    // 1. Multi-Firm
    var multiFirmEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("multiFirmEnabled", true)) }
    var firmPillMenuExpanded by remember { mutableStateOf(false) }

    // 2. Backup & History
    var autoBackupEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("autoBackupEnabled", true)) }
    var backupPath by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("backupPath", "Downloads/BUILDxGST_Backups/")) }
    var backupTreeUri by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("backupTreeUri", "")) }
    var lastBackupLabel by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("lastBackupLabel", "Local Snapshot Ready")) }
    var auditTrailEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("auditTrailEnabled", true)) }

    // 3. Application Settings
    var decimalPlaces by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optString("decimalPlaces", "2").let { raw ->
                when {
                    raw.startsWith("3") -> "3"
                    raw.startsWith("4") -> "4"
                    else -> "2"
                }
            }
        )
    }
    var partyGstinMandatory by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.partyGstinMandatory) }
    var stopSaleNegativeStock by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.stopSaleOnNegativeStock) }
    var blockNewItems by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("blockNewItems", false)) }
    var blockNewParties by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("blockNewParties", false)) }
    var userManagementEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.userManagementEnabled) }
    var filterByUser by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.userFilterEnabled) }

    // 4. More Transactions
    var enableEstimates by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableEstimates", true)) }
    var enableProforma by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableProforma", true)) }
    var enableDeliveryChallan by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableDeliveryChallan", true)) }
    var challanGoodsReturn by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            if (saved.has("challanGoodsReturn")) saved.optBoolean("challanGoodsReturn", true)
            else saved.optBoolean("convertChallanToInvoice", true)
        )
    }
    var printAmountOnChallan by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            if (saved.has("printAmountOnChallan")) saved.optBoolean("printAmountOnChallan", false)
            else saved.optBoolean("challanInSaleRegister", false)
        )
    }
    var enableSaleOrder by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableSaleOrder", true)) }
    var enablePurchaseOrder by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enablePurchaseOrder", true)) }

    // 5. Godown Management & Stock Transfer
    var godownManagementEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optBoolean("godownManagementEnabled", false))
    }
    var godownTransferEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optBoolean("godownManagementEnabled", false) &&
                saved.optBoolean("godownTransferEnabled", false)
        )
    }
    val savedGodownDefaults = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        saved.optJSONObject("godownDefaults")
    }
    var godownDefaultAllocationEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            savedGodownDefaults?.let {
                if (it.has("godownDefaultAllocationEnabled")) it.optBoolean("godownDefaultAllocationEnabled", true) else true
            } ?: true
        )
    }
    var defaultPurchaseGodownId by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(savedGodownDefaults?.optString("defaultPurchaseGodownId", "") ?: "")
    }
    var defaultSalesGodownId by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(savedGodownDefaults?.optString("defaultSalesGodownId", "") ?: "")
    }
    var godownAllocationMode by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(savedGodownDefaults?.optString("allocationMode", "SMART")?.ifBlank { "SMART" } ?: "SMART")
    }

    // Section 2: Taxes & GST Settings
    var targetFirmDropdownExpanded by remember { mutableStateOf(false) }
    var enableGstBilling by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.enableGstBilling) }
    var hsnEnforcement by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            if (saved.has("hsnEnforcement")) saved.optBoolean("hsnEnforcement", true)
            else saved.optBoolean("showHsnColumn", true)
        )
    }
    var autoInterIntraState by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            when {
                saved.has("autoInterIntraState") -> saved.optBoolean("autoInterIntraState", firmSettings.enablePosDetermination)
                saved.has("itemWiseTaxRate") -> saved.optBoolean("itemWiseTaxRate", firmSettings.enablePosDetermination)
                else -> firmSettings.enablePosDetermination
            }
        )
    }
    var enableRcm by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableRcm", false)) }
    var enableCess by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableCess", false)) }
    var compositionScheme by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.compositionScheme) }
    var defaultTaxSlab by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultTaxSlab", "18%")) }

    // Master Tax Rates
    var masterTaxRates by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(loadMasterTaxRates(context, firmSettings.firmKey, firmSettings))
    }

    // Dirty flag & Toast & Dialogs
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showSavedToast by remember { mutableStateOf(false) }
    var showAuditRegisterDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showEditMasterRatesDialog by remember { mutableStateOf(false) }
    var editNewSlabName by remember { mutableStateOf("") }
    var editNewSlabRate by remember { mutableStateOf("") }

    LaunchedEffect(showSavedToast) {
        if (showSavedToast) {
            delay(2800)
            showSavedToast = false
        }
    }

    fun persistAll(silent: Boolean = false) {
        val payload = JSONObject().apply {
            put("multiFirmEnabled", multiFirmEnabled)
            put("autoBackupEnabled", autoBackupEnabled)
            put("backupPath", backupPath)
            put("backupTreeUri", backupTreeUri)
            put("lastBackupLabel", lastBackupLabel)
            put("auditTrailEnabled", auditTrailEnabled)
            put("decimalPlaces", decimalPlaces)
            put("partyGstinMandatory", partyGstinMandatory)
            put("stopSaleNegativeStock", stopSaleNegativeStock)
            put("blockNewItems", blockNewItems)
            put("blockNewParties", blockNewParties)
            put("filterByUser", filterByUser)
            put("enableEstimates", enableEstimates)
            put("enableProforma", enableProforma)
            put("enableDeliveryChallan", enableDeliveryChallan)
            put("challanInSaleRegister", printAmountOnChallan)
            put("printAmountOnChallan", printAmountOnChallan)
            put("convertChallanToInvoice", challanGoodsReturn)
            put("challanGoodsReturn", challanGoodsReturn)
            put("enableSaleOrder", enableSaleOrder)
            put("enablePurchaseOrder", enablePurchaseOrder)
            put("godownManagementEnabled", godownManagementEnabled)
            put("godownTransferEnabled", godownManagementEnabled && godownTransferEnabled)
            put(
                "godownDefaults",
                JSONObject().apply {
                    put("defaultPurchaseGodownId", defaultPurchaseGodownId)
                    put("defaultSalesGodownId", defaultSalesGodownId)
                    put("allocationMode", godownAllocationMode)
                    put("godownDefaultAllocationEnabled", godownDefaultAllocationEnabled)
                }
            )
            put("targetGstFirm", activeCompany.name)
            put("enableGstBilling", enableGstBilling)
            put("showHsnColumn", hsnEnforcement)
            put("hsnEnforcement", hsnEnforcement)
            put("itemWiseTaxRate", autoInterIntraState)
            put("autoInterIntraState", autoInterIntraState)
            put("enableRcm", enableRcm)
            put("enableCess", enableCess)
            put("compositionScheme", compositionScheme)
            put("defaultTaxSlab", defaultTaxSlab)
            put("masterTaxRates", masterTaxRates.map { it.id }.toString())
            val fullRatesArr = JSONArray()
            masterTaxRates.forEach { r ->
                fullRatesArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("rate", r.rate)
                        put("name", r.name)
                        put("cgst", r.cgst)
                        put("sgst", r.sgst)
                        put("igst", r.igst)
                        put("isActive", r.isActive)
                        put("isStandard", r.isStandard)
                        put("description", r.description)
                    }
                )
            }
            put("masterTaxRatesFull", fullRatesArr)
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_GENERAL_TAXES, payload, firmSettings.firmKey)
        saveMasterTaxRates(context, firmSettings.firmKey, masterTaxRates)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                enableGstBilling = enableGstBilling,
                compositionScheme = compositionScheme,
                enablePosDetermination = autoInterIntraState,
                stopSaleOnNegativeStock = stopSaleNegativeStock,
                partyGstinMandatory = partyGstinMandatory,
                userManagementEnabled = userManagementEnabled,
                userFilterEnabled = if (userManagementEnabled) filterByUser else false,
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "taxSettings",
                    payload
                )
            )
        )
        hasUnsavedChanges = false
        if (!silent) {
            showSavedToast = true
            onShowFeedback("Settings & GST configurations updated successfully!")
        }
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            backupTreeUri = uri.toString()
            backupPath = formatBackupTreeDisplayPath(uri)
            persistAll(silent = true)
            onShowFeedback("Backup folder set to $backupPath")
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Slate50)) {
        Scaffold(
            containerColor = Slate50,
            topBar = {
                // Exact Sticky White Android Top App Bar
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Go Back",
                                        tint = Slate700,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Column {
                                    Text(
                                        text = "General & Taxes",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Slate900,
                                        lineHeight = 18.sp
                                    )
                                    Text(
                                        text = "Firm configuration, GST rules & app preferences",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 10.sp,
                                        color = Slate500,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Active Firm Pill Dropdown
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Slate50,
                                    border = BorderStroke(1.dp, Slate200),
                                    modifier = Modifier.clickable { firmPillMenuExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Emerald500)
                                        )
                                        Text(
                                            text = activeCompany.name.uppercase(),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = Slate800,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 82.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Switch Firm",
                                            tint = Slate400,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = firmPillMenuExpanded,
                                    onDismissRequest = { firmPillMenuExpanded = false }
                                ) {
                                    companies.forEachIndexed { idx, firm ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = firm.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (firm.name == activeCompany.name) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                firmPillMenuExpanded = false
                                                onSwitchCompany(idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = Slate200, thickness = 1.dp)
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
                    cancelTestTag = "general_taxes_cancel_btn",
                    saveTestTag = "general_taxes_save_changes_btn"
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ==================== 1. MULTI-FIRM MANAGEMENT ====================
                item(key = "section_firm") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Business,
                            iconBg = Brand50,
                            iconTint = Brand700,
                            title = "MULTI-FIRM MANAGEMENT",
                            subtitle = "Operate multiple business profiles & GSTINs",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Enabled",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = Slate600
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    GtCompactSwitch(
                                        checked = multiFirmEnabled,
                                        onCheckedChange = {
                                            multiFirmEnabled = it
                                            hasUnsavedChanges = true
                                        }
                                    )
                                }
                            }
                        )
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .alpha(if (multiFirmEnabled) 1f else 0.5f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val displayFirms = companies.ifEmpty { listOf(activeCompany) }
                            displayFirms.forEachIndexed { idx, firm ->
                                val isActive = firm.name == activeCompany.name
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isActive) Brand50.copy(alpha = 0.45f) else Color.White,
                                    border = BorderStroke(if (isActive) 1.6.dp else 1.dp, if (isActive) Brand700.copy(alpha = 0.8f) else Slate200),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                RadioButton(
                                                    selected = isActive,
                                                    onClick = {
                                                        if (!isActive) {
                                                            if (multiFirmEnabled) onSwitchCompany(idx)
                                                            else onShowFeedback("Enable Multi-Firm Support to switch firms")
                                                        }
                                                    },
                                                    enabled = multiFirmEnabled || isActive,
                                                    colors = RadioButtonDefaults.colors(selectedColor = Brand700, unselectedColor = Slate300),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Text(
                                                            text = firm.name.uppercase(),
                                                            fontFamily = InterFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp,
                                                            color = if (isActive) Slate900 else Slate800,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        GtMicroBadge(
                                                            text = if (isActive) "ACTIVE" else "SECONDARY",
                                                            bg = if (isActive) Brand700 else Slate100,
                                                            fg = if (isActive) Color.White else Slate600
                                                        )
                                                        if (isActive) {
                                                            GtMicroBadge(
                                                                text = if (compositionScheme) "Composition" else "Regular GST",
                                                                bg = Emerald100,
                                                                fg = Emerald800
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = "GSTIN: ${firm.gstin.ifBlank { "URP / Unregistered" }}",
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        color = Slate700
                                                    )
                                                    Text(
                                                        text = "${firm.state.ifBlank { "West Bengal" }} • Books Closing: 31 Mar 2027",
                                                        fontFamily = InterFontFamily,
                                                        fontSize = 10.sp,
                                                        color = Slate500
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            if (isActive) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.White,
                                                    border = BorderStroke(1.dp, Brand200),
                                                    modifier = Modifier.clickable { onOpenBusinessProfile() }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Person, null, tint = Brand700, modifier = Modifier.size(11.dp))
                                                        Text("Profile", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Brand700)
                                                    }
                                                }
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Slate100,
                                                    border = BorderStroke(1.dp, Slate200),
                                                    modifier = Modifier.clickable {
                                                        if (multiFirmEnabled) onSwitchCompany(idx)
                                                        else onShowFeedback("Enable Multi-Firm Support to switch firms")
                                                    }
                                                ) {
                                                    Text(
                                                        text = "Switch",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Slate700,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(8.dp))
                                        HorizontalDivider(color = Slate200.copy(alpha = 0.7f))
                                        Spacer(Modifier.height(6.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isActive) {
                                                    Icon(Icons.Rounded.CheckCircle, null, tint = Emerald600, modifier = Modifier.size(12.dp))
                                                    Text("Cloud Synced (Active)", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Emerald700)
                                                } else {
                                                    Text("Offline Ledger Ready", fontSize = 10.sp, color = Slate400)
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (isActive) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.clickable {
                                                            if (onSyncLanNow != null) {
                                                                onSyncLanNow()
                                                            } else {
                                                                onShowFeedback("Firm ledger synced with Host")
                                                            }
                                                        }
                                                    ) {
                                                        Icon(Icons.Rounded.Refresh, null, tint = Brand700, modifier = Modifier.size(11.dp))
                                                        Spacer(Modifier.width(2.dp))
                                                        Text("Sync", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Brand700)
                                                    }
                                                    Text("|", fontSize = 10.sp, color = Slate300)
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.clickable { onOpenBusinessProfile() }
                                                    ) {
                                                        Icon(Icons.Rounded.Edit, null, tint = Slate600, modifier = Modifier.size(11.dp))
                                                        Spacer(Modifier.width(2.dp))
                                                        Text("Edit", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                                    }
                                                } else {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.clickable {
                                                            onSwitchCompany(idx)
                                                            onOpenBusinessProfile()
                                                        }
                                                    ) {
                                                        Icon(Icons.Rounded.Edit, null, tint = Slate600, modifier = Modifier.size(11.dp))
                                                        Spacer(Modifier.width(2.dp))
                                                        Text("Edit", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                                    }
                                                    if (onDeleteCompany != null && companies.size > 1 && idx > 0 && firm.id != 0) {
                                                        Text("|", fontSize = 10.sp, color = Slate300)
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.clickable { onDeleteCompany(idx) }
                                                        ) {
                                                            Icon(Icons.Rounded.DeleteOutline, null, tint = Rose600, modifier = Modifier.size(11.dp))
                                                            Spacer(Modifier.width(2.dp))
                                                            Text("Delete", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Rose600)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Add New Firm + Add Another Firm 2-col row
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Brand50.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, Brand500),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (multiFirmEnabled) onOpenAddFirmProfile()
                                            else onShowFeedback("Enable Multi-Firm Support to add a new firm")
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.AddCircleOutline, null, tint = Brand700, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add New Firm", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Brand700)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Slate50,
                                    border = BorderStroke(1.dp, Slate200),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (multiFirmEnabled) onOpenAddFirmProfile()
                                            else onShowFeedback("Enable Multi-Firm Support to add another firm")
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Layers, null, tint = Slate500, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Another Firm", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Slate700)
                                    }
                                }
                            }
                        }
                    }
                }

                // ==================== 2. BACKUP & HISTORY ====================
                item(key = "section_backup") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Backup,
                            iconBg = Emerald50,
                            iconTint = Emerald700,
                            title = "BACKUP & HISTORY",
                            subtitle = "Automated PC snapshots & security logs",
                            trailing = {
                                GtCompactSwitch(
                                    checked = autoBackupEnabled,
                                    onCheckedChange = {
                                        autoBackupEnabled = it
                                        hasUnsavedChanges = true
                                    }
                                )
                            }
                        )
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Slate50,
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Last PC Backup:", fontSize = 10.sp, color = Slate500)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.Schedule, null, tint = Slate400, modifier = Modifier.size(11.dp))
                                            Text(lastBackupLabel, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Slate800)
                                        }
                                    }
                                    Text("PC BACKUP LOCATION", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Slate500)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Slate200),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(Icons.Rounded.Folder, null, tint = Amber500, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = backupPath,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    color = Slate700,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Brand50,
                                                border = BorderStroke(1.dp, Brand200),
                                                modifier = Modifier
                                                    .testTag("choose_backup_folder_button")
                                                    .clickable {
                                                        val initialUri = backupTreeUri
                                                            .takeIf { it.isNotBlank() }
                                                            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                                        val launched = runCatching {
                                                            backupFolderLauncher.launch(initialUri)
                                                            true
                                                        }.getOrDefault(false)
                                                        if (!launched) {
                                                            onShowFeedback("Unable to open folder picker on this device. Using Downloads/BUILDxGST_Backups/")
                                                        }
                                                    }
                                            ) {
                                                Text(
                                                    text = "Choose",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Brand700,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3-Column Action Tiles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GtActionTile(
                                    icon = Icons.Rounded.Description,
                                    iconTint = Brand700,
                                    title = "Local Backup",
                                    subtitle = "JSON / AES-256",
                                    subtitleColor = Emerald600,
                                    onClick = {
                                        if (onExportBackupJson != null || onExportEncryptedBackup != null) {
                                            exportBackupSourceDrive = false
                                            useEncryptionPassphrase = false
                                            exportPassphrase = ""
                                            exportPassphraseConfirm = ""
                                            showEncryptExportDialog = true
                                        } else {
                                            onShowFeedback("Backup exported to $backupPath")
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("local_backup_tile")
                                )
                                GtActionTile(
                                    icon = Icons.Rounded.Cloud,
                                    iconTint = Blue600,
                                    title = "Connect Drive",
                                    subtitle = "Backup & Upload",
                                    subtitleColor = Emerald600,
                                    onClick = {
                                        if (onExportBackupJson != null || onExportEncryptedBackup != null) {
                                            exportBackupSourceDrive = true
                                            useEncryptionPassphrase = false
                                            exportPassphrase = ""
                                            exportPassphraseConfirm = ""
                                            showEncryptExportDialog = true
                                        } else {
                                            onShowFeedback("Backup exported to $backupPath — share/upload to Google Drive")
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("drive_backup_tile")
                                )
                                GtActionTile(
                                    icon = Icons.Rounded.Restore,
                                    iconTint = Amber600,
                                    title = "Restore",
                                    subtitle = ".bxgbak / JSON",
                                    subtitleColor = Slate400,
                                    onClick = {
                                        if (onRestoreEncryptedBackup != null || onRestoreBackupJson != null) {
                                            restoreLauncher.launch(arrayOf("*/*"))
                                        } else {
                                            onShowFeedback("Select an encrypted .bxgbak or Backup JSON file to restore")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = Slate100)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        auditTrailEnabled = !auditTrailEnabled
                                        hasUnsavedChanges = true
                                    }
                                ) {
                                    Checkbox(
                                        checked = auditTrailEnabled,
                                        onCheckedChange = {
                                            auditTrailEnabled = it
                                            hasUnsavedChanges = true
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Brand700),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Audit Trail Active", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { showAuditRegisterDialog = true }
                                    ) {
                                        Text("View Register", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Brand700)
                                        Spacer(Modifier.width(2.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Brand700, modifier = Modifier.size(11.dp))
                                    }
                                    Text("|", fontSize = 10.sp, color = Slate300)
                                    Text(
                                        text = "Reset Settings",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Rose600,
                                        modifier = Modifier.clickable { showResetConfirmDialog = true }
                                    )
                                }
                            }
                        }
                    }
                }

                // ==================== 3. APPLICATION SETTINGS ====================
                item(key = "section_app") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Tune,
                            iconBg = Indigo50,
                            iconTint = Indigo700,
                            title = "APPLICATION SETTINGS",
                            subtitle = "Transaction controls & user restrictions"
                        )
                        Column {
                            // Amount Decimal Places (2 / 3 / 4 segmented)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("Amount Decimal Places", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                    Text("Specify decimal precision for rates and line totals", fontSize = 10.sp, color = Slate500)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Slate100,
                                    border = BorderStroke(1.dp, Slate200)
                                ) {
                                    Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        listOf("2", "3", "4").forEach { dec ->
                                            val sel = decimalPlaces == dec
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (sel) Color.White else Color.Transparent,
                                                shadowElevation = if (sel) 1.dp else 0.dp,
                                                modifier = Modifier.clickable {
                                                    decimalPlaces = dec
                                                    hasUnsavedChanges = true
                                                }
                                            ) {
                                                Text(
                                                    text = dec,
                                                    fontSize = 10.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (sel) Brand700 else Slate600,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Party GSTIN Field",
                                badgeText = "Mandatory",
                                badgeBg = Blue50,
                                badgeFg = Blue700,
                                badgeBorder = Blue200,
                                subtitle = "Show & enforce GSTIN input on customer/vendor master",
                                checked = partyGstinMandatory,
                                onCheckedChange = {
                                    partyGstinMandatory = it
                                    hasUnsavedChanges = true
                                }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Stop Sale on Negative Stock",
                                badgeText = "Strict",
                                badgeBg = Amber50,
                                badgeFg = Amber800,
                                badgeBorder = Amber200,
                                subtitle = "Prevent billing if physical item inventory is zero or negative",
                                checked = stopSaleNegativeStock,
                                onCheckedChange = {
                                    stopSaleNegativeStock = it
                                    hasUnsavedChanges = true
                                }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Block New Items from Txn Form",
                                subtitle = "Disallow staff from on-the-fly item creation during billing",
                                checked = blockNewItems,
                                onCheckedChange = {
                                    blockNewItems = it
                                    hasUnsavedChanges = true
                                }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Block New Parties from Txn Form",
                                subtitle = "Restrict party addition strictly to Masters Directory",
                                checked = blockNewParties,
                                onCheckedChange = {
                                    blockNewParties = it
                                    hasUnsavedChanges = true
                                }
                            )
                            HorizontalDivider(color = Slate100)
                            // Users & Staff Management Block
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Slate50.copy(alpha = 0.7f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("Users & Staff Management", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                            GtMicroBadge(
                                                text = if (userManagementEnabled) "ON" else "OFF",
                                                bg = if (userManagementEnabled) Emerald100 else Rose100,
                                                fg = if (userManagementEnabled) Emerald700 else Rose600
                                            )
                                        }
                                        Text(
                                            if (userManagementEnabled) "Sidebar menu visible • Staff roles active"
                                            else "Hidden from sidebar • Existing staff preserved",
                                            fontSize = 10.sp,
                                            color = Slate500
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GtCompactSwitch(
                                            checked = userManagementEnabled,
                                            enabled = canToggleUserManagement,
                                            onCheckedChange = { next ->
                                                if (!canToggleUserManagement) {
                                                    onShowFeedback("Only Owner / Admin can change Users & Staff Management status")
                                                } else {
                                                    userManagementEnabled = next
                                                    if (!next) filterByUser = false
                                                    if (onToggleUserManagement != null) {
                                                        onToggleUserManagement(next)
                                                    } else {
                                                        hasUnsavedChanges = true
                                                    }
                                                }
                                            }
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (userManagementEnabled) Color.White else Slate100,
                                            border = BorderStroke(1.dp, if (userManagementEnabled) Slate200 else Slate200.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .testTag("settings_open_users_page_btn")
                                                .clickable {
                                                    if (userManagementEnabled) {
                                                        onOpenUsersScreen()
                                                    } else {
                                                        onShowFeedback("Turn ON Users & Staff Management first to open USERS Page")
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "USERS Page",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (userManagementEnabled) Brand700 else Slate400
                                                )
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                    null,
                                                    tint = if (userManagementEnabled) Brand700 else Slate400,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = Slate200.copy(alpha = 0.7f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Enable \"Filter by User\" Option", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                        Text("Filter transaction lists and reports by specific staff/user", fontSize = 10.sp, color = Slate500)
                                    }
                                    GtCompactSwitch(
                                        checked = filterByUser,
                                        onCheckedChange = { enabled ->
                                            if (enabled && !userManagementEnabled) {
                                                onShowFeedback("Turn ON Users & Staff Management above before enabling User Filter")
                                            } else {
                                                filterByUser = enabled
                                                hasUnsavedChanges = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // ==================== 4. MORE TRANSACTIONS WORKFLOWS ====================
                item(key = "section_workflows") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.AccountTree,
                            iconBg = Teal50,
                            iconTint = Teal700,
                            title = "MORE TRANSACTIONS",
                            titleBadge = "Sidebar Linked",
                            titleBadgeBg = Teal100,
                            titleBadgeFg = Teal800,
                            subtitle = "Enable specialized sale & purchase order pipelines"
                        )
                        // Amber Info Banner
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Amber50)
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Info, null, tint = Amber700, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                            Text(
                                text = "Core Transactions Rule: Sale Invoices, Purchases, Credit Notes, and Debit Notes are permanent system workflows and cannot be disabled.",
                                fontSize = 10.sp,
                                color = Amber900,
                                lineHeight = 14.sp
                            )
                        }
                        HorizontalDivider(color = Amber200.copy(alpha = 0.7f))

                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("SALE — MORE TRANSACTIONS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            GtWorkflowRow("Estimates / Quotation", enableEstimates) {
                                enableEstimates = it; hasUnsavedChanges = true
                            }
                            GtWorkflowRow("Proforma Invoice", enableProforma) {
                                enableProforma = it; hasUnsavedChanges = true
                            }
                            // Delivery Challan with sub-options
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = enableDeliveryChallan,
                                                onCheckedChange = { enableDeliveryChallan = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = Brand700),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Delivery Challan", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
                                        }
                                        GtMicroBadge(
                                            text = if (enableDeliveryChallan) "Show" else "Hidden",
                                            bg = if (enableDeliveryChallan) Emerald50 else Slate100,
                                            fg = if (enableDeliveryChallan) Emerald700 else Rose500
                                        )
                                    }
                                    HorizontalDivider(color = Slate100)
                                    Column(modifier = Modifier.padding(start = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { challanGoodsReturn = !challanGoodsReturn; hasUnsavedChanges = true }
                                        ) {
                                            Checkbox(
                                                checked = challanGoodsReturn,
                                                onCheckedChange = { challanGoodsReturn = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = Brand700),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Goods return on Delivery Challan", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { printAmountOnChallan = !printAmountOnChallan; hasUnsavedChanges = true }
                                        ) {
                                            Checkbox(
                                                checked = printAmountOnChallan,
                                                onCheckedChange = { printAmountOnChallan = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = Brand700),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Print amount in Delivery Challan", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                        }
                                    }
                                }
                            }
                            GtWorkflowRow("Sale Order", enableSaleOrder) {
                                enableSaleOrder = it; hasUnsavedChanges = true
                            }

                            Spacer(Modifier.height(2.dp))
                            Text("PURCHASE — MORE TRANSACTIONS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            GtWorkflowRow("Purchase Order", enablePurchaseOrder) {
                                enablePurchaseOrder = it; hasUnsavedChanges = true
                            }
                        }
                    }
                }

                // ==================== 5. GODOWN MANAGEMENT & STOCK TRANSFER ====================
                item(key = "section_godowns") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Warehouse,
                            iconBg = if (godownManagementEnabled) Emerald50 else Amber50,
                            iconTint = if (godownManagementEnabled) Emerald700 else Amber700,
                            title = "GODOWN MANAGEMENT & STOCK TRANSFER",
                            titleBadge = if (godownManagementEnabled) "MULTI-GODOWN ON" else "SINGLE STOCK",
                            titleBadgeBg = if (godownManagementEnabled) Emerald100 else Slate100,
                            titleBadgeFg = if (godownManagementEnabled) Emerald800 else Slate600,
                            badgeBelowTitle = true,
                            subtitle = "Multi-warehouse stock tracking & inter-godown transfer",
                            trailing = {
                                GtCompactSwitch(
                                    checked = godownManagementEnabled,
                                    enabled = true,
                                    onCheckedChange = { enabled ->
                                        godownManagementEnabled = enabled
                                        if (!enabled) godownTransferEnabled = false
                                        hasUnsavedChanges = true
                                    }
                                )
                            }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Slate50.copy(alpha = 0.6f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, null, tint = Brand700, modifier = Modifier.size(16.dp))
                                    Column {
                                        Text("Stock Transfer Between Godowns", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
                                        Text(
                                            if (godownManagementEnabled) "Transfer workflows with Dispatch & Receive"
                                            else "Requires Godown Management ON first",
                                            fontSize = 9.sp,
                                            color = Slate500
                                        )
                                    }
                                }
                                GtCompactSwitch(
                                    checked = godownManagementEnabled && godownTransferEnabled,
                                    enabled = godownManagementEnabled,
                                    onCheckedChange = {
                                        godownTransferEnabled = godownManagementEnabled && it
                                        hasUnsavedChanges = true
                                    }
                                )
                            }

                            if (godownManagementEnabled) {
                                HorizontalDivider(color = Slate200.copy(alpha = 0.7f))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (godownDefaultAllocationEnabled) Color(0xFFF0FDF4) else Color(0xFFFFFBEB),
                                    border = BorderStroke(
                                        1.dp,
                                        if (godownDefaultAllocationEnabled) Color(0xFF86EFAC) else Color(0xFFFDE68A)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    "Godown Default & Allocation Settings",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Slate800
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = if (godownDefaultAllocationEnabled) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                                                ) {
                                                    Text(
                                                        text = if (godownDefaultAllocationEnabled) "ON" else "OFF",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (godownDefaultAllocationEnabled) Color(0xFF166534) else Color(0xFF92400E),
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (godownDefaultAllocationEnabled) {
                                                    "Default Purchase/Sales Godown & Sales Allocation Mode active"
                                                } else {
                                                    "Disabled: Manual per-row Godown selection in Purchase & Sales (saved values preserved)"
                                                },
                                                fontSize = 9.sp,
                                                color = Slate600,
                                                lineHeight = 13.sp
                                            )
                                        }
                                        GtCompactSwitch(
                                            checked = godownDefaultAllocationEnabled,
                                            enabled = true,
                                            onCheckedChange = {
                                                godownDefaultAllocationEnabled = it
                                                hasUnsavedChanges = true
                                            }
                                        )
                                    }
                                }
                                Text("GODOWN DEFAULTS & ALLOCATION MODE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (godownDefaultAllocationEnabled) Slate500 else Slate400)
                                val activeGodowns = godowns.filter { it.isActive && !it.isDeleted }
                                if (activeGodowns.isNotEmpty()) {
                                    Text("Default Purchase Godown", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = if (godownDefaultAllocationEnabled) Slate700 else Slate400)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilterChip(
                                            enabled = godownDefaultAllocationEnabled,
                                            selected = defaultPurchaseGodownId.isBlank(),
                                            onClick = { defaultPurchaseGodownId = ""; hasUnsavedChanges = true },
                                            label = { Text("Auto Primary", fontSize = 10.sp) }
                                        )
                                        activeGodowns.take(3).forEach { g ->
                                            FilterChip(
                                                enabled = godownDefaultAllocationEnabled,
                                                selected = defaultPurchaseGodownId == g.id,
                                                onClick = { defaultPurchaseGodownId = g.id; hasUnsavedChanges = true },
                                                label = { Text(g.name, fontSize = 10.sp, maxLines = 1) }
                                            )
                                        }
                                    }
                                    Text("Default Sales Godown", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = if (godownDefaultAllocationEnabled) Slate700 else Slate400)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilterChip(
                                            enabled = godownDefaultAllocationEnabled,
                                            selected = defaultSalesGodownId.isBlank(),
                                            onClick = { defaultSalesGodownId = ""; hasUnsavedChanges = true },
                                            label = { Text("Smart Auto", fontSize = 10.sp) }
                                        )
                                        activeGodowns.take(3).forEach { g ->
                                            FilterChip(
                                                enabled = godownDefaultAllocationEnabled,
                                                selected = defaultSalesGodownId == g.id,
                                                onClick = { defaultSalesGodownId = g.id; hasUnsavedChanges = true },
                                                label = { Text(g.name, fontSize = 10.sp, maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                                Text("Sales Allocation Mode", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = if (godownDefaultAllocationEnabled) Slate700 else Slate400)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("SMART" to "Smart", "MANUAL" to "Manual", "AUTO" to "Auto").forEach { (mode, lbl) ->
                                        FilterChip(
                                            enabled = godownDefaultAllocationEnabled,
                                            selected = godownAllocationMode == mode,
                                            onClick = { godownAllocationMode = mode; hasUnsavedChanges = true },
                                            label = { Text(lbl, fontSize = 10.sp) }
                                        )
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.Info, null, tint = Slate400, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                                    Text(
                                        text = "Single Central Stock mode is active. Historical godown balances & vouchers are safely preserved whenever Godown Management is OFF.",
                                        fontSize = 10.sp,
                                        color = Slate600,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 2 BANNER: TAXES & GST SETTINGS ====================
                item(key = "section_taxes_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Brand700,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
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
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Percent, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = Color.White.copy(alpha = 0.14f)) {
                                            Text("SECTION 2", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Brand200, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                        Text("TAXES & GST SETTINGS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Text("HSN codes, Place of Supply, Reverse Charge & Master Tariffs", fontSize = 10.sp, color = Brand100)
                                }
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = Emerald400) {
                                Text(
                                    text = "CBIC Compliant",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // ==================== 8A. TARGET GST BILLING FIRM ====================
                item(key = "section_target_firm") {
                    GtSectionCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Slate50)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("TARGET GST BILLING FIRM", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                Text("Select firm entity to apply the GST & tax rules below", fontSize = 10.sp, color = Slate500)
                            }
                            GtMicroBadge("Active Firm", Emerald50, Emerald700)
                        }
                        HorizontalDivider(color = Slate100)
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Billing Firm Entity", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate700)
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Slate300),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { targetFirmDropdownExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${activeCompany.name.uppercase()} (${activeCompany.gstin.ifBlank { "URP" }}) - ${activeCompany.state.ifBlank { "West Bengal" }}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Slate500, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = targetFirmDropdownExpanded,
                                    onDismissRequest = { targetFirmDropdownExpanded = false }
                                ) {
                                    companies.forEachIndexed { idx, firm ->
                                        DropdownMenuItem(
                                            text = { Text("${firm.name} (${firm.gstin.ifBlank { "URP" }})", fontSize = 12.sp) },
                                            onClick = {
                                                targetFirmDropdownExpanded = false
                                                onSwitchCompany(idx)
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("State Jurisdiction: ${activeCompany.state.ifBlank { "West Bengal" }}", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                Text("Filing: Monthly GSTR-1 & 3B", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                            }
                        }
                    }
                }

                // ==================== 8B. INVOICE TAX LINE & HSN CODES ====================
                item(key = "section_hsn") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Description,
                            iconBg = Brand50,
                            iconTint = Brand700,
                            title = "INVOICE TAX LINE & HSN CODES",
                            trailing = {
                                GtMicroBadge("3 Active Rules", Brand50, Brand700)
                            }
                        )
                        Column {
                            GtToggleRow(
                                title = "Enable GST on Invoices & Orders",
                                badgeText = "Core",
                                badgeBg = Emerald50,
                                badgeFg = Emerald700,
                                badgeBorder = Emerald200,
                                subtitle = "Calculate CGST, SGST, IGST tax columns automatically on sale/purchase",
                                checked = enableGstBilling,
                                onCheckedChange = { enableGstBilling = it; hasUnsavedChanges = true }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "HSN/SAC 6 & 8-digit Enforcement",
                                badgeText = "Mandate",
                                badgeBg = Amber50,
                                badgeFg = Amber800,
                                badgeBorder = Amber200,
                                subtitle = "Mandate valid HSN codes for businesses with turnover > ₹5 Crores",
                                checked = hsnEnforcement,
                                onCheckedChange = { hsnEnforcement = it; hasUnsavedChanges = true }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Inter/Intra State Determination",
                                subtitle = "Auto split IGST vs (CGST + SGST) based on Party Place of Supply",
                                checked = autoInterIntraState,
                                onCheckedChange = { autoInterIntraState = it; hasUnsavedChanges = true }
                            )
                        }
                    }
                }

                // ==================== 8C. SPECIAL TAX REGIMES & SURCHARGES ====================
                item(key = "section_special_tax") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Shield,
                            iconBg = Slate100,
                            iconTint = Slate700,
                            title = "SPECIAL TAX REGIMES & SURCHARGES",
                            trailing = { GtMicroBadge("Optional", Slate100, Slate600) }
                        )
                        Column {
                            GtToggleRow(
                                title = "Reverse Charge Mechanism (RCM)",
                                subtitle = "Enable RCM liability on purchases from unregistered vendors",
                                checked = enableRcm,
                                onCheckedChange = { enableRcm = it; hasUnsavedChanges = true }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Additional Cess / Compensation Cess",
                                subtitle = "Automobile, tobacco, aerated drinks & ad-valorem cess lines",
                                checked = enableCess,
                                onCheckedChange = { enableCess = it; hasUnsavedChanges = true }
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "Composition Scheme Mode",
                                subtitle = "Disable tax collection from buyers; issue Bill of Supply",
                                checked = compositionScheme,
                                onCheckedChange = { compositionScheme = it; hasUnsavedChanges = true }
                            )
                        }
                    }
                }

                // ==================== 8D. WITHHOLDING TAXES (TDS & TCS) ====================
                item(key = "section_tds_tcs") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.Gavel,
                            iconBg = Brand50,
                            iconTint = Brand700,
                            title = "WITHHOLDING TAXES (TDS & TCS)",
                            trailing = { GtMicroBadge("Upcoming", Amber50, Amber900) }
                        )
                        Column(modifier = Modifier.background(Slate50.copy(alpha = 0.5f))) {
                            GtToggleRow(
                                title = "TCS under GST (Section 52)",
                                badgeText = "Scheduled Next",
                                badgeBg = Slate200,
                                badgeFg = Slate700,
                                badgeBorder = Slate200,
                                subtitle = "Tax Collection at Source for E-commerce & marketplace sales",
                                checked = false,
                                enabled = false,
                                onCheckedChange = {}
                            )
                            HorizontalDivider(color = Slate100)
                            GtToggleRow(
                                title = "TDS Deduction Rules (Section 51)",
                                badgeText = "Scheduled Next",
                                badgeBg = Slate200,
                                badgeFg = Slate700,
                                badgeBorder = Slate200,
                                subtitle = "Deduction on contracts exceeding ₹2.5 Lakhs by PSUs/Govt",
                                checked = false,
                                enabled = false,
                                onCheckedChange = {}
                            )
                            HorizontalDivider(color = Slate100)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Slate50)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Planned statutory release: Q3 2026", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate500)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { onShowFeedback("TDS/TCS compliance module is scheduled for Q3 2026") }
                                ) {
                                    Text("Roadmap", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Brand700)
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand700, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                // ==================== 8E. MASTER TAX RATE TABLES ====================
                item(key = "section_master_rates") {
                    GtSectionCard {
                        GtCardHeader(
                            icon = Icons.Rounded.GridOn,
                            iconBg = Brand50,
                            iconTint = Brand700,
                            title = "MASTER TAX RATE TABLES",
                            subtitle = "Active tariff brackets for catalog items",
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Brand50,
                                    border = BorderStroke(1.dp, Brand200),
                                    modifier = Modifier.clickable { showEditMasterRatesDialog = true }
                                ) {
                                    Text(
                                        text = "Configure",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Brand700,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        )
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Active GST Tariff Brackets:", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate600)
                                Text("OFF / MANUAL: ALLOWED", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            }

                            // 4x2 Master Tax Rate Grid
                            val slabCards = listOf(
                                Triple("0%", "Exempt", false),
                                Triple("0.25%", "Precious", false),
                                Triple("5%", "Active", true),
                                Triple("12%", "Active", true),
                                Triple("18%", "Active", true),
                                Triple("28%", "Active", true),
                                Triple("0.1%", "Export", false),
                                Triple("1%", "Afford.", false)
                            )
                            slabCards.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { (rateLabel, tagLabel, highlighted) ->
                                        val isDefault = defaultTaxSlab == rateLabel
                                        val isBoldCard = highlighted || isDefault
                                        Box(modifier = Modifier.weight(1f)) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isBoldCard) Brand50.copy(alpha = 0.5f) else Color.White,
                                                border = BorderStroke(if (isBoldCard) 1.5.dp else 1.dp, if (isBoldCard) Brand700 else Slate200),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        defaultTaxSlab = rateLabel
                                                        hasUnsavedChanges = true
                                                    }
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = rateLabel,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isBoldCard) Brand700 else Slate900
                                                    )
                                                    Text(
                                                        text = tagLabel.uppercase(),
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isBoldCard) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = when {
                                                            rateLabel == "0%" -> Emerald700
                                                            isBoldCard -> Brand800
                                                            else -> Slate500
                                                        }
                                                    )
                                                }
                                            }
                                            if (isDefault) {
                                                Surface(
                                                    shape = RoundedCornerShape(3.dp),
                                                    color = Brand700,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 3.dp)
                                                ) {
                                                    Text(
                                                        text = "DEFAULT",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Slate50,
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Rounded.Check, null, tint = Emerald600, modifier = Modifier.size(13.dp))
                                        Text("Multi-Firm Configured", fontSize = 10.sp, color = Slate600)
                                    }
                                    Text(
                                        text = "Edit Master Rates >",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Brand700,
                                        modifier = Modifier.clickable { showEditMasterRatesDialog = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Dark Save Toast Overlay (matching HTML #save-toast)
        AnimatedVisibility(
            visible = showSavedToast,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Slate900,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Emerald400, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Settings & GST configurations updated successfully!",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Dialog 1: Audit Register
    if (showAuditRegisterDialog) {
        AlertDialog(
            onDismissRequest = { showAuditRegisterDialog = false },
            containerColor = Color.White,
            title = { Text("Audit Trail Register", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Firm: ${activeCompany.name}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
                    Text("Audit Trail Status: ${if (auditTrailEnabled) "ACTIVE" else "PAUSED"}", fontSize = 12.sp, color = Slate600)
                    Text("All voucher creations, edits, deletions, and tax setting changes are logged in Room & synced with Host SQLite.", fontSize = 12.sp, color = Slate500)
                }
            },
            confirmButton = {
                Button(onClick = { showAuditRegisterDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Brand700)) {
                    Text("Close")
                }
            }
        )
    }

    // Dialog 2: Reset Settings Confirmation
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = Color.White,
            title = { Text("Reset General & Tax Settings?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = { Text("This restores default decimal precision (2), GST billing (ON), and transaction workflow toggles for this firm.", fontSize = 12.sp, color = Slate600) },
            confirmButton = {
                Button(
                    onClick = {
                        multiFirmEnabled = true
                        autoBackupEnabled = true
                        backupPath = "Downloads/BUILDxGST_Backups/"
                        backupTreeUri = ""
                        lastBackupLabel = "Reset to Defaults"
                        auditTrailEnabled = true
                        decimalPlaces = "2"
                        partyGstinMandatory = true
                        stopSaleNegativeStock = true
                        blockNewItems = false
                        blockNewParties = false
                        filterByUser = false
                        enableEstimates = true
                        enableProforma = true
                        enableDeliveryChallan = true
                        challanGoodsReturn = true
                        printAmountOnChallan = false
                        enableSaleOrder = false
                        enablePurchaseOrder = true
                        enableGstBilling = true
                        hsnEnforcement = true
                        autoInterIntraState = true
                        enableRcm = false
                        enableCess = false
                        compositionScheme = false
                        defaultTaxSlab = "18%"
                        masterTaxRates = DEFAULT_MASTER_TAX_RATES
                        showResetConfirmDialog = false
                        persistAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose600)
                ) { Text("Reset Defaults") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog 3: Configure Master Tax Rates
    if (showEditMasterRatesDialog) {
        AlertDialog(
            onDismissRequest = { showEditMasterRatesDialog = false },
            containerColor = Color.White,
            title = { Text("Configure Master Tax Rates", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    masterTaxRates.forEachIndexed { idx, rate ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(rate.name, fontSize = 12.sp, color = Slate800, modifier = Modifier.weight(1f))
                            Checkbox(
                                checked = rate.isActive,
                                onCheckedChange = { checked ->
                                    masterTaxRates = masterTaxRates.toMutableList().also { list ->
                                        list[idx] = rate.copy(isActive = checked)
                                    }
                                    hasUnsavedChanges = true
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Brand700),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Slate200)
                    OutlinedTextField(
                        value = editNewSlabName,
                        onValueChange = { editNewSlabName = it },
                        label = { Text("Custom Slab Label", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNewSlabRate,
                        onValueChange = { editNewSlabRate = it },
                        label = { Text("GST % (e.g. 3)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = editNewSlabRate.trim().toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0 && editNewSlabName.isNotBlank()) {
                            masterTaxRates = masterTaxRates + MasterTaxRate(
                                id = "rate-custom-${System.currentTimeMillis()}",
                                rate = parsed,
                                name = editNewSlabName.trim(),
                                cgst = parsed / 2.0,
                                sgst = parsed / 2.0,
                                igst = parsed,
                                isActive = true
                            )
                            editNewSlabName = ""
                            editNewSlabRate = ""
                            hasUnsavedChanges = true
                        }
                        showEditMasterRatesDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand700)
                ) { Text("Done") }
            }
        )
    }

    // Dialog 4: Create Backup (1-tap JSON default, optional AES-256 password encryption)
    if (showEncryptExportDialog) {
        val passphraseTooShort = exportPassphrase.length < 6
        val passphraseMismatch = exportPassphrase != exportPassphraseConfirm
        val canExport = !useEncryptionPassphrase || (!passphraseTooShort && !passphraseMismatch)
        AlertDialog(
            onDismissRequest = {
                showEncryptExportDialog = false
                useEncryptionPassphrase = false
                exportPassphrase = ""
                exportPassphraseConfirm = ""
            },
            containerColor = Color.White,
            title = {
                Text(
                    if (exportBackupSourceDrive) "Cloud / Drive Backup" else "Create Backup",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = "Backup folder", tint = Amber500, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SAVING TO", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Slate500)
                                Text(
                                    text = backupPath,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = Slate800,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = if (useEncryptionPassphrase) {
                            "Protected with AES-256-GCM encryption (.bxgbak). Remember this passphrase — it is required to restore."
                        } else if (exportBackupSourceDrive) {
                            "Creates a ready-to-upload JSON backup in your chosen folder so you can upload or sync it to Google Drive."
                        } else {
                            "Creates a complete JSON backup (parties, items, vouchers & settings) immediately without a password."
                        },
                        fontSize = 12.sp,
                        color = Slate600
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (useEncryptionPassphrase) Brand50 else Slate50,
                        border = BorderStroke(1.dp, if (useEncryptionPassphrase) Brand200 else Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    useEncryptionPassphrase = !useEncryptionPassphrase
                                    if (!useEncryptionPassphrase) {
                                        exportPassphrase = ""
                                        exportPassphraseConfirm = ""
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Password Protect (Optional)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Slate900
                                )
                                Text(
                                    text = "Encrypt with AES-256 (.bxgbak)",
                                    fontSize = 10.sp,
                                    color = Slate500
                                )
                            }
                            Switch(
                                checked = useEncryptionPassphrase,
                                onCheckedChange = { checked ->
                                    useEncryptionPassphrase = checked
                                    if (!checked) {
                                        exportPassphrase = ""
                                        exportPassphraseConfirm = ""
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Brand700
                                ),
                                modifier = Modifier.testTag("backup_encrypt_toggle")
                            )
                        }
                    }

                    AnimatedVisibility(visible = useEncryptionPassphrase) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = exportPassphrase,
                                onValueChange = { exportPassphrase = it },
                                label = { Text("Backup Passphrase (min 6 chars)", fontSize = 12.sp) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("encrypted_backup_passphrase_input")
                            )
                            OutlinedTextField(
                                value = exportPassphraseConfirm,
                                onValueChange = { exportPassphraseConfirm = it },
                                label = { Text("Confirm Passphrase", fontSize = 12.sp) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                isError = exportPassphraseConfirm.isNotEmpty() && passphraseMismatch,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("encrypted_backup_passphrase_confirm_input")
                            )
                            if (exportPassphraseConfirm.isNotEmpty() && passphraseMismatch) {
                                Text("Passphrases do not match.", fontSize = 11.sp, color = Rose600)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canExport,
                    onClick = {
                        val encrypt = useEncryptionPassphrase
                        val phrase = exportPassphrase
                        showEncryptExportDialog = false
                        useEncryptionPassphrase = false
                        exportPassphrase = ""
                        exportPassphraseConfirm = ""
                        lastBackupLabel = when {
                            encrypt && exportBackupSourceDrive -> "Just now • Encrypted Cloud"
                            encrypt -> "Just now • AES-256 .bxgbak"
                            exportBackupSourceDrive -> "Just now • Drive JSON"
                            else -> "Just now • Backup JSON"
                        }
                        persistAll(silent = true)
                        if (encrypt && onExportEncryptedBackup != null) {
                            onExportEncryptedBackup(phrase)
                        } else if (onExportBackupJson != null) {
                            onExportBackupJson()
                        } else if (onExportEncryptedBackup != null) {
                            onExportEncryptedBackup("")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand700),
                    modifier = Modifier.testTag("confirm_encrypted_backup_export_button")
                ) {
                    Text(if (useEncryptionPassphrase) "Encrypt & Backup" else "Backup Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEncryptExportDialog = false
                        useEncryptionPassphrase = false
                        exportPassphrase = ""
                        exportPassphraseConfirm = ""
                    }
                ) { Text("Cancel") }
            }
        )
    }

    // Dialog 5: Encrypted Backup Restore Passphrase
    val pendingBytes = pendingEncryptedRestoreBytes
    if (pendingBytes != null) {
        AlertDialog(
            onDismissRequest = {
                pendingEncryptedRestoreBytes = null
                restorePassphrase = ""
            },
            containerColor = Color.White,
            title = { Text("Decrypt & Restore Backup", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This backup archive is AES-256-GCM encrypted. Enter the passphrase used when it was exported.",
                        fontSize = 12.sp,
                        color = Slate600
                    )
                    OutlinedTextField(
                        value = restorePassphrase,
                        onValueChange = { restorePassphrase = it },
                        label = { Text("Backup Passphrase", fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_backup_passphrase_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restorePassphrase.isNotEmpty(),
                    onClick = {
                        val phrase = restorePassphrase
                        pendingEncryptedRestoreBytes = null
                        restorePassphrase = ""
                        onRestoreEncryptedBackup?.invoke(pendingBytes, phrase)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand700),
                    modifier = Modifier.testTag("confirm_encrypted_backup_restore_button")
                ) { Text("Decrypt & Restore") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingEncryptedRestoreBytes = null
                        restorePassphrase = ""
                    }
                ) { Text("Cancel") }
            }
        )
    }
}

private fun formatBackupTreeDisplayPath(treeUri: Uri): String {
    return runCatching {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        when {
            docId.startsWith("primary:", ignoreCase = true) -> {
                val rel = docId.substringAfter(":").trim('/')
                if (rel.isEmpty()) "Internal Storage/" else "$rel/"
            }
            docId.contains(":") -> {
                val vol = docId.substringBefore(":")
                val rel = docId.substringAfter(":").trim('/')
                if (rel.isEmpty()) "$vol/" else "$vol/$rel/"
            }
            else -> docId.trim('/').ifBlank { "Selected Folder" } + "/"
        }
    }.getOrElse { treeUri.lastPathSegment?.ifBlank { "Selected Folder" } ?: "Selected Folder" }
}

@Composable
private fun GtSectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun GtCardHeader(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    titleBadge: String? = null,
    titleBadgeBg: Color = Teal100,
    titleBadgeFg: Color = Teal800,
    badgeBelowTitle: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Slate50, Color.White)))
                .padding(10.dp),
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
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(14.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (badgeBelowTitle) {
                        Text(
                            text = title,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = Slate900
                        )
                        if (titleBadge != null) {
                            GtMicroBadge(titleBadge, titleBadgeBg, titleBadgeFg)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = title,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Slate900,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (titleBadge != null) {
                                GtMicroBadge(titleBadge, titleBadgeBg, titleBadgeFg)
                            }
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = Slate500
                        )
                    }
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(6.dp))
                trailing()
            }
        }
        HorizontalDivider(color = Slate100)
    }
}

@Composable
private fun GtMicroBadge(
    text: String,
    bg: Color,
    fg: Color,
    border: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bg,
        border = border?.let { BorderStroke(0.8.dp, it) }
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun GtCompactSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Brand700,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Slate300,
            uncheckedBorderColor = Color.Transparent,
            disabledCheckedTrackColor = Slate200,
            disabledUncheckedTrackColor = Slate200,
            disabledUncheckedThumbColor = Slate400
        ),
        modifier = Modifier
            .scale(0.76f)
            .height(24.dp)
    )
}

@Composable
private fun GtToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    badgeText: String? = null,
    badgeBg: Color = Blue50,
    badgeFg: Color = Blue700,
    badgeBorder: Color? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                if (badgeText != null) {
                    GtMicroBadge(badgeText, badgeBg, badgeFg, badgeBorder)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 10.sp, color = Slate500, lineHeight = 14.sp)
        }
        GtCompactSwitch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GtActionTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    subtitleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(3.dp))
            Text(title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate800, textAlign = TextAlign.Center, maxLines = 1)
            Text(subtitle, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = subtitleColor, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun GtWorkflowRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(checkedColor = Brand700),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
            }
            if (checked) {
                Text("Visible in Menu", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Slate500)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Rounded.VisibilityOff, null, tint = Rose500, modifier = Modifier.size(11.dp))
                    Text("Hidden", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = Rose500)
                }
            }
        }
    }
}
