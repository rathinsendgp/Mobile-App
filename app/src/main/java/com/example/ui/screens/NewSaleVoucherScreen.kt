package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.DatePickerDialog
import androidx.compose.ui.platform.LocalContext
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsInvoiceMathEngine
import com.example.domain.WindowsLoyaltyEngine
import com.example.data.LoyaltyCustomerAccount
import com.example.ui.components.BillScannerController
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.PartyPickerBottomSheet
import com.example.ui.components.SaleLineItem
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.viewmodel.formatInr
import com.example.util.BillScanAliasStore
import com.example.util.DecimalPlacesUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val VoucherPageBg = PageSurface
private val VoucherFieldBg = Color.White
private val VoucherDivider = Color(0xFFE2E8F0)

private val PaymentTermsOptions = listOf("Due On Receipt", "Net 7 Days", "Net 15 Days", "Net 30 Days")
private val TimeOptions = listOf("10:00 AM", "12:00 PM", "03:00 PM", "06:00 PM")
private val PaymentModeOptions = listOf("Bank Transfer (NEFT)", "Cash in Hand", "UPI / GPay", "Card / POS", "Cheque")

@Composable
fun NewSaleVoucherScreen(
    isPurchase: Boolean = false,
    isEstimate: Boolean = false,
    docMode: SalesDocMode = if (isEstimate) SalesDocMode.ESTIMATE else SalesDocMode.SALE,
    activeCompanyName: String,
    initialParty: PartyEntity?,
    allParties: List<PartyEntity>,
    partyGroups: List<PartyGroupEntity> = emptyList(),
    stockItems: List<StockItemEntity>,
    allVouchers: List<VoucherEntity> = emptyList(),
    firmSettings: FirmSettingsEntity = FirmSettingsEntity(firmKey = "local_0"),
    companyState: String = "",
    companyGstin: String = "",
    availableCompanyNames: List<String> = emptyList(),
    loyaltyAccounts: List<LoyaltyCustomerAccount> = emptyList(),
    onSwitchCompanyByName: ((String) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onCreateQuickStockItem: ((name: String, hsnCode: String, unit: String, rate: Double, gstRate: Int) -> Unit)? = null,
    godownManagementEnabled: Boolean = false,
    godownDefaultAllocationEnabled: Boolean = true,
    godowns: List<com.example.data.GodownEntity> = emptyList(),
    godownStock: List<com.example.data.ProductGodownStockEntity> = emptyList(),
    defaultPurchaseGodownId: String = "",
    defaultSalesGodownId: String = "",
    godownAllocationMode: String = "SMART",
    onSuggestAllocations: (suspend (StockItemEntity, Double, String) -> com.example.data.GodownAllocationSuggestionResult)? = null,
    onSaveVoucherWithParityMeta: ((
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        stayOnScreen: Boolean,
        lineItems: List<WindowsInvoiceMathEngine.LineInput>,
        extraDiscPct: Double,
        extraDiscAmt: Double,
        linkedDocNo: String,
        loyaltyDiscount: Double,
        loyaltyPointsRedeemed: Int,
        isRcm: Boolean,
        isBlockedItc: Boolean
    ) -> Unit)? = null,
    onSaveVoucherWithLines: ((
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        stayOnScreen: Boolean,
        lineItems: List<WindowsInvoiceMathEngine.LineInput>,
        extraDiscPct: Double,
        extraDiscAmt: Double,
        linkedDocNo: String
    ) -> Unit)? = null,
    onSaveVoucher: (
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        stayOnScreen: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val dp = DecimalPlacesUtils.getDecimalPlaces(context, firmSettings.firmKey, firmSettings)
    val txnPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "transaction_settings", firmSettings, "transactionSettings")
    }
    val generalPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "general_taxes_settings", firmSettings, "taxSettings")
    }
    val enableRcm = remember(generalPrefs) { generalPrefs.optBoolean("enableRcm", false) }
    val cashSaleByDefault = txnPrefs.optBoolean("cashSaleByDefault", false)
    val addTimeToVoucher = txnPrefs.optBoolean("addTimeToVoucher", true)
    val billingNameOverride = txnPrefs.optBoolean("billingNameOverride", true)
    val dueDatesAndTerms = txnPrefs.optBoolean("dueDatesAndTerms", true)
    val defaultTermsDays = txnPrefs.optString("defaultPaymentTermsDays", "15").toIntOrNull()?.coerceIn(0, 365) ?: 15
    val showOverallDiscount = txnPrefs.optBoolean("transactionWiseDiscount", true) &&
        txnPrefs.optBoolean("entryShowExtraDiscount", true)
    val entryShowGstin = txnPrefs.optBoolean("entryShowGstin", true)
    val entryShowBillingAddr = txnPrefs.optBoolean("entryShowBillingAddr", true)
    val entryShowCreditDue = txnPrefs.optBoolean("entryShowCreditDue", true)
    val termsEnabled = txnPrefs.optBoolean("termsEnabled", true)
    val defaultTermsText = txnPrefs.optString("termsText", "")

    val firmChoices = remember(activeCompanyName, availableCompanyNames) {
        (listOf(activeCompanyName) + availableCompanyNames).filter { it.isNotBlank() }.distinct()
    }

    val resolvedDocMode = if (isPurchase && !docMode.isPurchase) SalesDocMode.PURCHASE else docMode
    val nextPreviewDocNo = remember(allVouchers, firmSettings, resolvedDocMode) {
        DateAndSeriesUtils.nextLocalSequentialNumber(resolvedDocMode.voucherType, firmSettings, allVouchers)
    }
    var voucherCounter by remember(isPurchase, resolvedDocMode) {
        mutableIntStateOf(1)
    }
    var isCreditSale by remember(isPurchase, resolvedDocMode, cashSaleByDefault) {
        mutableStateOf(!cashSaleByDefault)
    }
    var selectedFirm by remember(activeCompanyName) { mutableStateOf(activeCompanyName) }
    var invoiceNumber by remember(voucherCounter, nextPreviewDocNo) {
        mutableStateOf(nextPreviewDocNo)
    }
    val todaySlash = remember { SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()) }
    val defaultDueSlash = remember(defaultTermsDays) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, defaultTermsDays)
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(cal.time)
    }
    val defaultTermsLabel = remember(defaultTermsDays) {
        when (defaultTermsDays) {
            0 -> "Due On Receipt"
            7 -> "Net 7 Days"
            15 -> "Net 15 Days"
            30 -> "Net 30 Days"
            45 -> "Net 45 Days"
            60 -> "Net 60 Days"
            else -> "Net $defaultTermsDays Days"
        }
    }
    var supplierInvoiceNo by remember(isPurchase, resolvedDocMode) { mutableStateOf("") }
    var supplierInvoiceDate by remember(isPurchase, resolvedDocMode) { mutableStateOf(todaySlash) }
    var invoiceDate by remember { mutableStateOf(todaySlash) }
    var invoiceTime by remember { mutableStateOf(DateAndSeriesUtils.nowTimeLabel()) }

    var selectedParty by remember(initialParty?.id, isPurchase, resolvedDocMode) {
        mutableStateOf(initialParty)
    }
    var partySearchText by remember(selectedParty?.id) {
        mutableStateOf(selectedParty?.name ?: "")
    }
    var origDocNumber by remember(resolvedDocMode, selectedParty?.id) { mutableStateOf("") }
    var origDocMenuExpanded by remember { mutableStateOf(false) }
    var selectedPartyGroup by remember { mutableStateOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL) }
    var selectedItemCategory by remember { mutableStateOf(ITEM_SEARCH_ALL_CATEGORIES) }
    var billingName by remember { mutableStateOf("") }
    var paymentTerms by remember(defaultTermsLabel) { mutableStateOf(defaultTermsLabel) }
    var dueDate by remember(defaultDueSlash) { mutableStateOf(defaultDueSlash) }

    // Line items added to this new sale voucher
    val lineItems = remember { mutableStateListOf<SaleLineItem>() }
    val activeGodowns = remember(godowns) { godowns.filter { it.isActive && !it.isDeleted } }
    var selectedHeaderGodownId by remember(resolvedDocMode.isPurchase, godownDefaultAllocationEnabled, defaultPurchaseGodownId, defaultSalesGodownId, activeGodowns) {
        val initId = if (!godownDefaultAllocationEnabled) {
            // Master Switch OFF: ignore Default Purchase/Sales Godown preferences; start on primary/first active Godown for NEW items only
            activeGodowns.firstOrNull { it.isDefault }?.id
                ?: activeGodowns.firstOrNull()?.id
                ?: ""
        } else {
            val prefId = if (resolvedDocMode.isPurchase) defaultPurchaseGodownId else defaultSalesGodownId
            prefId.takeIf { id -> activeGodowns.any { it.id == id } }
                ?: activeGodowns.firstOrNull { if (resolvedDocMode.isPurchase) it.isDefaultPurchase else it.isDefaultSales }?.id
                ?: activeGodowns.firstOrNull { it.isDefault }?.id
                ?: activeGodowns.firstOrNull()?.id
                ?: ""
        }
        mutableStateOf(initId)
    }
    var headerGodownMenuExpanded by remember { mutableStateOf(false) }
    var pendingNegativeStockProceedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingNegativeStockIssues by remember { mutableStateOf<List<GodownStockCheckIssue>>(emptyList()) }

    var overallDiscountPercentText by remember { mutableStateOf("") }
    var overallDiscountAmountText by remember { mutableStateOf("") }
    var redeemPointsText by remember(selectedParty?.id, resolvedDocMode) { mutableStateOf("") }
    var isRcmChecked by remember(isPurchase, resolvedDocMode) { mutableStateOf(false) }
    var isBlockedItcChecked by remember(isPurchase, resolvedDocMode) { mutableStateOf(false) }

    val loyaltyConfig = remember(firmSettings.firmKey, firmSettings.updatedAt, firmSettings.extraSettingsJson) {
        WindowsLoyaltyEngine.parseConfig(firmSettings)
    }
    val partyLoyaltyAccount = remember(selectedParty?.id, loyaltyAccounts) {
        selectedParty?.let { p -> loyaltyAccounts.firstOrNull { it.partyId == p.id } }
    }
    val isLoyaltyEligible = !resolvedDocMode.isPurchase &&
        !resolvedDocMode.isCreditNote &&
        !resolvedDocMode.isLedgerNeutral &&
        loyaltyConfig.enabled &&
        selectedParty != null &&
        !WindowsLoyaltyEngine.isWalkInParty(selectedParty?.id, selectedParty?.name) &&
        (partyLoyaltyAccount?.isActive != false)

    val isInterState = WindowsInvoiceMathEngine.determineIsInterState(
        supplierState = companyState,
        supplierGstin = companyGstin,
        placeOfSupply = selectedParty?.stateCode?.ifBlank { selectedParty?.state } ?: "",
        partyGstin = selectedParty?.gstin ?: "",
        enablePosDetermination = firmSettings.enablePosDetermination
    )
    val extraDiscPctVal = overallDiscountPercentText.toDoubleOrNull() ?: 0.0
    val extraDiscAmtVal = overallDiscountAmountText.toDoubleOrNull() ?: 0.0
    val mappedLineInputs = lineItems.map { it.toWindowsLineInput(stockItems) }
    val preLoyaltyInvoice = WindowsInvoiceMathEngine.calculateInvoiceTotals(
        lines = mappedLineInputs,
        config = WindowsInvoiceMathEngine.InvoiceMathConfig(
            isTaxActive = firmSettings.enableGstBilling,
            isComposition = firmSettings.compositionScheme,
            isRcm = resolvedDocMode.isPurchase && enableRcm && isRcmChecked,
            isPurchase = resolvedDocMode.isPurchase,
            isInterState = isInterState,
            taxInclusiveDefault = if (resolvedDocMode.isPurchase) false else firmSettings.taxInclusiveDefault,
            extraDiscPct = extraDiscPctVal,
            extraDiscAmt = extraDiscAmtVal,
            roundOffEnabled = false
        )
    )
    val loyaltyCheckout = WindowsLoyaltyEngine.calculateLoyaltyCheckout(
        grossBillTotal = preLoyaltyInvoice.payableToParty,
        taxableSubtotal = preLoyaltyInvoice.taxableValue,
        availablePoints = partyLoyaltyAccount?.availablePoints ?: 0,
        requestedRedeemPoints = redeemPointsText.toIntOrNull() ?: 0,
        isCustomerEligible = isLoyaltyEligible,
        config = loyaltyConfig
    )
    val computedInvoice = WindowsInvoiceMathEngine.calculateInvoiceTotals(
        lines = mappedLineInputs,
        config = WindowsInvoiceMathEngine.InvoiceMathConfig(
            isTaxActive = firmSettings.enableGstBilling,
            isComposition = firmSettings.compositionScheme,
            isRcm = resolvedDocMode.isPurchase && enableRcm && isRcmChecked,
            isPurchase = resolvedDocMode.isPurchase,
            isInterState = isInterState,
            taxInclusiveDefault = if (resolvedDocMode.isPurchase) false else firmSettings.taxInclusiveDefault,
            extraDiscPct = extraDiscPctVal,
            extraDiscAmt = extraDiscAmtVal,
            loyaltyDiscount = loyaltyCheckout.loyaltyDiscount,
            roundOffEnabled = firmSettings.roundOffEnabled,
            roundOffMethod = firmSettings.roundOffMethod,
            roundOffStep = firmSettings.roundOffStep
        )
    )

    val subtotalTaxable = computedInvoice.taxableValue
    val estimatedGst = computedInvoice.totalGst
    val grossWithGst = WindowsInvoiceMathEngine.roundMoney(subtotalTaxable + estimatedGst + computedInvoice.extraDiscountAmount)
    val overallDiscountRupees = computedInvoice.extraDiscountAmount
    val totalPayable = computedInvoice.payableToParty

    var receivedAmountText by remember { mutableStateOf("0.00") }
    var paymentType by remember(isPurchase, resolvedDocMode, cashSaleByDefault) {
        mutableStateOf(
            when {
                resolvedDocMode.isCreditNote && resolvedDocMode.isPurchase -> "Debit A/c Adjust"
                resolvedDocMode.isCreditNote -> "Credit A/c Adjust"
                cashSaleByDefault -> "Cash in Hand"
                else -> "Bank Transfer (NEFT)"
            }
        )
    }
    var notes by remember(firmSettings.firmKey, firmSettings.updatedAt) {
        mutableStateOf(if (termsEnabled && defaultTermsText.isNotBlank()) defaultTermsText else "")
    }

    // Sub-page & dropdown states
    var showAddItemPage by remember { mutableStateOf(false) }
    var showBillScanner by remember { mutableStateOf(false) }
    var editingLineItem by remember { mutableStateOf<SaleLineItem?>(null) }
    var showPartyPicker by remember { mutableStateOf(false) }
    var firmMenuExpanded by remember { mutableStateOf(false) }
    var dateMenuExpanded by remember { mutableStateOf(false) }
    var timeMenuExpanded by remember { mutableStateOf(false) }
    var partyGroupMenuExpanded by remember { mutableStateOf(false) }
    var itemCategoryMenuExpanded by remember { mutableStateOf(false) }
    var termsMenuExpanded by remember { mutableStateOf(false) }
    var dueDateMenuExpanded by remember { mutableStateOf(false) }
    var paymentTypeExpanded by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    // Full-screen Add Items to Sale sub-page (preserving all voucher state above)
    if (showAddItemPage) {
        AddItemToSaleScreen(
            invoiceNumber = "#$invoiceNumber",
            editingItem = editingLineItem,
            stockItems = stockItems,
            firmSettings = firmSettings,
            isPurchase = resolvedDocMode.isPurchase,
            initialCategory = selectedItemCategory,
            onCategoryChange = { updatedCat -> selectedItemCategory = updatedCat },
            onBack = {
                showAddItemPage = false
                editingLineItem = null
            },
            onAddItemToInvoice = { savedItem ->
                val splitRows = com.example.util.GodownSplitUtils.splitSaleLineItemByAllocations(savedItem)
                val idx = lineItems.indexOfFirst { it.id == savedItem.id }
                if (idx >= 0) {
                    lineItems.removeAt(idx)
                    lineItems.addAll(idx, splitRows)
                } else {
                    lineItems.addAll(splitRows)
                }
                if (!isCreditSale) {
                    val updatedGross = lineItems.sumOf { it.lineTotal }
                    val disc = (overallDiscountAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, updatedGross)
                    receivedAmountText = DecimalPlacesUtils.formatAmountRaw((updatedGross - disc).coerceAtLeast(0.0), dp)
                }
                showAddItemPage = false
                editingLineItem = null
            },
            godownManagementEnabled = godownManagementEnabled,
            godowns = activeGodowns,
            godownStock = godownStock,
            defaultGodownId = selectedHeaderGodownId,
            godownAllocationMode = godownAllocationMode,
            requireExplicitGodown = false,
            allowAutoAllocation = godownDefaultAllocationEnabled,
            onSuggestAllocations = onSuggestAllocations
        )
        return
    }

    fun commitSave(generateAndClose: Boolean) {
        val received = if (isCreditSale && !resolvedDocMode.isCreditNote) {
            (receivedAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalPayable)
        } else {
            (receivedAmountText.toDoubleOrNull() ?: totalPayable).coerceIn(0.0, totalPayable)
        }
        val avgGst = computedInvoice.dominantGstRate
        val combinedNotes = buildString {
            if (resolvedDocMode.isCreditNote && origDocNumber.isNotBlank()) {
                append("Orig Doc #: ${origDocNumber.trim()} • ")
            }
            if (isPurchase && !resolvedDocMode.isCreditNote && supplierInvoiceNo.isNotBlank()) {
                append("Sup Inv: ${supplierInvoiceNo.trim()} (${supplierInvoiceDate.trim()}) • ")
            }
            if (billingNameOverride && billingName.isNotBlank()) append("Billing: ${billingName.trim()} • ")
            if (dueDatesAndTerms) append(paymentTerms)
            if (notes.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(notes.trim())
            }
        }
        val headerGodownName = activeGodowns.firstOrNull { it.id == selectedHeaderGodownId }?.name ?: ""
        val mappedLines = lineItems.map { li ->
            val input = li.toWindowsLineInput(stockItems)
            if (godownManagementEnabled && godownDefaultAllocationEnabled && input.godownId.isBlank() && selectedHeaderGodownId.isNotBlank()) {
                input.copy(godownId = selectedHeaderGodownId, godownName = headerGodownName)
            } else {
                input
            }
        }
        val formattedDateLabel = DateAndSeriesUtils.formatDisplayDate(invoiceDate)
        val effectiveTimeLabel = if (addTimeToVoucher) invoiceTime else ""
        if (onSaveVoucherWithParityMeta != null) {
            onSaveVoucherWithParityMeta(
                selectedParty,
                invoiceNumber,
                formattedDateLabel,
                effectiveTimeLabel,
                totalPayable,
                received,
                avgGst,
                paymentType,
                combinedNotes,
                !generateAndClose,
                mappedLines,
                if (showOverallDiscount) extraDiscPctVal else 0.0,
                if (showOverallDiscount) extraDiscAmtVal else 0.0,
                origDocNumber.trim(),
                loyaltyCheckout.loyaltyDiscount,
                loyaltyCheckout.redeemedPoints,
                resolvedDocMode.isPurchase && isRcmChecked,
                resolvedDocMode.isPurchase && isBlockedItcChecked
            )
        } else if (onSaveVoucherWithLines != null) {
            onSaveVoucherWithLines(
                selectedParty,
                invoiceNumber,
                formattedDateLabel,
                effectiveTimeLabel,
                totalPayable,
                received,
                avgGst,
                paymentType,
                combinedNotes,
                !generateAndClose,
                mappedLines,
                if (showOverallDiscount) extraDiscPctVal else 0.0,
                if (showOverallDiscount) extraDiscAmtVal else 0.0,
                origDocNumber.trim()
            )
        } else {
            onSaveVoucher(
                selectedParty,
                invoiceNumber,
                formattedDateLabel,
                effectiveTimeLabel,
                totalPayable,
                received,
                avgGst,
                paymentType,
                combinedNotes,
                !generateAndClose
            )
        }
        if (!generateAndClose) {
            // Save & New: reset draft form with incremented invoice number
            voucherCounter += 1
            lineItems.clear()
            overallDiscountPercentText = ""
            overallDiscountAmountText = ""
            redeemPointsText = ""
            isRcmChecked = false
            isBlockedItcChecked = false
            receivedAmountText = "0.00"
            origDocNumber = ""
            supplierInvoiceNo = ""
            billingName = ""
            notes = ""
            isCreditSale = true
        }
    }

    fun triggerSave(generateAndClose: Boolean) {
        if (lineItems.isEmpty() || totalPayable <= 0.0) {
            onShowFeedback("Please tap Add Items to add at least one product")
            return
        }
        if (godownManagementEnabled && !godownDefaultAllocationEnabled && activeGodowns.isNotEmpty()) {
            val missing = lineItems.firstOrNull { li ->
                val hasAlloc = li.allocationsJson.isNotBlank() && li.allocationsJson.trim().startsWith("[") && li.allocationsJson.trim() != "[]"
                li.godownId.isBlank() && !hasAlloc
            }
            if (missing != null) {
                onShowFeedback("Please select a Godown for ${missing.name}")
                return
            }
        }
        val isSaleConsuming = !resolvedDocMode.isPurchase && !resolvedDocMode.isCreditNote && !resolvedDocMode.isLedgerNeutral
        if (isSaleConsuming && godownManagementEnabled) {
            val issues = evaluateGodownSaleStockIssues(
                lineItems = lineItems,
                stockItems = stockItems,
                godowns = activeGodowns,
                godownStock = godownStock,
                fallbackGodownId = if (godownDefaultAllocationEnabled) selectedHeaderGodownId else ""
            )
            if (issues.isNotEmpty()) {
                if (firmSettings.stopSaleOnNegativeStock) {
                    val first = issues.first()
                    onShowFeedback("Blocked: ${first.itemName} in ${first.godownName} has Avail ${first.availLabel}, Req ${first.reqLabel} (Stop Sale on Negative Stock ON)")
                    return
                } else {
                    pendingNegativeStockIssues = issues
                    pendingNegativeStockProceedAction = { commitSave(generateAndClose) }
                    return
                }
            }
        }
        commitSave(generateAndClose)
    }

    val selectablePartyGroups = remember(partyGroups) {
        partyGroups
            .asSequence()
            .filter { it.isActive && !it.isDeleted && it.name.isNotBlank() }
            .map { it.name.trim() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .toList()
    }
    val selectableItemCategories = remember(stockItems) {
        val dynamicCats = stockItems
            .asSequence()
            .filter { !it.isDeleted }
            .mapNotNull { item ->
                item.category.trim().ifBlank { item.brand.trim() }.takeIf { it.isNotBlank() }
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .toList()
        listOf(ITEM_SEARCH_ALL_CATEGORIES) + dynamicCats
    }
    LaunchedEffect(selectableItemCategories) {
        if (selectedItemCategory != ITEM_SEARCH_ALL_CATEGORIES &&
            selectableItemCategories.none { it.equals(selectedItemCategory, ignoreCase = true) }
        ) {
            selectedItemCategory = ITEM_SEARCH_ALL_CATEGORIES
        }
    }
    LaunchedEffect(selectablePartyGroups) {
        if (!com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) &&
            selectablePartyGroups.none { it.equals(selectedPartyGroup, ignoreCase = true) }
        ) {
            selectedPartyGroup = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
        }
    }

    val matchingParties = remember(partySearchText, allParties, selectedParty?.id, selectedPartyGroup) {
        val q = partySearchText.trim()
        val currentName = selectedParty?.name ?: ""
        if (q.isEmpty() || (selectedParty != null && q.equals(currentName, ignoreCase = true))) {
            emptyList()
        } else {
            allParties.filter {
                (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) ||
                    it.partyGroup.equals(selectedPartyGroup, ignoreCase = true)) &&
                    (it.name.contains(q, ignoreCase = true) ||
                    it.billingAddress.contains(q, ignoreCase = true) ||
                    it.area.contains(q, ignoreCase = true) ||
                    it.phone.contains(q, ignoreCase = true) ||
                    it.gstin.contains(q, ignoreCase = true))
            }.take(5)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoucherPageBg)
            .imePadding()
    ) {
        // Unified Deep Navy Top Header
        BuildXTopBar(
            title = if (resolvedDocMode == SalesDocMode.PURCHASE) "Add Purchase" else resolvedDocMode.createTitle,
            subtitle = "$invoiceNumber • Today",
            badgeText = resolvedDocMode.draftBadge,
            onBack = onBack,
            backTestTag = "new_sale_voucher_back_button"
        )

        // Scrollable Body with zero-recomposition scrollbar & mouse click-drag
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .testTag("new_sale_voucher_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Godown Selector Strip (visible whenever Godown Management is ON; when Defaults OFF, sets Godown for NEW items only)
                if (godownManagementEnabled && activeGodowns.isNotEmpty()) {
                    val activeHdrG = activeGodowns.firstOrNull { it.id == selectedHeaderGodownId } ?: activeGodowns.first()
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (godownDefaultAllocationEnabled) Color.White else Color(0xFFEEF2FF),
                            border = BorderStroke(1.dp, if (godownDefaultAllocationEnabled) SlateBorder else Color(0xFFA5B4FC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { headerGodownMenuExpanded = true }
                                .testTag("new_voucher_godown_selector")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warehouse,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (godownDefaultAllocationEnabled) {
                                            "Godown: ${activeHdrG.name} (${activeHdrG.code})"
                                        } else {
                                            "New Item Godown: ${activeHdrG.name} (${activeHdrG.code})"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Select godown",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = headerGodownMenuExpanded,
                            onDismissRequest = { headerGodownMenuExpanded = false }
                        ) {
                            activeGodowns.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text("${g.name} (${g.code})") },
                                    onClick = {
                                        selectedHeaderGodownId = g.id
                                        headerGodownMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 1. Voucher Type Segmented Controller OR Orig Doc # bar (Credit Note / Debit Note)
                if (resolvedDocMode.isCreditNote) {
                    val isDebitNote = resolvedDocMode.isPurchase
                    val targetOrigType = if (isDebitNote) VoucherType.PURCHASE else VoucherType.SALE
                    val partyOrigDocs = remember(selectedParty?.id, selectedParty?.name, allVouchers, targetOrigType) {
                        val p = selectedParty
                        if (p == null) {
                            emptyList()
                        } else {
                            allVouchers.filter { v ->
                                v.voucherType == targetOrigType && (
                                    (v.partyId > 0L && v.partyId == p.id) ||
                                        v.partyName.equals(p.name, ignoreCase = true)
                                    )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Orig Doc #:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selectedParty == null) SurfaceContainer else VoucherFieldBg,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .then(
                                            if (selectedParty == null) {
                                                Modifier.clickable { showPartyPicker = true }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (selectedParty == null) {
                                                Text(
                                                    text = if (isDebitNote) "Select Supplier first" else "Select Customer first",
                                                    fontSize = 13.sp,
                                                    color = SlateMuted
                                                )
                                            } else {
                                                if (origDocNumber.isEmpty()) {
                                                    Text(
                                                        text = when {
                                                            isDebitNote && partyOrigDocs.isNotEmpty() -> "Select or enter Orig Bill #"
                                                            isDebitNote -> "Enter Orig Bill #"
                                                            partyOrigDocs.isNotEmpty() -> "Select or enter Orig Inv #"
                                                            else -> "Enter Orig Invoice #"
                                                        },
                                                        fontSize = 13.sp,
                                                        color = SlateMuted
                                                    )
                                                }
                                                BasicTextField(
                                                    value = origDocNumber,
                                                    onValueChange = { origDocNumber = it },
                                                    singleLine = true,
                                                    cursorBrush = SolidColor(Secondary),
                                                    textStyle = TextStyle(
                                                        fontFamily = InterFontFamily,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("credit_note_orig_doc_input")
                                                )
                                            }
                                        }
                                        if (selectedParty != null && partyOrigDocs.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = "Select original document",
                                                tint = SlateMuted,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .clickable { origDocMenuExpanded = true }
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = origDocMenuExpanded,
                                    onDismissRequest = { origDocMenuExpanded = false }
                                ) {
                                    partyOrigDocs.forEach { inv ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${inv.voucherNumber} • ${inv.dateLabel} • ${formatInr(inv.amount)}")
                                            },
                                            onClick = {
                                                origDocNumber = inv.voucherNumber
                                                origDocMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (!resolvedDocMode.isLedgerNeutral) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            VoucherTypeSegmentButton(
                                label = if (isPurchase) "Credit Purchase" else "Credit Sale",
                                icon = Icons.Rounded.HourglassTop,
                                selected = isCreditSale,
                                testTag = "voucher_type_credit",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isCreditSale = true
                                    receivedAmountText = "0.00"
                                }
                            )
                            VoucherTypeSegmentButton(
                                label = if (isPurchase) "Cash Purchase (Paid)" else "Cash Sale (Paid)",
                                icon = Icons.Rounded.Payments,
                                selected = !isCreditSale,
                                testTag = "voucher_type_cash",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isCreditSale = false
                                    receivedAmountText = DecimalPlacesUtils.formatAmountRaw(totalPayable, dp)
                                }
                            )
                        }
                    }
                }

                // 2. Compact Document Meta Summary Card (Firm + Invoice/Bill No / Date / Time + Purchase Supplier Inv)
                VoucherFormCard {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { firmMenuExpanded = true }
                                .padding(vertical = 1.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Firm:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateMuted
                                )
                                Text(
                                    text = selectedFirm,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Select firm",
                                tint = SlateMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = firmMenuExpanded,
                            onDismissRequest = { firmMenuExpanded = false }
                        ) {
                            firmChoices.forEach { firm ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = firm,
                                            fontWeight = if (firm == selectedFirm) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        selectedFirm = firm
                                        firmMenuExpanded = false
                                        if (firm != activeCompanyName) {
                                            onSwitchCompanyByName?.invoke(firm)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Compact 3-column Invoice No / Date / Time strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(VoucherFieldBg)
                            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.15f)) {
                            Text(
                                text = resolvedDocMode.numberFieldLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMuted
                            )
                            BasicTextField(
                                value = invoiceNumber,
                                onValueChange = { invoiceNumber = it },
                                singleLine = true,
                                cursorBrush = SolidColor(Secondary),
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.padding(top = 1.dp)
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val cal = Calendar.getInstance()
                                        val iso = DateAndSeriesUtils.toIsoDate(invoiceDate)
                                        val parts = iso.split("-")
                                        if (parts.size == 3) {
                                            parts[0].toIntOrNull()?.let { cal.set(Calendar.YEAR, it) }
                                            parts[1].toIntOrNull()?.let { cal.set(Calendar.MONTH, it - 1) }
                                            parts[2].toIntOrNull()?.let { cal.set(Calendar.DAY_OF_MONTH, it) }
                                        }
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                invoiceDate = String.format(Locale.US, "%02d/%02d/%04d", d, m + 1, y)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                            ) {
                                Text(
                                    text = "DATE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted
                                )
                                Text(
                                    text = invoiceDate,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 1.dp)
                                )
                            }
                        }

                        if (addTimeToVoucher) {
                            Box(modifier = Modifier.weight(0.9f)) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { timeMenuExpanded = true }
                                ) {
                                    Text(
                                        text = "TIME",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateMuted
                                    )
                                    Text(
                                        text = invoiceTime,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 1.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = timeMenuExpanded,
                                    onDismissRequest = { timeMenuExpanded = false }
                                ) {
                                    TimeOptions.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t) },
                                            onClick = {
                                                invoiceTime = t
                                                timeMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact Supplier Invoice No & Date strip inside Meta Card (Purchase only)
                    if (isPurchase && !resolvedDocMode.isCreditNote) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.15f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoucherFieldBg)
                                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "SUPPLIER INV NO.",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 1.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (supplierInvoiceNo.isEmpty()) {
                                        Text(
                                            text = "e.g. SUP-104",
                                            fontSize = 12.sp,
                                            color = SlateMuted.copy(alpha = 0.7f)
                                        )
                                    }
                                    BasicTextField(
                                        value = supplierInvoiceNo,
                                        onValueChange = { supplierInvoiceNo = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("purchase_supplier_inv_no_input")
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoucherFieldBg)
                                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "SUPPLIER INV DATE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 1.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (supplierInvoiceDate.isEmpty()) {
                                        Text(
                                            text = "DD/MM/YYYY",
                                            fontSize = 12.sp,
                                            color = SlateMuted.copy(alpha = 0.7f)
                                        )
                                    }
                                    BasicTextField(
                                        value = supplierInvoiceDate,
                                        onValueChange = { supplierInvoiceDate = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("purchase_supplier_inv_date_input")
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Party & Linked Item Category Selector Card
                VoucherFormCard {
                    val isItemCatActive = selectedItemCategory != ITEM_SEARCH_ALL_CATEGORIES
                    val isPartyGroupActive = !com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Item Category Dropdown (linked with Add Items screen)
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isItemCatActive) SurfaceContainerHigh else SurfaceContainer,
                                border = BorderStroke(1.dp, if (isItemCatActive) Primary else SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { itemCategoryMenuExpanded = true }
                                    .testTag("voucher_item_category_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = if (isItemCatActive) Primary else SlateMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = selectedItemCategory,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isItemCatActive) Primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select item category",
                                        tint = if (isItemCatActive) Primary else SlateMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = itemCategoryMenuExpanded,
                                onDismissRequest = { itemCategoryMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                selectableItemCategories.forEach { cat ->
                                    val isSelected = cat.equals(selectedItemCategory, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = cat,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            selectedItemCategory = cat
                                            itemCategoryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Right: Party Group Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isPartyGroupActive) SurfaceContainerHigh else SurfaceContainer,
                                border = BorderStroke(1.dp, if (isPartyGroupActive) Primary else SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { partyGroupMenuExpanded = true }
                                    .testTag("voucher_party_group_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = if (isPartyGroupActive) Primary else SlateMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = selectedPartyGroup,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPartyGroupActive) Primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select party group",
                                        tint = if (isPartyGroupActive) Primary else SlateMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = partyGroupMenuExpanded,
                                onDismissRequest = { partyGroupMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                (listOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL) + selectablePartyGroups).forEach { group ->
                                    val isSelected = group.equals(selectedPartyGroup, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = group,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            selectedPartyGroup = group
                                            partyGroupMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Customer / Supplier search input (compact)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VoucherFieldBg,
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (partySearchText.isEmpty()) {
                                    Text(
                                        text = if (isPurchase) "Search supplier name or mobile..." else "Search customer name or mobile...",
                                        fontSize = 14.sp,
                                        color = SlateMuted
                                    )
                                }
                                BasicTextField(
                                    value = partySearchText,
                                    onValueChange = {
                                        partySearchText = it
                                        if (it.isBlank()) {
                                            selectedParty = null
                                        }
                                    },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("new_sale_party_search_input")
                                )
                            }
                            Text(
                                text = "Change",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showPartyPicker = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Matching party suggestions while typing
                    if (matchingParties.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            matchingParties.forEach { p ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SurfaceContainer,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedParty = p
                                            partySearchText = p.name
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val separateAddr = p.billingAddress.ifBlank { p.area }
                                            if (separateAddr.isNotBlank() || p.gstin.isNotBlank()) {
                                                Text(
                                                    text = listOfNotNull(
                                                        separateAddr.takeIf { it.isNotBlank() },
                                                        p.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
                                                    ).joinToString(" • "),
                                                    fontSize = 10.sp,
                                                    color = SlateMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatInr(p.balance),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ReceivableText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Receivable Status Strip matching HTML (only when a party is selected)
                    val activeParty = selectedParty
                    if (activeParty != null) {
                    val isPayable = activeParty.type == PartyType.PAYABLE
                    if (entryShowCreditDue) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isPayable) PayableBg else ReceivableBg)
                                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isPayable) PayableSubText else ReceivableDot)
                                )
                                Text(
                                    text = if (isPayable) "Payable:" else "Receivable:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isPayable) PayableText else ReceivableText
                                )
                                Text(
                                    text = formatInr(activeParty.balance),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPayable) PayableText else ReceivableText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceContainerHigh
                            ) {
                                Text(
                                    text = activeParty.partyGroup,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    val partyMetaLine = listOfNotNull(
                        activeParty.gstin.takeIf { entryShowGstin && it.isNotBlank() }?.let { "GSTIN: $it" },
                        activeParty.billingAddress.ifBlank { activeParty.area }.takeIf { entryShowBillingAddr && it.isNotBlank() }
                    ).joinToString(" • ")
                    if (partyMetaLine.isNotBlank()) {
                        Text(
                            text = partyMetaLine,
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                    }

                    // Billing Name (Optional) - compact inline field
                    if (billingNameOverride) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VoucherFieldBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (billingName.isEmpty()) {
                                    Text(
                                        text = "Billing Name (Optional) — alternate entity...",
                                        fontSize = 12.sp,
                                        color = SlateMuted.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = billingName,
                                    onValueChange = { billingName = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Pmt. Terms & Due Date 2-column compact strip
                    if (dueDatesAndTerms) Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = VoucherFieldBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { termsMenuExpanded = true }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(
                                        text = "PMT. TERMS",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateMuted
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 1.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = paymentTerms,
                                            fontSize = 13.sp,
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
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = termsMenuExpanded,
                                onDismissRequest = { termsMenuExpanded = false }
                            ) {
                                PaymentTermsOptions.forEach { term ->
                                    DropdownMenuItem(
                                        text = { Text(term) },
                                        onClick = {
                                            paymentTerms = term
                                            termsMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = VoucherFieldBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cal = Calendar.getInstance()
                                        val iso = DateAndSeriesUtils.toIsoDate(dueDate)
                                        val parts = iso.split("-")
                                        if (parts.size == 3) {
                                            parts[0].toIntOrNull()?.let { cal.set(Calendar.YEAR, it) }
                                            parts[1].toIntOrNull()?.let { cal.set(Calendar.MONTH, it - 1) }
                                            parts[2].toIntOrNull()?.let { cal.set(Calendar.DAY_OF_MONTH, it) }
                                        }
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                dueDate = String.format(Locale.US, "%02d/%02d/%04d", d, m + 1, y)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(
                                        text = "DUE DATE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateMuted
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 1.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dueDate,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Billed Items Section + "+ Add Items" Button
                if (lineItems.isNotEmpty()) {
                    VoucherFormCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Billed Items (${lineItems.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${lineItems.sumOf { it.quantity }} Pcs",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                        }
                        val isSaleStockCheck = !resolvedDocMode.isPurchase && !resolvedDocMode.isCreditNote && !resolvedDocMode.isLedgerNeutral
                        lineItems.forEach { item ->
                            VoucherLineItemRow(
                                item = item,
                                godownManagementEnabled = godownManagementEnabled,
                                isSaleStockCheck = isSaleStockCheck,
                                stockItems = stockItems,
                                godowns = activeGodowns,
                                godownStock = godownStock,
                                fallbackGodownId = if (godownDefaultAllocationEnabled) selectedHeaderGodownId else "",
                                onEdit = {
                                    editingLineItem = item
                                    showAddItemPage = true
                                },
                                onDelete = {
                                    lineItems.remove(item)
                                    if (!isCreditSale) {
                                        val updatedGross = lineItems.sumOf { it.lineTotal }
                                        receivedAmountText = DecimalPlacesUtils.formatAmountRaw(updatedGross, dp)
                                    }
                                }
                            )
                        }
                    }
                }

                if (pendingNegativeStockProceedAction != null && pendingNegativeStockIssues.isNotEmpty()) {
                    GodownNegativeStockWarningDialog(
                        issues = pendingNegativeStockIssues,
                        onProceed = {
                            val act = pendingNegativeStockProceedAction
                            pendingNegativeStockProceedAction = null
                            pendingNegativeStockIssues = emptyList()
                            act?.invoke()
                        },
                        onDismiss = {
                            pendingNegativeStockProceedAction = null
                            pendingNegativeStockIssues = emptyList()
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceContainerHigh,
                        border = BorderStroke(1.dp, Secondary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                editingLineItem = null
                                showAddItemPage = true
                            }
                            .testTag("new_sale_add_items_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Items",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showBillScanner = true }
                            .testTag("new_sale_scan_bill_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = "Scan Bill",
                                tint = Color(0xFF047857),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Scan Bill",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 5. Calculation & Tax Breakdown Card
                VoucherFormCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Subtotal (Taxable Value):",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                        Text(
                            text = formatInr(subtotalTaxable),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val activeGstPct = computedInvoice.dominantGstRate.takeIf { it > 0 }
                        ?: lineItems.firstOrNull()?.gstPercent ?: 18
                    val gstLabel = if (computedInvoice.isBillOfSupply || estimatedGst <= 0.009) {
                        "Estimated GST (0%):"
                    } else if (computedInvoice.isInterState) {
                        "Estimated GST (IGST $activeGstPct%):"
                    } else {
                        val halfGstStr = if (activeGstPct % 2 == 0) "${activeGstPct / 2}%" else "${activeGstPct / 2.0}%"
                        "Estimated GST (CGST $halfGstStr + SGST $halfGstStr):"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = gstLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                        Text(
                            text = formatInr(estimatedGst),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Overall Discount (% and ₹)
                    if (showOverallDiscount) Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Overall Discount:",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoucherCompactDiscountField(
                                prefix = "%",
                                value = overallDiscountPercentText,
                                widthDp = 64,
                                onValueChange = { raw ->
                                    overallDiscountPercentText = raw
                                    if (raw.isBlank()) {
                                        overallDiscountAmountText = ""
                                    } else {
                                        val pct = (raw.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                                        val amt = grossWithGst * (pct / 100.0)
                                        overallDiscountAmountText = if (amt > 0.009) DecimalPlacesUtils.formatAmountRaw(amt, dp) else ""
                                    }
                                }
                            )
                            VoucherCompactDiscountField(
                                prefix = "₹",
                                value = overallDiscountAmountText,
                                widthDp = 82,
                                onValueChange = { raw ->
                                    overallDiscountAmountText = raw
                                    if (raw.isBlank()) {
                                        overallDiscountPercentText = ""
                                    } else {
                                        val amt = raw.toDoubleOrNull() ?: 0.0
                                        if (grossWithGst > 0.0) {
                                            val pct = ((amt / grossWithGst) * 100.0).coerceIn(0.0, 100.0)
                                            overallDiscountPercentText = if (pct > 0.009) String.format(Locale.US, "%.1f", pct) else ""
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // Loyalty Points Checkout Redemption & Earn (Sale invoices, named parties only)
                    if (!resolvedDocMode.isPurchase && !resolvedDocMode.isCreditNote && !resolvedDocMode.isLedgerNeutral && loyaltyConfig.enabled) {
                        if (isLoyaltyEligible) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF5F3FF),
                                border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_sale_loyalty_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Loyalty (${partyLoyaltyAccount?.tier ?: "Silver"} • ${loyaltyCheckout.availablePoints} pts)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF5B21B6)
                                        )
                                        if (loyaltyCheckout.pointsEarned > 0) {
                                            Text(
                                                text = "+${loyaltyCheckout.pointsEarned} pts earn",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF047857)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            VoucherCompactDiscountField(
                                                prefix = "Pts",
                                                value = redeemPointsText,
                                                widthDp = 96,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter { it.isDigit() }
                                                    val parsed = digits.toIntOrNull() ?: 0
                                                    redeemPointsText = if (digits.isEmpty()) "" else parsed.coerceAtMost(loyaltyCheckout.maxRedeemablePoints).toString()
                                                }
                                            )
                                            if (loyaltyCheckout.maxRedeemablePoints > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color(0xFFEDE9FE),
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            redeemPointsText = loyaltyCheckout.maxRedeemablePoints.toString()
                                                        }
                                                ) {
                                                    Text(
                                                        text = "Max ${loyaltyCheckout.maxRedeemablePoints}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF5B21B6),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (loyaltyCheckout.loyaltyDiscount > 0.0) "- ${formatInr(loyaltyCheckout.loyaltyDiscount)}" else "Post-tax",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (loyaltyCheckout.loyaltyDiscount > 0.0) Color(0xFF047857) else SlateMuted
                                        )
                                    }
                                }
                            }
                        } else if (selectedParty == null || WindowsLoyaltyEngine.isWalkInParty(selectedParty?.id, selectedParty?.name)) {
                            Text(
                                text = "Select a saved customer to earn or redeem loyalty points (Walk-in ineligible).",
                                fontSize = 11.sp,
                                color = SlateMuted
                            )
                        }
                    }

                    // Purchase Tax Compliance Toggles (RCM & Sec 17(5) Blocked ITC)
                    if (resolvedDocMode.isPurchase && !resolvedDocMode.isCreditNote && !resolvedDocMode.isLedgerNeutral) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (enableRcm) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { isRcmChecked = !isRcmChecked }
                                            .testTag("new_purchase_rcm_toggle"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isRcmChecked,
                                            onCheckedChange = { isRcmChecked = it },
                                            colors = CheckboxDefaults.colors(checkedColor = Primary),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Reverse Charge Mechanism (RCM Applicable)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isBlockedItcChecked = !isBlockedItcChecked }
                                        .testTag("new_purchase_blocked_itc_toggle"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isBlockedItcChecked,
                                        onCheckedChange = { isBlockedItcChecked = it },
                                        colors = CheckboxDefaults.colors(checkedColor = Primary),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Sec 17(5) Blocked ITC (Capitalize GST to Cost)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (isRcmChecked && computedInvoice.rcmTaxLiability > 0.0) {
                                    Text(
                                        text = "RCM Tax Liability (Cash Payment): ${formatInr(computedInvoice.rcmTaxLiability)} • Payable to Supplier: ${formatInr(totalPayable)}",
                                        fontSize = 11.sp,
                                        color = Primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = VoucherDivider)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = resolvedDocMode.totalLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary
                        )
                        Text(
                            text = formatInr(totalPayable),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary,
                            modifier = Modifier.testTag("new_sale_total_payable")
                        )
                    }

                    if (!resolvedDocMode.isLedgerNeutral) {
                        // Received / Refunded Amount + Full Paid Pill
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        resolvedDocMode.isCreditNote -> "REFUNDED AMOUNT (₹)"
                                        isPurchase -> "PAID AMOUNT (₹)"
                                        else -> "RECEIVED AMOUNT (₹)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = SurfaceContainerHigh,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            isCreditSale = false
                                            receivedAmountText = DecimalPlacesUtils.formatAmountRaw(totalPayable, dp)
                                        }
                                        .testTag("new_sale_full_paid_btn")
                                ) {
                                    Text(
                                        text = if (resolvedDocMode.isCreditNote) "Full Refund" else "Full Paid",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Secondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoucherFieldBg,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "₹",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    BasicTextField(
                                        value = receivedAmountText,
                                        onValueChange = { receivedAmountText = it },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("new_sale_received_input")
                                    )
                                }
                            }
                        }

                        // Payment Type
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (resolvedDocMode.isCreditNote) "REFUND / ADJUST MODE" else "PAYMENT TYPE",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted
                            )
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = VoucherFieldBg,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { paymentTypeExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountBalance,
                                                contentDescription = null,
                                                tint = Secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = paymentType,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = "Select payment type",
                                            tint = SlateMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = paymentTypeExpanded,
                                    onDismissRequest = { paymentTypeExpanded = false }
                                ) {
                                    val modeOptions = when {
                                        resolvedDocMode.isCreditNote && resolvedDocMode.isPurchase ->
                                            listOf("Debit A/c Adjust", "Bank Transfer (NEFT)", "Cash Refund", "UPI / GPay", "Cheque")
                                        resolvedDocMode.isCreditNote ->
                                            listOf("Credit A/c Adjust", "Bank Transfer (NEFT)", "Cash Refund", "UPI / GPay", "Cheque")
                                        else -> PaymentModeOptions
                                    }
                                    modeOptions.forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(mode) },
                                            onClick = {
                                                paymentType = mode
                                                if (mode == "Credit A/c Adjust" || mode == "Debit A/c Adjust") {
                                                    isCreditSale = true
                                                    receivedAmountText = "0.00"
                                                }
                                                paymentTypeExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Description / Notes
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DESCRIPTION / NOTES",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateMuted
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VoucherFieldBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 76.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                if (notes.isEmpty()) {
                                    Text(
                                        text = if (resolvedDocMode == SalesDocMode.PURCHASE) {
                                            "Add purchase notes, terms or description (optional)..."
                                        } else {
                                            "Add ${resolvedDocMode.docSingular.lowercase(Locale.getDefault())} notes, terms or description (optional)..."
                                        },
                                        fontSize = 12.sp,
                                        color = SlateMuted.copy(alpha = 0.75f)
                                    )
                                }
                                BasicTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Sticky Bottom Dual Action Dock ("Save & New" + "Save & Generate") matching code_f51060eb.html
        Surface(
            color = Color.White,
            shadowElevation = 4.dp,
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
                        onClick = { triggerSave(generateAndClose = false) },
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceContainerHigh,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("new_sale_save_and_new_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save & New",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = { triggerSave(generateAndClose = true) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(48.dp)
                            .testTag("new_sale_save_and_generate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (resolvedDocMode != SalesDocMode.SALE && resolvedDocMode != SalesDocMode.PURCHASE) {
                                resolvedDocMode.saveButtonLabel
                            } else {
                                "Save & Generate"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showPartyPicker) {
        PartyPickerBottomSheet(
            parties = allParties,
            partyGroups = partyGroups,
            selectedPartyId = selectedParty?.id,
            selectedPartyGroup = selectedPartyGroup,
            onSelectPartyGroup = { selectedPartyGroup = it },
            onDismiss = { showPartyPicker = false },
            onSelectParty = { picked ->
                selectedParty = picked
                partySearchText = picked.name
                showPartyPicker = false
            }
        )
    }

    BillScannerController(
        showSourcePicker = showBillScanner,
        onDismissSourcePicker = { showBillScanner = false },
        stockItems = stockItems,
        isPurchase = resolvedDocMode.isPurchase,
        isInterState = isInterState,
        firmKey = firmSettings.firmKey,
        supplierKey = BillScanAliasStore.normalizeSupplierKey(selectedParty?.id, selectedParty?.name),
        supplierName = selectedParty?.name.orEmpty(),
        existingVouchers = allVouchers,
        onDetectedInvoiceNumber = { detectedNo ->
            if (resolvedDocMode.isPurchase && supplierInvoiceNo.isBlank()) {
                supplierInvoiceNo = detectedNo
            }
        },
        onCreateNewProduct = onCreateQuickStockItem,
        onConfirmItems = { scannedLines ->
            lineItems.addAll(scannedLines)
            if (!isCreditSale) {
                val updatedTotals = WindowsInvoiceMathEngine.calculateInvoiceTotals(
                    lines = lineItems.map { it.toWindowsLineInput(stockItems) },
                    config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                        isTaxActive = firmSettings.enableGstBilling,
                        isComposition = firmSettings.compositionScheme,
                        isPurchase = resolvedDocMode.isPurchase,
                        isInterState = isInterState,
                        taxInclusiveDefault = if (resolvedDocMode.isPurchase) false else firmSettings.taxInclusiveDefault,
                        extraDiscPct = extraDiscPctVal,
                        extraDiscAmt = extraDiscAmtVal,
                        roundOffEnabled = firmSettings.roundOffEnabled,
                        roundOffMethod = firmSettings.roundOffMethod,
                        roundOffStep = firmSettings.roundOffStep
                    )
                )
                receivedAmountText = DecimalPlacesUtils.formatAmountRaw(updatedTotals.payableToParty, dp)
            }
            onShowFeedback("Imported ${scannedLines.size} item(s) from scanned bill")
        },
        onShowFeedback = onShowFeedback
    )
}

@Composable
private fun VoucherTypeSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) Primary else Color.Transparent,
        modifier = modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else SlateMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) Color.White else SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoucherFormCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, SlateBorder, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        content()
    }
}

@Composable
private fun VoucherLineItemRow(
    item: SaleLineItem,
    godownManagementEnabled: Boolean = false,
    isSaleStockCheck: Boolean = false,
    stockItems: List<StockItemEntity> = emptyList(),
    godowns: List<com.example.data.GodownEntity> = emptyList(),
    godownStock: List<com.example.data.ProductGodownStockEntity> = emptyList(),
    fallbackGodownId: String = "",
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VoucherFieldBg)
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Qty ${item.quantity} ${item.unit} × ₹${item.rate.toInt()} • ${item.gstPercent}% GST",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = SlateMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (godownManagementEnabled) {
                SaleRowGodownStatusChip(
                    item = item,
                    isSaleStockCheck = isSaleStockCheck,
                    stockItems = stockItems,
                    godowns = godowns,
                    godownStock = godownStock,
                    fallbackGodownId = fallbackGodownId,
                    onClickEdit = onEdit
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = formatInr(item.lineTotal),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Primary
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White)
                    .border(1.dp, SlateBorder, RoundedCornerShape(7.dp))
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit item",
                    tint = SlateMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White)
                    .border(1.dp, SlateBorder, RoundedCornerShape(7.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove item",
                    tint = Error,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun VoucherCompactDiscountField(
    prefix: String,
    value: String,
    widthDp: Int,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = VoucherFieldBg,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .width(widthDp.dp)
            .height(32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = prefix,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateMuted
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(Secondary),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

internal data class GodownStockCheckIssue(
    val itemName: String,
    val godownName: String,
    val availQty: Double,
    val reqQty: Double,
    val availLabel: String,
    val reqLabel: String
)

internal fun resolveRowGodownAvailable(
    item: SaleLineItem,
    godownId: String,
    stockItems: List<StockItemEntity>,
    godowns: List<com.example.data.GodownEntity>,
    godownStock: List<com.example.data.ProductGodownStockEntity>
): Double? {
    val matchedItem = stockItems.firstOrNull {
        (item.stockItemId > 0L && it.id == item.stockItemId) ||
            (item.name.isNotBlank() && it.name.equals(item.name.trim(), ignoreCase = true))
    } ?: return null
    if (!matchedItem.trackInventory || matchedItem.isService) return null
    val row = godownStock.firstOrNull {
        it.godownId == godownId &&
            ((it.itemId > 0L && it.itemId == matchedItem.id) ||
                (!matchedItem.serverId.isNullOrBlank() && it.serverItemId == matchedItem.serverId))
    }
    return if (row != null) {
        kotlin.math.round((row.onHandQty - row.reservedQty) * 1000.0) / 1000.0
    } else if (godowns.firstOrNull { it.id == godownId }?.isDefault == true &&
        godownStock.none { it.itemId == matchedItem.id }
    ) {
        matchedItem.quantity.toDouble()
    } else {
        0.0
    }
}

internal fun evaluateGodownSaleStockIssues(
    lineItems: List<SaleLineItem>,
    stockItems: List<StockItemEntity>,
    godowns: List<com.example.data.GodownEntity>,
    godownStock: List<com.example.data.ProductGodownStockEntity>,
    fallbackGodownId: String
): List<GodownStockCheckIssue> {
    val issues = mutableListOf<GodownStockCheckIssue>()
    val requestedByKey = linkedMapOf<Pair<Long, String>, Double>()
    val labelByKey = mutableMapOf<Pair<Long, String>, Pair<String, String>>()
    for (li in lineItems) {
        val matchedItem = stockItems.firstOrNull {
            (li.stockItemId > 0L && it.id == li.stockItemId) ||
                (li.name.isNotBlank() && it.name.equals(li.name.trim(), ignoreCase = true))
        } ?: continue
        if (!matchedItem.trackInventory || matchedItem.isService) continue
        val allocs = mutableListOf<Pair<String, Double>>()
        if (li.allocationsJson.isNotBlank() && li.allocationsJson.trim().startsWith("[")) {
            try {
                val arr = org.json.JSONArray(li.allocationsJson)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("godownId")
                    val q = o.optDouble("qty", 0.0)
                    if (gid.isNotBlank() && q > 0.0) allocs.add(gid to q)
                }
            } catch (_: Exception) {}
        }
        if (allocs.isEmpty()) {
            val gid = li.godownId.ifBlank { fallbackGodownId }
            if (gid.isNotBlank()) allocs.add(gid to li.quantity.toDouble())
        }
        for ((gid, q) in allocs) {
            val k = matchedItem.id to gid
            requestedByKey[k] = (requestedByKey[k] ?: 0.0) + q
            val gName = godowns.firstOrNull { it.id == gid }?.name ?: li.godownName.ifBlank { gid }
            labelByKey[k] = matchedItem.name to gName
        }
    }
    for ((k, reqQ) in requestedByKey) {
        val (itemId, gid) = k
        val fakeLi = SaleLineItem(
            id = itemId,
            name = labelByKey[k]?.first.orEmpty(),
            hsnCode = "",
            batch = "",
            quantity = reqQ.toInt(),
            unit = "",
            rate = 0.0,
            discountPercent = 0.0,
            gstPercent = 0,
            stockItemId = itemId
        )
        val avail = resolveRowGodownAvailable(fakeLi, gid, stockItems, godowns, godownStock) ?: continue
        if (reqQ > avail + 1e-6) {
            issues.add(
                GodownStockCheckIssue(
                    itemName = labelByKey[k]?.first.orEmpty(),
                    godownName = labelByKey[k]?.second.orEmpty(),
                    availQty = avail,
                    reqQty = reqQ,
                    availLabel = com.example.util.ItemDisplaySanitizer.formatQuantityValue(avail),
                    reqLabel = com.example.util.ItemDisplaySanitizer.formatQuantityValue(reqQ)
                )
            )
        }
    }
    return issues
}

@Composable
internal fun SaleRowGodownStatusChip(
    item: SaleLineItem,
    isSaleStockCheck: Boolean,
    stockItems: List<StockItemEntity>,
    godowns: List<com.example.data.GodownEntity>,
    godownStock: List<com.example.data.ProductGodownStockEntity>,
    fallbackGodownId: String,
    onClickEdit: () -> Unit
) {
    val activeGid = item.godownId.ifBlank { fallbackGodownId }
    val activeG = godowns.firstOrNull { it.id == activeGid }
    val avail = if (activeGid.isNotBlank()) {
        resolveRowGodownAvailable(item, activeGid, stockItems, godowns, godownStock)
    } else null
    val isMultiSplit = item.allocationsJson.isNotBlank() && item.allocationsJson.trim() != "[]"
    val isInsufficient = isSaleStockCheck && avail != null && !isMultiSplit && (avail <= 0.0 || item.quantity.toDouble() > avail + 1e-6)
    val bgColor = when {
        activeGid.isBlank() && !isMultiSplit -> Color(0xFFFFFBEB)
        isInsufficient -> Color(0xFFFEF2F2)
        else -> Color(0xFFEEF2FF)
    }
    val borderColor = when {
        activeGid.isBlank() && !isMultiSplit -> Color(0xFFF59E0B)
        isInsufficient -> Color(0xFFFCA5A5)
        else -> Color(0xFFC7D2FE)
    }
    val textColor = when {
        activeGid.isBlank() && !isMultiSplit -> Color(0xFF92400E)
        isInsufficient -> Color(0xFFB91C1C)
        else -> Color(0xFF3730A3)
    }
    val unitSuffix = item.unit.ifBlank { "PCS" }
    val label = when {
        isMultiSplit -> "Multi-Godown Split"
        activeG != null -> activeG.name
        item.godownName.isNotBlank() -> item.godownName
        else -> "Select Godown"
    } + if (avail != null && !isMultiSplit) {
        " | Available: ${com.example.util.ItemDisplaySanitizer.formatQuantityValue(avail)} $unitSuffix"
    } else ""

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClickEdit)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun GodownNegativeStockWarningDialog(
    issues: List<GodownStockCheckIssue>,
    onProceed: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Negative Stock Warning",
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB91C1C)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Insufficient stock in selected Godown(s). Stop Sale on Negative Stock is OFF — proceeding will make these Godown balances negative:",
                    fontSize = 12.sp
                )
                issues.forEach { issue ->
                    val rem = com.example.util.ItemDisplaySanitizer.formatQuantityValue(issue.availQty - issue.reqQty)
                    Text(
                        text = "• ${issue.itemName} (${issue.godownName}): Avail ${issue.availLabel}, Req ${issue.reqLabel} -> After $rem",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFB91C1C)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onProceed,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
            ) {
                Text("Proceed Negative Sale", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Switch Godown / Edit")
            }
        }
    )
}
