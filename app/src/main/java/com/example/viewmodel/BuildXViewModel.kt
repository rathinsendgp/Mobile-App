package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BankAccountEntity
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.ContraVoucherEntity
import com.example.data.EWayBillMeta
import com.example.data.ExpenseEntity
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.GodownAllocationSuggestionResult
import com.example.data.GodownEntity
import com.example.data.GodownReportFilterState
import com.example.data.GodownReportOutput
import com.example.data.GodownRepository
import com.example.data.GodownUserEntity
import com.example.data.IncomeEntity
import com.example.data.JournalLineEntity
import com.example.data.JournalVoucherEntity
import com.example.data.LoyaltyCustomerAccount
import com.example.data.LoyaltyTransaction
import com.example.data.ManualJournalEntity
import com.example.data.OfflineOutboxEntity
import com.example.data.OpeningStockImportResult
import com.example.data.OpeningStockImportRow
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.PartyType
import com.example.data.ProductGodownStockEntity
import com.example.data.ReconciliationLineInput
import com.example.data.SalesDocMode
import com.example.data.SmartStockLocatorResult
import com.example.data.StockAdjustmentRecordEntity
import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.StockReconciliationEntity
import com.example.data.StockReservationEntity
import com.example.data.StockTransferEntity
import com.example.data.StockTransferItemEntity
import com.example.data.SyncConflictEntity
import com.example.data.TransferReceiveLineRequest
import com.example.data.VoucherAllocationEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.data.LoyaltyTransactionEntity
import com.example.domain.AndroidRbacGuard
import com.example.domain.DateAndSeriesUtils
import com.example.domain.PartyOutstandingEngine
import com.example.domain.WindowsInvoiceMathEngine
import com.example.domain.WindowsLoyaltyEngine
import com.example.sync.LanSyncManager
import com.example.sync.LanSyncUiState
import com.example.ui.screens.settings.SettingsCategoryId
import com.example.util.BarcodeLabelUtils
import com.example.util.DecimalPlacesUtils
import com.example.util.ImportItemRow
import com.example.util.ImportPartyRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

enum class AppScreen {
    DASHBOARD,
    ALL_PARTIES,
    PARTY_ACTIVE_INACTIVE,
    ADD_NEW_PARTY,
    PARTY_DETAILS,
    CREATE_SALE,
    NEW_SALE_VOUCHER,
    NEW_PURCHASE_VOUCHER,
    SALE_LIST,
    SALE_INVOICE_DETAIL,
    ESTIMATE_LIST,
    ESTIMATE_DETAIL,
    NEW_ESTIMATE_VOUCHER,
    EDIT_ESTIMATE,
    E_WAY_BILL,
    PURCHASE_LIST,
    STOCK_ITEMS,
    ITEM_MASTER,
    ITEM_STATUS,
    STOCK_ADJUSTMENT_HISTORY,
    SERIAL_IMEI_REGISTER,
    ITEM_DETAILS,
    ADD_ITEM_SERVICE,
    ADJUST_STOCK_LEDGER,
    PAY_IN,
    RECORD_PAYMENT_IN,
    PAY_OUT,
    RECORD_PAYMENT_OUT,
    EXPENSES,
    ACCOUNTING_VOUCHERS,
    LOYALTY_POINTS,
    LOYALTY_ACCOUNT_DETAIL,
    REPORT_PNL,
    BUSINESS_PROFILE,
    USERS,
    ADD_STAFF_USER,
    IMPORT_ITEMS,
    IMPORT_PARTIES,
    BARCODE_GENERATOR,
    ACCOUNTANT_ACCESS,
    CONFIGURE_ACCOUNTANT_ACCESS,
    BULK_UPDATE_ITEMS,
    EXPORT_ITEMS,
    VERIFY_MY_DATA,
    CLOSE_FINANCIAL_YEAR,
    REPORTS_HUB,
    TRANSACTION_REPORT,
    SETTINGS_HOME,
    SETTINGS_DETAIL,
    GODOWN_MANAGE_STORE,
    GODOWN_SMART_LOCATOR,
    GODOWN_STOCK_TRANSFER,
    GODOWN_REPORTS
}

enum class BulkItemUpdateField(val indexLabel: String, val displayLabel: String) {
    CATEGORY("1. Item Category / Company", "Item Category / Company"),
    UNIT("2. Unit", "Unit"),
    GST_RATE("3. GST Rate (%)", "GST Rate (%)"),
    STATUS("4. Item Status (ACTIVE / INACTIVE)", "Item Status"),
    LOW_STOCK_ALERT("5. Low Stock Alert", "Low Stock Alert"),
    ITEM_DELETE("6. Item Delete", "Item Delete"),
    DISCOUNT("7. Discount on Sale Price (%)", "Discount on Sale Price (%)")
}

enum class PartyFilter(val key: String) {
    ALL("all"),
    RECEIVABLE(PartyType.RECEIVABLE),
    PAYABLE(PartyType.PAYABLE),
    SETTLED(PartyType.SETTLED)
}

enum class StockSection(val title: String, val shortLabel: String) {
    ITEM_AND_STOCK("Item & Stock", "Item & Stock"),
    ITEM_STATUS("Item Status", "Item Status"),
    STOCK_ADJUSTMENT("Stock Adjustment History", "Adjustments"),
    SERIAL_IMEI("Serial/IMEI Register", "Serial/IMEI")
}

@Immutable
data class StockAdjustmentRecord(
    val id: Long,
    val itemId: Long = 0L,
    val itemName: String,
    val hsnCode: String,
    val unit: String,
    val deltaQty: Int,
    val resultingQty: Int,
    val reason: String,
    val dateLabel: String,
    val valuationRate: Double = 150.0,
    val batchNumber: String = "BATCH-202610 • 10/27",
    val remarks: String = "",
    val sku: String = "SKU-MI-003",
    val timeLabel: String = "04:30 PM",
    val voucherNumber: String = "#ADJ-2026-001",
    val adjustedBy: String = "Admin (Store Manager)"
)

@Immutable
data class SerialImeiRecord(
    val id: Long,
    val itemName: String,
    val serialNumber: String,
    val batchOrModel: String,
    val status: String,
    val partyOrLocation: String,
    val dateLabel: String,
    val identifierType: String = "IMEI",
    val variantSku: String = "Standard • SKU: BX-SN-001",
    val purchaseBill: String = "Bill #PUR-26-084",
    val purchaseMeta: String = "12 Oct 2026 • Authorized Dist.",
    val saleInvoice: String = "",
    val saleMeta: String = "Available to allocate",
    val warrantyTitle: String = "Warranty expires",
    val warrantyExpiry: String = "11 Oct 2027",
    val warrantyBadge: String = "356 days left",
    val hasActiveWarranty: Boolean = true
)

@Immutable
data class BankAccountProfile(
    val id: Long,
    val accountHolderName: String,
    val bankName: String = "",
    val accountType: String = "Current Account",
    val accountNumber: String,
    val ifscCode: String,
    val branchName: String,
    val openingBalance: Double = 0.0,
    val asOfDate: String = "11/28/2026",
    val upiId: String = "",
    val printUpiQrOnInvoices: Boolean = true,
    val isPrimary: Boolean = false
)

@Immutable
data class CompanyProfile(
    val id: Int = 0,
    val name: String,
    val email: String,
    val planBadge: String = "PRO",
    val phone: String,
    val gstin: String = "",
    val pan: String = "",
    val businessType: String = "Distributor",
    val businessCategory: String = "General Store",
    val fullAddress: String = "",
    val city: String = "",
    val pincode: String = "",
    val state: String = "West Bengal (19)",
    val logoUri: String? = null,
    val signatureUri: String? = null,
    val bankAccounts: List<BankAccountProfile> = emptyList()
)

@Immutable
data class StaffMember(
    val id: Long,
    val name: String,
    val emailOrOrg: String,
    val empCode: String,
    val role: String,
    val phone: String,
    val accessScope: String,
    val branch: String,
    val authSummary: String,
    val statusBadge: String,
    val isSuspended: Boolean = false,
    val isVerified: Boolean = false,
    val isExternalAuditor: Boolean = false,
    val revocationReason: String = "",
    val revokedOn: String = "",
    val terminalRestriction: String = "Designated POS Terminal Only (Kolkata #01)",
    val authorizedBranches: List<String> = emptyList(),
    val grantedPermissionIds: List<String> = emptyList(),
    val rolePresetKey: String = ""
)

@Immutable
data class AccountantAccessRecord(
    val id: Long,
    val name: String,
    val firmName: String,
    val email: String,
    val phone: String,
    val icaiMembershipNo: String,
    val assignedFirms: List<String>,
    val permissions: Set<String>,
    val auditNotes: String,
    val activationToken: String,
    val isSuspended: Boolean = false,
    val createdAtLabel: String
)

@Immutable
data class ClosedFinancialYearRecord(
    val id: Long,
    val fyCode: String,
    val periodLabel: String,
    val companyName: String,
    val closedAtLabel: String,
    val closingStockValuation: Double,
    val receivableCarryForward: Double,
    val payableCarryForward: Double,
    val vouchersLocked: Int,
    val sha256Digest: String,
    val checksPassed: Int
)

@Immutable
data class BuildXUiState(
    val currentScreen: AppScreen = AppScreen.DASHBOARD,
    val activeSalesDocMode: SalesDocMode = SalesDocMode.SALE,
    val returnScreenFromCreateSale: AppScreen = AppScreen.PARTY_DETAILS,
    val activeCompany: CompanyProfile = defaultCompanyProfiles().first(),
    val companies: List<CompanyProfile> = defaultCompanyProfiles(),
    val parties: List<PartyEntity> = emptyList(),
    val partyGroups: List<PartyGroupEntity> = emptyList(),
    val vouchers: List<VoucherEntity> = emptyList(),
    val stockItems: List<StockItemEntity> = emptyList(),
    val partySearchQuery: String = "",
    val partyFilter: PartyFilter = PartyFilter.ALL,
    val selectedPartyGroup: String = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
    val selectedPartyDetailId: Long? = null,
    val editingSaleVoucherId: Long? = null,
    val showQuickCreate: Boolean = false,
    val showAddPartySheet: Boolean = false,
    val showEditPartySheet: Boolean = false,
    val activeVoucherCreateType: String? = null,
    val showAddStockSheet: Boolean = false,
    val dashboardSearchActive: Boolean = false,
    val dashboardSearchQuery: String = "",
    val snackbarMessage: String? = null,
    // Pre-computed derived fields (computed once off the UI thread)
    val availablePartyGroups: List<String> = listOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL),
    val receivablePartiesCount: Int = 0,
    val payablePartiesCount: Int = 0,
    val settledPartiesCount: Int = 0,
    val unpaidSupplierBillsCount: Int = 0,
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val filteredParties: List<PartyEntity> = emptyList(),
    val selectedPartyForDetail: PartyEntity? = null,
    val editingParty: PartyEntity? = null,
    val editingSaleVoucher: VoucherEntity? = null,
    val selectedSaleInvoiceDetailId: Long? = null,
    val selectedSaleInvoiceForDetail: VoucherEntity? = null,
    val editingPaymentVoucher: VoucherEntity? = null,
    val selectedStockSection: StockSection = StockSection.ITEM_AND_STOCK,
    val selectedStockItemId: Long? = null,
    val selectedStockItem: StockItemEntity? = null,
    val editingStockItem: StockItemEntity? = null,
    val addItemStartAsService: Boolean = false,
    val stockAdjustments: List<StockAdjustmentRecord> = emptyList(),
    val serialImeiRecords: List<SerialImeiRecord> = emptyList(),
    val inactiveItemIds: Set<Long> = emptySet(),
    val loyaltyEngineEnabled: Boolean = true,
    val loyaltyAccrualPercent: Double = 1.0,
    val loyaltyPointValueInr: Double = 10.0,
    val loyaltyAccounts: List<LoyaltyCustomerAccount> = emptyList(),
    val selectedLoyaltyPartyId: Long? = null,
    val selectedLoyaltyAccount: LoyaltyCustomerAccount? = null,
    val staffMembers: List<StaffMember> = defaultStaffMembers(),
    val editingStaffMember: StaffMember? = null,
    val inactivePartyDates: Map<Long, String> = emptyMap(),
    val itemBarcodes: Map<Long, String> = emptyMap(),
    val accountants: List<AccountantAccessRecord> = emptyList(),
    val editingAccountant: AccountantAccessRecord? = null,
    val itemCategories: Map<Long, String> = emptyMap(),
    val itemLowStockAlerts: Map<Long, Int> = emptyMap(),
    val itemDiscounts: Map<Long, Double> = emptyMap(),
    val closedFinancialYears: List<ClosedFinancialYearRecord> = emptyList(),
    val activeTransactionReportId: String = "sales_report",
    val activeGodownReportId: String = "godown_stock_summary",
    val activeSettingsCategoryId: String = "general_taxes",
    val isAddingNewCompany: Boolean = false,
    // Room v5 unified ledger, line-item, stock-movement, settings & RBAC state
    val voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val journalVouchers: List<JournalVoucherEntity> = emptyList(),
    val journalLines: List<JournalLineEntity> = emptyList(),
    val contraVouchers: List<ContraVoucherEntity> = emptyList(),
    val manualJournals: List<ManualJournalEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val incomes: List<IncomeEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val activeFirmSettings: FirmSettingsEntity = FirmSettingsEntity(firmKey = "local_0"),
    val activeFirmRole: String = "ADMIN",
    val activeFirmPermissionsJson: String = "",
    val activeHostFirmId: String = "",
    val godownManagementEnabled: Boolean = false,
    val godownTransferEnabled: Boolean = false,
    val godownDefaultAllocationEnabled: Boolean = true,
    val defaultPurchaseGodownId: String = "",
    val defaultSalesGodownId: String = "",
    val godownAllocationMode: String = "SMART",
    val godowns: List<GodownEntity> = emptyList(),
    val godownUsers: List<GodownUserEntity> = emptyList(),
    val godownStock: List<ProductGodownStockEntity> = emptyList(),
    val stockTransfers: List<StockTransferEntity> = emptyList(),
    val stockTransferItems: List<StockTransferItemEntity> = emptyList(),
    val stockReservations: List<StockReservationEntity> = emptyList(),
    val godownAdjustments: List<StockAdjustmentRecordEntity> = emptyList(),
    val stockReconciliations: List<StockReconciliationEntity> = emptyList()
)

internal data class LocalUiControls(
    val currentScreen: AppScreen = AppScreen.DASHBOARD,
    val activeSalesDocMode: SalesDocMode = SalesDocMode.SALE,
    val selectedStockSection: StockSection = StockSection.ITEM_AND_STOCK,
    val selectedStockItemId: Long? = null,
    val editingStockItemId: Long? = null,
    val addItemStartAsService: Boolean = false,
    val returnScreenFromAddItem: AppScreen = AppScreen.ITEM_MASTER,
    val returnScreenFromItemDetails: AppScreen = AppScreen.DASHBOARD,
    val returnScreenFromAdjustStock: AppScreen = AppScreen.ITEM_DETAILS,
    val returnScreenFromCreateSale: AppScreen = AppScreen.PARTY_DETAILS,
    val returnScreenFromInvoiceDetail: AppScreen = AppScreen.SALE_LIST,
    val returnScreenFromAddParty: AppScreen = AppScreen.ALL_PARTIES,
    val returnScreenFromPartyDetails: AppScreen = AppScreen.ALL_PARTIES,
    val returnScreenFromPaymentIn: AppScreen = AppScreen.PARTY_DETAILS,
    val companyIndex: Int = 0,
    val partySearchQuery: String = "",
    val partyFilter: PartyFilter = PartyFilter.ALL,
    val selectedPartyGroup: String = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
    val selectedPartyDetailId: Long? = null,
    val editingPartyId: Long? = null,
    val editingSaleVoucherId: Long? = null,
    val selectedSaleInvoiceDetailId: Long? = null,
    val editingPaymentVoucherId: Long? = null,
    val showQuickCreate: Boolean = false,
    val showAddPartySheet: Boolean = false,
    val showEditPartySheet: Boolean = false,
    val activeVoucherCreateType: String? = null,
    val showAddStockSheet: Boolean = false,
    val dashboardSearchActive: Boolean = false,
    val dashboardSearchQuery: String = "",
    val snackbarMessage: String? = null,
    val stockAdjustments: List<StockAdjustmentRecord> = defaultStockAdjustments(),
    val serialImeiRecords: List<SerialImeiRecord> = defaultSerialImeiRecords(),
    val inactiveItemIds: Set<Long> = emptySet(),
    val loyaltyEngineEnabled: Boolean = true,
    val loyaltyAccrualPercent: Double = 1.0,
    val loyaltyPointValueInr: Double = 10.0,
    val selectedLoyaltyPartyId: Long? = null,
    val loyaltyOverrides: Map<Long, LoyaltyAccountOverride> = emptyMap(),
    val companies: List<CompanyProfile> = defaultCompanyProfiles(),
    val staffMembers: List<StaffMember> = defaultStaffMembers(),
    val editingStaffId: Long? = null,
    val inactivePartyDates: Map<Long, String> = emptyMap(),
    val itemBarcodes: Map<Long, String> = emptyMap(),
    val accountants: List<AccountantAccessRecord> = emptyList(),
    val editingAccountantId: Long? = null,
    val itemCategories: Map<Long, String> = emptyMap(),
    val itemLowStockAlerts: Map<Long, Int> = emptyMap(),
    val itemDiscounts: Map<Long, Double> = emptyMap(),
    val closedFinancialYears: List<ClosedFinancialYearRecord> = emptyList(),
    val activeTransactionReportId: String = "sales_report",
    val activeGodownReportId: String = "godown_stock_summary",
    val activeSettingsCategoryId: String = "general_taxes",
    val returnScreenFromSettingsDetail: AppScreen = AppScreen.SETTINGS_HOME,
    val isAddingNewCompany: Boolean = false,
    val returnScreenFromBusinessProfile: AppScreen = AppScreen.DASHBOARD,
    val returnScreenFromAccountantAccess: AppScreen = AppScreen.DASHBOARD
)

data class PendingWhatsAppShareEvent(
    val eventId: Long = System.nanoTime(),
    val voucher: VoucherEntity,
    val lineItems: List<VoucherLineItemEntity>,
    val party: PartyEntity?,
    val docTitle: String
)

internal data class LoyaltyAccountOverride(
    val isActive: Boolean = true,
    val autoApplyCheckout: Boolean = true,
    val extraEarned: Int = 0,
    val extraRedeemed: Int = 0,
    val extraTransactions: List<LoyaltyTransaction> = emptyList()
)

private data class RepoDataSnapshot(
    val parties: List<PartyEntity> = emptyList(),
    val vouchers: List<VoucherEntity> = emptyList(),
    val stockItems: List<StockItemEntity> = emptyList(),
    val voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val journalVouchers: List<JournalVoucherEntity> = emptyList(),
    val journalLines: List<JournalLineEntity> = emptyList(),
    val contraVouchers: List<ContraVoucherEntity> = emptyList(),
    val manualJournals: List<ManualJournalEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val incomes: List<IncomeEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val activeFirmSettings: FirmSettingsEntity = FirmSettingsEntity(firmKey = "local_0"),
    val activeFirmCache: FirmCacheEntity? = null,
    val partyGroups: List<PartyGroupEntity> = emptyList(),
    val partyById: Map<Long, PartyEntity> = emptyMap(),
    val voucherById: Map<Long, VoucherEntity> = emptyMap(),
    val stockItemById: Map<Long, StockItemEntity> = emptyMap(),
    val defaultStockItem: StockItemEntity? = null,
    val availablePartyGroups: List<String> = listOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL),
    val receivablePartiesCount: Int = 0,
    val payablePartiesCount: Int = 0,
    val settledPartiesCount: Int = 0,
    val unpaidSupplierBillsCount: Int = 0,
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val customerParties: List<PartyEntity> = emptyList(),
    val latestSaleByPartyId: Map<Long, VoucherEntity> = emptyMap(),
    val latestSaleByPartyNameLower: Map<String, VoucherEntity> = emptyMap(),
    val loyaltyTransactionsByPartyId: Map<Long, List<LoyaltyTransactionEntity>> = emptyMap(),
    val baseLoyaltyAccounts: List<LoyaltyCustomerAccount> = emptyList(),
    val godownBundle: GodownDataBundle = GodownDataBundle()
)

