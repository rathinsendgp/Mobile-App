package com.example.data

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        PartyEntity::class,
        VoucherEntity::class,
        StockItemEntity::class,
        FirmCacheEntity::class,
        OfflineOutboxEntity::class,
        SyncCursorEntity::class,
        SyncConflictEntity::class,
        VoucherLineItemEntity::class,
        VoucherAllocationEntity::class,
        StockMovementEntity::class,
        JournalVoucherEntity::class,
        JournalLineEntity::class,
        FirmSettingsEntity::class,
        EWayBillEntity::class,
        StaffMemberEntity::class,
        SerialImeiEntity::class,
        LoyaltyTransactionEntity::class,
        PartyGroupEntity::class,
        ContraVoucherEntity::class,
        ManualJournalEntity::class,
        ExpenseEntity::class,
        IncomeEntity::class,
        BankAccountEntity::class,
        SettingEntryEntity::class,
        SettingAuditHistoryEntity::class,
        SyncOriginCursorEntity::class,
        GodownEntity::class,
        GodownUserEntity::class,
        ProductGodownStockEntity::class,
        StockTransferEntity::class,
        StockTransferItemEntity::class,
        StockReservationEntity::class,
        StockAdjustmentRecordEntity::class,
        StockReconciliationEntity::class,
        StockBatchEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class BuildXDatabase : RoomDatabase() {
    abstract fun buildXDao(): BuildXDao
    abstract fun godownDao(): GodownDao

    companion object {
        @Volatile
        private var INSTANCE: BuildXDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE parties ADD COLUMN companyId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN companyId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN companyId INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Safe non-destructive Room v3 -> v4 migration for Unified LAN + Offline Sync architecture.
         * Adds sync metadata columns to existing tables and creates persistent outbox, cursor,
         * firm cache, and conflict tables without dropping any user data.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Additive sync metadata on parties
                db.execSQL("ALTER TABLE parties ADD COLUMN serverId TEXT")
                db.execSQL("ALTER TABLE parties ADD COLUMN firmId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE parties ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")
                db.execSQL("ALTER TABLE parties ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE parties ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")

                // 2. Additive sync metadata on vouchers
                db.execSQL("ALTER TABLE vouchers ADD COLUMN serverId TEXT")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN firmId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN localTempRef TEXT")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN officialDocNo TEXT")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN payloadJson TEXT NOT NULL DEFAULT ''")

                // 3. Additive sync metadata on stock_items
                db.execSQL("ALTER TABLE stock_items ADD COLUMN serverId TEXT")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN firmId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN itemCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN purchasePrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")

                // 4. Firm cache table (maps Host firmId -> local Android companyId)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS firms_cache (
                        firmId TEXT NOT NULL PRIMARY KEY,
                        localCompanyId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        gstin TEXT NOT NULL DEFAULT '',
                        phone TEXT NOT NULL DEFAULT '',
                        state TEXT NOT NULL DEFAULT 'West Bengal',
                        role TEXT NOT NULL DEFAULT 'VIEWER',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                // 5. Persistent offline operation outbox (never deletes pending ops before Host confirm)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_outbox (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        operationId TEXT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        firmId TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        localEntityId INTEGER NOT NULL DEFAULT 0,
                        serverEntityId TEXT,
                        localTempRef TEXT,
                        operationType TEXT NOT NULL,
                        baseVersion INTEGER NOT NULL DEFAULT 1,
                        payloadJson TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        attemptCount INTEGER NOT NULL DEFAULT 0,
                        lastError TEXT,
                        officialDocNo TEXT,
                        serverSequence INTEGER,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_outbox_opId ON offline_outbox(operationId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_outbox_idemp ON offline_outbox(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_outbox_firm_status ON offline_outbox(firmId, status)")

                // 6. Per-firm monotonic sync cursor checkpoints
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_cursors (
                        firmId TEXT NOT NULL PRIMARY KEY,
                        lastConfirmedCursor INTEGER NOT NULL DEFAULT 0,
                        lastSyncedAt INTEGER NOT NULL DEFAULT 0,
                        lastBootstrapAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                // 7. Explicit sync conflicts table for user review & safe recovery
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_conflicts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        operationId TEXT NOT NULL,
                        firmId TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        localEntityId INTEGER NOT NULL DEFAULT 0,
                        serverEntityId TEXT,
                        localTempRef TEXT,
                        errorCode TEXT NOT NULL,
                        message TEXT NOT NULL,
                        localPayloadJson TEXT NOT NULL,
                        serverRecordJson TEXT NOT NULL DEFAULT '{}',
                        status TEXT NOT NULL DEFAULT 'OPEN',
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Safe non-destructive Room v4 -> v5 migration for full Windows EXE business parity:
         * - Splits Party opening balance vs current balance and adds GST/address/credit fields
         * - Adds Voucher GST breakdown (taxable/CGST/SGST/IGST/cess/discount/roundOff/POS/RCM/ISO date)
         * - Adds fractional Stock quantity + MRP/wholesale/category/taxInclusive/service flags
         * - Adds Firm RBAC permissionsJson + address/PAN/stateCode
         * - Creates voucher_line_items, voucher_allocations, stock_movements, journal_vouchers,
         *   journal_lines, and firm_settings tables without dropping any user data.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Parties additive columns
                db.execSQL("ALTER TABLE parties ADD COLUMN openingBalance REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE parties ADD COLUMN openingBalanceType TEXT NOT NULL DEFAULT 'TO_RECEIVE'")
                db.execSQL("ALTER TABLE parties ADD COLUMN pan TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN email TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN whatsappPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN contactPerson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN state TEXT NOT NULL DEFAULT 'West Bengal'")
                db.execSQL("ALTER TABLE parties ADD COLUMN stateCode TEXT NOT NULL DEFAULT '19'")
                db.execSQL("ALTER TABLE parties ADD COLUMN billingAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN shippingAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN creditPeriodDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE parties ADD COLUMN partyRole TEXT NOT NULL DEFAULT 'CUSTOMER'")
                db.execSQL("ALTER TABLE parties ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")

                // 2. Vouchers additive columns
                db.execSQL("ALTER TABLE vouchers ADD COLUMN isoDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN dueDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN partyGstin TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN placeOfSupply TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN isInterState INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN taxableValue REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN cgst REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN sgst REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN igst REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN cessAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN extraDiscPct REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN extraDiscAmt REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN discountType TEXT NOT NULL DEFAULT 'PRE_TAX'")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN additionalCharges REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN loyaltyDiscount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN roundOff REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN paymentMode TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN bankAccountId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN linkedDocNo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN supplierInvoiceNo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN supplierInvoiceDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN isRcm INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN isBillOfSupply INTEGER NOT NULL DEFAULT 0")

                // 3. Stock items additive columns
                db.execSQL("ALTER TABLE stock_items ADD COLUMN stockQuantity REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN openingStock REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE stock_items SET stockQuantity = CAST(quantity AS REAL), openingStock = CAST(quantity AS REAL)")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN mrp REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN wholesalePrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN barcode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN minStockAlert REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN isTaxInclusive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN trackInventory INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN isService INTEGER NOT NULL DEFAULT 0")

                // 4. Firms cache additive columns
                db.execSQL("ALTER TABLE firms_cache ADD COLUMN permissionsJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE firms_cache ADD COLUMN address TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE firms_cache ADD COLUMN pan TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE firms_cache ADD COLUMN stateCode TEXT NOT NULL DEFAULT '19'")
                db.execSQL("ALTER TABLE firms_cache ADD COLUMN financialYearStart TEXT NOT NULL DEFAULT '2026-04-01'")

                // 5. Voucher line items table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS voucher_line_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        voucherId INTEGER NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        firmId TEXT NOT NULL DEFAULT '',
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT,
                        itemName TEXT NOT NULL,
                        itemCode TEXT NOT NULL DEFAULT '',
                        hsnCode TEXT NOT NULL DEFAULT '',
                        unit TEXT NOT NULL DEFAULT 'PCS',
                        qty REAL NOT NULL DEFAULT 1.0,
                        freeQty REAL NOT NULL DEFAULT 0.0,
                        rate REAL NOT NULL DEFAULT 0.0,
                        mrp REAL NOT NULL DEFAULT 0.0,
                        discountPercent REAL NOT NULL DEFAULT 0.0,
                        discountAmount REAL NOT NULL DEFAULT 0.0,
                        taxableAmount REAL NOT NULL DEFAULT 0.0,
                        gstRate REAL NOT NULL DEFAULT 0.0,
                        cessRate REAL NOT NULL DEFAULT 0.0,
                        cgst REAL NOT NULL DEFAULT 0.0,
                        sgst REAL NOT NULL DEFAULT 0.0,
                        igst REAL NOT NULL DEFAULT 0.0,
                        cessAmount REAL NOT NULL DEFAULT 0.0,
                        totalAmount REAL NOT NULL DEFAULT 0.0,
                        isTaxInclusive INTEGER NOT NULL DEFAULT 0,
                        batchNo TEXT NOT NULL DEFAULT '',
                        expDate TEXT NOT NULL DEFAULT '',
                        serialNumbersJson TEXT NOT NULL DEFAULT '[]'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vli_voucherId ON voucher_line_items(voucherId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vli_companyId ON voucher_line_items(companyId)")

                // 6. Voucher allocations table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS voucher_allocations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        firmId TEXT NOT NULL DEFAULT '',
                        sourceVoucherId INTEGER NOT NULL,
                        sourceType TEXT NOT NULL,
                        targetDocNumber TEXT NOT NULL,
                        targetServerId TEXT,
                        allocatedAmount REAL NOT NULL DEFAULT 0.0,
                        allocatedDate TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_valloc_source ON voucher_allocations(sourceVoucherId)")

                // 7. Stock movements audit table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_movements (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        firmId TEXT NOT NULL DEFAULT '',
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT,
                        itemName TEXT NOT NULL,
                        movementType TEXT NOT NULL,
                        quantity REAL NOT NULL,
                        unitRate REAL NOT NULL DEFAULT 0.0,
                        sourceDocumentType TEXT NOT NULL,
                        sourceDocumentId INTEGER NOT NULL DEFAULT 0,
                        sourceDocNumber TEXT NOT NULL DEFAULT '',
                        batchNumber TEXT NOT NULL DEFAULT '',
                        balanceAfter REAL NOT NULL DEFAULT 0.0,
                        remarks TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_mov_company ON stock_movements(companyId, createdAt)")

                // 8. Double-entry journal vouchers & lines
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS journal_vouchers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        firmId TEXT NOT NULL DEFAULT '',
                        voucherNo TEXT NOT NULL,
                        isoDate TEXT NOT NULL,
                        sourceDocType TEXT NOT NULL,
                        sourceVoucherId INTEGER NOT NULL DEFAULT 0,
                        sourceDocNo TEXT NOT NULL DEFAULT '',
                        narration TEXT NOT NULL DEFAULT '',
                        totalDebit REAL NOT NULL DEFAULT 0.0,
                        totalCredit REAL NOT NULL DEFAULT 0.0,
                        isVoided INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jv_company ON journal_vouchers(companyId, isoDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS journal_lines (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        journalVoucherId INTEGER NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        firmId TEXT NOT NULL DEFAULT '',
                        accountName TEXT NOT NULL,
                        accountGroup TEXT NOT NULL,
                        debit REAL NOT NULL DEFAULT 0.0,
                        credit REAL NOT NULL DEFAULT 0.0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jl_jv ON journal_lines(journalVoucherId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jl_company ON journal_lines(companyId)")

                // 9. Firm-scoped settings table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS firm_settings (
                        firmKey TEXT NOT NULL PRIMARY KEY,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        enableGstBilling INTEGER NOT NULL DEFAULT 1,
                        compositionScheme INTEGER NOT NULL DEFAULT 0,
                        enablePosDetermination INTEGER NOT NULL DEFAULT 1,
                        taxInclusiveDefault INTEGER NOT NULL DEFAULT 0,
                        roundOffEnabled INTEGER NOT NULL DEFAULT 1,
                        roundOffMethod TEXT NOT NULL DEFAULT 'Nearest',
                        roundOffStep INTEGER NOT NULL DEFAULT 1,
                        stopSaleOnNegativeStock INTEGER NOT NULL DEFAULT 0,
                        partyGstinMandatory INTEGER NOT NULL DEFAULT 0,
                        cashCeilingEnforced INTEGER NOT NULL DEFAULT 0,
                        fyLocked INTEGER NOT NULL DEFAULT 0,
                        fyLockDate TEXT NOT NULL DEFAULT '',
                        financialYearLabel TEXT NOT NULL DEFAULT '2026-27',
                        salePrefix TEXT NOT NULL DEFAULT 'INV-',
                        purchasePrefix TEXT NOT NULL DEFAULT 'PB-',
                        creditNotePrefix TEXT NOT NULL DEFAULT 'CN-',
                        debitNotePrefix TEXT NOT NULL DEFAULT 'DN-',
                        paymentInPrefix TEXT NOT NULL DEFAULT 'REC-',
                        paymentOutPrefix TEXT NOT NULL DEFAULT 'PMT-',
                        enableDoubleEntryPosting INTEGER NOT NULL DEFAULT 1,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Safe non-destructive v5 -> v6 migration: guarantees all 10 Room @Entity indices
         * (including UNIQUE outbox deduplication indices) exist on devices originally created at v5.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_outbox_opId ON offline_outbox(operationId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_offline_outbox_idemp ON offline_outbox(idempotencyKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_offline_outbox_firm_status ON offline_outbox(firmId, status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vli_voucherId ON voucher_line_items(voucherId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vli_companyId ON voucher_line_items(companyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_valloc_source ON voucher_allocations(sourceVoucherId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_mov_company ON stock_movements(companyId, createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jv_company ON journal_vouchers(companyId, isoDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jl_jv ON journal_lines(journalVoucherId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jl_company ON journal_lines(companyId)")
            }
        }

        /**
         * Safe non-destructive v6 -> v7 migration for full Windows RC92 parity:
         * - Adds sync metadata & ISO date to stock_movements
         * - Adds pre-billing prefixes, cash ceiling limit, user-mgmt flags & syncStatus to firm_settings
         * - Creates eway_bills, staff_members, serial_imei_records, and loyalty_transactions tables + indices
         * Preserves 100% of existing offline/synced business data.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN serverId TEXT")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY'")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN isoDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE firm_settings ADD COLUMN estimatePrefix TEXT NOT NULL DEFAULT 'EST-'")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN proformaPrefix TEXT NOT NULL DEFAULT 'PI-'")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN saleOrderPrefix TEXT NOT NULL DEFAULT 'SO-'")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN deliveryChallanPrefix TEXT NOT NULL DEFAULT 'DC-'")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN purchaseOrderPrefix TEXT NOT NULL DEFAULT 'PO-'")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN cashCeilingLimit REAL NOT NULL DEFAULT 200000.0")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN userManagementEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN userFilterEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS eway_bills (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        ewayBillNo TEXT NOT NULL,
                        ewayBillDate TEXT NOT NULL,
                        validUntil TEXT NOT NULL,
                        docType TEXT NOT NULL,
                        docNo TEXT NOT NULL,
                        docDate TEXT NOT NULL,
                        partyId INTEGER NOT NULL,
                        partyName TEXT NOT NULL,
                        partyGstin TEXT NOT NULL,
                        fromPincode TEXT NOT NULL,
                        toPincode TEXT NOT NULL,
                        placeOfDelivery TEXT NOT NULL,
                        transportMode TEXT NOT NULL,
                        vehicleNo TEXT NOT NULL,
                        transporterId TEXT NOT NULL,
                        transporterName TEXT NOT NULL,
                        distanceKm INTEGER NOT NULL,
                        taxableValue REAL NOT NULL,
                        cgstValue REAL NOT NULL,
                        sgstValue REAL NOT NULL,
                        igstValue REAL NOT NULL,
                        totalValue REAL NOT NULL,
                        status TEXT NOT NULL,
                        sourceVoucherId INTEGER NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ewb_company ON eway_bills(companyId, docDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_members (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        email TEXT NOT NULL,
                        role TEXT NOT NULL,
                        status TEXT NOT NULL,
                        permissionsJson TEXT NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_staff_company ON staff_members(companyId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS serial_imei_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        itemId INTEGER NOT NULL,
                        serverItemId TEXT,
                        itemName TEXT NOT NULL,
                        serialNumber TEXT NOT NULL,
                        imei1 TEXT NOT NULL,
                        imei2 TEXT NOT NULL,
                        status TEXT NOT NULL,
                        purchaseBillNo TEXT NOT NULL,
                        supplierName TEXT NOT NULL,
                        saleInvoiceNo TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        warrantyMonths INTEGER NOT NULL,
                        warrantyExpiryDate TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_serial_company_item ON serial_imei_records(companyId, itemId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS loyalty_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        partyId INTEGER NOT NULL,
                        partyName TEXT NOT NULL,
                        invoiceNo TEXT NOT NULL,
                        type TEXT NOT NULL,
                        points REAL NOT NULL,
                        monetaryValue REAL NOT NULL,
                        balanceAfter REAL NOT NULL,
                        isoDate TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loyalty_company_party ON loyalty_transactions(companyId, partyId)")
            }
        }

        /**
         * Safe non-destructive v7 -> v8 migration:
         * - Adds partyGroupId foreign linkage column on parties
         * - Creates party_groups master table with normalized index for two-way Windows parity
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE parties ADD COLUMN partyGroupId TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS party_groups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        name TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pg_company_norm ON party_groups(companyId, normalizedName)")
            }
        }

        /**
         * Safe non-destructive v8 -> v9 migration (RC95 / v1.6.0):
         * - Creates contra_vouchers, manual_journal_vouchers, expenses, incomes, bank_accounts tables
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contra_vouchers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        localTempRef TEXT,
                        voucherNo TEXT NOT NULL,
                        isoDate TEXT NOT NULL,
                        fromAccount TEXT NOT NULL,
                        toAccount TEXT NOT NULL,
                        amount REAL NOT NULL,
                        narration TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_contra_company_date ON contra_vouchers(companyId, isoDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manual_journal_vouchers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        localTempRef TEXT,
                        voucherNo TEXT NOT NULL,
                        isoDate TEXT NOT NULL,
                        narration TEXT NOT NULL,
                        linesJson TEXT NOT NULL,
                        totalDebit REAL NOT NULL,
                        totalCredit REAL NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mjournal_company_date ON manual_journal_vouchers(companyId, isoDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        localTempRef TEXT,
                        voucherNo TEXT NOT NULL,
                        isoDate TEXT NOT NULL,
                        category TEXT NOT NULL,
                        partyName TEXT NOT NULL,
                        amount REAL NOT NULL,
                        gstRate REAL NOT NULL,
                        gstAmount REAL NOT NULL,
                        paymentMode TEXT NOT NULL,
                        bankAccountId TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_company_date ON expenses(companyId, isoDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS incomes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        localTempRef TEXT,
                        voucherNo TEXT NOT NULL,
                        isoDate TEXT NOT NULL,
                        category TEXT NOT NULL,
                        partyName TEXT NOT NULL,
                        amount REAL NOT NULL,
                        gstRate REAL NOT NULL,
                        gstAmount REAL NOT NULL,
                        paymentMode TEXT NOT NULL,
                        bankAccountId TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_incomes_company_date ON incomes(companyId, isoDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bank_accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        companyId INTEGER NOT NULL,
                        firmId TEXT NOT NULL,
                        serverId TEXT,
                        accountHolderName TEXT NOT NULL,
                        bankName TEXT NOT NULL,
                        accountType TEXT NOT NULL,
                        accountNumber TEXT NOT NULL,
                        ifscCode TEXT NOT NULL,
                        branchName TEXT NOT NULL,
                        openingBalance REAL NOT NULL,
                        asOfDate TEXT NOT NULL,
                        upiId TEXT NOT NULL,
                        isPrimary INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        version INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_accounts_company ON bank_accounts(companyId)")
            }
        }

        /**
         * Safe non-destructive migration v9 -> v10:
         * - Adds docConfigsJson to firm_settings (11-document Prefix, Start, Next No., Digits)
         * - Adds referenceNumber to vouchers (Payment In/Out Reference/Txn No.)
         * - Adds brand to stock_items (Windows Brand / customField1)
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN docConfigsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN referenceNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_items ADD COLUMN brand TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Safe non-destructive migration v10 -> v11:
         * - Adds extraSettingsJson to firm_settings for complete Windows <-> Android Settings sync
         *   (printSettings, taxSettings, partySettings, itemSettings, stockValuationMethod).
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE firm_settings ADD COLUMN extraSettingsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Safe non-destructive migration v11 -> v12:
         * - Adds loyaltyPointsEarned, loyaltyPointsRedeemed, createdByUserId, createdByName on vouchers.
         */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vouchers ADD COLUMN loyaltyPointsEarned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN loyaltyPointsRedeemed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN createdByUserId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vouchers ADD COLUMN createdByName TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Safe non-destructive migration v12 -> v13:
         * - Adds centralized settings_entries and settings_audit_history tables for scoped, versioned,
         *   deterministic cross-platform settings sync and rollback.
         * - Backfills core firm_settings columns into settings_entries cleanly with INSERT OR IGNORE.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS settings_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        settingId TEXT NOT NULL,
                        settingKey TEXT NOT NULL,
                        category TEXT NOT NULL,
                        scope TEXT NOT NULL,
                        scopeKey TEXT NOT NULL,
                        firmId TEXT NOT NULL DEFAULT '',
                        financialYear TEXT NOT NULL DEFAULT '',
                        userId TEXT NOT NULL DEFAULT '',
                        deviceId TEXT NOT NULL DEFAULT '',
                        valueJson TEXT NOT NULL,
                        dataType TEXT NOT NULL DEFAULT 'string',
                        version INTEGER NOT NULL DEFAULT 1,
                        schemaVersion INTEGER NOT NULL DEFAULT 1,
                        syncPolicy TEXT NOT NULL DEFAULT 'SYNC_BIDIRECTIONAL',
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        updatedByUserId TEXT NOT NULL DEFAULT '',
                        updatedByDeviceId TEXT NOT NULL DEFAULT '',
                        changeId TEXT NOT NULL DEFAULT '',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_settings_entries_unique ON settings_entries(settingId, scope, scopeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_settings_entries_firm_scope ON settings_entries(firmId, scope, category)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS settings_audit_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        serverHistoryId TEXT,
                        settingId TEXT NOT NULL,
                        scope TEXT NOT NULL,
                        scopeKey TEXT NOT NULL,
                        firmId TEXT NOT NULL DEFAULT '',
                        previousValueJson TEXT,
                        newValueJson TEXT NOT NULL,
                        previousVersion INTEGER,
                        newVersion INTEGER NOT NULL DEFAULT 1,
                        resolutionStatus TEXT NOT NULL DEFAULT 'APPLIED',
                        conflictPolicy TEXT NOT NULL DEFAULT 'REJECT_ON_STALE_REVISION',
                        changedByUserId TEXT NOT NULL DEFAULT '',
                        changedByDeviceId TEXT NOT NULL DEFAULT '',
                        changeId TEXT NOT NULL DEFAULT '',
                        reason TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_settings_audit_firm ON settings_audit_history(firmId, settingId, createdAt)")

                // Safe non-destructive backfill of existing firm_settings columns into settings_entries
                // Note: Avoid SQLite json_quote() because android.database.sqlite on older Android builds / Robolectric may omit the json1 extension.
                val nowExpr = "(strftime('%s','now') * 1000)"
                fun sqlJsonStringExpr(col: String): String =
                    """('"' || replace(replace(coalesce($col, ''), '\', '\\'), '"', '\"') || '"')"""
                val mappings = listOf(
                    Triple("SET_TAX_ENABLE_GST", "tax.enableGstOnInvoices", "CASE WHEN enableGstBilling != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_TAX_COMPOSITION", "tax.enableCompositionScheme", "CASE WHEN compositionScheme != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_TAX_POS_AUTO", "tax.enablePosDetermination", "CASE WHEN enablePosDetermination != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_TXN_TAX_INCLUSIVE", "transaction.defaultTaxInclusive", "CASE WHEN taxInclusiveDefault != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_TXN_ROUND_OFF_ON", "transaction.roundOffEnabled", "CASE WHEN roundOffEnabled != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_TXN_ROUND_OFF_METHOD", "transaction.roundOffMethod", sqlJsonStringExpr("roundOffMethod")),
                    Triple("SET_TXN_ROUND_OFF_STEP", "transaction.roundOffStep", "CAST(roundOffStep AS TEXT)"),
                    Triple("SET_GEN_STOP_NEG_STOCK", "general.stopSaleOnNegativeStock", "CASE WHEN stopSaleOnNegativeStock != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_GEN_PARTY_GSTIN_REQ", "general.partyGstinMandatory", "CASE WHEN partyGstinMandatory != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_ACC_CASH_CEILING", "accounting.cashCeilingEnforced", "CASE WHEN cashCeilingEnforced != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_ACC_CASH_LIMIT", "accounting.cashCeilingLimit", "CAST(cashCeilingLimit AS TEXT)"),
                    Triple("SET_ACC_FY_LOCK", "accounting.fyLocked", "CASE WHEN fyLocked != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_ACC_FY_LOCK_DATE", "accounting.fyLockDate", sqlJsonStringExpr("fyLockDate")),
                    Triple("SET_ACC_ACTIVE_FY", "accounting.financialYearLabel", sqlJsonStringExpr("financialYearLabel")),
                    Triple("SET_ACC_DOUBLE_ENTRY", "accounting.enableDoubleEntryPosting", "CASE WHEN enableDoubleEntryPosting != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_RBAC_USER_MGMT", "rbac.userManagementEnabled", "CASE WHEN userManagementEnabled != 0 THEN 'true' ELSE 'false' END"),
                    Triple("SET_RBAC_USER_FILTER", "rbac.userFilterEnabled", "CASE WHEN userFilterEnabled != 0 THEN 'true' ELSE 'false' END")
                )
                for ((settingId, settingKey, valueExpr) in mappings) {
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO settings_entries (
                            settingId, settingKey, category, scope, scopeKey, firmId,
                            valueJson, dataType, version, schemaVersion, syncPolicy, syncStatus, updatedAt
                        )
                        SELECT '$settingId', '$settingKey',
                            CASE
                                WHEN '$settingId' LIKE 'SET_TAX_%' THEN 'TAX_GST'
                                WHEN '$settingId' LIKE 'SET_TXN_%' THEN 'TRANSACTION'
                                WHEN '$settingId' LIKE 'SET_ACC_%' THEN 'ACCOUNTING'
                                WHEN '$settingId' LIKE 'SET_RBAC_%' THEN 'USER_RBAC'
                                ELSE 'GENERAL'
                            END,
                            'FIRM', firmKey, firmKey,
                            $valueExpr, 'auto', 1, 1, 'SYNC_BIDIRECTIONAL', syncStatus, $nowExpr
                        FROM firm_settings
                        """.trimIndent()
                    )
                }
            }
        }

        /**
         * Safe non-destructive migration v13 -> v14:
         * - Adds origin-scoped cursor checkpoints (`sync_origin_cursors` keyed by `(firmId, targetOrigin)`)
         *   so LAN SQLite and Cloud PostgreSQL sequence spaces never collide on failover.
         * - Non-destructively preserves existing `sync_cursors` rows as `targetOrigin = 'LAN'`.
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_origin_cursors (
                        firmId TEXT NOT NULL,
                        targetOrigin TEXT NOT NULL DEFAULT 'LAN',
                        lastConfirmedCursor INTEGER NOT NULL DEFAULT 0,
                        lastSyncedAt INTEGER NOT NULL DEFAULT 0,
                        lastBootstrapAt INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(firmId, targetOrigin)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO sync_origin_cursors (firmId, targetOrigin, lastConfirmedCursor, lastSyncedAt, lastBootstrapAt)
                    SELECT firmId, 'LAN', lastConfirmedCursor, lastSyncedAt, lastBootstrapAt FROM sync_cursors
                    """.trimIndent()
                )
            }
        }

        /**
         * Safe non-destructive migration v14 -> v15:
         * Adds Multi-Godown & Stock Transfer tables + additive godown columns on vouchers,
         * voucher_line_items, and stock_movements without altering or deleting existing data.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vouchers ADD COLUMN godownId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE voucher_line_items ADD COLUMN godownId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE voucher_line_items ADD COLUMN godownName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE voucher_line_items ADD COLUMN allocationsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE voucher_line_items ADD COLUMN orderedQty REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE voucher_line_items ADD COLUMN receivedQty REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN godownId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN toGodownId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN transactionType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN godownBalanceAfter REAL NOT NULL DEFAULT 0.0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS godowns (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        code TEXT NOT NULL,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL DEFAULT 'MAIN',
                        address TEXT NOT NULL DEFAULT '',
                        contactPerson TEXT NOT NULL DEFAULT '',
                        mobile TEXT NOT NULL DEFAULT '',
                        isDefault INTEGER NOT NULL DEFAULT 0,
                        isDefaultPurchase INTEGER NOT NULL DEFAULT 0,
                        isDefaultSales INTEGER NOT NULL DEFAULT 0,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        localTempRef TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_godowns_firm ON godowns(firmId, isDeleted, isActive)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_godowns_code ON godowns(firmId, code)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS godown_users (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        godownId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        canView INTEGER NOT NULL DEFAULT 1,
                        canPurchase INTEGER NOT NULL DEFAULT 1,
                        canSale INTEGER NOT NULL DEFAULT 1,
                        canTransferOut INTEGER NOT NULL DEFAULT 1,
                        canTransferIn INTEGER NOT NULL DEFAULT 1,
                        canAdjust INTEGER NOT NULL DEFAULT 1,
                        canApproveTransfer INTEGER NOT NULL DEFAULT 0,
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_godown_users_unique ON godown_users(firmId, godownId, userId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_godown_stock (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT NOT NULL DEFAULT '',
                        godownId TEXT NOT NULL,
                        openingQty REAL NOT NULL DEFAULT 0.0,
                        purchaseInQty REAL NOT NULL DEFAULT 0.0,
                        purchaseReturnOutQty REAL NOT NULL DEFAULT 0.0,
                        salesOutQty REAL NOT NULL DEFAULT 0.0,
                        salesReturnInQty REAL NOT NULL DEFAULT 0.0,
                        transferInQty REAL NOT NULL DEFAULT 0.0,
                        transferOutQty REAL NOT NULL DEFAULT 0.0,
                        adjustmentQty REAL NOT NULL DEFAULT 0.0,
                        onHandQty REAL NOT NULL DEFAULT 0.0,
                        reservedQty REAL NOT NULL DEFAULT 0.0,
                        damagedQty REAL NOT NULL DEFAULT 0.0,
                        inTransitQty REAL NOT NULL DEFAULT 0.0,
                        minStockAlert REAL NOT NULL DEFAULT 0.0,
                        reorderLevel REAL NOT NULL DEFAULT 0.0,
                        lastReconciledAt TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_pgs_unique ON product_godown_stock(firmId, itemId, godownId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pgs_godown ON product_godown_stock(firmId, godownId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_transfers (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        transferNumber TEXT NOT NULL,
                        transferDate TEXT NOT NULL,
                        fromGodownId TEXT NOT NULL,
                        toGodownId TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'DRAFT',
                        remarks TEXT NOT NULL DEFAULT '',
                        rejectionReason TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT '',
                        approvedBy TEXT NOT NULL DEFAULT '',
                        approvedAt TEXT NOT NULL DEFAULT '',
                        dispatchedBy TEXT NOT NULL DEFAULT '',
                        dispatchedAt TEXT NOT NULL DEFAULT '',
                        receivedBy TEXT NOT NULL DEFAULT '',
                        receivedAt TEXT NOT NULL DEFAULT '',
                        completedAt TEXT NOT NULL DEFAULT '',
                        cancelledBy TEXT NOT NULL DEFAULT '',
                        cancelledAt TEXT NOT NULL DEFAULT '',
                        auditTrailJson TEXT NOT NULL DEFAULT '[]',
                        financialYear TEXT NOT NULL DEFAULT '2026-2027',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        localTempRef TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transfers_firm ON stock_transfers(firmId, isDeleted, transferDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_transfer_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        transferId TEXT NOT NULL,
                        firmId TEXT NOT NULL,
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT NOT NULL DEFAULT '',
                        itemName TEXT NOT NULL DEFAULT '',
                        itemCode TEXT NOT NULL DEFAULT '',
                        barcode TEXT NOT NULL DEFAULT '',
                        unit TEXT NOT NULL DEFAULT 'PCS',
                        transferQty REAL NOT NULL DEFAULT 0.0,
                        dispatchedQty REAL NOT NULL DEFAULT 0.0,
                        receivedQty REAL NOT NULL DEFAULT 0.0,
                        damagedQty REAL NOT NULL DEFAULT 0.0,
                        inTransitQty REAL NOT NULL DEFAULT 0.0,
                        unitCost REAL NOT NULL DEFAULT 0.0,
                        batchNumber TEXT NOT NULL DEFAULT '',
                        serialNumbersJson TEXT NOT NULL DEFAULT '[]',
                        remarks TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sti_transfer ON stock_transfer_items(transferId, serverItemId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_reservations (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT NOT NULL DEFAULT '',
                        godownId TEXT NOT NULL,
                        referenceType TEXT NOT NULL DEFAULT 'MANUAL',
                        referenceId TEXT NOT NULL DEFAULT '',
                        referenceNumber TEXT NOT NULL DEFAULT '',
                        qty REAL NOT NULL DEFAULT 0.0,
                        fulfilledQty REAL NOT NULL DEFAULT 0.0,
                        status TEXT NOT NULL DEFAULT 'ACTIVE',
                        expiresAt TEXT NOT NULL DEFAULT '',
                        remarks TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        localTempRef TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reservations_firm ON stock_reservations(firmId, godownId, status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_adjustments (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT NOT NULL DEFAULT '',
                        godownId TEXT NOT NULL,
                        adjustmentType TEXT NOT NULL,
                        quantity REAL NOT NULL DEFAULT 0.0,
                        unitCost REAL NOT NULL DEFAULT 0.0,
                        reason TEXT NOT NULL DEFAULT '',
                        remarks TEXT NOT NULL DEFAULT '',
                        batchNumber TEXT NOT NULL DEFAULT '',
                        referenceId TEXT NOT NULL DEFAULT '',
                        adjustmentDate TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        localTempRef TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adj_firm ON stock_adjustments(firmId, godownId, adjustmentDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_reconciliations (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        godownId TEXT NOT NULL,
                        reconciliationNumber TEXT NOT NULL,
                        reconciliationDate TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'POSTED',
                        itemsJson TEXT NOT NULL DEFAULT '[]',
                        totalVarianceQty REAL NOT NULL DEFAULT 0.0,
                        totalVarianceValue REAL NOT NULL DEFAULT 0.0,
                        remarks TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        localTempRef TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reconcil_firm ON stock_reconciliations(firmId, godownId, reconciliationDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_batches (
                        id TEXT NOT NULL PRIMARY KEY,
                        firmId TEXT NOT NULL,
                        companyId INTEGER NOT NULL DEFAULT 0,
                        itemId INTEGER NOT NULL DEFAULT 0,
                        serverItemId TEXT NOT NULL DEFAULT '',
                        godownId TEXT NOT NULL,
                        batchNumber TEXT NOT NULL DEFAULT '',
                        mfgDate TEXT NOT NULL DEFAULT '',
                        expDate TEXT NOT NULL DEFAULT '',
                        qty REAL NOT NULL DEFAULT 0.0,
                        unitCost REAL NOT NULL DEFAULT 0.0,
                        purchaseBillId TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        version INTEGER NOT NULL DEFAULT 1,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_batches_firm ON stock_batches(firmId, godownId, batchNumber)")
            }
        }

        fun getInstance(context: Context): BuildXDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appCtx = context.applicationContext
                    val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
                    val builder = if (isRobolectric) {
                        Room.databaseBuilder(
                            appCtx,
                            BuildXDatabase::class.java,
                            DatabaseKeyManager.LEGACY_PLAINTEXT_DB_NAME
                        )
                    } else {
                        System.loadLibrary("sqlcipher")
                        val passphrase = DatabaseKeyManager.getOrCreatePassphrase(appCtx)
                        DatabaseKeyManager.migratePlaintextDatabaseIfNeeded(appCtx, passphrase)
                        val factory = SupportOpenHelperFactory(passphrase)
                        Room.databaseBuilder(
                            appCtx,
                            BuildXDatabase::class.java,
                            DatabaseKeyManager.ENCRYPTED_DB_NAME
                        ).openHelperFactory(factory)
                    }
                    builder
                        .addMigrations(
                            MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
                            MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                            MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15
                        )
                        // Destructive migration is permanently removed to guarantee zero offline data loss.
                        .build()
                }.also { INSTANCE = it }
            }
        }
    }
}
