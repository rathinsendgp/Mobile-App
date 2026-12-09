package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BuildXDatabase
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.VoucherType
import com.example.sync.LanConnectionState
import com.example.sync.LanSyncManager
import com.example.sync.LanSyncUiState
import com.example.ui.components.AddPartyBottomSheet
import com.example.ui.components.AddStockItemBottomSheet
import com.example.ui.components.BuildXBottomNavBar
import com.example.ui.components.buildXBottomNavContentPadding
import com.example.ui.components.BuildXDrawerContent
import com.example.ui.components.CreateVoucherBottomSheet
import com.example.ui.components.EditPartyBottomSheet
import com.example.ui.components.QuickCreateSpeedDialOverlay
import com.example.ui.screens.AccountantAccessScreen
import com.example.ui.screens.AccountingVouchersScreen
import com.example.ui.screens.AddItemServiceScreen
import com.example.ui.screens.AddNewPartyScreen
import com.example.ui.screens.AddStaffWizardScreen
import com.example.ui.screens.AdjustStockLedgerScreen
import com.example.ui.screens.AllPartiesScreen
import com.example.ui.screens.BarcodeGeneratorScreen
import com.example.ui.screens.BulkUpdateItemsScreen
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.CloseFinancialYearScreen
import com.example.ui.screens.ConfigureAccountantAccessScreen
import com.example.ui.screens.CreateSaleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EWayBillsScreen
import com.example.ui.screens.ExportItemsScreen
import com.example.ui.screens.GodownManageStoreScreen
import com.example.ui.screens.GodownReportsScreen
import com.example.ui.screens.GodownTransferScreen
import com.example.ui.screens.SmartStockLocatorScreen
import com.example.ui.screens.ImportItemsScreen
import com.example.ui.screens.ImportPartiesScreen
import com.example.ui.screens.InventoryHubScreen
import com.example.ui.screens.ItemDetailsScreen
import com.example.ui.screens.ItemMasterScreen
import com.example.ui.screens.ItemStatusScreen
import com.example.ui.screens.LoyaltyAccountDetailScreen
import com.example.ui.screens.LoyaltyPointsScreen
import com.example.ui.screens.NewSaleVoucherScreen
import com.example.ui.screens.PartyActiveInactiveScreen
import com.example.ui.screens.PartyDetailsScreen
import com.example.ui.screens.PaymentInListScreen
import com.example.ui.screens.RecordPaymentInScreen
import com.example.ui.screens.ReportPnLScreen
import com.example.ui.screens.ReportsHubScreen
import com.example.ui.screens.SaleInvoiceDetailScreen
import com.example.ui.screens.SaleInvoicesScreen
import com.example.ui.screens.VerifyMyDataScreen
import com.example.ui.screens.SerialImeiRegisterScreen
import com.example.ui.screens.StaffManagementScreen
import com.example.ui.screens.StockAdjustmentHistoryScreen
import com.example.ui.screens.VoucherListScreen
import com.example.ui.screens.reports.TransactionReportScreen
import com.example.ui.screens.settings.SettingsDetailHostScreen
import com.example.ui.screens.settings.SettingsHomeScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.ui.theme.SlateBg
import com.example.util.InvoicePdfPrinter
import com.example.util.WhatsAppShareHelper
import com.example.viewmodel.AppScreen
import com.example.viewmodel.BuildXViewModel
import com.example.viewmodel.StockSection
import kotlinx.coroutines.launch

private val SCREENS_WITH_GLOBAL_BOTTOM_NAV = setOf(
    AppScreen.DASHBOARD,
    AppScreen.STOCK_ITEMS,
    AppScreen.ITEM_STATUS,
    AppScreen.SERIAL_IMEI_REGISTER,
    AppScreen.ACCOUNTANT_ACCESS,
    AppScreen.BULK_UPDATE_ITEMS,
    AppScreen.REPORTS_HUB,
    AppScreen.SETTINGS_HOME
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
                android.view.WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.White.toArgb(),
                darkScrim = Color.White.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFFF8FAFC.toInt()))
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            BuildXGstTheme {
                BuildXGstApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LanSyncManager.getInstance(
            applicationContext,
            BuildXDatabase.getInstance(applicationContext)
        ).onAppForegrounded()
    }
}

