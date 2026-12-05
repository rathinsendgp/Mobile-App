package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.PartyType
import com.example.data.SyncEntityStatus
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.WindowsInvoiceMathEngine
import com.example.sync.LanSyncManager
import com.example.sync.SecureTokenStore
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhaseCSyncAndRepoTest {

    private lateinit var db: BuildXDatabase
    private lateinit var repo: BuildXRepository

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BuildXRepository(db.buildXDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sendJson(ex: HttpExchange, code: Int, body: JSONObject) {
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", "application/json")
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    @Test
    fun freshStartHasZeroDemoData() = runBlocking {
        repo.ensureSeeded()
        assertEquals(0, db.buildXDao().countParties())
        assertEquals(0, db.buildXDao().countVouchers())
        assertEquals(0, db.buildXDao().countStockItems())
    }

    @Test
    fun itemizedSalePostsLineItemsStockMovementBalancedJournalAndEnforcesNegativeStockGuard() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(
            FirmSettingsEntity(
                firmKey = "local_0",
                enableGstBilling = true,
                stopSaleOnNegativeStock = true,
                roundOffEnabled = true
            )
        )

        val partyId = repo.addParty(
            name = "Apex Builders",
            area = "Kolkata",
            partyGroup = "Customers",
            phone = "9830011223",
            balance = 500.0,
            type = PartyType.RECEIVABLE,
            note = "Opening",
            gstin = "19AABCA1234D1Z5"
        )
        val itemId = repo.addStockItem(
            name = "Portland Cement 50kg",
            hsnCode = "2523",
            unit = "BAG",
            quantity = 10,
            stockQuantity = 10.5,
            salePrice = 400.0,
            purchasePrice = 320.0,
            gstRate = 18
        )

        val party = dao.getPartyById(partyId)!!
        val item = dao.getStockItemById(itemId)!!

        // Attempt to sell 12 bags when only 10.5 available -> MUST throw IllegalStateException
        var blocked = false
        try {
            repo.saveSaleInvoice(
                existingVoucher = null,
                party = party,
                invoiceNumber = "",
                dateLabel = "15 Nov, 26",
                timeLabel = "10:00 AM",
                totalAmount = 0.0,
                receivedAmount = 0.0,
                gstPercent = 18,
                paymentType = "CREDIT",
                notes = "Over-sell test",
                lineItems = listOf(
                    WindowsInvoiceMathEngine.LineInput(
                        itemId = item.id,
                        itemName = item.name,
                        hsnCode = item.hsnCode,
                        unit = item.unit,
                        qty = 12.0,
                        rate = 400.0,
                        gstRate = 18.0
                    )
                )
            )
        } catch (e: IllegalStateException) {
            blocked = e.message?.contains("Insufficient stock") == true
        }
        assertTrue("Negative stock guard must block oversell", blocked)

        // Valid sale of 2.5 bags @ 400 + 18% GST = 1000 taxable + 90 CGST + 90 SGST = 1180.00
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = party,
            invoiceNumber = "",
            dateLabel = "15 Nov, 26",
            timeLabel = "10:05 AM",
            totalAmount = 0.0,
            receivedAmount = 180.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "Valid sale",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = item.hsnCode,
                    unit = item.unit,
                    qty = 2.5,
                    rate = 400.0,
                    gstRate = 18.0
                )
            )
        )

        val vouchers = repo.vouchers.first()
        assertEquals(1, vouchers.size)
        val inv = vouchers.first()
        assertEquals("INV-0001", inv.voucherNumber)
        assertEquals("2026-11-15", inv.isoDate)
        assertEquals(1000.0, inv.taxableValue, 0.001)
        assertEquals(90.0, inv.cgst, 0.001)
        assertEquals(90.0, inv.sgst, 0.001)
        assertEquals(1180.0, inv.amount, 0.001)
        assertEquals(1000.0, inv.remainingBalance, 0.001)

        val lines = dao.getLineItemsForVoucher(inv.id)
        assertEquals(1, lines.size)
        assertEquals(2.5, lines.first().qty, 0.001)

        // Stock deducted accurately from 10.5 -> 8.0
        val updatedItem = dao.getStockItemById(itemId)!!
        assertEquals(8.0, updatedItem.stockQuantity, 0.001)
        val movements = dao.getStockMovementsForCompany(0)
        assertEquals(2, movements.size) // OPENING + SALE

        // Party balance updated: 500 opening + 1000 unpaid = 1500, openingBalance still 500!
        val updatedParty = dao.getPartyById(partyId)!!
        assertEquals(1500.0, updatedParty.balance, 0.001)
        assertEquals(500.0, updatedParty.openingBalance, 0.001)

        // Balanced Double-Entry Journal posted (Dr === Cr)
        val jvs = repo.journalVouchers.first()
        assertEquals(1, jvs.size)
        assertEquals(jvs.first().totalDebit, jvs.first().totalCredit, 0.001)
        assertEquals(1180.0, jvs.first().totalDebit, 0.001)
    }

    @Test
    fun expenseRoutesToPaymentOutAndPostsOperatingExpenseJournal() = runBlocking {
        repo.recordExpense(
            category = "Office Rent",
            amount = 7500.0,
            dateLabel = "16 Nov, 26",
            paymentMode = "UPI",
            notes = "November Rent"
        )
        val expenses = repo.expenses.first()
        assertEquals(1, expenses.size)
        assertEquals("Office Rent", expenses.first().category)
        assertEquals(7500.0, expenses.first().amount, 0.001)

        val jLines = repo.journalLines.first()
        val expLine = jLines.firstOrNull { it.accountName.startsWith("Operating Expenses") }
        val bankLine = jLines.firstOrNull { it.accountName == "Bank Account" }
        assertNotNull(expLine)
        assertNotNull(bankLine)
        assertEquals(7500.0, expLine!!.debit, 0.001)
        assertEquals(7500.0, bankLine!!.credit, 0.001)
    }

    @Test
    fun waveOrderedOfflineSyncResolvesLocalPartyAndItemIdsAndSendsSafeSeriesHint() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val pushedBatches = mutableListOf<List<JSONObject>>()
        val hostOnline = java.util.concurrent.atomic.AtomicBoolean(false)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()

        server.createContext("/api/v1/health") { ex ->
            if (!hostOnline.get()) {
                sendJson(ex, 503, JSONObject().put("success", false).put("error", JSONObject().put("message", "Host offline")))
                return@createContext
            }
            sendJson(ex, 200, JSONObject().put("success", true).put("data", JSONObject().put("status", "ONLINE")))
        }

        server.createContext("/api/v1/sync/push") { ex ->
            if (!hostOnline.get()) {
                sendJson(ex, 503, JSONObject().put("success", false).put("error", JSONObject().put("message", "Host offline")))
                return@createContext
            }
            val raw = ex.requestBody.bufferedReader().readText()
            val ops = JSONObject(raw).optJSONArray("operations") ?: JSONArray()
            val batch = mutableListOf<JSONObject>()
            val results = JSONArray()
            for (i in 0 until ops.length()) {
                val op = ops.getJSONObject(i)
                batch.add(op)
                val entityType = op.getString("entityType")
                val res = JSONObject()
                    .put("operationId", op.getString("operationId"))
                    .put("entityType", entityType)
                    .put("status", "SYNCED")
                    .put("serverSequence", (pushedBatches.size * 10 + i + 1).toLong())
                when (entityType) {
                    "PARTY" -> res.put("entityId", "srv-party-1")
                    "ITEM" -> res.put("entityId", "srv-item-1")
                    "SALES_INVOICE" -> {
                        res.put("entityId", "srv-inv-1")
                        res.put("officialDocNo", "INV-0001")
                    }
                }
                results.put(res)
            }
            pushedBatches.add(batch)
            sendJson(
                ex,
                200,
                JSONObject()
                    .put("success", true)
                    .put("data", JSONObject().put("results", results).put("latestCursor", 20L))
            )
        }

        server.createContext("/api/v1/sync/bootstrap") { ex ->
            sendJson(
                ex,
                200,
                JSONObject()
                    .put("success", true)
                    .put(
                        "data",
                        JSONObject()
                            .put("cursor", 20L)
                            .put("firm", JSONObject().put("id", "firm-1").put("name", "Fresh Firm"))
                            .put("parties", JSONArray().put(
                                JSONObject().put("id", "srv-party-1").put("name", "OFFLINE BUYER").put("current_balance", 590.0)
                            ))
                            .put("items", JSONArray().put(
                                JSONObject().put("id", "srv-item-1").put("name", "Offline Item").put("sale_price", 500.0).put("current_stock", 9.0)
                            ))
                            .put("salesInvoices", JSONArray().put(
                                JSONObject()
                                    .put("id", "srv-inv-1")
                                    .put("invoice_no", "INV-0001")
                                    .put("party_id", "srv-party-1")
                                    .put("party_name", "OFFLINE BUYER")
                                    .put("date", "2026-11-18")
                                    .put("grand_total", 590.0)
                                    .put("balance_due", 590.0)
                                    .put("taxable_value", 500.0)
                                    .put("cgst", 45.0)
                                    .put("sgst", 45.0)
                            ))
                            .put("purchaseBills", JSONArray())
                            .put("payments", JSONArray())
                            .put("creditNotes", JSONArray())
                            .put("debitNotes", JSONArray())
                    )
            )
        }

        server.createContext("/api/v1/sync/pull") { ex ->
            sendJson(
                ex,
                200,
                JSONObject()
                    .put("success", true)
                    .put("data", JSONArray())
                    .put("meta", JSONObject().put("nextCursor", 20L).put("hasMore", false))
            )
        }

        server.start()
        val hostUrl = "http://127.0.0.1:${server.address.port}"
        val tokenStore = SecureTokenStore(ctx)
        tokenStore.saveSession(
            hostUrl = hostUrl,
            certFingerprint = "",
            accessToken = "tok-access",
            refreshToken = "tok-refresh",
            firmId = "firm-1",
            firmName = "Fresh Firm",
            userName = "Admin",
            userIdentifier = "9830000000"
        )
        db.buildXDao().upsertFirms(listOf(FirmCacheEntity(firmId = "firm-1", localCompanyId = 0, name = "Fresh Firm", role = "ADMIN")))

        val syncMgr = LanSyncManager(ctx, db, tokenStore)
        repo.attachSyncManager(syncMgr)

        try {
            // Create Party, Item, and Sale while offline (serverId == null on both!)
            val partyId = repo.addParty("Offline Buyer", "Durgapur", "Customers", "9000011111", 0.0, PartyType.SETTLED, "")
            val itemId = repo.addStockItem("Offline Item", "8471", "PCS", 10, 500.0, 18)
            val party = db.buildXDao().getPartyById(partyId)!!
            val item = db.buildXDao().getStockItemById(itemId)!!

            repo.saveSaleInvoice(
                existingVoucher = null,
                party = party,
                invoiceNumber = "",
                dateLabel = "18 Nov, 26",
                timeLabel = "11:00 AM",
                totalAmount = 0.0,
                receivedAmount = 0.0,
                gstPercent = 18,
                paymentType = "CREDIT",
                notes = "Offline wave test",
                lineItems = listOf(
                    WindowsInvoiceMathEngine.LineInput(
                        itemId = item.id,
                        itemName = item.name,
                        hsnCode = item.hsnCode,
                        unit = item.unit,
                        qty = 1.0,
                        rate = 500.0,
                        gstRate = 18.0
                    )
                )
            )

            // Wait briefly for offline background enqueue probes to settle, then reconnect Host and sync!
            kotlinx.coroutines.delay(250L)
            hostOnline.set(true)
            val (ok, msg) = syncMgr.syncNow(reason = "phase_c_test")
            assertTrue("Sync must succeed: $msg", ok)
            // Wave 1 pushed PARTY + ITEM; Wave 2 pushed SALES_INVOICE with resolved IDs!
            assertEquals(2, pushedBatches.size)
            val wave2Sale = pushedBatches[1].first()
            val salePayload = wave2Sale.getJSONObject("payload")
            assertEquals("srv-party-1", salePayload.getString("partyId"))
            assertEquals("INV-0001", salePayload.getString("invoiceNo")) // Safe base hint, NOT OFF-...!
            val pushedItem = salePayload.getJSONArray("items").getJSONObject(0)
            assertEquals("srv-item-1", pushedItem.getString("itemId"))

            // Verify synced Purchase delete and synced Sale cancel both enqueue & sync cleanly for RC92 Host
            val syncedPurId = db.buildXDao().insertVoucher(
                VoucherEntity(
                    companyId = 0,
                    partyId = partyId,
                    partyName = "OFFLINE BUYER",
                    voucherType = VoucherType.PURCHASE,
                    voucherNumber = "PB-0001",
                    amount = 100.0,
                    remainingBalance = 100.0,
                    gstPercent = 18,
                    dateLabel = "18 Nov, 26",
                    timeLabel = "12:00 PM",
                    status = "UNPAID",
                    note = "",
                    serverId = "srv-pur-1",
                    firmId = "firm-1",
                    syncStatus = SyncEntityStatus.SYNCED
                )
            )
            hostOnline.set(false)
            val syncedPur = db.buildXDao().getVoucherById(syncedPurId)!!
            val purDeleteMsg = repo.deleteVoucher(syncedPur, party)
            assertNull("Deleting synced purchase must enqueue DELETE for RC92 Host", purDeleteMsg)

            val syncedInv = db.buildXDao().getVoucherByServerId("firm-1", "srv-inv-1")!!
            val saleDeleteMsg = repo.deleteVoucher(syncedInv, party)
            assertNull("Cancelling synced sale invoice must be allowed", saleDeleteMsg)
            kotlinx.coroutines.delay(100L)
            val pendingDeletes = db.buildXDao().getPendingOutboxForFirm("firm-1")
            assertTrue(pendingDeletes.any { it.entityType == "PURCHASE_BILL" && it.operationType == "DELETE" })
            assertTrue(pendingDeletes.any { it.entityType == "SALES_INVOICE" && it.operationType == "CANCEL" })
        } finally {
            syncMgr.stop()
            server.stop(0)
        }
    }
}
