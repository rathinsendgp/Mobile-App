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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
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

private const val PREF_KEY_ITEM = "item_settings"

private val ItmPageBg = Color(0xFFF8FAFC)
private val ItmSlate900 = Color(0xFF0F172A)
private val ItmSlate700 = Color(0xFF334155)
private val ItmSlate500 = Color(0xFF64748B)
private val ItmSlate400 = Color(0xFF94A3B8)
private val ItmSlate200 = Color(0xFFE2E8F0)
private val ItmSlate100 = Color(0xFFF1F5F9)
private val ItmBlue600 = Color(0xFF2563EB)
private val ItmBlue700 = Color(0xFF1D4ED8)
private val ItmBlue50 = Color(0xFFEFF6FF)
private val ItmBlue200 = Color(0xFFBFDBFE)
private val ItmEmerald600 = Color(0xFF059669)
private val ItmEmerald700 = Color(0xFF047857)
private val ItmEmerald500 = Color(0xFF10B981)
private val ItmEmerald50 = Color(0xFFECFDF5)
private val ItmEmerald200 = Color(0xFFA7F3D0)
private val ItmAmber700 = Color(0xFFB45309)
private val ItmAmber600 = Color(0xFFD97706)
private val ItmAmber500 = Color(0xFFF59E0B)
private val ItmAmber50 = Color(0xFFFFFBEB)
private val ItmAmber200 = Color(0xFFFDE68A)
private val ItmIndigo700 = Color(0xFF4338CA)
private val ItmIndigo600 = Color(0xFF4F46E5)
private val ItmIndigo50 = Color(0xFFEEF2FF)
private val ItmIndigo200 = Color(0xFFC7D2FE)
private val ItmPurple700 = Color(0xFF7E22CE)
private val ItmPurple50 = Color(0xFFFAF5FF)
private val ItmPurple200 = Color(0xFFE9D5FF)

@Immutable
private data class ItemCustomAttribute(
    val id: String,
    val name: String,
    val type: String,
    val enabled: Boolean,
    val printOnTaxInvoice: Boolean
)

private fun defaultItemCategories(): List<String> = listOf(
    "General",
    "Cosmetics & Skin Care",
    "FMCG & Grocery",
    "Electronics",
    "Pharma & Wellness",
    "Hardware"
)

