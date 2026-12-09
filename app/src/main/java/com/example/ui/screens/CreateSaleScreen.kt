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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Warehouse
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.VoucherLineItemEntity
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsInvoiceMathEngine
import com.example.domain.WindowsLoyaltyEngine
import com.example.data.LoyaltyCustomerAccount
import com.example.ui.components.BillScannerController
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.PartyPickerBottomSheet
import com.example.ui.components.QuickStockPickerBottomSheet
import com.example.ui.components.SaleLineItem
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.viewmodel.formatInr
import com.example.util.BillScanAliasStore
import com.example.util.DecimalPlacesUtils
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val FieldTint = Color(0xFFF8FAFF)
private val PageBg = PageSurface
private val SecondaryFixedBg = Color(0xFFDBE1FF)
private val OnSecondaryFixed = Color(0xFF00174B)
private val SlateDivider = Color(0xFFE2E8F0)
private val Slate400 = Color(0xFF64748B)

@Composable
fun CreateSaleScreen(
    existingVoucher: VoucherEntity?,
    initialParty: PartyEntity?,
    allParties: List<PartyEntity>,
    partyGroups: List<PartyGroupEntity> = emptyList(),
    stockItems: List<StockItemEntity>,
    allVouchers: List<VoucherEntity> = emptyList(),
    existingLineItems: List<VoucherLineItemEntity> = emptyList(),
    firmSettings: FirmSettingsEntity = FirmSettingsEntity(firmKey = "local_0"),
    companyState: String = "",
    companyGstin: String = "",
    isEstimate: Boolean = false,
    docMode: SalesDocMode = if (isEstimate) SalesDocMode.ESTIMATE else SalesDocMode.SALE,
    loyaltyAccounts: List<LoyaltyCustomerAccount> = emptyList(),
    onBack: () -> Unit,
    onAddNewParty: () -> Unit,
    onEditParty: (PartyEntity) -> Unit,
    onShowFeedback: (String) -> Unit = {},
    onCreateQuickStockItem: ((name: String, hsnCode: String, unit: String, rate: Double, gstRate: Int) -> Unit)? = null,
    godownManagementEnabled: Boolean = false,
    godownDefaultAllocationEnabled: Boolean = true,
    godowns: List<com.example.data.GodownEntity> = emptyList(),
    godownStock: List<com.example.data.ProductGodownStockEntity> = emptyList(),
    defaultPurchaseGodownId: String = "",
    defaultSalesGodownId: String = "",
    godownAllocationMode: String = "SMART",
    onSuggestAllocations: (suspend (StockItemEntity, Double, String) -> com.example.data.GodownAllocationSuggestionResult)? = null,
    onSaveInvoiceWithParityMeta: ((
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        lineItems: List<WindowsInvoiceMathEngine.LineInput>,
        extraDiscPct: Double,
        extraDiscAmt: Double,
        loyaltyDiscount: Double,
        loyaltyPointsRedeemed: Int,
        isRcm: Boolean,
        isBlockedItc: Boolean
    ) -> Unit)? = null,
    onSaveInvoiceWithLines: ((
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        lineItems: List<WindowsInvoiceMathEngine.LineInput>,
        extraDiscPct: Double,
        extraDiscAmt: Double
    ) -> Unit)? = null,
    onSaveInvoice: (
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var selectedParty by remember(existingVoucher?.id, initialParty?.id, allParties) {
        mutableStateOf(
            existingVoucher?.let { v ->
                allParties.firstOrNull {
                    (v.partyId > 0L && it.id == v.partyId) ||
                        it.name.equals(v.partyName, ignoreCase = true)
                }
            }
                ?: initialParty
        )
    }

    var invoiceNumber by remember(existingVoucher?.id, docMode) {
        mutableStateOf(
            existingVoucher?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
                ?: DateAndSeriesUtils.nextLocalSequentialNumber(docMode.voucherType, firmSettings, allVouchers)
        )
    }
    var invoiceDate by remember(existingVoucher?.id) {
        mutableStateOf(existingVoucher?.dateLabel?.ifBlank { null } ?: DateAndSeriesUtils.todayDisplayDate())
    }
    var invoiceTime by remember(existingVoucher?.id) {
        mutableStateOf(existingVoucher?.timeLabel?.ifBlank { null } ?: DateAndSeriesUtils.nowTimeLabel())
    }
    var partyGroup by remember(selectedParty?.id) {
        mutableStateOf(selectedParty?.partyGroup?.ifBlank { "General" } ?: "General")
    }
    var selectedItemCategory by remember(existingVoucher?.id) {
        mutableStateOf(ITEM_SEARCH_ALL_CATEGORIES)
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

    // Load real stored line items from Room v5 (zero demo seeding when creating a new voucher!)
    val lineItems = remember(existingVoucher?.id, existingLineItems) {
        val initialList = if (existingVoucher != null) {
            buildEditableLineItemsForVoucher(existingVoucher, existingLineItems)
        } else {
            emptyList()
        }
        mutableStateListOf<SaleLineItem>().apply { addAll(initialList) }
    }
    val activeGodowns = remember(godowns) { godowns.filter { it.isActive && !it.isDeleted } }
    var selectedHeaderGodownId by remember(existingVoucher?.id, godownDefaultAllocationEnabled, defaultPurchaseGodownId, defaultSalesGodownId, activeGodowns) {
        val lineGid = lineItems.firstOrNull { it.godownId.isNotBlank() }?.godownId
        val initId = if (!godownDefaultAllocationEnabled) {
            // Master Switch OFF: ignore Default Purchase/Sales Godown preferences; start on primary/first active Godown for NEW items only
            lineGid?.takeIf { id -> activeGodowns.any { it.id == id } }
                ?: activeGodowns.firstOrNull { it.isDefault }?.id
                ?: activeGodowns.firstOrNull()?.id
                ?: ""
        } else {
            val prefId = if (docMode.isPurchase) defaultPurchaseGodownId else defaultSalesGodownId
            lineGid?.takeIf { id -> activeGodowns.any { it.id == id } }
                ?: prefId.takeIf { id -> activeGodowns.any { it.id == id } }
                ?: activeGodowns.firstOrNull { if (docMode.isPurchase) it.isDefaultPurchase else it.isDefaultSales }?.id
                ?: activeGodowns.firstOrNull { it.isDefault }?.id
                ?: activeGodowns.firstOrNull()?.id
                ?: ""
        }
        mutableStateOf(initId)
    }
    var headerGodownMenuExpanded by remember { mutableStateOf(false) }
    var pendingNegativeStockProceedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingNegativeStockIssues by remember { mutableStateOf<List<GodownStockCheckIssue>>(emptyList()) }

    var overallDiscountPercentText by remember(existingVoucher?.id) {
        mutableStateOf(existingVoucher?.extraDiscPct?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var overallDiscountAmountText by remember(existingVoucher?.id) {
        mutableStateOf(existingVoucher?.extraDiscAmt?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var redeemPointsText by remember(existingVoucher?.id, selectedParty?.id, docMode) {
        mutableStateOf(existingVoucher?.loyaltyPointsRedeemed?.takeIf { it > 0 }?.toString() ?: "")
    }
    var isRcmChecked by remember(existingVoucher?.id, docMode) {
        mutableStateOf(existingVoucher?.isRcm ?: false)
    }
    var isBlockedItcChecked by remember(existingVoucher?.id, docMode) {
        val n = existingVoucher?.note.orEmpty().lowercase(Locale.US)
        mutableStateOf(n.contains("17(5)") || n.contains("blocked") || n.contains("ineligible"))
    }

    val loyaltyConfig = remember(firmSettings.firmKey, firmSettings.updatedAt, firmSettings.extraSettingsJson) {
        WindowsLoyaltyEngine.parseConfig(firmSettings)
    }
    val partyLoyaltyAccount = remember(selectedParty?.id, loyaltyAccounts) {
        selectedParty?.let { p -> loyaltyAccounts.firstOrNull { it.partyId == p.id } }
    }
    val isLoyaltyEligible = !docMode.isPurchase &&
        !docMode.isCreditNote &&
        !docMode.isLedgerNeutral &&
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
            isRcm = docMode.isPurchase && isRcmChecked,
            isPurchase = docMode.isPurchase,
            isInterState = isInterState,
            taxInclusiveDefault = if (docMode.isPurchase) false else firmSettings.taxInclusiveDefault,
            extraDiscPct = extraDiscPctVal,
            extraDiscAmt = extraDiscAmtVal,
            discountType = existingVoucher?.discountType?.ifBlank { "PRE_TAX" } ?: "PRE_TAX",
            roundOffEnabled = false
        )
    )
    val availForCheckout = (partyLoyaltyAccount?.availablePoints ?: 0) + (existingVoucher?.loyaltyPointsRedeemed ?: 0)
    val loyaltyCheckout = WindowsLoyaltyEngine.calculateLoyaltyCheckout(
        grossBillTotal = preLoyaltyInvoice.payableToParty,
        taxableSubtotal = preLoyaltyInvoice.taxableValue,
        availablePoints = availForCheckout,
        requestedRedeemPoints = redeemPointsText.toIntOrNull() ?: 0,
        isCustomerEligible = isLoyaltyEligible,
        config = loyaltyConfig
    )
    val computedInvoice = WindowsInvoiceMathEngine.calculateInvoiceTotals(
        lines = mappedLineInputs,
        config = WindowsInvoiceMathEngine.InvoiceMathConfig(
            isTaxActive = firmSettings.enableGstBilling,
            isComposition = firmSettings.compositionScheme,
            isRcm = docMode.isPurchase && isRcmChecked,
            isPurchase = docMode.isPurchase,
            isInterState = isInterState,
            taxInclusiveDefault = if (docMode.isPurchase) false else firmSettings.taxInclusiveDefault,
            extraDiscPct = extraDiscPctVal,
            extraDiscAmt = extraDiscAmtVal,
            discountType = existingVoucher?.discountType?.ifBlank { "PRE_TAX" } ?: "PRE_TAX",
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

    val ctx = LocalContext.current
    val dp = DecimalPlacesUtils.getDecimalPlaces(ctx, firmSettings.firmKey)
    var receivedAmountText by remember(existingVoucher?.id) {
        val initialPaid = if (existingVoucher != null) {
            (existingVoucher.amount - existingVoucher.remainingBalance).coerceAtLeast(0.0)
        } else {
            totalPayable
        }
        mutableStateOf(DecimalPlacesUtils.formatAmountRaw(initialPaid, dp))
    }
    var paymentType by remember(existingVoucher?.id, docMode) {
        val defaultMode = if (docMode.isCreditNote) {
            if (existingVoucher == null || existingVoucher.remainingBalance >= existingVoucher.amount - 0.01) {
                if (docMode.isPurchase) "Debit A/c Adjust" else "Credit A/c Adjust"
            } else {
                "Bank Transfer (NEFT)"
            }
        } else if (existingVoucher != null && existingVoucher.remainingBalance >= existingVoucher.amount - 0.01) {
            "Credit (Unpaid)"
        } else {
            "Bank Transfer (NEFT)"
        }
        mutableStateOf(defaultMode)
    }
    var notes by remember(existingVoucher?.id) { mutableStateOf(existingVoucher?.note ?: "") }

    // Dropdown & modal states
    var dateMenuExpanded by remember { mutableStateOf(false) }
    var timeMenuExpanded by remember { mutableStateOf(false) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var itemCategoryMenuExpanded by remember { mutableStateOf(false) }
    var paymentTypeExpanded by remember { mutableStateOf(false) }
    var showAddItemPage by remember { mutableStateOf(false) }
    var showBillScanner by remember { mutableStateOf(false) }
    var editingLineItem by remember { mutableStateOf<SaleLineItem?>(null) }
    var showStockPicker by remember { mutableStateOf(false) }
    var showPartyPicker by remember { mutableStateOf(false) }

    val totalQtyCount = lineItems.sumOf { it.quantity }
    val badgeStatus = existingVoucher?.status ?: "Draft"
    val scrollState = rememberScrollState()

    if (showAddItemPage) {
        AddItemToSaleScreen(
            invoiceNumber = invoiceNumber,
            editingItem = editingLineItem,
            stockItems = stockItems,
            firmSettings = firmSettings,
            isPurchase = docMode.isPurchase,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .imePadding()
    ) {
        // Unified Clean Light Accounting Top Bar matching code_022a73a5.html
        BuildXTopBar(
            title = when {
                existingVoucher == null && docMode == SalesDocMode.SALE -> "Create Sale"
                existingVoucher == null -> docMode.createTitle
                else -> docMode.editTitle
            },
            badgeText = docMode.createBadge,
            onBack = onBack,
            backTestTag = "create_sale_back_button",
            trailingContent = {
                Surface(
                    shape = CircleShape,
                    color = SurfaceContainer,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(
                        text = badgeStatus,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        )

        // Scrollable Body (full-width scroll viewport with IME & bottom nav insets)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .testTag("create_sale_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // CARD 1: Compact Invoice Meta (Doc No / Date / Time + Party Group)
                SaleFormCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(FieldTint)
                            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.15f)) {
                            Text(
                                text = docMode.numberFieldLabel.uppercase(Locale.US),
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
                                    color = Primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 1.dp)
                                    .testTag("sale_invoice_number_input")
                            )
                        }

                        // Invoice Date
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
                                                val pickedIso = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                                invoiceDate = DateAndSeriesUtils.formatDisplayDate(pickedIso)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                            ) {
                                Text(
                                    text = docMode.dateFieldLabel.uppercase(Locale.US),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted
                                )
                                Text(
                                    text = invoiceDate,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 1.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = dateMenuExpanded,
                                onDismissRequest = { dateMenuExpanded = false }
                            ) {
                                listOf("20 Oct 2026", "16 Oct, 26", "27 Nov 2026", "01 Nov 2026").forEach { d ->
                                    DropdownMenuItem(
                                        text = { Text(d) },
                                        onClick = {
                                            invoiceDate = d
                                            dateMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Time
                        Box(modifier = Modifier.weight(0.85f)) {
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
                                    color = Color(0xFF1E293B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 1.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = timeMenuExpanded,
                                onDismissRequest = { timeMenuExpanded = false }
                            ) {
                                listOf("10:45 AM", "01:30 PM", "04:30 PM", "07:00 PM").forEach { t ->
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

                    // Godown Selector Strip (visible whenever Godown Management is ON; when Defaults OFF, sets Godown for NEW items only)
                    if (godownManagementEnabled && activeGodowns.isNotEmpty()) {
                        val activeHdrG = activeGodowns.firstOrNull { it.id == selectedHeaderGodownId } ?: activeGodowns.first()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (godownDefaultAllocationEnabled) SurfaceContainer else Color(0xFFEEF2FF),
                                border = BorderStroke(1.dp, if (godownDefaultAllocationEnabled) SlateBorder else Color(0xFFA5B4FC)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { headerGodownMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                            modifier = Modifier.size(15.dp)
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
                                        contentDescription = null,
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

                    // Party Group Row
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
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PARTY GROUP",
                                fontSize = 12.sp,
                                color = SlateMuted,
                            )
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = FieldTint,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { groupMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = partyGroup,
                                        fontSize = 12.sp,
                                        color = Color(0xFF1E293B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = Slate400,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            val realGroupOptions = remember(partyGroups, partyGroup) {
                                val dynamic = partyGroups
                                    .asSequence()
                                    .filter { it.isActive && !it.isDeleted && it.name.isNotBlank() }
                                    .map { it.name.trim() }
                                    .distinctBy { it.lowercase(Locale.ROOT) }
                                    .sortedWith(String.CASE_INSENSITIVE_ORDER)
                                    .toList()
                                (listOf("General") + dynamic + listOfNotNull(partyGroup.trim().takeIf { it.isNotEmpty() }))
                                    .distinctBy { it.lowercase(Locale.ROOT) }
                            }
                            DropdownMenu(
                                expanded = groupMenuExpanded,
                                onDismissRequest = { groupMenuExpanded = false }
                            ) {
                                realGroupOptions.forEach { grp ->
                                    DropdownMenuItem(
                                        text = { Text(grp) },
                                        onClick = {
                                            partyGroup = grp
                                            groupMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // CARD 2: Linked Item Category + Party Selection
                SaleFormCard {
                    val isItemCatActive = selectedItemCategory != ITEM_SEARCH_ALL_CATEGORIES
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isItemCatActive) SurfaceContainerHigh else SurfaceContainer,
                                border = BorderStroke(1.dp, if (isItemCatActive) Primary else SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { itemCategoryMenuExpanded = true }
                                    .testTag("create_sale_item_category_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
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
                                            modifier = Modifier.size(15.dp)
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
                                        modifier = Modifier.size(15.dp)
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onAddNewParty)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("create_sale_new_party_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "New Party",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary
                            )
                        }
                    }

                    val party = selectedParty
                    val partyInitials = party?.name
                        ?.split(" ")
                        ?.filter { it.isNotBlank() }
                        ?.take(2)
                        ?.joinToString("") { it.first().uppercase() }
                        ?.ifBlank { "CT" } ?: "CT"

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FieldTint,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(SecondaryFixedBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = partyInitials,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSecondaryFixed
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = party?.name ?: "City Traders",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = SurfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = (party?.partyGroup ?: "WHOLESALE").uppercase(),
                                                    fontSize = 10.sp,
                                                    color = Secondary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${party?.gstin?.ifBlank { "19AABCC4567D1Z8" } ?: "19AABCC4567D1Z8"} • ${party?.phone?.ifBlank { "+91 98321 00234" } ?: "+91 98321 00234"}",
                                            fontSize = 12.sp,
                                            color = SlateMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallSquareIconButton(
                                        icon = Icons.Rounded.Edit,
                                        contentDescription = "Edit party",
                                        onClick = { if (party != null) onEditParty(party) }
                                    )
                                    SmallSquareIconButton(
                                        icon = Icons.Rounded.SwapHoriz,
                                        contentDescription = "Change party",
                                        onClick = { showPartyPicker = true }
                                    )
                                }
                            }

                            HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = ReceivableSubText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("Ledger Balance", fontSize = 12.sp, color = SlateMuted)
                                }
                                val balSuffix = when (party?.type) {
                                    PartyType.PAYABLE -> "Payable"
                                    PartyType.SETTLED -> "Settled"
                                    else -> "Receivable"
                                }
                                Text(
                                    text = "${formatInr(party?.balance ?: 0.0)} $balSuffix",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ReceivableSubText
                                )
                            }
                        }
                    }
                }

                // CARD 3: Items Added
                SaleFormCard {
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
                                imageVector = Icons.Rounded.ShoppingBag,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Items Added",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = SecondaryFixedBg
                        ) {
                            Text(
                                text = "${lineItems.size} Items • $totalQtyCount Pcs",
                                fontSize = 12.sp,
                                color = OnSecondaryFixed,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = SlateDivider)

                    if (lineItems.isEmpty()) {
                        Text(
                            text = "No items added yet. Tap + Add Item or Scan Code below.",
                            fontSize = 12.sp,
                            color = SlateMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        val isSaleStockCheck = !docMode.isPurchase && !docMode.isCreditNote && !docMode.isLedgerNeutral
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            lineItems.forEach { item ->
                                SaleLineItemCard(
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
                                    onDelete = { lineItems.remove(item) }
                                )
                            }
                        }
                    }

                    // + Add Item, Scan Bill & Scan Code Action Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FieldTint,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editingLineItem = null
                                    showAddItemPage = true
                                }
                                .testTag("create_sale_add_item_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircle,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Add Item", fontSize = 11.sp, color = Secondary, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFECFDF5),
                            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showBillScanner = true }
                                .testTag("create_sale_scan_bill_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = "Scan Bill",
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Scan Bill", fontSize = 11.sp, color = Color(0xFF047857), fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FieldTint,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showStockPicker = true }
                                .testTag("create_sale_scan_code_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Quick Pick", fontSize = 11.sp, color = Secondary, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }
                    }
                }

                // CARD 4: Tax & Total Calculation + Payment + Notes
                SaleFormCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal (Taxable Value):", fontSize = 12.sp, color = SlateMuted)
                        Text(formatInr(subtotalTaxable), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }

                    val activeGstPct = computedInvoice.dominantGstRate.takeIf { it > 0 }
                        ?: lineItems.firstOrNull()?.gstPercent ?: existingVoucher?.gstPercent ?: 18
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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(gstLabel, fontSize = 12.sp, color = SlateMuted)
                        Text(formatInr(estimatedGst), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }

                    HorizontalDivider(color = SlateDivider)

                    // Overall Discount % and ₹ inputs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Overall Discount:", fontSize = 12.sp, color = SlateMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactNumberBox(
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
                            CompactNumberBox(
                                prefix = "₹",
                                value = overallDiscountAmountText,
                                widthDp = 82,
                                onValueChange = { raw ->
                                    overallDiscountAmountText = raw
                                    if (raw.isBlank()) {
                                        overallDiscountPercentText = ""
                                    } else {
                                        val amt = (raw.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grossWithGst)
                                        val pct = if (grossWithGst > 0.0) (amt / grossWithGst) * 100.0 else 0.0
                                        overallDiscountPercentText = if (pct > 0.009) String.format(Locale.US, "%.1f", pct) else ""
                                    }
                                }
                            )
                        }
                    }

                    // Loyalty Points Checkout Redemption & Earn (Sale invoices, named parties only)
                    if (!docMode.isPurchase && !docMode.isCreditNote && !docMode.isLedgerNeutral && loyaltyConfig.enabled) {
                        if (isLoyaltyEligible) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF5F3FF),
                                border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_sale_loyalty_card")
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
                                            CompactNumberBox(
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
                    if (docMode.isPurchase && !docMode.isCreditNote && !docMode.isLedgerNeutral) {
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isRcmChecked = !isRcmChecked }
                                        .testTag("create_purchase_rcm_toggle"),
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isBlockedItcChecked = !isBlockedItcChecked }
                                        .testTag("create_purchase_blocked_itc_toggle"),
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

                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))

                    // Total Payable Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = docMode.totalLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatInr(totalPayable),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary
                        )
                    }

                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))

                    if (!docMode.isLedgerNeutral) {

                    // Received Amount + Full Paid Button
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    docMode.isCreditNote -> "REFUNDED AMOUNT (₹)"
                                    docMode.isPurchase -> "PAID AMOUNT (₹)"
                                    else -> "RECEIVED AMOUNT (₹)"
                                },
                                fontSize = 12.sp,
                                color = SlateMuted,
                            )
                            Surface(
                                shape = CircleShape,
                                color = SecondaryFixedBg,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        receivedAmountText = DecimalPlacesUtils.formatAmountRaw(totalPayable, dp)
                                    }
                                    .testTag("create_sale_full_paid_btn")
                            ) {
                                Text(
                                    text = if (docMode.isCreditNote) "Full Refund" else "Full Paid",
                                    fontSize = 12.sp,
                                    color = OnSecondaryFixed,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FieldTint,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("₹", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Payment Type Dropdown
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (docMode.isCreditNote) "REFUND / ADJUST MODE" else "PAYMENT TYPE",
                            fontSize = 12.sp,
                            color = SlateMuted,
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = FieldTint,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { paymentTypeExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = Secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(paymentType, fontSize = 12.sp, color = Color(0xFF1E293B))
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = Slate400,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = paymentTypeExpanded,
                                onDismissRequest = { paymentTypeExpanded = false }
                            ) {
                                val modeOptions = if (docMode.isCreditNote) {
                                    val adjustLabel = if (docMode.isPurchase) "Debit A/c Adjust" else "Credit A/c Adjust"
                                    listOf(adjustLabel, "Bank Transfer (NEFT)", "Cash Refund", "UPI / GPay", "Cheque Refund")
                                } else {
                                    listOf("Bank Transfer (NEFT)", "Cash in Hand", "UPI / GPay", "Card / POS", "Cheque", "Credit (Unpaid)")
                                }
                                modeOptions.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode) },
                                        onClick = {
                                            paymentType = mode
                                            if (mode == "Credit (Unpaid)" || mode == "Credit A/c Adjust" || mode == "Debit A/c Adjust") {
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
                            color = SlateMuted,
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FieldTint,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                if (notes.isEmpty()) {
                                    Text(
                                        text = when {
                                            docMode.isCreditNote -> "Add return reason or ${docMode.docSingular.lowercase()} notes (optional)..."
                                            docMode.isLedgerNeutral -> "Add ${docMode.docSingular.lowercase()} notes, validity or terms (optional)..."
                                            docMode.isPurchase -> "Add purchase bill notes, supplier ref or terms (optional)..."
                                            else -> "Add sale notes, terms or description (optional)..."
                                        },
                                        fontSize = 12.sp,
                                        color = Slate400
                                    )
                                }
                                BasicTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = Color(0xFF1E293B)
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // Bottom Primary Save Button + POS Lock Footer
                fun executeCreateSaleSave() {
                    val receivedVal = receivedAmountText.toDoubleOrNull() ?: 0.0
                    val avgGst = computedInvoice.dominantGstRate
                    val headerGodownName = activeGodowns.firstOrNull { it.id == selectedHeaderGodownId }?.name ?: ""
                    val mappedLines = lineItems.map { li ->
                        val input = li.toWindowsLineInput(stockItems)
                        if (godownManagementEnabled && godownDefaultAllocationEnabled && input.godownId.isBlank() && selectedHeaderGodownId.isNotBlank()) {
                            input.copy(godownId = selectedHeaderGodownId, godownName = headerGodownName)
                        } else {
                            input
                        }
                    }
                    if (onSaveInvoiceWithParityMeta != null) {
                        onSaveInvoiceWithParityMeta(
                            existingVoucher,
                            selectedParty,
                            invoiceNumber,
                            invoiceDate,
                            invoiceTime,
                            totalPayable,
                            receivedVal,
                            avgGst,
                            paymentType,
                            notes,
                            mappedLines,
                            extraDiscPctVal,
                            extraDiscAmtVal,
                            loyaltyCheckout.loyaltyDiscount,
                            loyaltyCheckout.redeemedPoints,
                            docMode.isPurchase && isRcmChecked,
                            docMode.isPurchase && isBlockedItcChecked
                        )
                    } else if (onSaveInvoiceWithLines != null) {
                        onSaveInvoiceWithLines(
                            existingVoucher,
                            selectedParty,
                            invoiceNumber,
                            invoiceDate,
                            invoiceTime,
                            totalPayable,
                            receivedVal,
                            avgGst,
                            paymentType,
                            notes,
                            mappedLines,
                            extraDiscPctVal,
                            extraDiscAmtVal
                        )
                    } else {
                        onSaveInvoice(
                            existingVoucher,
                            selectedParty,
                            invoiceNumber,
                            invoiceDate,
                            invoiceTime,
                            totalPayable,
                            receivedVal,
                            avgGst,
                            paymentType,
                            notes
                        )
                    }
                }
                Button(
                    onClick = {
                        if (godownManagementEnabled && !godownDefaultAllocationEnabled && activeGodowns.isNotEmpty()) {
                            val missing = lineItems.firstOrNull { li ->
                                val hasAlloc = li.allocationsJson.isNotBlank() && li.allocationsJson.trim().startsWith("[") && li.allocationsJson.trim() != "[]"
                                li.godownId.isBlank() && !hasAlloc
                            }
                            if (missing != null) {
                                onShowFeedback("Please select a Godown for ${missing.name}")
                                return@Button
                            }
                        }
                        val isSaleConsuming = !docMode.isPurchase && !docMode.isCreditNote && !docMode.isLedgerNeutral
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
                                    return@Button
                                } else {
                                    pendingNegativeStockIssues = issues
                                    pendingNegativeStockProceedAction = { executeCreateSaleSave() }
                                    return@Button
                                }
                            }
                        }
                        executeCreateSaleSave()
                    },
                    enabled = totalPayable > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_sale_invoice_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = docMode.saveButtonLabel,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Slate400,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Auto-calculates CGST, SGST & IGST based on POS",
                        fontSize = 12.sp,
                        color = Slate400
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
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
    }

    if (showStockPicker) {
        val scopedStockItems = remember(stockItems, selectedItemCategory) {
            ItemEntryFormLogic.filterByCategory(stockItems, selectedItemCategory)
        }
        QuickStockPickerBottomSheet(
            stockItems = scopedStockItems,
            onDismiss = { showStockPicker = false },
            onPickStockItem = { stock ->
                lineItems.add(
                    SaleLineItem(
                        id = System.currentTimeMillis(),
                        name = stock.name,
                        hsnCode = stock.hsnCode,
                        batch = "",
                        quantity = 1,
                        unit = stock.unit.lowercase(Locale.US),
                        rate = stock.salePrice,
                        discountPercent = 0.0,
                        gstPercent = stock.gstRate,
                        stockItemId = stock.id,
                        fractionalQty = 1.0,
                        isTaxInclusive = stock.isTaxInclusive
                    )
                )
                showStockPicker = false
            }
        )
    }

    if (showPartyPicker) {
        PartyPickerBottomSheet(
            parties = allParties,
            partyGroups = partyGroups,
            selectedPartyId = selectedParty?.id,
            onDismiss = { showPartyPicker = false },
            onSelectParty = { picked ->
                selectedParty = picked
                partyGroup = picked.partyGroup
                showPartyPicker = false
            }
        )
    }

    BillScannerController(
        showSourcePicker = showBillScanner,
        onDismissSourcePicker = { showBillScanner = false },
        stockItems = stockItems,
        isPurchase = docMode.isPurchase,
        isInterState = isInterState,
        firmKey = firmSettings.firmKey,
        supplierKey = BillScanAliasStore.normalizeSupplierKey(selectedParty?.id, selectedParty?.name),
        supplierName = selectedParty?.name.orEmpty(),
        existingVouchers = allVouchers,
        excludeVoucherId = existingVoucher?.id,
        onCreateNewProduct = onCreateQuickStockItem,
        onConfirmItems = { scannedLines ->
            lineItems.addAll(scannedLines)
            val isUnpaidMode = paymentType.contains("Credit", ignoreCase = true) ||
                paymentType.contains("Debit A/c", ignoreCase = true)
            if (!isUnpaidMode) {
                val updatedTotals = WindowsInvoiceMathEngine.calculateInvoiceTotals(
                    lines = lineItems.map { it.toWindowsLineInput(stockItems) },
                    config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                        isTaxActive = firmSettings.enableGstBilling,
                        isComposition = firmSettings.compositionScheme,
                        isPurchase = docMode.isPurchase,
                        isInterState = isInterState,
                        taxInclusiveDefault = if (docMode.isPurchase) false else firmSettings.taxInclusiveDefault,
                        extraDiscPct = extraDiscPctVal,
                        extraDiscAmt = extraDiscAmtVal,
                        discountType = existingVoucher?.discountType?.ifBlank { "PRE_TAX" } ?: "PRE_TAX",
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
private fun SaleFormCard(content: @Composable () -> Unit) {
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
private fun SmallSquareIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = Slate400,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SaleLineItemCard(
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
    val cardShape = RoundedCornerShape(9.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(FieldTint)
            .border(1.dp, SlateBorder.copy(alpha = 0.85f), cardShape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        "HSN: ${item.hsnCode}",
                        "Batch: ${item.batch}",
                        item.godownName.takeIf { it.isNotBlank() }?.let { "Godown: $it" }
                    ).joinToString(" • "),
                    fontSize = 10.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatInr(item.lineTotal),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        HorizontalDivider(color = SlateBorder.copy(alpha = 0.65f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${item.quantity} ${item.unit} × ₹${item.rate.toInt()}",
                    fontSize = 12.sp,
                    color = Color(0xFF475569),
                    maxLines = 1
                )
                Text("•", fontSize = 10.sp, color = Color(0xFFCBD5E1))
                Text(
                    text = "Disc: ${item.discountPercent.toInt()}%",
                    fontSize = 10.sp,
                    color = ReceivableSubText,
                    maxLines = 1
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = SurfaceContainer
                ) {
                    Text(
                        text = "${item.gstPercent}% GST",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Secondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SmallSquareIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Edit item",
                    onClick = onEdit
                )
                SmallSquareIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete item",
                    tint = Error.copy(alpha = 0.75f),
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun CompactNumberBox(
    prefix: String,
    value: String,
    widthDp: Int,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FieldTint,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.width(widthDp.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(prefix, fontSize = 12.sp, color = Slate400)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(Secondary),
                textStyle = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.End
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun buildEditableLineItemsForVoucher(
    voucher: VoucherEntity,
    storedLines: List<VoucherLineItemEntity>
): List<SaleLineItem> {
    val matching = storedLines.filter { it.voucherId == voucher.id }
    if (matching.isNotEmpty()) {
        return matching.map { row ->
            SaleLineItem(
                id = row.id,
                name = row.itemName,
                hsnCode = row.hsnCode,
                batch = row.batchNo,
                quantity = row.qty.roundToInt().coerceAtLeast(1),
                unit = row.unit.lowercase(Locale.US).ifBlank { "pcs" },
                rate = row.rate,
                discountPercent = row.discountPercent,
                gstPercent = row.gstRate.roundToInt(),
                stockItemId = row.itemId,
                fractionalQty = row.qty,
                isTaxInclusive = row.isTaxInclusive,
                godownId = row.godownId,
                godownName = row.godownName,
                allocationsJson = row.allocationsJson,
                orderedQty = row.orderedQty,
                receivedQty = row.receivedQty
            )
        }
    }
    if (voucher.amount <= 0.0) return emptyList()
    val gstPct = voucher.gstPercent.coerceAtLeast(0)
    val baseTaxable = if (voucher.taxableValue > 0.0) {
        voucher.taxableValue
    } else if (gstPct > 0) {
        WindowsInvoiceMathEngine.roundMoney(voucher.amount / (1.0 + gstPct / 100.0))
    } else {
        voucher.amount
    }
    return listOf(
        SaleLineItem(
            id = voucher.id * 10L + 1L,
            name = "Voucher Summary (${voucher.voucherNumber})",
            hsnCode = "",
            batch = "",
            quantity = 1,
            unit = "nos",
            rate = baseTaxable,
            discountPercent = 0.0,
            gstPercent = gstPct,
            fractionalQty = 1.0,
            isTaxInclusive = false
        )
    )
}

