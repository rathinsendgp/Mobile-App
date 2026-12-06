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
        BankAccountEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class BuildXDatabase : RoomDatabase() {
    abstract fun buildXDao(): BuildXDao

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
                            MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11
                        )
                        // Destructive migration is permanently removed to guarantee zero offline data loss.
                        .build()
                }.also { INSTANCE = it }
            }
        }
    }
}