@Composable
fun BuildXGstApp(viewModel: BuildXViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lanSyncState by viewModel.lanSyncState.collectAsStateWithLifecycle()
    val syncedEwayBills by viewModel.syncedEwayBills.collectAsStateWithLifecycle()
    val pendingWhatsApp by viewModel.pendingWhatsAppShare.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var preselectedVoucherParty by remember(uiState.activeCompany.id) { mutableStateOf<PartyEntity?>(null) }
    var editingPartyTarget by remember(uiState.activeCompany.id) { mutableStateOf<PartyEntity?>(null) }
    var showExpenseDialog by remember(uiState.activeCompany.id) { mutableStateOf(false) }

    // 100% Free Local Offline Auto-WhatsApp PDF launcher triggered on Save & Generate / Payment Save
    LaunchedEffect(pendingWhatsApp?.eventId) {
        val event = pendingWhatsApp ?: return@LaunchedEffect
        viewModel.consumePendingWhatsAppShare(event.eventId)

        val matchedParty = uiState.parties.firstOrNull { p ->
            (event.voucher.partyId > 0L && p.id == event.voucher.partyId) ||
                p.name.equals(event.voucher.partyName, ignoreCase = true)
        } ?: event.party
        val recipientPhone = WhatsAppShareHelper.resolvePartyPhone(matchedParty)
        val company = uiState.activeCompany
        val companyAddress = listOf(company.fullAddress, company.city, company.pincode)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        val pdfMeta = InvoicePdfPrinter.InvoicePartyMeta(
            companyAddress = companyAddress,
            companyPhone = company.phone,
            companyEmail = company.email,
            companyPan = company.pan,
            companyState = company.state,
            partyAddress = matchedParty?.billingAddress?.ifBlank { matchedParty.area }.orEmpty(),
            partyPhone = recipientPhone,
            partyState = matchedParty?.state.orEmpty(),
            logoUri = company.logoUri.orEmpty(),
            signatureUri = company.signatureUri.orEmpty()
        )
        val primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary }
            ?: uiState.bankAccounts.firstOrNull()

        InvoicePdfPrinter.shareVoucherOnWhatsAppWithResult(
            context = context,
            companyName = company.name,
            companyGstin = company.gstin,
            docTitle = event.docTitle,
            voucher = event.voucher,
            lineItems = event.lineItems,
            recipientPhone = recipientPhone,
            primaryBank = primaryBank,
            meta = pdfMeta,
            printSettings = null,
            firmSettings = uiState.activeFirmSettings,
            firmKey = uiState.activeFirmSettings.firmKey,
            stockItems = uiState.stockItems
        ).onSuccess { launchRes ->
            val displayDocNo = com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(event.voucher)
            val msg = when {
                launchRes.launchedDirectToNumber && !launchRes.normalizedNumber.isNullOrBlank() ->
                    "Saved $displayDocNo — WhatsApp PDF opened for +${launchRes.normalizedNumber}"
                launchRes.usedWhatsAppApp ->
                    "Saved $displayDocNo — Select contact in WhatsApp (no mobile saved on party)"
                else ->
                    "Saved $displayDocNo — PDF ready to share"
            }
            viewModel.showMessage(msg)
        }.onFailure { err ->
            val displayDocNo = com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(event.voucher)
            viewModel.showMessage(
                "Saved $displayDocNo, WhatsApp share failed: ${err.message ?: "Unavailable"}"
            )
        }
    }

    // Memoize drawer callbacks so BuildXDrawerContent skips recomposition cleanly
    val onDrawerClose = remember(scope, drawerState) { { scope.launch { drawerState.close() }; Unit } }
    val onDrawerSelectCompany = remember(viewModel, scope, drawerState) {
        { index: Int ->
            viewModel.switchCompanyByIndex(index)
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerNavigate = remember(viewModel, scope, drawerState) {
        { target: AppScreen ->
            viewModel.navigateTo(target)
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerOpenSalesDoc = remember(viewModel, scope, drawerState) {
        { mode: SalesDocMode ->
            viewModel.openSalesDocList(mode)
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerOpenPaymentIn = remember(viewModel, scope, drawerState) {
        {
            viewModel.openRecordPaymentInScreen(partyId = null)
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerOpenItemMaster = remember(viewModel, scope, drawerState) {
        {
            viewModel.openItemMaster()
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerOpenStockSection = remember(viewModel, scope, drawerState) {
        { section: StockSection ->
            viewModel.openStockSection(section)
            scope.launch { drawerState.close() }
            Unit
        }
    }
    val onDrawerActionFeedback = remember(viewModel, scope, drawerState) {
        { msg: String ->
            viewModel.showMessage(msg)
            scope.launch { drawerState.close() }
            Unit
        }
    }

    var drawerWidthPx by remember { mutableFloatStateOf(0f) }
    val isDrawerRendered by remember(drawerState) {
        derivedStateOf {
            if (drawerState.currentValue != DrawerValue.Closed ||
                drawerState.targetValue != DrawerValue.Closed ||
                drawerState.isAnimationRunning
            ) {
                true
            } else {
                val off = drawerState.currentOffset
                drawerWidthPx > 0f && !off.isNaN() && off > -drawerWidthPx + 2f
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen || uiState.currentScreen == AppScreen.DASHBOARD,
        drawerContent = {
            if (isDrawerRendered) {
                BuildXDrawerContent(
                    activeCompany = uiState.activeCompany,
                    companies = uiState.companies,
                    firmSettings = uiState.activeFirmSettings,
                    showUsersModule = uiState.activeFirmSettings.userManagementEnabled,
                    loyaltyEngineEnabled = uiState.loyaltyEngineEnabled,
                    currentScreen = uiState.currentScreen,
                    activeSalesDocMode = uiState.activeSalesDocMode,
                    selectedStockSection = uiState.selectedStockSection,
                    onClose = onDrawerClose,
                    onSelectCompany = onDrawerSelectCompany,
                    onNavigate = onDrawerNavigate,
                    onOpenSalesDoc = onDrawerOpenSalesDoc,
                    onOpenPaymentIn = onDrawerOpenPaymentIn,
                    onOpenItemMaster = onDrawerOpenItemMaster,
                    onOpenStockSection = onDrawerOpenStockSection,
                    onActionFeedback = onDrawerActionFeedback
                )
            } else {
                ModalDrawerSheet(
                    modifier = Modifier
                        .width(316.dp)
                        .fillMaxHeight()
                        .onSizeChanged { drawerWidthPx = it.width.toFloat() },
                    drawerContainerColor = SlateBg,
                    drawerTonalElevation = 0.dp
                ) {
                    Spacer(modifier = Modifier.fillMaxHeight())
                }
            }
        }
    ) {
        val isStockScreen = uiState.currentScreen in setOf(
            AppScreen.STOCK_ITEMS,
            AppScreen.ITEM_MASTER,
            AppScreen.ITEM_STATUS,
            AppScreen.ITEM_DETAILS,
            AppScreen.ADJUST_STOCK_LEDGER
        )
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
            LanGlobalStatusBanner(
                lanSyncState = lanSyncState,
                isStockScreen = isStockScreen,
                onRetrySync = { viewModel.triggerLanSyncNow() },
                onOpenLanSettings = { viewModel.openLanSyncSettings() }
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFFF8FAFC))) {
                // Shared safe-area: screens hosted under the global bottom nav get the nav bar height +
                // system nav inset reserved so lists/footers scroll fully above the bar on every screen.
                val reserveBottomNavSpace = uiState.currentScreen in SCREENS_WITH_GLOBAL_BOTTOM_NAV
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (reserveBottomNavSpace) Modifier.buildXBottomNavContentPadding() else Modifier)
                ) {
                when (uiState.currentScreen) {
                    AppScreen.DASHBOARD -> DashboardScreen(
                        uiState = uiState,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onToggleSearch = { viewModel.toggleDashboardSearch() },
                        onSearchQueryChange = { viewModel.updateDashboardSearch(it) },
                        onNotificationsClick = { viewModel.showMessage("${uiState.unpaidSupplierBillsCount} supplier ${if (uiState.unpaidSupplierBillsCount == 1) "bill" else "bills"} due") },
                        onShareClick = { viewModel.showMessage("BuildX GST summary ready to share") },
                        onProfileClick = { viewModel.navigateTo(AppScreen.BUSINESS_PROFILE) },
                        onOpenParties = { filter -> viewModel.navigateTo(AppScreen.ALL_PARTIES, filter) },
                        onNavigateScreen = { target ->
                            if (target == AppScreen.STOCK_ITEMS) {
                                viewModel.openItemMaster()
                            } else {
                                viewModel.navigateTo(target)
                            }
                        },
                        onVoucherClick = { voucher -> viewModel.openPartyDetailsForVoucher(voucher) },
                        onPartyClick = { partyId -> viewModel.openPartyDetailsPage(partyId) },
                        onItemClick = { itemId -> viewModel.openItemDetails(itemId) }
                    )

                    AppScreen.ALL_PARTIES -> AllPartiesScreen(
                        uiState = uiState,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onSearchChange = { viewModel.updatePartySearch(it) },
                        onSelectFilter = { viewModel.selectPartyFilter(it) },
                        onSelectGroup = { viewModel.selectPartyGroup(it) },
                        onPartyClick = { id -> viewModel.openPartyDetailsPage(id) },
                        onAddPartyClick = { viewModel.openAddNewPartyScreen() }
                    )

                    AppScreen.PARTY_ACTIVE_INACTIVE -> PartyActiveInactiveScreen(
                        companyName = uiState.activeCompany.name,
                        parties = uiState.parties,
                        inactivePartyDates = uiState.inactivePartyDates,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onOpenAllParties = { viewModel.navigateTo(AppScreen.ALL_PARTIES) },
                        onDeactivateParty = { party -> viewModel.deactivateParty(party) },
                        onActivateParty = { party -> viewModel.activateParty(party) }
                    )

                    AppScreen.ADD_NEW_PARTY -> AddNewPartyScreen(
                        editingParty = uiState.editingParty,
                        partyGroups = uiState.partyGroups,
                        firmSettings = uiState.activeFirmSettings,
                        onCreatePartyGroup = { name, cb -> viewModel.createPartyGroup(name, cb) },
                        onUpdatePartyGroup = { group, newName, cb -> viewModel.updatePartyGroup(group, newName, cb) },
                        onDeletePartyGroup = { group, cb -> viewModel.deletePartyGroup(group, cb) },
                        onBack = { viewModel.navigateBackFromAddParty() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onSavePartyExtended = { name, area, group, phone, openBal, openType, type, note, gstin, creditLimit, pan, email, whatsapp, contact, state, stateCode, billing, shipping, creditDays, role ->
                            val existing = uiState.editingParty
                            if (existing != null) {
                                viewModel.updateParty(
                                    existing = existing,
                                    name = name,
                                    area = area,
                                    partyGroup = group,
                                    phone = phone,
                                    gstin = gstin,
                                    creditLimit = creditLimit,
                                    note = note,
                                    openingBalance = openBal,
                                    openingBalanceType = openType,
                                    pan = pan,
                                    email = email,
                                    whatsappPhone = whatsapp,
                                    contactPerson = contact,
                                    state = state,
                                    stateCode = stateCode,
                                    billingAddress = billing,
                                    shippingAddress = shipping,
                                    creditPeriodDays = creditDays,
                                    partyRole = role
                                )
                            } else {
                                viewModel.addParty(
                                    name = name,
                                    area = area,
                                    partyGroup = group,
                                    phone = phone,
                                    balance = openBal,
                                    type = type,
                                    note = note,
                                    gstin = gstin,
                                    creditLimit = creditLimit,
                                    pan = pan,
                                    email = email,
                                    whatsappPhone = whatsapp,
                                    contactPerson = contact,
                                    state = state,
                                    stateCode = stateCode,
                                    billingAddress = billing,
                                    shippingAddress = shipping,
                                    creditPeriodDays = creditDays,
                                    partyRole = role
                                )
                            }
                        }
                    )

                    AppScreen.PARTY_DETAILS -> {
                        val activeParty = uiState.selectedPartyForDetail
                        if (activeParty != null) {
                            val partyVouchers = remember(uiState.vouchers, activeParty.id, activeParty.name) {
                                uiState.vouchers.filter { v ->
                                    val st = v.status.uppercase(java.util.Locale.US)
                                    !v.isDeleted && st != "CANCELLED" && st != "VOID" && st != "DELETED" &&
                                        (v.partyId == activeParty.id ||
                                            v.partyName.equals(activeParty.name, ignoreCase = true))
                                }
                            }
                            PartyDetailsScreen(
                                party = activeParty,
                                vouchers = partyVouchers,
                                companyProfile = uiState.activeCompany,
                                primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                                firmSettings = uiState.activeFirmSettings,
                                voucherLineItems = uiState.voucherLineItems,
                                stockItems = uiState.stockItems,
                                onBack = { viewModel.navigateBackToParties() },
                                onEditParty = {
                                    viewModel.openEditPartyScreen(activeParty.id)
                                },
                                onSaleTransactionClick = { saleTx ->
                                    viewModel.openCreateSaleScreen(
                                        partyId = activeParty.id,
                                        existingVoucherId = saleTx.id,
                                        mode = SalesDocMode.fromVoucherType(saleTx.voucherType)
                                    )
                                },
                                onPaymentTransactionClick = { payTx ->
                                    if (payTx.voucherType == VoucherType.PAY_OUT) {
                                        viewModel.openRecordPaymentOutScreen(
                                            partyId = activeParty.id,
                                            existingVoucherId = payTx.id
                                        )
                                    } else {
                                        viewModel.openRecordPaymentInScreen(
                                            partyId = activeParty.id,
                                            existingVoucherId = payTx.id
                                        )
                                    }
                                },
                                onEWayBillClick = { viewModel.navigateTo(AppScreen.E_WAY_BILL) },
                                onTakePayment = { target ->
                                    if (target.type == PartyType.PAYABLE) {
                                        viewModel.openRecordPaymentOutScreen(partyId = target.id)
                                    } else {
                                        viewModel.openRecordPaymentInScreen(partyId = target.id)
                                    }
                                },
                                onAddSale = { target ->
                                    if (target.type == PartyType.PAYABLE) {
                                        viewModel.openNewPurchaseVoucherScreen(partyId = target.id)
                                    } else {
                                        viewModel.openNewSaleVoucherScreen(partyId = target.id)
                                    }
                                },
                                onMarkSettled = { target -> viewModel.settleParty(target) },
                                onDeleteParty = { target -> viewModel.deleteParty(target) },
                                onDeleteVoucher = { target ->
                                    when (target.voucherType) {
                                        VoucherType.PAY_IN -> viewModel.deletePaymentIn(target)
                                        VoucherType.PAY_OUT -> viewModel.deletePaymentOut(target)
                                        VoucherType.E_WAY_BILL -> viewModel.deleteEWayBill(target)
                                        else -> viewModel.deleteSalesDoc(SalesDocMode.fromVoucherType(target.voucherType), target)
                                    }
                                },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        } else {
                            AllPartiesScreen(
                                uiState = uiState,
                                onBack = { viewModel.navigateBackToDashboard() },
                                onSearchChange = { viewModel.updatePartySearch(it) },
                                onSelectFilter = { viewModel.selectPartyFilter(it) },
                                onSelectGroup = { viewModel.selectPartyGroup(it) },
                                onPartyClick = { id -> viewModel.openPartyDetailsPage(id) },
                                onAddPartyClick = { viewModel.openAddNewPartyScreen() }
                            )
                        }
                    }

                    AppScreen.CREATE_SALE -> CreateSaleScreen(
                        docMode = uiState.activeSalesDocMode,
                        existingVoucher = uiState.editingSaleVoucher,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        partyGroups = uiState.partyGroups,
                        stockItems = uiState.stockItems,
                        allVouchers = uiState.vouchers,
                        existingLineItems = uiState.voucherLineItems,
                        firmSettings = uiState.activeFirmSettings,
                        companyState = uiState.activeCompany.state,
                        companyGstin = uiState.activeCompany.gstin,
                        loyaltyAccounts = uiState.loyaltyAccounts,
                        godownManagementEnabled = uiState.godownManagementEnabled,
                        godownDefaultAllocationEnabled = uiState.godownDefaultAllocationEnabled,
                        godowns = uiState.godowns,
                        godownStock = uiState.godownStock,
                        defaultPurchaseGodownId = uiState.defaultPurchaseGodownId,
                        defaultSalesGodownId = uiState.defaultSalesGodownId,
                        godownAllocationMode = uiState.godownAllocationMode,
                        onSuggestAllocations = { item, qty, prefId ->
                            viewModel.suggestGodownAllocationsSuspend(item, qty, prefId)
                        },
                        onBack = { viewModel.navigateBackFromCreateSale() },
                        onAddNewParty = { viewModel.openAddNewPartyScreen() },
                        onEditParty = { target ->
                            viewModel.openEditPartyScreen(target.id)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onCreateQuickStockItem = { name, hsn, unit, rate, gst ->
                            val isPurch = uiState.activeSalesDocMode.isPurchase
                            viewModel.addStockItem(
                                name = name,
                                hsnCode = hsn,
                                unit = unit,
                                quantity = 0,
                                salePrice = if (isPurch) 0.0 else rate,
                                purchasePrice = if (isPurch) rate else 0.0,
                                gstRate = gst
                            )
                        },
                        onSaveInvoiceWithParityMeta = { existing, party, invNo, date, time, total, received, gst, payType, notes, lines, discPct, discAmt, loyaltyDisc, loyaltyPts, isRcm, isBlockedItc ->
                            viewModel.saveSalesDoc(
                                mode = uiState.activeSalesDocMode,
                                existingVoucher = existing,
                                party = party,
                                docNumber = invNo,
                                dateLabel = date,
                                timeLabel = time,
                                totalAmount = total,
                                receivedAmount = received,
                                gstPercent = gst,
                                paymentType = payType,
                                notes = notes,
                                lineItems = lines,
                                extraDiscPct = discPct,
                                extraDiscAmt = discAmt,
                                loyaltyDiscount = loyaltyDisc,
                                loyaltyPointsRedeemed = loyaltyPts,
                                isRcm = isRcm,
                                isBlockedItc = isBlockedItc
                            )
                        }
                    )

                    AppScreen.NEW_SALE_VOUCHER -> NewSaleVoucherScreen(
                        isPurchase = false,
                        docMode = uiState.activeSalesDocMode,
                        activeCompanyName = uiState.activeCompany.name,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        partyGroups = uiState.partyGroups,
                        stockItems = uiState.stockItems,
                        allVouchers = uiState.vouchers,
                        firmSettings = uiState.activeFirmSettings,
                        companyState = uiState.activeCompany.state,
                        companyGstin = uiState.activeCompany.gstin,
                        availableCompanyNames = uiState.companies.map { it.name },
                        loyaltyAccounts = uiState.loyaltyAccounts,
                        godownManagementEnabled = uiState.godownManagementEnabled,
                        godownDefaultAllocationEnabled = uiState.godownDefaultAllocationEnabled,
                        godowns = uiState.godowns,
                        godownStock = uiState.godownStock,
                        defaultPurchaseGodownId = uiState.defaultPurchaseGodownId,
                        defaultSalesGodownId = uiState.defaultSalesGodownId,
                        godownAllocationMode = uiState.godownAllocationMode,
                        onSuggestAllocations = { item, qty, prefId ->
                            viewModel.suggestGodownAllocationsSuspend(item, qty, prefId)
                        },
                        onSwitchCompanyByName = { firmName ->
                            val idx = uiState.companies.indexOfFirst { it.name == firmName }
                            if (idx >= 0) viewModel.switchCompanyByIndex(idx)
                        },
                        onBack = { viewModel.navigateBackFromCreateSale() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onCreateQuickStockItem = { name, hsn, unit, rate, gst ->
                            viewModel.addStockItem(
                                name = name,
                                hsnCode = hsn,
                                unit = unit,
                                quantity = 0,
                                salePrice = rate,
                                gstRate = gst
                            )
                        },
                        onSaveVoucherWithParityMeta = { party, invNo, date, time, total, received, gst, payType, notes, stayOnScreen, lines, discPct, discAmt, linkedDoc, loyaltyDisc, loyaltyPts, isRcm, isBlockedItc ->
                            viewModel.saveSalesDoc(
                                mode = uiState.activeSalesDocMode,
                                existingVoucher = null,
                                party = party,
                                docNumber = invNo,
                                dateLabel = date,
                                timeLabel = time,
                                totalAmount = total,
                                receivedAmount = received,
                                gstPercent = gst,
                                paymentType = payType,
                                notes = notes,
                                stayOnScreen = stayOnScreen,
                                lineItems = lines,
                                extraDiscPct = discPct,
                                extraDiscAmt = discAmt,
                                linkedDocNo = linkedDoc,
                                loyaltyDiscount = loyaltyDisc,
                                loyaltyPointsRedeemed = loyaltyPts,
                                isRcm = isRcm,
                                isBlockedItc = isBlockedItc
                            )
                        }
                    )

                    AppScreen.NEW_PURCHASE_VOUCHER -> {
                        val activePurchaseMode = if (uiState.activeSalesDocMode.isPurchase) {
                            uiState.activeSalesDocMode
                        } else {
                            SalesDocMode.PURCHASE
                        }
                        NewSaleVoucherScreen(
                            isPurchase = true,
                            docMode = activePurchaseMode,
                            activeCompanyName = uiState.activeCompany.name,
                            initialParty = uiState.selectedPartyForDetail,
                            allParties = uiState.parties,
                            partyGroups = uiState.partyGroups,
                            stockItems = uiState.stockItems,
                            allVouchers = uiState.vouchers,
                            firmSettings = uiState.activeFirmSettings,
                            companyState = uiState.activeCompany.state,
                            companyGstin = uiState.activeCompany.gstin,
                            availableCompanyNames = uiState.companies.map { it.name },
                            godownManagementEnabled = uiState.godownManagementEnabled,
                            godownDefaultAllocationEnabled = uiState.godownDefaultAllocationEnabled,
                            godowns = uiState.godowns,
                            godownStock = uiState.godownStock,
                            defaultPurchaseGodownId = uiState.defaultPurchaseGodownId,
                            defaultSalesGodownId = uiState.defaultSalesGodownId,
                            godownAllocationMode = uiState.godownAllocationMode,
                            onSuggestAllocations = { item, qty, prefId ->
                                viewModel.suggestGodownAllocationsSuspend(item, qty, prefId)
                            },
                            onSwitchCompanyByName = { firmName ->
                                val idx = uiState.companies.indexOfFirst { it.name == firmName }
                                if (idx >= 0) viewModel.switchCompanyByIndex(idx)
                            },
                            onBack = { viewModel.navigateBackFromCreateSale() },
                            onShowFeedback = { msg -> viewModel.showMessage(msg) },
                            onCreateQuickStockItem = { name, hsn, unit, rate, gst ->
                                viewModel.addStockItem(
                                    name = name,
                                    hsnCode = hsn,
                                    unit = unit,
                                    quantity = 0,
                                    salePrice = 0.0,
                                    purchasePrice = rate,
                                    gstRate = gst
                                )
                            },
                            onSaveVoucherWithParityMeta = { party, docNo, date, time, total, paid, gst, payType, notes, stayOnScreen, lines, discPct, discAmt, linkedDoc, _, _, isRcm, isBlockedItc ->
                                viewModel.saveSalesDoc(
                                    mode = activePurchaseMode,
                                    existingVoucher = null,
                                    party = party,
                                    docNumber = docNo,
                                    dateLabel = date,
                                    timeLabel = time,
                                    totalAmount = total,
                                    receivedAmount = paid,
                                    gstPercent = gst,
                                    paymentType = payType,
                                    notes = notes,
                                    stayOnScreen = stayOnScreen,
                                    lineItems = lines,
                                    extraDiscPct = discPct,
                                    extraDiscAmt = discAmt,
                                    linkedDocNo = linkedDoc,
                                    isRcm = isRcm,
                                    isBlockedItc = isBlockedItc
                                )
                            }
                        )
                    }

                    AppScreen.SALE_LIST -> SaleInvoicesScreen(
                        docMode = uiState.activeSalesDocMode,
                        companyName = uiState.activeCompany.name,
                        vouchers = uiState.vouchers,
                        parties = uiState.parties,
                        availableGroups = uiState.availablePartyGroups,
                        companyProfile = uiState.activeCompany,
                        voucherLineItems = uiState.voucherLineItems,
                        primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                        firmSettings = uiState.activeFirmSettings,
                        stockItems = uiState.stockItems,
                        staffNames = uiState.staffMembers.map { it.name },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddSaleClick = {
                            viewModel.openNewSaleVoucherScreen(partyId = null, mode = uiState.activeSalesDocMode)
                        },
                        onEditInvoiceClick = { invoice ->
                            viewModel.openSaleInvoiceDetail(invoice.id, mode = uiState.activeSalesDocMode)
                        },
                        onDeleteInvoiceClick = { invoice ->
                            viewModel.deleteSalesDoc(uiState.activeSalesDocMode, invoice)
                        },
                        onRecordPaymentClick = { partyId ->
                            viewModel.openRecordPaymentInScreen(partyId = partyId)
                        },
                        onConvertEstimateClick = { doc ->
                            viewModel.convertSalesDocToSaleInvoice(doc)
                        },
                        onSettleCreditNoteClick = { doc ->
                            viewModel.settleCreditNote(doc)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.SALE_INVOICE_DETAIL -> {
                        val activeDocMode = uiState.activeSalesDocMode
                        val activeInvoice = uiState.selectedSaleInvoiceForDetail
                            ?: uiState.vouchers.firstOrNull { it.voucherType == activeDocMode.voucherType }
                        if (activeInvoice != null) {
                            val matchedParty = remember(uiState.parties, activeInvoice.partyId, activeInvoice.partyName) {
                                uiState.parties.firstOrNull {
                                    (activeInvoice.partyId > 0L && it.id == activeInvoice.partyId) ||
                                        it.name.equals(activeInvoice.partyName, ignoreCase = true)
                                }
                            }
                            SaleInvoiceDetailScreen(
                                docMode = activeDocMode,
                                companyName = uiState.activeCompany.name,
                                voucher = activeInvoice,
                                party = matchedParty,
                                stockItems = uiState.stockItems,
                                voucherLineItems = uiState.voucherLineItems,
                                companyProfile = uiState.activeCompany,
                                primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                                firmSettings = uiState.activeFirmSettings,
                                onBack = { viewModel.navigateBackFromSaleInvoiceDetail() },
                                onEditInvoice = { inv ->
                                    viewModel.openCreateSaleScreen(
                                        partyId = matchedParty?.id ?: inv.partyId.takeIf { it > 0L },
                                        existingVoucherId = inv.id,
                                        mode = activeDocMode
                                    )
                                },
                                onRecordPayment = { partyId ->
                                    if (activeDocMode.isPurchase) {
                                        viewModel.openRecordPaymentOutScreen(partyId = partyId)
                                    } else {
                                        viewModel.openRecordPaymentInScreen(partyId = partyId)
                                    }
                                },
                                onConvertToInvoice = { doc ->
                                    viewModel.convertSalesDocToSaleInvoice(doc)
                                },
                                onSettleCreditNote = { doc ->
                                    viewModel.settleCreditNote(doc)
                                },
                                onOpenPartyLedger = { partyId ->
                                    viewModel.openPartyDetailsPage(partyId)
                                },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        } else {
                            SaleInvoicesScreen(
                                docMode = activeDocMode,
                                companyName = uiState.activeCompany.name,
                                vouchers = uiState.vouchers,
                                parties = uiState.parties,
                                availableGroups = uiState.availablePartyGroups,
                                companyProfile = uiState.activeCompany,
                                voucherLineItems = uiState.voucherLineItems,
                                primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                                firmSettings = uiState.activeFirmSettings,
                                stockItems = uiState.stockItems,
                                staffNames = uiState.staffMembers.map { it.name },
                                onBack = { viewModel.navigateBackToDashboard() },
                                onAddSaleClick = {
                                    if (activeDocMode.isPurchase) {
                                        viewModel.openNewPurchaseVoucherScreen(partyId = null, mode = activeDocMode)
                                    } else {
                                        viewModel.openNewSaleVoucherScreen(partyId = null, mode = activeDocMode)
                                    }
                                },
                                onEditInvoiceClick = { invoice ->
                                    viewModel.openSaleInvoiceDetail(invoice.id, mode = activeDocMode)
                                },
                                onDeleteInvoiceClick = { invoice ->
                                    viewModel.deleteSalesDoc(activeDocMode, invoice)
                                },
                                onRecordPaymentClick = { partyId ->
                                    if (activeDocMode.isPurchase) {
                                        viewModel.openRecordPaymentOutScreen(partyId = partyId)
                                    } else {
                                        viewModel.openRecordPaymentInScreen(partyId = partyId)
                                    }
                                },
                                onConvertEstimateClick = { doc ->
                                    viewModel.convertSalesDocToSaleInvoice(doc)
                                },
                                onSettleCreditNoteClick = { doc ->
                                    viewModel.settleCreditNote(doc)
                                },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        }
                    }

                    AppScreen.ESTIMATE_LIST -> SaleInvoicesScreen(
                        isEstimateMode = true,
                        companyName = uiState.activeCompany.name,
                        vouchers = uiState.vouchers,
                        parties = uiState.parties,
                        availableGroups = uiState.availablePartyGroups,
                        companyProfile = uiState.activeCompany,
                        voucherLineItems = uiState.voucherLineItems,
                        primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                        firmSettings = uiState.activeFirmSettings,
                        stockItems = uiState.stockItems,
                        staffNames = uiState.staffMembers.map { it.name },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddSaleClick = {
                            viewModel.openNewEstimateVoucherScreen(partyId = null)
                        },
                        onEditInvoiceClick = { estimate ->
                            viewModel.openEstimateDetail(estimate.id)
                        },
                        onDeleteInvoiceClick = { estimate ->
                            viewModel.deleteEstimate(estimate)
                        },
                        onRecordPaymentClick = {},
                        onConvertEstimateClick = { estimate ->
                            viewModel.convertEstimateToSaleInvoice(estimate)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.ESTIMATE_DETAIL -> {
                        val activeEstimate = uiState.selectedSaleInvoiceForDetail
                            ?: uiState.vouchers.firstOrNull { it.voucherType == VoucherType.ESTIMATE }
                        if (activeEstimate != null) {
                            val matchedParty = remember(uiState.parties, activeEstimate.partyId, activeEstimate.partyName) {
                                uiState.parties.firstOrNull {
                                    (activeEstimate.partyId > 0L && it.id == activeEstimate.partyId) ||
                                        it.name.equals(activeEstimate.partyName, ignoreCase = true)
                                }
                            }
                            SaleInvoiceDetailScreen(
                                isEstimateMode = true,
                                companyName = uiState.activeCompany.name,
                                voucher = activeEstimate,
                                party = matchedParty,
                                stockItems = uiState.stockItems,
                                voucherLineItems = uiState.voucherLineItems,
                                companyProfile = uiState.activeCompany,
                                primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                                firmSettings = uiState.activeFirmSettings,
                                onBack = { viewModel.navigateBackFromEstimateDetail() },
                                onEditInvoice = { est ->
                                    viewModel.openEditEstimateScreen(
                                        partyId = matchedParty?.id ?: est.partyId.takeIf { it > 0L },
                                        existingVoucherId = est.id
                                    )
                                },
                                onRecordPayment = {},
                                onConvertToInvoice = { est ->
                                    viewModel.convertEstimateToSaleInvoice(est)
                                },
                                onOpenPartyLedger = { partyId ->
                                    viewModel.openPartyDetailsPage(partyId)
                                },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        } else {
                            SaleInvoicesScreen(
                                isEstimateMode = true,
                                companyName = uiState.activeCompany.name,
                                vouchers = uiState.vouchers,
                                parties = uiState.parties,
                                availableGroups = uiState.availablePartyGroups,
                                companyProfile = uiState.activeCompany,
                                voucherLineItems = uiState.voucherLineItems,
                                primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                                firmSettings = uiState.activeFirmSettings,
                                stockItems = uiState.stockItems,
                                staffNames = uiState.staffMembers.map { it.name },
                                onBack = { viewModel.navigateBackToDashboard() },
                                onAddSaleClick = {
                                    viewModel.openNewEstimateVoucherScreen(partyId = null)
                                },
                                onEditInvoiceClick = { estimate ->
                                    viewModel.openEstimateDetail(estimate.id)
                                },
                                onDeleteInvoiceClick = { estimate ->
                                    viewModel.deleteEstimate(estimate)
                                },
                                onRecordPaymentClick = {},
                                onConvertEstimateClick = { estimate ->
                                    viewModel.convertEstimateToSaleInvoice(estimate)
                                },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        }
                    }

                    AppScreen.NEW_ESTIMATE_VOUCHER -> NewSaleVoucherScreen(
                        isPurchase = false,
                        isEstimate = true,
                        activeCompanyName = uiState.activeCompany.name,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        partyGroups = uiState.partyGroups,
                        stockItems = uiState.stockItems,
                        allVouchers = uiState.vouchers,
                        firmSettings = uiState.activeFirmSettings,
                        companyState = uiState.activeCompany.state,
                        companyGstin = uiState.activeCompany.gstin,
                        availableCompanyNames = uiState.companies.map { it.name },
                        godownManagementEnabled = uiState.godownManagementEnabled,
                        godownDefaultAllocationEnabled = uiState.godownDefaultAllocationEnabled,
                        godowns = uiState.godowns,
                        godownStock = uiState.godownStock,
                        defaultPurchaseGodownId = uiState.defaultPurchaseGodownId,
                        defaultSalesGodownId = uiState.defaultSalesGodownId,
                        godownAllocationMode = uiState.godownAllocationMode,
                        onSuggestAllocations = { item, qty, prefId ->
                            viewModel.suggestGodownAllocationsSuspend(item, qty, prefId)
                        },
                        onSwitchCompanyByName = { firmName ->
                            val idx = uiState.companies.indexOfFirst { it.name == firmName }
                            if (idx >= 0) viewModel.switchCompanyByIndex(idx)
                        },
                        onBack = { viewModel.navigateBackFromCreateSale() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onCreateQuickStockItem = { name, hsn, unit, rate, gst ->
                            viewModel.addStockItem(
                                name = name,
                                hsnCode = hsn,
                                unit = unit,
                                quantity = 0,
                                salePrice = rate,
                                gstRate = gst
                            )
                        },
                        onSaveVoucherWithLines = { party, estNo, date, time, total, _, gst, _, notes, stayOnScreen, lines, discPct, discAmt, _ ->
                            viewModel.saveSalesDoc(
                                mode = SalesDocMode.ESTIMATE,
                                existingVoucher = null,
                                party = party,
                                docNumber = estNo,
                                dateLabel = date,
                                timeLabel = time,
                                totalAmount = total,
                                receivedAmount = 0.0,
                                gstPercent = gst,
                                paymentType = "",
                                notes = notes,
                                stayOnScreen = stayOnScreen,
                                lineItems = lines,
                                extraDiscPct = discPct,
                                extraDiscAmt = discAmt
                            )
                        }
                    )

                    AppScreen.EDIT_ESTIMATE -> CreateSaleScreen(
                        isEstimate = true,
                        existingVoucher = uiState.editingSaleVoucher,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        partyGroups = uiState.partyGroups,
                        stockItems = uiState.stockItems,
                        allVouchers = uiState.vouchers,
                        existingLineItems = uiState.voucherLineItems,
                        firmSettings = uiState.activeFirmSettings,
                        companyState = uiState.activeCompany.state,
                        companyGstin = uiState.activeCompany.gstin,
                        godownManagementEnabled = uiState.godownManagementEnabled,
                        godownDefaultAllocationEnabled = uiState.godownDefaultAllocationEnabled,
                        godowns = uiState.godowns,
                        godownStock = uiState.godownStock,
                        defaultPurchaseGodownId = uiState.defaultPurchaseGodownId,
                        defaultSalesGodownId = uiState.defaultSalesGodownId,
                        godownAllocationMode = uiState.godownAllocationMode,
                        onSuggestAllocations = { item, qty, prefId ->
                            viewModel.suggestGodownAllocationsSuspend(item, qty, prefId)
                        },
                        onBack = { viewModel.navigateBackFromCreateSale() },
                        onAddNewParty = { viewModel.openAddNewPartyScreen() },
                        onEditParty = { target ->
                            viewModel.openEditPartyScreen(target.id)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onCreateQuickStockItem = { name, hsn, unit, rate, gst ->
                            viewModel.addStockItem(
                                name = name,
                                hsnCode = hsn,
                                unit = unit,
                                quantity = 0,
                                salePrice = rate,
                                gstRate = gst
                            )
                        },
                        onSaveInvoiceWithLines = { existing, party, estNo, date, time, total, _, gst, _, notes, lines, discPct, discAmt ->
                            viewModel.saveSalesDoc(
                                mode = SalesDocMode.ESTIMATE,
                                existingVoucher = existing,
                                party = party,
                                docNumber = estNo,
                                dateLabel = date,
                                timeLabel = time,
                                totalAmount = total,
                                receivedAmount = 0.0,
                                gstPercent = gst,
                                paymentType = "",
                                notes = notes,
                                lineItems = lines,
                                extraDiscPct = discPct,
                                extraDiscAmt = discAmt
                            )
                        }
                    )

                    AppScreen.E_WAY_BILL -> EWayBillsScreen(
                        companyName = uiState.activeCompany.name,
                        vouchers = uiState.vouchers,
                        parties = uiState.parties,
                        syncedEwayBills = syncedEwayBills,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onSaveEWayBill = { party, fallback, ewbNo, date, validUntil, total, isDraft, meta ->
                            viewModel.saveEWayBill(
                                party = party,
                                partyNameFallback = fallback,
                                ewbNumber = ewbNo,
                                dateLabel = date,
                                validUntilLabel = validUntil,
                                totalValue = total,
                                isDraft = isDraft,
                                meta = meta
                            )
                        },
                        onUpdatePartB = { v, mode, vehicle, transporter ->
                            viewModel.updateEWayBillPartB(v, mode, vehicle, transporter)
                        },
                        onActivateDraft = { v -> viewModel.activateDraftEWayBill(v) },
                        onActivateDraftWithNumber = { v, ewbNo -> viewModel.activateDraftEWayBill(v, ewbNo) },
                        onCancelEWayBill = { v -> viewModel.cancelEWayBill(v) },
                        onDeleteEWayBill = { v -> viewModel.deleteEWayBill(v) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.PURCHASE_LIST -> {
                        val activePurchaseMode = if (uiState.activeSalesDocMode.isPurchase) {
                            uiState.activeSalesDocMode
                        } else {
                            SalesDocMode.PURCHASE
                        }
                        SaleInvoicesScreen(
                            docMode = activePurchaseMode,
                            companyName = uiState.activeCompany.name,
                            vouchers = uiState.vouchers,
                            parties = uiState.parties,
                            availableGroups = uiState.availablePartyGroups,
                            companyProfile = uiState.activeCompany,
                            voucherLineItems = uiState.voucherLineItems,
                            primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                            firmSettings = uiState.activeFirmSettings,
                            stockItems = uiState.stockItems,
                            staffNames = uiState.staffMembers.map { it.name },
                            onBack = { viewModel.navigateBackToDashboard() },
                            onAddSaleClick = {
                                viewModel.openNewPurchaseVoucherScreen(partyId = null, mode = activePurchaseMode)
                            },
                            onEditInvoiceClick = { doc ->
                                viewModel.openSaleInvoiceDetail(doc.id, mode = activePurchaseMode)
                            },
                            onDeleteInvoiceClick = { doc ->
                                viewModel.deleteSalesDoc(activePurchaseMode, doc)
                            },
                            onConvertEstimateClick = { doc ->
                                viewModel.convertSalesDocToSaleInvoice(doc)
                            },
                            onSettleCreditNoteClick = { doc ->
                                viewModel.settleCreditNote(doc)
                            },
                            onRecordPaymentClick = { partyId ->
                                viewModel.openRecordPaymentOutScreen(partyId = partyId)
                            },
                            onShowFeedback = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    AppScreen.PAY_IN -> PaymentInListScreen(
                        vouchers = uiState.vouchers,
                        parties = uiState.parties,
                        availableGroups = uiState.availablePartyGroups,
                        companyProfile = uiState.activeCompany,
                        primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                        firmSettings = uiState.activeFirmSettings,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddPaymentInClick = {
                            viewModel.openRecordPaymentInScreen(partyId = null)
                        },
                        onEditPaymentInClick = { voucher, matchedParty ->
                            viewModel.openRecordPaymentInScreen(
                                partyId = matchedParty?.id,
                                existingVoucherId = voucher.id
                            )
                        },
                        onDeletePaymentInClick = { voucher ->
                            viewModel.deletePaymentIn(voucher)
                        },
                        onOpenPartyLedger = { partyId ->
                            viewModel.openPartyDetailsPage(partyId)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.RECORD_PAYMENT_IN -> RecordPaymentInScreen(
                        isPaymentOut = false,
                        existingVoucher = uiState.editingPaymentVoucher,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        allVouchers = uiState.vouchers,
                        availableGroups = uiState.availablePartyGroups,
                        bankAccounts = uiState.bankAccounts,
                        firmSettings = uiState.activeFirmSettings,
                        onBack = { viewModel.navigateBackFromPaymentIn() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onSavePaymentWithDetails = { party, voucherNo, dateLabel, received, discount, mode, linkedInvoice, remarks, bankAccountId, refNo ->
                            viewModel.savePaymentIn(
                                existingVoucher = uiState.editingPaymentVoucher,
                                party = party,
                                voucherNumber = voucherNo,
                                dateLabel = dateLabel,
                                receivedAmount = received,
                                discountAmount = discount,
                                paymentMode = mode,
                                linkedInvoice = linkedInvoice,
                                remarks = remarks,
                                bankAccountId = bankAccountId,
                                referenceNumber = refNo
                            )
                        }
                    )

                    AppScreen.PAY_OUT -> PaymentInListScreen(
                        vouchers = uiState.vouchers,
                        parties = uiState.parties,
                        availableGroups = uiState.availablePartyGroups,
                        isPaymentOut = true,
                        companyProfile = uiState.activeCompany,
                        primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                        firmSettings = uiState.activeFirmSettings,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddPaymentInClick = {
                            viewModel.openRecordPaymentOutScreen(partyId = null)
                        },
                        onEditPaymentInClick = { voucher, matchedParty ->
                            viewModel.openRecordPaymentOutScreen(
                                partyId = matchedParty?.id,
                                existingVoucherId = voucher.id
                            )
                        },
                        onDeletePaymentInClick = { voucher ->
                            viewModel.deletePaymentOut(voucher)
                        },
                        onOpenPartyLedger = { partyId ->
                            viewModel.openPartyDetailsPage(partyId)
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.RECORD_PAYMENT_OUT -> RecordPaymentInScreen(
                        isPaymentOut = true,
                        existingVoucher = uiState.editingPaymentVoucher,
                        initialParty = uiState.selectedPartyForDetail,
                        allParties = uiState.parties,
                        allVouchers = uiState.vouchers,
                        availableGroups = uiState.availablePartyGroups,
                        bankAccounts = uiState.bankAccounts,
                        firmSettings = uiState.activeFirmSettings,
                        onBack = { viewModel.navigateBackFromPaymentIn() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onSavePaymentWithDetails = { party, voucherNo, dateLabel, paid, discount, mode, linkedBill, remarks, bankAccountId, refNo ->
                            viewModel.savePaymentOut(
                                existingVoucher = uiState.editingPaymentVoucher,
                                party = party,
                                voucherNumber = voucherNo,
                                dateLabel = dateLabel,
                                paidAmount = paid,
                                discountAmount = discount,
                                paymentMode = mode,
                                linkedBill = linkedBill,
                                remarks = remarks,
                                bankAccountId = bankAccountId,
                                referenceNumber = refNo
                            )
                        }
                    )

                    AppScreen.STOCK_ITEMS -> InventoryHubScreen(
                        selectedSection = uiState.selectedStockSection,
                        items = uiState.stockItems,
                        adjustments = uiState.stockAdjustments,
                        serialRecords = uiState.serialImeiRecords,
                        onSelectSection = { section ->
                            if (section == com.example.viewmodel.StockSection.ITEM_AND_STOCK) {
                                viewModel.openItemMaster()
                            } else {
                                viewModel.openStockSection(section)
                            }
                        },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddClick = { viewModel.openAddItemScreen(asService = false) },
                        onOpenItemDetails = { itemId -> viewModel.openItemDetails(itemId) },
                        onOpenAdjustStockLedger = { itemId -> viewModel.openAdjustStockLedger(itemId) },
                        onAdjustStock = { item, delta, reason ->
                            viewModel.adjustStockItem(item, delta, reason)
                        },
                        onAddSerialRecord = { itemName, serial, batch, status, location ->
                            viewModel.addSerialImeiRecord(itemName, serial, batch, status, location)
                        }
                    )

                    AppScreen.ITEM_MASTER -> ItemMasterScreen(
                        items = uiState.stockItems,
                        firmSettings = uiState.activeFirmSettings,
                        isLanPaired = lanSyncState.isPaired,
                        onUpdateFirmSettings = { updated -> viewModel.saveFirmSettings(updated) },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onItemClick = { itemId -> viewModel.openItemDetails(itemId) },
                        onAddItemClick = { viewModel.openAddItemScreen(asService = false) },
                        onAddServiceClick = { viewModel.openAddItemScreen(asService = true) }
                    )

                    AppScreen.ITEM_STATUS -> ItemStatusScreen(
                        companyName = uiState.activeCompany.name,
                        items = uiState.stockItems,
                        inactiveItemIds = uiState.inactiveItemIds,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onItemClick = { itemId -> viewModel.openItemDetails(itemId) },
                        onToggleItemStatus = { item -> viewModel.toggleItemActiveStatus(item) },
                        onActivateAll = { viewModel.activateAllItems() },
                        onDeactivateSelected = { ids -> viewModel.deactivateSelectedItems(ids) }
                    )

                    AppScreen.STOCK_ADJUSTMENT_HISTORY -> StockAdjustmentHistoryScreen(
                        companyName = uiState.activeCompany.name,
                        adjustments = uiState.stockAdjustments,
                        stockItems = uiState.stockItems,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onNewAdjustmentClick = { viewModel.openAdjustStockLedger(null) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.SERIAL_IMEI_REGISTER -> SerialImeiRegisterScreen(
                        companyName = uiState.activeCompany.name,
                        serialRecords = uiState.serialImeiRecords,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAddToSaleBill = { viewModel.openNewSaleVoucherScreen(partyId = null) },
                        onAddSerialRecord = { itemName, serial, idType, variantSku, status, rack, bill, warranty ->
                            viewModel.addSerialImeiRecord(
                                itemName = itemName,
                                serialNumber = serial,
                                batchOrModel = variantSku,
                                status = status,
                                partyOrLocation = rack,
                                identifierType = idType,
                                purchaseBill = bill,
                                warrantyExpiry = warranty
                            )
                        },
                        onUpdateSerialStatus = { id, newStatus -> viewModel.updateSerialRecordStatus(id, newStatus) },
                        onDeleteSerialRecord = { id -> viewModel.deleteSerialRecord(id) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.ITEM_DETAILS -> ItemDetailsScreen(
                        item = uiState.selectedStockItem,
                        allItems = uiState.stockItems,
                        adjustments = uiState.stockAdjustments,
                        stockMovements = uiState.stockMovements,
                        vouchers = uiState.vouchers,
                        onBack = { viewModel.navigateBackFromItemDetails() },
                        onSelectItem = { id -> viewModel.selectDetailStockItem(id) },
                        onAdjustClick = {
                            viewModel.openAdjustStockLedger(uiState.selectedStockItem?.id)
                        },
                        onAddItemClick = { viewModel.openAddItemScreen(asService = false) },
                        onEditItemClick = { asService ->
                            viewModel.openAddItemScreen(
                                asService = asService,
                                editingItemId = uiState.selectedStockItem?.id
                            )
                        },
                        onDeleteItem = { target ->
                            viewModel.deleteStockItem(target)
                        }
                    )

                    AppScreen.ADD_ITEM_SERVICE -> AddItemServiceScreen(
                        initialIsService = uiState.addItemStartAsService,
                        editingItem = uiState.editingStockItem,
                        firmSettings = uiState.activeFirmSettings,
                        onClose = { viewModel.navigateBackFromAddItem() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onSaveItemExtended = { existing, name, hsn, unit, openingQty, openingStockDouble, salePrice, gstRate, code, purchasePrice, mrp, wholesale, barcode, category, alert, inclusive, isService, brand ->
                            if (existing != null) {
                                viewModel.updateStockItem(
                                    existing = existing,
                                    name = name,
                                    hsnCode = hsn,
                                    unit = unit,
                                    salePrice = salePrice,
                                    gstRate = gstRate,
                                    itemCode = code,
                                    purchasePrice = purchasePrice,
                                    mrp = mrp,
                                    wholesalePrice = wholesale,
                                    barcode = barcode,
                                    category = category,
                                    minStockAlert = alert,
                                    isTaxInclusive = inclusive,
                                    isService = isService,
                                    brand = brand
                                )
                            } else {
                                viewModel.addStockItem(
                                    name = name,
                                    hsnCode = hsn,
                                    unit = unit,
                                    quantity = openingQty,
                                    stockQuantity = openingStockDouble,
                                    salePrice = salePrice,
                                    gstRate = gstRate,
                                    itemCode = code,
                                    purchasePrice = purchasePrice,
                                    mrp = mrp,
                                    wholesalePrice = wholesale,
                                    barcode = barcode,
                                    category = category,
                                    minStockAlert = alert,
                                    isTaxInclusive = inclusive,
                                    isService = isService,
                                    brand = brand
                                )
                            }
                        }
                    )

                    AppScreen.ADJUST_STOCK_LEDGER -> AdjustStockLedgerScreen(
                        initialItem = uiState.selectedStockItem,
                        allItems = uiState.stockItems,
                        godownManagementEnabled = uiState.godownManagementEnabled,
                        godowns = uiState.godowns,
                        defaultGodownId = uiState.defaultPurchaseGodownId.ifBlank { uiState.defaultSalesGodownId },
                        onClose = { viewModel.navigateBackFromAdjustStock() },
                        onConfirmAdjustment = { targetItem, delta, rate, reason, batch, remarks ->
                            viewModel.adjustStockItem(
                                item = targetItem,
                                deltaQty = delta,
                                reason = reason,
                                valuationRate = rate,
                                batchNumber = batch,
                                remarks = remarks,
                                navigateBackAfter = true
                            )
                        },
                        onConfirmAdjustmentWithGodown = { targetItem, delta, rate, reason, batch, remarks, gid ->
                            viewModel.adjustStockItem(
                                item = targetItem,
                                deltaQty = delta,
                                reason = reason,
                                valuationRate = rate,
                                batchNumber = batch,
                                remarks = remarks,
                                navigateBackAfter = true,
                                godownId = gid
                            )
                        }
                    )

                    AppScreen.LOYALTY_POINTS -> LoyaltyPointsScreen(
                        accounts = uiState.loyaltyAccounts,
                        engineEnabled = uiState.loyaltyEngineEnabled,
                        accrualPercent = uiState.loyaltyAccrualPercent,
                        pointValueInr = uiState.loyaltyPointValueInr,
                        companyName = uiState.activeCompany.name,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onOpenCustomerDetail = { partyId -> viewModel.openLoyaltyAccountDetail(partyId) },
                        onCreditOrRedeemPoints = { partyId, pts, isRedeem, reason ->
                            viewModel.creditOrRedeemLoyaltyPoints(partyId, pts, isRedeem, reason)
                        },
                        onTogglePartyActive = { partyId -> viewModel.togglePartyLoyaltyActive(partyId) },
                        onToggleGlobalEngine = { viewModel.toggleLoyaltyEngine() },
                        onUpdateSettings = { pct, valInr -> viewModel.updateLoyaltySettings(pct, valInr) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.LOYALTY_ACCOUNT_DETAIL -> {
                        val activeAccount = uiState.selectedLoyaltyAccount
                        if (activeAccount != null) {
                            LoyaltyAccountDetailScreen(
                                account = activeAccount,
                                pointValueInr = uiState.loyaltyPointValueInr,
                                companyName = uiState.activeCompany.name,
                                onBack = { viewModel.navigateBackFromLoyaltyDetail() },
                                onCreditOrRedeemPoints = { pts, isRedeem, reason ->
                                    viewModel.creditOrRedeemLoyaltyPoints(activeAccount.partyId, pts, isRedeem, reason)
                                },
                                onToggleAutoApply = { viewModel.togglePartyLoyaltyAutoApply(activeAccount.partyId) },
                                onToggleActive = { viewModel.togglePartyLoyaltyActive(activeAccount.partyId) },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        } else {
                            LoyaltyPointsScreen(
                                accounts = uiState.loyaltyAccounts,
                                engineEnabled = uiState.loyaltyEngineEnabled,
                                accrualPercent = uiState.loyaltyAccrualPercent,
                                pointValueInr = uiState.loyaltyPointValueInr,
                                companyName = uiState.activeCompany.name,
                                onBack = { viewModel.navigateBackToDashboard() },
                                onOpenCustomerDetail = { partyId -> viewModel.openLoyaltyAccountDetail(partyId) },
                                onCreditOrRedeemPoints = { partyId, pts, isRedeem, reason ->
                                    viewModel.creditOrRedeemLoyaltyPoints(partyId, pts, isRedeem, reason)
                                },
                                onTogglePartyActive = { partyId -> viewModel.togglePartyLoyaltyActive(partyId) },
                                onToggleGlobalEngine = { viewModel.toggleLoyaltyEngine() },
                                onUpdateSettings = { pct, valInr -> viewModel.updateLoyaltySettings(pct, valInr) },
                                onShowFeedback = { msg -> viewModel.showMessage(msg) }
                            )
                        }
                    }

                    AppScreen.REPORT_PNL -> ReportPnLScreen(
                        uiState = uiState,
                        onBack = { viewModel.navigateTo(AppScreen.REPORTS_HUB) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.REPORTS_HUB -> ReportsHubScreen(
                        uiState = uiState,
                        activeTransactionReportId = uiState.activeTransactionReportId,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onOpenTransactionReport = { reportId -> viewModel.openTransactionReport(reportId) },
                        onOpenGodownReport = { reportId -> viewModel.openGodownReport(reportId) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.GODOWN_MANAGE_STORE -> GodownManageStoreScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBackToDashboard() }
                    )

                    AppScreen.GODOWN_SMART_LOCATOR -> SmartStockLocatorScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBackToDashboard() }
                    )

                    AppScreen.GODOWN_STOCK_TRANSFER -> GodownTransferScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateTo(AppScreen.GODOWN_MANAGE_STORE) }
                    )

                    AppScreen.GODOWN_REPORTS -> GodownReportsScreen(
                        reportId = uiState.activeGodownReportId,
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateTo(AppScreen.REPORTS_HUB) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.TRANSACTION_REPORT -> TransactionReportScreen(
                        reportId = uiState.activeTransactionReportId,
                        uiState = uiState,
                        onBack = { viewModel.navigateTo(AppScreen.REPORTS_HUB) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onNewSaleClick = { viewModel.openNewSaleVoucherScreen(partyId = null) },
                        onOpenInvoiceDetail = { invId -> viewModel.openSaleInvoiceDetail(invId, mode = SalesDocMode.SALE) }
                    )

                    AppScreen.BUSINESS_PROFILE -> {
                        val profileCompany = remember(uiState.isAddingNewCompany, uiState.activeCompany) {
                            if (uiState.isAddingNewCompany) {
                                com.example.viewmodel.CompanyProfile(
                                    id = -1,
                                    name = "",
                                    email = "",
                                    planBadge = "PRO",
                                    phone = "",
                                    gstin = "",
                                    state = uiState.activeCompany.state
                                )
                            } else {
                                uiState.activeCompany
                            }
                        }
                        BusinessProfileScreen(
                            company = profileCompany,
                            isNewFirm = uiState.isAddingNewCompany,
                            onBack = { viewModel.navigateBackFromBusinessProfile() },
                            onSaveProfile = { updated -> viewModel.saveCompanyProfile(updated, navigateBackAfter = true) },
                            onUpdateBankAccounts = { accounts, msg ->
                                if (uiState.isAddingNewCompany) {
                                    msg?.let { viewModel.showMessage(it) }
                                } else {
                                    viewModel.updateCompanyBankAccounts(accounts, msg)
                                }
                            },
                            onShowFeedback = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    AppScreen.USERS -> StaffManagementScreen(
                        companyName = uiState.activeCompany.name,
                        staffMembers = uiState.staffMembers,
                        userManagementEnabled = uiState.activeFirmSettings.userManagementEnabled,
                        userFilterEnabled = uiState.activeFirmSettings.userFilterEnabled,
                        canToggleUserManagement = uiState.activeFirmRole.equals("OWNER", ignoreCase = true) ||
                            uiState.activeFirmRole.equals("SUPER_ADMIN", ignoreCase = true) ||
                            uiState.activeFirmRole.equals("ADMIN", ignoreCase = true),
                        onToggleUserManagement = { enabled -> viewModel.setUserManagementEnabled(enabled) },
                        onToggleUserFilter = { enabled -> viewModel.setUserFilterEnabled(enabled) },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onOpenProfile = { viewModel.navigateTo(AppScreen.BUSINESS_PROFILE) },
                        onOpenAccountantAccess = { viewModel.openAccountantAccess(returnTo = AppScreen.USERS) },
                        onOpenAddStaffWizard = { viewModel.openAddStaffScreen(editingStaffId = null) },
                        onOpenEditStaffWizard = { member -> viewModel.openAddStaffScreen(editingStaffId = member.id) },
                        onSaveStaff = { member -> viewModel.saveStaffMember(member) },
                        onToggleSuspend = { member -> viewModel.toggleStaffSuspend(member) },
                        onDeleteStaff = { member -> viewModel.deleteStaffMember(member) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.ADD_STAFF_USER -> AddStaffWizardScreen(
                        companyName = uiState.activeCompany.name,
                        companyGstin = uiState.activeCompany.gstin,
                        existingMember = uiState.editingStaffMember,
                        existingCount = uiState.staffMembers.size,
                        onClose = { viewModel.navigateBackFromAddStaff() },
                        onOpenProfile = { viewModel.navigateTo(AppScreen.BUSINESS_PROFILE) },
                        onSaveStaff = { member, permCount ->
                            viewModel.saveStaffMember(
                                member = member,
                                permissionCount = permCount,
                                navigateBackToUsers = true
                            )
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.IMPORT_ITEMS -> ImportItemsScreen(
                        companyName = uiState.activeCompany.name,
                        existingItems = uiState.stockItems,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onCommitImport = { rows -> viewModel.importStockItems(rows) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.IMPORT_PARTIES -> ImportPartiesScreen(
                        companyName = uiState.activeCompany.name,
                        existingParties = uiState.parties,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onCommitImport = { rows -> viewModel.importParties(rows) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.BARCODE_GENERATOR -> BarcodeGeneratorScreen(
                        companyName = uiState.activeCompany.name,
                        stockItems = uiState.stockItems,
                        itemBarcodes = uiState.itemBarcodes,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onAssignBarcode = { itemId, code -> viewModel.assignItemBarcode(itemId, code) },
                        onBulkGenerateMissing = { ids -> viewModel.bulkGenerateMissingBarcodes(ids) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.ACCOUNTANT_ACCESS -> AccountantAccessScreen(
                        companyNames = uiState.companies.map { it.name },
                        accountants = uiState.accountants,
                        onBack = { viewModel.navigateBackFromAccountantAccess() },
                        onAddAccountant = { viewModel.openConfigureAccountant(null) },
                        onEditAccountant = { record -> viewModel.openConfigureAccountant(record) },
                        onToggleSuspend = { record -> viewModel.toggleAccountantSuspend(record) },
                        onDeleteAccountant = { record -> viewModel.deleteAccountantAccess(record) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.CONFIGURE_ACCOUNTANT_ACCESS -> ConfigureAccountantAccessScreen(
                        activeCompanyName = uiState.activeCompany.name,
                        availableCompanyNames = uiState.companies.map { it.name },
                        existingRecord = uiState.editingAccountant,
                        onCancel = { viewModel.navigateBackFromConfigureAccountant() },
                        onSave = { record -> viewModel.saveAccountantAccess(record) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.BULK_UPDATE_ITEMS -> BulkUpdateItemsScreen(
                        companyName = uiState.activeCompany.name,
                        stockItems = uiState.stockItems,
                        inactiveItemIds = uiState.inactiveItemIds,
                        itemCategories = uiState.itemCategories,
                        itemLowStockAlerts = uiState.itemLowStockAlerts,
                        itemDiscounts = uiState.itemDiscounts,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onOpenProfile = { viewModel.navigateTo(AppScreen.BUSINESS_PROFILE) },
                        onApplyBulkUpdate = { ids, field, cat, unit, gst, active, alert, discount ->
                            viewModel.applyBulkItemUpdate(
                                itemIds = ids,
                                field = field,
                                categoryValue = cat,
                                unitValue = unit,
                                gstRateValue = gst,
                                statusActive = active,
                                lowStockAlertValue = alert,
                                discountPercentValue = discount
                            )
                        },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.EXPORT_ITEMS -> ExportItemsScreen(
                        companyName = uiState.activeCompany.name,
                        stockItems = uiState.stockItems,
                        inactiveItemIds = uiState.inactiveItemIds,
                        itemCategories = uiState.itemCategories,
                        itemLowStockAlerts = uiState.itemLowStockAlerts,
                        itemDiscounts = uiState.itemDiscounts,
                        itemBarcodes = uiState.itemBarcodes,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.VERIFY_MY_DATA -> VerifyMyDataScreen(
                        companyName = uiState.activeCompany.name,
                        parties = uiState.parties,
                        partyGroups = uiState.partyGroups,
                        stockItems = uiState.stockItems,
                        vouchers = uiState.vouchers,
                        voucherLineItems = uiState.voucherLineItems,
                        journalVouchers = uiState.journalVouchers,
                        journalLines = uiState.journalLines,
                        pendingOutboxCount = lanSyncState.pendingCount,
                        failedOutboxCount = lanSyncState.failedCount,
                        openConflictCount = lanSyncState.conflictCount,
                        onBack = { viewModel.navigateBackToDashboard() },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )

                    AppScreen.CLOSE_FINANCIAL_YEAR -> {
                        val fyValuationMethod = remember(uiState.activeFirmSettings.extraSettingsJson) {
                            runCatching {
                                val raw = uiState.activeFirmSettings.extraSettingsJson
                                if (raw.startsWith("{")) {
                                    org.json.JSONObject(raw).optString("stockValuationMethod", "FIFO").ifBlank { "FIFO" }
                                } else "FIFO"
                            }.getOrElse { "FIFO" }
                        }
                        CloseFinancialYearScreen(
                            company = uiState.activeCompany,
                            parties = uiState.parties,
                            vouchers = uiState.vouchers,
                            stockItems = uiState.stockItems,
                            stockMovements = uiState.stockMovements,
                            stockValuationMethod = fyValuationMethod,
                            totalReceivable = uiState.totalReceivable,
                            totalPayable = uiState.totalPayable,
                            closedYears = uiState.closedFinancialYears,
                            onBack = { viewModel.navigateBackToDashboard() },
                            onOpenProfile = { viewModel.navigateTo(AppScreen.BUSINESS_PROFILE) },
                            onOpenReviewStock = { viewModel.openItemMaster() },
                            onSealFinancialYear = { fyCode, period, stockVal, recCf, payCf, lockedCount, digest, passed ->
                                viewModel.closeFinancialYear(
                                    fyCode = fyCode,
                                    periodLabel = period,
                                    closingStockValuation = stockVal,
                                    receivableCarryForward = recCf,
                                    payableCarryForward = payCf,
                                    vouchersLocked = lockedCount,
                                    sha256Digest = digest,
                                    checksPassed = passed
                                )
                            },
                            onRollbackFinancialYear = { record ->
                                viewModel.rollbackClosedFinancialYear(record)
                            },
                            onShowFeedback = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    AppScreen.EXPENSES ->
                    com.example.ui.screens.ExpensesScreen(
                        vouchers = uiState.vouchers,
                        dedicatedExpenses = uiState.expenses,
                        canEdit = viewModel.hasPermission("payments.create"),
                        companyProfile = uiState.activeCompany,
                        primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
                        firmSettings = uiState.activeFirmSettings,
                        isLanPaired = lanSyncState.isPaired,
                        onShowFeedback = { msg -> viewModel.showMessage(msg) },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onSaveExpense = { existing, cat, amt, mode, notes ->
                            viewModel.saveExpense(existing, cat, amt, mode, notes)
                        },
                        onDeleteExpense = { exp ->
                            if (exp.id < 0L) {
                                val realExp = uiState.expenses.find { it.id == -exp.id }
                                if (realExp != null) viewModel.deleteDedicatedExpense(realExp)
                            } else {
                                viewModel.deletePaymentOut(exp)
                            }
                        }
                    )

                    AppScreen.ACCOUNTING_VOUCHERS -> AccountingVouchersScreen(
                        companyName = uiState.activeCompany.name,
                        contraVouchers = uiState.contraVouchers,
                        manualJournals = uiState.manualJournals,
                        expenses = uiState.expenses,
                        incomes = uiState.incomes,
                        bankAccounts = uiState.bankAccounts,
                        onSaveContra = { from, to, amt, narr -> viewModel.saveContraVoucher(null, from, to, amt, narration = narr) },
                        onDeleteContra = { viewModel.deleteContraVoucher(it) },
                        onSaveManualJournal = { narr, lines -> viewModel.saveManualJournal(null, narration = narr, lines = lines) },
                        onDeleteManualJournal = { viewModel.deleteManualJournal(it) },
                        onSaveExpense = { cat, amt, mode, notes -> viewModel.saveDedicatedExpense(null, cat, amt, paymentMode = mode, notes = notes) },
                        onDeleteExpense = { viewModel.deleteDedicatedExpense(it) },
                        onSaveIncome = { cat, amt, mode, notes -> viewModel.saveDedicatedIncome(null, cat, amt, paymentMode = mode, notes = notes) },
                        onDeleteIncome = { viewModel.deleteDedicatedIncome(it) },
                        onSaveBankAccount = { holder, bank, accNo, ifsc, openBal -> viewModel.saveBankAccountRoom(null, holder, bank, accountNumber = accNo, ifscCode = ifsc, openingBalance = openBal) },
                        onDeleteBankAccount = { viewModel.deleteBankAccountRoom(it) },
                        onBack = { viewModel.navigateBackToDashboard() },
                        onShowFeedback = { viewModel.showMessage(it) }
                    )

                AppScreen.SETTINGS_HOME -> SettingsHomeScreen(
                        activeCategoryId = uiState.activeSettingsCategoryId,
                        activeCompanyName = uiState.activeCompany.name,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onBackToDashboard = { viewModel.navigateBackToDashboard() },
                        onOpenCategory = { categoryId -> viewModel.openSettingsCategory(categoryId) }
                    )

                    AppScreen.SETTINGS_DETAIL -> SettingsDetailHostScreen(
                        uiState = uiState,
                        lanSyncState = lanSyncState,
                        onBackToSettingsHome = { viewModel.navigateBackFromSettingsDetail() },
                        onSwitchCompanyByIndex = { idx -> viewModel.switchCompanyByIndex(idx) },
                        onOpenAddFirmProfile = { viewModel.openBusinessProfile(isNewFirm = true) },
                        onOpenBusinessProfile = { viewModel.openBusinessProfile(isNewFirm = false) },
                        onOpenUsersScreen = { viewModel.navigateTo(AppScreen.USERS) },
                        onOpenLoyaltyDashboard = { viewModel.navigateTo(AppScreen.LOYALTY_POINTS) },
                        onSyncLoyaltyEngine = { enabled, pct, pointVal ->
                            viewModel.syncLoyaltyFromSettings(enabled, pct, pointVal)
                        },
                        onToggleUserManagement = { enabled ->
                            viewModel.setUserManagementEnabled(enabled)
                        },
                        onUpdateFirmSettings = { updated -> viewModel.saveFirmSettings(updated) },
                        onPairOrLoginLan = { hostUrl, certFp, token, identifier, password, cb ->
                            viewModel.pairOrLoginLan(hostUrl, certFp, token, identifier, password, cb)
                        },
                        onLogoutLan = { viewModel.logoutLan() },
                        onSyncLanNow = { viewModel.triggerLanSyncNow() },
                        onResolveLanConflictKeepServer = { viewModel.resolveLanConflictKeepServer(it) },
                        onResolveLanConflictRetry = { viewModel.resolveLanConflictRetry(it) },
                        onDiscardFailedLanOp = { viewModel.discardFailedLanOperation(it) },
                        onResetLocalData = { clearPair -> viewModel.resetAllLocalBusinessData(clearPair) },
                        onExportBackupJson = { viewModel.exportFirmBackupJson() },
                        onExportEncryptedBackup = { passphrase -> viewModel.exportFirmBackupJson(passphrase) },
                        onRestoreBackupJson = { rawJson -> viewModel.restoreFirmSettingsFromBackupJson(rawJson) },
                        onRestoreEncryptedBackup = { bytes, passphrase ->
                            viewModel.restoreFirmSettingsFromBackupBytes(bytes, passphrase)
                        },
                        onExportTallyXml = { fromDate, toDate, scope -> viewModel.exportTallyXml(fromDate, toDate, scope) },
                        onExportMasterExcel = { fromDate, toDate, scope -> viewModel.exportMasterExcelCsv(fromDate, toDate, scope) },
                        onDeleteCompany = { idx -> viewModel.deleteCompanyByIndex(idx) },
                        onShowFeedback = { msg -> viewModel.showMessage(msg) }
                    )
            }
                }

            // Show global Bottom Navigation Bar & Quick Create Speed Dial only on top-level tabs
            val showGlobalBottomNav = uiState.currentScreen in SCREENS_WITH_GLOBAL_BOTTOM_NAV

            if (showGlobalBottomNav) {
                QuickCreateSpeedDialOverlay(
                    visible = uiState.showQuickCreate,
                    onDismiss = { viewModel.setQuickCreateVisible(false) },
                    onSelectVoucher = { type ->
                        when (type) {
                            VoucherType.SALE -> viewModel.openNewSaleVoucherScreen(partyId = null)
                            VoucherType.PURCHASE -> viewModel.openNewPurchaseVoucherScreen(partyId = null)
                            VoucherType.PAY_IN -> viewModel.openRecordPaymentInScreen(partyId = null)
                            VoucherType.PAY_OUT -> viewModel.openRecordPaymentOutScreen(partyId = null)
                            else -> {
                                preselectedVoucherParty = null
                                viewModel.openVoucherCreate(type)
                            }
                        }
                    },
                    onSelectNewItem = { viewModel.openAddItemScreen(asService = false) },
                    onSelectExpense = {
                        viewModel.setQuickCreateVisible(false)
                        viewModel.navigateTo(AppScreen.EXPENSES)
                    }
                )

                BuildXBottomNavBar(
                    currentScreen = uiState.currentScreen,
                    quickCreateOpen = uiState.showQuickCreate,
                    onSelectScreen = { target -> viewModel.navigateTo(target) },
                    onToggleQuickCreate = { viewModel.setQuickCreateVisible(!uiState.showQuickCreate) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            BuildXSnackbarOverlay(
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (showGlobalBottomNav) 86.dp else 16.dp)
            )
            }
        }
    }

    // Active Bottom Sheets
    if (uiState.showAddPartySheet) {
        AddPartyBottomSheet(
            onDismiss = { viewModel.setAddPartySheetVisible(false) },
            onSaveParty = { name, area, group, phone, balance, type, note ->
                viewModel.addParty(name, area, group, phone, balance, type, note)
            }
        )
    }

    if (uiState.showEditPartySheet) {
        val targetParty = editingPartyTarget ?: uiState.selectedPartyForDetail
        targetParty?.let { activeParty ->
            EditPartyBottomSheet(
                party = activeParty,
                onDismiss = { viewModel.setEditPartySheetVisible(false) },
                onSaveChanges = { name, area, group, phone, gstin, creditLimit, note ->
                    viewModel.updateParty(activeParty, name, area, group, phone, gstin, creditLimit, note)
                }
            )
        }
    }

    uiState.activeVoucherCreateType?.let { vType ->
        CreateVoucherBottomSheet(
            voucherType = vType,
            parties = uiState.parties,
            preselectedParty = preselectedVoucherParty,
            onDismiss = { viewModel.closeVoucherCreate() },
            onSave = { party, fallback, amount, gst, note ->
                viewModel.recordVoucher(party, fallback, vType, amount, gst, note)
            }
        )
    }

    if (uiState.showAddStockSheet) {
        AddStockItemBottomSheet(
            onDismiss = { viewModel.setAddStockSheetVisible(false) },
            onSaveItem = { name, hsn, unit, qty, price, gst ->
                viewModel.addStockItem(name, hsn, unit, qty, price, gst)
            }
        )
    }

    if (showExpenseDialog) {
        var expCategory by remember { mutableStateOf("Office Expense") }
        var expAmountText by remember { mutableStateOf("") }
        var expMode by remember { mutableStateOf("CASH") }
        var expNotes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Record Business Expense", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = expCategory,
                        onValueChange = { expCategory = it },
                        label = { Text("Expense Category (e.g. Rent, Electricity)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expAmountText,
                        onValueChange = { expAmountText = it },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expMode,
                        onValueChange = { expMode = it },
                        label = { Text("Payment Mode (CASH / UPI / BANK)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expNotes,
                        onValueChange = { expNotes = it },
                        label = { Text("Remarks (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = expAmountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            viewModel.recordExpense(
                                category = expCategory,
                                amount = amt,
                                paymentMode = expMode.ifBlank { "CASH" },
                                notes = expNotes
                            )
                            showExpenseDialog = false
                        } else {
                            viewModel.showMessage("Enter a valid expense amount")
                        }
                    }
                ) {
                    Text("Save Expense")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExpenseDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BuildXSnackbarOverlay(
    viewModel: BuildXViewModel,
    modifier: Modifier = Modifier
) {
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val message = snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier
    )
}

@Composable
private fun LanGlobalStatusBanner(
    lanSyncState: LanSyncUiState,
    isStockScreen: Boolean,
    onRetrySync: () -> Unit,
    onOpenLanSettings: () -> Unit
) {
    if (!lanSyncState.isPaired) return
    val showBanner = lanSyncState.connectionState != LanConnectionState.ONLINE ||
        lanSyncState.pendingCount > 0 ||
        lanSyncState.failedCount > 0 ||
        lanSyncState.conflictCount > 0 ||
        (isStockScreen && lanSyncState.isStockStale)
    if (!showBanner) return

    val isAlert = lanSyncState.connectionState == LanConnectionState.REVOKED ||
        lanSyncState.connectionState == LanConnectionState.AUTH_EXPIRED ||
        lanSyncState.conflictCount > 0 ||
        lanSyncState.failedCount > 0

    val bgColor = when {
        isAlert -> Color(0xFFFEE2E2)
        lanSyncState.connectionState != LanConnectionState.ONLINE -> Color(0xFFFEF3C7)
        else -> Color(0xFFDBEAFE)
    }
    val fgColor = when {
        isAlert -> Color(0xFF991B1B)
        lanSyncState.connectionState != LanConnectionState.ONLINE -> Color(0xFF92400E)
        else -> Color(0xFF1E40AF)
    }
    val summaryText = when {
        lanSyncState.connectionState == LanConnectionState.REVOKED -> "Device revoked on Windows Host. Tap to re-authenticate."
        lanSyncState.connectionState == LanConnectionState.AUTH_EXPIRED -> "LAN session expired. Tap to sign in again."
        lanSyncState.conflictCount > 0 -> "${lanSyncState.conflictCount} sync conflict(s) need attention."
        lanSyncState.connectionState != LanConnectionState.ONLINE -> {
            val stockNote = if (isStockScreen) " • Stock cached/stale" else ""
            val qNote = if (lanSyncState.pendingCount > 0) " • ${lanSyncState.pendingCount} queued" else ""
            "Offline (Host unreachable)$qNote$stockNote"
        }
        lanSyncState.failedCount > 0 -> "${lanSyncState.failedCount} operation(s) failed sync."
        else -> "${lanSyncState.pendingCount} pending change(s) syncing to Host..."
    }

    Surface(
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenLanSettings() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = when {
                    isAlert -> Icons.Rounded.WarningAmber
                    lanSyncState.connectionState != LanConnectionState.ONLINE -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.Sync
                },
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = summaryText,
                color = fgColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    if (lanSyncState.connectionState == LanConnectionState.REVOKED ||
                        lanSyncState.connectionState == LanConnectionState.AUTH_EXPIRED ||
                        lanSyncState.conflictCount > 0
                    ) {
                        onOpenLanSettings()
                    } else {
                        onRetrySync()
                    }
                }
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = fgColor, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (lanSyncState.conflictCount > 0) "Resolve" else "Retry",
                    color = fgColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
