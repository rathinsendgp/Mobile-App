package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

/**
 * Canonical Centralized Settings Registry for Android (1:1 mirror of server/settings/settingsRegistry.ts).
 * Enforces canonical defaults, 5-level scope precedence, normalization (e.g. Upward->Ceiling),
 * and identifies DEVICE_LOCAL_ONLY keys that must never leak across devices.
 */
object SettingsRegistry {

    enum class Scope(val wireName: String, val precedence: Int) {
        GLOBAL("GLOBAL", 0),
        FIRM("FIRM", 1),
        FINANCIAL_YEAR("FINANCIAL_YEAR", 2),
        USER("USER", 3),
        DEVICE("DEVICE", 4);

        companion object {
            fun fromWire(raw: String): Scope =
                entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: FIRM
        }
    }

    enum class SyncPolicy(val wireName: String) {
        SYNC_BIDIRECTIONAL("SYNC_BIDIRECTIONAL"),
        SYNC_HOST_AUTHORITATIVE("SYNC_HOST_AUTHORITATIVE"),
        DEVICE_LOCAL_ONLY("DEVICE_LOCAL_ONLY")
    }

    enum class ConflictPolicy(val wireName: String) {
        REJECT_ON_STALE_REVISION("REJECT_ON_STALE_REVISION"),
        OWNER_ADMIN_WINS("OWNER_ADMIN_WINS"),
        FIELD_MERGE_WITH_AUDIT("FIELD_MERGE_WITH_AUDIT"),
        LOCAL_ONLY("LOCAL_ONLY")
    }

    data class SettingSpec(
        val settingId: String,
        val settingKey: String,
        val category: String,
        val dataType: String,
        val defaultJson: String,
        val scope: Scope,
        val schemaVersion: Int = 1,
        val syncPolicy: SyncPolicy = SyncPolicy.SYNC_BIDIRECTIONAL,
        val conflictPolicy: ConflictPolicy = ConflictPolicy.REJECT_ON_STALE_REVISION
    )