private fun defaultItemAttributes(): List<ItemCustomAttribute> = listOf(
    ItemCustomAttribute("a1", "Brand / Manufacturer", "TEXT", true, true),
    ItemCustomAttribute("a2", "Shelf / Bin Location", "LOCATION", true, false),
    ItemCustomAttribute("a3", "Color / Variant", "TAG", false, true)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsItemScreen(
    companyName: String,
    gstin: String,
    totalItemsCount: Int,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_ITEM, firmSettings, "itemSettings")
    }

    // Section 1: Item Core Settings
    var enableItemModule by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("enableItemModule", true)) }
    var sellingType by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            when (saved.optString("sellingType", "Both")) {
                "Products Only" -> "Products Only"
                "Services Only" -> "Services Only"
                else -> "Both"
            }
        )
    }
    var barcodeScanEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("barcodeScanEnabled", true)) }
    var lowStockWarning by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("lowStockWarning", true)) }
    var partyWiseRate by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("partyWiseRate", true)) }
    var includeDescription by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("includeDescription", true)) }
    var itemDiscountEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("itemDiscountEnabled", true)) }
    var updateSalePriceFromTxn by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("updateSalePriceFromTxn", false)) }
    var defaultUom by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultUom", "PCS")) }
    var qtyDecimals by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("qtyDecimals", "2")) }

    var categories by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optJSONArray("categories")?.let { arr ->
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            }?.takeIf { it.isNotEmpty() } ?: defaultItemCategories()
        )
    }

    // Section 2: Tracking & Batch Engine
    var mrpEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("mrpEnabled", true)) }
    var mrpLabel by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("mrpLabel", "Maximum Retail Price (MRP)")) }
    var purchasePriceEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("purchasePriceEnabled", true)) }
    var purchasePriceLabel by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("purchasePriceLabel", "Purchase Rate / Unit")) }

    var trackBatchNo by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("trackBatchNo", true)) }
    var trackMfgDate by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("trackMfgDate", true)) }
    var trackModelNo by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("trackModelNo", false)) }
    var trackSizeColor by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("trackSizeColor", false)) }

    var trackExpiryDate by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("trackExpiryDate", true)) }
    var expiryDateFormat by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("expiryDateFormat", "DD/MM/YYYY")) }
    var expiryAlertsLock by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("expiryAlertsLock", true)) }
    var expiryAlertDays by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("expiryAlertDays", "30")) }

    var serialImeiEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("serialImeiEnabled", false)) }
    var serialImeiLabel by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("serialImeiLabel", "IMEI / Serial Number")) }

    // Section 3: Custom Item Attributes
    var attributes by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optJSONArray("attributes")?.let { arr ->
                List(arr.length()) { idx ->
                    val o = arr.optJSONObject(idx)
                    ItemCustomAttribute(
                        id = o?.optString("id", "a${idx + 1}") ?: "a${idx + 1}",
                        name = o?.optString("name", "Attribute ${idx + 1}") ?: "Attribute ${idx + 1}",
                        type = o?.optString("type", "TEXT") ?: "TEXT",
                        enabled = o?.optBoolean("enabled", true) ?: true,
                        printOnTaxInvoice = o?.optBoolean("printOnTaxInvoice", false) ?: false
                    )
                }
            }?.takeIf { it.isNotEmpty() } ?: defaultItemAttributes()
        )
    }

    var showCategoriesDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showAddAttrDialog by remember { mutableStateOf(false) }
    var newAttrName by remember { mutableStateOf("") }
    var newAttrType by remember { mutableStateOf("TEXT") }
    var newAttrPrint by remember { mutableStateOf(true) }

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

    fun persistAll(feedback: String = "Item settings saved for $companyName") {
        val obj = JSONObject().apply {
            put("enableItemModule", enableItemModule)
            put("sellingType", sellingType)
            put("barcodeScanEnabled", barcodeScanEnabled)
            put("lowStockWarning", lowStockWarning)
            put("partyWiseRate", partyWiseRate)
            put("includeDescription", includeDescription)
            put("itemDiscountEnabled", itemDiscountEnabled)
            put("updateSalePriceFromTxn", updateSalePriceFromTxn)
            put("defaultUom", defaultUom)
            put("qtyDecimals", qtyDecimals)
            put("categories", JSONArray(categories))
            put("mrpEnabled", mrpEnabled)
            put("mrpLabel", mrpLabel)
            put("purchasePriceEnabled", purchasePriceEnabled)
            put("purchasePriceLabel", purchasePriceLabel)
            put("trackBatchNo", trackBatchNo)
            put("trackMfgDate", trackMfgDate)
            put("trackModelNo", trackModelNo)
            put("trackSizeColor", trackSizeColor)
            put("trackExpiryDate", trackExpiryDate)
            put("expiryDateFormat", expiryDateFormat)
            put("expiryAlertsLock", expiryAlertsLock)
            put("expiryAlertDays", expiryAlertDays)
            put("serialImeiEnabled", serialImeiEnabled)
            put("serialImeiLabel", serialImeiLabel)
            put("attributes", JSONArray().apply {
                attributes.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("type", a.type)
                        put("enabled", a.enabled)
                        put("printOnTaxInvoice", a.printOnTaxInvoice)
                    })
                }
            })
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_ITEM, obj, firmSettings.firmKey)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "itemSettings",
                    obj
                ),
                updatedAt = System.currentTimeMillis()
            )
        )
        hasUnsavedChanges = false
        showToast(feedback)
    }

    Box(modifier = Modifier.fillMaxSize().background(ItmPageBg)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_item_screen"),
            containerColor = ItmPageBg,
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
                                color = ItmSlate100,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable { onBack() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = ItmSlate700,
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
                                        text = "Item Settings",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = ItmSlate900
                                    )
                                    ItmPillBadge("MASTER", ItmBlue50, ItmBlue700, ItmBlue200)
                                }
                                Text(
                                    text = "Inventory catalog, batch tracking & custom attributes",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = ItmSlate500,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ItmSlate100,
                                border = BorderStroke(1.dp, ItmSlate200)
                            ) {
                                Text(
                                    text = "${companyName.take(10)} • $totalItemsCount",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = ItmSlate700,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = ItmSlate200)
                    }
                }
            },
            bottomBar = {
                Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        HorizontalDivider(color = ItmSlate200)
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
                                        .background(if (hasUnsavedChanges) ItmAmber500 else ItmEmerald500)
                                )
                                Text(
                                    text = if (hasUnsavedChanges) "Unsaved changes" else "All changes saved",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = ItmSlate900
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ItmSlate200),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        "Cancel",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = ItmSlate700
                                    )
                                }
                                Button(
                                    onClick = { persistAll() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ItmBlue600),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        "Save Changes",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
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
                // SECTION 1: ITEM CORE SETTINGS
                item {
                    ItmSectionCard(
                        number = "1",
                        numberBg = ItmBlue600,
                        title = "ITEM CORE SETTINGS",
                        pillText = if (enableItemModule) "Active" else "Paused",
                        pillBg = if (enableItemModule) ItmEmerald50 else ItmSlate100,
                        pillFg = if (enableItemModule) ItmEmerald700 else ItmSlate500,
                        pillBorder = if (enableItemModule) ItmEmerald200 else ItmSlate200
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(ItmSlate100.copy(alpha = 0.7f))
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Enable Item Module",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = ItmSlate900
                                )
                                ItmPillBadge("Core", ItmBlue50, ItmBlue700, ItmBlue200)
                            }
                            Switch(
                                checked = enableItemModule,
                                onCheckedChange = {
                                    enableItemModule = it
                                    hasUnsavedChanges = true
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = ItmBlue600
                                )
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Column(modifier = Modifier.alpha(if (enableItemModule) 1f else 0.5f)) {
                            Text(
                                text = "What do you sell?",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = ItmSlate700
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ItmSlate100)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                listOf("Products Only", "Services Only", "Both").forEach { option ->
                                    val selected = sellingType == option
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) Color.White else Color.Transparent)
                                            .border(
                                                width = if (selected) 1.dp else 0.dp,
                                                color = if (selected) ItmBlue200 else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable(enabled = enableItemModule) {
                                                sellingType = option
                                                hasUnsavedChanges = true
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = option,
                                            fontFamily = InterFontFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (selected) ItmBlue700 else ItmSlate500,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ItmCheckboxRow("Barcode Scanning Support", barcodeScanEnabled, enableItemModule) {
                                    barcodeScanEnabled = it; hasUnsavedChanges = true
                                }
                                ItmCheckboxRow(
                                    label = "Show Low Stock Warning Dialog",
                                    checked = lowStockWarning,
                                    enabled = enableItemModule,
                                    badge = "Alert",
                                    badgeBg = ItmAmber50,
                                    badgeFg = ItmAmber700,
                                    badgeBorder = ItmAmber200
                                ) { lowStockWarning = it; hasUnsavedChanges = true }
                                ItmCheckboxRow("Party Wise Custom Item Rate", partyWiseRate, enableItemModule) {
                                    partyWiseRate = it; hasUnsavedChanges = true
                                }
                                ItmCheckboxRow("Include Item Description Field", includeDescription, enableItemModule) {
                                    includeDescription = it; hasUnsavedChanges = true
                                }
                                ItmCheckboxRow("Item Discount", itemDiscountEnabled, enableItemModule) {
                                    itemDiscountEnabled = it; hasUnsavedChanges = true
                                }
                                ItmCheckboxRow("Update Sale Price from Transaction", updateSalePriceFromTxn, enableItemModule) {
                                    updateSalePriceFromTxn = it; hasUnsavedChanges = true
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ItmDropdownBox(
                                    label = "Default Unit (UOM)",
                                    selected = defaultUom,
                                    options = listOf("PCS", "BOX", "KG", "LTR", "MTR", "NOS", "BAG", "PAC"),
                                    modifier = Modifier.weight(1f),
                                    onSelect = { defaultUom = it; hasUnsavedChanges = true }
                                )
                                ItmDropdownBox(
                                    label = "Quantity Decimals",
                                    selected = qtyDecimals,
                                    options = listOf("0", "2", "3", "4"),
                                    modifier = Modifier.weight(1f),
                                    onSelect = { qtyDecimals = it; hasUnsavedChanges = true }
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = ItmSlate100,
                                border = BorderStroke(1.dp, ItmSlate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCategoriesDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = ItmBlue600,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Item Categories",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = ItmSlate900
                                            )
                                            Text(
                                                text = "${categories.size} categories configured",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.sp,
                                                color = ItmSlate500
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Manage Categories",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = ItmBlue700
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = ItmBlue700,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 2: TRACKING & BATCH ENGINE
                item {
                    ItmSectionCard(
                        number = "2",
                        numberBg = ItmAmber600,
                        title = "TRACKING & BATCH ENGINE",
                        pillText = "Traceability",
                        pillBg = ItmAmber50,
                        pillFg = ItmAmber700,
                        pillBorder = ItmAmber200
                    ) {
                        Text(
                            text = "Pricing Master Fields",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ItmSlate700
                        )
                        Spacer(Modifier.height(6.dp))
                        ItmEditableFieldCard(
                            checked = mrpEnabled,
                            onCheckedChange = { mrpEnabled = it; hasUnsavedChanges = true },
                            title = "MRP",
                            value = mrpLabel,
                            onValueChange = { mrpLabel = it; hasUnsavedChanges = true }
                        )
                        Spacer(Modifier.height(8.dp))
                        ItmEditableFieldCard(
                            checked = purchasePriceEnabled,
                            onCheckedChange = { purchasePriceEnabled = it; hasUnsavedChanges = true },
                            title = "Purchase Price",
                            value = purchasePriceLabel,
                            onValueChange = { purchasePriceLabel = it; hasUnsavedChanges = true }
                        )

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Batch & Item Tracking Controls",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ItmSlate700
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ItmCompactCheckChip("Batch No.", trackBatchNo, Modifier.weight(1f)) {
                                trackBatchNo = it; hasUnsavedChanges = true
                            }
                            ItmCompactCheckChip("Mfg. Date", trackMfgDate, Modifier.weight(1f)) {
                                trackMfgDate = it; hasUnsavedChanges = true
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ItmCompactCheckChip("Model No.", trackModelNo, Modifier.weight(1f)) {
                                trackModelNo = it; hasUnsavedChanges = true
                            }
                            ItmCompactCheckChip("Size / Color", trackSizeColor, Modifier.weight(1f)) {
                                trackSizeColor = it; hasUnsavedChanges = true
                            }
                        }

                        // Amber Expiry Date Box
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ItmAmber50,
                            border = BorderStroke(1.dp, ItmAmber200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            trackExpiryDate = !trackExpiryDate
                                            hasUnsavedChanges = true
                                        }
                                    ) {
                                        Checkbox(
                                            checked = trackExpiryDate,
                                            onCheckedChange = {
                                                trackExpiryDate = it
                                                hasUnsavedChanges = true
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = ItmAmber600),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "Expiry Date (Exp. Date)",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = ItmAmber700
                                        )
                                    }
                                    ItmDropdownCompact(
                                        selected = expiryDateFormat,
                                        options = listOf("DD/MM/YYYY", "MM/YYYY", "YYYY-MM-DD"),
                                        onSelect = { expiryDateFormat = it; hasUnsavedChanges = true }
                                    )
                                }

                                if (trackExpiryDate) {
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = ItmAmber200)
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            expiryAlertsLock = !expiryAlertsLock
                                            hasUnsavedChanges = true
                                        }
                                    ) {
                                        Checkbox(
                                            checked = expiryAlertsLock,
                                            onCheckedChange = {
                                                expiryAlertsLock = it
                                                hasUnsavedChanges = true
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = ItmAmber600),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "Enable Expiry Alerts & Batch Lock",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = ItmSlate900
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Alert Before:",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = ItmSlate700
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White)
                                                .border(1.dp, ItmAmber200, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            BasicTextField(
                                                value = expiryAlertDays,
                                                onValueChange = {
                                                    expiryAlertDays = it.filter { c -> c.isDigit() }.take(3)
                                                    hasUnsavedChanges = true
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                textStyle = TextStyle(
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = ItmSlate900
                                                ),
                                                cursorBrush = SolidColor(ItmAmber600)
                                            )
                                        }
                                        Text(
                                            text = "Days",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = ItmSlate700
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("7", "15", "30", "60", "90").forEach { d ->
                                            val active = expiryAlertDays == d
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (active) ItmAmber600 else Color.White,
                                                border = BorderStroke(1.dp, if (active) ItmAmber600 else ItmAmber200),
                                                modifier = Modifier.clickable {
                                                    expiryAlertDays = d
                                                    hasUnsavedChanges = true
                                                }
                                            ) {
                                                Text(
                                                    text = "${d}D",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = if (active) Color.White else ItmAmber700,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Serial / IMEI Tracking
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ItmSlate100.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, ItmSlate200),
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
                                        modifier = Modifier.clickable {
                                            serialImeiEnabled = !serialImeiEnabled
                                            hasUnsavedChanges = true
                                        }
                                    ) {
                                        Checkbox(
                                            checked = serialImeiEnabled,
                                            onCheckedChange = {
                                                serialImeiEnabled = it
                                                hasUnsavedChanges = true
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = ItmPurple700),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "Serial / IMEI Tracking",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = ItmSlate900
                                        )
                                    }
                                    ItmPillBadge("Electronics / Mobile", ItmPurple50, ItmPurple700, ItmPurple200)
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = "Field Label",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = ItmSlate500
                                )
                                Spacer(Modifier.height(3.dp))
                                ItmSimpleInput(
                                    value = serialImeiLabel,
                                    onValueChange = { serialImeiLabel = it; hasUnsavedChanges = true },
                                    placeholder = "IMEI / Serial Number"
                                )
                            }
                        }
                    }
                }

                // SECTION 3: CUSTOM ITEM ATTRIBUTES
                item {
                    ItmSectionCard(
                        number = "3",
                        numberBg = ItmIndigo600,
                        title = "CUSTOM ITEM ATTRIBUTES",
                        pillText = "${attributes.size} Configured",
                        pillBg = ItmIndigo50,
                        pillFg = ItmIndigo700,
                        pillBorder = ItmIndigo200
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Define firm-specific item columns & print flags",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = ItmSlate500,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showAddAttrDialog = true },
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, ItmIndigo200),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = ItmIndigo700,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "Add Attribute",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = ItmIndigo700
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            attributes.forEachIndexed { idx, attr ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (attr.enabled) Color.White else ItmSlate100.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, if (attr.enabled) ItmIndigo200 else ItmSlate200),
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
                                                    checked = attr.enabled,
                                                    onCheckedChange = { checked ->
                                                        attributes = attributes.map {
                                                            if (it.id == attr.id) it.copy(enabled = checked) else it
                                                        }
                                                        hasUnsavedChanges = true
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = ItmIndigo600),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "#${(idx + 1).toString().padStart(2, '0')}",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = ItmSlate500
                                                )
                                                ItmPillBadge(attr.type, ItmIndigo50, ItmIndigo700, ItmIndigo200)
                                                ItmPillBadge(
                                                    if (attr.enabled) "Active" else "Hidden",
                                                    if (attr.enabled) ItmEmerald50 else ItmSlate100,
                                                    if (attr.enabled) ItmEmerald700 else ItmSlate500,
                                                    if (attr.enabled) ItmEmerald200 else ItmSlate200
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    attributes = attributes.filterNot { it.id == attr.id }
                                                    hasUnsavedChanges = true
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete",
                                                    tint = ItmSlate400,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(7.dp))
                                        ItmSimpleInput(
                                            value = attr.name,
                                            onValueChange = { newName ->
                                                attributes = attributes.map {
                                                    if (it.id == attr.id) it.copy(name = newName) else it
                                                }
                                                hasUnsavedChanges = true
                                            },
                                            placeholder = "Attribute name"
                                        )
                                        Spacer(Modifier.height(7.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.clickable {
                                                    attributes = attributes.map {
                                                        if (it.id == attr.id) it.copy(printOnTaxInvoice = !it.printOnTaxInvoice) else it
                                                    }
                                                    hasUnsavedChanges = true
                                                }
                                            ) {
                                                Checkbox(
                                                    checked = attr.printOnTaxInvoice,
                                                    onCheckedChange = { p ->
                                                        attributes = attributes.map {
                                                            if (it.id == attr.id) it.copy(printOnTaxInvoice = p) else it
                                                        }
                                                        hasUnsavedChanges = true
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = ItmBlue600),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Print on Tax Invoice",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 12.sp,
                                                    color = ItmSlate700
                                                )
                                            }
                                            Text(
                                                text = "Pos #${(idx + 1).toString().padStart(2, '0')}",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.sp,
                                                color = ItmSlate400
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
            Surface(shape = RoundedCornerShape(999.dp), color = ItmSlate900, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ItmEmerald500, modifier = Modifier.size(15.dp))
                    Text(
                        text = toastText.orEmpty(),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Manage Categories Modal
    if (showCategoriesDialog) {
        AlertDialog(
            onDismissRequest = { showCategoriesDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    "Manage Item Categories",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = ItmSlate900
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            ItmSimpleInput(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it },
                                placeholder = "New category name"
                            )
                        }
                        Button(
                            onClick = {
                                val trimmed = newCategoryName.trim()
                                if (trimmed.isNotEmpty() && trimmed !in categories) {
                                    categories = categories + trimmed
                                    newCategoryName = ""
                                    hasUnsavedChanges = true
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ItmBlue600),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text("Add", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(ItmSlate100)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cat,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = ItmSlate900
                                )
                                IconButton(
                                    onClick = {
                                        if (categories.size > 1) {
                                            categories = categories.filterNot { it == cat }
                                            hasUnsavedChanges = true
                                        }
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = ItmSlate500,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoriesDialog = false }) {
                    Text("Done", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, color = ItmBlue600)
                }
            }
        )
    }

    // Add Custom Attribute Modal
    if (showAddAttrDialog) {
        AlertDialog(
            onDismissRequest = { showAddAttrDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    "Add Custom Attribute",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = ItmSlate900
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ItmSimpleInput(
                        value = newAttrName,
                        onValueChange = { newAttrName = it },
                        placeholder = "Attribute name (e.g. Grade, HSN Group)"
                    )
                    ItmDropdownBox(
                        label = "Field Type",
                        selected = newAttrType,
                        options = listOf("TEXT", "TAG", "NUMBER", "DATE"),
                        onSelect = { newAttrType = it }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { newAttrPrint = !newAttrPrint }
                    ) {
                        Checkbox(
                            checked = newAttrPrint,
                            onCheckedChange = { newAttrPrint = it },
                            colors = CheckboxDefaults.colors(checkedColor = ItmIndigo600),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "Print on Tax Invoice",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = ItmSlate900
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAttrDialog = false }) {
                    Text("Cancel", fontFamily = InterFontFamily, color = ItmSlate500)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newAttrName.trim()
                        if (trimmed.isNotEmpty()) {
                            attributes = attributes + ItemCustomAttribute(
                                id = "a_${System.currentTimeMillis()}",
                                name = trimmed,
                                type = newAttrType,
                                enabled = true,
                                printOnTaxInvoice = newAttrPrint
                            )
                            newAttrName = ""
                            showAddAttrDialog = false
                            hasUnsavedChanges = true
                        }
                    },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ItmIndigo600)
                ) {
                    Text("Add Field", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        )
    }
}

@Composable
private fun ItmSectionCard(
    number: String,
    numberBg: Color,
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
        border = BorderStroke(1.dp, ItmSlate200),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(numberBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = number,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    Text(
                        text = title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = ItmSlate900
                    )
                }
                ItmPillBadge(pillText, pillBg, pillFg, pillBorder)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ItmPillBadge(text: String, bg: Color, fg: Color, border: Color) {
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
private fun ItmCheckboxRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    badge: String? = null,
    badgeBg: Color = ItmBlue50,
    badgeFg: Color = ItmBlue700,
    badgeBorder: Color = ItmBlue200,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(ItmSlate100.copy(alpha = 0.5f))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Checkbox(
                checked = checked,
                onCheckedChange = if (enabled) onCheckedChange else null,
                colors = CheckboxDefaults.colors(checkedColor = ItmBlue600),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = ItmSlate900
            )
        }
        if (badge != null) {
            ItmPillBadge(badge, badgeBg, badgeFg, badgeBorder)
        }
    }
}

@Composable
private fun ItmCompactCheckChip(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) ItmAmber50 else ItmSlate100.copy(alpha = 0.6f))
            .border(1.dp, if (checked) ItmAmber200 else ItmSlate200, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = ItmAmber600),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = ItmSlate900,
            maxLines = 1
        )
    }
}

@Composable
private fun ItmEditableFieldCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(ItmSlate100.copy(alpha = 0.55f))
            .border(1.dp, ItmSlate200, RoundedCornerShape(11.dp))
            .padding(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onCheckedChange(!checked) }
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = ItmAmber600),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ItmSlate900
            )
        }
        Spacer(Modifier.height(6.dp))
        ItmSimpleInput(value = value, onValueChange = onValueChange, placeholder = title)
    }
}

@Composable
private fun ItmSimpleInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color.White)
            .border(1.dp, ItmSlate200, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, fontFamily = InterFontFamily, fontSize = 12.sp, color = ItmSlate400)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = ItmSlate900
            ),
            cursorBrush = SolidColor(ItmBlue600),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ItmDropdownBox(
    label: String,
    selected: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = ItmSlate700
        )
        Spacer(Modifier.height(4.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White)
                    .border(1.dp, ItmSlate200, RoundedCornerShape(9.dp))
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
                    color = ItmSlate900
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = ItmSlate500, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                opt,
                                fontFamily = InterFontFamily,
                                fontWeight = if (opt == selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        },
                        onClick = { expanded = false; onSelect(opt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ItmDropdownCompact(
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(1.dp, ItmAmber200, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = ItmAmber700
            )
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = ItmAmber700, modifier = Modifier.size(14.dp))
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
