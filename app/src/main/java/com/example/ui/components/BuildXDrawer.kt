package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FirmSettingsEntity
import com.example.data.SalesDocMode
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TealTileBg
import com.example.ui.theme.TertiaryContainer
import com.example.viewmodel.AppScreen
import com.example.viewmodel.CompanyProfile
import com.example.viewmodel.StockSection

@Composable
fun BuildXDrawerContent(
    activeCompany: CompanyProfile,
    companies: List<CompanyProfile> = listOf(activeCompany),
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    showUsersModule: Boolean = firmSettings.userManagementEnabled,
    loyaltyEngineEnabled: Boolean? = null,
    currentScreen: AppScreen,
    activeSalesDocMode: SalesDocMode = SalesDocMode.SALE,
    selectedStockSection: StockSection = StockSection.ITEM_AND_STOCK,
    onClose: () -> Unit,
    onSelectCompany: (Int) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenSalesDoc: (SalesDocMode) -> Unit = { mode ->
        onNavigate(if (mode == SalesDocMode.ESTIMATE) AppScreen.ESTIMATE_LIST else AppScreen.SALE_LIST)
    },
    onOpenPaymentIn: () -> Unit = { onNavigate(AppScreen.RECORD_PAYMENT_IN) },
    onOpenItemMaster: () -> Unit,
    onOpenStockSection: (StockSection) -> Unit,
    onActionFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val generalPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "general_taxes_settings", firmSettings, "taxSettings")
    }
    val itemPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "item_settings", firmSettings, "itemSettings")
    }
    val partyPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "party_settings", firmSettings, "partySettings")
    }
    val showEstimates = generalPrefs.optBoolean("enableEstimates", true)
    val showProforma = generalPrefs.optBoolean("enableProforma", true)
    val showDeliveryChallan = generalPrefs.optBoolean("enableDeliveryChallan", true)
    val showSaleOrder = generalPrefs.optBoolean("enableSaleOrder", true)
    val showPurchaseOrder = generalPrefs.optBoolean("enablePurchaseOrder", true)
    val showItemModule = itemPrefs.optBoolean("enableItemModule", true)
    val showLoyaltyModule = loyaltyEngineEnabled ?: partyPrefs.optBoolean("loyaltyEnabled", true)
    val showGodownManagement = generalPrefs.optBoolean("godownManagementEnabled", false)
    val showGodownTransfer = showGodownManagement && generalPrefs.optBoolean("godownTransferEnabled", false)
    val isGodownActive = currentScreen == AppScreen.GODOWN_MANAGE_STORE ||
        currentScreen == AppScreen.GODOWN_STOCK_TRANSFER
    val isInventoryActive = currentScreen == AppScreen.STOCK_ITEMS ||
        currentScreen == AppScreen.ITEM_MASTER ||
        currentScreen == AppScreen.ITEM_STATUS ||
        currentScreen == AppScreen.STOCK_ADJUSTMENT_HISTORY ||
        currentScreen == AppScreen.SERIAL_IMEI_REGISTER ||
        currentScreen == AppScreen.ITEM_DETAILS ||
        currentScreen == AppScreen.ADD_ITEM_SERVICE ||
        currentScreen == AppScreen.ADJUST_STOCK_LEDGER
    val isPartiesActive = currentScreen == AppScreen.ALL_PARTIES ||
        currentScreen == AppScreen.PARTY_ACTIVE_INACTIVE ||
        currentScreen == AppScreen.ADD_NEW_PARTY ||
        currentScreen == AppScreen.PARTY_DETAILS
    val isResourcesActive = currentScreen == AppScreen.IMPORT_ITEMS ||
        currentScreen == AppScreen.IMPORT_PARTIES ||
        currentScreen == AppScreen.BARCODE_GENERATOR ||
        currentScreen == AppScreen.ACCOUNTANT_ACCESS ||
        currentScreen == AppScreen.CONFIGURE_ACCOUNTANT_ACCESS ||
        currentScreen == AppScreen.BULK_UPDATE_ITEMS ||
        currentScreen == AppScreen.EXPORT_ITEMS ||
        currentScreen == AppScreen.VERIFY_MY_DATA ||
        currentScreen == AppScreen.CLOSE_FINANCIAL_YEAR
    var expandedGroup by remember {
        mutableStateOf(
            when {
                isPartiesActive -> "parties"
                isInventoryActive -> "items"
                isGodownActive && showGodownManagement -> "godowns"
                isResourcesActive -> "resources"
                else -> null
            }
        )
    }

    ModalDrawerSheet(
        modifier = Modifier
            .width(316.dp)
            .fillMaxHeight(),
        drawerContainerColor = SlateBg,
        drawerTonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Profile Card Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, SlateBorder),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AmberSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = AmberSoftBg,
                                        border = BorderStroke(1.dp, AmberBorder),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.WorkspacePremium,
                                                contentDescription = null,
                                                tint = AmberIcon,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = activeCompany.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = AmberBadgeBg
                                        ) {
                                            Text(
                                                text = activeCompany.planBadge,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AmberText,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = activeCompany.email,
                                        fontSize = 12.sp,
                                        color = SlateMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("drawer_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close_menu),
                                    tint = SlateMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                            color = Color(0xFFF1F5F9)
                        )

                        val isCompanyMenuExpanded = expandedGroup == "company_switch"
                        val companyArrowRotation by animateFloatAsState(
                            targetValue = if (isCompanyMenuExpanded) 180f else 0f,
                            label = "changeCompanyArrow"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    expandedGroup = if (isCompanyMenuExpanded) null else "company_switch"
                                }
                                .padding(vertical = 4.dp)
                                .testTag("drawer_change_company_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_change_company),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Secondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(companyArrowRotation)
                            )
                        }

                        AnimatedVisibility(visible = isCompanyMenuExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                companies.forEachIndexed { index, firm ->
                                    val isCurrentFirm = firm.id == activeCompany.id && firm.name == activeCompany.name
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCurrentFirm) BlueSoftBg else Color(0xFFF8FAFC),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isCurrentFirm) BlueSoftBorder else SlateBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedGroup = null
                                                if (!isCurrentFirm) {
                                                    onSelectCompany(index)
                                                }
                                            }
                                            .testTag("drawer_firm_option_$index")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            ) {
                                                Text(
                                                    text = firm.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrentFirm) Primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (firm.gstin.isNotBlank()) {
                                                    Text(
                                                        text = firm.gstin,
                                                        fontSize = 10.sp,
                                                        color = SlateMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isCurrentFirm) ReceivableBg else Color.White,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isCurrentFirm) ReceivableBadgeBg else BlueSoftBorder
                                                )
                                            ) {
                                                Text(
                                                    text = if (isCurrentFirm) "Active" else "Switch",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrentFirm) ReceivableSubText else Secondary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

            // Scrollable Drawer Cards
            val drawerScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .mouseVerticalDragScroll(drawerScrollState)
                    .verticalColumnScrollbar(drawerScrollState)
                    .verticalScroll(drawerScrollState)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Card 1: Core Navigation
                DrawerSectionCard {
                    DrawerNavRow(
                        icon = Icons.Rounded.Dashboard,
                        label = "Business Dashboard",
                        selected = currentScreen == AppScreen.DASHBOARD,
                        testTag = "drawer_dashboard_item",
                        onClick = { onNavigate(AppScreen.DASHBOARD) }
                    )
                    if (showUsersModule) {
                        DrawerNavRow(
                            icon = Icons.Rounded.Group,
                            label = "Users",
                            selected = currentScreen == AppScreen.USERS,
                            testTag = "drawer_users_item",
                            onClick = { onNavigate(AppScreen.USERS) }
                        )
                    }
                    DrawerAccordion(
                        icon = Icons.Rounded.Groups,
                        iconTint = if (isPartiesActive) Secondary else SlateMuted,
                        title = "Parties",
                        accentBorder = BlueSoftBorder,
                        expanded = expandedGroup == "parties",
                        onToggle = { expandedGroup = if (expandedGroup == "parties") null else "parties" },
                        headerTestTag = "drawer_parties_item",
                        activeItemLabel = when (currentScreen) {
                            AppScreen.PARTY_ACTIVE_INACTIVE -> "Party Active / Inactive"
                            AppScreen.ALL_PARTIES, AppScreen.ADD_NEW_PARTY, AppScreen.PARTY_DETAILS -> "All Parties"
                            else -> null
                        },
                        items = listOf(
                            "All Parties" to { onNavigate(AppScreen.ALL_PARTIES) },
                            "Party Active / Inactive" to { onNavigate(AppScreen.PARTY_ACTIVE_INACTIVE) }
                        )
                    )
                    if (showLoyaltyModule) {
                        DrawerNavRow(
                            icon = Icons.Rounded.Loyalty,
                            label = "Loyalty Points",
                            selected = currentScreen == AppScreen.LOYALTY_POINTS ||
                                currentScreen == AppScreen.LOYALTY_ACCOUNT_DETAIL,
                            testTag = "drawer_loyalty_item",
                            onClick = { onNavigate(AppScreen.LOYALTY_POINTS) }
                        )
                    }
                    if (showItemModule) {
                        HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(horizontal = 8.dp))
                        DrawerAccordion(
                            icon = Icons.Rounded.Inventory2,
                            iconTint = if (isInventoryActive) Secondary else SlateMuted,
                            title = "Items",
                            accentBorder = BlueSoftBorder,
                            expanded = expandedGroup == "items",
                            onToggle = { expandedGroup = if (expandedGroup == "items") null else "items" },
                            headerTestTag = "drawer_items_item",
                            activeItemLabel = when {
                                currentScreen == AppScreen.ITEM_MASTER ||
                                    currentScreen == AppScreen.ITEM_DETAILS ||
                                    currentScreen == AppScreen.ADJUST_STOCK_LEDGER -> "Item & Stock"
                                currentScreen == AppScreen.ITEM_STATUS -> "Item Status"
                                currentScreen == AppScreen.STOCK_ADJUSTMENT_HISTORY -> "Stock Adjustment History"
                                currentScreen == AppScreen.SERIAL_IMEI_REGISTER -> "Serial/IMEI Register"
                                currentScreen == AppScreen.STOCK_ITEMS -> selectedStockSection.title
                                else -> null
                            },
                            items = listOf(
                                "Item & Stock" to { onOpenItemMaster() },
                                "Item Status" to { onOpenStockSection(StockSection.ITEM_STATUS) },
                                "Stock Adjustment History" to { onOpenStockSection(StockSection.STOCK_ADJUSTMENT) },
                                "Serial/IMEI Register" to { onOpenStockSection(StockSection.SERIAL_IMEI) }
                            )
                        )
                    }
                }

                // Card: Godown Management Accordion (strictly hidden when OFF in Settings)
                if (showGodownManagement) {
                    DrawerSectionCard {
                        DrawerAccordion(
                            icon = Icons.Rounded.Warehouse,
                            iconTint = Secondary,
                            title = "Godown Management",
                            accentBorder = BlueSoftBorder,
                            expanded = expandedGroup == "godowns",
                            onToggle = { expandedGroup = if (expandedGroup == "godowns") null else "godowns" },
                            headerTestTag = "drawer_godown_item",
                            activeItemLabel = when (currentScreen) {
                                AppScreen.GODOWN_MANAGE_STORE -> "Manage Store & Godowns"
                                AppScreen.GODOWN_SMART_LOCATOR -> "Smart Stock Locator"
                                AppScreen.GODOWN_STOCK_TRANSFER -> "Stock Transfer"
                                else -> null
                            },
                            items = buildList {
                                add("Manage Store & Godowns" to { onNavigate(AppScreen.GODOWN_MANAGE_STORE) })
                                add("Smart Stock Locator" to { onNavigate(AppScreen.GODOWN_SMART_LOCATOR) })
                                if (showGodownTransfer) {
                                    add("Stock Transfer" to { onNavigate(AppScreen.GODOWN_STOCK_TRANSFER) })
                                }
                            }
                        )
                    }
                }

                // Card 2: Sale & Purchase Accordions
                DrawerSectionCard {
                    DrawerAccordion(
                        icon = Icons.Rounded.ReceiptLong,
                        iconTint = Primary,
                        title = "Sale",
                        accentBorder = BlueSoftBorder,
                        expanded = expandedGroup == "sale",
                        onToggle = { expandedGroup = if (expandedGroup == "sale") null else "sale" },
                        activeItemLabel = when (currentScreen) {
                            AppScreen.SALE_LIST, AppScreen.SALE_INVOICE_DETAIL, AppScreen.CREATE_SALE, AppScreen.NEW_SALE_VOUCHER -> when (activeSalesDocMode) {
                                SalesDocMode.SALE -> "Sale Invoice"
                                SalesDocMode.ESTIMATE -> "Estimates"
                                SalesDocMode.PROFORMA -> "Proforma Invoice"
                                SalesDocMode.SALE_ORDER -> "Sale Order"
                                SalesDocMode.DELIVERY_CHALLAN -> "Delivery Challan"
                                SalesDocMode.CREDIT_NOTE -> "Sale Return / Credit Note"
                                SalesDocMode.PURCHASE, SalesDocMode.PURCHASE_ORDER, SalesDocMode.DEBIT_NOTE -> null
                            }
                            AppScreen.ESTIMATE_LIST, AppScreen.ESTIMATE_DETAIL, AppScreen.NEW_ESTIMATE_VOUCHER, AppScreen.EDIT_ESTIMATE -> "Estimates"
                            AppScreen.E_WAY_BILL -> "E-Way Bill"
                            AppScreen.PAY_IN, AppScreen.RECORD_PAYMENT_IN -> "Payment In"
                            else -> null
                        },
                        items = buildList {
                            add("Sale Invoice" to { onOpenSalesDoc(SalesDocMode.SALE) })
                            if (showEstimates) add("Estimates" to { onOpenSalesDoc(SalesDocMode.ESTIMATE) })
                            if (showProforma) add("Proforma Invoice" to { onOpenSalesDoc(SalesDocMode.PROFORMA) })
                            if (showSaleOrder) add("Sale Order" to { onOpenSalesDoc(SalesDocMode.SALE_ORDER) })
                            if (showDeliveryChallan) add("Delivery Challan" to { onOpenSalesDoc(SalesDocMode.DELIVERY_CHALLAN) })
                            add("E-Way Bill" to { onNavigate(AppScreen.E_WAY_BILL) })
                            add("Sale Return / Credit Note" to { onOpenSalesDoc(SalesDocMode.CREDIT_NOTE) })
                            add("Payment In" to { onNavigate(AppScreen.PAY_IN) })
                        }
                    )
                    HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(horizontal = 8.dp))
                    DrawerAccordion(
                        icon = Icons.Rounded.ShoppingCart,
                        iconTint = TertiaryContainer,
                        title = "Purchase",
                        accentBorder = TealTileBg,
                        expanded = expandedGroup == "purchase",
                        onToggle = { expandedGroup = if (expandedGroup == "purchase") null else "purchase" },
                        activeItemLabel = when {
                            currentScreen == AppScreen.PURCHASE_LIST ||
                                currentScreen == AppScreen.NEW_PURCHASE_VOUCHER ||
                                ((currentScreen == AppScreen.SALE_INVOICE_DETAIL || currentScreen == AppScreen.CREATE_SALE) &&
                                    activeSalesDocMode.isPurchase) -> when (activeSalesDocMode) {
                                SalesDocMode.PURCHASE_ORDER -> "Purchase Orders"
                                SalesDocMode.DEBIT_NOTE -> "Purchase Return / Debit Note"
                                else -> "Purchase Bills"
                            }
                            currentScreen == AppScreen.PAY_OUT || currentScreen == AppScreen.RECORD_PAYMENT_OUT -> "Payment Out"
                            else -> null
                        },
                        items = buildList {
                            if (showPurchaseOrder) add("Purchase Orders" to { onOpenSalesDoc(SalesDocMode.PURCHASE_ORDER) })
                            add("Purchase Bills" to { onOpenSalesDoc(SalesDocMode.PURCHASE) })
                            add("Purchase Return / Debit Note" to { onOpenSalesDoc(SalesDocMode.DEBIT_NOTE) })
                            add("Payment Out" to { onNavigate(AppScreen.PAY_OUT) })
                        }
                    )
                }

                // Card 3: Resources Accordion
                DrawerSectionCard {
                    DrawerAccordion(
                        icon = Icons.Rounded.FolderOpen,
                        iconTint = AmberIcon,
                        title = "Resources",
                        accentBorder = AmberBorder,
                        expanded = expandedGroup == "resources",
                        onToggle = { expandedGroup = if (expandedGroup == "resources") null else "resources" },
                        activeItemLabel = when (currentScreen) {
                            AppScreen.IMPORT_ITEMS -> "Import Item"
                            AppScreen.IMPORT_PARTIES -> "Import Parties"
                            AppScreen.BARCODE_GENERATOR -> "Barcode Generator"
                            AppScreen.ACCOUNTANT_ACCESS, AppScreen.CONFIGURE_ACCOUNTANT_ACCESS -> "Accountant Access Management"
                            AppScreen.BULK_UPDATE_ITEMS -> "Update Items In Bulk"
                            AppScreen.EXPORT_ITEMS -> "Export Items"
                            AppScreen.VERIFY_MY_DATA -> "Verify My Data"
                            AppScreen.CLOSE_FINANCIAL_YEAR -> "Close Financial Year"
                            else -> null
                        },
                        items = listOf(
                            "Import Item" to { onNavigate(AppScreen.IMPORT_ITEMS) },
                            "Import Parties" to { onNavigate(AppScreen.IMPORT_PARTIES) },
                            "Barcode Generator" to { onNavigate(AppScreen.BARCODE_GENERATOR) },
                            "Accountant Access Management" to { onNavigate(AppScreen.ACCOUNTANT_ACCESS) },
                            "Update Items In Bulk" to { onNavigate(AppScreen.BULK_UPDATE_ITEMS) },
                            "Export Items" to { onNavigate(AppScreen.EXPORT_ITEMS) },
                            "Verify My Data" to { onNavigate(AppScreen.VERIFY_MY_DATA) },
                            "Accounting & Banking" to { onNavigate(AppScreen.ACCOUNTING_VOUCHERS) },
                            "Close Financial Year" to { onNavigate(AppScreen.CLOSE_FINANCIAL_YEAR) }
                        )
                    )
                }

                // Card: Report P&L
                DrawerSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onNavigate(AppScreen.REPORTS_HUB) }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("drawer_pnl_item"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueryStats,
                                contentDescription = null,
                                tint = Secondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Report P&L",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder)
                            ) {
                                Text(
                                    text = "Profit & Loss",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Secondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SlateLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Card 4: Sync, Settings, Plans & Desktop Software
                DrawerSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onActionFeedback("Synced device ${activeCompany.phone}") }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Sync & Share",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF334155)
                            )
                            Surface(
                                shape = CircleShape,
                                color = ReceivableBg,
                                border = BorderStroke(1.dp, ReceivableBadgeBg)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ReceivableDot)
                                    )
                                    Text(
                                        text = activeCompany.phone,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ReceivableSubText
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SlateLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    HorizontalDivider(color = Color(0xFFF8FAFC))

                    DrawerNavRow(
                        icon = Icons.Rounded.Settings,
                        label = "Settings",
                        selected = currentScreen == AppScreen.SETTINGS_HOME || currentScreen == AppScreen.SETTINGS_DETAIL,
                        testTag = "drawer_settings_item",
                        onClick = { onNavigate(AppScreen.SETTINGS_HOME) }
                    )

                    HorizontalDivider(color = Color(0xFFF8FAFC))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onActionFeedback("BuildX PRO active until 15-Sept-2027") }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Loyalty,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Plans & Pricing",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155)
                                )
                                Text(
                                    text = "Expires on 15-Sept-2027",
                                    fontSize = 10.sp,
                                    color = AmberText
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SlateLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Get Desktop Software Tile
                    Box(modifier = Modifier.padding(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BlueSoftBg,
                            border = BorderStroke(1.dp, BlueSoftBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onActionFeedback("Desktop Sync ready for BuildX PC") }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Secondary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DesktopWindows,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Get Desktop Software",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryContainer
                                    )
                                    Text(
                                        text = "Sync PC with Mobile",
                                        fontSize = 10.sp,
                                        color = SlateMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Calm Drawer Footer
            Surface(
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = SlateBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.drawer_version),
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                        Text(
                            text = stringResource(R.string.drawer_privacy),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Secondary,
                            modifier = Modifier.clickable { onActionFeedback("BuildX GST Privacy & Local Data Protection") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(4.dp)) {
            content()
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (selected) BlueSoftBg else Color.Transparent
    val textColor = if (selected) PrimaryContainer else MaterialTheme.colorScheme.onSurface
    val iconColor = if (selected) PrimaryContainer else SlateMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = if (selected) Secondary else SlateLight,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun DrawerAccordion(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    accentBorder: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    items: List<Pair<String, () -> Unit>>,
    headerTestTag: String? = null,
    activeItemLabel: String? = null
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "accordion_chevron"
    )
    Column {
        val headerModifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .let { base -> if (headerTestTag != null) base.testTag(headerTestTag) else base }

        Row(
            modifier = headerModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = SlateMuted,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(rotation)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height((items.size * 34).dp)
                        .background(accentBorder)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items.forEach { (label, action) ->
                        val isSubActive = activeItemLabel == label
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSubActive) BlueSoftBg else Color.Transparent)
                                .clickable(onClick = action)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSubActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSubActive) Secondary else Color(0xFF334155)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (isSubActive) Secondary else SlateLight,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
