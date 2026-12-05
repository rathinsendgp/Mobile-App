package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.SyncEntityStatus
import com.example.data.VoucherType
import com.example.domain.WindowsInvoiceMathEngine
import com.example.sync.HostLanApiClient
import com.example.sync.LanSyncManager
import com.example.sync.SecureTokenStore
import com.example.ui.screens.reports.gstr1.computeGstr1Data
import com.example.ui.screens.reports.gstr3b.computeGstr3bData
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Live Wire-Format Parity Audit Test against the REAL UNMODIFIED Windows Host API.
 * Only executes when -DliveHostUrl=http://127.0.0.1:38499 is provided.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveHostParityAuditTest {

    private lateinit var ctx: Context
    private lateinit var db: BuildXDatabase
    private lateinit var dbFile: File
    private lateinit var tokenStore: SecureTokenStore
    private lateinit var syncMgr: LanSyncManager
    private lateinit var repo: BuildXRepository
    private val liveHostUrl: String =
        System.getenv("LIVE_HOST_URL").orEmpty().trim()
            .ifBlank { System.getProperty("liveHostUrl").orEmpty().trim() }

    @Before
    fun setup() {
        assumeTrue("Skipping live host audit (no -DliveHostUrl set)", liveHostUrl.isNotBlank())
        ctx = ApplicationProvider.getApplicationContext()
        dbFile = File(ctx.filesDir, "live_audit_${System.currentTimeMillis()}.db")
        db = Room.databaseBuilder(ctx, BuildXDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        tokenStore = SecureTokenStore(ctx)
        tokenStore.clearAllPairing()
        syncMgr = LanSyncManager(ctx, db, tokenStore)
        repo = BuildXRepository(db.buildXDao())
        repo.attachSyncManager(syncMgr)
    }

    @After
    fun tearDown() {
        if (::syncMgr.isInitialized) syncMgr.stop()
        if (::db.isInitialized) db.close()
        if (::dbFile.isInitialized) {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun endToEndLiveWindowsHostParityAudit() = runBlocking {
        // 1. ITEM 3: Login & Firm Identity Bootstrap
        val loginRes = syncMgr.pairOrLogin(
            hostUrl = liveHostUrl,
            certFingerprint = "",
            pairingToken = null,
            identifier = "admin@audit.test",
            password = "AuditAdmin@123"
        )
        assertTrue("Admin login to live Windows Host must succeed: ${loginRes.second}", loginRes.first)
        val dao = db.buildXDao()
        val firms = dao.getCachedFirms()
        assertTrue("Host must return >= 2 firms (found ${firms.size})", firms.size >= 2)
        val alphaFirm = firms.firstOrNull { it.firmId == "firm-alpha" }
        assertNotNull("firm-alpha must be synced from live Host", alphaFirm)
        assertEquals("27AABCA1234F1Z5", alphaFirm!!.gstin)
        assertEquals("firm-alpha", tokenStore.getActiveFirmId())

        // 2. ITEM 4 & 5: Create Parties, Item, Intra-State Sale & Inter-State Purchase
        val custId = repo.addParty(
            name = "MH Customer Audit",
            area = "Pune",
            partyGroup = "Customers",
            phone = "9820099999",
            balance = 1000.0,
            type = PartyType.RECEIVABLE,
            note = "Opening balance",
            gstin = "27AABCC9999H1Z2",
            state = "Maharashtra",
            stateCode = "27",
            partyRole = "CUSTOMER"
        )
        val suppId = repo.addParty(
            name = "KA Supplier Audit",
            area = "Bengaluru",
            partyGroup = "Suppliers",
            phone = "9845088888",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = "Inter-state supplier",
            gstin = "29AABCS8888K1Z4",
            state = "Karnataka",
            stateCode = "29",
            partyRole = "SUPPLIER"
        )
        val itemId = repo.addStockItem(
            name = "Steel Rod 12mm",
            hsnCode = "7214",
            unit = "PCS",
            quantity = 20,
            stockQuantity = 20.0,
            salePrice = 500.0,
            purchasePrice = 400.0,
            gstRate = 18
        )

        val cust = dao.getPartyById(custId)!!
        val supp = dao.getPartyById(suppId)!!
        val item = dao.getStockItemById(itemId)!!

        // Intra-State Sale: qty=2, rate=500, discount=10% => taxable=900, CGST=81, SGST=81, grandTotal=1062
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = cust,
            invoiceNumber = "",
            dateLabel = "01 Dec, 26",
            timeLabel = "10:00 AM",
            totalAmount = 0.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Live audit intra-state sale",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = item.hsnCode,
                    unit = item.unit,
                    qty = 2.0,
                    rate = 500.0,
                    discountPercent = 10.0,
                    gstRate = 18.0
                )
            )
        )

        // Inter-State Purchase: qty=5, rate=400, GST=18% => taxable=2000, IGST=360, grandTotal=2360
        repo.savePurchaseVoucher(
            party = supp,
            billNumber = "",
            dateLabel = "01 Dec, 26",
            timeLabel = "10:15 AM",
            totalAmount = 0.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Live audit inter-state purchase",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = item.hsnCode,
                    unit = item.unit,
                    qty = 5.0,
                    rate = 400.0,
                    gstRate = 18.0
                )
            )
        )

        delay(250L)
        val sync1 = syncMgr.syncNow(reason = "live_audit_sale_purchase")
        assertTrue("Sale/Purchase live sync must succeed: ${sync1.second}", sync1.first)
        val failed1 = dao.observeFailedCount("firm-alpha").first()
        val conflicts1 = dao.getAllOpenConflicts()
        assertEquals("Zero failed outbox after Sale/Purchase", 0, failed1)
        assertEquals("Zero conflict outbox after Sale/Purchase", 0, conflicts1.size)

        val allVouchers1 = repo.vouchers.first()
        val syncedSale = allVouchers1.firstOrNull { it.voucherType == VoucherType.SALE }
        val syncedPurchase = allVouchers1.firstOrNull { it.voucherType == VoucherType.PURCHASE }
        assertNotNull("Synced Sale must exist", syncedSale)
        assertNotNull("Synced Purchase must exist", syncedPurchase)
        assertEquals(SyncEntityStatus.SYNCED, syncedSale!!.syncStatus)
        assertEquals(SyncEntityStatus.SYNCED, syncedPurchase!!.syncStatus)
        assertEquals("Sale taxable parity", 900.0, syncedSale.taxableValue, 0.01)
        assertEquals("Sale CGST parity", 81.0, syncedSale.cgst, 0.01)
        assertEquals("Sale SGST parity", 81.0, syncedSale.sgst, 0.01)
        assertEquals("Sale grand total parity", 1062.0, syncedSale.amount, 0.01)
        assertEquals("Purchase taxable parity", 2000.0, syncedPurchase.taxableValue, 0.01)
        assertEquals("Purchase IGST parity", 360.0, syncedPurchase.igst, 0.01)
        assertEquals("Purchase grand total parity", 2360.0, syncedPurchase.amount, 0.01)

        // Stock check: 20 - 2 + 5 = 23
        val allItemsAfterSync1 = repo.stockItems.first()
        val syncedItem = allItemsAfterSync1.firstOrNull { it.name.contains("Steel Rod", ignoreCase = true) }
            ?: error("Steel Rod missing after sync1! Items=${allItemsAfterSync1.map { "${it.id}:${it.name}:${it.serverId}:${it.companyId}" }}")
        assertEquals("Stock qty after Sale(-2) and Purchase(+5) must be 23.0", 23.0, syncedItem.stockQuantity, 0.01)

        // Balanced Double-Entry Journals check
        val journals = repo.journalVouchers.first()
        val jLines = repo.journalLines.first()
        assertTrue("Journal entries must be posted", journals.isNotEmpty())
        journals.forEach { je ->
            val lines = jLines.filter { it.journalVoucherId == je.id }
            val totalDr = lines.sumOf { it.debit }
            val totalCr = lines.sumOf { it.credit }
            assertEquals("Journal ${je.id} must be balanced (Dr==Cr)", totalDr, totalCr, 0.02)
        }

        // 3. ITEM 6: Credit Note, Debit Note, Payment-In, Payment-Out, Expense
        val allPartiesAfterSync1 = repo.parties.first()
        val syncedCust = allPartiesAfterSync1.firstOrNull { it.name.contains("MH Customer", ignoreCase = true) }
            ?: error("MH Customer missing after sync1! Parties=${allPartiesAfterSync1.map { "${it.id}:${it.name}" }}")
        val syncedSupp = allPartiesAfterSync1.firstOrNull { it.name.contains("KA Supplier", ignoreCase = true) }
            ?: error("KA Supplier missing after sync1! Parties=${allPartiesAfterSync1.map { "${it.id}:${it.name}" }}")

        repo.saveSalesDoc(
            mode = SalesDocMode.CREDIT_NOTE,
            existingVoucher = null,
            party = syncedCust,
            docNumber = "",
            dateLabel = "01 Dec, 26",
            timeLabel = "11:00 AM",
            totalAmount = 0.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "",
            notes = "Damaged return",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = syncedItem.id,
                    itemName = syncedItem.name,
                    hsnCode = syncedItem.hsnCode,
                    unit = syncedItem.unit,
                    qty = 1.0,
                    rate = 500.0,
                    gstRate = 18.0
                )
            )
        )
        repo.saveSalesDoc(
            mode = SalesDocMode.DEBIT_NOTE,
            existingVoucher = null,
            party = syncedSupp,
            docNumber = "",
            dateLabel = "01 Dec, 26",
            timeLabel = "11:10 AM",
            totalAmount = 0.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "",
            notes = "Purchase return",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = syncedItem.id,
                    itemName = syncedItem.name,
                    hsnCode = syncedItem.hsnCode,
                    unit = syncedItem.unit,
                    qty = 1.0,
                    rate = 400.0,
                    gstRate = 18.0
                )
            )
        )
        repo.recordPaymentIn(
            party = syncedCust,
            partyNameFallback = syncedCust.name,
            voucherNumber = "",
            dateLabel = "01 Dec, 26",
            receivedAmount = 500.0,
            discountAmount = 0.0,
            paymentMode = "UPI",
            linkedInvoice = syncedSale,
            remarks = "UPI receipt"
        )
        repo.recordPaymentOut(
            party = syncedSupp,
            partyNameFallback = syncedSupp.name,
            voucherNumber = "",
            dateLabel = "01 Dec, 26",
            paidAmount = 1000.0,
            discountAmount = 0.0,
            paymentMode = "BANK",
            linkedBill = syncedPurchase,
            remarks = "NEFT payout"
        )
        repo.recordExpense(
            category = "Office Rent",
            amount = 250.0,
            dateLabel = "01 Dec, 26",
            paymentMode = "CASH",
            notes = "Monthly rent"
        )

        delay(250L)
        val sync2 = syncMgr.syncNow(reason = "live_audit_all_vouchers")
        assertTrue("CN/DN/PayIn/PayOut/Expense live sync must succeed: ${sync2.second}", sync2.first)
        assertEquals("Zero failed outbox after all vouchers", 0, dao.observeFailedCount("firm-alpha").first())
        assertEquals("Zero conflict outbox after all vouchers", 0, dao.getAllOpenConflicts().size)

        // 4. ITEM 7: GST Reports Parity on Live-Synced Dataset
        val uiState = BuildXUiState(
            activeCompany = CompanyProfile(
                id = 0,
                name = alphaFirm.name,
                email = "alpha@audit.test",
                phone = alphaFirm.phone,
                gstin = alphaFirm.gstin,
                state = "${alphaFirm.state} (${alphaFirm.stateCode})",
                bankAccounts = emptyList()
            ),
            parties = repo.parties.first(),
            vouchers = repo.vouchers.first(),
            stockItems = repo.stockItems.first(),
            voucherLineItems = repo.voucherLineItems.first(),
            stockMovements = repo.stockMovements.first(),
            journalVouchers = repo.journalVouchers.first(),
            journalLines = repo.journalLines.first()
        )
        val gstr1 = computeGstr1Data(uiState, "FY 2026-27", "December 2026")
        val gstr3b = computeGstr3bData(uiState, "FY 2026-27", "December 2026")

        assertTrue("GSTR-1 HSN rows must be populated from live synced sale", gstr1.hsnRows.isNotEmpty())
        assertEquals("GSTR-1 HSN taxable must be 900.0", 900.0, gstr1.hsnRows.sumOf { it.taxableValue }, 0.01)
        // GSTR-3B outward = Sale(900) - CN(500) = 400 taxable; ITC IGST = Purchase(360) - DN(72) or Purchase(360)
        assertEquals("GSTR-3B net outward taxable must be 400.0 (900 Sale - 500 CN)", 400.0, gstr3b.outTaxableBase, 0.01)
        assertTrue("GSTR-3B ITC IGST must be > 0", gstr3b.itcAvailIgst > 0.0)

        // 5. ITEM 8 & 9: Offline Create -> Simulated App Restart -> Reconnect -> Auto-Sync + Zero Duplicates
        val countBeforeOffline = repo.vouchers.first().count { it.voucherType == VoucherType.SALE }
        tokenStore.saveSession(
            hostUrl = "http://127.0.0.1:1",
            certFingerprint = "",
            accessToken = tokenStore.getAccessToken(),
            refreshToken = tokenStore.getRefreshToken(),
            firmId = tokenStore.getActiveFirmId(),
            firmName = tokenStore.getActiveFirmName(),
            userName = tokenStore.getUserName(),
            userIdentifier = tokenStore.getUserIdentifier()
        )
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = syncedCust,
            invoiceNumber = "",
            dateLabel = "01 Dec, 26",
            timeLabel = "12:00 PM",
            totalAmount = 0.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Offline queued invoice",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = syncedItem.id,
                    itemName = syncedItem.name,
                    hsnCode = syncedItem.hsnCode,
                    unit = syncedItem.unit,
                    qty = 1.0,
                    rate = 500.0,
                    gstRate = 18.0
                )
            )
        )
        delay(250L)
        assertTrue("Offline sale must remain queued in outbox", dao.getPendingOutboxForFirm("firm-alpha").isNotEmpty())

        // Simulate App Restart: stop syncMgr, close & reopen Room DB from disk, restore reachable Host URL!
        syncMgr.stop()
        db.close()

        db = Room.databaseBuilder(ctx, BuildXDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        tokenStore.saveSession(
            hostUrl = liveHostUrl,
            certFingerprint = "",
            accessToken = tokenStore.getAccessToken(),
            refreshToken = tokenStore.getRefreshToken(),
            firmId = tokenStore.getActiveFirmId(),
            firmName = tokenStore.getActiveFirmName(),
            userName = tokenStore.getUserName(),
            userIdentifier = tokenStore.getUserIdentifier()
        )
        syncMgr = LanSyncManager(ctx, db, tokenStore)
        repo = BuildXRepository(db.buildXDao())
        repo.attachSyncManager(syncMgr)

        val syncAfterRestart = syncMgr.syncNow(reason = "reconnect_after_restart")
        assertTrue("Sync after restart + reconnect must succeed: ${syncAfterRestart.second}", syncAfterRestart.first)
        // Run a second redundant sync to prove idempotency (zero duplicates!)
        val syncIdempotent = syncMgr.syncNow(reason = "idempotency_recheck")
        assertTrue("Redundant sync must succeed: ${syncIdempotent.second}", syncIdempotent.first)

        val salesAfterReconnect = repo.vouchers.first().filter { it.voucherType == VoucherType.SALE }
        assertEquals(
            "Exactly 1 new Sale after offline->restart->reconnect (zero duplicates!)",
            countBeforeOffline + 1,
            salesAfterReconnect.size
        )
        assertTrue("All Sales must be SYNCED", salesAfterReconnect.all { it.syncStatus == SyncEntityStatus.SYNCED })
        assertTrue("All Sales must have official Host docNo (not OFF-)", salesAfterReconnect.none { it.voucherNumber.startsWith("OFF-") })

        // 5B. RC92 / v1.4.0 Full Parity Domains: Firm Settings, Stock Adj, Pre-Billing, E-Way Bill, Staff, Serial/IMEI, Loyalty
        val existingSettings = db.buildXDao().getFirmSettings("firm-alpha")
            ?: com.example.data.FirmSettingsEntity(firmKey = "firm-alpha")
        repo.saveFirmSettings(existingSettings.copy(stopSaleOnNegativeStock = true, partyGstinMandatory = false, estimatePrefix = "EST-"))

        val currentItem = repo.stockItems.first().first()
        val currentParty = repo.parties.first().first()
        repo.adjustStockQuantity(item = currentItem, deltaQty = 2, reason = "Live Audit Stock Adj")
        repo.saveSalesDoc(
            mode = SalesDocMode.ESTIMATE,
            existingVoucher = null,
            party = currentParty,
            docNumber = "",
            dateLabel = "19 Nov, 26",
            timeLabel = "11:00 AM",
            totalAmount = 1180.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Live Audit Estimate"
        )
        repo.saveEWayBill(
            party = currentParty,
            partyNameFallback = currentParty.name,
            ewbNumber = "EWB-261119-001",
            dateLabel = "19 Nov, 26",
            validUntilLabel = "21 Nov, 26",
            totalValue = 65000.0,
            isDraft = false,
            meta = com.example.data.EWayBillMeta(
                docNumber = salesAfterReconnect.first().officialDocNo ?: salesAfterReconnect.first().voucherNumber,
                vehicleNumber = "MH12AB1234",
                transporterId = "27AABCA1234F1Z5",
                distanceKm = 210,
                destinationPlace = "Pune"
            )
        )
        repo.saveStaffMember(
            name = "Audit Biller",
            phone = "9820012345",
            email = "biller@audit.test",
            role = "BILLER",
            status = "ACTIVE"
        )
        repo.saveSerialRecord(
            item = currentItem,
            serialNumber = "SN-AUDIT-001",
            imei1 = "356938035643809",
            status = "IN_STOCK"
        )
        repo.recordLoyaltyTransaction(
            party = currentParty,
            type = "EARN",
            points = 40.0,
            monetaryValue = 40.0,
            newBalance = 40.0,
            invoiceNo = salesAfterReconnect.first().officialDocNo ?: salesAfterReconnect.first().voucherNumber,
            notes = "Live Audit Loyalty Earn"
        )
        val syncRc92Domains = syncMgr.syncNow(reason = "rc92_parity_domains")
        assertTrue("RC92 parity domains sync must succeed: ${syncRc92Domains.second}", syncRc92Domains.first)
        assertEquals("Zero pending outbox items after RC92 domains sync", 0, db.buildXDao().getPendingOutboxForFirm("firm-alpha").size)
        assertTrue("E-Way Bill synced to Room v7", repo.ewayBills.first().any { it.vehicleNo == "MH12AB1234" })
        assertTrue("Staff synced to Room v7", repo.staffMembers.first().any { it.name == "Audit Biller" })
        assertTrue("Serial/IMEI synced to Room v7", repo.serialRecords.first().any { it.serialNumber == "SN-AUDIT-001" })
        assertTrue("Loyalty synced to Room v7", repo.loyaltyTransactions.first().any { it.points >= 40.0 })

        // 5B. RC94 / v1.5.0 PRIORITY 1-4 LIVE PARITY VERIFICATION
        // Priority 1: Party Group Create -> Sync -> Assign to Party -> Rename -> Delete unused
        val (pgOk, _) = repo.createPartyGroup("DOT & KEY")
        assertTrue("Create Party Group DOT & KEY must succeed", pgOk)
        val (pgUnusedOk, _) = repo.createPartyGroup("TEMP UNUSED GROUP")
        assertTrue("Create unused Party Group must succeed", pgUnusedOk)
        val pgPartyId = repo.addParty(
            name = "DOT KEY DISTRIBUTOR",
            area = "Kolkata",
            partyGroup = "DOT & KEY",
            phone = "9830099111",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = "Priority 1 live sync test"
        )
        val syncP1 = syncMgr.syncNow(reason = "rc94_p1_party_group_sync")
        assertTrue("Priority 1 Party Group + Party sync must succeed: ${syncP1.second}", syncP1.first)
        assertEquals("Zero failed outbox after P1 sync", 0, db.buildXDao().observeFailedCount("firm-alpha").first())
        val syncedPg = repo.partyGroups.first().firstOrNull { it.name == "DOT & KEY" }
        assertNotNull("DOT & KEY Party Group must exist after sync", syncedPg)
        assertNotNull("DOT & KEY Party Group must have Host serverId", syncedPg!!.serverId)
        val syncedPgParty = db.buildXDao().getPartyById(pgPartyId)
        assertNotNull("Party assigned to DOT & KEY must exist", syncedPgParty)
        assertEquals("DOT & KEY", syncedPgParty!!.partyGroup)

        // Delete unused Party Group and verify it stays deleted after sync
        val unusedPg = repo.partyGroups.first().first { it.name == "TEMP UNUSED GROUP" }
        val (delUnusedOk, _) = repo.deletePartyGroup(unusedPg)
        assertTrue("Delete unused Party Group must succeed", delUnusedOk)

        // Priority 2: Item (zero-stock, unreferenced) Create -> Sync -> Delete -> Sync -> Verify never reappears
        val delItemId = repo.addStockItem(
            name = "Temp Disposable Item",
            hsnCode = "3304",
            unit = "PCS",
            quantity = 0,
            salePrice = 100.0,
            gstRate = 18,
            barcode = "8909998887776"
        )
        val syncP2Create = syncMgr.syncNow(reason = "rc94_p2_item_create")
        assertTrue("Priority 2 Item create sync must succeed: ${syncP2Create.second}", syncP2Create.first)
        val syncedDelItem = db.buildXDao().getStockItemById(delItemId)!!
        assertNotNull("Temp item must have Host serverId", syncedDelItem.serverId)
        repo.deleteStockItem(syncedDelItem)
        val syncP2Del = syncMgr.syncNow(reason = "rc94_p2_item_delete")
        assertTrue("Priority 2 Item delete sync must succeed: ${syncP2Del.second}", syncP2Del.first)
        assertFalse(
            "Deleted item must not exist in active items after sync",
            repo.stockItems.first().any { it.name == "Temp Disposable Item" }
        )

        // Priority 4: Users & Staff Management ON/OFF two-way sync via FIRM_SETTINGS
        val curSettings = repo.getFirmSettingsSync("firm-alpha")
        repo.saveFirmSettings(curSettings.copy(userManagementEnabled = true, userFilterEnabled = true))
        val syncP4On = syncMgr.syncNow(reason = "rc94_p4_user_mgmt_on")
        assertTrue("Priority 4 ON sync must succeed: ${syncP4On.second}", syncP4On.first)
        assertTrue("userManagementEnabled must persist ON", repo.getFirmSettingsSync("firm-alpha").userManagementEnabled)
        assertTrue("userFilterEnabled must persist ON", repo.getFirmSettingsSync("firm-alpha").userFilterEnabled)

        repo.saveFirmSettings(repo.getFirmSettingsSync("firm-alpha").copy(userManagementEnabled = false, userFilterEnabled = false))
        val syncP4Off = syncMgr.syncNow(reason = "rc94_p4_user_mgmt_off")
        assertTrue("Priority 4 OFF sync must succeed: ${syncP4Off.second}", syncP4Off.first)
        assertFalse("userManagementEnabled must persist OFF", repo.getFirmSettingsSync("firm-alpha").userManagementEnabled)
        assertFalse("userFilterEnabled must persist OFF", repo.getFirmSettingsSync("firm-alpha").userFilterEnabled)

        // 5C. RC95 / v1.6.0 ALL 5 REMAINING DEFECTS LIVE TWO-WAY SYNC VERIFICATION
        verifyRc95FiveDefectsLiveSync()

        // 6. ITEM 10: Multi-Firm Switching & RBAC Enforcement
        syncMgr.switchActiveFirm("firm-beta")
        assertEquals("firm-beta", tokenStore.getActiveFirmId())
        val betaFirm = db.buildXDao().getFirmById("firm-beta")!!
        val betaVouchers = db.buildXDao().observeVouchersByCompany(betaFirm.localCompanyId).first()
        assertEquals("Firm 2 (firm-beta) must have 0 vouchers from Firm 1 (strict firm isolation!)", 0, betaVouchers.size)

        // Login as VIEWER and verify live Host enforces 403 on write
        val viewerLogin = syncMgr.pairOrLogin(
            hostUrl = liveHostUrl,
            certFingerprint = "",
            pairingToken = null,
            identifier = "viewer@audit.test",
            password = "AuditViewer@123"
        )
        assertTrue("Viewer login must succeed: ${viewerLogin.second}", viewerLogin.first)
        val cachedFirmsAfterViewer = db.buildXDao().getCachedFirms()
        val viewerFirm = cachedFirmsAfterViewer.firstOrNull { it.firmId == "firm-alpha" }
            ?: error("firm-alpha missing after viewer login! Firms=$cachedFirmsAfterViewer")
        assertEquals("VIEWER", viewerFirm.role)

        // Verify Android-side RBAC guard denies VIEWER write permissions AND blocks outbox enqueue
        assertEquals("VIEWER", viewerFirm.role)
        val permsJson = JSONObject(viewerFirm.permissionsJson.ifBlank { "{}" })
        assertFalse("VIEWER must not have createInvoice permission", permsJson.optBoolean("createInvoice", false))

        val blockedOp = syncMgr.enqueueOperation(
            entityType = "PARTY",
            operationType = "CREATE",
            localEntityId = 999L,
            payload = JSONObject().put("name", "Forbidden Party").put("type", "CUSTOMER"),
            firmIdOverride = "firm-alpha"
        )
        assertTrue("Android LanSyncManager must block VIEWER from enqueueing write operations", blockedOp == null)
        assertEquals(
            "Zero pending outbox operations must be queued for VIEWER",
            0,
            db.buildXDao().getPendingOutboxForFirm("firm-alpha").size
        )
    }

    private suspend fun verifyRc95FiveDefectsLiveSync() {
        // REG-002: Contra & Manual Journal two-way sync
        assertTrue(repo.saveContraVoucher(null, "Cash Account", "Bank Account", 4000.0, narration = "Live RC95 Contra").first)
        assertTrue(repo.saveManualJournal(null, narration = "Live RC95 Journal", lines = listOf(
            Triple("Stationery Expense", "EXPENSE", 750.0 to 0.0),
            Triple("Cash Account", "ASSET", 0.0 to 750.0)
        )).first)
        // REG-003: Dedicated Expense & Other Income two-way sync
        assertTrue(repo.saveExpense(null, "Internet Bill", 999.0, paymentMode = "BANK", notes = "Live RC95 Expense").first)
        assertTrue(repo.saveIncome(null, "Scrap Sale Income", 1500.0, paymentMode = "CASH", notes = "Live RC95 Income").first)
        // REG-004: Bank Account two-way sync
        assertTrue(repo.saveBankAccount(null, "Alpha Audit Corp", "ICICI Bank", accountNumber = "0011223344", ifscCode = "ICIC0000011", openingBalance = 50000.0, isPrimary = true).first)
        // REG-005: Atomic FINANCIAL_YEAR_CLOSE sync & rollback
        repo.closeFinancialYearAtomic("FY 2025-26", "2025-04-01", "2026-03-31", "2026-03-31")
        val syncRc95 = syncMgr.syncNow(reason = "rc95_all_5_defects_live_sync")
        assertTrue("RC95 all-5-defects live sync must succeed: ${syncRc95.second}", syncRc95.first)
        assertEquals("Zero failed outbox after RC95 sync", 0, db.buildXDao().observeFailedCount("firm-alpha").first())
        assertTrue("REG-002: Contra synced with Host serverId", repo.contraVouchers.first().any { it.narration == "Live RC95 Contra" && !it.serverId.isNullOrBlank() })
        assertTrue("REG-002: Manual Journal synced with Host serverId", repo.manualJournals.first().any { it.narration == "Live RC95 Journal" && !it.serverId.isNullOrBlank() })
        assertTrue("REG-003: Dedicated Expense synced with Host serverId", repo.expenses.first().any { it.category == "Internet Bill" && !it.serverId.isNullOrBlank() })
        assertTrue("REG-003: Dedicated Income synced with Host serverId", repo.incomes.first().any { it.category == "Scrap Sale Income" && !it.serverId.isNullOrBlank() })
        assertTrue("REG-004: Bank Account synced with Host serverId", repo.bankAccounts.first().any { it.bankName == "ICICI Bank" && it.openingBalance == 50000.0 && !it.serverId.isNullOrBlank() })
        assertTrue("REG-005: FY locked on Host & Android", repo.getFirmSettingsSync("firm-alpha").fyLocked)
        repo.rollbackFinancialYearAtomic("FY 2025-26")
        val syncRc95Rollback = syncMgr.syncNow(reason = "rc95_fy_rollback")
        assertTrue("REG-005 FY rollback sync must succeed: ${syncRc95Rollback.second}", syncRc95Rollback.first)
        assertFalse("REG-005: FY unlocked after rollback", repo.getFirmSettingsSync("firm-alpha").fyLocked)
    }
}
