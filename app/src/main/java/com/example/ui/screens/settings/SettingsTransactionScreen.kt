package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ViewQuilt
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.data.VoucherEntity
import com.example.domain.DateAndSeriesUtils
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val PREF_KEY_TRANSACTION = "transaction_settings"

// Exact Palette from Uploaded HTML Design
private val TxPrimary = Color(0xFF0D47A1)
private val TxCheckboxBlue = Color(0xFF1677FF)
private val TxBlue50 = Color(0xFFEFF6FF)
private val TxBlue200 = Color(0xFFBFDBFE)
private val TxBlue800 = Color(0xFF1E40AF)
private val TxBlue900 = Color(0xFF1E3A8A)

private val TxSlate50 = Color(0xFFF8FAFC)
private val TxSlate100 = Color(0xFFF1F5F9)
private val TxSlate200 = Color(0xFFE2E8F0)
private val TxSlate300 = Color(0xFFCBD5E1)
private val TxSlate400 = Color(0xFF94A3B8)
private val TxSlate500 = Color(0xFF64748B)
private val TxSlate600 = Color(0xFF475569)
private val TxSlate700 = Color(0xFF334155)
private val TxSlate800 = Color(0xFF1E293B)
private val TxSlate900 = Color(0xFF0F172A)

private val TxEmerald50 = Color(0xFFECFDF5)
private val TxEmerald200 = Color(0xFFA7F3D0)
private val TxEmerald400 = Color(0xFF34D399)
private val TxEmerald500 = Color(0xFF10B981)
private val TxEmerald700 = Color(0xFF047857)
private val TxEmerald800 = Color(0xFF065F46)
private val TxEmerald900 = Color(0xFF064E3B)

private val TxAmber50 = Color(0xFFFFFBEB)
private val TxAmber200 = Color(0xFFFDE68A)
private val TxAmber400 = Color(0xFFFBBF24)
private val TxAmber700 = Color(0xFFB45309)

