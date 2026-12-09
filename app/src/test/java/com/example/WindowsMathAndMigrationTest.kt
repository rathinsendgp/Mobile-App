package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.EWayBillEntity
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.LoyaltyTransactionEntity
import com.example.data.PartyGroupEntity
import com.example.data.PartyType
import com.example.data.SerialImeiEntity
import com.example.data.StaffMemberEntity
import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.SyncEntityStatus
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.domain.AndroidRbacGuard
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsDoubleEntryEngine
import com.example.domain.WindowsInvoiceMathEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WindowsMathAndMigrationTest {

    @Test
    fun windowsGstMath_matchesExactPaisaInvariantsAcrossModes() {
        // 1. Tax-Exclusive Intra-State (18% GST) + PRE_TAX Hamilton Extra Discount + Nearest Round-Off
        val res1 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(itemName = "Item A", qty = 2.0, rate = 500.0, discountPercent = 10.0, gstRate = 18.0),
                WindowsInvoiceMathEngine.LineInput(itemName = "Item B", qty = 1.0, rate = 333.33, gstRate = 12.0)
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isInterState = false,
                taxInclusiveDefault = false,
                extraDiscAmt = 50.0,
                discountType = "PRE_TAX",
                roundOffEnabled = true,
                roundOffMethod = "Nearest",
                roundOffStep = 1
            )
        )
        assertEquals(res1.cgst, res1.sgst, 0.0001) // Strict Windows CGST === SGST symmetry
        assertEquals(0.0, res1.igst, 0.0001)
        assertEquals(WindowsInvoiceMathEngine.roundMoney(res1.taxableValue + res1.totalGst), res1.unroundedTotal, 0.01)
        assertEquals(WindowsInvoiceMathEngine.roundMoney(res1.unroundedTotal + res1.roundOff), res1.grandTotal, 0.0001)

        // 2. Tax-Inclusive Intra-State Odd-Paisa Invariant: ₹100 inclusive @ 18% -> taxable=84.75, rawTax=15.25 (odd paise!)
        // Windows shifts +0.01 to taxable -> taxable=84.76, cgst=7.62, sgst=7.62, sum=100.00!
        val resInc = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(itemName = "Serum", qty = 1.0, rate = 100.0, gstRate = 18.0, isTaxInclusive = true)
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isInterState = false,
                roundOffEnabled = false
            )
        )
        assertEquals(84.76, resInc.taxableValue, 0.0001)
        assertEquals(7.62, resInc.cgst, 0.0001)
        assertEquals(7.62, resInc.sgst, 0.0001)
        assertEquals(100.00, resInc.grandTotal, 0.0001)

        // 3. Inter-State IGST determination via GSTIN / State code
        assertTrue(
            WindowsInvoiceMathEngine.determineIsInterState(
                supplierState = "West Bengal (19)",
                supplierGstin = "19AABCA1234D1Z5",
                placeOfSupply = "Maharashtra (27)",
                partyGstin = "27AABCM9999K1Z2"
            )
        )
        assertFalse(
            WindowsInvoiceMathEngine.determineIsInterState(
                supplierState = "West Bengal (19)",
                supplierGstin = "19AABCA1234D1Z5",
                placeOfSupply = "West Bengal (19)",
                partyGstin = ""
            )
        )

        // 4. Composition Scheme -> Bill of Supply (0% tax)
        val compRes = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Soap", qty = 3.0, rate = 100.0, gstRate = 18.0)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isComposition = true, isPurchase = false, roundOffEnabled = false)
        )
        assertTrue(compRes.isBillOfSupply)
        assertEquals(0.0, compRes.totalGst, 0.0001)
        assertEquals(300.0, compRes.grandTotal, 0.0001)

        // 5. RCM Purchase -> payableToParty excludes RCM tax liability
        val rcmRes = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "GTA Freight", qty = 1.0, rate = 1000.0, gstRate = 5.0)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isPurchase = true, isRcm = true, isInterState = true, roundOffEnabled = false)
        )
        assertEquals(50.0, rcmRes.rcmTaxLiability, 0.0001)
        assertEquals(1000.0, rcmRes.payableToParty, 0.0001)
        assertEquals(1050.0, rcmRes.grandTotal, 0.0001)
    }

    @Test
    fun doubleEntryJournals_alwaysBalanceAcrossAllVoucherTypes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.buildXDao()
            assertEquals(4, BuildXDatabase.MIGRATION_4_5.startVersion)
            assertEquals(5, BuildXDatabase.MIGRATION_4_5.endVersion)

            val vouchers = listOf(
                VoucherEntity(
                    id = 1, companyId = 0, partyName = "ALPHA TRADERS", voucherType = VoucherType.SALE,
                    voucherNumber = "INV-0001", amount = 1180.0, remainingBalance = 680.0, paidAmount = 500.0,
                    taxableValue = 1000.0, cgst = 90.0, sgst = 90.0, gstPercent = 18,
                    dateLabel = "01 Dec, 26", isoDate = "2026-12-01", status = "PARTIAL", paymentMode = "UPI"
                ),
                VoucherEntity(
                    id = 2, companyId = 0, partyName = "BETA SUPPLIER", voucherType = VoucherType.PURCHASE,
                    voucherNumber = "PB-0001", amount = 590.0, remainingBalance = 590.0, paidAmount = 0.0,
                    taxableValue = 500.0, igst = 90.0, isInterState = true, gstPercent = 18,
                    dateLabel = "01 Dec, 26", isoDate = "2026-12-01", status = "UNPAID"
                ),
                VoucherEntity(
                    id = 3, companyId = 0, partyName = "ALPHA TRADERS", voucherType = VoucherType.PAY_IN,
                    voucherNumber = "REC-0001", amount = 650.0, discountAmount = 30.0, gstPercent = 0,
                    dateLabel = "01 Dec, 26", isoDate = "2026-12-01", status = "SETTLED", paymentMode = "BANK"
                ),
                VoucherEntity(
                    id = 4, companyId = 0, partyName = "SHOP RENT", voucherType = VoucherType.PAY_OUT,
                    voucherNumber = "PMT-0001", amount = 2000.0, gstPercent = 0,
                    dateLabel = "01 Dec, 26", isoDate = "2026-12-01", status = "PAID", paymentMode = "CASH",
                    note = "[EXPENSE] Monthly rent"
                )
            )
            WindowsDoubleEntryEngine.rebuildJournalsForCompany(dao, 0, "firm_1", vouchers)
            val lines = dao.getActiveJournalLinesForCompany(0)
            val totalDr = WindowsInvoiceMathEngine.roundMoney(lines.sumOf { it.debit })
            val totalCr = WindowsInvoiceMathEngine.roundMoney(lines.sumOf { it.credit })
            assertEquals("Trial Balance must strictly balance Dr === Cr", totalDr, totalCr, 0.01)
            assertTrue(lines.any { it.accountName.startsWith("Operating Expenses") })

            // Verify Room v5 line items, stock movements, and firm settings persistence
            dao.insertVoucherLineItems(
                listOf(
                    VoucherLineItemEntity(
                        voucherId = 1, companyId = 0, firmId = "firm_1", itemName = "Rice Serum",
                        hsnCode = "3304", qty = 2.5, rate = 400.0, taxableAmount = 1000.0,
                        gstRate = 18.0, cgst = 90.0, sgst = 90.0, totalAmount = 1180.0
                    )
                )
            )
            assertEquals(2.5, dao.getLineItemsForVoucher(1).first().qty, 0.0001)

            dao.insertStockMovement(
                StockMovementEntity(
                    companyId = 0, firmId = "firm_1", itemId = 1, itemName = "Rice Serum",
                    movementType = "OUT", quantity = 2.5, unitRate = 400.0,
                    sourceDocumentType = "SALE_INVOICE", sourceDocumentId = 1,
                    sourceDocNumber = "INV-0001", balanceAfter = 7.5
                )
            )
            assertEquals(7.5, dao.getStockMovementsForCompany(0).first().balanceAfter, 0.0001)

            dao.upsertFirmSettings(FirmSettingsEntity(firmKey = "firm_1", stopSaleOnNegativeStock = true, roundOffMethod = "Ceiling"))
            assertTrue(dao.getFirmSettings("firm_1")!!.stopSaleOnNegativeStock)
        } finally {
            db.close()
        }
    }

    @Test
    fun seriesHintAndRbacGuard_matchLockedWindowsRules() {
        val hintFresh = DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.SALE, FirmSettingsEntity(firmKey = "f1"))
        assertEquals("INV-0001", hintFresh)
        assertFalse(hintFresh.startsWith("OFF-"))

        val existing = listOf(
            VoucherEntity(
                id = 1, companyId = 0, partyName = "P", voucherType = VoucherType.SALE,
                voucherNumber = "B2B-26-27/0014", officialDocNo = "B2B-26-27/0014",
                amount = 100.0, dateLabel = "01 Dec, 26", status = "PAID"
            )
        )
        assertEquals("B2B-26-27/0001", DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.SALE, null, existing))

        val viewer = FirmCacheEntity(firmId = "f1", localCompanyId = 0, name = "F1", role = "VIEWER")
        val biller = FirmCacheEntity(firmId = "f1", localCompanyId = 0, name = "F1", role = "BILLER")
        val admin = FirmCacheEntity(firmId = "f1", localCompanyId = 0, name = "F1", role = "ADMIN")
        assertTrue(AndroidRbacGuard.isReadOnly(viewer, true))
        assertFalse(AndroidRbacGuard.canCreateSale(viewer, true))
        assertTrue(AndroidRbacGuard.canCreateSale(biller, true))
        assertFalse(AndroidRbacGuard.canDeleteSale(biller, true))
        assertTrue(AndroidRbacGuard.canDeleteSale(admin, true))
    }

    @Test
    fun migration6To7_preservesDataAndSupportsAllParityEntities() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_6_7_${System.nanoTime()}.db"
        // Step 1: Create minimal v6 database (v5 tables + v6 indices without v7 columns/tables)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `parties` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `name` TEXT NOT NULL, `area` TEXT NOT NULL, `partyGroup` TEXT NOT NULL, `phone` TEXT NOT NULL, `gstin` TEXT NOT NULL, `creditLimit` REAL NOT NULL, `balance` REAL NOT NULL, `type` TEXT NOT NULL, `lastBillLabel` TEXT NOT NULL, `subtitleNote` TEXT NOT NULL, `subtitleStyle` TEXT NOT NULL, `hasActiveDot` INTEGER NOT NULL, `isVerified` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `serverId` TEXT, `firmId` TEXT NOT NULL, `version` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `isDeleted` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, `openingBalance` REAL NOT NULL, `openingBalanceType` TEXT NOT NULL, `pan` TEXT NOT NULL, `email` TEXT NOT NULL, `whatsappPhone` TEXT NOT NULL, `contactPerson` TEXT NOT NULL, `state` TEXT NOT NULL, `stateCode` TEXT NOT NULL, `billingAddress` TEXT NOT NULL, `shippingAddress` TEXT NOT NULL, `creditPeriodDays` INTEGER NOT NULL, `partyRole` TEXT NOT NULL, `isActive` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `vouchers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `partyId` INTEGER NOT NULL, `partyName` TEXT NOT NULL, `voucherType` TEXT NOT NULL, `voucherNumber` TEXT NOT NULL, `amount` REAL NOT NULL, `remainingBalance` REAL NOT NULL, `gstPercent` INTEGER NOT NULL, `dateLabel` TEXT NOT NULL, `timeLabel` TEXT NOT NULL, `status` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `serverId` TEXT, `firmId` TEXT NOT NULL, `localTempRef` TEXT, `officialDocNo` TEXT, `version` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `isDeleted` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, `payloadJson` TEXT NOT NULL, `isoDate` TEXT NOT NULL, `dueDate` TEXT NOT NULL, `partyGstin` TEXT NOT NULL, `placeOfSupply` TEXT NOT NULL, `isInterState` INTEGER NOT NULL, `taxableValue` REAL NOT NULL, `cgst` REAL NOT NULL, `sgst` REAL NOT NULL, `igst` REAL NOT NULL, `cessAmount` REAL NOT NULL, `discountAmount` REAL NOT NULL, `extraDiscPct` REAL NOT NULL, `extraDiscAmt` REAL NOT NULL, `discountType` TEXT NOT NULL, `additionalCharges` REAL NOT NULL, `loyaltyDiscount` REAL NOT NULL, `roundOff` REAL NOT NULL, `paidAmount` REAL NOT NULL, `paymentMode` TEXT NOT NULL, `bankAccountId` TEXT NOT NULL, `linkedDocNo` TEXT NOT NULL, `supplierInvoiceNo` TEXT NOT NULL, `supplierInvoiceDate` TEXT NOT NULL, `isRcm` INTEGER NOT NULL, `isBillOfSupply` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `stock_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `name` TEXT NOT NULL, `hsnCode` TEXT NOT NULL, `unit` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `salePrice` REAL NOT NULL, `gstRate` INTEGER NOT NULL, `serverId` TEXT, `firmId` TEXT NOT NULL, `itemCode` TEXT NOT NULL, `purchasePrice` REAL NOT NULL, `version` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `isDeleted` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, `stockQuantity` REAL NOT NULL, `openingStock` REAL NOT NULL, `mrp` REAL NOT NULL, `wholesalePrice` REAL NOT NULL, `barcode` TEXT NOT NULL, `category` TEXT NOT NULL, `minStockAlert` REAL NOT NULL, `isTaxInclusive` INTEGER NOT NULL, `trackInventory` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `isService` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `firms_cache` (`firmId` TEXT NOT NULL, `localCompanyId` INTEGER NOT NULL, `name` TEXT NOT NULL, `gstin` TEXT NOT NULL, `phone` TEXT NOT NULL, `state` TEXT NOT NULL, `role` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `permissionsJson` TEXT NOT NULL, `address` TEXT NOT NULL, `pan` TEXT NOT NULL, `stateCode` TEXT NOT NULL, `financialYearStart` TEXT NOT NULL, PRIMARY KEY(`firmId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `offline_outbox` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `operationId` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `firmId` TEXT NOT NULL, `entityType` TEXT NOT NULL, `localEntityId` INTEGER NOT NULL, `serverEntityId` TEXT, `localTempRef` TEXT, `operationType` TEXT NOT NULL, `baseVersion` INTEGER NOT NULL, `payloadJson` TEXT NOT NULL, `status` TEXT NOT NULL, `attemptCount` INTEGER NOT NULL, `lastError` TEXT, `officialDocNo` TEXT, `serverSequence` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_offline_outbox_opId` ON `offline_outbox` (`operationId`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_offline_outbox_idemp` ON `offline_outbox` (`idempotencyKey`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_offline_outbox_firm_status` ON `offline_outbox` (`firmId`, `status`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_cursors` (`firmId` TEXT NOT NULL, `lastConfirmedCursor` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, `lastBootstrapAt` INTEGER NOT NULL, PRIMARY KEY(`firmId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_conflicts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `operationId` TEXT NOT NULL, `firmId` TEXT NOT NULL, `entityType` TEXT NOT NULL, `localEntityId` INTEGER NOT NULL, `serverEntityId` TEXT, `localTempRef` TEXT, `errorCode` TEXT NOT NULL, `message` TEXT NOT NULL, `localPayloadJson` TEXT NOT NULL, `serverRecordJson` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `voucher_line_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `voucherId` INTEGER NOT NULL, `companyId` INTEGER NOT NULL, `firmId` TEXT NOT NULL, `itemId` INTEGER NOT NULL, `serverItemId` TEXT, `itemName` TEXT NOT NULL, `itemCode` TEXT NOT NULL, `hsnCode` TEXT NOT NULL, `unit` TEXT NOT NULL, `qty` REAL NOT NULL, `freeQty` REAL NOT NULL, `rate` REAL NOT NULL, `mrp` REAL NOT NULL, `discountPercent` REAL NOT NULL, `discountAmount` REAL NOT NULL, `taxableAmount` REAL NOT NULL, `gstRate` REAL NOT NULL, `cessRate` REAL NOT NULL, `cgst` REAL NOT NULL, `sgst` REAL NOT NULL, `igst` REAL NOT NULL, `cessAmount` REAL NOT NULL, `totalAmount` REAL NOT NULL, `isTaxInclusive` INTEGER NOT NULL, `batchNo` TEXT NOT NULL, `expDate` TEXT NOT NULL, `serialNumbersJson` TEXT NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vli_voucherId` ON `voucher_line_items` (`voucherId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vli_companyId` ON `voucher_line_items` (`companyId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `voucher_allocations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `firmId` TEXT NOT NULL, `sourceVoucherId` INTEGER NOT NULL, `sourceType` TEXT NOT NULL, `targetDocNumber` TEXT NOT NULL, `targetServerId` TEXT, `allocatedAmount` REAL NOT NULL, `allocatedDate` TEXT NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_valloc_source` ON `voucher_allocations` (`sourceVoucherId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `stock_movements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `firmId` TEXT NOT NULL, `itemId` INTEGER NOT NULL, `serverItemId` TEXT, `itemName` TEXT NOT NULL, `movementType` TEXT NOT NULL, `quantity` REAL NOT NULL, `unitRate` REAL NOT NULL, `sourceDocumentType` TEXT NOT NULL, `sourceDocumentId` INTEGER NOT NULL, `sourceDocNumber` TEXT NOT NULL, `batchNumber` TEXT NOT NULL, `balanceAfter` REAL NOT NULL, `remarks` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_mov_company` ON `stock_movements` (`companyId`, `createdAt`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `journal_vouchers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `companyId` INTEGER NOT NULL, `firmId` TEXT NOT NULL, `voucherNo` TEXT NOT NULL, `isoDate` TEXT NOT NULL, `sourceDocType` TEXT NOT NULL, `sourceVoucherId` INTEGER NOT NULL, `sourceDocNo` TEXT NOT NULL, `narration` TEXT NOT NULL, `totalDebit` REAL NOT NULL, `totalCredit` REAL NOT NULL, `isVoided` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_jv_company` ON `journal_vouchers` (`companyId`, `isoDate`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `journal_lines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `journalVoucherId` INTEGER NOT NULL, `companyId` INTEGER NOT NULL, `firmId` TEXT NOT NULL, `accountName` TEXT NOT NULL, `accountGroup` TEXT NOT NULL, `debit` REAL NOT NULL, `credit` REAL NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_jl_jv` ON `journal_lines` (`journalVoucherId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_jl_company` ON `journal_lines` (`companyId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `firm_settings` (`firmKey` TEXT NOT NULL, `companyId` INTEGER NOT NULL, `enableGstBilling` INTEGER NOT NULL, `compositionScheme` INTEGER NOT NULL, `enablePosDetermination` INTEGER NOT NULL, `taxInclusiveDefault` INTEGER NOT NULL, `roundOffEnabled` INTEGER NOT NULL, `roundOffMethod` TEXT NOT NULL, `roundOffStep` INTEGER NOT NULL, `stopSaleOnNegativeStock` INTEGER NOT NULL, `partyGstinMandatory` INTEGER NOT NULL, `cashCeilingEnforced` INTEGER NOT NULL, `fyLocked` INTEGER NOT NULL, `fyLockDate` TEXT NOT NULL, `financialYearLabel` TEXT NOT NULL, `salePrefix` TEXT NOT NULL, `purchasePrefix` TEXT NOT NULL, `creditNotePrefix` TEXT NOT NULL, `debitNotePrefix` TEXT NOT NULL, `paymentInPrefix` TEXT NOT NULL, `paymentOutPrefix` TEXT NOT NULL, `enableDoubleEntryPosting` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`firmKey`))")
                        db.execSQL("INSERT INTO stock_movements (companyId, firmId, itemId, itemName, movementType, quantity, unitRate, sourceDocumentType, sourceDocumentId, sourceDocNumber, batchNumber, balanceAfter, remarks, createdAt) VALUES (0, 'firm_v6', 1, 'Existing Serum', 'IN', 5.0, 200.0, 'OPENING', 0, 'OPENING', '', 5.0, 'v6 row', 1000)")
                        db.execSQL("INSERT INTO firm_settings (firmKey, companyId, enableGstBilling, compositionScheme, enablePosDetermination, taxInclusiveDefault, roundOffEnabled, roundOffMethod, roundOffStep, stopSaleOnNegativeStock, partyGstinMandatory, cashCeilingEnforced, fyLocked, fyLockDate, financialYearLabel, salePrefix, purchasePrefix, creditNotePrefix, debitNotePrefix, paymentInPrefix, paymentOutPrefix, enableDoubleEntryPosting, updatedAt) VALUES ('firm_v6', 0, 1, 0, 1, 0, 1, 'Nearest', 1, 1, 0, 1, 0, '', '2026-27', 'INV-', 'PB-', 'CN-', 'DN-', 'REC-', 'PMT-', 1, 1000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        // Step 2: Reopen with Room v8 using BuildXDatabase.MIGRATION_6_7 + MIGRATION_7_8 (Room validates full schema)
        val db = Room.databaseBuilder(ctx, BuildXDatabase::class.java, dbName)
            .addMigrations(
                BuildXDatabase.MIGRATION_2_3,
                BuildXDatabase.MIGRATION_3_4,
                BuildXDatabase.MIGRATION_4_5,
                BuildXDatabase.MIGRATION_5_6,
                BuildXDatabase.MIGRATION_6_7,
                BuildXDatabase.MIGRATION_7_8,
                BuildXDatabase.MIGRATION_8_9,
                BuildXDatabase.MIGRATION_9_10,
                BuildXDatabase.MIGRATION_10_11,
                BuildXDatabase.MIGRATION_11_12,
                BuildXDatabase.MIGRATION_12_13,
                BuildXDatabase.MIGRATION_13_14,
                BuildXDatabase.MIGRATION_14_15
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.buildXDao()
            val preservedMovements = dao.getStockMovementsForCompany(0)
            assertEquals(1, preservedMovements.size)
            assertEquals("Existing Serum", preservedMovements.first().itemName)
            assertEquals(SyncEntityStatus.LOCAL_ONLY, preservedMovements.first().syncStatus)

            val preservedSettings = dao.getFirmSettings("firm_v6")!!
            assertTrue(preservedSettings.stopSaleOnNegativeStock)
            assertEquals("EST-", preservedSettings.estimatePrefix)
            assertEquals(200000.0, preservedSettings.cashCeilingLimit, 0.01)

            // Verify all new parity tables (including v8 party_groups) are writable/readable post-migration
            dao.insertEWayBill(EWayBillEntity(firmId = "firm_v6", ewayBillNo = "EWB-0001", totalValue = 65000.0, status = "GENERATED"))
            dao.insertStaffMember(StaffMemberEntity(firmId = "firm_v6", name = "Cashier 1", role = "BILLER", status = "ACTIVE"))
            dao.insertSerialRecord(SerialImeiEntity(firmId = "firm_v6", itemId = 1L, itemName = "Phone", serialNumber = "SN-99", status = "IN_STOCK"))
            dao.insertLoyaltyTransaction(LoyaltyTransactionEntity(firmId = "firm_v6", partyId = 1L, partyName = "Rahul", type = "EARN", points = 50.0, balanceAfter = 50.0))
            dao.insertPartyGroup(PartyGroupEntity(companyId = 0, firmId = "firm_v6", name = "DOT & KEY", normalizedName = "dot & key"))

            assertEquals(1, dao.observeEWayBillsByCompany(0).first().size)
            assertEquals(1, dao.observeStaffByCompany(0).first().size)
            assertEquals(1, dao.observeSerialRecordsByCompany(0).first().size)
            assertEquals(1, dao.observeLoyaltyTransactionsByCompany(0).first().size)
            assertEquals(1, dao.observePartyGroupsByCompany(0).first().size)
            assertEquals("DOT & KEY", dao.observePartyGroupsByCompany(0).first().first().name)
        } finally {
            db.close()
            ctx.deleteDatabase(dbName)
        }
    }

    @Test
    fun partyGroupCrud_duplicatePrevention_cascadeRename_andInUseDeleteProtection() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()

            // Create group + prevent case-insensitive duplicate
            val (ok1, _) = repo.createPartyGroup("PLUM")
            assertTrue(ok1)
            val (okDup, msgDup) = repo.createPartyGroup("  plum  ")
            assertFalse("Duplicate party group must be rejected", okDup)
            assertTrue(msgDup.contains("already exists", ignoreCase = true))

            val createdGroup = dao.observePartyGroupsByCompany(0).first().first()
            assertEquals("PLUM", createdGroup.name)

            // Assign party to group
            val partyId = repo.addParty(
                name = "Plum Beauty Store",
                area = "Kolkata",
                partyGroup = "PLUM",
                phone = "9830011223",
                balance = 0.0,
                type = PartyType.SETTLED,
                note = ""
            )
            assertEquals("PLUM", dao.getPartyById(partyId)!!.partyGroup)

            // Delete while in-use must fail safely
            val (delBlocked, delMsg) = repo.deletePartyGroup(createdGroup)
            assertFalse("In-use party group must not be deleted", delBlocked)
            assertTrue(delMsg.contains("assigned", ignoreCase = true))

            // Rename group must cascade to assigned party
            val (renOk, _) = repo.updatePartyGroup(createdGroup, "PLUM RETAIL")
            assertTrue(renOk)
            assertEquals("PLUM RETAIL", dao.getPartyById(partyId)!!.partyGroup)

            // Create unused group and delete it cleanly
            val (ok2, _) = repo.createPartyGroup("TEMP GROUP")
            assertTrue(ok2)
            val tempGroup = dao.getPartyGroupByNormalizedName(0, "temp group")!!
            val (delOk, _) = repo.deletePartyGroup(tempGroup)
            assertTrue("Unused party group must delete cleanly", delOk)
            assertEquals(1, dao.observePartyGroupsByCompany(0).first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun partyGroupMaster_isFirmScoped_andExcludesInactiveOrUnrelatedPartyText() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.buildXDao()
            dao.insertPartyGroup(PartyGroupEntity(companyId = 0, firmId = "firm_a", name = "Wholesale", normalizedName = "wholesale"))
            dao.insertPartyGroup(PartyGroupEntity(companyId = 0, firmId = "firm_a", name = "Retired", normalizedName = "retired", isActive = false))
            dao.insertPartyGroup(PartyGroupEntity(companyId = 1, firmId = "firm_b", name = "All Brands", normalizedName = "all brands"))

            // A party's legacy/free-text category must never turn into a Party Group master option.
            dao.insertParty(
                com.example.data.PartyEntity(
                    companyId = 0,
                    firmId = "firm_a",
                    name = "Legacy Party",
                    area = "",
                    partyGroup = "ALL BRANDS",
                    balance = 0.0,
                    type = PartyType.SETTLED,
                    lastBillLabel = ""
                )
            )

            assertEquals(listOf("Wholesale"), dao.observePartyGroupsByCompany(0).first().map { it.name })
            assertEquals(listOf("All Brands"), dao.observePartyGroupsByCompany(1).first().map { it.name })
        } finally {
            db.close()
        }
    }

    @Test
    fun itemImport_preservesAllFields_preventsDuplicateBarcodes_andDeletesCleanly() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()

            val rows = listOf(
                com.example.util.ImportItemRow(
                    rowId = 1L, name = "Face Serum 30ml", category = "Skincare", itemType = "GOODS",
                    hsnCode = "3304", unit = "BTL", mrp = 599.0, salePrice = 499.0, purchasePrice = 320.0,
                    gstRate = 18, sku = "FS-001", openingStock = 25, isUpdate = false, barcode = "8901234567890"
                ),
                // Duplicate barcode with different name must update, not create a duplicate item
                com.example.util.ImportItemRow(
                    rowId = 2L, name = "Face Serum 30ml Updated", category = "Skincare", itemType = "GOODS",
                    hsnCode = "3304", unit = "BTL", mrp = 599.0, salePrice = 510.0, purchasePrice = 330.0,
                    gstRate = 18, sku = "FS-001", openingStock = 25, isUpdate = true, barcode = "8901234567890"
                )
            )
            val (ins, upd) = repo.bulkUpsertStockItems(rows)
            assertEquals(1, ins)
            assertEquals(1, upd)

            val items = dao.observeStockItemsByCompany(0).first()
            assertEquals("Duplicate barcode must not create 2 items", 1, items.size)
            val saved = items.first()
            assertEquals("Face Serum 30ml Updated", saved.name)
            assertEquals(510.0, saved.salePrice, 0.01)
            assertEquals(330.0, saved.purchasePrice, 0.01)
            assertEquals(599.0, saved.mrp, 0.01)
            assertEquals("8901234567890", saved.barcode)
            assertEquals("Skincare", saved.category)

            // Delete item cleanly
            repo.deleteStockItem(saved)
            assertEquals(0, dao.observeStockItemsByCompany(0).first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun resourcesPriority3_partyImport_exportItems_bulkUpdate_andVerifyMyData() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()

            // 1. Import Parties with Party Group preservation & duplicate prevention
            val (pIns, pUpd) = repo.bulkUpsertParties(
                listOf(
                    com.example.util.ImportPartyRow(
                        rowId = 1L, name = "Lotus Traders", partyType = "CUSTOMER", category = "DOT & KEY",
                        phone = "9830012345", gstin = "19AABCL1234F1Z5", address = "Kolkata",
                        openingBalance = 1500.0, isUpdate = false
                    ),
                    com.example.util.ImportPartyRow(
                        rowId = 2L, name = "Lotus Traders", partyType = "CUSTOMER", category = "DOT & KEY",
                        phone = "9830012345", gstin = "19AABCL1234F1Z5", address = "Salt Lake",
                        openingBalance = 1500.0, isUpdate = true
                    )
                )
            )
            assertEquals(1, pIns)
            assertEquals(1, pUpd)
            val groups = dao.observePartyGroupsByCompany(0).first()
            assertTrue("Imported Party Group must be persisted", groups.any { it.name == "DOT & KEY" })
            val parties = dao.observePartiesByCompany(0).first()
            assertEquals(1, parties.size)
            assertEquals("DOT & KEY", parties.first().partyGroup)

            // 2. Bulk Update Items preserves untouched fields + Export Items uses real Room data
            val itemId = repo.addStockItem(
                name = "Hydra Gel", hsnCode = "3304", unit = "PCS", quantity = 12,
                salePrice = 250.0, gstRate = 18, itemCode = "HG-101", purchasePrice = 180.0,
                mrp = 299.0, barcode = "8901112223334", category = "Skincare"
            )
            val orig = dao.getStockItemById(itemId)!!
            repo.bulkUpdateStockItems(listOf(orig.copy(gstRate = 12)))
            val afterBulk = dao.getStockItemById(itemId)!!
            assertEquals(12, afterBulk.gstRate)
            assertEquals("HG-101", afterBulk.itemCode)
            assertEquals(180.0, afterBulk.purchasePrice, 0.01)
            assertEquals("8901112223334", afterBulk.barcode)

            val out = java.io.ByteArrayOutputStream()
            com.example.util.SpreadsheetImportHelper.writeExportedItemsCsv(
                outputStream = out,
                items = listOf(afterBulk),
                inactiveItemIds = emptySet(),
                itemCategories = emptyMap(),
                itemLowStockAlerts = emptyMap(),
                itemDiscounts = emptyMap(),
                itemBarcodes = emptyMap()
            )
            val csv = out.toString("UTF-8")
            assertTrue("Export must contain real SKU HG-101", csv.contains("HG-101"))
            assertTrue("Export must contain real barcode", csv.contains("8901112223334"))
            assertFalse("Export must NOT fabricate SKU-BX-001", csv.contains("SKU-BX-001"))

            // 3. Verify My Data detects real issues without mutating records
            val badPartyId = repo.addParty(
                name = "Bad GST Party", area = "Delhi", partyGroup = "General",
                phone = "9811100000", balance = 0.0, type = PartyType.SETTLED, note = "",
                gstin = "INVALID123"
            )
            val audit = com.example.domain.DataIntegrityVerifier.runAudit(
                parties = dao.observePartiesByCompany(0).first(),
                partyGroups = dao.observePartyGroupsByCompany(0).first(),
                stockItems = dao.observeStockItemsByCompany(0).first(),
                vouchers = emptyList(),
                voucherLineItems = emptyList(),
                journalVouchers = emptyList(),
                journalLines = emptyList()
            )
            assertTrue("Invalid GSTIN must be flagged as ERROR", audit.errorCount >= 1)
            assertTrue(audit.checks.first { it.id == "gstin_format" }.details.any { it.contains("INVALID123") })
            assertEquals("Verify My Data must never mutate records", "INVALID123", dao.getPartyById(badPartyId)!!.gstin)
        } finally {
            db.close()
        }
    }

    @Test
    fun rc95Defects_reg001_reg002_reg003_reg004_reg005_allVerifiedLocally() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()

            // REG-002: Contra + Manual Journal validation & balanced double-entry posting
            val (badContra, _) = repo.saveContraVoucher(null, "Cash Account", "Cash Account", 1000.0)
            assertFalse("Same from/to Contra must be rejected", badContra)
            val (okContra, _) = repo.saveContraVoucher(null, "Cash Account", "Bank Account", 5000.0, narration = "Cash deposit")
            assertTrue(okContra)

            val (unbalancedMj, _) = repo.saveManualJournal(null, narration = "Bad JV", lines = listOf(
                Triple("Rent", "EXPENSE", 1000.0 to 0.0),
                Triple("Cash Account", "ASSET", 0.0 to 900.0)
            ))
            assertFalse("Unbalanced Manual Journal must be rejected", unbalancedMj)
            val (okMj, _) = repo.saveManualJournal(null, narration = "Accrued Rent", lines = listOf(
                Triple("Rent Expense", "EXPENSE", 2500.0 to 0.0),
                Triple("Rent Payable", "LIABILITY", 0.0 to 2500.0)
            ))
            assertTrue(okMj)

            // REG-003: Dedicated Expense & Other Income entities (NOT PAYMENT_OUT)
            val (okExp, _) = repo.saveExpense(null, "Electricity", 1200.0, paymentMode = "BANK", notes = "Nov Bill")
            assertTrue(okExp)
            val (okInc, _) = repo.saveIncome(null, "Commission Income", 3000.0, paymentMode = "BANK", notes = "Dealer bonus")
            assertTrue(okInc)
            assertEquals("Dedicated Expense must NOT insert PAYMENT_OUT voucher", 0, dao.observeVouchersByCompany(0).first().size)
            assertEquals(1, dao.observeExpensesByCompany(0).first().size)
            assertEquals(1, dao.observeIncomesByCompany(0).first().size)

            // Verify double-entry journals are posted & balanced (Dr == Cr) for Contra + MJ + Expense + Income
            val jvs = dao.observeJournalVouchersByCompany(0).first()
            val jLines = dao.observeActiveJournalLinesByCompany(0).first()
            assertEquals(4, jvs.size)
            jvs.forEach { jv ->
                val ls = jLines.filter { it.journalVoucherId == jv.id }
                assertEquals("Journal ${jv.voucherNo} must be balanced", ls.sumOf { it.debit }, ls.sumOf { it.credit }, 0.01)
            }

            // REG-004: Bank Account Room persistence & opening balance hydration into Trial Balance & Cash Flow
            val (okBank, _) = repo.saveBankAccount(null, "RC95 Corp", "HDFC Bank", accountNumber = "5020001234", ifscCode = "HDFC0001234", openingBalance = 25000.0, isPrimary = true)
            assertTrue(okBank)
            assertEquals(1, dao.observeBankAccountsByCompany(0).first().size)

            // REG-001: Android P&L grossSales/grossPurchases must strictly use taxable value (excluding GST)
            val saleVoucher = VoucherEntity(
                id = 10L, companyId = 0, partyName = "Buyer", voucherType = VoucherType.SALE,
                voucherNumber = "INV-001", amount = 1180.0, taxableValue = 1000.0, cgst = 90.0, sgst = 90.0,
                gstPercent = 18, dateLabel = "02 Dec, 26", status = "PAID"
            )
            val testUiState = com.example.viewmodel.BuildXUiState(
                vouchers = listOf(saleVoucher),
                expenses = dao.observeExpensesByCompany(0).first(),
                incomes = dao.observeIncomesByCompany(0).first(),
                contraVouchers = dao.observeContraVouchersByCompany(0).first(),
                bankAccounts = dao.observeBankAccountsByCompany(0).first(),
                journalVouchers = jvs,
                journalLines = jLines
            )
            val pnl = com.example.ui.screens.reports.computePnlMetrics(
                testUiState,
                com.example.ui.screens.reports.ReportFilterState(periodPreset = "All Time")
            )
            assertEquals("REG-001: P&L grossSales must be taxable 1000.0 (NOT 1180.0)", 1000.0, pnl.grossSales, 0.01)
            assertEquals("REG-001: P&L netSales must be taxable 1000.0", 1000.0, pnl.netSales, 0.01)
            // Net Profit = 1000 (taxable sales) + 3000 (other income) - 1200 (expense) = 2800.0
            assertEquals("REG-001+REG-003: P&L netProfit must include Other Income & Expense", 2800.0, pnl.netProfit, 0.01)

            val cf = com.example.ui.screens.reports.computeCashFlowSummary(
                testUiState,
                com.example.ui.screens.reports.ReportFilterState(periodPreset = "All Time")
            )
            assertEquals("REG-004: Cash Flow opening balance must come from synced BankAccountEntity", 25000.0, cf.openingBalance, 0.01)

            // REG-005: Atomic FY Close & Rollback
            repo.closeFinancialYearAtomic("FY 2026-27", "2026-04-01", "2027-03-31", "2027-03-31")
            assertTrue(repo.getFirmSettingsSync().fyLocked)
            repo.rollbackFinancialYearAtomic("FY 2026-27")
            assertFalse(repo.getFirmSettingsSync().fyLocked)
        } finally {
            db.close()
        }
    }
}