private data class GodownDataBundle(
    val godowns: List<GodownEntity> = emptyList(),
    val godownUsers: List<GodownUserEntity> = emptyList(),
    val godownStock: List<ProductGodownStockEntity> = emptyList(),
    val stockTransfers: List<StockTransferEntity> = emptyList(),
    val stockTransferItems: List<StockTransferItemEntity> = emptyList(),
    val stockReservations: List<StockReservationEntity> = emptyList(),
    val godownAdjustments: List<StockAdjustmentRecordEntity> = emptyList(),
    val stockReconciliations: List<StockReconciliationEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class BuildXViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BuildXDatabase.getInstance(application)
    val lanSyncManager = LanSyncManager.getInstance(application, database)
    val lanSyncState: StateFlow<LanSyncUiState> = lanSyncManager.uiState

    private val repository = BuildXRepository(
        dao = database.buildXDao(),
        syncManager = lanSyncManager,
        database = database
    )

    private val godownRepository: GodownRepository by lazy {
        repository.godown ?: GodownRepository(database.buildXDao(), database.godownDao(), database)
    }

    val syncedEwayBills: StateFlow<List<com.example.data.EWayBillEntity>> =
        repository.ewayBills.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val activeFirmKeyFlow = MutableStateFlow("local_0")
    private val activeFirmCacheFlow = MutableStateFlow<FirmCacheEntity?>(null)

    private fun refreshActiveFirmKey() {
        val hostFirmId = lanSyncManager.tokenStore.getActiveFirmId()
        activeFirmKeyFlow.value = if (!hostFirmId.isNullOrBlank() && lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
            hostFirmId
        } else {
            "local_${repository.currentCompanyId()}"
        }
        val activeComp = controls.value.companies.getOrNull(controls.value.companyIndex)
            ?: controls.value.companies.firstOrNull()
        if (activeComp != null) {
            repository.setLocalCompanyTaxIdentity(activeComp.gstin, activeComp.state)
        }
    }

    private val profilePrefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        application.getSharedPreferences("buildx_business_profiles", android.content.Context.MODE_PRIVATE)
    }

    private fun getScopedProfilePrefString(baseKey: String, firmKey: String = activeFirmKeyFlow.value): String? {
        val clean = firmKey.trim().ifEmpty { "local_0" }
        val scopedKey = "${baseKey}_$clean"
        if (profilePrefs.contains(scopedKey)) {
            return profilePrefs.getString(scopedKey, null)
        }
        return if (clean == "local_0") {
            profilePrefs.getString(baseKey, null)
        } else {
            null
        }
    }

    private fun putScopedProfilePrefString(baseKey: String, value: String, firmKey: String = activeFirmKeyFlow.value) {
        val clean = firmKey.trim().ifEmpty { "local_0" }
        val editor = profilePrefs.edit().putString("${baseKey}_$clean", value)
        if (clean == "local_0") {
            editor.putString(baseKey, value)
        }
        editor.apply()
    }

    private fun purgeScopedProfilePrefs(firmKey: String) {
        val clean = firmKey.trim()
        if (clean.isEmpty() || clean == "local_0") return
        val suffix = "_$clean"
        val editor = profilePrefs.edit()
        profilePrefs.all.keys
            .filter { it.endsWith(suffix) }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    @Volatile
    private var maxSeenRoomCompanyId: Int = 0

    private fun allocateNextLocalCompanyId(currentCompanies: List<CompanyProfile>): Int {
        val persistedSeq = profilePrefs.getInt("next_company_id_seq", 0)
        val currentMax = currentCompanies.maxOfOrNull { it.id } ?: 0
        val nextId = maxOf(persistedSeq, currentMax, maxSeenRoomCompanyId) + 1
        maxSeenRoomCompanyId = maxOf(maxSeenRoomCompanyId, nextId)
        profilePrefs.edit().putInt("next_company_id_seq", nextId).apply()
        return nextId
    }

    private fun reloadFirmScopedControls(firmKey: String = activeFirmKeyFlow.value) {
        val loadedStaff = loadPersistedStaffMembers(firmKey)
        val loadedInactiveParties = loadPersistedInactivePartyDates(firmKey)
        val loadedBarcodes = loadPersistedItemBarcodes(firmKey)
        val loadedAccountants = loadPersistedAccountants(firmKey)
        val loadedCategories = loadPersistedItemCategories(firmKey)
        val loadedLowStock = loadPersistedItemLowStockAlerts(firmKey)
        val loadedDiscounts = loadPersistedItemDiscounts(firmKey)
        val loadedStockAdjustments = loadPersistedStockAdjustments(firmKey)
        val loadedSerialImei = loadPersistedSerialImeiRecords(firmKey)
        val loadedInactiveItems = loadPersistedInactiveItemIds(firmKey)
        val loadedLoyalty = loadPersistedLoyaltyState(firmKey)
        val loadedClosedFy = loadPersistedClosedFinancialYears(firmKey)
        controls.update {
            it.copy(
                staffMembers = loadedStaff,
                inactivePartyDates = loadedInactiveParties,
                itemBarcodes = loadedBarcodes,
                accountants = loadedAccountants,
                itemCategories = loadedCategories,
                itemLowStockAlerts = loadedLowStock,
                itemDiscounts = loadedDiscounts,
                closedFinancialYears = loadedClosedFy,
                stockAdjustments = loadedStockAdjustments,
                serialImeiRecords = loadedSerialImei,
                inactiveItemIds = loadedInactiveItems,
                loyaltyEngineEnabled = loadedLoyalty.enabled,
                loyaltyAccrualPercent = loadedLoyalty.accrualPercent,
                loyaltyPointValueInr = loadedLoyalty.pointValueInr,
                loyaltyOverrides = loadedLoyalty.overrides
            )
        }
    }

    private val controls = MutableStateFlow(LocalUiControls())

    internal fun snapshotControlsForTest(): LocalUiControls = controls.value

    /** Separate lightweight flow so showing/clearing snackbars never recomposes screens or invalidates report caches. */
    val snackbarMessage: StateFlow<String?> = controls
        .map { it.snackbarMessage }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _pendingWhatsAppShare = MutableStateFlow<PendingWhatsAppShareEvent?>(null)
    val pendingWhatsAppShare: StateFlow<PendingWhatsAppShareEvent?> = _pendingWhatsAppShare

    fun consumePendingWhatsAppShare(eventId: Long) {
        _pendingWhatsAppShare.update { current ->
            if (current?.eventId == eventId) null else current
        }
    }

    private val v5LedgerFlow = combine(
        repository.voucherLineItems,
        repository.stockMovements,
        repository.journalVouchers,
        repository.journalLines,
        activeFirmKeyFlow.flatMapLatest { key ->
            repository.observeFirmSettings(key).map { it ?: FirmSettingsEntity(firmKey = key) }
        }
    ) { lineItems, movements, jvs, jLines, settings ->
        V5LedgerBundle(lineItems, movements, jvs, jLines, settings)
    }

    private data class V5LedgerBundle(
        val voucherLineItems: List<VoucherLineItemEntity>,
        val stockMovements: List<StockMovementEntity>,
        val journalVouchers: List<JournalVoucherEntity>,
        val journalLines: List<JournalLineEntity>,
        val firmSettings: FirmSettingsEntity
    )

    private data class V9AccountingBundle(
        val contraVouchers: List<ContraVoucherEntity> = emptyList(),
        val manualJournals: List<ManualJournalEntity> = emptyList(),
        val expenses: List<ExpenseEntity> = emptyList(),
        val incomes: List<IncomeEntity> = emptyList(),
        val bankAccounts: List<BankAccountEntity> = emptyList()
    )

    private val v9AccountingFlow = combine(
        repository.contraVouchers,
        repository.manualJournals,
        repository.expenses,
        repository.incomes,
        repository.bankAccounts
    ) { contras, mjs, exps, incs, banks ->
        V9AccountingBundle(contras, mjs, exps, incs, banks)
    }

    private val godownBundleFlow = activeFirmKeyFlow.flatMapLatest { key ->
        combine(
            combine(
                godownRepository.observeGodowns(key),
                godownRepository.observeGodownUsers(key),
                godownRepository.observeGodownStock(key),
                godownRepository.observeTransfers(key)
            ) { godowns, gUsers, gStock, transfers ->
                arrayOf<Any>(godowns, gUsers, gStock, transfers)
            },
            combine(
                godownRepository.observeTransferItems(key),
                godownRepository.observeReservations(key),
                godownRepository.observeAdjustments(key),
                godownRepository.observeReconciliations(key)
            ) { tItems, res, adj, rec ->
                arrayOf<Any>(tItems, res, adj, rec)
            }
        ) { core, ops ->
            @Suppress("UNCHECKED_CAST")
            GodownDataBundle(
                godowns = core[0] as List<GodownEntity>,
                godownUsers = core[1] as List<GodownUserEntity>,
                godownStock = core[2] as List<ProductGodownStockEntity>,
                stockTransfers = core[3] as List<StockTransferEntity>,
                stockTransferItems = ops[0] as List<StockTransferItemEntity>,
                stockReservations = ops[1] as List<StockReservationEntity>,
                godownAdjustments = ops[2] as List<StockAdjustmentRecordEntity>,
                stockReconciliations = ops[3] as List<StockReconciliationEntity>
            )
        }
    }

    private data class FirmMetaBundle(
        val firmCache: FirmCacheEntity?,
        val partyGroups: List<PartyGroupEntity>,
        val v9: V9AccountingBundle,
        val allocations: List<VoucherAllocationEntity>,
        val loyaltyTransactions: List<LoyaltyTransactionEntity>,
        val godownBundle: GodownDataBundle
    )

    private val firmMetaFlow = combine(
        activeFirmCacheFlow,
        repository.partyGroups,
        combine(v9AccountingFlow, godownBundleFlow) { v9, gb -> v9 to gb },
        repository.voucherAllocations,
        repository.loyaltyTransactions
    ) { firmCache, groups, v9AndGodown, allocations, loyaltyTxs ->
        FirmMetaBundle(firmCache, groups, v9AndGodown.first, allocations, loyaltyTxs, v9AndGodown.second)
    }

    private val repoSnapshot: StateFlow<RepoDataSnapshot> = combine(
        repository.parties,
        repository.vouchers,
        repository.stockItems,
        v5LedgerFlow,
        firmMetaFlow
    ) { rawParties, vouchers, stockItems, v5, meta ->
        val firmCache = meta.firmCache
        val partyGroups = meta.partyGroups
        val v9 = meta.v9
        val reconciled = PartyOutstandingEngine.reconcileParties(
            parties = rawParties,
            vouchers = vouchers,
            allocations = meta.allocations
        )
        val parties = reconciled.parties
        val recCount = reconciled.receivablePartiesCount
        val payCount = reconciled.payablePartiesCount
        val setCount = reconciled.settledPartiesCount
        val recTotal = reconciled.totalReceivable
        val payTotal = reconciled.totalPayable
        val groupNamesByNormalizedValue = LinkedHashMap<String, String>()
        for (grp in partyGroups) {
            if (grp.isActive && !grp.isDeleted && grp.name.isNotBlank()) {
                val name = grp.name.trim()
                groupNamesByNormalizedValue.putIfAbsent(name.lowercase(Locale.ROOT), name)
            }
        }
        val partyById = HashMap<Long, PartyEntity>(parties.size)
        val customerParties = ArrayList<PartyEntity>(parties.size)

        for (party in parties) {
            partyById[party.id] = party
            if (party.type != PartyType.PAYABLE && !party.partyGroup.equals("Suppliers", ignoreCase = true)) {
                customerParties.add(party)
            }
        }

        val voucherById = HashMap<Long, VoucherEntity>(vouchers.size)
        val latestSaleByPartyId = HashMap<Long, VoucherEntity>()
        val latestSaleByPartyNameLower = HashMap<String, VoucherEntity>()
        for (v in vouchers) {
            voucherById[v.id] = v
            if (v.voucherType == VoucherType.SALE) {
                if (v.partyId > 0L && !latestSaleByPartyId.containsKey(v.partyId)) {
                    latestSaleByPartyId[v.partyId] = v
                }
                val lowerName = v.partyName.lowercase(Locale.ROOT)
                if (!latestSaleByPartyNameLower.containsKey(lowerName)) {
                    latestSaleByPartyNameLower[lowerName] = v
                }
            }
        }

        val stockItemById = HashMap<Long, StockItemEntity>(stockItems.size)
        for (item in stockItems) {
            stockItemById[item.id] = item
        }

        val loyaltyTxByPartyId = meta.loyaltyTransactions
            .filter { !it.isDeleted && it.partyId > 0L }
            .groupBy { it.partyId }
        val eligibleLoyaltyParties = customerParties.filter {
            !WindowsLoyaltyEngine.isWalkInParty(it.id, it.name)
        }
        val baseLoyalty = eligibleLoyaltyParties.mapIndexed { idx, party ->
            val latestSale = latestSaleByPartyId[party.id]
                ?: latestSaleByPartyNameLower[party.name.lowercase(Locale.ROOT)]
            buildLoyaltyAccountForParty(
                party = party,
                index = idx,
                latestSale = latestSale,
                roomTxs = loyaltyTxByPartyId[party.id].orEmpty(),
                override = null
            )
        }

        RepoDataSnapshot(
            parties = parties,
            vouchers = vouchers,
            stockItems = stockItems,
            voucherLineItems = v5.voucherLineItems,
            stockMovements = v5.stockMovements,
            journalVouchers = v5.journalVouchers,
            journalLines = v5.journalLines,
            contraVouchers = v9.contraVouchers,
            manualJournals = v9.manualJournals,
            expenses = v9.expenses,
            incomes = v9.incomes,
            bankAccounts = v9.bankAccounts,
            activeFirmSettings = v5.firmSettings,
            activeFirmCache = firmCache,
            partyGroups = partyGroups,
            partyById = partyById,
            voucherById = voucherById,
            stockItemById = stockItemById,
            defaultStockItem = stockItems.firstOrNull(),
            availablePartyGroups = com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(groupNamesByNormalizedValue.values),
            receivablePartiesCount = recCount,
            payablePartiesCount = payCount,
            settledPartiesCount = setCount,
            unpaidSupplierBillsCount = reconciled.unpaidSupplierBillsCount,
            totalReceivable = recTotal,
            totalPayable = payTotal,
            customerParties = customerParties,
            latestSaleByPartyId = latestSaleByPartyId,
            latestSaleByPartyNameLower = latestSaleByPartyNameLower,
            loyaltyTransactionsByPartyId = loyaltyTxByPartyId,
            baseLoyaltyAccounts = baseLoyalty,
            godownBundle = meta.godownBundle
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RepoDataSnapshot()
    )

    // Local memoization caches for the fast UI combine step
    private var cachedFilterPartiesSrc: List<PartyEntity>? = null
    private var cachedPartyFilter: PartyFilter? = null
    private var cachedPartyGroup: String? = null
    private var cachedPartyQuery: String? = null
    private var cachedFilteredParties: List<PartyEntity> = emptyList()

    private var cachedBaseLoyaltySrc: List<LoyaltyCustomerAccount>? = null
    private var cachedLoyaltyOverrides: Map<Long, LoyaltyAccountOverride>? = null
    private var cachedLoyaltyAccounts: List<LoyaltyCustomerAccount> = emptyList()

    val uiState: StateFlow<BuildXUiState> = combine(
        repoSnapshot,
        controls
    ) { snap, ctrl ->
        val selectedPartyGroup = ctrl.selectedPartyGroup.takeIf { selected ->
            com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selected) ||
                snap.availablePartyGroups.any { it.equals(selected, ignoreCase = true) }
        }?.let { selected ->
            if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selected)) {
                com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
            } else {
                selected
            }
        } ?: com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
        val filtered = if (
            snap.parties === cachedFilterPartiesSrc &&
            ctrl.partyFilter == cachedPartyFilter &&
            selectedPartyGroup == cachedPartyGroup &&
            ctrl.partySearchQuery == cachedPartyQuery
        ) {
            cachedFilteredParties
        } else {
            val q = ctrl.partySearchQuery.trim().lowercase(Locale.getDefault())
            val out = if (
                ctrl.partyFilter == PartyFilter.ALL &&
                com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) &&
                q.isEmpty()
            ) {
                snap.parties
            } else {
                val list = ArrayList<PartyEntity>(snap.parties.size)
                for (party in snap.parties) {
                    val matchesFilter = when (ctrl.partyFilter) {
                        PartyFilter.ALL -> true
                        PartyFilter.RECEIVABLE -> party.type == PartyType.RECEIVABLE
                        PartyFilter.PAYABLE -> party.type == PartyType.PAYABLE
                        PartyFilter.SETTLED -> party.type == PartyType.SETTLED
                    }
                    if (!matchesFilter) continue
                    if (!com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) && !party.partyGroup.equals(selectedPartyGroup, ignoreCase = true)) continue
                    if (q.isEmpty() ||
                        party.name.lowercase(Locale.getDefault()).contains(q) ||
                        party.area.lowercase(Locale.getDefault()).contains(q) ||
                        party.partyGroup.lowercase(Locale.getDefault()).contains(q) ||
                        party.subtitleNote.lowercase(Locale.getDefault()).contains(q)
                    ) {
                        list.add(party)
                    }
                }
                list
            }
            cachedFilterPartiesSrc = snap.parties
            cachedPartyFilter = ctrl.partyFilter
            cachedPartyGroup = selectedPartyGroup
            cachedPartyQuery = ctrl.partySearchQuery
            cachedFilteredParties = out
            out
        }

        val loyaltyAccountsList = if (ctrl.loyaltyOverrides.isEmpty()) {
            snap.baseLoyaltyAccounts
        } else if (
            snap.baseLoyaltyAccounts === cachedBaseLoyaltySrc &&
            ctrl.loyaltyOverrides === cachedLoyaltyOverrides
        ) {
            cachedLoyaltyAccounts
        } else {
            val baseByPartyId = snap.baseLoyaltyAccounts.associateBy { it.partyId }
            val eligibleLoyaltyParties = snap.customerParties.filter {
                !WindowsLoyaltyEngine.isWalkInParty(it.id, it.name)
            }
            val rebuilt = eligibleLoyaltyParties.mapIndexed { idx, party ->
                val override = ctrl.loyaltyOverrides[party.id]
                val existing = baseByPartyId[party.id]
                if (override == null && existing != null) {
                    existing
                } else {
                    val latestSale = snap.latestSaleByPartyId[party.id]
                        ?: snap.latestSaleByPartyNameLower[party.name.lowercase(Locale.ROOT)]
                    buildLoyaltyAccountForParty(
                        party = party,
                        index = idx,
                        latestSale = latestSale,
                        roomTxs = snap.loyaltyTransactionsByPartyId[party.id].orEmpty(),
                        override = override
                    )
                }
            }
            cachedBaseLoyaltySrc = snap.baseLoyaltyAccounts
            cachedLoyaltyOverrides = ctrl.loyaltyOverrides
            cachedLoyaltyAccounts = rebuilt
            rebuilt
        }

        val selectedParty = ctrl.selectedPartyDetailId?.let { snap.partyById[it] }
        val editingPartyMatch = ctrl.editingPartyId?.let { snap.partyById[it] }
        val editingVoucher = ctrl.editingSaleVoucherId?.let { snap.voucherById[it] }
        val selectedSaleInvoice = ctrl.selectedSaleInvoiceDetailId?.let { snap.voucherById[it] }
        val editingPayment = ctrl.editingPaymentVoucherId?.let { snap.voucherById[it] }
        val activeStockItem = ctrl.selectedStockItemId?.let { snap.stockItemById[it] } ?: snap.defaultStockItem
        val editingStock = ctrl.editingStockItemId?.let { snap.stockItemById[it] }
        val activeLoyaltyAccount = ctrl.selectedLoyaltyPartyId?.let { targetId ->
            loyaltyAccountsList.firstOrNull { it.partyId == targetId }
        } ?: loyaltyAccountsList.firstOrNull()

        val roomAdjustments = snap.stockMovements
            .filter { mv ->
                val src = mv.sourceDocumentType.uppercase(Locale.ENGLISH)
                src.contains("ADJUST") || src.contains("OPENING") || src.contains("STOCK_ADJUSTMENT")
            }
            .map { mv ->
                val matchedItem = snap.stockItemById[mv.itemId]
                val signedDelta = if (mv.movementType.equals("OUT", ignoreCase = true)) -mv.quantity else mv.quantity
                StockAdjustmentRecord(
                    id = mv.id,
                    itemId = mv.itemId,
                    itemName = mv.itemName,
                    hsnCode = matchedItem?.hsnCode ?: "",
                    unit = matchedItem?.unit ?: "PCS",
                    deltaQty = signedDelta.roundToInt(),
                    resultingQty = mv.balanceAfter.roundToInt(),
                    reason = mv.remarks.ifBlank { mv.sourceDocumentType },
                    dateLabel = SimpleDateFormat("dd MMM, yy", Locale.ENGLISH).format(Date(mv.createdAt)),
                    valuationRate = mv.unitRate,
                    batchNumber = mv.batchNumber,
                    remarks = mv.remarks,
                    sku = matchedItem?.itemCode ?: "",
                    timeLabel = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(mv.createdAt)),
                    voucherNumber = mv.sourceDocNumber.ifBlank { mv.sourceDocumentType },
                    adjustedBy = snap.activeFirmCache?.role ?: "Admin"
                )
            }

        val baseActiveCompany = ctrl.companies[ctrl.companyIndex % ctrl.companies.size]
        val syncedEmail = runCatching {
            org.json.JSONObject(snap.activeFirmSettings.extraSettingsJson.ifBlank { "{}" }).optString("firmEmail", "")
        }.getOrDefault("")
        val syncedBankProfiles = snap.bankAccounts.filter { !it.isDeleted }.map { b ->
            BankAccountProfile(
                id = b.id,
                bankName = b.bankName,
                accountHolderName = b.accountHolderName,
                accountType = b.accountType,
                accountNumber = b.accountNumber,
                ifscCode = b.ifscCode,
                branchName = b.branchName,
                openingBalance = b.openingBalance,
                asOfDate = b.asOfDate,
                upiId = b.upiId,
                isPrimary = b.isPrimary
            )
        }
        val mergedActiveCompany = baseActiveCompany.copy(
            email = syncedEmail.ifBlank { baseActiveCompany.email },
            bankAccounts = if (syncedBankProfiles.isNotEmpty()) syncedBankProfiles else baseActiveCompany.bankAccounts
        )

        val parsedExtraSettings = runCatching {
            if (snap.activeFirmSettings.extraSettingsJson.startsWith("{")) {
                org.json.JSONObject(snap.activeFirmSettings.extraSettingsJson)
            } else org.json.JSONObject()
        }.getOrDefault(org.json.JSONObject())
        val parsedTaxSettings = parsedExtraSettings.optJSONObject("taxSettings") ?: parsedExtraSettings
        val gmEnabled = parsedTaxSettings.optBoolean("godownManagementEnabled", false)
        val gtEnabled = gmEnabled && parsedTaxSettings.optBoolean("godownTransferEnabled", false)
        val gmDefaultsObj = parsedTaxSettings.optJSONObject("godownDefaults")
        val gmDefaultAllocEnabled = gmDefaultsObj?.let {
            if (it.has("godownDefaultAllocationEnabled")) it.optBoolean("godownDefaultAllocationEnabled", true) else true
        } ?: true
        val defPurchGodownId = gmDefaultsObj?.optString("defaultPurchaseGodownId", "").orEmpty()
        val defSalesGodownId = gmDefaultsObj?.optString("defaultSalesGodownId", "").orEmpty()
        val gmAllocMode = gmDefaultsObj?.optString("allocationMode", "SMART").orEmpty().ifBlank { "SMART" }

        BuildXUiState(
            currentScreen = ctrl.currentScreen,
            activeSalesDocMode = ctrl.activeSalesDocMode,
            returnScreenFromCreateSale = ctrl.returnScreenFromCreateSale,
            activeCompany = mergedActiveCompany,
            companies = ctrl.companies,
            parties = snap.parties,
            partyGroups = snap.partyGroups,
            vouchers = snap.vouchers,
            stockItems = snap.stockItems,
            partySearchQuery = ctrl.partySearchQuery,
            partyFilter = ctrl.partyFilter,
            selectedPartyGroup = selectedPartyGroup,
            selectedPartyDetailId = ctrl.selectedPartyDetailId,
            editingSaleVoucherId = ctrl.editingSaleVoucherId,
            showQuickCreate = ctrl.showQuickCreate,
            showAddPartySheet = ctrl.showAddPartySheet,
            showEditPartySheet = ctrl.showEditPartySheet,
            activeVoucherCreateType = ctrl.activeVoucherCreateType,
            showAddStockSheet = ctrl.showAddStockSheet,
            dashboardSearchActive = ctrl.dashboardSearchActive,
            dashboardSearchQuery = ctrl.dashboardSearchQuery,
            snackbarMessage = null,
            availablePartyGroups = snap.availablePartyGroups,
            receivablePartiesCount = snap.receivablePartiesCount,
            payablePartiesCount = snap.payablePartiesCount,
            settledPartiesCount = snap.settledPartiesCount,
            unpaidSupplierBillsCount = snap.unpaidSupplierBillsCount,
            totalReceivable = snap.totalReceivable,
            totalPayable = snap.totalPayable,
            filteredParties = filtered,
            selectedPartyForDetail = selectedParty,
            editingParty = editingPartyMatch,
            editingSaleVoucher = editingVoucher,
            selectedSaleInvoiceDetailId = ctrl.selectedSaleInvoiceDetailId,
            selectedSaleInvoiceForDetail = selectedSaleInvoice,
            editingPaymentVoucher = editingPayment,
            selectedStockSection = ctrl.selectedStockSection,
            selectedStockItemId = activeStockItem?.id,
            selectedStockItem = activeStockItem,
            editingStockItem = editingStock,
            addItemStartAsService = ctrl.addItemStartAsService,
            stockAdjustments = (roomAdjustments + ctrl.stockAdjustments).distinctBy { it.id },
            serialImeiRecords = ctrl.serialImeiRecords,
            inactiveItemIds = (snap.stockItems.filter { !it.isActive }.map { it.id }.toSet()) + ctrl.inactiveItemIds,
            loyaltyEngineEnabled = ctrl.loyaltyEngineEnabled,
            loyaltyAccrualPercent = ctrl.loyaltyAccrualPercent,
            loyaltyPointValueInr = ctrl.loyaltyPointValueInr,
            loyaltyAccounts = loyaltyAccountsList,
            selectedLoyaltyPartyId = activeLoyaltyAccount?.partyId,
            selectedLoyaltyAccount = activeLoyaltyAccount,
            staffMembers = ctrl.staffMembers,
            editingStaffMember = ctrl.editingStaffId?.let { id -> ctrl.staffMembers.firstOrNull { it.id == id } },
            inactivePartyDates = snap.parties.filter { !it.isActive }.associate { it.id to "Synced Inactive" } + ctrl.inactivePartyDates,
            itemBarcodes = ctrl.itemBarcodes,
            accountants = ctrl.accountants,
            editingAccountant = ctrl.editingAccountantId?.let { id -> ctrl.accountants.firstOrNull { it.id == id } },
            itemCategories = ctrl.itemCategories,
            itemLowStockAlerts = ctrl.itemLowStockAlerts,
            itemDiscounts = ctrl.itemDiscounts,
            closedFinancialYears = ctrl.closedFinancialYears,
            activeTransactionReportId = ctrl.activeTransactionReportId,
            activeSettingsCategoryId = ctrl.activeSettingsCategoryId,
            isAddingNewCompany = ctrl.isAddingNewCompany,
            voucherLineItems = snap.voucherLineItems,
            stockMovements = snap.stockMovements,
            journalVouchers = snap.journalVouchers,
            journalLines = snap.journalLines,
            contraVouchers = snap.contraVouchers,
            manualJournals = snap.manualJournals,
            expenses = snap.expenses,
            incomes = snap.incomes,
            bankAccounts = snap.bankAccounts,
            activeFirmSettings = snap.activeFirmSettings,
            activeFirmRole = snap.activeFirmCache?.role ?: "ADMIN",
            activeFirmPermissionsJson = snap.activeFirmCache?.permissionsJson ?: "",
            activeHostFirmId = snap.activeFirmCache?.firmId ?: "",
            godownManagementEnabled = gmEnabled,
            godownTransferEnabled = gtEnabled,
            godownDefaultAllocationEnabled = gmDefaultAllocEnabled,
            defaultPurchaseGodownId = defPurchGodownId,
            defaultSalesGodownId = defSalesGodownId,
            godownAllocationMode = gmAllocMode,
            godowns = snap.godownBundle.godowns,
            godownUsers = snap.godownBundle.godownUsers,
            godownStock = snap.godownBundle.godownStock,
            stockTransfers = snap.godownBundle.stockTransfers,
            stockTransferItems = snap.godownBundle.stockTransferItems,
            stockReservations = snap.godownBundle.stockReservations,
            godownAdjustments = snap.godownBundle.godownAdjustments,
            stockReconciliations = snap.godownBundle.stockReconciliations,
            activeGodownReportId = ctrl.activeGodownReportId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BuildXUiState()
    )

    init {
        val needsOneTimeWipe = com.example.data.CleanResetCoordinator.shouldRunOneTimeCleanWipe(application)
        if (needsOneTimeWipe) {
            runCatching {
                profilePrefs.edit().clear().commit()
                java.io.File(application.cacheDir, "shared_pdfs").deleteRecursively()
            }
            com.example.data.CleanResetCoordinator.markOneTimeCleanWipeDone(application)
        }

        val initialCompanies = loadPersistedCompanies()
        val savedCompanyId = profilePrefs.getInt("active_company_id", -1)
        val idxById = if (savedCompanyId >= 0) initialCompanies.indexOfFirst { it.id == savedCompanyId } else -1
        val savedCompanyIdx = if (idxById >= 0) {
            idxById
        } else {
            profilePrefs.getInt("active_company_index", 0)
                .coerceIn(0, (initialCompanies.size - 1).coerceAtLeast(0))
        }
        val activeFirmId = initialCompanies.getOrNull(savedCompanyIdx)?.id ?: 0
        repository.setActiveCompanyId(activeFirmId)
        refreshActiveFirmKey()
        val initialFirmKey = activeFirmKeyFlow.value
        val initialLoyalty = loadPersistedLoyaltyState(initialFirmKey)

        controls.update {
            it.copy(
                companies = initialCompanies,
                companyIndex = savedCompanyIdx,
                staffMembers = loadPersistedStaffMembers(initialFirmKey),
                inactivePartyDates = loadPersistedInactivePartyDates(initialFirmKey),
                itemBarcodes = loadPersistedItemBarcodes(initialFirmKey),
                accountants = loadPersistedAccountants(initialFirmKey),
                itemCategories = loadPersistedItemCategories(initialFirmKey),
                itemLowStockAlerts = loadPersistedItemLowStockAlerts(initialFirmKey),
                itemDiscounts = loadPersistedItemDiscounts(initialFirmKey),
                closedFinancialYears = loadPersistedClosedFinancialYears(initialFirmKey),
                stockAdjustments = loadPersistedStockAdjustments(initialFirmKey),
                serialImeiRecords = loadPersistedSerialImeiRecords(initialFirmKey),
                inactiveItemIds = loadPersistedInactiveItemIds(initialFirmKey),
                loyaltyEngineEnabled = initialLoyalty.enabled,
                loyaltyAccrualPercent = initialLoyalty.accrualPercent,
                loyaltyPointValueInr = initialLoyalty.pointValueInr,
                loyaltyOverrides = initialLoyalty.overrides
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (needsOneTimeWipe) {
                runCatching {
                    lanSyncManager.resetLocalBusinessData(clearPairing = true)
                }
            }
            repository.ensureSeeded()
            maxSeenRoomCompanyId = runCatching { repository.getMaxUsedCompanyId() }.getOrDefault(0)
            repository.reconcileCompanyPartyBalances(repository.currentCompanyId())

            // Start LAN connectivity monitor, health probe, outbox recovery & realtime WebSocket
            lanSyncManager.start()
        }

        // Hydrate Room v7 synced Staff & Serial/IMEI entities into UI state
        viewModelScope.launch(Dispatchers.IO) {
            repository.staffMembers.collect { roomStaff ->
                if (roomStaff.isNotEmpty()) {
                    val mapped = roomStaff.map { s ->
                        val grantedIds = runCatching {
                            val obj = org.json.JSONObject(s.permissionsJson)
                            buildList {
                                val keys = obj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    if (obj.optBoolean(k, false)) add(k)
                                }
                            }
                        }.getOrDefault(emptyList())
                        StaffMember(
                            id = s.id,
                            name = s.name,
                            emailOrOrg = s.email,
                            empCode = "EMP-${s.id}",
                            role = s.role,
                            phone = s.phone,
                            accessScope = s.role,
                            branch = "Main Branch",
                            authSummary = if (!s.serverId.isNullOrBlank()) "Host Synced" else "Local",
                            statusBadge = if (s.status.equals("SUSPENDED", true)) "Locked" else "Active",
                            isSuspended = s.status.equals("SUSPENDED", true),
                            isVerified = !s.serverId.isNullOrBlank(),
                            grantedPermissionIds = grantedIds
                        )
                    }
                    controls.update { it.copy(staffMembers = mapped) }
                } else {
                    val fallback = loadPersistedStaffMembers(activeFirmKeyFlow.value)
                    controls.update { it.copy(staffMembers = fallback) }
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.serialRecords.collect { roomSerials ->
                if (roomSerials.isNotEmpty()) {
                    val mapped = roomSerials.map { r ->
                        SerialImeiRecord(
                            id = r.id,
                            itemName = r.itemName,
                            serialNumber = r.serialNumber,
                            batchOrModel = r.imei1.ifBlank { "Standard" },
                            status = when (r.status.uppercase(Locale.US)) {
                                "SOLD", "SOLD OUT" -> "SOLD OUT"
                                "RETURNED", "RMA", "RMA CLAIMED" -> "RMA CLAIMED"
                                else -> "IN STOCK"
                            },
                            partyOrLocation = r.customerName.ifBlank { r.supplierName.ifBlank { "Main Warehouse" } },
                            dateLabel = r.warrantyExpiryDate.ifBlank { "Active" },
                            identifierType = if (r.imei1.isNotBlank()) "IMEI" else "SERIAL",
                            variantSku = r.imei2.ifBlank { r.serialNumber },
                            purchaseBill = r.purchaseBillNo,
                            purchaseMeta = r.supplierName,
                            saleInvoice = r.saleInvoiceNo,
                            saleMeta = r.customerName,
                            warrantyTitle = if (r.warrantyMonths > 0) "${r.warrantyMonths}M Warranty" else "Warranty",
                            warrantyExpiry = r.warrantyExpiryDate,
                            warrantyBadge = r.syncStatus,
                            hasActiveWarranty = r.warrantyExpiryDate.isNotBlank()
                        )
                    }
                    controls.update { it.copy(serialImeiRecords = mapped) }
                } else {
                    val fallback = loadPersistedSerialImeiRecords(activeFirmKeyFlow.value)
                    controls.update { it.copy(serialImeiRecords = fallback) }
                }
            }
        }

        // Keep cached Host firms synchronized into the company switcher when paired
        viewModelScope.launch(Dispatchers.IO) {
            database.buildXDao().observeCachedFirms().collect { cachedFirms ->
                if (cachedFirms.isNotEmpty() && lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
                    val activeHostFirmId = lanSyncManager.tokenStore.getActiveFirmId()
                    val existingCompanies = controls.value.companies
                    val mapped = cachedFirms.map { f ->
                        val prev = existingCompanies.firstOrNull { it.id == f.localCompanyId }
                        val fSettings = database.buildXDao().getFirmSettings(f.firmId)
                        val exObj = runCatching {
                            val raw = fSettings?.extraSettingsJson.orEmpty()
                            if (raw.startsWith("{")) org.json.JSONObject(raw) else org.json.JSONObject()
                        }.getOrElse { org.json.JSONObject() }
                        CompanyProfile(
                            id = f.localCompanyId,
                            name = f.name,
                            email = exObj.optString("firmEmail", "").ifBlank { prev?.email ?: "" },
                            planBadge = f.role.ifBlank { "LAN" },
                            phone = f.phone.ifBlank { prev?.phone ?: "" },
                            gstin = f.gstin.ifBlank { prev?.gstin ?: "" },
                            pan = f.pan.ifBlank { exObj.optString("firmPan", "").ifBlank { prev?.pan ?: "" } },
                            businessType = exObj.optString("firmBusinessType", "").ifBlank { prev?.businessType ?: "Distributor" },
                            businessCategory = exObj.optString("firmBusinessCategory", "").ifBlank { prev?.businessCategory ?: "General Store" },
                            fullAddress = f.address.ifBlank { prev?.fullAddress ?: "" },
                            city = exObj.optString("firmCity", "").ifBlank { prev?.city ?: "" },
                            pincode = exObj.optString("firmPincode", "").ifBlank { prev?.pincode ?: "" },
                            state = f.state.ifBlank { f.stateCode.ifBlank { prev?.state ?: "" } },
                            logoUri = prev?.logoUri ?: "",
                            signatureUri = prev?.signatureUri ?: "",
                            bankAccounts = prev?.bankAccounts ?: emptyList()
                        )
                    }
                    val targetIdx = cachedFirms.indexOfFirst { it.firmId == activeHostFirmId }.coerceAtLeast(0)
                    val targetFirm = cachedFirms.getOrNull(targetIdx)
                    val targetCompanyId = targetFirm?.localCompanyId ?: 0
                    repository.setActiveCompanyId(targetCompanyId)
                    activeFirmCacheFlow.value = targetFirm
                    refreshActiveFirmKey()
                    persistCompanies(mapped)
                    controls.update { it.copy(companies = mapped, companyIndex = targetIdx) }
                } else if (!lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
                    activeFirmCacheFlow.value = null
                    refreshActiveFirmKey()
                }
            }
        }
    }

    override fun onCleared() {
        // LanSyncManager is process-scoped so in-flight syncs and realtime reconnection survive
        // Activity/ViewModel recreation and app backgrounding. Only explicit logout disconnects it.
        super.onCleared()
    }

    fun openLanSyncSettings() {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.SETTINGS_DETAIL) {
                current.returnScreenFromSettingsDetail
            } else {
                current.currentScreen
            }
            current.copy(
                activeSettingsCategoryId = SettingsCategoryId.LAN_SYNC,
                returnScreenFromSettingsDetail = returnTarget,
                currentScreen = AppScreen.SETTINGS_DETAIL,
                showQuickCreate = false
            )
        }
    }

    fun pairOrLoginLan(
        hostUrl: String,
        certFingerprint: String,
        pairingToken: String?,
        identifier: String,
        password: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = lanSyncManager.pairOrLogin(
                hostUrl = hostUrl,
                certFingerprint = certFingerprint,
                pairingToken = pairingToken,
                identifier = identifier,
                password = password
            )
            controls.update { it.copy(snackbarMessage = msg) }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onComplete(ok, msg)
            }
        }
    }

    fun logoutLan(onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            lanSyncManager.logoutAndDisconnect()
            controls.update { it.copy(snackbarMessage = "Disconnected from Windows Host") }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun triggerLanSyncNow() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (_, msg) = lanSyncManager.syncNow(reason = "manual_ui")
                controls.update { it.copy(snackbarMessage = msg) }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            }
        }
    }

    fun resolveLanConflictKeepServer(conflict: SyncConflictEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lanSyncManager.resolveConflictKeepServer(conflict)
            controls.update { it.copy(snackbarMessage = "Applied Host record for ${conflict.entityType}") }
        }
    }

    fun resolveLanConflictRetry(conflict: SyncConflictEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lanSyncManager.resolveConflictRetry(conflict)
            controls.update { it.copy(snackbarMessage = "Re-queued ${conflict.entityType} against latest Host version") }
        }
    }

    fun discardFailedLanOperation(op: OfflineOutboxEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lanSyncManager.discardFailedOperation(op)
            controls.update { it.copy(snackbarMessage = "Discarded failed ${op.entityType} operation") }
        }
    }

    fun resetAllLocalBusinessData(clearPairing: Boolean = false, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            lanSyncManager.resetLocalBusinessData(clearPairing = clearPairing)
            profilePrefs.edit().clear().apply()
            val cleanCompanies = defaultCompanyProfiles()
            repository.setActiveCompanyId(0)
            activeFirmCacheFlow.value = null
            refreshActiveFirmKey()
            controls.update {
                it.copy(
                    companies = cleanCompanies,
                    companyIndex = 0,
                    staffMembers = emptyList(),
                    stockAdjustments = emptyList(),
                    serialImeiRecords = emptyList(),
                    inactivePartyDates = emptyMap(),
                    itemBarcodes = emptyMap(),
                    accountants = emptyList(),
                    itemCategories = emptyMap(),
                    itemLowStockAlerts = emptyMap(),
                    itemDiscounts = emptyMap(),
                    closedFinancialYears = emptyList(),
                    inactiveItemIds = emptySet(),
                    loyaltyOverrides = emptyMap(),
                    selectedPartyDetailId = null,
                    editingPartyId = null,
                    editingSaleVoucherId = null,
                    selectedSaleInvoiceDetailId = null,
                    editingPaymentVoucherId = null,
                    selectedStockItemId = null,
                    editingStockItemId = null,
                    snackbarMessage = if (clearPairing) "Reset all local data and unpaired from Host" else "Local business data cleared cleanly"
                )
            }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun saveFirmSettings(settings: FirmSettingsEntity) {
        if (!checkPermission("settings.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val key = activeFirmKeyFlow.value
            repository.saveFirmSettings(settings.copy(firmKey = key))
        }
    }

    fun hasPermission(permissionKey: String): Boolean {
        val paired = lanSyncManager.tokenStore.isPairedAndAuthenticated()
        if (!paired) return true
        val firm = activeFirmCacheFlow.value
        if (permissionKey == "accounting.manage") {
            return AndroidRbacGuard.hasPermission(firm, true, "accounting.manage") ||
                AndroidRbacGuard.hasPermission(firm, true, "purchases.create")
        }
        val mappedKey = when (permissionKey) {
            "inventory.create" -> "items.create"
            "inventory.edit", "inventory.update", "inventory.adjust" -> "items.edit"
            "inventory.delete" -> "items.delete"
            "staff.manage" -> "users.manage"
            "inv_godown_manage" -> "godowns.manage"
            "inv_godown_transfer" -> "godowns.transfer"
            "inv_godown_transfer_approve" -> "godowns.transfer.approve"
            "inv_godown_reconcile" -> "godowns.reconcile"
            "inv_godown_report" -> "godowns.reports"
            else -> permissionKey
        }
        return AndroidRbacGuard.hasPermission(firm, true, mappedKey)
    }

    private fun checkPermission(permissionKey: String): Boolean {
        if (hasPermission(permissionKey)) return true
        val role = activeFirmCacheFlow.value?.role ?: "VIEWER"
        controls.update {
            it.copy(snackbarMessage = "Permission denied: your $role role cannot perform this action")
        }
        return false
    }

    fun navigateTo(screen: AppScreen, initialPartyFilter: PartyFilter? = null) {
        if ((screen == AppScreen.REPORTS_HUB || screen == AppScreen.REPORT_PNL || screen == AppScreen.TRANSACTION_REPORT) &&
            !checkPermission("reports.view")
        ) {
            return
        }
        controls.update {
            val profileReturn = if (screen == AppScreen.BUSINESS_PROFILE && it.currentScreen != AppScreen.BUSINESS_PROFILE) {
                it.currentScreen
            } else {
                it.returnScreenFromBusinessProfile
            }
            it.copy(
                currentScreen = screen,
                activeSalesDocMode = when (screen) {
                    AppScreen.SALE_LIST -> SalesDocMode.SALE
                    AppScreen.ESTIMATE_LIST -> SalesDocMode.ESTIMATE
                    AppScreen.PURCHASE_LIST -> SalesDocMode.PURCHASE
                    else -> it.activeSalesDocMode
                },
                selectedStockSection = if (screen == AppScreen.STOCK_ITEMS) StockSection.ITEM_AND_STOCK else it.selectedStockSection,
                partyFilter = initialPartyFilter ?: it.partyFilter,
                isAddingNewCompany = if (screen == AppScreen.BUSINESS_PROFILE) false else it.isAddingNewCompany,
                returnScreenFromBusinessProfile = profileReturn,
                returnScreenFromAccountantAccess = if (screen == AppScreen.ACCOUNTANT_ACCESS) AppScreen.DASHBOARD else it.returnScreenFromAccountantAccess,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openBusinessProfile(isNewFirm: Boolean = false) {
        if (isNewFirm) {
            if (!checkPermission("settings.manage")) return
            if (lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
                controls.update {
                    it.copy(snackbarMessage = "Paired with Windows Host: create new firms on Windows PC, then sync to switch firms.")
                }
                return
            }
        }
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.BUSINESS_PROFILE) {
                current.returnScreenFromBusinessProfile
            } else {
                current.currentScreen
            }
            current.copy(
                isAddingNewCompany = isNewFirm,
                returnScreenFromBusinessProfile = returnTarget,
                currentScreen = AppScreen.BUSINESS_PROFILE,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromBusinessProfile() {
        controls.update {
            it.copy(
                isAddingNewCompany = false,
                currentScreen = it.returnScreenFromBusinessProfile,
                showEditPartySheet = false
            )
        }
    }

    fun openTransactionReport(reportId: String) {
        if (!checkPermission("reports.view")) return
        controls.update {
            it.copy(
                activeTransactionReportId = reportId,
                currentScreen = AppScreen.TRANSACTION_REPORT,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openGodownReport(reportId: String = "godown_stock_summary") {
        if (!checkPermission("reports.view") && !checkPermission("inv_godown_report")) return
        controls.update {
            it.copy(
                activeGodownReportId = reportId,
                currentScreen = AppScreen.GODOWN_REPORTS,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    private fun currentActorLabel(): String {
        val role = uiState.value.activeFirmRole.ifBlank { "ADMIN" }
        val firmName = uiState.value.activeCompany.name.ifBlank { "Owner" }
        return "$role ($firmName)"
    }

    fun ensureDefaultGodownAndSeed() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val firmId = activeFirmKeyFlow.value
                val companyId = repository.currentCompanyId()
                godownRepository.ensureFirmStockSeeded(firmId, companyId)
            }
        }
    }

    fun saveGodownMaster(godown: GodownEntity, onDone: (Result<GodownEntity>) -> Unit = {}) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                godownRepository.saveGodown(activeFirmKeyFlow.value, repository.currentCompanyId(), godown)
            }
            res.onSuccess {
                showMessage("Godown '${it.name}' saved.")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to save godown.")
            }
            onDone(res)
        }
    }

    fun toggleGodownActive(godownId: String, active: Boolean) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.toggleGodownActive(activeFirmKeyFlow.value, godownId, active)
            }.onSuccess {
                showMessage(if (active) "Godown activated." else "Godown deactivated.")
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to update godown status.")
            }
        }
    }

    fun deleteGodownSafely(godownId: String) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.deleteGodown(activeFirmKeyFlow.value, godownId)
            }.onSuccess {
                showMessage("Godown deleted.")
            }.onFailure { err ->
                showMessage(err.message ?: "Cannot delete godown.")
            }
        }
    }

    fun saveGodownUserAccess(access: GodownUserEntity) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.saveGodownUserAccess(activeFirmKeyFlow.value, access)
            }.onSuccess {
                showMessage("Godown user permissions saved.")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to save user permissions.")
            }
        }
    }

    fun createGodownReservation(item: StockItemEntity, godownId: String, qty: Double, refNo: String, remarks: String) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.createReservation(
                    firmId = activeFirmKeyFlow.value,
                    companyId = repository.currentCompanyId(),
                    item = item,
                    godownId = godownId,
                    qty = qty,
                    referenceNumber = refNo,
                    remarks = remarks,
                    createdBy = currentActorLabel()
                )
            }.onSuccess {
                showMessage("Stock reserved (${it.qty} ${item.unit}).")
            }.onFailure { err ->
                showMessage(err.message ?: "Reservation failed.")
            }
        }
    }

    fun updateGodownReservationStatus(reservationId: String, action: String) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.updateReservationStatus(activeFirmKeyFlow.value, reservationId, action)
            }.onSuccess {
                showMessage("Reservation updated (${it.status}).")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to update reservation.")
            }
        }
    }

    fun recordGodownAdjustmentAction(
        item: StockItemEntity,
        godownId: String,
        adjustmentType: String,
        quantity: Double,
        unitCost: Double,
        reason: String,
        remarks: String,
        batchNumber: String = ""
    ) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.recordGodownAdjustment(
                    firmId = activeFirmKeyFlow.value,
                    companyId = repository.currentCompanyId(),
                    item = item,
                    godownId = godownId,
                    adjustmentType = adjustmentType,
                    quantity = quantity,
                    unitCost = unitCost,
                    reason = reason,
                    remarks = remarks,
                    batchNumber = batchNumber,
                    createdBy = currentActorLabel()
                )
            }.onSuccess {
                showMessage("Godown stock adjustment posted ($adjustmentType).")
            }.onFailure { err ->
                showMessage(err.message ?: "Stock adjustment failed.")
            }
        }
    }

    fun importOpeningGodownStockRows(
        rows: List<OpeningStockImportRow>,
        onComplete: (OpeningStockImportResult) -> Unit = { _ -> }
    ) {
        if (!checkPermission("inv_godown_manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val firmId = activeFirmKeyFlow.value
            val companyId = repository.currentCompanyId()
            runCatching {
                godownRepository.importOpeningStockBatch(
                    firmId = firmId,
                    companyId = companyId,
                    rows = rows,
                    createdBy = currentActorLabel()
                )
            }.onSuccess { result ->
                val summaryMsg = buildString {
                    append("Opening import: ${result.importedCount} imported")
                    if (result.skippedCount > 0) append(", ${result.skippedCount} skipped")
                    if (result.failedCount > 0) append(", ${result.failedCount} failed")
                    append(".")
                }
                showMessage(summaryMsg)
                onComplete(result)
            }.onFailure { err ->
                val failRes = OpeningStockImportResult(
                    importedCount = 0,
                    skippedCount = 0,
                    failedCount = rows.size,
                    errors = listOf(err.message ?: "Opening stock import failed.")
                )
                showMessage(failRes.errors.first())
                onComplete(failRes)
            }
        }
    }

    fun postPhysicalReconciliation(godownId: String, lines: List<ReconciliationLineInput>, remarks: String) {
        if (!checkPermission("inv_godown_reconcile")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.postPhysicalReconciliation(
                    firmId = activeFirmKeyFlow.value,
                    companyId = repository.currentCompanyId(),
                    godownId = godownId,
                    lines = lines,
                    remarks = remarks,
                    createdBy = currentActorLabel()
                )
            }.onSuccess {
                showMessage("Reconciliation ${it.reconciliationNumber} posted.")
            }.onFailure { err ->
                showMessage(err.message ?: "Reconciliation failed.")
            }
        }
    }

    fun saveStockTransferDraft(
        fromGodownId: String,
        toGodownId: String,
        lines: List<StockTransferItemEntity>,
        transferDate: String,
        remarks: String,
        submitForApproval: Boolean,
        transferId: String = "",
        approveImmediately: Boolean = false,
        onDone: (Result<StockTransferEntity>) -> Unit = {}
    ) {
        if (!checkPermission("inv_godown_transfer")) return
        if (approveImmediately && !checkPermission("inv_godown_transfer_approve")) return
        viewModelScope.launch(Dispatchers.IO) {
            val firmId = activeFirmKeyFlow.value
            val actor = currentActorLabel()
            val res = runCatching {
                val savedDraft = godownRepository.saveTransferDraft(
                    firmId = firmId,
                    companyId = repository.currentCompanyId(),
                    fromGodownId = fromGodownId,
                    toGodownId = toGodownId,
                    lines = lines,
                    transferDate = transferDate,
                    remarks = remarks,
                    createdBy = actor,
                    submitForApproval = if (approveImmediately) false else submitForApproval,
                    transferId = transferId
                )
                if (approveImmediately) {
                    godownRepository.approveTransfer(firmId, savedDraft.id, actor)
                } else {
                    savedDraft
                }
            }
            res.onSuccess {
                showMessage("Transfer ${it.transferNumber} (${it.status}) saved.")
            }.onFailure { err ->
                showMessage(err.message ?: "Transfer save failed.")
            }
            onDone(res)
        }
    }

    fun refreshGodownTransfers() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                godownRepository.ensureDefaultGodown(activeFirmKeyFlow.value, repository.currentCompanyId())
            }.onSuccess {
                showMessage("Stock transfers refreshed.")
            }
        }
    }

    fun executeStockTransferAction(
        transferId: String,
        action: String,
        reason: String = "",
        receiveLines: List<TransferReceiveLineRequest> = emptyList(),
        markInTransit: Boolean = false
    ) {
        val neededPerm = if (action.uppercase() in listOf("APPROVE", "REJECT")) "inv_godown_transfer_approve" else "inv_godown_transfer"
        if (!checkPermission(neededPerm)) return
        viewModelScope.launch(Dispatchers.IO) {
            val firmId = activeFirmKeyFlow.value
            val actor = currentActorLabel()
            runCatching {
                when (action.uppercase()) {
                    "APPROVE" -> godownRepository.approveTransfer(firmId, transferId, actor)
                    "REJECT" -> godownRepository.rejectTransfer(firmId, transferId, reason, actor)
                    "DISPATCH" -> godownRepository.dispatchTransfer(firmId, transferId, actor, markInTransit)
                    "IN_TRANSIT" -> godownRepository.markTransferInTransit(firmId, transferId, actor)
                    "RECEIVE" -> godownRepository.receiveTransfer(firmId, transferId, receiveLines, actor)
                    "COMPLETE" -> godownRepository.completeTransfer(firmId, transferId, actor)
                    "CANCEL" -> godownRepository.cancelTransfer(firmId, transferId, actor, reason)
                    else -> throw IllegalArgumentException("Unknown action $action")
                }
            }.onSuccess {
                showMessage("Transfer ${it.transferNumber} updated to ${it.status}.")
            }.onFailure { err ->
                showMessage(err.message ?: "Transfer action failed.")
            }
        }
    }

    suspend fun searchSmartStockLocatorSuspend(
        query: String,
        category: String = "ALL"
    ): List<SmartStockLocatorResult> {
        return godownRepository.searchSmartStockLocator(
            activeFirmKeyFlow.value,
            repository.currentCompanyId(),
            query,
            category,
            uiState.value.itemCategories
        )
    }

    suspend fun generateGodownReportSuspend(reportId: String, filter: GodownReportFilterState): GodownReportOutput {
        return godownRepository.generateGodownReport(activeFirmKeyFlow.value, repository.currentCompanyId(), reportId, filter)
    }

    suspend fun suggestGodownAllocationsSuspend(
        item: StockItemEntity,
        qty: Double,
        preferredGodownId: String = "",
        mode: String = uiState.value.godownAllocationMode
    ) = godownRepository.suggestGodownAllocations(
        firmId = activeFirmKeyFlow.value,
        companyId = repository.currentCompanyId(),
        item = item,
        requestedQty = qty,
        preferredGodownId = preferredGodownId,
        mode = mode
    )

    fun openSettingsHome() {
        controls.update {
            it.copy(
                currentScreen = AppScreen.SETTINGS_HOME,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openSettingsCategory(categoryId: String) {
        controls.update {
            it.copy(
                activeSettingsCategoryId = categoryId,
                returnScreenFromSettingsDetail = AppScreen.SETTINGS_HOME,
                currentScreen = AppScreen.SETTINGS_DETAIL,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openChangeCompanyFromDrawer() {
        controls.update {
            val returnTarget = if (it.currentScreen == AppScreen.SETTINGS_DETAIL) {
                it.returnScreenFromSettingsDetail
            } else {
                it.currentScreen
            }
            it.copy(
                activeSettingsCategoryId = "general_taxes",
                returnScreenFromSettingsDetail = returnTarget,
                currentScreen = AppScreen.SETTINGS_DETAIL,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromSettingsDetail() {
        controls.update {
            it.copy(
                currentScreen = it.returnScreenFromSettingsDetail,
                showQuickCreate = false
            )
        }
    }

    fun switchCompanyByIndex(index: Int) {
        var targetCompanyId = 0
        var targetName = ""
        controls.update { current ->
            val safeIdx = index.coerceIn(0, (current.companies.size - 1).coerceAtLeast(0))
            val targetCompany = current.companies[safeIdx]
            targetCompanyId = targetCompany.id
            targetName = targetCompany.name
            profilePrefs.edit()
                .putInt("active_company_index", safeIdx)
                .putInt("active_company_id", targetCompany.id)
                .apply()
            repository.setActiveCompanyId(targetCompany.id)
            repository.setLocalCompanyTaxIdentity(targetCompany.gstin, targetCompany.state)
            current.copy(
                companyIndex = safeIdx,
                selectedPartyDetailId = null,
                editingPartyId = null,
                editingSaleVoucherId = null,
                selectedSaleInvoiceDetailId = null,
                editingPaymentVoucherId = null,
                selectedStockItemId = null,
                editingStockItemId = null,
                selectedLoyaltyPartyId = null,
                editingStaffId = null,
                editingAccountantId = null,
                isAddingNewCompany = false,
                partySearchQuery = "",
                partyFilter = PartyFilter.ALL,
                selectedPartyGroup = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
                dashboardSearchQuery = "",
                dashboardSearchActive = false,
                showQuickCreate = false,
                showAddPartySheet = false,
                showEditPartySheet = false,
                activeVoucherCreateType = null,
                showAddStockSheet = false,
                snackbarMessage = "Switched to $targetName"
            )
        }
        val immediateLocalKey = "local_$targetCompanyId"
        if (!lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
            activeFirmKeyFlow.value = immediateLocalKey
            reloadFirmScopedControls(immediateLocalKey)
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
                val matchedFirm = database.buildXDao().getCachedFirms()
                    .firstOrNull { it.localCompanyId == targetCompanyId }
                if (matchedFirm != null) {
                    activeFirmCacheFlow.value = matchedFirm
                    lanSyncManager.switchActiveFirm(matchedFirm.firmId)
                }
            }
            refreshActiveFirmKey()
            reloadFirmScopedControls(activeFirmKeyFlow.value)
        }
    }

    fun deleteCompanyByIndex(index: Int) {
        if (!checkPermission("settings.manage")) return
        if (lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
            showMessage("Paired with Windows Host: manage firms from Windows PC.")
            return
        }
        var deletedCompanyId: Int? = null
        var deletedFirmKey: String? = null
        controls.update { current ->
            if (current.companies.size <= 1) {
                return@update current.copy(snackbarMessage = "Cannot delete the only active firm.")
            }
            if (index !in current.companies.indices) return@update current
            val target = current.companies[index]
            if (index == 0 || target.id == 0) {
                return@update current.copy(snackbarMessage = "Primary default firm cannot be deleted.")
            }
            if (index == current.companyIndex) {
                return@update current.copy(snackbarMessage = "Switch to another firm before deleting ${target.name}.")
            }
            val nextList = current.companies.filterIndexed { idx, _ -> idx != index }
            val nextIdx = current.companyIndex.let { if (index < it) it - 1 else it }.coerceIn(0, nextList.lastIndex)
            val activeCompId = nextList.getOrNull(nextIdx)?.id ?: 0
            persistCompanies(nextList)
            profilePrefs.edit()
                .putInt("active_company_index", nextIdx)
                .putInt("active_company_id", activeCompId)
                .apply()
            deletedCompanyId = target.id
            deletedFirmKey = "local_${target.id}"
            current.copy(
                companies = nextList,
                companyIndex = nextIdx,
                snackbarMessage = "Removed firm ${target.name}"
            )
        }
        val purgeCompanyId = deletedCompanyId
        val purgeFirmKey = deletedFirmKey
        if (purgeCompanyId != null && purgeFirmKey != null) {
            purgeScopedProfilePrefs(purgeFirmKey)
            com.example.ui.screens.settings.SettingsPrefsStore.clearFirmScope(getApplication(), purgeFirmKey)
            com.example.util.BillScanAliasStore.clearAliases(getApplication(), purgeFirmKey)
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    repository.deleteAllDataForCompany(purgeCompanyId, purgeFirmKey)
                }
            }
        }
    }

    private fun loadMergedSettingsPref(prefKey: String, extraSubKey: String): org.json.JSONObject {
        return com.example.ui.screens.settings.SettingsPrefsStore.loadMergedJson(
            context = getApplication(),
            key = prefKey,
            firmSettings = uiState.value.activeFirmSettings,
            extraSubKey = extraSubKey
        )
    }

    fun exportFirmBackupJson(passphrase: String = "") {
        if (!checkPermission("settings.manage")) return
        val passChars = passphrase.trim().takeIf { it.isNotEmpty() }?.toCharArray()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val state = uiState.value
                val res = com.example.util.LocalBackupManager.exportFirmBackupJson(
                    context = getApplication(),
                    dao = database.buildXDao(),
                    companyId = state.activeCompany.id,
                    firmKey = state.activeFirmSettings.firmKey,
                    firmName = state.activeCompany.name,
                    passphrase = passChars
                )
                res.onSuccess { (savedLocation, count) ->
                    val encLabel = if (passChars != null) "Encrypted backup" else "Backup"
                    val locationLabel = if (savedLocation.contains("/")) savedLocation else "Downloads/$savedLocation"
                    showMessage("$encLabel saved to $locationLabel ($count records)")
                }.onFailure { err ->
                    showMessage("Backup failed: ${err.message ?: "error"}")
                }
            } finally {
                passChars?.fill('\u0000')
            }
        }
    }

    fun restoreFirmSettingsFromBackupBytes(rawBytes: ByteArray, passphrase: String = "") {
        if (!checkPermission("settings.manage")) return
        val passChars = passphrase.trim().takeIf { it.isNotEmpty() }?.toCharArray()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val state = uiState.value
                val res = com.example.util.LocalBackupManager.restoreFirmSettingsFromBackupBytes(
                    context = getApplication(),
                    dao = database.buildXDao(),
                    companyId = state.activeCompany.id,
                    firmKey = state.activeFirmSettings.firmKey,
                    rawBytes = rawBytes,
                    passphrase = passChars
                )
                res.onSuccess { restoredCount ->
                    refreshActiveFirmKey()
                    showMessage("Restored $restoredCount setting group(s) from backup")
                }.onFailure { err ->
                    showMessage("Restore failed: ${err.message ?: "invalid backup file"}")
                }
            } finally {
                passChars?.fill('\u0000')
            }
        }
    }

    fun restoreFirmSettingsFromBackupJson(rawJson: String) {
        if (!checkPermission("settings.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val res = com.example.util.LocalBackupManager.restoreFirmSettingsFromBackupJson(
                context = getApplication(),
                dao = database.buildXDao(),
                companyId = state.activeCompany.id,
                firmKey = state.activeFirmSettings.firmKey,
                rawJson = rawJson
            )
            res.onSuccess { restoredCount ->
                refreshActiveFirmKey()
                showMessage("Restored $restoredCount setting group(s) from backup")
            }.onFailure { err ->
                showMessage("Restore failed: ${err.message ?: "invalid backup file"}")
            }
        }
    }

    fun exportTallyXml(fromDate: String, toDate: String, scope: String) {
        if (!checkPermission("reports.view")) return
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val res = com.example.util.LocalBackupManager.exportTallyXml(
                context = getApplication(),
                dao = database.buildXDao(),
                companyId = state.activeCompany.id,
                firmName = state.activeCompany.name,
                fromDate = fromDate,
                toDate = toDate,
                scope = scope
            )
            res.onSuccess { (fileName, count) ->
                showMessage("Tally XML saved to Downloads/$fileName ($count records)")
            }.onFailure { err ->
                showMessage("Tally XML export failed: ${err.message ?: "error"}")
            }
        }
    }

    fun exportMasterExcelCsv(fromDate: String, toDate: String, scope: String) {
        if (!checkPermission("reports.view")) return
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val res = com.example.util.LocalBackupManager.exportMasterExcelCsv(
                context = getApplication(),
                dao = database.buildXDao(),
                companyId = state.activeCompany.id,
                firmName = state.activeCompany.name,
                fromDate = fromDate,
                toDate = toDate,
                scope = scope
            )
            res.onSuccess { (fileName, count) ->
                showMessage("Excel CSV saved to Downloads/$fileName ($count rows)")
            }.onFailure { err ->
                showMessage("Excel export failed: ${err.message ?: "error"}")
            }
        }
    }

    fun addCompanyProfile(name: String, gstin: String, phone: String) {
        if (!checkPermission("settings.manage")) return
        if (lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
            controls.update {
                it.copy(snackbarMessage = "Paired with Windows Host: create new firms on Windows PC, then sync to switch firms.")
            }
            return
        }
        var createdCompany: CompanyProfile? = null
        controls.update { current ->
            val nextId = allocateNextLocalCompanyId(current.companies)
            val created = CompanyProfile(
                id = nextId,
                name = name.trim(),
                email = "",
                planBadge = "LOCAL",
                phone = phone.trim(),
                gstin = gstin.trim(),
                state = current.companies.firstOrNull()?.state ?: "West Bengal (19)"
            )
            createdCompany = created
            val nextList = current.companies + created
            persistCompanies(nextList)
            profilePrefs.edit()
                .putInt("active_company_index", nextList.lastIndex)
                .putInt("active_company_id", created.id)
                .apply()
            repository.setActiveCompanyId(created.id)
            refreshActiveFirmKey()
            current.copy(
                companies = nextList,
                companyIndex = nextList.lastIndex,
                selectedPartyDetailId = null,
                editingPartyId = null,
                editingSaleVoucherId = null,
                selectedSaleInvoiceDetailId = null,
                editingPaymentVoucherId = null,
                selectedStockItemId = null,
                editingStockItemId = null,
                selectedLoyaltyPartyId = null,
                editingStaffId = null,
                editingAccountantId = null,
                isAddingNewCompany = false,
                partySearchQuery = "",
                partyFilter = PartyFilter.ALL,
                selectedPartyGroup = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
                dashboardSearchQuery = "",
                dashboardSearchActive = false,
                showQuickCreate = false,
                showAddPartySheet = false,
                showEditPartySheet = false,
                activeVoucherCreateType = null,
                showAddStockSheet = false,
                snackbarMessage = "Firm '${created.name}' added & activated"
            )
        }
        reloadFirmScopedControls(activeFirmKeyFlow.value)
        createdCompany?.let { created ->
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    repository.saveFirmProfile(
                        name = created.name,
                        gstin = created.gstin,
                        phone = created.phone,
                        email = created.email,
                        address = created.fullAddress,
                        state = created.state,
                        pan = created.pan,
                        city = created.city,
                        pincode = created.pincode,
                        businessType = created.businessType,
                        businessCategory = created.businessCategory
                    )
                }
            }
        }
    }

    fun syncLoyaltyFromSettings(enabled: Boolean, accrualPercent: Double, pointValueInr: Double) {
        controls.update { current ->
            val safeAccrual = accrualPercent.coerceIn(0.1, 25.0)
            val safeValue = pointValueInr.coerceIn(0.5, 100.0)
            persistLoyaltyState(enabled, safeAccrual, safeValue, current.loyaltyOverrides)
            current.copy(
                loyaltyEngineEnabled = enabled,
                loyaltyAccrualPercent = safeAccrual,
                loyaltyPointValueInr = safeValue
            )
        }
    }

    fun openSalesDocList(mode: SalesDocMode) {
        controls.update {
            it.copy(
                activeSalesDocMode = mode,
                currentScreen = when (mode) {
                    SalesDocMode.ESTIMATE -> AppScreen.ESTIMATE_LIST
                    SalesDocMode.PURCHASE, SalesDocMode.PURCHASE_ORDER, SalesDocMode.DEBIT_NOTE -> AppScreen.PURCHASE_LIST
                    else -> AppScreen.SALE_LIST
                },
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openStockSection(section: StockSection) {
        controls.update {
            it.copy(
                currentScreen = when (section) {
                    StockSection.ITEM_STATUS -> AppScreen.ITEM_STATUS
                    StockSection.STOCK_ADJUSTMENT -> AppScreen.STOCK_ADJUSTMENT_HISTORY
                    StockSection.SERIAL_IMEI -> AppScreen.SERIAL_IMEI_REGISTER
                    else -> AppScreen.STOCK_ITEMS
                },
                selectedStockSection = section,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openItemMaster() {
        controls.update {
            it.copy(
                currentScreen = AppScreen.ITEM_MASTER,
                selectedStockSection = StockSection.ITEM_AND_STOCK,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun toggleItemActiveStatus(item: StockItemEntity) {
        if (!checkPermission("items.edit")) return
        val nextActive = !item.isActive && (item.id in controls.value.inactiveItemIds || !item.isActive)
        val targetActive = if (item.id in controls.value.inactiveItemIds) true else !item.isActive
        controls.update { current ->
            val updated = if (targetActive) {
                current.inactiveItemIds - item.id
            } else {
                current.inactiveItemIds + item.id
            }
            persistInactiveItemIds(updated)
            current.copy(
                inactiveItemIds = updated,
                snackbarMessage = if (targetActive) {
                    "${item.name} activated for billing"
                } else {
                    "${item.name} deactivated from billing"
                }
            )
        }
        viewModelScope.launch {
            runCatching {
                repository.bulkUpdateStockItems(listOf(item.copy(isActive = targetActive)))
            }
        }
    }

    fun activateAllItems() {
        if (!checkPermission("items.edit")) return
        val toActivate = uiState.value.stockItems.filter { !it.isActive || it.id in controls.value.inactiveItemIds }
        controls.update { current ->
            persistInactiveItemIds(emptySet())
            current.copy(
                inactiveItemIds = emptySet(),
                snackbarMessage = "All items activated for billing"
            )
        }
        viewModelScope.launch {
            if (toActivate.isNotEmpty()) {
                runCatching { repository.bulkUpdateStockItems(toActivate.map { it.copy(isActive = true) }) }
            }
        }
    }

    fun deactivateSelectedItems(itemIds: Set<Long>) {
        if (!checkPermission("items.edit")) return
        if (itemIds.isEmpty()) return
        val toDeactivate = uiState.value.stockItems.filter { it.id in itemIds }
        controls.update { current ->
            val updated = current.inactiveItemIds + itemIds
            persistInactiveItemIds(updated)
            current.copy(
                inactiveItemIds = updated,
                snackbarMessage = "${itemIds.size} item(s) deactivated from billing"
            )
        }
        viewModelScope.launch {
            if (toDeactivate.isNotEmpty()) {
                runCatching { repository.bulkUpdateStockItems(toDeactivate.map { it.copy(isActive = false) }) }
            }
        }
    }

    fun openAddItemScreen(
        asService: Boolean = false,
        editingItemId: Long? = null
    ) {
        if (editingItemId == null && loadMergedSettingsPref("general_taxes_settings", "taxSettings").optBoolean("blockNewItems", false)) {
            showMessage("Creating new items is blocked by firm settings.")
            return
        }
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.ADD_ITEM_SERVICE) {
                current.returnScreenFromAddItem
            } else {
                current.currentScreen
            }
            current.copy(
                currentScreen = AppScreen.ADD_ITEM_SERVICE,
                addItemStartAsService = asService,
                editingStockItemId = editingItemId,
                returnScreenFromAddItem = returnTarget,
                showAddStockSheet = false,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromAddItem() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromAddItem,
                editingStockItemId = null
            )
        }
    }

    fun openItemDetails(itemId: Long? = null) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.ITEM_DETAILS ||
                current.currentScreen == AppScreen.ADJUST_STOCK_LEDGER
            ) {
                current.returnScreenFromItemDetails
            } else {
                current.currentScreen
            }
            current.copy(
                currentScreen = AppScreen.ITEM_DETAILS,
                selectedStockSection = StockSection.ITEM_AND_STOCK,
                selectedStockItemId = itemId ?: current.selectedStockItemId,
                returnScreenFromItemDetails = returnTarget,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun selectDetailStockItem(itemId: Long) {
        controls.update { it.copy(selectedStockItemId = itemId) }
    }

    fun navigateBackFromItemDetails() {
        controls.update { current ->
            current.copy(currentScreen = current.returnScreenFromItemDetails)
        }
    }

    fun openAdjustStockLedger(itemId: Long? = null) {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.ADJUST_STOCK_LEDGER) {
                current.returnScreenFromAdjustStock
            } else {
                current.currentScreen
            }
            current.copy(
                currentScreen = AppScreen.ADJUST_STOCK_LEDGER,
                selectedStockItemId = itemId ?: current.selectedStockItemId,
                returnScreenFromAdjustStock = returnTarget,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromAdjustStock() {
        controls.update { current ->
            current.copy(currentScreen = current.returnScreenFromAdjustStock)
        }
    }

    fun navigateBackToDashboard() {
        controls.update {
            it.copy(
                currentScreen = AppScreen.DASHBOARD,
                selectedPartyDetailId = null,
                editingSaleVoucherId = null,
                showEditPartySheet = false,
                showQuickCreate = false
            )
        }
    }

    fun openPartyDetailsPage(partyId: Long) {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.PARTY_DETAILS) {
                current.returnScreenFromPartyDetails
            } else {
                current.currentScreen
            }
            current.copy(
                selectedPartyDetailId = partyId,
                returnScreenFromPartyDetails = returnTarget,
                currentScreen = AppScreen.PARTY_DETAILS,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openPartyDetailsForVoucher(voucher: VoucherEntity) {
        val snap = repoSnapshot.value
        val matchedParty = snap.partyById[voucher.partyId]
            ?: snap.parties.firstOrNull { it.name.equals(voucher.partyName.trim(), ignoreCase = true) }
        if (matchedParty != null) {
            openPartyDetailsPage(matchedParty.id)
        } else {
            controls.update {
                it.copy(
                    currentScreen = AppScreen.ALL_PARTIES,
                    snackbarMessage = "Party ledger not found for ${voucher.partyName}"
                )
            }
        }
    }

    fun navigateBackToParties() {
        controls.update {
            it.copy(
                currentScreen = it.returnScreenFromPartyDetails,
                showEditPartySheet = false
            )
        }
    }

    fun openAddNewPartyScreen() {
        if (loadMergedSettingsPref("general_taxes_settings", "taxSettings").optBoolean("blockNewParties", false)) {
            showMessage("Creating new parties is blocked by firm settings.")
            return
        }
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.ADD_NEW_PARTY) {
                current.returnScreenFromAddParty
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromAddParty = returnTarget,
                editingPartyId = null,
                currentScreen = AppScreen.ADD_NEW_PARTY,
                showAddPartySheet = false,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openEditPartyScreen(partyId: Long) {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.ADD_NEW_PARTY) {
                current.returnScreenFromAddParty
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromAddParty = returnTarget,
                editingPartyId = partyId,
                currentScreen = AppScreen.ADD_NEW_PARTY,
                showAddPartySheet = false,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromAddParty() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromAddParty,
                editingPartyId = null,
                showAddPartySheet = false
            )
        }
    }

    fun openSaleInvoiceDetail(voucherId: Long, mode: SalesDocMode? = null) {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.SALE_INVOICE_DETAIL) {
                current.returnScreenFromInvoiceDetail
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromInvoiceDetail = returnTarget,
                activeSalesDocMode = mode ?: current.activeSalesDocMode,
                selectedSaleInvoiceDetailId = voucherId,
                currentScreen = AppScreen.SALE_INVOICE_DETAIL,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromSaleInvoiceDetail() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromInvoiceDetail
            )
        }
    }

    fun openEstimateDetail(voucherId: Long) {
        controls.update { current ->
            val returnTarget = if (current.currentScreen == AppScreen.ESTIMATE_DETAIL) {
                current.returnScreenFromInvoiceDetail
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromInvoiceDetail = returnTarget,
                activeSalesDocMode = SalesDocMode.ESTIMATE,
                selectedSaleInvoiceDetailId = voucherId,
                currentScreen = AppScreen.ESTIMATE_DETAIL,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromEstimateDetail() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromInvoiceDetail
            )
        }
    }

    fun openCreateSaleScreen(
        partyId: Long? = null,
        existingVoucherId: Long? = null,
        mode: SalesDocMode? = null
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.CREATE_SALE ||
                current.currentScreen == AppScreen.NEW_SALE_VOUCHER ||
                current.currentScreen == AppScreen.EDIT_ESTIMATE ||
                current.currentScreen == AppScreen.NEW_ESTIMATE_VOUCHER
            ) {
                current.returnScreenFromCreateSale
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromCreateSale = returnTarget,
                activeSalesDocMode = mode ?: current.activeSalesDocMode,
                selectedPartyDetailId = partyId ?: current.selectedPartyDetailId,
                editingSaleVoucherId = existingVoucherId,
                currentScreen = AppScreen.CREATE_SALE,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openEditEstimateScreen(
        partyId: Long? = null,
        existingVoucherId: Long? = null
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.CREATE_SALE ||
                current.currentScreen == AppScreen.NEW_SALE_VOUCHER ||
                current.currentScreen == AppScreen.EDIT_ESTIMATE ||
                current.currentScreen == AppScreen.NEW_ESTIMATE_VOUCHER
            ) {
                current.returnScreenFromCreateSale
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromCreateSale = returnTarget,
                activeSalesDocMode = SalesDocMode.ESTIMATE,
                selectedPartyDetailId = partyId ?: current.selectedPartyDetailId,
                editingSaleVoucherId = existingVoucherId,
                currentScreen = AppScreen.EDIT_ESTIMATE,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openNewSaleVoucherScreen(
        partyId: Long? = null,
        mode: SalesDocMode = SalesDocMode.SALE
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.CREATE_SALE ||
                current.currentScreen == AppScreen.NEW_SALE_VOUCHER ||
                current.currentScreen == AppScreen.EDIT_ESTIMATE ||
                current.currentScreen == AppScreen.NEW_ESTIMATE_VOUCHER ||
                current.currentScreen == AppScreen.NEW_PURCHASE_VOUCHER
            ) {
                current.returnScreenFromCreateSale
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromCreateSale = returnTarget,
                activeSalesDocMode = mode,
                selectedPartyDetailId = partyId ?: current.selectedPartyDetailId,
                editingSaleVoucherId = null,
                currentScreen = AppScreen.NEW_SALE_VOUCHER,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openNewEstimateVoucherScreen(partyId: Long? = null) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.CREATE_SALE ||
                current.currentScreen == AppScreen.NEW_SALE_VOUCHER ||
                current.currentScreen == AppScreen.EDIT_ESTIMATE ||
                current.currentScreen == AppScreen.NEW_ESTIMATE_VOUCHER ||
                current.currentScreen == AppScreen.NEW_PURCHASE_VOUCHER
            ) {
                current.returnScreenFromCreateSale
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromCreateSale = returnTarget,
                selectedPartyDetailId = partyId ?: current.selectedPartyDetailId,
                editingSaleVoucherId = null,
                currentScreen = AppScreen.NEW_ESTIMATE_VOUCHER,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openNewPurchaseVoucherScreen(
        partyId: Long? = null,
        mode: SalesDocMode = SalesDocMode.PURCHASE
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.CREATE_SALE ||
                current.currentScreen == AppScreen.NEW_SALE_VOUCHER ||
                current.currentScreen == AppScreen.NEW_PURCHASE_VOUCHER
            ) {
                current.returnScreenFromCreateSale
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromCreateSale = returnTarget,
                activeSalesDocMode = mode,
                selectedPartyDetailId = partyId ?: current.selectedPartyDetailId,
                editingSaleVoucherId = null,
                currentScreen = AppScreen.NEW_PURCHASE_VOUCHER,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromCreateSale() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromCreateSale,
                editingSaleVoucherId = null
            )
        }
    }

    fun openRecordPaymentInScreen(
        partyId: Long? = null,
        existingVoucherId: Long? = null
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.RECORD_PAYMENT_IN ||
                current.currentScreen == AppScreen.RECORD_PAYMENT_OUT
            ) {
                current.returnScreenFromPaymentIn
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromPaymentIn = returnTarget,
                selectedPartyDetailId = if (partyId == null && existingVoucherId == null) {
                    null
                } else {
                    partyId ?: current.selectedPartyDetailId
                },
                editingPaymentVoucherId = existingVoucherId,
                currentScreen = AppScreen.RECORD_PAYMENT_IN,
                activeVoucherCreateType = null,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun openRecordPaymentOutScreen(
        partyId: Long? = null,
        existingVoucherId: Long? = null
    ) {
        controls.update { current ->
            val returnTarget = if (
                current.currentScreen == AppScreen.RECORD_PAYMENT_IN ||
                current.currentScreen == AppScreen.RECORD_PAYMENT_OUT
            ) {
                current.returnScreenFromPaymentIn
            } else {
                current.currentScreen
            }
            current.copy(
                returnScreenFromPaymentIn = returnTarget,
                selectedPartyDetailId = if (partyId == null && existingVoucherId == null) {
                    null
                } else {
                    partyId ?: current.selectedPartyDetailId
                },
                editingPaymentVoucherId = existingVoucherId,
                currentScreen = AppScreen.RECORD_PAYMENT_OUT,
                activeVoucherCreateType = null,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromPaymentIn() {
        controls.update { current ->
            current.copy(
                currentScreen = current.returnScreenFromPaymentIn,
                editingPaymentVoucherId = null
            )
        }
    }

    fun switchCompany() {
        val current = controls.value
        val nextIndex = (current.companyIndex + 1) % current.companies.size.coerceAtLeast(1)
        switchCompanyByIndex(nextIndex)
    }

    fun saveCompanyProfile(updated: CompanyProfile, navigateBackAfter: Boolean = true) {
        if (!checkPermission("settings.manage")) return
        val wasAddingNew = controls.value.isAddingNewCompany
        if (wasAddingNew && lanSyncManager.tokenStore.isPairedAndAuthenticated()) {
            controls.update {
                it.copy(snackbarMessage = "Paired with Windows Host: create new firms on Windows PC, then sync to switch firms.")
            }
            return
        }
        controls.update { current ->
            if (current.isAddingNewCompany) {
                val nextId = allocateNextLocalCompanyId(current.companies)
                val created = updated.copy(
                    id = nextId,
                    planBadge = updated.planBadge.ifBlank { "PRO" }
                )
                val nextList = current.companies + created
                persistCompanies(nextList)
                profilePrefs.edit()
                    .putInt("active_company_index", nextList.lastIndex)
                    .putInt("active_company_id", created.id)
                    .apply()
                repository.setActiveCompanyId(created.id)
                current.copy(
                    companies = nextList,
                    companyIndex = nextList.lastIndex,
                    selectedPartyDetailId = null,
                    editingPartyId = null,
                    editingSaleVoucherId = null,
                    selectedSaleInvoiceDetailId = null,
                    editingPaymentVoucherId = null,
                    selectedStockItemId = null,
                    editingStockItemId = null,
                    selectedLoyaltyPartyId = null,
                    editingStaffId = null,
                    editingAccountantId = null,
                    isAddingNewCompany = false,
                    partySearchQuery = "",
                    partyFilter = PartyFilter.ALL,
                    selectedPartyGroup = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
                    dashboardSearchQuery = "",
                    dashboardSearchActive = false,
                    showQuickCreate = false,
                    showAddPartySheet = false,
                    showEditPartySheet = false,
                    activeVoucherCreateType = null,
                    showAddStockSheet = false,
                    currentScreen = if (navigateBackAfter) current.returnScreenFromBusinessProfile else current.currentScreen,
                    snackbarMessage = "${created.name} added & activated"
                )
            } else {
                val idx = current.companyIndex % current.companies.size
                val nextList = current.companies.toMutableList()
                nextList[idx] = updated.copy(id = current.companies[idx].id)
                persistCompanies(nextList)
                current.copy(
                    companies = nextList,
                    currentScreen = if (navigateBackAfter) current.returnScreenFromBusinessProfile else current.currentScreen,
                    snackbarMessage = "${updated.name} profile details saved"
                )
            }
        }
        refreshActiveFirmKey()
        if (wasAddingNew) {
            reloadFirmScopedControls(activeFirmKeyFlow.value)
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.saveFirmProfile(
                    name = updated.name,
                    gstin = updated.gstin,
                    phone = updated.phone,
                    email = updated.email,
                    address = updated.fullAddress,
                    state = updated.state,
                    pan = updated.pan,
                    city = updated.city,
                    pincode = updated.pincode,
                    businessType = updated.businessType,
                    businessCategory = updated.businessCategory
                )
            }.onFailure { err ->
                controls.update { it.copy(snackbarMessage = err.message ?: "Failed to sync company profile") }
            }
        }
    }

    fun updateCompanyBankAccounts(bankAccounts: List<BankAccountProfile>, feedbackMessage: String? = null) {
        if (!checkPermission("settings.manage")) return
        controls.update { current ->
            val idx = current.companyIndex % current.companies.size
            val nextList = current.companies.toMutableList()
            nextList[idx] = nextList[idx].copy(bankAccounts = bankAccounts)
            persistCompanies(nextList)
            current.copy(
                companies = nextList,
                snackbarMessage = feedbackMessage ?: current.snackbarMessage
            )
        }
        // Mirror bank account changes into Room + Live Sync Outbox (Windows Host / Cloud API parity)
        viewModelScope.launch(Dispatchers.IO) {
            val cid = repository.currentCompanyId()
            val existingRoomBanks = database.buildXDao().observeBankAccountsByCompany(cid).first()
            val matchedRoomIds = mutableSetOf<Long>()
            bankAccounts.forEach { prof ->
                val matched = existingRoomBanks.firstOrNull { b ->
                    b.id == prof.id ||
                        (prof.accountNumber.isNotBlank() && b.accountNumber.equals(prof.accountNumber, ignoreCase = true))
                }
                if (matched != null) matchedRoomIds.add(matched.id)
                repository.saveBankAccount(
                    existing = matched,
                    accountHolderName = prof.accountHolderName.ifBlank { prof.bankName },
                    bankName = prof.bankName,
                    accountType = prof.accountType.ifBlank { "Current Account" },
                    accountNumber = prof.accountNumber,
                    ifscCode = prof.ifscCode,
                    branchName = prof.branchName,
                    openingBalance = prof.openingBalance,
                    asOfDate = prof.asOfDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
                    upiId = prof.upiId,
                    isPrimary = prof.isPrimary
                )
            }
            existingRoomBanks.filter { it.id !in matchedRoomIds && !it.isDeleted }.forEach { removed ->
                repository.deleteBankAccount(removed)
            }
        }
    }

    fun setUserManagementEnabled(enabled: Boolean) {
        val role = uiState.value.activeFirmRole.uppercase(Locale.US)
        val isOwnerOrAdmin = role == "OWNER" || role == "SUPER_ADMIN" || role == "ADMIN"
        if (!isOwnerOrAdmin || !checkPermission("staff.manage")) {
            showMessage("Only Owner / Admin can change Users & Staff Management status")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getFirmSettingsSync(activeFirmKeyFlow.value)
            repository.saveFirmSettings(
                current.copy(
                    userManagementEnabled = enabled,
                    userFilterEnabled = if (enabled) current.userFilterEnabled else false
                )
            )
            showMessage(
                if (enabled) "Users & Staff Management turned ON"
                else "Users & Staff Management turned OFF (existing staff records preserved)"
            )
        }
    }

    fun setUserFilterEnabled(enabled: Boolean) {
        val role = uiState.value.activeFirmRole.uppercase(Locale.US)
        val isOwnerOrAdmin = role == "OWNER" || role == "SUPER_ADMIN" || role == "ADMIN"
        if (!isOwnerOrAdmin || !checkPermission("staff.manage")) {
            showMessage("Only Owner / Admin can change User Filter setting")
            return
        }
        if (enabled && !uiState.value.activeFirmSettings.userManagementEnabled) {
            showMessage("Turn ON Users & Staff Management before enabling User Filter")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val current = repository.getFirmSettingsSync(activeFirmKeyFlow.value)
            repository.saveFirmSettings(current.copy(userFilterEnabled = enabled))
            showMessage(if (enabled) "User-wise filter enabled" else "User-wise filter disabled")
        }
    }

    fun openAddStaffScreen(editingStaffId: Long? = null) {
        if (!uiState.value.activeFirmSettings.userManagementEnabled) {
            showMessage("Users & Staff Management is OFF. Turn it ON to add or edit staff.")
            return
        }
        if (!checkPermission("staff.manage")) return
        controls.update {
            it.copy(
                currentScreen = AppScreen.ADD_STAFF_USER,
                editingStaffId = editingStaffId,
                showQuickCreate = false
            )
        }
    }

    fun navigateBackFromAddStaff() {
        controls.update {
            it.copy(
                currentScreen = AppScreen.USERS,
                editingStaffId = null
            )
        }
    }

    fun saveStaffMember(
        member: StaffMember,
        permissionCount: Int? = null,
        navigateBackToUsers: Boolean = false
    ) {
        if (!uiState.value.activeFirmSettings.userManagementEnabled) {
            showMessage("Users & Staff Management is OFF. Turn it ON to save staff changes.")
            return
        }
        if (!checkPermission("staff.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val existingRoom = database.buildXDao().getStaffById(member.id)
                val permsJson = if (member.grantedPermissionIds.isNotEmpty()) {
                    org.json.JSONObject().apply {
                        member.grantedPermissionIds.forEach { permKey -> put(permKey, true) }
                    }.toString()
                } else {
                    existingRoom?.permissionsJson ?: ""
                }
                repository.saveStaffMember(
                    existing = existingRoom,
                    name = member.name,
                    phone = member.phone,
                    email = member.emailOrOrg,
                    role = member.role,
                    status = if (member.isSuspended) "SUSPENDED" else "ACTIVE",
                    permissionsJson = permsJson
                )
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to save staff member")
            }
        }
        controls.update { current ->
            val exists = current.staffMembers.any { it.id == member.id }
            val nextList = if (exists) {
                current.staffMembers.map { if (it.id == member.id) member else it }
            } else {
                listOf(member) + current.staffMembers
            }
            persistStaffMembers(nextList)
            val msg = when {
                permissionCount != null && !exists ->
                    "${member.name} registered with $permissionCount active permissions"
                permissionCount != null && exists ->
                    "${member.name} updated ($permissionCount active permissions)"
                exists -> "${member.name} updated"
                else -> "${member.name} added to Staff"
            }
            current.copy(
                staffMembers = nextList,
                currentScreen = if (navigateBackToUsers) AppScreen.USERS else current.currentScreen,
                editingStaffId = if (navigateBackToUsers) null else current.editingStaffId,
                snackbarMessage = msg
            )
        }
    }

    fun toggleStaffSuspend(member: StaffMember) {
        if (!uiState.value.activeFirmSettings.userManagementEnabled) {
            showMessage("Users & Staff Management is OFF. Turn it ON to update staff status.")
            return
        }
        if (!checkPermission("staff.manage")) return
        val nextSuspended = !member.isSuspended
        viewModelScope.launch(Dispatchers.IO) {
            val existingRoom = database.buildXDao().getStaffById(member.id)
            val permsJson = if (member.grantedPermissionIds.isNotEmpty()) {
                org.json.JSONObject().apply {
                    member.grantedPermissionIds.forEach { permKey -> put(permKey, true) }
                }.toString()
            } else {
                existingRoom?.permissionsJson ?: ""
            }
            repository.saveStaffMember(
                existing = existingRoom,
                name = member.name,
                phone = member.phone,
                email = member.emailOrOrg,
                role = member.role,
                status = if (nextSuspended) "SUSPENDED" else "ACTIVE",
                permissionsJson = permsJson
            )
        }
        val updated = member.copy(
            isSuspended = nextSuspended,
            statusBadge = if (nextSuspended) "Locked" else if (member.isExternalAuditor) "Active • DSC Ready" else if (member.isVerified) "Active • Verified" else "Active",
            revocationReason = if (nextSuspended) "Manually Suspended by Admin" else "",
            revokedOn = if (nextSuspended) "${DateAndSeriesUtils.todayIsoDate()} by Admin" else ""
        )
        controls.update { current ->
            val nextList = current.staffMembers.map { if (it.id == member.id) updated else it }
            persistStaffMembers(nextList)
            current.copy(
                staffMembers = nextList,
                snackbarMessage = if (nextSuspended) "${member.name} suspended" else "${member.name} reactivated"
            )
        }
    }

    fun deleteStaffMember(member: StaffMember) {
        if (!uiState.value.activeFirmSettings.userManagementEnabled) {
            showMessage("Users & Staff Management is OFF. Turn it ON to remove staff.")
            return
        }
        if (!checkPermission("staff.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            database.buildXDao().getStaffById(member.id)?.let { repository.deleteStaffMember(it) }
        }
        controls.update { current ->
            val nextList = current.staffMembers.filterNot { it.id == member.id }
            persistStaffMembers(nextList)
            current.copy(
                staffMembers = nextList,
                snackbarMessage = "${member.name} removed from Staff"
            )
        }
    }

    fun deactivateParty(party: PartyEntity) {
        if (!checkPermission("parties.edit")) return
        val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        controls.update { current ->
            val updated = current.inactivePartyDates + (party.id to today)
            persistInactivePartyDates(updated)
            current.copy(
                inactivePartyDates = updated,
                snackbarMessage = "${party.name} deactivated and archived"
            )
        }
        viewModelScope.launch {
            runCatching { repository.setPartyActiveStatus(party, isActive = false) }
        }
    }

    fun activateParty(party: PartyEntity) {
        if (!checkPermission("parties.edit")) return
        controls.update { current ->
            val updated = current.inactivePartyDates - party.id
            persistInactivePartyDates(updated)
            current.copy(
                inactivePartyDates = updated,
                snackbarMessage = "${party.name} reactivated for billing workflows"
            )
        }
        viewModelScope.launch {
            runCatching { repository.setPartyActiveStatus(party, isActive = true) }
        }
    }

    private fun loadPersistedInactivePartyDates(firmKey: String = activeFirmKeyFlow.value): Map<Long, String> {
        val raw = getScopedProfilePrefString("inactive_party_dates_json", firmKey) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val result = linkedMapOf<Long, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                result[id] = obj.optString(key, "14 Oct 2026")
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun persistInactivePartyDates(map: Map<Long, String>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val obj = org.json.JSONObject()
            map.forEach { (id, dateStr) ->
                obj.put(id.toString(), dateStr)
            }
            putScopedProfilePrefString("inactive_party_dates_json", obj.toString(), firmKey)
        }
    }

    fun assignItemBarcode(itemId: Long, barcode: String) {
        if (!checkPermission("items.edit")) return
        val cleaned = barcode.trim()
        if (cleaned.isEmpty()) return
        val stockList = uiState.value.stockItems
        val roomDup = stockList.firstOrNull { it.id != itemId && it.barcode.equals(cleaned, ignoreCase = true) }
        val prefDup = controls.value.itemBarcodes.entries.firstOrNull { it.key != itemId && it.value.equals(cleaned, ignoreCase = true) }
        if (roomDup != null || prefDup != null) {
            showMessage("Barcode $cleaned is already assigned to another item")
            return
        }
        val targetItem = stockList.firstOrNull { it.id == itemId }
        if (targetItem != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.bulkUpdateStockItems(listOf(targetItem.copy(barcode = cleaned)))
            }
        }
        controls.update { current ->
            val updated = current.itemBarcodes + (itemId to cleaned)
            persistItemBarcodes(updated)
            current.copy(
                itemBarcodes = updated,
                snackbarMessage = "Barcode $cleaned saved to Item Master"
            )
        }
    }

    fun bulkGenerateMissingBarcodes(itemIds: List<Long>) {
        if (!checkPermission("items.edit")) return
        if (itemIds.isEmpty()) return
        val stockList = uiState.value.stockItems
        val byId = stockList.associateBy { it.id }
        val updated = controls.value.itemBarcodes.toMutableMap()
        val usedCodes = (updated.values + stockList.map { it.barcode }.filter { it.isNotBlank() }).toMutableSet()
        val toPersistInRoom = mutableListOf<StockItemEntity>()
        var generatedCount = 0
        itemIds.forEach { id ->
            val item = byId[id]
            val existingCode = item?.barcode?.trim().orEmpty().ifBlank { updated[id].orEmpty().trim() }
            if (existingCode.isBlank()) {
                val code = BarcodeLabelUtils.generateIndianEan13(usedCodes)
                updated[id] = code
                usedCodes.add(code)
                if (item != null) toPersistInRoom.add(item.copy(barcode = code))
                generatedCount++
            }
        }
        if (generatedCount == 0) {
            showMessage("Selected items already have barcodes")
            return
        }
        if (toPersistInRoom.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.bulkUpdateStockItems(toPersistInRoom)
            }
        }
        controls.update { current ->
            persistItemBarcodes(updated)
            current.copy(
                itemBarcodes = updated,
                snackbarMessage = "Generated $generatedCount unique Indian EAN-13 barcode(s)"
            )
        }
    }

    private fun loadPersistedItemBarcodes(firmKey: String = activeFirmKeyFlow.value): Map<Long, String> {
        val raw = getScopedProfilePrefString("item_barcodes_json", firmKey) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val result = linkedMapOf<Long, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                val value = obj.optString(key, "").trim()
                if (value.isNotEmpty()) result[id] = value
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun persistItemBarcodes(map: Map<Long, String>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val obj = org.json.JSONObject()
            map.forEach { (id, code) ->
                obj.put(id.toString(), code)
            }
            putScopedProfilePrefString("item_barcodes_json", obj.toString(), firmKey)
        }
    }

    fun openAccountantAccess(returnTo: AppScreen? = null) {
        controls.update { current ->
            val targetReturn = returnTo ?: if (current.currentScreen == AppScreen.ACCOUNTANT_ACCESS) {
                current.returnScreenFromAccountantAccess
            } else {
                current.currentScreen
            }
            current.copy(
                currentScreen = AppScreen.ACCOUNTANT_ACCESS,
                returnScreenFromAccountantAccess = targetReturn,
                showQuickCreate = false,
                showEditPartySheet = false
            )
        }
    }

    fun navigateBackFromAccountantAccess() {
        controls.update {
            it.copy(
                currentScreen = it.returnScreenFromAccountantAccess,
                showEditPartySheet = false
            )
        }
    }

    fun openConfigureAccountant(existing: AccountantAccessRecord? = null) {
        controls.update {
            it.copy(
                currentScreen = AppScreen.CONFIGURE_ACCOUNTANT_ACCESS,
                editingAccountantId = existing?.id,
                showQuickCreate = false
            )
        }
    }

    fun navigateBackFromConfigureAccountant() {
        controls.update {
            it.copy(
                currentScreen = AppScreen.ACCOUNTANT_ACCESS,
                editingAccountantId = null
            )
        }
    }

    fun saveAccountantAccess(record: AccountantAccessRecord) {
        if (!checkPermission("staff.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val permsObj = org.json.JSONObject().apply {
                put("reports.view", true)
                put("accounting.view", true)
                record.permissions.forEach { permKey -> put(permKey, true) }
            }
            val existingRoom = repository.staffMembers.first().firstOrNull {
                it.role.equals("ACCOUNTANT", ignoreCase = true) &&
                    ((record.email.isNotBlank() && it.email.equals(record.email.trim(), ignoreCase = true)) ||
                        (record.phone.isNotBlank() && it.phone == record.phone.trim()) ||
                        it.name.equals(record.name.trim(), ignoreCase = true))
            }
            repository.saveStaffMember(
                existing = existingRoom,
                name = record.name,
                phone = record.phone,
                email = record.email,
                role = "ACCOUNTANT",
                status = if (record.isSuspended) "INACTIVE" else "ACTIVE",
                permissionsJson = permsObj.toString()
            )
        }
        controls.update { current ->
            val exists = current.accountants.any { it.id == record.id }
            val nextList = if (exists) {
                current.accountants.map { if (it.id == record.id) record else it }
            } else {
                listOf(record) + current.accountants
            }
            persistAccountants(nextList)
            current.copy(
                accountants = nextList,
                currentScreen = AppScreen.ACCOUNTANT_ACCESS,
                editingAccountantId = null,
                snackbarMessage = if (exists) {
                    "${record.name} access updated (${record.permissions.size} permissions)"
                } else {
                    "Access saved • Token ${record.activationToken} issued"
                }
            )
        }
    }

    fun toggleAccountantSuspend(record: AccountantAccessRecord) {
        if (!checkPermission("staff.manage")) return
        val nextSuspended = !record.isSuspended
        viewModelScope.launch(Dispatchers.IO) {
            val existingRoom = repository.staffMembers.first().firstOrNull {
                it.role.equals("ACCOUNTANT", ignoreCase = true) &&
                    ((record.email.isNotBlank() && it.email.equals(record.email.trim(), ignoreCase = true)) ||
                        it.name.equals(record.name.trim(), ignoreCase = true))
            }
            if (existingRoom != null) {
                repository.saveStaffMember(
                    existing = existingRoom,
                    name = existingRoom.name,
                    phone = existingRoom.phone,
                    email = existingRoom.email,
                    role = "ACCOUNTANT",
                    status = if (nextSuspended) "INACTIVE" else "ACTIVE",
                    permissionsJson = existingRoom.permissionsJson
                )
            }
        }
        controls.update { current ->
            val nextList = current.accountants.map {
                if (it.id == record.id) it.copy(isSuspended = nextSuspended) else it
            }
            persistAccountants(nextList)
            current.copy(
                accountants = nextList,
                snackbarMessage = if (nextSuspended) {
                    "${record.name} access suspended"
                } else {
                    "${record.name} access reactivated"
                }
            )
        }
    }

    fun deleteAccountantAccess(record: AccountantAccessRecord) {
        if (!checkPermission("staff.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val existingRoom = repository.staffMembers.first().firstOrNull {
                it.role.equals("ACCOUNTANT", ignoreCase = true) &&
                    ((record.email.isNotBlank() && it.email.equals(record.email.trim(), ignoreCase = true)) ||
                        it.name.equals(record.name.trim(), ignoreCase = true))
            }
            if (existingRoom != null) {
                repository.deleteStaffMember(existingRoom)
            }
        }
        controls.update { current ->
            val nextList = current.accountants.filterNot { it.id == record.id }
            persistAccountants(nextList)
            current.copy(
                accountants = nextList,
                snackbarMessage = "${record.name} access revoked"
            )
        }
    }

    private fun loadPersistedAccountants(firmKey: String = activeFirmKeyFlow.value): List<AccountantAccessRecord> {
        val raw = getScopedProfilePrefString("accountant_access_json", firmKey) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val result = mutableListOf<AccountantAccessRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val firms = mutableListOf<String>()
                obj.optJSONArray("assignedFirms")?.let { fArr ->
                    for (j in 0 until fArr.length()) {
                        val f = fArr.optString(j).trim()
                        if (f.isNotEmpty()) firms.add(f)
                    }
                }
                val perms = linkedSetOf<String>()
                obj.optJSONArray("permissions")?.let { pArr ->
                    for (j in 0 until pArr.length()) {
                        val p = pArr.optString(j).trim()
                        if (p.isNotEmpty()) perms.add(p)
                    }
                }
                result.add(
                    AccountantAccessRecord(
                        id = obj.optLong("id", System.currentTimeMillis() + i),
                        name = obj.optString("name", ""),
                        firmName = obj.optString("firmName", ""),
                        email = obj.optString("email", ""),
                        phone = obj.optString("phone", ""),
                        icaiMembershipNo = obj.optString("icaiMembershipNo", ""),
                        assignedFirms = firms,
                        permissions = perms,
                        auditNotes = obj.optString("auditNotes", ""),
                        activationToken = obj.optString("activationToken", "").let { stored ->
                            if (stored.startsWith("GCM:")) lanSyncManager.tokenStore.decryptString(stored).orEmpty()
                            else stored
                        },
                        isSuspended = obj.optBoolean("isSuspended", false),
                        createdAtLabel = obj.optString("createdAtLabel", "")
                    )
                )
            }
            result
        }.getOrElse { emptyList() }
    }

    private fun persistAccountants(list: List<AccountantAccessRecord>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            list.forEach { rec ->
                val obj = org.json.JSONObject()
                obj.put("id", rec.id)
                obj.put("name", rec.name)
                obj.put("firmName", rec.firmName)
                obj.put("email", rec.email)
                obj.put("phone", rec.phone)
                obj.put("icaiMembershipNo", rec.icaiMembershipNo)
                val firmsArr = org.json.JSONArray()
                rec.assignedFirms.forEach { firmsArr.put(it) }
                obj.put("assignedFirms", firmsArr)
                val permsArr = org.json.JSONArray()
                rec.permissions.forEach { permsArr.put(it) }
                obj.put("permissions", permsArr)
                obj.put("auditNotes", rec.auditNotes)
                val encToken = lanSyncManager.tokenStore.encryptString(rec.activationToken)
                obj.put("activationToken", if (encToken.startsWith("GCM:")) encToken else rec.activationToken)
                obj.put("isSuspended", rec.isSuspended)
                obj.put("createdAtLabel", rec.createdAtLabel)
                arr.put(obj)
            }
            putScopedProfilePrefString("accountant_access_json", arr.toString(), firmKey)
        }
    }

    fun applyBulkItemUpdate(
        itemIds: Set<Long>,
        field: BulkItemUpdateField,
        categoryValue: String = "",
        unitValue: String = "",
        gstRateValue: Int = 18,
        statusActive: Boolean = true,
        lowStockAlertValue: Int = 15,
        discountPercentValue: Double = 5.0
    ) {
        if (itemIds.isEmpty()) return
        val requiredPerm = if (field == BulkItemUpdateField.ITEM_DELETE) "items.delete" else "items.edit"
        if (!checkPermission(requiredPerm)) return
        val currentItems = uiState.value.stockItems.filter { it.id in itemIds }
        if (currentItems.isEmpty()) return

        viewModelScope.launch {
            when (field) {
                BulkItemUpdateField.CATEGORY -> {
                    val cleaned = categoryValue.trim().uppercase(Locale.getDefault())
                    if (cleaned.isEmpty()) return@launch
                    repository.bulkUpdateStockItems(currentItems.map { it.copy(category = cleaned) })
                    controls.update { current ->
                        val updated = current.itemCategories.toMutableMap()
                        itemIds.forEach { updated[it] = cleaned }
                        persistItemCategories(updated)
                        current.copy(
                            itemCategories = updated,
                            snackbarMessage = "${currentItems.size} item(s) moved to $cleaned category"
                        )
                    }
                }

                BulkItemUpdateField.UNIT -> {
                    val cleanedUnit = unitValue.trim().uppercase(Locale.getDefault()).ifBlank { "PCS" }
                    repository.bulkUpdateStockItems(currentItems.map { it.copy(unit = cleanedUnit) })
                    controls.update {
                        it.copy(snackbarMessage = "${currentItems.size} item(s) updated to $cleanedUnit unit")
                    }
                }

                BulkItemUpdateField.GST_RATE -> {
                    repository.bulkUpdateStockItems(currentItems.map { it.copy(gstRate = gstRateValue) })
                    controls.update {
                        it.copy(snackbarMessage = "${currentItems.size} item(s) updated to $gstRateValue% GST")
                    }
                }

                BulkItemUpdateField.STATUS -> {
                    repository.bulkUpdateStockItems(currentItems.map { it.copy(isActive = statusActive) })
                    controls.update { current ->
                        val nextInactive = if (statusActive) {
                            current.inactiveItemIds - itemIds
                        } else {
                            current.inactiveItemIds + itemIds
                        }
                        persistInactiveItemIds(nextInactive)
                        current.copy(
                            inactiveItemIds = nextInactive,
                            snackbarMessage = if (statusActive) {
                                "${currentItems.size} item(s) marked ACTIVE"
                            } else {
                                "${currentItems.size} item(s) marked INACTIVE"
                            }
                        )
                    }
                }

                BulkItemUpdateField.LOW_STOCK_ALERT -> {
                    val threshold = lowStockAlertValue.coerceAtLeast(1)
                    repository.bulkUpdateStockItems(currentItems.map { it.copy(minStockAlert = threshold.toDouble()) })
                    controls.update { current ->
                        val updated = current.itemLowStockAlerts.toMutableMap()
                        itemIds.forEach { updated[it] = threshold }
                        persistItemLowStockAlerts(updated)
                        current.copy(
                            itemLowStockAlerts = updated,
                            snackbarMessage = "Low stock alert set to $threshold PCS for ${currentItems.size} item(s)"
                        )
                    }
                }

                BulkItemUpdateField.ITEM_DELETE -> {
                    val (deletedCount, blockedReasons) = repository.bulkDeleteStockItems(currentItems)
                    val msg = when {
                        blockedReasons.isEmpty() -> "$deletedCount item(s) deleted"
                        deletedCount == 0 -> blockedReasons.first()
                        else -> "$deletedCount deleted; ${blockedReasons.size} blocked (${blockedReasons.first()})"
                    }
                    controls.update { current ->
                        current.copy(snackbarMessage = msg)
                    }
                }

                BulkItemUpdateField.DISCOUNT -> {
                    val pct = discountPercentValue.coerceIn(0.0, 95.0)
                    controls.update { current ->
                        val updated = current.itemDiscounts.toMutableMap()
                        itemIds.forEach { updated[it] = pct }
                        persistItemDiscounts(updated)
                        val pctText = if (pct % 1.0 == 0.0) "${pct.toInt()}%" else "${String.format(Locale.US, "%.1f", pct)}%"
                        current.copy(
                            itemDiscounts = updated,
                            snackbarMessage = "$pctText sale discount applied to ${currentItems.size} item(s)"
                        )
                    }
                }
            }
        }
    }

    private fun loadPersistedItemCategories(firmKey: String = activeFirmKeyFlow.value): Map<Long, String> {
        val raw = getScopedProfilePrefString("item_categories_json", firmKey) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val result = linkedMapOf<Long, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                val value = obj.optString(key, "").trim()
                if (value.isNotEmpty()) result[id] = value
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun persistItemCategories(map: Map<Long, String>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val obj = org.json.JSONObject()
            map.forEach { (id, cat) -> obj.put(id.toString(), cat) }
            putScopedProfilePrefString("item_categories_json", obj.toString(), firmKey)
        }
    }

    private fun loadPersistedItemLowStockAlerts(firmKey: String = activeFirmKeyFlow.value): Map<Long, Int> {
        val raw = getScopedProfilePrefString("item_low_stock_alerts_json", firmKey) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val result = linkedMapOf<Long, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                result[id] = obj.optInt(key, 10)
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun persistItemLowStockAlerts(map: Map<Long, Int>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val obj = org.json.JSONObject()
            map.forEach { (id, threshold) -> obj.put(id.toString(), threshold) }
            putScopedProfilePrefString("item_low_stock_alerts_json", obj.toString(), firmKey)
        }
    }

    private fun loadPersistedItemDiscounts(firmKey: String = activeFirmKeyFlow.value): Map<Long, Double> {
        val raw = getScopedProfilePrefString("item_discounts_json", firmKey) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val result = linkedMapOf<Long, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                result[id] = obj.optDouble(key, 0.0)
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun persistItemDiscounts(map: Map<Long, Double>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val obj = org.json.JSONObject()
            map.forEach { (id, pct) -> obj.put(id.toString(), pct) }
            putScopedProfilePrefString("item_discounts_json", obj.toString(), firmKey)
        }
    }

    fun closeFinancialYear(
        fyCode: String,
        periodLabel: String,
        closingStockValuation: Double,
        receivableCarryForward: Double,
        payableCarryForward: Double,
        vouchersLocked: Int,
        sha256Digest: String,
        checksPassed: Int
    ) {
        if (!checkPermission("settings.manage")) return
        val companyName = uiState.value.activeCompany.name
        val closedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val fyStartYear = Regex("""(20\d{2})""").find(fyCode)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val fyStartDate = if (fyStartYear != null) "$fyStartYear-04-01" else "2026-04-01"
        val fyEndDate = if (fyStartYear != null) "${fyStartYear + 1}-03-31" else "2027-03-31"
        viewModelScope.launch(Dispatchers.IO) {
            repository.closeFinancialYearAtomic(
                fyCode = fyCode,
                startDate = fyStartDate,
                endDate = fyEndDate,
                lockDate = fyEndDate,
                closingStockValuation = closingStockValuation,
                receivableCarryForward = receivableCarryForward,
                payableCarryForward = payableCarryForward,
                vouchersLocked = vouchersLocked,
                sha256Digest = sha256Digest
            )
        }
        val record = ClosedFinancialYearRecord(
            id = System.currentTimeMillis(),
            fyCode = fyCode,
            periodLabel = periodLabel,
            companyName = companyName,
            closedAtLabel = closedAt,
            closingStockValuation = closingStockValuation,
            receivableCarryForward = receivableCarryForward,
            payableCarryForward = payableCarryForward,
            vouchersLocked = vouchersLocked,
            sha256Digest = sha256Digest,
            checksPassed = checksPassed
        )
        controls.update { current ->
            val updated = listOf(record) + current.closedFinancialYears.filterNot {
                it.fyCode.equals(fyCode, ignoreCase = true)
            }
            persistClosedFinancialYears(updated)
            current.copy(
                closedFinancialYears = updated,
                snackbarMessage = "$fyCode sealed & archived • Opening balances carried forward"
            )
        }
    }

    fun rollbackClosedFinancialYear(record: ClosedFinancialYearRecord) {
        if (!checkPermission("settings.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.rollbackFinancialYearAtomic(record.fyCode)
        }
        controls.update { current ->
            val updated = current.closedFinancialYears.filterNot { it.id == record.id }
            persistClosedFinancialYears(updated)
            current.copy(
                closedFinancialYears = updated,
                snackbarMessage = "${record.fyCode} unlocked & rolled back from archive"
            )
        }
    }

    private fun closedFyPrefsKey(firmKey: String = activeFirmKeyFlow.value): String = "closed_financial_years_json_$firmKey"

    private fun loadPersistedClosedFinancialYears(firmKey: String = activeFirmKeyFlow.value): List<ClosedFinancialYearRecord> {
        val raw = profilePrefs.getString(closedFyPrefsKey(firmKey), null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ClosedFinancialYearRecord(
                            id = obj.optLong("id", System.currentTimeMillis() + i),
                            fyCode = obj.optString("fyCode", ""),
                            periodLabel = obj.optString("periodLabel", ""),
                            companyName = obj.optString("companyName", ""),
                            closedAtLabel = obj.optString("closedAtLabel", ""),
                            closingStockValuation = obj.optDouble("closingStockValuation", 0.0),
                            receivableCarryForward = obj.optDouble("receivableCarryForward", 0.0),
                            payableCarryForward = obj.optDouble("payableCarryForward", 0.0),
                            vouchersLocked = obj.optInt("vouchersLocked", 0),
                            sha256Digest = obj.optString("sha256Digest", ""),
                            checksPassed = obj.optInt("checksPassed", 11)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun persistClosedFinancialYears(records: List<ClosedFinancialYearRecord>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            records.forEach { rec ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", rec.id)
                        put("fyCode", rec.fyCode)
                        put("periodLabel", rec.periodLabel)
                        put("companyName", rec.companyName)
                        put("closedAtLabel", rec.closedAtLabel)
                        put("closingStockValuation", rec.closingStockValuation)
                        put("receivableCarryForward", rec.receivableCarryForward)
                        put("payableCarryForward", rec.payableCarryForward)
                        put("vouchersLocked", rec.vouchersLocked)
                        put("sha256Digest", rec.sha256Digest)
                        put("checksPassed", rec.checksPassed)
                    }
                )
            }
            profilePrefs.edit().putString(closedFyPrefsKey(firmKey), arr.toString()).apply()
        }
    }

    private fun loadPersistedStaffMembers(firmKey: String = activeFirmKeyFlow.value): List<StaffMember> {
        val defaults = if (firmKey == "local_0") defaultStaffMembers() else emptyList()
        val rawJson = getScopedProfilePrefString("staff_members_json", firmKey) ?: return defaults
        return runCatching {
            val arr = org.json.JSONArray(rawJson)
            val loaded = mutableListOf<StaffMember>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val branchesList = mutableListOf<String>()
                obj.optJSONArray("authorizedBranches")?.let { brArr ->
                    for (b in 0 until brArr.length()) {
                        branchesList.add(brArr.optString(b))
                    }
                }
                val permsList = mutableListOf<String>()
                obj.optJSONArray("grantedPermissionIds")?.let { pArr ->
                    for (p in 0 until pArr.length()) {
                        permsList.add(pArr.optString(p))
                    }
                }
                loaded.add(
                    StaffMember(
                        id = obj.optLong("id", System.currentTimeMillis() + i),
                        name = obj.optString("name", ""),
                        emailOrOrg = obj.optString("emailOrOrg", ""),
                        empCode = obj.optString("empCode", ""),
                        role = obj.optString("role", "Billing Ops"),
                        phone = obj.optString("phone", ""),
                        accessScope = obj.optString("accessScope", ""),
                        branch = obj.optString("branch", "Head Office (Main)"),
                        authSummary = obj.optString("authSummary", ""),
                        statusBadge = obj.optString("statusBadge", "Active"),
                        isSuspended = obj.optBoolean("isSuspended", false),
                        isVerified = obj.optBoolean("isVerified", false),
                        isExternalAuditor = obj.optBoolean("isExternalAuditor", false),
                        revocationReason = obj.optString("revocationReason", ""),
                        revokedOn = obj.optString("revokedOn", ""),
                        terminalRestriction = obj.optString(
                            "terminalRestriction",
                            "Designated POS Terminal Only (Kolkata #01)"
                        ),
                        authorizedBranches = branchesList,
                        grantedPermissionIds = permsList,
                        rolePresetKey = obj.optString("rolePresetKey", "")
                    )
                )
            }
            loaded
        }.getOrElse { defaults }
    }

    private fun persistStaffMembers(staff: List<StaffMember>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            staff.forEach { s ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("emailOrOrg", s.emailOrOrg)
                        put("empCode", s.empCode)
                        put("role", s.role)
                        put("phone", s.phone)
                        put("accessScope", s.accessScope)
                        put("branch", s.branch)
                        put("authSummary", s.authSummary)
                        put("statusBadge", s.statusBadge)
                        put("isSuspended", s.isSuspended)
                        put("isVerified", s.isVerified)
                        put("isExternalAuditor", s.isExternalAuditor)
                        put("revocationReason", s.revocationReason)
                        put("revokedOn", s.revokedOn)
                        put("terminalRestriction", s.terminalRestriction)
                        put("authorizedBranches", org.json.JSONArray(s.authorizedBranches))
                        put("grantedPermissionIds", org.json.JSONArray(s.grantedPermissionIds))
                        put("rolePresetKey", s.rolePresetKey)
                    }
                )
            }
            putScopedProfilePrefString("staff_members_json", arr.toString(), firmKey)
        }
    }

    private fun loadPersistedCompanies(): List<CompanyProfile> {
        val defaults = defaultCompanyProfiles()
        val rawJson = profilePrefs.getString("companies_json", null) ?: return defaults
        return runCatching {
            val arr = org.json.JSONArray(rawJson)
            if (arr.length() == 0) return defaults
            val loaded = mutableListOf<CompanyProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val banksArr = obj.optJSONArray("bankAccounts")
                val banks = mutableListOf<BankAccountProfile>()
                if (banksArr != null) {
                    for (j in 0 until banksArr.length()) {
                        val b = banksArr.getJSONObject(j)
                        banks.add(
                            BankAccountProfile(
                                id = b.optLong("id", System.currentTimeMillis() + j),
                                accountHolderName = b.optString("accountHolderName"),
                                bankName = b.optString("bankName", ""),
                                accountType = b.optString("accountType", "Current Account"),
                                accountNumber = b.optString("accountNumber"),
                                ifscCode = b.optString("ifscCode"),
                                branchName = b.optString("branchName"),
                                openingBalance = b.optDouble("openingBalance", 0.0),
                                asOfDate = b.optString("asOfDate", "11/28/2026"),
                                upiId = b.optString("upiId"),
                                printUpiQrOnInvoices = b.optBoolean("printUpiQrOnInvoices", true),
                                isPrimary = b.optBoolean("isPrimary", false)
                            )
                        )
                    }
                }
                loaded.add(
                    CompanyProfile(
                        id = obj.optInt("id", i),
                        name = obj.optString("name", "BLUEBIRD ENTERPRISE"),
                        email = obj.optString("email", ""),
                        planBadge = obj.optString("planBadge", "PRO"),
                        phone = obj.optString("phone", ""),
                        gstin = obj.optString("gstin", ""),
                        pan = obj.optString("pan", ""),
                        businessType = obj.optString("businessType", "Distributor"),
                        businessCategory = obj.optString("businessCategory", "General Store"),
                        fullAddress = obj.optString("fullAddress", ""),
                        city = obj.optString("city", ""),
                        pincode = obj.optString("pincode", ""),
                        state = obj.optString("state", "West Bengal (19)"),
                        logoUri = obj.optString("logoUri").takeIf { it.isNotBlank() && it != "null" },
                        signatureUri = obj.optString("signatureUri").takeIf { it.isNotBlank() && it != "null" },
                        bankAccounts = banks
                    )
                )
            }
            if (loaded.isEmpty()) defaults else loaded
        }.getOrElse { defaults }
    }

    private fun persistCompanies(companies: List<CompanyProfile>) {
        runCatching {
            val arr = org.json.JSONArray()
            companies.forEach { company ->
                val obj = org.json.JSONObject().apply {
                    put("id", company.id)
                    put("name", company.name)
                    put("email", company.email)
                    put("planBadge", company.planBadge)
                    put("phone", company.phone)
                    put("gstin", company.gstin)
                    put("pan", company.pan)
                    put("businessType", company.businessType)
                    put("businessCategory", company.businessCategory)
                    put("fullAddress", company.fullAddress)
                    put("city", company.city)
                    put("pincode", company.pincode)
                    put("state", company.state)
                    put("logoUri", company.logoUri ?: "")
                    put("signatureUri", company.signatureUri ?: "")
                    val bArr = org.json.JSONArray()
                    company.bankAccounts.forEach { b ->
                        bArr.put(
                            org.json.JSONObject().apply {
                                put("id", b.id)
                                put("accountHolderName", b.accountHolderName)
                                put("bankName", b.bankName)
                                put("accountType", b.accountType)
                                put("accountNumber", b.accountNumber)
                                put("ifscCode", b.ifscCode)
                                put("branchName", b.branchName)
                                put("openingBalance", b.openingBalance)
                                put("asOfDate", b.asOfDate)
                                put("upiId", b.upiId)
                                put("printUpiQrOnInvoices", b.printUpiQrOnInvoices)
                                put("isPrimary", b.isPrimary)
                            }
                        )
                    }
                    put("bankAccounts", bArr)
                }
                arr.put(obj)
            }
            val maxId = companies.maxOfOrNull { it.id } ?: 0
            val existingSeq = profilePrefs.getInt("next_company_id_seq", 0)
            profilePrefs.edit()
                .putString("companies_json", arr.toString())
                .putInt("next_company_id_seq", maxOf(existingSeq, maxId))
                .apply()
        }
    }

    private data class PersistedLoyaltyState(
        val enabled: Boolean = true,
        val accrualPercent: Double = 1.0,
        val pointValueInr: Double = 10.0,
        val overrides: Map<Long, LoyaltyAccountOverride> = emptyMap()
    )

    private fun loadPersistedStockAdjustments(firmKey: String = activeFirmKeyFlow.value): List<StockAdjustmentRecord> {
        val defaults = if (firmKey == "local_0") defaultStockAdjustments() else emptyList()
        val raw = getScopedProfilePrefString("stock_adjustments_json", firmKey)
            ?: return defaults
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<StockAdjustmentRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    StockAdjustmentRecord(
                        id = obj.optLong("id", i.toLong() + 1L),
                        itemId = obj.optLong("itemId", 0L),
                        itemName = obj.optString("itemName", ""),
                        hsnCode = obj.optString("hsnCode", "3304"),
                        unit = obj.optString("unit", "PCS"),
                        deltaQty = obj.optInt("deltaQty", 0),
                        resultingQty = obj.optInt("resultingQty", 0),
                        reason = obj.optString("reason", ""),
                        dateLabel = obj.optString("dateLabel", ""),
                        valuationRate = obj.optDouble("valuationRate", 150.0),
                        batchNumber = obj.optString("batchNumber", "BATCH-202610 • 10/27"),
                        remarks = obj.optString("remarks", ""),
                        sku = obj.optString("sku", "SKU-MI-003"),
                        timeLabel = obj.optString("timeLabel", "04:30 PM"),
                        voucherNumber = obj.optString("voucherNumber", "#ADJ-2026-001"),
                        adjustedBy = obj.optString("adjustedBy", "Admin (Store Manager)")
                    )
                )
            }
            list
        }.getOrElse { defaults }
    }

    private fun persistStockAdjustments(records: List<StockAdjustmentRecord>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            records.forEach { rec ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", rec.id)
                        put("itemId", rec.itemId)
                        put("itemName", rec.itemName)
                        put("hsnCode", rec.hsnCode)
                        put("unit", rec.unit)
                        put("deltaQty", rec.deltaQty)
                        put("resultingQty", rec.resultingQty)
                        put("reason", rec.reason)
                        put("dateLabel", rec.dateLabel)
                        put("valuationRate", rec.valuationRate)
                        put("batchNumber", rec.batchNumber)
                        put("remarks", rec.remarks)
                        put("sku", rec.sku)
                        put("timeLabel", rec.timeLabel)
                        put("voucherNumber", rec.voucherNumber)
                        put("adjustedBy", rec.adjustedBy)
                    }
                )
            }
            putScopedProfilePrefString("stock_adjustments_json", arr.toString(), firmKey)
        }
    }

    private fun loadPersistedSerialImeiRecords(firmKey: String = activeFirmKeyFlow.value): List<SerialImeiRecord> {
        val defaults = if (firmKey == "local_0") defaultSerialImeiRecords() else emptyList()
        val raw = getScopedProfilePrefString("serial_imei_records_json", firmKey)
            ?: return defaults
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<SerialImeiRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    SerialImeiRecord(
                        id = obj.optLong("id", i.toLong() + 1L),
                        itemName = obj.optString("itemName", ""),
                        serialNumber = obj.optString("serialNumber", ""),
                        batchOrModel = obj.optString("batchOrModel", ""),
                        status = obj.optString("status", "IN STOCK"),
                        partyOrLocation = obj.optString("partyOrLocation", ""),
                        dateLabel = obj.optString("dateLabel", ""),
                        identifierType = obj.optString("identifierType", "IMEI"),
                        variantSku = obj.optString("variantSku", "Standard • SKU: BX-SN-001"),
                        purchaseBill = obj.optString("purchaseBill", ""),
                        purchaseMeta = obj.optString("purchaseMeta", ""),
                        saleInvoice = obj.optString("saleInvoice", ""),
                        saleMeta = obj.optString("saleMeta", ""),
                        warrantyTitle = obj.optString("warrantyTitle", "Warranty expires"),
                        warrantyExpiry = obj.optString("warrantyExpiry", ""),
                        warrantyBadge = obj.optString("warrantyBadge", ""),
                        hasActiveWarranty = obj.optBoolean("hasActiveWarranty", true)
                    )
                )
            }
            list
        }.getOrElse { defaults }
    }

    private fun persistSerialImeiRecords(records: List<SerialImeiRecord>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            records.forEach { rec ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", rec.id)
                        put("itemName", rec.itemName)
                        put("serialNumber", rec.serialNumber)
                        put("batchOrModel", rec.batchOrModel)
                        put("status", rec.status)
                        put("partyOrLocation", rec.partyOrLocation)
                        put("dateLabel", rec.dateLabel)
                        put("identifierType", rec.identifierType)
                        put("variantSku", rec.variantSku)
                        put("purchaseBill", rec.purchaseBill)
                        put("purchaseMeta", rec.purchaseMeta)
                        put("saleInvoice", rec.saleInvoice)
                        put("saleMeta", rec.saleMeta)
                        put("warrantyTitle", rec.warrantyTitle)
                        put("warrantyExpiry", rec.warrantyExpiry)
                        put("warrantyBadge", rec.warrantyBadge)
                        put("hasActiveWarranty", rec.hasActiveWarranty)
                    }
                )
            }
            putScopedProfilePrefString("serial_imei_records_json", arr.toString(), firmKey)
        }
    }

    private fun loadPersistedInactiveItemIds(firmKey: String = activeFirmKeyFlow.value): Set<Long> {
        val raw = getScopedProfilePrefString("inactive_item_ids_json", firmKey) ?: return emptySet()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val set = linkedSetOf<Long>()
            for (i in 0 until arr.length()) {
                set.add(arr.getLong(i))
            }
            set
        }.getOrElse { emptySet() }
    }

    private fun persistInactiveItemIds(ids: Set<Long>, firmKey: String = activeFirmKeyFlow.value) {
        runCatching {
            val arr = org.json.JSONArray()
            ids.forEach { arr.put(it) }
            putScopedProfilePrefString("inactive_item_ids_json", arr.toString(), firmKey)
        }
    }

    private fun loadPersistedLoyaltyState(firmKey: String = activeFirmKeyFlow.value): PersistedLoyaltyState {
        val raw = getScopedProfilePrefString("loyalty_state_json", firmKey) ?: return PersistedLoyaltyState()
        return runCatching {
            val root = org.json.JSONObject(raw)
            val enabled = root.optBoolean("enabled", true)
            val accrual = root.optDouble("accrualPercent", 1.0)
            val pointVal = root.optDouble("pointValueInr", 10.0)
            val overridesMap = linkedMapOf<Long, LoyaltyAccountOverride>()
            val ovObj = root.optJSONObject("overrides")
            if (ovObj != null) {
                val keys = ovObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val partyId = key.toLongOrNull() ?: continue
                    val entry = ovObj.optJSONObject(key) ?: continue
                    val txArr = entry.optJSONArray("extraTransactions")
                    val txList = mutableListOf<LoyaltyTransaction>()
                    if (txArr != null) {
                        for (i in 0 until txArr.length()) {
                            val t = txArr.getJSONObject(i)
                            txList.add(
                                LoyaltyTransaction(
                                    id = t.optLong("id", i.toLong() + 1L),
                                    partyId = t.optLong("partyId", partyId),
                                    partyName = t.optString("partyName", ""),
                                    type = t.optString("type", "MANUAL_CREDIT"),
                                    title = t.optString("title", ""),
                                    pointsDelta = t.optInt("pointsDelta", 0),
                                    balanceAfter = t.optInt("balanceAfter", 0),
                                    referenceNote = t.optString("referenceNote", ""),
                                    dateLabel = t.optString("dateLabel", ""),
                                    statusLabel = t.optString("statusLabel", "")
                                )
                            )
                        }
                    }
                    overridesMap[partyId] = LoyaltyAccountOverride(
                        isActive = entry.optBoolean("isActive", true),
                        autoApplyCheckout = entry.optBoolean("autoApplyCheckout", true),
                        extraEarned = entry.optInt("extraEarned", 0),
                        extraRedeemed = entry.optInt("extraRedeemed", 0),
                        extraTransactions = txList
                    )
                }
            }
            PersistedLoyaltyState(
                enabled = enabled,
                accrualPercent = accrual,
                pointValueInr = pointVal,
                overrides = overridesMap
            )
        }.getOrElse { PersistedLoyaltyState() }
    }

    private fun persistLoyaltyState(
        enabled: Boolean,
        accrualPercent: Double,
        pointValueInr: Double,
        overrides: Map<Long, LoyaltyAccountOverride>,
        firmKey: String = activeFirmKeyFlow.value
    ) {
        runCatching {
            val ovObj = org.json.JSONObject()
            overrides.forEach { (partyId, ov) ->
                val txArr = org.json.JSONArray()
                ov.extraTransactions.forEach { tx ->
                    txArr.put(
                        org.json.JSONObject().apply {
                            put("id", tx.id)
                            put("partyId", tx.partyId)
                            put("partyName", tx.partyName)
                            put("type", tx.type)
                            put("title", tx.title)
                            put("pointsDelta", tx.pointsDelta)
                            put("balanceAfter", tx.balanceAfter)
                            put("referenceNote", tx.referenceNote)
                            put("dateLabel", tx.dateLabel)
                            put("statusLabel", tx.statusLabel)
                        }
                    )
                }
                ovObj.put(
                    partyId.toString(),
                    org.json.JSONObject().apply {
                        put("isActive", ov.isActive)
                        put("autoApplyCheckout", ov.autoApplyCheckout)
                        put("extraEarned", ov.extraEarned)
                        put("extraRedeemed", ov.extraRedeemed)
                        put("extraTransactions", txArr)
                    }
                )
            }
            val root = org.json.JSONObject().apply {
                put("enabled", enabled)
                put("accrualPercent", accrualPercent)
                put("pointValueInr", pointValueInr)
                put("overrides", ovObj)
            }
            putScopedProfilePrefString("loyalty_state_json", root.toString(), firmKey)
        }
    }

    fun updatePartySearch(query: String) {
        controls.update { it.copy(partySearchQuery = query) }
    }

    fun selectPartyFilter(filter: PartyFilter) {
        controls.update { it.copy(partyFilter = filter) }
    }

    fun selectPartyGroup(group: String) {
        controls.update { it.copy(selectedPartyGroup = group) }
    }

    fun setQuickCreateVisible(visible: Boolean) {
        controls.update { it.copy(showQuickCreate = visible) }
    }

    fun setAddPartySheetVisible(visible: Boolean) {
        controls.update { it.copy(showAddPartySheet = visible, showQuickCreate = false) }
    }

    fun setEditPartySheetVisible(visible: Boolean) {
        controls.update { it.copy(showEditPartySheet = visible) }
    }

    fun openVoucherCreate(type: String) {
        controls.update { it.copy(activeVoucherCreateType = type, showQuickCreate = false) }
    }

    fun closeVoucherCreate() {
        controls.update { it.copy(activeVoucherCreateType = null) }
    }

    fun setAddStockSheetVisible(visible: Boolean) {
        controls.update { it.copy(showAddStockSheet = visible, showQuickCreate = false) }
    }

    fun toggleDashboardSearch() {
        controls.update {
            it.copy(
                dashboardSearchActive = !it.dashboardSearchActive,
                dashboardSearchQuery = if (it.dashboardSearchActive) "" else it.dashboardSearchQuery
            )
        }
    }

    fun updateDashboardSearch(query: String) {
        controls.update { it.copy(dashboardSearchQuery = query) }
    }

    fun showMessage(message: String) {
        controls.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    fun createPartyGroup(name: String, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!checkPermission("parties.create")) {
            onResult?.invoke(false, "Permission denied")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = repository.createPartyGroup(name)
            showMessage(msg)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult?.invoke(ok, msg)
            }
        }
    }

    fun updatePartyGroup(group: PartyGroupEntity, newName: String, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!checkPermission("parties.edit")) {
            onResult?.invoke(false, "Permission denied")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = repository.updatePartyGroup(group, newName)
            showMessage(msg)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult?.invoke(ok, msg)
            }
        }
    }

    fun deletePartyGroup(group: PartyGroupEntity, onResult: ((Boolean, String) -> Unit)? = null) {
        if (!checkPermission("parties.delete")) {
            onResult?.invoke(false, "Permission denied")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = repository.deletePartyGroup(group)
            showMessage(msg)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult?.invoke(ok, msg)
            }
        }
    }

    fun addParty(
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        balance: Double,
        type: String,
        note: String,
        gstin: String = "",
        creditLimit: Double = 50000.0,
        pan: String = "",
        email: String = "",
        whatsappPhone: String = "",
        contactPerson: String = "",
        state: String = "",
        stateCode: String = "",
        billingAddress: String = "",
        shippingAddress: String = "",
        creditPeriodDays: Int = 30,
        partyRole: String = ""
    ) {
        if (name.isBlank()) return
        if (!checkPermission("parties.create")) return
        if (loadMergedSettingsPref("general_taxes_settings", "taxSettings").optBoolean("blockNewParties", false)) {
            showMessage("Creating new parties is blocked by firm settings.")
            return
        }
        if (uiState.value.activeFirmSettings.partyGstinMandatory && gstin.trim().length != 15) {
            showMessage("Valid 15-character Party GSTIN is mandatory by firm settings.")
            return
        }
        viewModelScope.launch {
            repository.addParty(
                name = name,
                area = area,
                partyGroup = partyGroup,
                phone = phone,
                balance = balance,
                type = type,
                note = note,
                gstin = gstin,
                creditLimit = creditLimit,
                pan = pan,
                email = email,
                whatsappPhone = whatsappPhone,
                contactPerson = contactPerson,
                state = state,
                stateCode = stateCode,
                billingAddress = billingAddress,
                shippingAddress = shippingAddress,
                creditPeriodDays = creditPeriodDays,
                partyRole = partyRole
            )
            controls.update { current ->
                current.copy(
                    currentScreen = if (current.currentScreen == AppScreen.ADD_NEW_PARTY) {
                        current.returnScreenFromAddParty
                    } else {
                        current.currentScreen
                    },
                    showAddPartySheet = false,
                    snackbarMessage = "${name.trim().uppercase(Locale.getDefault())} added to Parties"
                )
            }
        }
    }

    fun updateParty(
        existing: PartyEntity,
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        gstin: String,
        creditLimit: Double,
        note: String,
        balance: Double = existing.balance,
        type: String = existing.type,
        openingBalance: Double? = null,
        openingBalanceType: String? = null,
        pan: String = existing.pan,
        email: String = existing.email,
        whatsappPhone: String = existing.whatsappPhone,
        contactPerson: String = existing.contactPerson,
        state: String = existing.state,
        stateCode: String = existing.stateCode,
        billingAddress: String = existing.billingAddress,
        shippingAddress: String = existing.shippingAddress,
        creditPeriodDays: Int = existing.creditPeriodDays,
        partyRole: String = existing.partyRole
    ) {
        if (name.isBlank()) return
        if (!checkPermission("parties.edit")) return
        viewModelScope.launch {
            repository.updatePartyDetails(
                existing = existing,
                name = name,
                area = area,
                partyGroup = partyGroup,
                phone = phone,
                gstin = gstin,
                creditLimit = creditLimit,
                note = note,
                balance = balance,
                type = type,
                openingBalance = openingBalance,
                openingBalanceType = openingBalanceType,
                pan = pan,
                email = email,
                whatsappPhone = whatsappPhone,
                contactPerson = contactPerson,
                state = state,
                stateCode = stateCode,
                billingAddress = billingAddress,
                shippingAddress = shippingAddress,
                creditPeriodDays = creditPeriodDays,
                partyRole = partyRole
            )
            controls.update { current ->
                current.copy(
                    currentScreen = if (current.currentScreen == AppScreen.ADD_NEW_PARTY) {
                        current.returnScreenFromAddParty
                    } else {
                        current.currentScreen
                    },
                    editingPartyId = null,
                    showEditPartySheet = false,
                    snackbarMessage = "Updated ${name.trim().uppercase(Locale.getDefault())}"
                )
            }
        }
    }

    fun deleteParty(party: PartyEntity) {
        if (!checkPermission("parties.delete")) return
        viewModelScope.launch {
            val blockReason = repository.deleteParty(party)
            if (blockReason != null) {
                controls.update { current ->
                    current.copy(snackbarMessage = blockReason)
                }
                return@launch
            }
            controls.update { current ->
                current.copy(
                    currentScreen = if (current.selectedPartyDetailId == party.id) AppScreen.ALL_PARTIES else current.currentScreen,
                    selectedPartyDetailId = if (current.selectedPartyDetailId == party.id) null else current.selectedPartyDetailId,
                    editingPartyId = if (current.editingPartyId == party.id) null else current.editingPartyId,
                    snackbarMessage = "Deleted party ${party.name}"
                )
            }
        }
    }

    fun saveSaleInvoice(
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
        stayOnScreen: Boolean = false,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        loyaltyDiscount: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        loyaltyPointsRedeemed: Int = 0
    ) {
        if (totalAmount <= 0.0 && lineItems.isEmpty()) return
        val perm = if (existingVoucher != null) "sales.edit" else "sales.create"
        if (!checkPermission(perm)) return
        val settings = uiState.value.activeFirmSettings
        run {
            val iso = DateAndSeriesUtils.toIsoDate(dateLabel)
            if (settings.fyLocked && settings.fyLockDate.isNotBlank() && iso <= settings.fyLockDate) {
                showMessage("Financial year is locked up to ${settings.fyLockDate}. Cannot save invoice.")
                return
            }
            if (settings.partyGstinMandatory && (party == null || party.gstin.trim().length != 15)) {
                showMessage("Valid 15-character Party GSTIN is mandatory by firm settings.")
                return
            }
            val effectiveAmt = if (totalAmount > 0.0) totalAmount else lineItems.sumOf { it.qty * it.rate }
            if (settings.cashCeilingEnforced && paymentType.equals("CASH", ignoreCase = true) && effectiveAmt > settings.cashCeilingLimit) {
                showMessage("Cash receipt exceeds Section 269ST ceiling (₹${String.format(Locale.US, "%,.0f", settings.cashCeilingLimit)}). Use Bank/UPI.")
                return
            }
            val partyPrefs = loadMergedSettingsPref("party_settings", "partySettings")
            if (partyPrefs.optBoolean("creditFreezeEnabled", false) && party != null && party.creditLimit > 0.0) {
                val newBillDue = (effectiveAmt - receivedAmount).coerceAtLeast(0.0)
                if (newBillDue > 0.009) {
                    val currentReceivable = if (party.type == PartyType.RECEIVABLE) party.balance else -party.balance
                    val projectedDue = currentReceivable + newBillDue
                    if (projectedDue > party.creditLimit + 0.009) {
                        showMessage("Credit limit breached for ${party.name} (Limit: ${formatInr(party.creditLimit)}, Projected: ${formatInr(projectedDue)}). Blocked by Credit Freeze.")
                        return
                    }
                }
            }
        }
        viewModelScope.launch {
            try {
                val savedId = repository.saveSaleInvoice(
                    existingVoucher = existingVoucher,
                    party = party,
                    invoiceNumber = invoiceNumber,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    totalAmount = totalAmount,
                    receivedAmount = receivedAmount,
                    gstPercent = gstPercent,
                    paymentType = paymentType,
                    notes = notes,
                    lineItems = lineItems,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    placeOfSupply = placeOfSupply,
                    isRcm = isRcm,
                    loyaltyPointsRedeemed = loyaltyPointsRedeemed
                )
                val resolvedNo = invoiceNumber.trim().ifBlank { "DOC-$savedId" }
                controls.update { current ->
                    current.copy(
                        currentScreen = if (stayOnScreen) current.currentScreen else current.returnScreenFromCreateSale,
                        editingSaleVoucherId = null,
                        snackbarMessage = if (stayOnScreen) {
                            "Voucher $resolvedNo (${formatInr(totalAmount)}) saved! Ready for next entry"
                        } else {
                            "Invoice $resolvedNo (${formatInr(totalAmount)}) saved"
                        }
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save invoice") }
            }
        }
    }

    fun deleteSaleInvoice(voucher: VoucherEntity) {
        if (!checkPermission("sales.delete")) return
        viewModelScope.launch {
            val matchedParty = uiState.value.parties.firstOrNull {
                (voucher.partyId > 0L && it.id == voucher.partyId) ||
                    it.name.equals(voucher.partyName, ignoreCase = true)
            }
            val blocked = repository.deleteVoucher(voucher, matchedParty)
            if (blocked != null) {
                controls.update { it.copy(snackbarMessage = blocked) }
                return@launch
            }
            val displayNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
            controls.update { current ->
                val leaveDetail = current.currentScreen == AppScreen.SALE_INVOICE_DETAIL &&
                    current.selectedSaleInvoiceDetailId == voucher.id
                current.copy(
                    currentScreen = if (leaveDetail) current.returnScreenFromInvoiceDetail else current.currentScreen,
                    selectedSaleInvoiceDetailId = if (current.selectedSaleInvoiceDetailId == voucher.id) null else current.selectedSaleInvoiceDetailId,
                    editingSaleVoucherId = if (current.editingSaleVoucherId == voucher.id) null else current.editingSaleVoucherId,
                    snackbarMessage = "Invoice $displayNo cancelled/deleted"
                )
            }
        }
    }

    fun saveEstimate(
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        estimateNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        gstPercent: Int,
        notes: String,
        stayOnScreen: Boolean = false
    ) {
        if (totalAmount <= 0.0) return
        val perm = if (existingVoucher != null) "sales.edit" else "sales.create"
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            try {
                repository.saveEstimate(
                    existingVoucher = existingVoucher,
                    party = party,
                    estimateNumber = estimateNumber,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    totalAmount = totalAmount,
                    gstPercent = gstPercent,
                    notes = notes
                )
                controls.update { current ->
                    current.copy(
                        currentScreen = if (stayOnScreen) current.currentScreen else current.returnScreenFromCreateSale,
                        editingSaleVoucherId = null,
                        snackbarMessage = if (stayOnScreen) {
                            "Estimate $estimateNumber (${formatInr(totalAmount)}) saved! Ready for next entry"
                        } else {
                            "Estimate $estimateNumber (${formatInr(totalAmount)}) saved"
                        }
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save estimate") }
            }
        }
    }

    fun deleteEstimate(voucher: VoucherEntity) {
        if (!checkPermission("sales.delete")) return
        viewModelScope.launch {
            try {
                val blocked = repository.deleteVoucher(voucher, null)
                if (blocked != null) {
                    controls.update { it.copy(snackbarMessage = blocked) }
                    return@launch
                }
                controls.update { current ->
                    val leaveDetail = current.currentScreen == AppScreen.ESTIMATE_DETAIL &&
                        current.selectedSaleInvoiceDetailId == voucher.id
                    current.copy(
                        currentScreen = if (leaveDetail) current.returnScreenFromInvoiceDetail else current.currentScreen,
                        selectedSaleInvoiceDetailId = if (current.selectedSaleInvoiceDetailId == voucher.id) null else current.selectedSaleInvoiceDetailId,
                        editingSaleVoucherId = if (current.editingSaleVoucherId == voucher.id) null else current.editingSaleVoucherId,
                        snackbarMessage = "Estimate ${voucher.voucherNumber} deleted"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to delete estimate") }
            }
        }
    }

    fun saveSalesDoc(
        mode: SalesDocMode,
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        docNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        stayOnScreen: Boolean = false,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        loyaltyDiscount: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        linkedDocNo: String = "",
        supplierInvoiceNo: String = "",
        supplierInvoiceDate: String = "",
        autoShareWhatsApp: Boolean = !stayOnScreen,
        loyaltyPointsRedeemed: Int = 0,
        isBlockedItc: Boolean = false
    ) {
        if (totalAmount <= 0.0 && lineItems.isEmpty()) return
        val perm = when {
            mode.isPurchase -> if (existingVoucher != null) "purchases.edit" else "purchases.create"
            else -> if (existingVoucher != null) "sales.edit" else "sales.create"
        }
        if (!checkPermission(perm)) return
        val settings = uiState.value.activeFirmSettings
        run {
            val iso = DateAndSeriesUtils.toIsoDate(dateLabel)
            if (settings.fyLocked && settings.fyLockDate.isNotBlank() && iso <= settings.fyLockDate) {
                showMessage("Financial year is locked up to ${settings.fyLockDate}. Cannot save ${mode.docSingular}.")
                return
            }
            if (!mode.isLedgerNeutral && settings.partyGstinMandatory && (party == null || party.gstin.trim().length != 15)) {
                showMessage("Valid 15-character Party GSTIN is mandatory by firm settings.")
                return
            }
            val effectiveAmt = if (totalAmount > 0.0) totalAmount else lineItems.sumOf { it.qty * it.rate }
            if (!mode.isLedgerNeutral && settings.cashCeilingEnforced && paymentType.equals("CASH", ignoreCase = true) && effectiveAmt > settings.cashCeilingLimit) {
                showMessage("Cash transaction exceeds Section 269ST ceiling (₹${String.format(Locale.US, "%,.0f", settings.cashCeilingLimit)}). Use Bank/UPI.")
                return
            }
            val partyPrefs = loadMergedSettingsPref("party_settings", "partySettings")
            if (!mode.isLedgerNeutral && !mode.isPurchase && !mode.isCreditNote &&
                partyPrefs.optBoolean("creditFreezeEnabled", false) && party != null && party.creditLimit > 0.0
            ) {
                val newBillDue = (effectiveAmt - receivedAmount).coerceAtLeast(0.0)
                if (newBillDue > 0.009) {
                    val currentReceivable = if (party.type == PartyType.RECEIVABLE) party.balance else -party.balance
                    val projectedDue = currentReceivable + newBillDue
                    if (projectedDue > party.creditLimit + 0.009) {
                        showMessage("Credit limit breached for ${party.name} (Limit: ${formatInr(party.creditLimit)}, Projected: ${formatInr(projectedDue)}). Blocked by Credit Freeze.")
                        return
                    }
                }
            }
        }
        val msgPrefs = loadMergedSettingsPref("transaction_messages_settings", "txnMessages")
        val autoSendOnSave = msgPrefs.optBoolean("autoSendOnSave", true)
        val triggerKey = when (mode.voucherType) {
            VoucherType.SALE -> "trg_sale_invoice"
            VoucherType.PURCHASE -> "trg_purchase_bill"
            VoucherType.CREDIT_NOTE -> "trg_sale_return"
            VoucherType.DEBIT_NOTE -> "trg_purchase_return"
            VoucherType.SALE_ORDER -> "trg_sale_order"
            VoucherType.PURCHASE_ORDER -> "trg_purchase_order"
            VoucherType.ESTIMATE -> "trg_estimate_quote"
            VoucherType.PROFORMA_INVOICE -> "trg_proforma"
            VoucherType.DELIVERY_CHALLAN -> "trg_delivery_challan"
            else -> "trg_sale_invoice"
        }
        val triggerEnabled = msgPrefs.optBoolean(triggerKey, true)
        val effectiveAutoShare = autoShareWhatsApp && autoSendOnSave && triggerEnabled
        viewModelScope.launch {
            try {
                val savedId = repository.saveSalesDoc(
                    mode = mode,
                    existingVoucher = existingVoucher,
                    party = party,
                    docNumber = docNumber,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    totalAmount = totalAmount,
                    receivedAmount = receivedAmount,
                    gstPercent = gstPercent,
                    paymentType = paymentType,
                    notes = notes,
                    lineItems = lineItems,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    placeOfSupply = placeOfSupply,
                    isRcm = isRcm,
                    linkedDocNo = linkedDocNo,
                    supplierInvoiceNo = supplierInvoiceNo,
                    supplierInvoiceDate = supplierInvoiceDate,
                    loyaltyPointsRedeemed = loyaltyPointsRedeemed,
                    isBlockedItc = isBlockedItc
                )
                val targetVoucherId = savedId.takeIf { it > 0L } ?: existingVoucher?.id
                val savedPair = if (effectiveAutoShare) {
                    repository.findLatestSavedVoucherWithLines(
                        voucherType = mode.voucherType,
                        preferredDocNumber = docNumber,
                        existingVoucherId = targetVoucherId,
                        partyId = party?.id
                    )
                } else {
                    null
                }
                val displayDocNo = savedPair?.first?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
                    ?: docNumber.trim().ifBlank { "DOC-$savedId" }
                controls.update { current ->
                    current.copy(
                        currentScreen = if (stayOnScreen) current.currentScreen else current.returnScreenFromCreateSale,
                        editingSaleVoucherId = null,
                        snackbarMessage = if (stayOnScreen) {
                            "${mode.docSingular} $displayDocNo (${formatInr(totalAmount)}) saved! Ready for next entry"
                        } else {
                            "${mode.docSingular} $displayDocNo (${formatInr(totalAmount)}) saved"
                        }
                    )
                }
                if (savedPair != null) {
                    _pendingWhatsAppShare.value = PendingWhatsAppShareEvent(
                        voucher = savedPair.first,
                        lineItems = savedPair.second,
                        party = party,
                        docTitle = mode.docSingular.uppercase(Locale.US)
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save ${mode.docSingular}") }
            }
        }
    }

    fun deleteSalesDoc(mode: SalesDocMode, voucher: VoucherEntity) {
        val perm = if (mode.isPurchase) "purchases.delete" else "sales.delete"
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            val matchedParty = uiState.value.parties.firstOrNull {
                (voucher.partyId > 0L && it.id == voucher.partyId) ||
                    it.name.equals(voucher.partyName, ignoreCase = true)
            }
            val blocked = repository.deleteVoucher(voucher, matchedParty)
            if (blocked != null) {
                controls.update { it.copy(snackbarMessage = blocked) }
                return@launch
            }
            controls.update { current ->
                val leaveDetail = (current.currentScreen == AppScreen.SALE_INVOICE_DETAIL ||
                    current.currentScreen == AppScreen.ESTIMATE_DETAIL) &&
                    current.selectedSaleInvoiceDetailId == voucher.id
                current.copy(
                    currentScreen = if (leaveDetail) current.returnScreenFromInvoiceDetail else current.currentScreen,
                    selectedSaleInvoiceDetailId = if (current.selectedSaleInvoiceDetailId == voucher.id) null else current.selectedSaleInvoiceDetailId,
                    editingSaleVoucherId = if (current.editingSaleVoucherId == voucher.id) null else current.editingSaleVoucherId,
                    snackbarMessage = "${mode.docSingular} ${voucher.voucherNumber} deleted"
                )
            }
        }
    }

    fun convertEstimateToSaleInvoice(estimate: VoucherEntity) = convertSalesDocToSaleInvoice(estimate)

    fun convertSalesDocToSaleInvoice(sourceDoc: VoucherEntity) {
        val perm = if (sourceDoc.voucherType == VoucherType.PURCHASE_ORDER) "purchases.create" else "sales.create"
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            try {
                val matchedParty = uiState.value.parties.firstOrNull {
                    (sourceDoc.partyId > 0L && it.id == sourceDoc.partyId) ||
                        it.name.equals(sourceDoc.partyName, ignoreCase = true)
                }
                val newDocNo = repository.convertSalesDocToSaleInvoice(sourceDoc, matchedParty)
                val targetLabel = if (sourceDoc.voucherType == VoucherType.PURCHASE_ORDER) "Purchase Bill" else "Sale Invoice"
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "Converted ${sourceDoc.voucherNumber} to $targetLabel $newDocNo"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to convert document") }
            }
        }
    }

    fun settleCreditNote(creditNote: VoucherEntity) {
        val perm = if (creditNote.voucherType == VoucherType.DEBIT_NOTE) "purchases.edit" else "sales.edit"
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            try {
                repository.settleCreditNote(creditNote)
                val label = if (creditNote.voucherType == VoucherType.DEBIT_NOTE) "Debit Note" else "Credit Note"
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "$label ${creditNote.voucherNumber} marked as Settled"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to settle note") }
            }
        }
    }

    fun recordVoucher(
        party: PartyEntity?,
        partyNameFallback: String,
        voucherType: String,
        amount: Double,
        gstPercent: Int,
        note: String
    ) {
        if (amount <= 0.0) return
        val perm = when (voucherType) {
            VoucherType.SALE -> "sales.create"
            VoucherType.PURCHASE -> "purchases.create"
            else -> "payments.create"
        }
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            try {
                val savedId = repository.recordVoucher(party, partyNameFallback, voucherType, amount, gstPercent, note)
                val label = when (voucherType) {
                    VoucherType.SALE -> "Sale Invoice"
                    VoucherType.PURCHASE -> "Purchase Bill"
                    VoucherType.PAY_IN -> "Payment Receipt"
                    else -> "Payment Voucher"
                }
                val savedPair = repository.findLatestSavedVoucherWithLines(
                    voucherType = voucherType,
                    preferredDocNumber = "",
                    existingVoucherId = savedId.takeIf { it > 0L },
                    partyId = party?.id
                )
                controls.update {
                    it.copy(
                        activeVoucherCreateType = null,
                        snackbarMessage = "$label (${formatInr(amount)}) saved"
                    )
                }
                if (savedPair != null) {
                    _pendingWhatsAppShare.value = PendingWhatsAppShareEvent(
                        voucher = savedPair.first,
                        lineItems = savedPair.second,
                        party = party,
                        docTitle = label.uppercase(Locale.US)
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save voucher") }
            }
        }
    }

    fun savePaymentIn(
        existingVoucher: VoucherEntity? = null,
        party: PartyEntity?,
        voucherNumber: String,
        dateLabel: String,
        receivedAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedInvoice: VoucherEntity?,
        remarks: String,
        bankAccountId: String = "",
        referenceNumber: String = "",
        autoShareWhatsApp: Boolean = true
    ) {
        if (receivedAmount + discountAmount <= 0.009) return
        if (!checkPermission("payments.create")) return
        viewModelScope.launch {
            try {
                val savedId = repository.recordPaymentIn(
                    existingVoucher = existingVoucher,
                    party = party,
                    partyNameFallback = party?.name ?: "CASH CUSTOMER",
                    voucherNumber = voucherNumber,
                    dateLabel = dateLabel,
                    receivedAmount = receivedAmount,
                    discountAmount = discountAmount,
                    paymentMode = paymentMode,
                    linkedInvoice = linkedInvoice,
                    remarks = remarks,
                    bankAccountId = bankAccountId,
                    referenceNumber = referenceNumber
                )
                val savedPair = if (autoShareWhatsApp) {
                    repository.findLatestSavedVoucherWithLines(
                        voucherType = VoucherType.PAY_IN,
                        preferredDocNumber = voucherNumber,
                        existingVoucherId = savedId.takeIf { it > 0L } ?: existingVoucher?.id,
                        partyId = party?.id
                    )
                } else {
                    null
                }
                val displayPayNo = savedPair?.first?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
                    ?: voucherNumber.trim().ifBlank { "PAY-$savedId" }
                controls.update { current ->
                    current.copy(
                        currentScreen = current.returnScreenFromPaymentIn,
                        editingPaymentVoucherId = null,
                        snackbarMessage = if (existingVoucher != null) {
                            "Payment-In $displayPayNo (${formatInr(receivedAmount)}) updated"
                        } else {
                            "Receipt $displayPayNo (${formatInr(receivedAmount)}) saved"
                        }
                    )
                }
                if (savedPair != null) {
                    _pendingWhatsAppShare.value = PendingWhatsAppShareEvent(
                        voucher = savedPair.first,
                        lineItems = savedPair.second,
                        party = party,
                        docTitle = "PAYMENT RECEIPT"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save payment") }
            }
        }
    }

    fun deletePaymentIn(voucher: VoucherEntity) {
        if (!checkPermission("payments.delete")) return
        viewModelScope.launch {
            val matchedParty = uiState.value.parties.firstOrNull {
                (voucher.partyId > 0L && it.id == voucher.partyId) ||
                    it.name.equals(voucher.partyName, ignoreCase = true)
            }
            val blocked = repository.deleteVoucher(voucher, matchedParty)
            if (blocked != null) {
                controls.update { it.copy(snackbarMessage = blocked) }
                return@launch
            }
            controls.update { current ->
                current.copy(
                    snackbarMessage = "Receipt ${voucher.voucherNumber} deleted"
                )
            }
        }
    }

    fun deletePaymentOut(voucher: VoucherEntity) {
        if (!checkPermission("payments.delete")) return
        viewModelScope.launch {
            val matchedParty = uiState.value.parties.firstOrNull {
                (voucher.partyId > 0L && it.id == voucher.partyId) ||
                    it.name.equals(voucher.partyName, ignoreCase = true)
            }
            val blocked = repository.deleteVoucher(voucher, matchedParty)
            if (blocked != null) {
                controls.update { it.copy(snackbarMessage = blocked) }
                return@launch
            }
            controls.update { current ->
                current.copy(
                    snackbarMessage = "Payment-Out ${voucher.voucherNumber} deleted"
                )
            }
        }
    }

    fun saveEWayBill(
        party: PartyEntity?,
        partyNameFallback: String,
        ewbNumber: String,
        dateLabel: String,
        validUntilLabel: String,
        totalValue: Double,
        isDraft: Boolean,
        meta: EWayBillMeta
    ) {
        if (!checkPermission("sales.create")) return
        viewModelScope.launch {
            try {
                val savedNo = repository.saveEWayBill(
                    party = party,
                    partyNameFallback = partyNameFallback,
                    ewbNumber = ewbNumber,
                    dateLabel = dateLabel,
                    validUntilLabel = validUntilLabel,
                    totalValue = totalValue,
                    isDraft = isDraft,
                    meta = meta
                )
                controls.update { current ->
                    current.copy(
                        snackbarMessage = if (isDraft) {
                            "E-Way Bill Draft $savedNo saved (NIC Pending)"
                        } else {
                            "E-Way Bill $savedNo generated!"
                        }
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save E-Way Bill") }
            }
        }
    }

    fun updateEWayBillPartB(
        voucher: VoucherEntity,
        transportMode: String,
        vehicleNumber: String,
        transporterId: String
    ) {
        if (!checkPermission("sales.edit")) return
        viewModelScope.launch {
            try {
                repository.updateEWayBillPartB(voucher, transportMode, vehicleNumber, transporterId)
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "Updated Part-B vehicle for ${voucher.voucherNumber}"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to update Part-B") }
            }
        }
    }

    fun activateDraftEWayBill(voucher: VoucherEntity, officialEwbNumber: String = "") {
        if (!checkPermission("sales.edit")) return
        viewModelScope.launch {
            try {
                val newNo = repository.activateDraftEWayBill(voucher, officialEwbNumber)
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "Activated 12-Digit NIC EWB No: $newNo"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to activate E-Way Bill draft") }
            }
        }
    }

    fun cancelEWayBill(voucher: VoucherEntity) {
        if (!checkPermission("sales.edit")) return
        viewModelScope.launch {
            try {
                repository.cancelEWayBill(voucher)
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "E-Way Bill ${voucher.voucherNumber} cancelled under Rule 138(9)"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to cancel E-Way Bill") }
            }
        }
    }

    fun deleteEWayBill(voucher: VoucherEntity) {
        if (!checkPermission("sales.delete")) return
        viewModelScope.launch {
            try {
                val blocked = repository.deleteVoucher(voucher, null)
                if (blocked != null) {
                    controls.update { it.copy(snackbarMessage = blocked) }
                    return@launch
                }
                controls.update { current ->
                    current.copy(
                        snackbarMessage = "Deleted E-Way Bill ${voucher.voucherNumber}"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to delete E-Way Bill") }
            }
        }
    }

    fun savePurchaseVoucher(
        party: PartyEntity?,
        billNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        paidAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        stayOnScreen: Boolean = false,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        supplierInvoiceNo: String = "",
        supplierInvoiceDate: String = "",
        isBlockedItc: Boolean = false
    ) {
        if (totalAmount <= 0.0 && lineItems.isEmpty()) return
        if (!checkPermission("purchases.create")) return
        viewModelScope.launch {
            try {
                val savedId = repository.savePurchaseVoucher(
                    party = party,
                    billNumber = billNumber,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    totalAmount = totalAmount,
                    paidAmount = paidAmount,
                    gstPercent = gstPercent,
                    paymentType = paymentType,
                    notes = notes,
                    lineItems = lineItems,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    placeOfSupply = placeOfSupply,
                    isRcm = isRcm,
                    supplierInvoiceNo = supplierInvoiceNo,
                    supplierInvoiceDate = supplierInvoiceDate,
                    isBlockedItc = isBlockedItc
                )
                val resolvedBillNo = billNumber.trim().ifBlank { "BILL-$savedId" }
                controls.update { current ->
                    current.copy(
                        currentScreen = if (stayOnScreen) current.currentScreen else current.returnScreenFromCreateSale,
                        snackbarMessage = if (stayOnScreen) {
                            "Purchase $resolvedBillNo (${formatInr(totalAmount)}) saved! Ready for next entry"
                        } else {
                            "Purchase $resolvedBillNo (${formatInr(totalAmount)}) saved"
                        }
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save purchase") }
            }
        }
    }

    fun savePaymentOut(
        existingVoucher: VoucherEntity? = null,
        party: PartyEntity?,
        voucherNumber: String,
        dateLabel: String,
        paidAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedBill: VoucherEntity?,
        remarks: String,
        bankAccountId: String = "",
        referenceNumber: String = "",
        autoShareWhatsApp: Boolean = true
    ) {
        if (paidAmount + discountAmount <= 0.009) return
        if (!checkPermission("payments.create")) return
        viewModelScope.launch {
            try {
                val savedId = repository.recordPaymentOut(
                    existingVoucher = existingVoucher,
                    party = party,
                    partyNameFallback = party?.name ?: "CASH SUPPLIER",
                    voucherNumber = voucherNumber,
                    dateLabel = dateLabel,
                    paidAmount = paidAmount,
                    discountAmount = discountAmount,
                    paymentMode = paymentMode,
                    linkedBill = linkedBill,
                    remarks = remarks,
                    bankAccountId = bankAccountId,
                    referenceNumber = referenceNumber
                )
                val savedPair = if (autoShareWhatsApp) {
                    repository.findLatestSavedVoucherWithLines(
                        voucherType = VoucherType.PAY_OUT,
                        preferredDocNumber = voucherNumber,
                        existingVoucherId = savedId.takeIf { it > 0L } ?: existingVoucher?.id,
                        partyId = party?.id
                    )
                } else {
                    null
                }
                val displayPayNo = savedPair?.first?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
                    ?: voucherNumber.trim().ifBlank { "PAYOUT-$savedId" }
                controls.update { current ->
                    current.copy(
                        currentScreen = current.returnScreenFromPaymentIn,
                        editingPaymentVoucherId = null,
                        snackbarMessage = if (existingVoucher != null) {
                            "Payment-Out $displayPayNo (${formatInr(paidAmount)}) updated"
                        } else {
                            "Payment-Out $displayPayNo (${formatInr(paidAmount)}) saved"
                        }
                    )
                }
                if (savedPair != null) {
                    _pendingWhatsAppShare.value = PendingWhatsAppShareEvent(
                        voucher = savedPair.first,
                        lineItems = savedPair.second,
                        party = party,
                        docTitle = "PAYMENT VOUCHER"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to save payment") }
            }
        }
    }

    fun saveContraVoucher(
        existing: ContraVoucherEntity? = null,
        fromAccount: String,
        toAccount: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        narration: String = ""
    ) {
        if (!checkPermission("accounting.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val (_, msg) = repository.saveContraVoucher(existing, fromAccount, toAccount, amount, isoDate, narration)
            showMessage(msg)
        }
    }

    fun deleteContraVoucher(contra: ContraVoucherEntity) {
        if (!checkPermission("accounting.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteContraVoucher(contra)
                showMessage("Contra ${contra.voucherNo} deleted")
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.message ?: "Unable to delete Contra")
            }
        }
    }

    fun saveManualJournal(
        existing: ManualJournalEntity? = null,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        narration: String,
        lines: List<Triple<String, String, Pair<Double, Double>>>
    ) {
        if (!checkPermission("accounting.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val (_, msg) = repository.saveManualJournal(existing, isoDate, narration, lines)
            showMessage(msg)
        }
    }

    fun deleteManualJournal(mj: ManualJournalEntity) {
        if (!checkPermission("accounting.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteManualJournal(mj)
                showMessage("Journal ${mj.voucherNo} deleted")
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.message ?: "Unable to delete Journal")
            }
        }
    }

    fun saveDedicatedExpense(
        existing: ExpenseEntity? = null,
        category: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        paymentMode: String = "CASH",
        partyName: String = "",
        gstRate: Double = 0.0,
        notes: String = ""
    ) {
        if (!checkPermission("payments.create")) return
        viewModelScope.launch(Dispatchers.IO) {
            val (_, msg) = repository.saveExpense(existing, category, amount, isoDate, paymentMode, "", partyName, gstRate, notes)
            showMessage(msg)
        }
    }

    fun deleteDedicatedExpense(expense: ExpenseEntity) {
        if (!checkPermission("payments.create")) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteExpense(expense)
                showMessage("Expense ${expense.voucherNo} deleted")
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.message ?: "Unable to delete Expense")
            }
        }
    }

    fun saveDedicatedIncome(
        existing: IncomeEntity? = null,
        category: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        paymentMode: String = "CASH",
        partyName: String = "",
        gstRate: Double = 0.0,
        notes: String = ""
    ) {
        if (!checkPermission("payments.create")) return
        viewModelScope.launch(Dispatchers.IO) {
            val (_, msg) = repository.saveIncome(existing, category, amount, isoDate, paymentMode, "", partyName, gstRate, notes)
            showMessage(msg)
        }
    }

    fun deleteDedicatedIncome(income: IncomeEntity) {
        if (!checkPermission("payments.create")) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteIncome(income)
                showMessage("Income ${income.voucherNo} deleted")
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.message ?: "Unable to delete Income")
            }
        }
    }

    fun saveBankAccountRoom(
        existing: BankAccountEntity? = null,
        accountHolderName: String,
        bankName: String,
        accountType: String = "Current Account",
        accountNumber: String = "",
        ifscCode: String = "",
        branchName: String = "",
        openingBalance: Double = 0.0,
        upiId: String = "",
        isPrimary: Boolean = false
    ) {
        if (!checkPermission("settings.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            val (_, msg) = repository.saveBankAccount(existing, accountHolderName, bankName, accountType, accountNumber, ifscCode, branchName, openingBalance, DateAndSeriesUtils.todayIsoDate(), upiId, isPrimary)
            showMessage(msg)
        }
    }

    fun deleteBankAccountRoom(bank: BankAccountEntity) {
        if (!checkPermission("settings.manage")) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteBankAccount(bank)
            showMessage("Bank account ${bank.bankName} deleted")
        }
    }

    fun saveExpense(
        existing: VoucherEntity?,
        category: String,
        amount: Double,
        paymentMode: String = "CASH",
        notes: String = ""
    ) {
        if (amount <= 0.009) return
        val perm = if (existing != null) "payments.edit" else "payments.create"
        if (!checkPermission(perm)) return
        viewModelScope.launch {
            if (existing == null) {
                repository.recordExpense(
                    category = category,
                    amount = amount,
                    paymentMode = paymentMode,
                    notes = notes
                )
            } else {
                val cleanCat = category.trim().ifBlank { "General Expense" }
                val expNote = "[EXPENSE] $cleanCat" + if (notes.isNotBlank()) " • ${notes.trim()}" else ""
                repository.recordPaymentOut(
                    existingVoucher = existing,
                    party = null,
                    partyNameFallback = "EXPENSE: $cleanCat",
                    voucherNumber = existing.voucherNumber,
                    dateLabel = existing.dateLabel,
                    paidAmount = amount,
                    discountAmount = 0.0,
                    paymentMode = paymentMode,
                    linkedBill = null,
                    remarks = expNote
                )
            }
            controls.update {
                it.copy(
                    snackbarMessage = if (existing == null) {
                        "Expense $category (${formatInr(amount)}) recorded"
                    } else {
                        "Expense $category updated"
                    }
                )
            }
        }
    }

    fun recordExpense(
        category: String,
        amount: Double,
        dateLabel: String = DateAndSeriesUtils.todayDisplayDate(),
        paymentMode: String = "CASH",
        notes: String = "",
        bankAccountId: String = ""
    ) {
        if (amount <= 0.009) return
        if (!checkPermission("payments.create")) return
        viewModelScope.launch {
            try {
                repository.recordExpense(
                    category = category,
                    amount = amount,
                    dateLabel = dateLabel,
                    paymentMode = paymentMode,
                    notes = notes,
                    bankAccountId = bankAccountId
                )
                controls.update {
                    it.copy(
                        activeVoucherCreateType = null,
                        snackbarMessage = "Expense $category (${formatInr(amount)}) recorded"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to record expense") }
            }
        }
    }

    fun settleParty(party: PartyEntity) {
        if (!checkPermission("payments.create")) return
        viewModelScope.launch {
            try {
                repository.settleParty(party)
                controls.update {
                    it.copy(
                        snackbarMessage = "${party.name} marked as Settled"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to settle party") }
            }
        }
    }

    fun addStockItem(
        name: String,
        hsnCode: String,
        unit: String,
        quantity: Int,
        salePrice: Double,
        gstRate: Int,
        stockQuantity: Double? = null,
        itemCode: String = "",
        purchasePrice: Double = 0.0,
        mrp: Double = 0.0,
        wholesalePrice: Double = 0.0,
        barcode: String = "",
        category: String = "General",
        minStockAlert: Double = 5.0,
        isTaxInclusive: Boolean = false,
        trackInventory: Boolean = true,
        isService: Boolean = false,
        brand: String = ""
    ) {
        if (name.isBlank()) return
        if (!checkPermission("inventory.create")) return
        if (loadMergedSettingsPref("general_taxes_settings", "taxSettings").optBoolean("blockNewItems", false)) {
            showMessage("Creating new items is blocked by firm settings.")
            return
        }
        viewModelScope.launch {
            repository.addStockItem(
                name = name,
                hsnCode = hsnCode,
                unit = unit,
                quantity = quantity,
                salePrice = salePrice,
                gstRate = gstRate,
                stockQuantity = stockQuantity,
                itemCode = itemCode,
                purchasePrice = purchasePrice,
                mrp = mrp,
                wholesalePrice = wholesalePrice,
                barcode = barcode,
                category = category,
                minStockAlert = minStockAlert,
                isTaxInclusive = isTaxInclusive,
                trackInventory = trackInventory,
                isService = isService,
                brand = brand
            )
            controls.update { current ->
                current.copy(
                    currentScreen = if (current.currentScreen == AppScreen.ADD_ITEM_SERVICE) {
                        current.returnScreenFromAddItem
                    } else {
                        current.currentScreen
                    },
                    editingStockItemId = null,
                    showAddStockSheet = false,
                    snackbarMessage = "$name added to Item Master"
                )
            }
        }
    }

    fun importStockItems(rows: List<ImportItemRow>) {
        if (rows.isEmpty()) return
        if (!checkPermission("items.create")) return
        viewModelScope.launch {
            val (inserted, updated) = repository.bulkUpsertStockItems(rows)
            val summary = buildString {
                append("Item import complete: ")
                if (inserted > 0) append("$inserted new")
                if (inserted > 0 && updated > 0) append(", ")
                if (updated > 0) append("$updated updated")
            }
            controls.update { current ->
                current.copy(
                    currentScreen = AppScreen.ITEM_MASTER,
                    snackbarMessage = summary
                )
            }
        }
    }

    fun importParties(rows: List<ImportPartyRow>) {
        if (rows.isEmpty()) return
        if (!checkPermission("parties.create")) return
        viewModelScope.launch {
            val (inserted, updated) = repository.bulkUpsertParties(rows)
            val summary = buildString {
                append("Party sync complete: ")
                if (inserted > 0) append("$inserted new")
                if (inserted > 0 && updated > 0) append(", ")
                if (updated > 0) append("$updated updated")
                append(" (ledgers preserved)")
            }
            controls.update { current ->
                current.copy(
                    currentScreen = AppScreen.ALL_PARTIES,
                    snackbarMessage = summary
                )
            }
        }
    }

    fun adjustStockItem(
        item: StockItemEntity,
        deltaQty: Int,
        reason: String,
        valuationRate: Double = com.example.util.ItemDisplaySanitizer.resolveItemValuationRate(item),
        batchNumber: String = "",
        remarks: String = "",
        navigateBackAfter: Boolean = false,
        godownId: String = ""
    ) {
        if (deltaQty == 0) return
        if (!checkPermission("inventory.edit")) return
        viewModelScope.launch {
            try {
                val resultingQty = repository.adjustStockQuantity(item, deltaQty, godownId = godownId)
                val today = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
                val nowTime = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
                val fullReason = reason.trim().ifBlank { if (deltaQty > 0) "Physical Count Reconciliation" else "Manual Stock-Out" }
                val nextNo = (controls.value.stockAdjustments.size + 1).toString().padStart(3, '0')
                val resolvedRate = if (valuationRate > 0.0) {
                    valuationRate
                } else {
                    com.example.util.ItemDisplaySanitizer.resolveItemValuationRate(item)
                }
                val cleanSku = com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(item.itemCode, item.serverId).orEmpty()
                val record = StockAdjustmentRecord(
                    id = System.currentTimeMillis(),
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = item.hsnCode,
                    unit = item.unit,
                    deltaQty = deltaQty,
                    resultingQty = resultingQty,
                    reason = fullReason,
                    dateLabel = today,
                    valuationRate = resolvedRate,
                    batchNumber = batchNumber.trim(),
                    remarks = remarks.trim(),
                    sku = cleanSku,
                    timeLabel = nowTime,
                    voucherNumber = "#ADJ-2026-$nextNo",
                    adjustedBy = "Admin (Store Manager)"
                )
                val signPrefix = if (deltaQty > 0) "+$deltaQty" else "$deltaQty"
                controls.update { current ->
                    val nextAdjustments = listOf(record) + current.stockAdjustments
                    persistStockAdjustments(nextAdjustments)
                    current.copy(
                        currentScreen = if (navigateBackAfter) current.returnScreenFromAdjustStock else current.currentScreen,
                        selectedStockItemId = item.id,
                        stockAdjustments = nextAdjustments,
                        snackbarMessage = "${item.name} adjusted ($signPrefix ${item.unit})"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                controls.update { it.copy(snackbarMessage = e.message ?: "Unable to adjust stock") }
            }
        }
    }

    fun updateStockItem(
        existing: StockItemEntity,
        name: String,
        hsnCode: String,
        unit: String,
        salePrice: Double,
        gstRate: Int,
        itemCode: String = existing.itemCode,
        purchasePrice: Double = existing.purchasePrice,
        mrp: Double = existing.mrp,
        wholesalePrice: Double = existing.wholesalePrice,
        barcode: String = existing.barcode,
        category: String = existing.category,
        minStockAlert: Double = existing.minStockAlert,
        isTaxInclusive: Boolean = existing.isTaxInclusive,
        isService: Boolean = existing.isService,
        brand: String = existing.brand
    ) {
        if (name.isBlank()) return
        if (!checkPermission("inventory.edit")) return
        viewModelScope.launch {
            repository.updateStockItemDetails(
                existing = existing,
                name = name,
                hsnCode = hsnCode,
                unit = unit,
                salePrice = salePrice,
                gstRate = gstRate,
                itemCode = itemCode,
                purchasePrice = purchasePrice,
                mrp = mrp,
                wholesalePrice = wholesalePrice,
                barcode = barcode,
                category = category,
                minStockAlert = minStockAlert,
                isTaxInclusive = isTaxInclusive,
                isService = isService,
                brand = brand
            )
            controls.update { current ->
                current.copy(
                    currentScreen = if (current.currentScreen == AppScreen.ADD_ITEM_SERVICE) {
                        current.returnScreenFromAddItem
                    } else {
                        current.currentScreen
                    },
                    editingStockItemId = null,
                    snackbarMessage = "Updated ${name.trim()}"
                )
            }
        }
    }

    fun deleteStockItem(item: StockItemEntity) {
        if (!checkPermission("inventory.delete")) return
        viewModelScope.launch {
            val blockError = repository.deleteStockItem(item)
            if (blockError != null) {
                controls.update { it.copy(snackbarMessage = blockError) }
                return@launch
            }
            controls.update {
                it.copy(
                    currentScreen = if (it.currentScreen == AppScreen.ITEM_DETAILS) AppScreen.ITEM_MASTER else it.currentScreen,
                    selectedStockItemId = null,
                    snackbarMessage = "${item.name} deleted"
                )
            }
        }
    }

    fun addSerialImeiRecord(
        itemName: String,
        serialNumber: String,
        batchOrModel: String,
        status: String,
        partyOrLocation: String,
        identifierType: String = "IMEI",
        purchaseBill: String = "",
        warrantyExpiry: String = ""
    ) {
        if (itemName.isBlank() || serialNumber.isBlank()) return
        if (!checkPermission("inventory.create")) return
        val today = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
        val normalizedStatus = when (status.uppercase(Locale.getDefault())) {
            "AVAILABLE", "IN STOCK" -> "IN STOCK"
            "SOLD", "SOLD OUT" -> "SOLD OUT"
            else -> "RMA CLAIMED"
        }
        val roomStatus = when (normalizedStatus) {
            "SOLD OUT" -> "SOLD"
            "RMA CLAIMED" -> "RETURNED"
            else -> "IN_STOCK"
        }
        viewModelScope.launch(Dispatchers.IO) {
            val matchedItem = uiState.value.stockItems.firstOrNull {
                it.name.equals(itemName.trim(), ignoreCase = true)
            } ?: StockItemEntity(id = 0L, companyId = uiState.value.activeCompany.id, name = itemName.trim(), hsnCode = "", unit = "PCS", quantity = 1, salePrice = 0.0, gstRate = 18)
            repository.saveSerialRecord(
                item = matchedItem,
                serialNumber = serialNumber.trim().uppercase(Locale.getDefault()),
                imei1 = if (identifierType.equals("IMEI", ignoreCase = true)) serialNumber.trim() else "",
                status = roomStatus,
                warrantyExpiryDate = warrantyExpiry.trim(),
                notes = "$batchOrModel • $partyOrLocation"
            )
        }
        val record = SerialImeiRecord(
            id = System.currentTimeMillis(),
            itemName = itemName.trim(),
            serialNumber = serialNumber.trim().uppercase(Locale.getDefault()),
            batchOrModel = batchOrModel.trim().ifBlank { "BATCH-2026" },
            status = normalizedStatus,
            partyOrLocation = partyOrLocation.trim().ifBlank { "Rack: A-14" },
            dateLabel = today,
            identifierType = identifierType,
            variantSku = batchOrModel.trim().ifBlank { "Standard • SKU: BX-SN-NEW" },
            purchaseBill = purchaseBill.trim(),
            purchaseMeta = "$today • Direct Purchase",
            saleInvoice = "",
            saleMeta = when (normalizedStatus) {
                "SOLD OUT" -> "$today • Walk-in Customer"
                "RMA CLAIMED" -> "Sent to Service Hub"
                else -> "Available to allocate"
            },
            warrantyTitle = if (normalizedStatus == "SOLD OUT") "Brand Warranty" else "Warranty expires",
            warrantyExpiry = warrantyExpiry.trim(),
            warrantyBadge = if (normalizedStatus == "SOLD OUT") "REGISTERED" else "365 days left",
            hasActiveWarranty = warrantyExpiry.isNotBlank() && normalizedStatus != "RMA CLAIMED"
        )
        controls.update { current ->
            val nextSerials = listOf(record) + current.serialImeiRecords
            persistSerialImeiRecords(nextSerials)
            current.copy(
                serialImeiRecords = nextSerials,
                snackbarMessage = "$identifierType ${record.serialNumber} registered"
            )
        }
    }

    fun updateSerialRecordStatus(recordId: Long, newStatus: String) {
        if (!checkPermission("inventory.update")) return
        val roomStatus = when (newStatus.uppercase(Locale.getDefault())) {
            "SOLD", "SOLD OUT" -> "SOLD"
            "RMA CLAIMED", "RETURNED" -> "RETURNED"
            else -> "IN_STOCK"
        }
        val displayStatus = when (roomStatus) {
            "SOLD" -> "SOLD OUT"
            "RETURNED" -> "RMA CLAIMED"
            else -> "IN STOCK"
        }
        viewModelScope.launch(Dispatchers.IO) {
            val entity = database.buildXDao()
                .observeSerialRecordsByCompany(uiState.value.activeCompany.id)
                .first()
                .firstOrNull { it.id == recordId }
            if (entity != null) {
                repository.updateSerialStatus(entity, roomStatus)
            }
        }
        controls.update { current ->
            val nextSerials = current.serialImeiRecords.map { rec ->
                if (rec.id == recordId) rec.copy(status = displayStatus) else rec
            }
            persistSerialImeiRecords(nextSerials)
            current.copy(
                serialImeiRecords = nextSerials,
                snackbarMessage = "Serial status updated to $displayStatus"
            )
        }
    }

    fun deleteSerialRecord(recordId: Long) {
        if (!checkPermission("inventory.delete")) return
        viewModelScope.launch(Dispatchers.IO) {
            val entity = database.buildXDao()
                .observeSerialRecordsByCompany(uiState.value.activeCompany.id)
                .first()
                .firstOrNull { it.id == recordId }
            if (entity != null) {
                repository.deleteSerialRecord(entity)
            }
        }
        controls.update { current ->
            val nextSerials = current.serialImeiRecords.filterNot { it.id == recordId }
            persistSerialImeiRecords(nextSerials)
            current.copy(
                serialImeiRecords = nextSerials,
                snackbarMessage = "Serial record removed"
            )
        }
    }

    fun openLoyaltyAccountDetail(partyId: Long) {
        controls.update {
            it.copy(
                selectedLoyaltyPartyId = partyId,
                currentScreen = AppScreen.LOYALTY_ACCOUNT_DETAIL,
                showQuickCreate = false
            )
        }
    }

    fun navigateBackFromLoyaltyDetail() {
        controls.update {
            it.copy(currentScreen = AppScreen.LOYALTY_POINTS)
        }
    }

    fun toggleLoyaltyEngine() {
        if (!checkPermission("settings.manage")) return
        controls.update { current ->
            val next = !current.loyaltyEngineEnabled
            persistLoyaltyState(next, current.loyaltyAccrualPercent, current.loyaltyPointValueInr, current.loyaltyOverrides)
            current.copy(
                loyaltyEngineEnabled = next,
                snackbarMessage = if (next) "Global Loyalty Engine enabled" else "Global Loyalty Engine paused"
            )
        }
    }

    fun updateLoyaltySettings(accrualPercent: Double, pointValueInr: Double) {
        if (!checkPermission("settings.manage")) return
        controls.update { current ->
            val safeAccrual = accrualPercent.coerceIn(0.1, 20.0)
            val safeValue = pointValueInr.coerceIn(0.5, 500.0)
            persistLoyaltyState(current.loyaltyEngineEnabled, safeAccrual, safeValue, current.loyaltyOverrides)
            current.copy(
                loyaltyAccrualPercent = safeAccrual,
                loyaltyPointValueInr = safeValue,
                snackbarMessage = "Loyalty rulebook updated (${String.format(Locale.US, "%.1f", safeAccrual)}% • 1 pt = ₹${String.format(Locale.US, "%.2f", safeValue)})"
            )
        }
    }

    fun creditOrRedeemLoyaltyPoints(
        partyId: Long,
        points: Int,
        isRedeem: Boolean,
        reason: String
    ) {
        if (points <= 0) return
        if (!checkPermission("parties.edit")) return
        val account = uiState.value.loyaltyAccounts.firstOrNull { it.partyId == partyId } ?: return
        if (isRedeem && points > account.availablePoints) {
            showMessage("Cannot redeem more than available balance (${account.availablePoints} pts)")
            return
        }
        val delta = if (isRedeem) -points else points
        val nextBal = (account.availablePoints + delta).coerceAtLeast(0)
        viewModelScope.launch(Dispatchers.IO) {
            val partyEntity = uiState.value.parties.firstOrNull { it.id == partyId }
            if (partyEntity != null && !WindowsLoyaltyEngine.isWalkInParty(partyEntity.id, partyEntity.name)) {
                val ptVal = WindowsLoyaltyEngine.parseConfig(uiState.value.activeFirmSettings).pointValueRupees
                repository.recordLoyaltyTransaction(
                    party = partyEntity,
                    type = if (isRedeem) "REDEEM" else "EARN",
                    points = points.toDouble(),
                    monetaryValue = WindowsInvoiceMathEngine.roundMoney(points * ptVal),
                    newBalance = nextBal.toDouble(),
                    notes = reason.trim().ifBlank {
                        if (isRedeem) "Manual loyalty redemption" else "Manual loyalty credit"
                    }
                )
            }
        }
        controls.update { current ->
            current.copy(
                snackbarMessage = if (isRedeem) {
                    "Redeemed $points pts from ${account.partyName}"
                } else {
                    "Successfully credited $points pts to ${account.partyName}"
                }
            )
        }
    }

    fun togglePartyLoyaltyActive(partyId: Long) {
        val account = uiState.value.loyaltyAccounts.firstOrNull { it.partyId == partyId } ?: return
        val nextActive = !account.isActive
        controls.update { current ->
            val prev = current.loyaltyOverrides[partyId] ?: LoyaltyAccountOverride(isActive = account.isActive)
            val nextOverrides = current.loyaltyOverrides + (partyId to prev.copy(isActive = nextActive))
            persistLoyaltyState(current.loyaltyEngineEnabled, current.loyaltyAccrualPercent, current.loyaltyPointValueInr, nextOverrides)
            current.copy(
                loyaltyOverrides = nextOverrides,
                snackbarMessage = if (nextActive) {
                    "Loyalty reactivated for ${account.partyName}"
                } else {
                    "Loyalty deactivated for ${account.partyName}"
                }
            )
        }
    }

    fun togglePartyLoyaltyAutoApply(partyId: Long) {
        val account = uiState.value.loyaltyAccounts.firstOrNull { it.partyId == partyId } ?: return
        val nextAuto = !account.autoApplyCheckout
        controls.update { current ->
            val prev = current.loyaltyOverrides[partyId] ?: LoyaltyAccountOverride(autoApplyCheckout = account.autoApplyCheckout)
            val nextOverrides = current.loyaltyOverrides + (partyId to prev.copy(autoApplyCheckout = nextAuto))
            persistLoyaltyState(current.loyaltyEngineEnabled, current.loyaltyAccrualPercent, current.loyaltyPointValueInr, nextOverrides)
            current.copy(
                loyaltyOverrides = nextOverrides,
                snackbarMessage = if (nextAuto) "Auto-apply on checkout enabled" else "Auto-apply on checkout disabled"
            )
        }
    }

    private fun buildLoyaltyAccountForParty(
        party: PartyEntity,
        index: Int,
        latestSale: VoucherEntity?,
        roomTxs: List<LoyaltyTransactionEntity>,
        override: LoyaltyAccountOverride?
    ): LoyaltyCustomerAccount {
        val ledgerSummary = WindowsLoyaltyEngine.summarizePartyLedger(roomTxs)
        val mappedTxs = roomTxs
            .filter { !it.isDeleted }
            .sortedByDescending { it.id }
            .map { tx ->
                val normType = tx.type.trim().uppercase(Locale.US)
                val isOutflow = normType in setOf("REDEEM", "REDEEMED", "REDEMPTION", "ADJUST_DEDUCT", "REVERSE_EARN")
                val pts = abs(tx.points.toInt())
                LoyaltyTransaction(
                    id = tx.id,
                    partyId = party.id,
                    partyName = party.name,
                    type = normType,
                    title = when (normType) {
                        "EARN", "EARNED" -> if (tx.invoiceNo.isNotBlank()) "Earned on ${tx.invoiceNo}" else "Points Earned"
                        "REDEEM", "REDEEMED", "REDEMPTION" -> if (tx.invoiceNo.isNotBlank()) "Redeemed on ${tx.invoiceNo}" else "Points Redeemed"
                        "REVERSE_EARN" -> if (tx.invoiceNo.isNotBlank()) "CN Reversal (${tx.invoiceNo})" else "Credit Note Reversal"
                        "REVERSE_REDEEM" -> "Redemption Reversal"
                        else -> "Loyalty Adjustment"
                    },
                    pointsDelta = if (isOutflow) -pts else pts,
                    balanceAfter = tx.balanceAfter.toInt().coerceAtLeast(0),
                    referenceNote = tx.notes.ifBlank { tx.invoiceNo.ifBlank { "Loyalty ledger entry" } },
                    dateLabel = tx.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
                    statusLabel = when (normType) {
                        "REVERSE_EARN", "REVERSE_REDEEM" -> "Reversed"
                        "REDEEM", "REDEEMED", "REDEMPTION" -> "Redeemed"
                        else -> "Posted"
                    }
                )
            }

        return LoyaltyCustomerAccount(
            partyId = party.id,
            partyName = party.name,
            area = party.area,
            partyGroup = party.partyGroup,
            phone = party.phone,
            gstin = party.gstin,
            accountCode = "#LP-${(9830 + party.id)}",
            tier = ledgerSummary.tier,
            isActive = override?.isActive ?: true,
            autoApplyCheckout = override?.autoApplyCheckout ?: true,
            earnedPoints = ledgerSummary.earnedPoints,
            redeemedPoints = ledgerSummary.redeemedPoints,
            expiringSoonPoints = 0,
            lastBillDate = latestSale?.dateLabel ?: "No bills yet",
            lastBillRef = latestSale?.voucherNumber ?: "—",
            transactions = mappedTxs
        )
    }
}

private fun defaultStockAdjustments(): List<StockAdjustmentRecord> = emptyList()

private fun defaultSerialImeiRecords(): List<SerialImeiRecord> = emptyList()

/** Formats an absolute non-negative integer into Indian comma grouping (e.g. 112033 -> "1,12,033"). */
fun formatIndianLong(value: Long): String {
    if (value < 1000L) return value.toString()
    val raw = value.toString()
    val len = raw.length
    val prefixLen = len - 3
    val sb = StringBuilder(len + (prefixLen / 2) + 1)
    var idx = 0
    if (prefixLen % 2 == 1) {
        sb.append(raw[0])
        idx = 1
        if (prefixLen > 1) sb.append(',')
    }
    while (idx < prefixLen) {
        sb.append(raw[idx]).append(raw[idx + 1])
        idx += 2
        if (idx < prefixLen) sb.append(',')
    }
    sb.append(',').append(raw, prefixLen, len)
    return sb.toString()
}

/** Formats numbers into Indian Rupee comma grouping with configurable decimal places.
 *  When decimalPlaces is not specified (default 2), behaves exactly as before.
 *  Display formatting only — never changes actual calculation or stored precision.
 */
fun formatInr(amount: Double, decimalPlaces: Int = 2, includeDecimals: Boolean = true): String {
    if (!amount.isFinite()) return if (includeDecimals) "₹ 0.${"0".repeat(decimalPlaces.coerceAtLeast(0))}" else "₹ 0"
    val negative = amount < 0.0
    val absAmount = abs(amount)
    val scale = 10.0.pow(decimalPlaces.coerceAtLeast(0).toDouble())
    val totalUnits = (absAmount * scale).roundToLong()
    val units = totalUnits / scale.toLong()
    val remainder = totalUnits % scale.toLong()
    val formattedInt = formatIndianLong(units)
    val sb = StringBuilder(formattedInt.length + 8 + decimalPlaces)
    if (negative) sb.append("-₹ ") else sb.append("₹ ")
    sb.append(formattedInt)
    if (includeDecimals && decimalPlaces > 0) {
        sb.append('.')
        val remStr = remainder.toString().padStart(decimalPlaces.coerceAtLeast(0), '0')
        sb.append(remStr.take(decimalPlaces.coerceAtLeast(0)))
    }
    return sb.toString()
}

/** Formats an amount using the user's saved decimal places setting from General & Taxes. */
fun formatInr(context: android.content.Context, amount: Double, firmKey: String = "local_0", includeDecimals: Boolean = true): String {
    val dp = DecimalPlacesUtils.getDecimalPlaces(context, firmKey)
    return formatInr(amount, dp, includeDecimals)
}

private fun defaultCompanyProfiles(): List<CompanyProfile> = listOf(
    CompanyProfile(
        id = 0,
        name = "My Business",
        email = "",
        planBadge = "SETUP",
        phone = "",
        gstin = "",
        businessType = "",
        businessCategory = "",
        fullAddress = "",
        city = "",
        pincode = "",
        state = "",
        bankAccounts = emptyList()
    )
)

private fun defaultStaffMembers(): List<StaffMember> = emptyList()