    val specs: List<SettingSpec> = listOf(
        SettingSpec("SET_FIRM_MULTI_ENABLED", "firm.multiFirmEnabled", "COMPANY_FIRM", "boolean", "true", Scope.GLOBAL, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.OWNER_ADMIN_WINS),
        SettingSpec("SET_FIRM_ACTIVE_ID", "device.activeFirmId", "DEVICE_LAN", "string", "\"firm_primary_default\"", Scope.DEVICE, 1, SyncPolicy.DEVICE_LOCAL_ONLY, ConflictPolicy.LOCAL_ONLY),
        SettingSpec("SET_GEN_DECIMAL_PLACES", "general.decimalPlaces", "GENERAL", "integer", "2", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_CURRENCY", "general.currency", "GENERAL", "string", "\"INR (₹)\"", Scope.FIRM),
        SettingSpec("SET_GEN_PARTY_GSTIN_FIELD", "general.partyGstinFieldEnabled", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_PARTY_GSTIN_REQ", "general.partyGstinMandatory", "GENERAL", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_GEN_STOP_NEG_STOCK", "general.stopSaleOnNegativeStock", "GENERAL", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_GEN_BLOCK_NEW_ITEMS", "general.blockNewItemsFromTxn", "GENERAL", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_BLOCK_NEW_PARTIES", "general.blockNewPartiesFromTxn", "GENERAL", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_ESTIMATE_ENABLE", "general.estimateQuotation", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_PROFORMA_ENABLE", "general.proformaInvoice", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_CHALLAN_ENABLE", "general.deliveryChallan", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_CHALLAN_PRINT_AMT", "general.printAmountOnChallan", "GENERAL", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_SALE_ORDER_ENABLE", "general.saleOrder", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_PURCH_ORDER_ENABLE", "general.purchaseOrder", "GENERAL", "boolean", "true", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_GODOWN_ENABLED", "general.godownManagementEnabled", "GENERAL", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_GODOWN_TRANSFER", "general.godownTransferEnabled", "GENERAL", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_GODOWN_DEFAULTS", "inventory.godownDefaults", "GENERAL", "json_object", "{\"defaultPurchaseGodownId\":\"\",\"defaultSalesGodownId\":\"\",\"allocationMode\":\"SMART\",\"godownDefaultAllocationEnabled\":true}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_GEN_SCREEN_SCALE", "device.screenScale", "DEVICE_LAN", "integer", "100", Scope.DEVICE, 1, SyncPolicy.DEVICE_LOCAL_ONLY, ConflictPolicy.LOCAL_ONLY),
        SettingSpec("SET_TAX_ENABLE_GST", "tax.enableGstOnInvoices", "TAX_GST", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_TAX_HSN_ENFORCE", "tax.enableHsnEnforcement", "TAX_GST", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_TAX_POS_AUTO", "tax.enablePosDetermination", "TAX_GST", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_TAX_RCM_ENABLE", "tax.enableRcm", "TAX_GST", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_TAX_CESS_ENABLE", "tax.enableAdditionalCess", "TAX_GST", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_TAX_DEFAULT_CESS", "tax.defaultCessRate", "TAX_GST", "number", "0", Scope.FIRM),
        SettingSpec("SET_TAX_COMPOSITION", "tax.enableCompositionScheme", "TAX_GST", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_TAX_COMP_RATE", "tax.compositionTaxRate", "TAX_GST", "number", "1.0", Scope.FIRM),
        SettingSpec("SET_TAX_COMP_BIZ_TYPE", "tax.compositionBusinessType", "TAX_GST", "enum", "\"Trader\"", Scope.FIRM),
        SettingSpec("SET_TAX_BUSINESS_STATE", "tax.businessState", "TAX_GST", "string", "\"West Bengal (19)\"", Scope.FIRM),
        SettingSpec("SET_TAX_DEFAULT_SLAB", "tax.defaultTaxSlab", "TAX_GST", "string", "\"18%\"", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_TAX_MASTER_SLABS", "tax.masterTaxRates", "TAX_GST", "json_array", "[]", Scope.FIRM),
        SettingSpec("SET_TAX_CUSTOM_SLABS", "tax.customSlabs", "TAX_GST", "json_array", "[]", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_TAX_CLASSIFICATIONS", "tax.gstClassifications", "TAX_GST", "json_array", "[]", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_TXN_DOC_CONFIGS", "transaction.docConfigs", "TRANSACTION", "json_object", "{}", Scope.FINANCIAL_YEAR, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE),
        SettingSpec("SET_TXN_TAX_INCLUSIVE", "transaction.defaultTaxInclusive", "TRANSACTION", "boolean", "false", Scope.FIRM),
        SettingSpec("SET_TXN_ROUND_OFF_ON", "transaction.roundOffEnabled", "TRANSACTION", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_TXN_ROUND_OFF_METHOD", "transaction.roundOffMethod", "TRANSACTION", "enum", "\"Nearest\"", Scope.FIRM, 2),
        SettingSpec("SET_TXN_ROUND_OFF_STEP", "transaction.roundOffStep", "TRANSACTION", "integer", "1", Scope.FIRM),
        SettingSpec("SET_TXN_HEADER_FLAGS", "transaction.headerSettings", "TRANSACTION", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_TXN_ITEM_FLAGS", "transaction.itemSettings", "TRANSACTION", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_ITEM_MODULE_CONFIG", "item.settings", "ITEM", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_PARTY_CONFIG", "party.settings", "PARTY_LOYALTY", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_LOYALTY_CONFIG", "loyalty.config", "PARTY_LOYALTY", "json_object", "{\"enableLoyalty\":true,\"earningRateAmount\":100,\"pointValueRupees\":1.0,\"minBillThreshold\":0,\"maxRedemptionCap\":100,\"calcBasis\":\"Taxable Subtotal\"}", Scope.FIRM),
        SettingSpec("SET_PRINT_BRANDING_CONFIG", "print.settings", "PRINT", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_DEV_PRINTER_HARDWARE", "device.printerHardware", "DEVICE_LAN", "json_object", "{\"printerType\":\"laser\",\"thermalWidth\":\"80mm\",\"doNotShowInvoicePreview\":false,\"quickEntry\":false}", Scope.DEVICE, 1, SyncPolicy.DEVICE_LOCAL_ONLY, ConflictPolicy.LOCAL_ONLY),
        SettingSpec("SET_PRINT_COLUMNS_FY", "print.columnCustomization", "PRINT", "json_object", "{}", Scope.FINANCIAL_YEAR, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_ACC_FY_LOCK", "accounting.fyLocked", "FINANCIAL_YEAR", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE, ConflictPolicy.OWNER_ADMIN_WINS),
        SettingSpec("SET_ACC_FY_LOCK_DATE", "accounting.fyLockDate", "FINANCIAL_YEAR", "date", "\"\"", Scope.FIRM, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE, ConflictPolicy.OWNER_ADMIN_WINS),
        SettingSpec("SET_ACC_ACTIVE_FY", "accounting.financialYearLabel", "FINANCIAL_YEAR", "string", "\"2026-27\"", Scope.USER, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_ACC_DOUBLE_ENTRY", "accounting.enableDoubleEntryPosting", "ACCOUNTING", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_ACC_CASH_CEILING", "accounting.cashCeilingEnforced", "ACCOUNTING", "boolean", "true", Scope.FIRM),
        SettingSpec("SET_ACC_CASH_LIMIT", "accounting.cashCeilingLimit", "ACCOUNTING", "number", "200000", Scope.FIRM),
        SettingSpec("SET_ACC_STOCK_VALUATION", "accounting.stockValuationMethod", "ACCOUNTING", "enum", "\"FIFO\"", Scope.FIRM, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE),
        SettingSpec("SET_ACC_EXPORT_CONFIG", "accounting.exportConfig", "ACCOUNTING", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_CASH_OPENING", "accounting.cashOpeningBalance", "ACCOUNTING", "json_object", "{\"openingBalance\":0,\"asOfDate\":\"2026-04-01\"}", Scope.FIRM),
        SettingSpec("SET_RBAC_USER_MGMT", "rbac.userManagementEnabled", "USER_RBAC", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE, ConflictPolicy.OWNER_ADMIN_WINS),
        SettingSpec("SET_RBAC_USER_FILTER", "rbac.userFilterEnabled", "USER_RBAC", "boolean", "false", Scope.FIRM, 1, SyncPolicy.SYNC_HOST_AUTHORITATIVE, ConflictPolicy.OWNER_ADMIN_WINS),
        SettingSpec("SET_MSG_TXN_CONFIG", "notifications.transactionMessages", "NOTIFICATIONS", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_REM_SERVICE_CONFIG", "notifications.serviceReminders", "NOTIFICATIONS", "json_object", "{}", Scope.FIRM, 1, SyncPolicy.SYNC_BIDIRECTIONAL, ConflictPolicy.FIELD_MERGE_WITH_AUDIT),
        SettingSpec("SET_DEV_BACKUP_LOCAL", "device.localBackupSettings", "BACKUP", "json_object", "{}", Scope.DEVICE, 1, SyncPolicy.DEVICE_LOCAL_ONLY, ConflictPolicy.LOCAL_ONLY),
        SettingSpec("SET_DEV_LAN_CONFIG", "device.lanHostClientConfig", "DEVICE_LAN", "json_object", "{}", Scope.DEVICE, 1, SyncPolicy.DEVICE_LOCAL_ONLY, ConflictPolicy.LOCAL_ONLY)
    )

    private val byId = specs.associateBy { it.settingId }

    fun getSpec(settingId: String): SettingSpec? = byId[settingId]

    fun isDeviceLocalOnly(settingId: String): Boolean =
        byId[settingId]?.syncPolicy == SyncPolicy.DEVICE_LOCAL_ONLY

    /**
     * Normalizes round-off method so Android legacy "Upward"/"Downward" and Windows "Ceiling"/"Floor"
     * behave identically in math and sync.
     */
    fun normalizeRoundOffMethod(raw: String): String = when (raw.trim().lowercase()) {
        "ceiling", "up", "upward" -> "Ceiling"
        "floor", "down", "downward" -> "Floor"
        else -> "Nearest"
    }

    /**
     * Parses round-off step uniformly to canonical steps 1 | 5 | 10.
     */
    fun normalizeRoundOffStep(raw: String): Int {
        val cleaned = raw.trim()
        val parsed = cleaned.toDoubleOrNull()
        return when {
            cleaned == "10" || cleaned == "100" || parsed == 10.0 || parsed == 100.0 -> 10
            cleaned == "5" || parsed == 5.0 -> 5
            else -> 1
        }
    }

    /** Unified loyalty defaults matching Windows partySettingsService.ts */
    const val DEFAULT_LOYALTY_ENABLED = true
    const val DEFAULT_LOYALTY_EARN_RUPEES_PER_POINT = 100
    const val DEFAULT_LOYALTY_POINT_CASH_VALUE = 1.0
    const val DEFAULT_LOYALTY_MIN_BILL_THRESHOLD = 0.0
    const val DEFAULT_LOYALTY_MAX_REDEMPTION_CAP_PCT = 100.0
    const val DEFAULT_LOYALTY_CALC_BASIS = "Taxable Subtotal"
    const val DEFAULT_PAYMENT_TERMS_DAYS = 30
    const val DEFAULT_CASH_CEILING_ENFORCED = true
    const val DEFAULT_SALE_ORDER_ENABLED = true
}