@Composable
fun SettingsTransactionScreen(
    companyName: String,
    gstin: String,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    existingVouchers: List<VoucherEntity> = emptyList(),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val saved = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, PREF_KEY_TRANSACTION, firmSettings, "transactionSettings")
    }

    val tabItems: List<Pair<String, ImageVector>> = remember {
        listOf(
            "Doc & Prefix" to Icons.Rounded.Description,
            "Billing & Tax" to Icons.Rounded.Receipt,
            "Entry Form" to Icons.Rounded.ViewQuilt,
            "Print & PDF" to Icons.Rounded.Print,
            "Controls & Security" to Icons.Rounded.FactCheck
        )
    }
    // Default active tab = Billing & Tax (index 1, matching uploaded HTML)
    var selectedTabIndex by remember { mutableIntStateOf(1) }

    // Tab 0: Document Architecture & Prefix Mapping (All 11 Windows canonical document classes)
    var docConfigs by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(DateAndSeriesUtils.parseDocConfigs(firmSettings))
    }

    // Tab 1: Billing & Tax
    var operationalWorkflowOn by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("operationalWorkflowOn", true)) }
    var operationalMode by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("operationalMode", "Full Sale")) }
    var cashSaleByDefault by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("cashSaleByDefault", true)) }
    var quickEntryMode by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("quickEntryMode", false)) }
    var repeatInvoices by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("repeatInvoices", true)) }
    var showProfitOnInvoice by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("showProfitOnInvoice", true)) }

    var inclusiveExclusiveOnRate by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(saved.optBoolean("inclusiveExclusiveOnRate", firmSettings.taxInclusiveDefault))
    }
    var displayPurchasePrice by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("showPurchasePriceHint", false)) }
    var showLast5SalePrice by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("showLast5SalePrice", true)) }
    var showLast5PurchasePrice by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("showLast5PurchasePrice", true)) }
    var freeItemQty by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("freeItemQty", true)) }
    var countColEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("countColEnabled", true)) }
    var countColLabel by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("countColLabel", "Count")) }
    var countColInput by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(countColLabel) }
    var transactionWiseTax by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("transactionWiseTax", true)) }
    var transactionWiseDiscount by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("transactionWiseDiscount", true)) }
    var roundOffEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.roundOffEnabled) }
    var roundOffMethod by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.roundOffMethod.ifBlank { "Nearest" }) }
    var roundOffTo by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(firmSettings.roundOffStep.coerceAtLeast(1).toString()) }
    var discountDuringPayments by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("discountDuringPayments", false)) }
    var fifoPaymentLinking by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("fifoPaymentLinking", true)) }

    // Tab 2: Entry Form Field Visibility (9 options matching HTML)
    var entryShowGstin by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowGstin", true)) }
    var entryShowPhone by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowPhone", true)) }
    var entryShowBillingAddr by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowBillingAddr", true)) }
    var entryShowShippingAddr by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowShippingAddr", true)) }
    var entryShowPriceType by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowPriceType", true)) }
    var entryShowCreditDue by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowCreditDue", true)) }
    var entryShowCustomerPo by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowCustomerPo", true)) }
    var entryShowTransport by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowTransport", false)) }
    var entryShowExtraDiscount by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("entryShowExtraDiscount", true)) }

    // Tab 3: Print & PDF Visibility (8 options matching HTML)
    var printGstin by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printGstin", true)) }
    var printPhone by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printPartyPhone", true)) }
    var printBillingAddr by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printBillingAddr", true)) }
    var printShippingAddr by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printShippingAddr", true)) }
    var printCreditDue by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printCreditDue", true)) }
    var printBuyerPo by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printBuyerPo", true)) }
    var printTransport by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printTransport", false)) }
    var printExtraDiscount by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printExtraDiscount", true)) }

    // Tab 4: Controls & Security
    var addTimeToVoucher by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("addTimeToVoucher", true)) }
    var printTimeOnInvoice by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("printTimeOnInvoice", true)) }
    var billingNameOverride by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("billingNameOverride", true)) }
    var customerPoOnTx by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("customerPoNumber", true)) }
    var eWayBillMandatory by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("eWayBillMandatory", true)) }
    var skipInvoicePreview by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("skipInvoicePreview", false)) }
    var dueDatesAndTerms by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("dueDatesAndTerms", true)) }
    var defaultPaymentTermsDays by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultPaymentTermsDays", "15")) }
    var termsEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("termsEnabled", true)) }
    var termsText by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(
            saved.optString(
                "termsText",
                "1. Goods once sold will not be taken back.\n2. Interest @18% p.a. charged on overdue bills.\n3. Subject to local jurisdiction."
            )
        )
    }
    var transportDetailsEnabled by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optBoolean("transportDetailsEnabled", true)) }
    var defaultTransporter by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultTransporter", "Self / Local Carrier")) }
    var defaultVehiclePrefix by remember(firmSettings.firmKey, firmSettings.updatedAt) { mutableStateOf(saved.optString("defaultVehiclePrefix", "WB-")) }

    // UI State: Dirty flag, Toast, Modals
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var showPaymentTermsModal by remember { mutableStateOf(false) }
    var showTermsModal by remember { mutableStateOf(false) }
    var showTransportModal by remember { mutableStateOf(false) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2200)
            toastMessage = null
        }
    }

    fun persistAll() {
        val obj = JSONObject().apply {
            put("operationalWorkflowOn", operationalWorkflowOn)
            put("operationalMode", operationalMode)
            put("cashSaleByDefault", cashSaleByDefault)
            put("quickEntryMode", quickEntryMode)
            put("repeatInvoices", repeatInvoices)
            put("showProfitOnInvoice", showProfitOnInvoice)
            put("inclusiveExclusiveOnRate", inclusiveExclusiveOnRate)
            put("showPurchasePriceHint", displayPurchasePrice)
            put("showLast5SalePrice", showLast5SalePrice)
            put("showLast5PurchasePrice", showLast5PurchasePrice)
            put("freeItemQty", freeItemQty)
            put("countColEnabled", countColEnabled)
            put("countColLabel", countColLabel)
            put("transactionWiseTax", transactionWiseTax)
            put("transactionWiseDiscount", transactionWiseDiscount)
            put("roundOffEnabled", roundOffEnabled)
            put("roundOffMethod", roundOffMethod)
            put("roundOffTo", roundOffTo)
            put("discountDuringPayments", discountDuringPayments)
            put("fifoPaymentLinking", fifoPaymentLinking)
            put("entryShowGstin", entryShowGstin)
            put("entryShowPhone", entryShowPhone)
            put("entryShowBillingAddr", entryShowBillingAddr)
            put("entryShowShippingAddr", entryShowShippingAddr)
            put("entryShowPriceType", entryShowPriceType)
            put("entryShowCreditDue", entryShowCreditDue)
            put("entryShowCustomerPo", entryShowCustomerPo)
            put("entryShowTransport", entryShowTransport)
            put("entryShowExtraDiscount", entryShowExtraDiscount)
            put("printGstin", printGstin)
            put("printPartyPhone", printPhone)
            put("printBillingAddr", printBillingAddr)
            put("printShippingAddr", printShippingAddr)
            put("printCreditDue", printCreditDue)
            put("printBuyerPo", printBuyerPo)
            put("printTransport", printTransport)
            put("printExtraDiscount", printExtraDiscount)
            put("addTimeToVoucher", addTimeToVoucher)
            put("printTimeOnInvoice", printTimeOnInvoice)
            put("billingNameOverride", billingNameOverride)
            put("customerPoNumber", customerPoOnTx)
            put("eWayBillMandatory", eWayBillMandatory)
            put("skipInvoicePreview", skipInvoicePreview)
            put("dueDatesAndTerms", dueDatesAndTerms)
            put("defaultPaymentTermsDays", defaultPaymentTermsDays)
            put("termsEnabled", termsEnabled)
            put("termsText", termsText)
            put("transportDetailsEnabled", transportDetailsEnabled)
            put("defaultTransporter", defaultTransporter)
            put("defaultVehiclePrefix", defaultVehiclePrefix)
        }
        SettingsPrefsStore.saveJson(context, PREF_KEY_TRANSACTION, obj, firmSettings.firmKey)

        val stepVal = when {
            roundOffTo.contains("100") -> 10
            roundOffTo.contains("10") -> 10
            roundOffTo.contains("5") -> 5
            else -> 1
        }
        val normalizedConfigs = DateAndSeriesUtils.CANONICAL_DOC_SPECS.associate { spec ->
            val raw = docConfigs[spec.key] ?: DateAndSeriesUtils.DocSeriesConfig(spec.defaultPrefix)
            val smartNext = DateAndSeriesUtils.computeSmartNextNumber(spec.voucherType, raw, existingVouchers)
            spec.key to raw.copy(
                prefix = raw.prefix.ifBlank { spec.defaultPrefix },
                startingNumber = raw.startingNumber.coerceAtLeast(1),
                nextNumber = smartNext,
                digits = raw.digits.coerceIn(3, 6)
            )
        }
        val updatedWithDocs = DateAndSeriesUtils.applyDocConfigsToFirmSettings(
            firmSettings.copy(
                taxInclusiveDefault = inclusiveExclusiveOnRate,
                roundOffEnabled = roundOffEnabled,
                roundOffMethod = roundOffMethod,
                roundOffStep = stepVal,
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "transactionSettings",
                    obj
                )
            ),
            normalizedConfigs
        )
        onUpdateFirmSettings?.invoke(updatedWithDocs)
        hasUnsavedChanges = false
        toastMessage = "Configuration saved successfully!"
        onShowFeedback("Configuration saved successfully!")
    }

    Box(modifier = Modifier.fillMaxSize().background(TxSlate50)) {
        Scaffold(
            containerColor = TxSlate50,
            topBar = {
                Surface(
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        // Top App Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = TxSlate700,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Column {
                                    Text(
                                        text = "Transaction",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TxSlate900,
                                        lineHeight = 18.sp
                                    )
                                    Text(
                                        text = "Series, taxes & entry visibility",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = TxSlate500
                                    )
                                }
                            }
                            // Firm Pill
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TxSlate50,
                                border = BorderStroke(1.dp, TxSlate200)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(TxEmerald500)
                                    )
                                    Text(
                                        text = companyName.uppercase(),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = TxSlate800,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 86.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = TxSlate100, thickness = 1.dp)

                        // Horizontal Navigation Tabs (Compact Pill Chips)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TxSlate50)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabItems.forEachIndexed { idx, (label, icon) ->
                                val active = selectedTabIndex == idx
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) TxPrimary else Color.White,
                                    border = if (active) null else BorderStroke(1.dp, TxSlate200),
                                    shadowElevation = if (active) 1.dp else 0.dp,
                                    modifier = Modifier.clickable { selectedTabIndex = idx }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (active) Color.White else TxSlate600,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = label,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (active) Color.White else TxSlate600
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = TxSlate200, thickness = 1.dp)
                    }
                }
            },
            bottomBar = {
                // Slim Compact Sticky Bottom Action Bar
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        HorizontalDivider(color = TxSlate200, thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (hasUnsavedChanges) TxAmber400 else TxEmerald500)
                                )
                                Column {
                                    Text(
                                        text = if (hasUnsavedChanges) "Unsaved changes" else "Synced",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = TxSlate800,
                                        lineHeight = 16.sp
                                    )
                                    Text(
                                        text = "Auto-sync with cloud",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = TxSlate600
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = TxSlate100,
                                    modifier = Modifier.clickable {
                                        hasUnsavedChanges = false
                                        toastMessage = "Discarded unsaved modifications."
                                        onBack()
                                    }
                                ) {
                                    Text(
                                        text = "Cancel",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = TxSlate600,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = TxPrimary,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.clickable { persistAll() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "Save",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color.White
                                        )
                                    }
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
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (selectedTabIndex) {
                    // ==================== TAB 1: DOC & PREFIX ====================
                    0 -> {
                        item(key = "doc_prefix_container") {
                            TxCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(TxSlate50)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Rounded.Description, null, tint = TxPrimary, modifier = Modifier.size(15.dp).padding(top = 1.dp))
                                    Column {
                                        Text(
                                            text = "1. DOCUMENT ARCHITECTURE & PREFIX MAPPING",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TxSlate900
                                        )
                                        Text(
                                            text = "Custom sequential number generators by voucher class for ${companyName.uppercase()}",
                                            fontSize = 10.sp,
                                            color = TxSlate500
                                        )
                                    }
                                }
                                HorizontalDivider(color = TxSlate200)
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DateAndSeriesUtils.CANONICAL_DOC_SPECS.forEach { spec ->
                                        val cfg = docConfigs[spec.key] ?: DateAndSeriesUtils.DocSeriesConfig(spec.defaultPrefix)
                                        val preview = cfg.prefix + cfg.nextNumber.coerceAtLeast(1).toString().padStart(cfg.digits.coerceIn(3, 5), '0')
                                        var digitsExpanded by remember(spec.key) { mutableStateOf(false) }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = TxSlate50.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, TxSlate200),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(spec.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate800)
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text("PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxSlate600)
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = TxBlue50,
                                                            border = BorderStroke(1.dp, TxBlue200)
                                                        ) {
                                                            Text(
                                                                text = preview,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 10.sp,
                                                                color = TxPrimary,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    TxMiniInput(
                                                        label = "PREFIX",
                                                        value = cfg.prefix,
                                                        onValueChange = { v ->
                                                            docConfigs = docConfigs.toMutableMap().apply { put(spec.key, cfg.copy(prefix = v)) }
                                                            hasUnsavedChanges = true
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    TxMiniInput(
                                                        label = "START",
                                                        value = cfg.startingNumber.toString(),
                                                        isNumber = true,
                                                        onValueChange = { v ->
                                                            val n = v.filter { it.isDigit() }.toIntOrNull() ?: 1
                                                            docConfigs = docConfigs.toMutableMap().apply { put(spec.key, cfg.copy(startingNumber = n.coerceAtLeast(1))) }
                                                            hasUnsavedChanges = true
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    TxMiniInput(
                                                        label = "NEXT NO.",
                                                        value = cfg.nextNumber.toString(),
                                                        isNumber = true,
                                                        onValueChange = { v ->
                                                            val n = v.filter { it.isDigit() }.toIntOrNull() ?: 1
                                                            docConfigs = docConfigs.toMutableMap().apply { put(spec.key, cfg.copy(nextNumber = n.coerceAtLeast(1))) }
                                                            hasUnsavedChanges = true
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("DIGITS", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxSlate600)
                                                        Spacer(Modifier.height(2.dp))
                                                        Box {
                                                            Surface(
                                                                shape = RoundedCornerShape(4.dp),
                                                                color = Color.White,
                                                                border = BorderStroke(1.dp, TxSlate300),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clickable { digitsExpanded = true }
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Text(
                                                                        text = "${cfg.digits} (${"1".padStart(cfg.digits, '0')})",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Medium,
                                                                        color = TxSlate800,
                                                                        maxLines = 1
                                                                    )
                                                                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = TxSlate500, modifier = Modifier.size(12.dp))
                                                                }
                                                            }
                                                            DropdownMenu(expanded = digitsExpanded, onDismissRequest = { digitsExpanded = false }) {
                                                                listOf(3 to "3 (001)", 4 to "4 (0001)", 5 to "5 (00001)").forEach { (d, lbl) ->
                                                                    DropdownMenuItem(
                                                                        text = { Text(lbl, fontSize = 12.sp) },
                                                                        onClick = {
                                                                            digitsExpanded = false
                                                                            docConfigs = docConfigs.toMutableMap().apply { put(spec.key, cfg.copy(digits = d)) }
                                                                            hasUnsavedChanges = true
                                                                        }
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
                        }
                    }

                    // ==================== TAB 2: BILLING & TAX ====================
                    1 -> {
                        // SECTION A: OPERATIONAL MODE
                        item(key = "billing_mode") {
                            TxCard {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("BILLING OPERATIONAL MODE & WORKFLOW", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxSlate900)
                                            Text("POS checkout vs statutory enterprise accounting flow", fontSize = 10.sp, color = TxSlate500)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TxCompactSwitch(
                                                checked = operationalWorkflowOn,
                                                onCheckedChange = { operationalWorkflowOn = it; hasUnsavedChanges = true }
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (operationalWorkflowOn) TxEmerald50 else TxSlate100,
                                                border = BorderStroke(1.dp, if (operationalWorkflowOn) TxEmerald200 else TxSlate200)
                                            ) {
                                                Text(
                                                    text = if (operationalWorkflowOn) "ON" else "OFF",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (operationalWorkflowOn) TxEmerald700 else TxSlate600,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Select default entry layout for Sale Invoices. You can also switch between Lite & Full mode directly on invoice entry screens.",
                                        fontSize = 10.sp,
                                        color = TxSlate600,
                                        lineHeight = 14.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    // 2-column Lite Sale vs Full Sale Radio Cards
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val isLite = operationalMode.equals("Lite Sale", true)
                                        val isFull = !isLite
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isLite) TxBlue50.copy(alpha = 0.5f) else Color.White,
                                            border = BorderStroke(if (isLite) 1.6.dp else 1.dp, if (isLite) TxPrimary else TxSlate200),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { operationalMode = "Lite Sale"; hasUnsavedChanges = true }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("⚡ Lite Sale", fontSize = 12.sp, fontWeight = if (isLite) FontWeight.Bold else FontWeight.SemiBold, color = if (isLite) TxPrimary else TxSlate800)
                                                    TxRadioDot(selected = isLite)
                                                }
                                                Spacer(Modifier.height(5.dp))
                                                Text(
                                                    text = "Fast counter billing: defaults to Cash payment, hides Godown selector, Party Trade Name & Customer PO fields for streamlined entry.",
                                                    fontSize = 10.sp,
                                                    color = TxSlate500,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isFull) TxBlue50.copy(alpha = 0.5f) else Color.White,
                                            border = BorderStroke(if (isFull) 1.6.dp else 1.dp, if (isFull) TxPrimary else TxSlate200),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { operationalMode = "Full Sale"; hasUnsavedChanges = true }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Text("📋 Full Sale", fontSize = 12.sp, fontWeight = if (isFull) FontWeight.Bold else FontWeight.SemiBold, color = if (isFull) TxPrimary else TxSlate800)
                                                        if (isFull) Icon(Icons.Rounded.CheckCircle, null, tint = TxPrimary, modifier = Modifier.size(12.dp))
                                                    }
                                                    TxRadioDot(selected = isFull)
                                                }
                                                Spacer(Modifier.height(5.dp))
                                                Text(
                                                    text = "Standard detailed workflow: displays Godown selection, Party Billing Name & Customer PO fields when enabled in settings.",
                                                    fontSize = 10.sp,
                                                    color = TxSlate600,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = TxSlate200)
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    TxSwitchRow("Cash Sale by Default", "Pre-select Cash Account on new invoice", cashSaleByDefault) { cashSaleByDefault = it; hasUnsavedChanges = true }
                                    HorizontalDivider(color = TxSlate100)
                                    TxSwitchRow("Quick Entry Mode", "Tab directly to next product line", quickEntryMode) { quickEntryMode = it; hasUnsavedChanges = true }
                                    HorizontalDivider(color = TxSlate100)
                                    TxSwitchRow("Repeat Invoices", "1-tap clone previous customer invoice", repeatInvoices) { repeatInvoices = it; hasUnsavedChanges = true }
                                    HorizontalDivider(color = TxSlate100)
                                    TxSwitchRow("Show Profit while making Invoice", "Real-time estimated gross margin pill", showProfitOnInvoice) { showProfitOnInvoice = it; hasUnsavedChanges = true }
                                }
                            }
                        }

                        // SECTION B: ITEM LINES, TAXES & ROUNDING FORMULA
                        item(key = "billing_formula") {
                            TxCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(TxSlate50)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("ITEM LINES, TAXES & ROUNDING FORMULA", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxSlate900)
                                        Text("Voucher-level computation, margin references & rounding policies", fontSize = 10.sp, color = TxSlate600)
                                    }
                                    Surface(shape = RoundedCornerShape(4.dp), color = TxBlue50, border = BorderStroke(1.dp, TxBlue200)) {
                                        Text("Financial", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TxPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                HorizontalDivider(color = TxSlate200)
                                Column(modifier = Modifier.padding(10.dp)) {
                                    TxCheckboxRow(
                                        title = "Inclusive/Exclusive Tax on Rate (Price/Unit)",
                                        subtitle = "Enables dynamic Tax Inclusive / Exclusive rate selection & pricing formula on transaction lines",
                                        checked = inclusiveExclusiveOnRate,
                                        onCheckedChange = { inclusiveExclusiveOnRate = it; hasUnsavedChanges = true }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxRow(
                                        title = "Display Purchase Price of Items",
                                        subtitle = "Displays landed purchase benchmark cost on item selection line as reference",
                                        checked = displayPurchasePrice,
                                        onCheckedChange = { displayPurchasePrice = it; hasUnsavedChanges = true }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxRow("Show last 5 Sale Price", "Historical client rates to prevent underbilling", showLast5SalePrice) { showLast5SalePrice = it; hasUnsavedChanges = true }
                                    TxCheckboxRow("Show last 5 Purchase Price", "Recent vendor purchase history", showLast5PurchasePrice) { showLast5PurchasePrice = it; hasUnsavedChanges = true }
                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxRow("Free Item Quantity", "Adds 'Free Qty' promotional column in item lines", freeItemQty) { freeItemQty = it; hasUnsavedChanges = true }

                                    // Count Label Customization Box
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TxSlate50.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, TxSlate200),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(
                                                        checked = countColEnabled,
                                                        onCheckedChange = { countColEnabled = it; hasUnsavedChanges = true },
                                                        colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(countColLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                                                }
                                                Text("Change Text", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxPrimary)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = Color.White,
                                                    border = BorderStroke(1.dp, TxSlate300),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    BasicTextField(
                                                        value = countColInput,
                                                        onValueChange = { countColInput = it },
                                                        singleLine = true,
                                                        textStyle = TextStyle(fontSize = 12.sp, color = TxSlate800, fontFamily = InterFontFamily),
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = TxPrimary,
                                                    modifier = Modifier.clickable {
                                                        if (countColInput.isNotBlank()) {
                                                            countColLabel = countColInput.trim()
                                                            hasUnsavedChanges = true
                                                            toastMessage = "Count label updated to '$countColLabel'"
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        text = "OK",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxRow("Transaction wise Tax", "GST split & computation", transactionWiseTax) { transactionWiseTax = it; hasUnsavedChanges = true }
                                    TxCheckboxRow("Transaction wise Discount", "Lump-sum voucher discounts", transactionWiseDiscount) { transactionWiseDiscount = it; hasUnsavedChanges = true }
                                    HorizontalDivider(color = TxSlate100)

                                    // Round Off Total Box
                                    var methodExpanded by remember { mutableStateOf(false) }
                                    var toExpanded by remember { mutableStateOf(false) }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TxSlate50.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, TxSlate200),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(
                                                        checked = roundOffEnabled,
                                                        onCheckedChange = { roundOffEnabled = it; hasUnsavedChanges = true },
                                                        colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Round Off Total", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Method:", fontSize = 10.sp, color = TxSlate600)
                                                    Box {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = Color.White,
                                                            border = BorderStroke(1.dp, TxSlate300),
                                                            modifier = Modifier.clickable { methodExpanded = true }
                                                        ) {
                                                            Text(roundOffMethod, fontSize = 10.sp, color = TxSlate800, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                                        }
                                                        DropdownMenu(expanded = methodExpanded, onDismissRequest = { methodExpanded = false }) {
                                                            listOf("Nearest", "Upward", "Downward").forEach { m ->
                                                                DropdownMenuItem(text = { Text(m, fontSize = 12.sp) }, onClick = { roundOffMethod = m; methodExpanded = false; hasUnsavedChanges = true })
                                                            }
                                                        }
                                                    }
                                                    Text("To:", fontSize = 10.sp, color = TxSlate600)
                                                    Box {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = Color.White,
                                                            border = BorderStroke(1.dp, TxSlate300),
                                                            modifier = Modifier.clickable { toExpanded = true }
                                                        ) {
                                                            Text(roundOffTo, fontSize = 10.sp, color = TxSlate800, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                                        }
                                                        DropdownMenu(expanded = toExpanded, onDismissRequest = { toExpanded = false }) {
                                                            listOf("1", "0.50", "10", "100").forEach { s ->
                                                                DropdownMenuItem(text = { Text(s, fontSize = 12.sp) }, onClick = { roundOffTo = s; toExpanded = false; hasUnsavedChanges = true })
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Discount During Payments + Link Payments to Invoices
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, TxSlate200),
                                            modifier = Modifier.fillMaxWidth().clickable { discountDuringPayments = !discountDuringPayments; hasUnsavedChanges = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(
                                                        checked = discountDuringPayments,
                                                        onCheckedChange = { discountDuringPayments = it; hasUnsavedChanges = true },
                                                        colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Discount During Payments", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                                                }
                                                Text("Cash Discount", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TxSlate600)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, TxSlate200),
                                            modifier = Modifier.fillMaxWidth().clickable { fifoPaymentLinking = !fifoPaymentLinking; hasUnsavedChanges = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(
                                                        checked = fifoPaymentLinking,
                                                        onCheckedChange = { fifoPaymentLinking = it; hasUnsavedChanges = true },
                                                        colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Link Payments to Invoices", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                                                }
                                                Surface(shape = RoundedCornerShape(4.dp), color = TxEmerald50, border = BorderStroke(1.dp, TxEmerald200)) {
                                                    Text("FIFO Knock-off", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TxEmerald700, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ==================== TAB 3: ENTRY FORM ====================
                    2 -> {
                        item(key = "entry_banner") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TxBlue50,
                                border = BorderStroke(1.dp, TxBlue200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Rounded.Info, null, tint = TxPrimary, modifier = Modifier.size(14.dp))
                                        Text("Entry Cleanliness Rule", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxBlue900)
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Fields disabled below are hidden from the operator sales entry screen for faster billing and checkout. This does NOT impact printed invoice layouts.",
                                        fontSize = 10.sp,
                                        color = TxBlue800,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                        item(key = "entry_list") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TxVisibilityCard("Show Customer GSTIN in Entry Form", "Validates B2B GST compliance & HSN summary", entryShowGstin, "Enabled", "Hidden") { entryShowGstin = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Phone / WhatsApp Number in Entry Form", "Direct digital invoice dispatch on billing", entryShowPhone, "Enabled", "Hidden") { entryShowPhone = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Billing Address in Entry Form", "Displays street & state address on sales entry", entryShowBillingAddr, "Enabled", "Hidden") { entryShowBillingAddr = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Shipping Address in Entry Form", "Separate delivery destination field on voucher", entryShowShippingAddr, "Enabled", "Hidden") { entryShowShippingAddr = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Price Type Selection in Entry Form", "Wholesale / Retail / MRP tier selector dropdown", entryShowPriceType, "Enabled", "Hidden") { entryShowPriceType = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Credit Period & Due Date in Entry Form", "Custom credit payment terms per voucher", entryShowCreditDue, "Enabled", "Hidden") { entryShowCreditDue = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Customer P.O. Details in Entry Form", "Buyer Purchase Order No & PO Date entry", entryShowCustomerPo, "Enabled", "Hidden") { entryShowCustomerPo = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Transport & Delivery Details in Entry Form", "Transporter name, LR/RR number and vehicle", entryShowTransport, "Enabled", "Hidden") { entryShowTransport = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Show Extra Bill Discount in Entry Form", "Overall invoice-level cash/trade discount row", entryShowExtraDiscount, "Enabled", "Hidden") { entryShowExtraDiscount = it; hasUnsavedChanges = true }
                            }
                        }
                    }

                    // ==================== TAB 4: PRINT & PDF ====================
                    3 -> {
                        item(key = "print_banner") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TxEmerald50,
                                border = BorderStroke(1.dp, TxEmerald200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Rounded.FactCheck, null, tint = TxEmerald700, modifier = Modifier.size(14.dp))
                                        Text("Independent Print Separation", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxEmerald900)
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Governs printed thermal/A4 slips and generated PDF invoice exports. Operators can record internal transaction data even if excluded from customer prints.",
                                        fontSize = 10.sp,
                                        color = TxEmerald800,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                        item(key = "print_list") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TxVisibilityCard("Print Customer GSTIN", "Shows recipient GSTIN on tax invoice header", printGstin, "Printed", "Excluded") { printGstin = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Customer Phone / WhatsApp Number", "Prints buyer contact in invoice bill-to block", printPhone, "Printed", "Excluded") { printPhone = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Customer Billing Address", "Complete tax invoice billing address section", printBillingAddr, "Printed", "Excluded") { printBillingAddr = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Shipping Address (Dispatch)", "Prints consignee / delivery place for e-Way sync", printShippingAddr, "Printed", "Excluded") { printShippingAddr = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Credit Terms & Due Date", "Explicit due date and overdue payment interest note", printCreditDue, "Printed", "Excluded") { printCreditDue = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Buyer P.O. Number & Date", "Displays Buyer PO reference line above items table", printBuyerPo, "Printed", "Excluded") { printBuyerPo = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Transport & Vehicle Number", "Transporter name, LR number, vehicle number in footer", printTransport, "Printed", "Excluded") { printTransport = it; hasUnsavedChanges = true }
                                TxVisibilityCard("Print Extra Bill Discount Line", "Itemized invoice discount deduction line in total tray", printExtraDiscount, "Printed", "Excluded") { printExtraDiscount = it; hasUnsavedChanges = true }
                            }
                        }
                    }

                    // ==================== TAB 5: CONTROLS & SECURITY ====================
                    4 -> {
                        item(key = "security_header_meta") {
                            TxCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().background(TxSlate50).padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("HEADER METADATA CONTROLS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxSlate900)
                                        Text("Invoice header fields, timestamps and alias structures", fontSize = 10.sp, color = TxSlate500)
                                    }
                                    Surface(shape = RoundedCornerShape(4.dp), color = TxBlue50, border = BorderStroke(1.dp, TxBlue200)) {
                                        Text("Print & Ledger", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TxBlue900, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                HorizontalDivider(color = TxSlate200)
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                            Checkbox(
                                                checked = addTimeToVoucher,
                                                onCheckedChange = { addTimeToVoucher = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Column {
                                                Text("Add Time on Transactions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                                                Text("Logs precise timestamp on voucher creation and updates", fontSize = 10.sp, color = TxSlate600)
                                            }
                                        }
                                        TxCompactSwitch(checked = addTimeToVoucher, onCheckedChange = { addTimeToVoucher = it; hasUnsavedChanges = true })
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, top = 6.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = printTimeOnInvoice,
                                                onCheckedChange = { printTimeOnInvoice = it; hasUnsavedChanges = true },
                                                colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Print Time on Invoices", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TxSlate700)
                                        }
                                        Surface(shape = RoundedCornerShape(4.dp), color = TxEmerald50) {
                                            Text(
                                                text = if (printTimeOnInvoice) "Active" else "Off",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TxEmerald700,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxSwitchRow(
                                        title = "Billing Name of Parties",
                                        subtitle = "Allows secondary legal billing trade alias on printed invoices and tax reports",
                                        checked = billingNameOverride,
                                        onCheckedChange = { billingNameOverride = it; hasUnsavedChanges = true }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxCheckboxSwitchRow(
                                        title = "Customers P.O. Details on Transactions",
                                        subtitle = "Displays Buyer Purchase Order Reference & Date in header area",
                                        checked = customerPoOnTx,
                                        onCheckedChange = { customerPoOnTx = it; hasUnsavedChanges = true }
                                    )
                                }
                            }
                        }

                        item(key = "security_statutory") {
                            TxCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().background(TxSlate50).padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("STATUTORY & SECURITY CONTROLS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TxSlate900)
                                        Text("Regulatory e-way, audit trails, payment covenants & permissions", fontSize = 10.sp, color = TxSlate500)
                                    }
                                    Surface(shape = RoundedCornerShape(4.dp), color = TxEmerald50, border = BorderStroke(1.dp, TxEmerald200)) {
                                        Text("Security", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TxEmerald700, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                HorizontalDivider(color = TxSlate200)
                                Column(modifier = Modifier.padding(10.dp)) {
                                    TxStatutoryRow(
                                        title = "E-way bill no",
                                        subtitle = "Automated e-Way Bill field for outward supplies",
                                        checked = eWayBillMandatory,
                                        onCheckedChange = { eWayBillMandatory = it; hasUnsavedChanges = true },
                                        trailing = {
                                            Surface(shape = RoundedCornerShape(4.dp), color = TxAmber50, border = BorderStroke(1.dp, TxAmber200)) {
                                                Text("Mandatory > 50k", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TxAmber700, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxStatutoryRow(
                                        title = "Do not Show Invoice Preview",
                                        subtitle = "Skip on-screen PDF preview modal",
                                        checked = skipInvoicePreview,
                                        onCheckedChange = { skipInvoicePreview = it; hasUnsavedChanges = true },
                                        trailing = {
                                            Surface(shape = RoundedCornerShape(4.dp), color = TxSlate100) {
                                                Text("Direct Print", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxSlate600, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxStatutoryRow(
                                        title = "Due Dates and Payment Terms",
                                        subtitle = "Credit covenants & overdue alerts",
                                        checked = dueDatesAndTerms,
                                        onCheckedChange = { dueDatesAndTerms = it; hasUnsavedChanges = true },
                                        trailing = {
                                            Text(
                                                text = "Set Payment Terms",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TxPrimary,
                                                textDecoration = TextDecoration.Underline,
                                                modifier = Modifier.clickable { showPaymentTermsModal = true }
                                            )
                                        }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxStatutoryRow(
                                        title = "Terms and Conditions",
                                        subtitle = "Standard default commercial terms on bills",
                                        checked = termsEnabled,
                                        onCheckedChange = { termsEnabled = it; hasUnsavedChanges = true },
                                        trailing = {
                                            Text(
                                                text = "Set Terms and Conditions",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TxPrimary,
                                                textDecoration = TextDecoration.Underline,
                                                modifier = Modifier.clickable { showTermsModal = true }
                                            )
                                        }
                                    )
                                    HorizontalDivider(color = TxSlate100)
                                    TxStatutoryRow(
                                        title = "Transportation Details",
                                        subtitle = "Transport agency dispatch info",
                                        checked = transportDetailsEnabled,
                                        onCheckedChange = { transportDetailsEnabled = it; hasUnsavedChanges = true },
                                        trailing = {
                                            Text(
                                                text = "LR / Transporter ID",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TxPrimary,
                                                textDecoration = TextDecoration.Underline,
                                                modifier = Modifier.clickable { showTransportModal = true }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Dark Pill Toast Notification
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 50.dp)
        ) {
            Surface(shape = RoundedCornerShape(999.dp), color = TxSlate900.copy(alpha = 0.95f), shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = TxEmerald400, modifier = Modifier.size(14.dp))
                    Text(toastMessage.orEmpty(), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White)
                }
            }
        }
    }

    // Modal: Set Payment Terms
    if (showPaymentTermsModal) {
        AlertDialog(
            onDismissRequest = { showPaymentTermsModal = false },
            containerColor = Color.White,
            title = { Text("Default Payment Terms", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = defaultPaymentTermsDays,
                    onValueChange = { defaultPaymentTermsDays = it.filter { ch -> ch.isDigit() }; hasUnsavedChanges = true },
                    label = { Text("Default Credit Period (Days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { showPaymentTermsModal = false }, colors = ButtonDefaults.buttonColors(containerColor = TxPrimary)) {
                    Text("Done")
                }
            }
        )
    }

    // Modal: Set Terms & Conditions
    if (showTermsModal) {
        AlertDialog(
            onDismissRequest = { showTermsModal = false },
            containerColor = Color.White,
            title = { Text("Terms & Conditions", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = termsText,
                    onValueChange = { termsText = it; hasUnsavedChanges = true },
                    label = { Text("Default Invoice Terms") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { showTermsModal = false }, colors = ButtonDefaults.buttonColors(containerColor = TxPrimary)) {
                    Text("Done")
                }
            }
        )
    }

    // Modal: Transportation Details
    if (showTransportModal) {
        AlertDialog(
            onDismissRequest = { showTransportModal = false },
            containerColor = Color.White,
            title = { Text("LR / Transporter Defaults", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultTransporter,
                        onValueChange = { defaultTransporter = it; hasUnsavedChanges = true },
                        label = { Text("Default Transporter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = defaultVehiclePrefix,
                        onValueChange = { defaultVehiclePrefix = it; hasUnsavedChanges = true },
                        label = { Text("Vehicle Prefix (e.g. WB-)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showTransportModal = false }, colors = ButtonDefaults.buttonColors(containerColor = TxPrimary)) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun TxCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TxSlate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun TxMiniInput(
    label: String,
    value: String,
    isNumber: Boolean = false,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = TxSlate600)
        Spacer(Modifier.height(2.dp))
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color.White,
            border = BorderStroke(1.dp, TxSlate300),
            modifier = Modifier.fillMaxWidth()
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (isNumber) KeyboardType.Number else KeyboardType.Text),
                textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TxSlate800, fontFamily = InterFontFamily),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun TxCompactSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = TxPrimary,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = TxSlate300,
            uncheckedBorderColor = Color.Transparent
        ),
        modifier = Modifier.scale(0.75f).height(24.dp)
    )
}

@Composable
private fun TxRadioDot(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) TxPrimary else TxSlate400, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(TxPrimary))
        }
    }
}

@Composable
private fun TxSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
            Text(subtitle, fontSize = 10.sp, color = TxSlate600)
        }
        TxCompactSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TxCheckboxRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900, lineHeight = 16.sp)
            Text(subtitle, fontSize = 10.sp, color = TxSlate600, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun TxVisibilityCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabledLabel: String,
    disabledLabel: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TxSlate200),
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (checked) TxSlate900 else TxSlate700)
                    Text(subtitle, fontSize = 10.sp, color = if (checked) TxSlate500 else TxSlate600)
                }
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (checked) TxEmerald50 else TxSlate100
            ) {
                Text(
                    text = if (checked) enabledLabel else disabledLabel,
                    fontSize = 10.sp,
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (checked) TxEmerald700 else TxSlate500,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TxCheckboxSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                Text(subtitle, fontSize = 10.sp, color = TxSlate600, lineHeight = 14.sp)
            }
        }
        TxCompactSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TxStatutoryRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = TxCheckboxBlue),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TxSlate900)
                Text(subtitle, fontSize = 10.sp, color = TxSlate600)
            }
        }
        trailing()
    }
}
