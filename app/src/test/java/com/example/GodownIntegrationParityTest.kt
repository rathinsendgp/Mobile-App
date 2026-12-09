package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.GodownEntity
import com.example.data.GodownReportFilterState
import com.example.data.GodownRepository
import com.example.data.GodownUserEntity
import com.example.data.OpeningStockImportRow
import com.example.data.PartyType
import com.example.data.ProductGodownStockEntity
import com.example.data.StockTransferVoucherHelpers
import com.example.data.TransferVoucherDraftLine
import com.example.data.ReconciliationLineInput
import com.example.data.SalesDocMode
import com.example.data.SettingEntryEntity
import com.example.data.StockTransferItemEntity
import com.example.data.TransferReceiveLineRequest
import com.example.domain.AndroidRbacGuard
import com.example.domain.SettingsRegistry
import com.example.domain.WindowsInvoiceMathEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Android Room + GodownRepository + BuildXRepository 1:1 Parity Test Suite
 * covering all 21 Multi-Godown Management & Stock Transfer scenarios identically
 * to Windows EXE's `test-multi-godown-and-stock-transfer.ts`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GodownIntegrationParityTest {

    private lateinit var db: BuildXDatabase
    private lateinit var repo: BuildXRepository
    private lateinit var ge: GodownRepository

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BuildXRepository(dao = db.buildXDao(), database = db)
        ge = repo.godown!!
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun setFirmSetting(firmId: String, key: String, jsonVal: String, userMgmt: Boolean? = null, stopNeg: Boolean? = null) {
        val prev = db.buildXDao().getFirmSettings(firmId) ?: FirmSettingsEntity(firmKey = firmId)
        val extra = try {
            if (prev.extraSettingsJson.isNotBlank()) JSONObject(prev.extraSettingsJson) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        val parsedVal: Any = when {
            jsonVal == "true" -> true
            jsonVal == "false" -> false
            else -> jsonVal.trim('"')
        }
        when (key) {
            "SET_GEN_GODOWN_ENABLED" -> extra.put("godownManagementEnabled", parsedVal)
            "SET_GEN_GODOWN_TRANSFER" -> extra.put("godownTransferEnabled", parsedVal)
        }
        repo.saveFirmSettings(
            prev.copy(
                userManagementEnabled = userMgmt ?: prev.userManagementEnabled,
                stopSaleOnNegativeStock = stopNeg ?: prev.stopSaleOnNegativeStock,
                extraSettingsJson = extra.toString()
            )
        )
        db.buildXDao().upsertSettingEntry(
            SettingEntryEntity(
                settingId = key,
                settingKey = key,
                category = "GENERAL",
                scope = "FIRM",
                scopeKey = firmId,
                firmId = firmId,
                valueJson = jsonVal,
                dataType = if (jsonVal == "true" || jsonVal == "false") "BOOLEAN" else "STRING"
            )
        )
    }

    @Test
    fun all21MultiGodownAndStockTransferParityScenariosPassOnAndroidRoom() = runBlocking {
        val firmId = "local_0"
        val dao = db.buildXDao()

        val customerId = repo.addParty(
            name = "Apex Hardware Customer",
            area = "Mumbai",
            partyGroup = "Customers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.RECEIVABLE,
            note = "",
            gstin = "27AABCA1234A1Z5"
        )
        val supplierId = repo.addParty(
            name = "Mega Cement Supplier",
            area = "Pune",
            partyGroup = "Suppliers",
            phone = "9830044556",
            balance = 0.0,
            type = PartyType.PAYABLE,
            note = "",
            gstin = "27AABCS5678B1Z2"
        )
        val cementId = repo.addStockItem(
            name = "OPC 53 Cement 50kg",
            hsnCode = "2523",
            unit = "BAG",
            quantity = 50,
            stockQuantity = 50.0,
            salePrice = 400.0,
            purchasePrice = 300.0,
            gstRate = 28,
            itemCode = "CEM-53",
            barcode = "890100001",
            minStockAlert = 10.0
        )
        val steelId = repo.addStockItem(
            name = "TMT Steel Bar 12mm",
            hsnCode = "7214",
            unit = "PCS",
            quantity = 0,
            stockQuantity = 0.0,
            salePrice = 650.0,
            purchasePrice = 500.0,
            gstRate = 18,
            itemCode = "STL-12",
            barcode = "890100002",
            minStockAlert = 15.0
        )
        val customer = dao.getPartyById(customerId)!!
        val supplier = dao.getPartyById(supplierId)!!

        // 1. Default OFF & single stock mode
        assertFalse(ge.isGodownManagementEnabled(firmId))
        assertEquals(50.0, dao.getStockItemById(cementId)!!.stockQuantity, 0.001)

        // 2. Toggle ON auto-creates Main Godown & migrates 100% existing stock
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        assertTrue(ge.isGodownManagementEnabled(firmId))
        val mainGodown = ge.ensureFirmStockSeeded(firmId, 0)
        assertTrue(mainGodown.isDefault)
        val mainBal0 = db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId")
            .firstOrNull { it.godownId == mainGodown.id }
        assertNotNull(mainBal0)
        assertEquals(50.0, mainBal0!!.onHandQty, 0.001)

        // 3. Stock Transfer dependency + RBAC permissions present
        val ownerFirmCache = FirmCacheEntity(firmId = firmId, localCompanyId = 0, name = "Apex", role = "ADMIN")
        assertTrue(AndroidRbacGuard.hasPermission(ownerFirmCache, true, "godowns.manage"))
        assertTrue(AndroidRbacGuard.hasPermission(ownerFirmCache, true, "godowns.transfer"))
        assertNotNull(SettingsRegistry.getSpec("SET_GEN_GODOWN_ENABLED"))
        assertNotNull(SettingsRegistry.getSpec("SET_GEN_GODOWN_TRANSFER"))

        // 4. Godown CRUD + Safe Delete protection
        val retailG = ge.saveGodown(
            firmId, 0,
            GodownEntity(id = "gd-retail", firmId = firmId, code = "RET01", name = "South Retail Floor", type = "RETAIL_FLOOR", address = "Market Road", isDefaultSales = true)
        )
        val hubG = ge.saveGodown(
            firmId, 0,
            GodownEntity(id = "gd-hub", firmId = firmId, code = "HUB01", name = "Central Hub", type = "SECONDARY_HUB")
        )
        val tempG = ge.saveGodown(
            firmId, 0,
            GodownEntity(id = "gd-temp", firmId = firmId, code = "TMP01", name = "Disposable Godown", type = "BRANCH")
        )
        assertEquals(4, db.godownDao().getGodownsForFirm(firmId).size)
        var blockedDel = false
        try {
            ge.deleteGodown(firmId, mainGodown.id)
        } catch (_: IllegalStateException) {
            blockedDel = true
        }
        assertTrue("Default godown delete must be blocked", blockedDel)
        ge.toggleGodownActive(firmId, tempG.id, false)
        ge.deleteGodown(firmId, tempG.id)
        assertEquals(3, db.godownDao().getGodownsForFirm(firmId).size)

        // 5. Per-Godown User Access Permissions
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true", userMgmt = true)
        ge.saveGodownUserAccess(
            firmId,
            GodownUserEntity(id = "gu-1", firmId = firmId, godownId = mainGodown.id, userId = "staff-1", canView = true, canPurchase = true, canSale = true, canTransferOut = true, canTransferIn = true)
        )
        ge.saveGodownUserAccess(
            firmId,
            GodownUserEntity(id = "gu-2", firmId = firmId, godownId = retailG.id, userId = "staff-1", canView = true, canPurchase = false, canSale = false, canTransferOut = false, canTransferIn = false)
        )
        val permitted = ge.getPermittedGodowns(firmId, "staff-1", "STAFF", "sale")
        assertTrue(permitted.any { it.id == mainGodown.id })
        assertFalse(permitted.any { it.id == retailG.id })

        // 6 & 7. Purchase Bill & Partial Receiving (ordered=100, received=60 -> only +60 posted)
        repo.saveSalesDoc(
            mode = SalesDocMode.PURCHASE,
            existingVoucher = null,
            party = supplier,
            docNumber = "PB-001",
            dateLabel = "07 Dec, 26",
            timeLabel = "10:00 AM",
            totalAmount = 37200.0,
            receivedAmount = 0.0,
            gstPercent = 28,
            paymentType = "CREDIT",
            notes = "",
            godownId = hubG.id,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = cementId,
                    itemName = "OPC 53 Cement 50kg",
                    qty = 60.0,
                    orderedQty = 100.0,
                    receivedQty = 60.0,
                    rate = 300.0,
                    gstRate = 28.0,
                    godownId = hubG.id,
                    godownName = hubG.name
                ),
                WindowsInvoiceMathEngine.LineInput(
                    itemId = steelId,
                    itemName = "TMT Steel Bar 12mm",
                    qty = 40.0,
                    rate = 300.0,
                    gstRate = 18.0,
                    godownId = retailG.id,
                    godownName = retailG.name
                )
            )
        )
        assertEquals(60.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == hubG.id }.onHandQty, 0.001)
        assertEquals(40.0, db.godownDao().getGodownStockForItem(firmId, steelId, "local_item_$steelId").first { it.godownId == retailG.id }.onHandQty, 0.001)
        assertEquals(110.0, dao.getStockItemById(cementId)!!.stockQuantity, 0.001)

        // 8. Purchase Return (Debit Note) from Hub Godown (-10)
        repo.saveSalesDoc(
            mode = SalesDocMode.DEBIT_NOTE,
            existingVoucher = null,
            party = supplier,
            docNumber = "DN-001",
            dateLabel = "07 Dec, 26",
            timeLabel = "10:15 AM",
            totalAmount = 3840.0,
            receivedAmount = 0.0,
            gstPercent = 28,
            paymentType = "Debit A/c Adjust",
            notes = "",
            godownId = hubG.id,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = cementId,
                    itemName = "OPC 53 Cement 50kg",
                    qty = 10.0,
                    rate = 300.0,
                    gstRate = 28.0,
                    godownId = hubG.id,
                    godownName = hubG.name
                )
            )
        )
        assertEquals(50.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == hubG.id }.onHandQty, 0.001)

        // Seed 4 units in Retail so Smart Allocation splits across Retail (4) + Main (6)
        ge.recordGodownAdjustment(firmId, 0, dao.getStockItemById(cementId)!!, retailG.id, "INCREASE", 4.0, 300.0, "Seed Retail")

        // 9 & 10. Sale Invoice + Multi-Godown Line Allocation + Smart/Auto Suggest
        val suggestion = ge.suggestGodownAllocations(firmId, 0, dao.getStockItemById(cementId)!!, 10.0, "SMART")
        assertEquals(0.0, suggestion.shortfall, 0.001)
        assertTrue(suggestion.allocations.size >= 2)
        val allocArr = JSONArray().apply {
            put(JSONObject().apply { put("godownId", retailG.id); put("godownName", retailG.name); put("qty", 4.0) })
            put(JSONObject().apply { put("godownId", mainGodown.id); put("godownName", mainGodown.name); put("qty", 6.0) })
        }
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = customer,
            docNumber = "INV-001",
            dateLabel = "07 Dec, 26",
            timeLabel = "10:30 AM",
            totalAmount = 5120.0,
            receivedAmount = 0.0,
            gstPercent = 28,
            paymentType = "CREDIT",
            notes = "",
            godownId = retailG.id,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = cementId,
                    itemName = "OPC 53 Cement 50kg",
                    qty = 10.0,
                    rate = 400.0,
                    gstRate = 28.0,
                    godownId = retailG.id,
                    allocationsJson = allocArr.toString()
                )
            )
        )
        assertEquals(0.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == retailG.id }.onHandQty, 0.001)
        assertEquals(44.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)

        // 11. Sale Return (Credit Note) back to Main Godown (+2)
        repo.saveSalesDoc(
            mode = SalesDocMode.CREDIT_NOTE,
            existingVoucher = null,
            party = customer,
            docNumber = "CN-001",
            dateLabel = "07 Dec, 26",
            timeLabel = "10:45 AM",
            totalAmount = 1024.0,
            receivedAmount = 0.0,
            gstPercent = 28,
            paymentType = "Credit A/c Adjust",
            notes = "",
            godownId = mainGodown.id,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = cementId,
                    itemName = "OPC 53 Cement 50kg",
                    qty = 2.0,
                    rate = 400.0,
                    gstRate = 28.0,
                    godownId = mainGodown.id
                )
            )
        )
        assertEquals(46.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)

        // 12. Stop Sale on Negative Stock (Block vs Allow)
        setFirmSetting(firmId, "SET_GEN_STOP_NEG_STOCK", "true", stopNeg = true)
        var negBlocked = false
        try {
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE,
                existingVoucher = null,
                party = customer,
                docNumber = "INV-NEG-1",
                dateLabel = "07 Dec, 26",
                timeLabel = "11:00 AM",
                totalAmount = 2000.0,
                receivedAmount = 0.0,
                gstPercent = 0,
                paymentType = "CREDIT",
                notes = "",
                godownId = retailG.id,
                lineItems = listOf(
                    WindowsInvoiceMathEngine.LineInput(itemId = cementId, itemName = "OPC 53 Cement 50kg", qty = 5.0, rate = 400.0, godownId = retailG.id)
                )
            )
        } catch (_: IllegalStateException) {
            negBlocked = true
        }
        assertTrue("Stop negative stock must block oversell in empty retail godown", negBlocked)

        setFirmSetting(firmId, "SET_GEN_STOP_NEG_STOCK", "false", stopNeg = false)
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = customer,
            docNumber = "INV-NEG-2",
            dateLabel = "07 Dec, 26",
            timeLabel = "11:05 AM",
            totalAmount = 1200.0,
            receivedAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "",
            godownId = retailG.id,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = cementId, itemName = "OPC 53 Cement 50kg", qty = 3.0, rate = 400.0, godownId = retailG.id)
            )
        )
        assertEquals(-3.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == retailG.id }.onHandQty, 0.001)
        setFirmSetting(firmId, "SET_GEN_STOP_NEG_STOCK", "true", stopNeg = true)

        // 13. Reservations (Available = On-Hand - Reserved)
        val reservation = ge.createReservation(firmId, 0, dao.getStockItemById(cementId)!!, mainGodown.id, 16.0, referenceNumber = "SO-900")
        val mainResBal = db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }
        assertEquals(46.0, mainResBal.onHandQty, 0.001)
        assertEquals(16.0, mainResBal.reservedQty, 0.001)
        assertEquals(30.0, mainResBal.availableQty, 0.001)
        var resBlocked = false
        try {
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE,
                existingVoucher = null,
                party = customer,
                docNumber = "INV-RES",
                dateLabel = "07 Dec, 26",
                timeLabel = "11:10 AM",
                totalAmount = 14000.0,
                receivedAmount = 0.0,
                gstPercent = 0,
                paymentType = "CREDIT",
                notes = "",
                godownId = mainGodown.id,
                lineItems = listOf(
                    WindowsInvoiceMathEngine.LineInput(itemId = cementId, itemName = "OPC 53 Cement 50kg", qty = 35.0, rate = 400.0, godownId = mainGodown.id)
                )
            )
        } catch (_: IllegalStateException) {
            resBlocked = true
        }
        assertTrue("Sale exceeding Available (46 - 16 = 30) must be blocked", resBlocked)
        ge.updateReservationStatus(firmId, reservation.id, "RELEASE")
        assertEquals(46.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.availableQty, 0.001)

        // 14. Complete 9-State Stock Transfer Workflow + Partial Receipt + Damaged In-Transit
        val cementLatest = dao.getStockItemById(cementId)!!
        val trf1 = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = hubG.id,
            toGodownId = retailG.id,
            lines = listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = cementId, serverItemId = "local_item_$cementId", itemName = cementLatest.name, transferQty = 20.0, unitCost = 300.0)),
            transferDate = "2026-12-07",
            remarks = "Restock Retail",
            createdBy = "Admin",
            submitForApproval = false
        )
        assertEquals("DRAFT", trf1.status)
        val trfSubmitted = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = hubG.id,
            toGodownId = retailG.id,
            lines = listOf(StockTransferItemEntity(id = "", transferId = trf1.id, firmId = firmId, itemId = cementId, serverItemId = "local_item_$cementId", itemName = cementLatest.name, transferQty = 20.0, unitCost = 300.0)),
            transferDate = "2026-12-07",
            remarks = "Restock Retail",
            createdBy = "Admin",
            submitForApproval = true,
            transferId = trf1.id
        )
        assertEquals("PENDING_APPROVAL", trfSubmitted.status)
        assertEquals("APPROVED", ge.approveTransfer(firmId, trf1.id, "Manager").status)
        assertEquals("DISPATCHED", ge.dispatchTransfer(firmId, trf1.id, "Dispatcher", false).status)
        assertEquals("IN_TRANSIT", ge.markTransferInTransit(firmId, trf1.id, "Driver").status)
        assertEquals(30.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == hubG.id }.onHandQty, 0.001)
        assertEquals(20.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == retailG.id }.inTransitQty, 0.001)

        val partRec = ge.receiveTransfer(firmId, trf1.id, listOf(TransferReceiveLineRequest("local_item_$cementId", cementId, 12.0, 2.0)), "Clerk")
        assertEquals("PARTIALLY_RECEIVED", partRec.status)
        val retPart = db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == retailG.id }
        assertEquals(9.0, retPart.onHandQty, 0.001)
        assertEquals(6.0, retPart.inTransitQty, 0.001)
        assertEquals(2.0, retPart.damagedQty, 0.001)

        val fullRec = ge.receiveTransfer(firmId, trf1.id, listOf(TransferReceiveLineRequest("local_item_$cementId", cementId, 6.0, 0.0)), "Clerk")
        assertEquals("RECEIVED", fullRec.status)
        assertEquals("COMPLETED", ge.completeTransfer(firmId, trf1.id, "Manager").status)
        assertEquals(15.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == retailG.id }.onHandQty, 0.001)

        // 15. Rejected & Dispatched Cancelled Transfer reversal
        val trfRej = ge.saveTransferDraft(
            firmId, 0, mainGodown.id, hubG.id,
            listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = cementId, serverItemId = "local_item_$cementId", itemName = cementLatest.name, transferQty = 5.0, unitCost = 300.0)),
            "2026-12-07", "Reject test", "Admin", true
        )
        assertEquals("REJECTED", ge.rejectTransfer(firmId, trfRej.id, "Not required", "Approver").status)

        val trfCan = ge.saveTransferDraft(
            firmId, 0, mainGodown.id, hubG.id,
            listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = cementId, serverItemId = "local_item_$cementId", itemName = cementLatest.name, transferQty = 6.0, unitCost = 300.0)),
            "2026-12-07", "Cancel test", "Admin", true
        )
        ge.approveTransfer(firmId, trfCan.id, "Manager")
        ge.dispatchTransfer(firmId, trfCan.id, "Dispatcher", true)
        assertEquals(40.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)
        assertEquals("CANCELLED", ge.cancelTransfer(firmId, trfCan.id, "Admin", "Aborted").status)
        assertEquals(46.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)
        assertEquals(0.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == hubG.id }.inTransitQty, 0.001)

        // 16. Damaged Stock & Recovery lifecycle
        ge.recordGodownAdjustment(firmId, 0, dao.getStockItemById(cementId)!!, mainGodown.id, "DAMAGED", 4.0, 300.0, "Rain")
        ge.recordGodownAdjustment(firmId, 0, dao.getStockItemById(cementId)!!, mainGodown.id, "DAMAGE_RECOVER", 1.0, 300.0, "Recovered")
        ge.recordGodownAdjustment(firmId, 0, dao.getStockItemById(cementId)!!, mainGodown.id, "DAMAGE_WRITE_OFF", 2.0, 300.0, "Scrapped")
        val mainAfterDmg = db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }
        assertEquals(43.0, mainAfterDmg.onHandQty, 0.001)
        assertEquals(1.0, mainAfterDmg.damagedQty, 0.001)

        // 17. Opening Import & Physical Reconciliation
        ge.recordGodownAdjustment(firmId, 0, dao.getStockItemById(steelId)!!, hubG.id, "OPENING_IMPORT", 25.0, 500.0, "Opening Import")
        val rec = ge.postPhysicalReconciliation(
            firmId = firmId,
            companyId = 0,
            godownId = hubG.id,
            lines = listOf(ReconciliationLineInput(itemId = steelId, serverItemId = "local_item_$steelId", physicalQty = 23.0, unitCost = 500.0)),
            remarks = "Night audit",
            createdBy = "Auditor"
        )
        assertEquals(-2.0, rec.totalVarianceQty, 0.001)
        assertEquals(23.0, db.godownDao().getGodownStockForItem(firmId, steelId, "local_item_$steelId").first { it.godownId == hubG.id }.onHandQty, 0.001)

        // 18. Smart Stock Locator
        val locator = ge.searchSmartStockLocator(firmId, 0, "Cement")
        assertEquals(1, locator.size)
        assertTrue(locator[0].godownBreakdown.size >= 3)
        assertEquals(88.0, locator[0].totalOnHand, 0.001) // 43 + 30 + 15 == 88 (matches Windows exact figure!)

        // 19. Remaining 5 Godown Reports & Removal of 11 Unwanted Reports
        val reportIds = listOf(
            "godown_stock_summary",
            "godown_stock_details",
            "godown_transfer_register",
            "godown_sales_report",
            "godown_purchase_report"
        )
        for (rId in reportIds) {
            val out = ge.generateGodownReport(firmId, 0, rId, GodownReportFilterState())
            assertEquals(rId, out.reportId)
            assertTrue("Report $rId must expose columns", out.columns.size >= 2)
        }
        val removedReportIds = listOf(
            "godown_low_stock",
            "godown_product_location",
            "godown_consolidated_stock",
            "godown_stock_movement",
            "godown_stock_valuation",
            "godown_zero_stock",
            "godown_negative_stock",
            "godown_physical_reconciliation",
            "godown_reserved_stock",
            "godown_in_transit_stock",
            "godown_damaged_stock"
        )
        for (rId in removedReportIds) {
            val out = ge.generateGodownReport(firmId, 0, rId, GodownReportFilterState())
            assertTrue("Removed report $rId must return empty columns", out.columns.isEmpty())
            assertTrue("Removed report $rId must return empty rows", out.rows.isEmpty())
        }

        // 20. Non-Destructive Toggle OFF & Global Conservation
        val godownSum = db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").sumOf { it.onHandQty }
        assertEquals(88.0, godownSum, 0.001)
        assertEquals(88.0, dao.getStockItemById(cementId)!!.stockQuantity, 0.001)
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "false")
        assertFalse(ge.isGodownManagementEnabled(firmId))
        assertEquals(3, db.godownDao().getGodownsForFirm(firmId).size)

        // 21. Seeding Idempotency & Atomic Over-Receipt Guard
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        ge.ensureFirmStockSeeded(firmId, 0)
        ge.ensureFirmStockSeeded(firmId, 0)
        assertEquals(88.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").sumOf { it.onHandQty }, 0.001)

        val steelLatest = dao.getStockItemById(steelId)!!
        val trfOver = ge.saveTransferDraft(
            firmId, 0, hubG.id, mainGodown.id,
            listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = steelId, serverItemId = "local_item_$steelId", itemName = steelLatest.name, transferQty = 5.0, unitCost = 500.0)),
            "2026-12-07", "Over-receipt test", "Admin", true
        )
        ge.approveTransfer(firmId, trfOver.id, "Manager")
        ge.dispatchTransfer(firmId, trfOver.id, "Dispatcher", false)
        var overBlocked = false
        try {
            ge.receiveTransfer(firmId, trfOver.id, listOf(TransferReceiveLineRequest("local_item_$steelId", steelId, 8.0, 0.0)), "Clerk")
        } catch (_: IllegalStateException) {
            overBlocked = true
        }
        assertTrue("Over-receipt must be blocked atomically", overBlocked)
    }

    @Test
    fun scenario22And23_auditCorrectionsAndSimplifiedTransferParityPassOnAndroidRoom() = runBlocking {
        val firmId = "local_0"
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        val cementId = repo.addStockItem(
            name = "OPC 53 Cement 50kg",
            hsnCode = "2523",
            unit = "BAG",
            quantity = 50,
            stockQuantity = 50.0,
            salePrice = 400.0,
            purchasePrice = 300.0,
            gstRate = 28,
            itemCode = "CEM-53",
            barcode = "890100001",
            minStockAlert = 10.0
        )
        val mainGodown = ge.ensureFirmStockSeeded(firmId, 0)
        assertEquals(50.0, db.godownDao().getGodownStockForItem(firmId, cementId, "local_item_$cementId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)

        // 22. Parity Audit: Product Name Mapping, Category Smart Locator, Zero-Variance Reconciliation & Strict CSV Import
        val nwG = ge.saveGodown(
            firmId, 0,
            GodownEntity(id = "gd-nw002", firmId = firmId, code = "NW002", name = "New Godown", type = "BRANCH")
        )
        val aloeId = repo.addStockItem(
            name = "Aloe Face Serum 30ml",
            hsnCode = "3304",
            unit = "BTL",
            quantity = 0,
            stockQuantity = 0.0,
            salePrice = 240.0,
            purchasePrice = 120.0,
            gstRate = 18,
            itemCode = "SKU-AL-30",
            barcode = "890999888",
            category = "SKIN CARE",
            minStockAlert = 5.0
        )

        val csvRes1 = ge.importOpeningStockBatch(
            firmId = firmId,
            companyId = 0,
            rows = listOf(
                OpeningStockImportRow(itemCode = "SKU-AL-30", godownCode = nwG.code, openingQty = 15.0, rawQtyText = "15", rowNumber = 1, unitCost = 120.0),
                OpeningStockImportRow(itemCode = "SKU-AL-30", godownCode = nwG.code, openingQty = 99.0, rawQtyText = "99", rowNumber = 2, unitCost = 120.0),
                OpeningStockImportRow(itemCode = "SKU-AL-30", godownCode = "MAIN", openingQty = 10.0, rawQtyText = "10", rowNumber = 3, unitCost = 120.0),
                OpeningStockImportRow(itemCode = "MISSING-SKU", godownCode = nwG.code, openingQty = 5.0, rawQtyText = "5", rowNumber = 4, unitCost = 100.0),
                OpeningStockImportRow(itemCode = "SKU-AL-30", godownCode = mainGodown.code, openingQty = -4.0, rawQtyText = "-4", rowNumber = 5, unitCost = 120.0),
                OpeningStockImportRow(itemCode = "CEM-53", godownCode = mainGodown.code, openingQty = 20.0, rawQtyText = "20", rowNumber = 6, unitCost = 300.0)
            ),
            createdBy = "Admin"
        )
        assertEquals(1, csvRes1.importedCount)
        assertEquals(2, csvRes1.skippedCount)
        assertEquals(3, csvRes1.failedCount)
        assertEquals(3, csvRes1.errors.size)
        assertEquals(2, csvRes1.skippedDetails.size)

        val csvRes2 = ge.importOpeningStockBatch(
            firmId = firmId,
            companyId = 0,
            rows = listOf(OpeningStockImportRow(itemCode = "SKU-AL-30", godownCode = nwG.code, openingQty = 15.0, rawQtyText = "15", rowNumber = 1, unitCost = 120.0)),
            createdBy = "Admin"
        )
        assertEquals(0, csvRes2.importedCount)
        assertEquals(1, csvRes2.skippedCount)

        val aloeRow = db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }
        assertEquals(15.0, aloeRow.onHandQty, 0.001)
        assertEquals(15.0, aloeRow.availableQty, 0.001)

        val catLoc = ge.searchSmartStockLocator(firmId, 0, "SKIN CARE")
        assertEquals(1, catLoc.size)
        assertEquals("Aloe Face Serum 30ml", catLoc[0].item.name)
        assertEquals("BTL", catLoc[0].item.unit)
        assertEquals(15.0, catLoc[0].totalOnHand, 0.001)
        assertEquals(1, ge.searchSmartStockLocator(firmId, 0, "890999888").size)
        assertEquals(1, ge.searchSmartStockLocator(firmId, 0, "SKU-AL-30").size)

        val mvBeforeZero = db.godownDao().getStockMovementsForFirm(firmId).count { it.itemId == aloeId && it.sourceDocumentType == "RECONCILIATION" }
        val zeroRec = ge.postPhysicalReconciliation(
            firmId = firmId,
            companyId = 0,
            godownId = nwG.id,
            lines = listOf(ReconciliationLineInput(itemId = aloeId, serverItemId = "local_item_$aloeId", physicalQty = 15.0, unitCost = 120.0)),
            remarks = "Zero variance check",
            createdBy = "Auditor",
            reconciliationId = "rec-zero-idemp-1"
        )
        assertEquals(0.0, zeroRec.totalVarianceQty, 0.001)
        ge.postPhysicalReconciliation(
            firmId = firmId,
            companyId = 0,
            godownId = nwG.id,
            lines = listOf(ReconciliationLineInput(itemId = aloeId, serverItemId = "local_item_$aloeId", physicalQty = 15.0, unitCost = 120.0)),
            remarks = "Retry check",
            createdBy = "Auditor",
            reconciliationId = "rec-zero-idemp-1"
        )
        val mvAfterZero = db.godownDao().getStockMovementsForFirm(firmId).count { it.itemId == aloeId && it.sourceDocumentType == "RECONCILIATION" }
        assertEquals(mvBeforeZero, mvAfterZero)

        // 23. Simplified 3-Status Transfer Lifecycle (DRAFT -> APPROVED -> COMPLETED) & Legacy IN_TRANSIT Safe Completion
        val aloeName = "Aloe Face Serum 30ml"
        val nwBalBefore = db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }.onHandQty
        val trSimple = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = nwG.id,
            toGodownId = mainGodown.id,
            lines = listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = aloeId, serverItemId = "local_item_$aloeId", itemName = aloeName, transferQty = 5.0, unitCost = 120.0)),
            transferDate = "2026-12-08",
            remarks = "Simple 3-state test",
            createdBy = "Admin",
            submitForApproval = false
        )
        assertEquals("DRAFT", trSimple.status)
        var allTransfers = db.godownDao().getTransfersForFirm(firmId)
        assertTrue(allTransfers.any { it.id == trSimple.id })
        assertTrue(allTransfers.filter { it.status == "DRAFT" }.any { it.id == trSimple.id })
        assertFalse(allTransfers.filter { it.status == "APPROVED" }.any { it.id == trSimple.id })
        assertFalse(allTransfers.filter { it.status == "COMPLETED" }.any { it.id == trSimple.id })

        val trSimpleApproved = ge.approveTransfer(firmId, trSimple.id, "Manager")
        assertEquals("APPROVED", trSimpleApproved.status)
        assertEquals(nwBalBefore, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }.onHandQty, 0.001)

        val trSimpleCompleted = ge.completeTransfer(firmId, trSimple.id, "Admin")
        assertEquals("COMPLETED", trSimpleCompleted.status)
        assertEquals(nwBalBefore - 5.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }.onHandQty, 0.001)
        assertEquals(5.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)

        val trLegacy = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = nwG.id,
            toGodownId = mainGodown.id,
            lines = listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = aloeId, serverItemId = "local_item_$aloeId", itemName = aloeName, transferQty = 3.0, unitCost = 120.0)),
            transferDate = "2026-12-08",
            remarks = "Legacy in-transit test",
            createdBy = "Admin",
            submitForApproval = false
        )
        ge.approveTransfer(firmId, trLegacy.id, "Manager")
        ge.dispatchTransfer(firmId, trLegacy.id, "Dispatcher", true)
        allTransfers = db.godownDao().getTransfersForFirm(firmId)
        assertFalse(allTransfers.filter { it.status == "COMPLETED" }.any { it.id == trLegacy.id })
        assertEquals(nwBalBefore - 8.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }.onHandQty, 0.001)
        assertEquals(3.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == mainGodown.id }.inTransitQty, 0.001)

        val trLegacyDone = ge.completeTransfer(firmId, trLegacy.id, "Admin")
        assertEquals("COMPLETED", trLegacyDone.status)
        assertEquals(nwBalBefore - 8.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == nwG.id }.onHandQty, 0.001)
        assertEquals(8.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == mainGodown.id }.onHandQty, 0.001)
        assertEquals(0.0, db.godownDao().getGodownStockForItem(firmId, aloeId, "local_item_$aloeId").first { it.godownId == mainGodown.id }.inTransitQty, 0.001)

        // 24. Full-Page Voucher Product Search (Name/SKU/Barcode), Duplicate Row Prevention, Availability & Validation
        val masterItems = db.godownDao().getStockItemsForFirm(firmId)
            .ifEmpty { db.godownDao().getStockItemsForCompany(0) }
        val stockRows = db.godownDao().getGodownStockForFirm(firmId)
        val itemsById = masterItems.associateBy { it.id }
        assertEquals(1, StockTransferVoucherHelpers.filterTransferProducts(masterItems, "Aloe Face Serum").size)
        assertEquals(1, StockTransferVoucherHelpers.filterTransferProducts(masterItems, "SKU-AL-30").size)
        assertEquals(1, StockTransferVoucherHelpers.filterTransferProducts(masterItems, "890999888").size)
        assertEquals(1, StockTransferVoucherHelpers.filterTransferProducts(masterItems, "CEM-53").size)

        val aloeItem = itemsById[aloeId]!!
        val cementItem = itemsById[cementId]!!
        val nwAvailAloe = StockTransferVoucherHelpers.resolveSourceAvailableQty(aloeItem, stockRows, nwG.id)
        assertEquals(nwBalBefore - 8.0, nwAvailAloe, 0.001)

        val (added1, lines1, _) = StockTransferVoucherHelpers.addProductToVoucherLines(emptyList(), aloeItem, stockRows, nwG.id)
        assertTrue(added1)
        val (addedDup, _, _) = StockTransferVoucherHelpers.addProductToVoucherLines(lines1, aloeItem, stockRows, nwG.id)
        assertFalse(addedDup)
        val (added2, lines2, _) = StockTransferVoucherHelpers.addProductToVoucherLines(lines1, cementItem, stockRows, nwG.id)
        assertTrue(added2)
        assertEquals(2, lines2.size)

        assertFalse(StockTransferVoucherHelpers.validateTransferVoucher(nwG.id, nwG.id, lines1, stockRows, itemsById).valid)
        assertFalse(
            StockTransferVoucherHelpers.validateTransferVoucher(
                nwG.id,
                mainGodown.id,
                listOf(TransferVoucherDraftLine(aloeId, (nwAvailAloe + 5.0).toString())),
                stockRows,
                itemsById
            ).valid
        )
        assertFalse(
            StockTransferVoucherHelpers.validateTransferVoucher(
                nwG.id,
                mainGodown.id,
                listOf(TransferVoucherDraftLine(aloeId, "0")),
                stockRows,
                itemsById
            ).valid
        )
        assertTrue(
            StockTransferVoucherHelpers.validateTransferVoucher(
                nwG.id,
                mainGodown.id,
                listOf(TransferVoucherDraftLine(aloeId, "2")),
                stockRows,
                itemsById
            ).valid
        )
    }

    @Test
    fun scenario25_bulk100_300_500ProductTransferAndCategoryParity() = runBlocking {
        val firmId = "local_0"
        val gDao = db.godownDao()
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        setFirmSetting(firmId, "SET_GEN_GODOWN_TRANSFER", "true")
        val srcGodown = ge.ensureDefaultGodown(firmId, 0)
        val dstGodown = ge.saveGodown(
            firmId,
            0,
            GodownEntity(
                id = "gd-dst-bulk",
                firmId = firmId,
                companyId = 0,
                name = "Bulk Branch Depot",
                code = "BULK02",
                isActive = true
            )
        )

        val categories = listOf("CAT-ALPHA", "CAT-BETA", "CAT-GAMMA", "CAT-DELTA", "CAT-EPSILON")
        val importRows = mutableListOf<OpeningStockImportRow>()
        for (i in 1..520) {
            val cat = categories[(i - 1) % categories.size]
            val itemId = repo.addStockItem(
                name = "Bulk Android Product ${i.toString().padStart(3, '0')} Long Unwrapped Verification Name",
                hsnCode = "8481",
                unit = "PCS",
                quantity = 0,
                stockQuantity = 0.0,
                salePrice = 90.0,
                purchasePrice = 60.0,
                gstRate = 18,
                itemCode = "BLK-${i.toString().padStart(3, '0')}",
                barcode = "89077${i.toString().padStart(4, '0')}",
                category = cat,
                minStockAlert = 2.0
            )
            importRows.add(
                OpeningStockImportRow(
                    itemId = itemId,
                    serverItemId = "local_item_$itemId",
                    godownId = srcGodown.id,
                    openingQty = 20.0,
                    unitCost = 60.0
                )
            )
        }
        val importRes = ge.importOpeningStockBatch(firmId, 0, importRows)
        assertEquals(520, importRes.importedCount)

        val allItems = gDao.getStockItemsForFirm(firmId).ifEmpty { gDao.getStockItemsForCompany(0) }
        val itemsById = allItems.associateBy { it.id }
        val stockRows = gDao.getGodownStockForFirm(firmId)

        val availCategories = StockTransferVoucherHelpers.collectAvailableCategories(allItems)
        for (c in categories) assertTrue(availCategories.contains(c))

        val alphaOnly = StockTransferVoucherHelpers.filterTransferProducts(allItems, "", "CAT-ALPHA")
        assertEquals(104, alphaOnly.size)
        val alphaSearch = StockTransferVoucherHelpers.filterTransferProducts(allItems, "Product 006", "CAT-ALPHA")
        assertEquals(1, alphaSearch.size)
        assertEquals(0, StockTransferVoucherHelpers.filterTransferProducts(allItems, "Product 006", "CAT-BETA").size)

        val srcAvail = StockTransferVoucherHelpers.buildSourceAvailMap(allItems, stockRows, srcGodown.id)
        val bulk104 = StockTransferVoucherHelpers.addMultipleProductsToVoucherLines(emptyList(), alphaOnly, srcAvail)
        assertEquals(104, bulk104.addedCount)
        val dupGuard = StockTransferVoucherHelpers.addMultipleProductsToVoucherLines(bulk104.lines, alphaOnly, srcAvail)
        assertEquals(0, dupGuard.addedCount)
        assertEquals(104, dupGuard.skippedDuplicates)

        // 100-item bulk transfer
        val lines100 = bulk104.lines.take(100)
        assertTrue(StockTransferVoucherHelpers.validateTransferVoucher(srcGodown.id, dstGodown.id, lines100, stockRows, itemsById, srcAvail).valid)
        val tr100 = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = srcGodown.id,
            toGodownId = dstGodown.id,
            lines = lines100.map { l ->
                val it = itemsById[l.itemId]!!
                StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = it.id, serverItemId = "local_item_${it.id}", itemName = it.name, transferQty = 1.0, unitCost = 60.0)
            }
        )
        assertEquals(100, gDao.getTransferItems(tr100.id).size)
        ge.approveTransfer(firmId, tr100.id, "Admin")
        ge.completeTransfer(firmId, tr100.id, "Admin")

        // 300-item bulk transfer
        val items300 = StockTransferVoucherHelpers.filterTransferProducts(allItems, "BLK-", "ALL").take(300)
        val tr300 = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = srcGodown.id,
            toGodownId = dstGodown.id,
            lines = items300.map { it ->
                StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = it.id, serverItemId = "local_item_${it.id}", itemName = it.name, transferQty = 2.0, unitCost = 60.0)
            }
        )
        assertEquals(300, gDao.getTransferItems(tr300.id).size)
        ge.approveTransfer(firmId, tr300.id, "Admin")
        ge.completeTransfer(firmId, tr300.id, "Admin")

        // 500-item bulk transfer
        val items500 = StockTransferVoucherHelpers.filterTransferProducts(allItems, "Bulk Android Product", "ALL").take(500)
        assertEquals(500, items500.size)
        val tr500 = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = srcGodown.id,
            toGodownId = dstGodown.id,
            lines = items500.map { it ->
                StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = it.id, serverItemId = "local_item_${it.id}", itemName = it.name, transferQty = 1.0, unitCost = 60.0)
            }
        )
        assertEquals(500, gDao.getTransferItems(tr500.id).size)
        ge.approveTransfer(firmId, tr500.id, "Admin")
        val tr500Done = ge.completeTransfer(firmId, tr500.id, "Admin")
        assertEquals("COMPLETED", tr500Done.status)

        // Verify exact stock conservation across sample items (first, middle, last of 500)
        val afterStock = gDao.getGodownStockForFirm(firmId)
        val srcAfter = StockTransferVoucherHelpers.buildSourceAvailMap(allItems, afterStock, srcGodown.id)
        val dstAfter = StockTransferVoucherHelpers.buildSourceAvailMap(allItems, afterStock, dstGodown.id)
        for (sample in listOf(items500[0], items500[249], items500[499])) {
            val s = srcAfter[sample.id] ?: 0.0
            val d = dstAfter[sample.id] ?: 0.0
            assertEquals(20.0, s + d, 0.001)
            assertTrue("Destination godown must have >= 1.0 for ${sample.id}", d >= 1.0)
        }
    }

    @Test
    fun scenario26_restructuredManageStoreDeactivateGuardAndSmartStockLocatorParity() = runBlocking {
        val firmId = "local_0"
        val gDao = db.godownDao()
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        setFirmSetting(firmId, "SET_GEN_GODOWN_TRANSFER", "true")
        val mainG = ge.ensureDefaultGodown(firmId, 0)
        val newG = ge.saveGodown(
            firmId,
            0,
            GodownEntity(
                id = "gd-new-loc",
                firmId = firmId,
                companyId = 0,
                name = "New Godown",
                code = "NW002",
                type = "BRANCH",
                address = "Market Annex",
                contactPerson = "Rohan",
                mobile = "9811122233",
                isActive = true
            )
        )

        val gelId = repo.addStockItem(
            name = "LOUIS ALOEVERA GEL 100ML",
            hsnCode = "3304",
            unit = "PCS",
            quantity = 0,
            stockQuantity = 0.0,
            salePrice = 95.0,
            purchasePrice = 70.0,
            mrp = 105.0,
            gstRate = 18,
            itemCode = "SKU-LAG-100",
            barcode = "890555111",
            category = "SKIN CARE",
            brand = "LOUIS HERBALS"
        )
        val oosId = repo.addStockItem(
            name = "OUT OF STOCK FACE WASH 50ML",
            hsnCode = "3304",
            unit = "PCS",
            quantity = 0,
            stockQuantity = 0.0,
            salePrice = 55.0,
            purchasePrice = 40.0,
            mrp = 65.0,
            gstRate = 18,
            itemCode = "OOS-50",
            barcode = "890555222",
            category = "SKIN CARE",
            brand = "LOUIS HERBALS"
        )

        val imp = ge.importOpeningStockBatch(
            firmId,
            0,
            listOf(
                OpeningStockImportRow(itemId = gelId, serverItemId = "local_item_$gelId", godownId = mainG.id, openingQty = 26.0, unitCost = 70.0),
                OpeningStockImportRow(itemId = gelId, serverItemId = "local_item_$gelId", godownId = newG.id, openingQty = 12.0, unitCost = 70.0)
            )
        )
        assertEquals(2, imp.importedCount)

        // Locator search by Name, SKU/Code, Barcode & Category Filter
        val byName = ge.searchSmartStockLocator(firmId, 0, "LOUIS ALOEVERA")
        assertEquals(1, byName.size)
        assertEquals("LOUIS HERBALS", byName[0].item.brand)
        assertEquals("SKU-LAG-100", byName[0].item.itemCode)
        assertEquals("PCS", byName[0].item.unit)
        assertEquals(105.0, byName[0].item.mrp, 0.001)
        assertEquals(1, ge.searchSmartStockLocator(firmId, 0, "SKU-LAG-100").size)
        assertEquals(1, ge.searchSmartStockLocator(firmId, 0, "890555111").size)

        val allLoc = ge.searchSmartStockLocator(firmId, 0, "")
        val catMatches = StockTransferVoucherHelpers.filterLocatorResults(allLoc, "LOUIS", "SKIN CARE")
        assertTrue(catMatches.any { it.item.id == gelId })
        assertEquals(0, StockTransferVoucherHelpers.filterLocatorResults(allLoc, "LOUIS", "HARDWARE").size)

        val positive = StockTransferVoucherHelpers.filterPositiveLocatorGodowns(byName[0])
        assertEquals(2, positive.size)
        assertEquals(26.0, positive.first { it.godownId == mainG.id }.availableQty, 0.001)
        assertEquals(12.0, positive.first { it.godownId == newG.id }.availableQty, 0.001)

        // Zero-stock product returns empty positive breakdown -> "No Stock Available"
        val oosLoc = ge.searchSmartStockLocator(firmId, 0, "OOS-50")
        assertEquals(1, oosLoc.size)
        assertTrue(StockTransferVoucherHelpers.filterPositiveLocatorGodowns(oosLoc[0]).isEmpty())
        assertEquals(oosId, oosLoc[0].item.id)

        // Pending transfer blocks deactivation; completing unblocks while preserving history
        val pendingTrf = ge.saveTransferDraft(
            firmId = firmId,
            companyId = 0,
            fromGodownId = mainG.id,
            toGodownId = newG.id,
            lines = listOf(StockTransferItemEntity(id = "", transferId = "", firmId = firmId, itemId = gelId, serverItemId = "local_item_$gelId", itemName = "LOUIS ALOEVERA GEL 100ML", transferQty = 2.0, unitCost = 70.0))
        )
        var blocked = false
        try {
            ge.toggleGodownActive(firmId, newG.id, false)
        } catch (e: IllegalStateException) {
            blocked = e.message?.contains("pending stock transfers", ignoreCase = true) == true
        }
        assertTrue("Pending transfer must block Godown deactivation", blocked)

        ge.approveTransfer(firmId, pendingTrf.id, "Admin")
        ge.completeTransfer(firmId, pendingTrf.id, "Admin")

        // Deactivate now succeeds & preserves completed transfers and historical stock
        ge.toggleGodownActive(firmId, newG.id, false)
        assertFalse(gDao.getGodownById(newG.id, firmId)!!.isActive)
        assertTrue(gDao.getTransfersForFirm(firmId).any { it.id == pendingTrf.id && it.status == "COMPLETED" })
        val histBal = gDao.getGodownStockForItem(firmId, gelId, "local_item_$gelId").first { it.godownId == newG.id }.onHandQty
        assertEquals(14.0, histBal, 0.001)
    }

    @Test
    fun scenario27_rowTableProductEntryDuplicateMergeAnd105RowScaleParity() = runBlocking {
        val firmId = "local_0"
        val gDao = db.godownDao()
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true")
        setFirmSetting(firmId, "SET_GEN_GODOWN_TRANSFER", "true")
        val srcG = ge.ensureDefaultGodown(firmId, 0)
        val dstG = ge.saveGodown(
            firmId,
            0,
            GodownEntity(id = "gd-dst-row27", firmId = firmId, companyId = 0, name = "Row Test Depot", code = "ROW02", isActive = true)
        )

        val rowsImport = mutableListOf<OpeningStockImportRow>()
        for (i in 1..110) {
            val cat = if (i <= 102) "CAT-ALPHA" else "CAT-BETA"
            val iid = repo.addStockItem(
                name = "Table Entry Product ${i.toString().padStart(3, '0')}",
                hsnCode = "3304",
                unit = "PCS",
                quantity = 0,
                stockQuantity = 0.0,
                salePrice = 100.0,
                purchasePrice = 65.0,
                gstRate = 18,
                itemCode = "TBL-${i.toString().padStart(3, '0')}",
                barcode = "89033${i.toString().padStart(4, '0')}",
                category = cat,
                brand = "BRAND-${cat}"
            )
            rowsImport.add(OpeningStockImportRow(itemId = iid, serverItemId = "local_item_$iid", godownId = srcG.id, openingQty = 15.0, unitCost = 65.0))
        }
        ge.importOpeningStockBatch(firmId, 0, rowsImport)
        val allItems = gDao.getStockItemsForFirm(firmId).ifEmpty { gDao.getStockItemsForCompany(0) }
        val itemsById = allItems.associateBy { it.id }
        val srcAvail = StockTransferVoucherHelpers.buildSourceAvailMap(allItems, gDao.getGodownStockForFirm(firmId), srcG.id)

        val firstProd = allItems.first()
        var seed = 2
        var entryRows = listOf(StockTransferVoucherHelpers.createEmptyTransferRow(1))
        entryRows = StockTransferVoucherHelpers.assignProductToTransferRow(entryRows, entryRows[0].rowKey, firstProd, srcAvail, seed++).rows
        assertEquals(2, entryRows.size)
        assertEquals("BRAND-CAT-ALPHA", itemsById[entryRows[0].itemId]?.brand)
        assertEquals(firstProd.itemCode, StockTransferVoucherHelpers.formatProductSkuAndCode(itemsById[entryRows[0].itemId]))

        // Edit row 1 qty -> 3, then pick same product on row 2 -> auto merges qty to 4 cleanly
        entryRows = entryRows.mapIndexed { idx, r -> if (idx == 0) r.copy(qtyInput = "3") else r }
        val dupMerge = StockTransferVoucherHelpers.assignProductToTransferRow(entryRows, entryRows[1].rowKey, firstProd, srcAvail, seed++)
        entryRows = dupMerge.rows
        assertEquals(1, dupMerge.mergedIntoRowNumber)
        assertEquals("4", entryRows[0].qtyInput)
        assertEquals(0L, entryRows[1].itemId)

        // Add 105 more distinct products into table rows
        val remaining105 = allItems.drop(1).take(105)
        for (p in remaining105) {
            val blankKey = entryRows.last().rowKey
            entryRows = StockTransferVoucherHelpers.assignProductToTransferRow(entryRows, blankKey, p, srcAvail, seed++).rows
        }
        assertEquals(106, StockTransferVoucherHelpers.toDraftLines(entryRows).size)

        // Remove row #10 -> row #1 qty '4' is preserved & count becomes 105
        entryRows = StockTransferVoucherHelpers.removeTransferEntryRow(entryRows, entryRows[9].rowKey, seed++)
        assertEquals("4", entryRows[0].qtyInput)
        val final105 = StockTransferVoucherHelpers.toDraftLines(entryRows)
        assertEquals(105, final105.size)
        assertTrue(StockTransferVoucherHelpers.validateTransferVoucher(srcG.id, dstG.id, final105, gDao.getGodownStockForFirm(firmId), itemsById, srcAvail).valid)
    }

    @Test
    fun scenario28_unifiedGodownMasterSwitchPurchaseSaleNegativeStockAndSync() = runBlocking {
        val firmId = "local_0"
        val gDao = db.godownDao()
        setFirmSetting(firmId, "SET_GEN_GODOWN_ENABLED", "true", stopNeg = true)
        val mainG = ge.ensureDefaultGodown(firmId, 0)
        val branchG = ge.saveGodown(
            firmId,
            0,
            GodownEntity(
                id = "gd-branch-28",
                firmId = firmId,
                companyId = 0,
                name = "Branch Hub",
                code = "BR-28",
                type = "BRANCH",
                isActive = true
            )
        )

        // Scenario 1 & 2: Toggle Master Switch ON -> OFF while preserving all 3 saved dropdown values
        val defaultsPayload = JSONObject().apply {
            put("defaultPurchaseGodownId", branchG.id)
            put("defaultSalesGodownId", mainG.id)
            put("allocationMode", "AUTO")
            put("godownDefaultAllocationEnabled", false)
        }
        setFirmSetting(firmId, "SET_GEN_GODOWN_DEFAULTS", defaultsPayload.toString())
        assertEquals(true, ge.isGodownManagementEnabled(firmId))
        assertEquals(false, ge.isGodownDefaultAllocationEnabled(firmId))
        val savedEntry = db.buildXDao().getSettingEntry("SET_GEN_GODOWN_DEFAULTS", "FIRM", firmId)!!
        val savedJson = JSONObject(savedEntry.valueJson)
        assertEquals(branchG.id, savedJson.getString("defaultPurchaseGodownId"))
        assertEquals(mainG.id, savedJson.getString("defaultSalesGodownId"))
        assertEquals("AUTO", savedJson.getString("allocationMode"))

        // Create 2 products (start at 0 stock)
        val itemAId = repo.addStockItem(name = "Unified Mobile A", hsnCode = "3304", unit = "PCS", quantity = 0, stockQuantity = 0.0, salePrice = 200.0, purchasePrice = 120.0, gstRate = 18, itemCode = "UMA-28")
        val itemBId = repo.addStockItem(name = "Unified Mobile B", hsnCode = "3304", unit = "PCS", quantity = 0, stockQuantity = 0.0, salePrice = 300.0, purchasePrice = 180.0, gstRate = 18, itemCode = "UMB-28")

        // Scenario 3: Blank godown on Purchase row rejected when Master Switch is OFF
        var rejectedBlankPurchase = false
        try {
            repo.saveSalesDoc(
                mode = SalesDocMode.PURCHASE,
                existingVoucher = null,
                party = null,
                docNumber = "PB-MBL-ERR",
                dateLabel = "08/12/2026",
                timeLabel = "12:00",
                totalAmount = 120.0,
                receivedAmount = 0.0,
                gstPercent = 18,
                paymentType = "CREDIT",
                notes = "",
                lineItems = listOf(WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 1.0, rate = 120.0, gstRate = 18.0))
            )
        } catch (e: IllegalStateException) {
            rejectedBlankPurchase = (e.message ?: "").contains("OFF", ignoreCase = true)
        }
        assertTrue("Blank godown on Purchase must be rejected when Master Switch is OFF", rejectedBlankPurchase)

        // Scenario 4: Single Purchase Bill with 2 items routed to 2 distinct godowns (Main & Branch)
        repo.saveSalesDoc(
            mode = SalesDocMode.PURCHASE,
            existingVoucher = null,
            party = null,
            docNumber = "PB-MBL-01",
            dateLabel = "08/12/2026",
            timeLabel = "12:05",
            totalAmount = 1900.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 10.0, rate = 100.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name),
                WindowsInvoiceMathEngine.LineInput(itemId = itemBId, itemName = "Unified Mobile B", qty = 5.0, rate = 180.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name)
            )
        )
        val pgsA = gDao.getGodownStockForItem(firmId, itemAId, "local_item_$itemAId")
        val pgsB = gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId")
        val rowAMain = pgsA.firstOrNull { it.godownId == mainG.id }
        assertNotNull("Expected itemA in mainG (${mainG.id}), found=${pgsA.map { it.godownId to it.onHandQty }}", rowAMain)
        assertEquals(10.0, rowAMain!!.onHandQty, 0.01)
        assertEquals(0.0, pgsA.firstOrNull { it.godownId == branchG.id }?.onHandQty ?: 0.0, 0.01)
        val rowBBranch = pgsB.firstOrNull { it.godownId == branchG.id }
        assertNotNull("Expected itemB in branchG (${branchG.id}), found=${pgsB.map { it.godownId to it.onHandQty }}", rowBBranch)
        assertEquals(5.0, rowBBranch!!.onHandQty, 0.01)

        // Scenario 6 & 9a: Stop Sale ON blocks zero-stock godown Sale, allows positive multi-godown Sale
        var blockedZeroSale = false
        try {
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE,
                existingVoucher = null,
                party = null,
                docNumber = "INV-MBL-BLK",
                dateLabel = "08/12/2026",
                timeLabel = "12:10",
                totalAmount = 400.0,
                receivedAmount = 400.0,
                gstPercent = 18,
                paymentType = "CASH",
                notes = "",
                lineItems = listOf(WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 2.0, rate = 200.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name))
            )
        } catch (e: IllegalStateException) {
            blockedZeroSale = (e.message ?: "").contains("Insufficient", ignoreCase = true)
        }
        assertTrue("Stop Sale ON must block sale from zero-balance Branch godown", blockedZeroSale)

        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = null,
            docNumber = "INV-MBL-01",
            dateLabel = "08/12/2026",
            timeLabel = "12:12",
            totalAmount = 1400.0,
            receivedAmount = 1400.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 4.0, rate = 200.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name),
                WindowsInvoiceMathEngine.LineInput(itemId = itemBId, itemName = "Unified Mobile B", qty = 2.0, rate = 300.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name)
            )
        )
        val pgsAAfterSale = gDao.getGodownStockForItem(firmId, itemAId, "local_item_$itemAId")
        val pgsBAfterSale = gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId")
        val rowAMainSale = pgsAAfterSale.firstOrNull { it.godownId == mainG.id }
        assertNotNull("Expected itemA after sale in mainG, found=${pgsAAfterSale.map { it.godownId to it.onHandQty }}", rowAMainSale)
        assertEquals(6.0, rowAMainSale!!.onHandQty, 0.01)
        val rowBBranchSale = pgsBAfterSale.firstOrNull { it.godownId == branchG.id }
        assertNotNull("Expected itemB after sale in branchG, found=${pgsBAfterSale.map { it.godownId to it.onHandQty }}", rowBBranchSale)
        assertEquals(3.0, rowBBranchSale!!.onHandQty, 0.01)

        // Scenario 9b & 10: Stop Sale OFF allows negative stock in Branch godown; Consolidated = 6 + (-3) = 3
        setFirmSetting(firmId, "SET_GEN_STOP_NEG_STOCK", "false", stopNeg = false)
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = null,
            docNumber = "INV-MBL-NEG",
            dateLabel = "08/12/2026",
            timeLabel = "12:15",
            totalAmount = 600.0,
            receivedAmount = 600.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = listOf(WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 3.0, rate = 200.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name))
        )
        val pgsANeg = gDao.getGodownStockForItem(firmId, itemAId, "local_item_$itemAId")
        val rowANeg = pgsANeg.firstOrNull { it.godownId == branchG.id }
        assertNotNull("Expected itemA neg row in branchG (${branchG.id}), found=${pgsANeg.map { it.godownId to it.onHandQty }}, firmSettingStop=${db.buildXDao().getFirmSettings(firmId)?.stopSaleOnNegativeStock}", rowANeg)
        assertEquals(-3.0, rowANeg!!.onHandQty, 0.01)
        assertEquals(3.0, db.buildXDao().getStockItemById(itemAId)!!.stockQuantity, 0.01)

        // Scenario 15: Edit & Delete multi-godown Sales Invoice reverses exact per-line Godown stock cleanly
        val invLineMatch = db.buildXDao().getLineItemsForCompany(0)
            .last { it.itemId == itemBId && it.godownId == branchG.id && kotlin.math.abs(it.qty - 2.0) < 0.01 }
        val invToEdit = db.buildXDao().getVoucherById(invLineMatch.voucherId)!!
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = invToEdit,
            party = null,
            docNumber = "INV-MBL-01",
            dateLabel = "08/12/2026",
            timeLabel = "12:20",
            totalAmount = 1000.0,
            receivedAmount = 1000.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = itemAId, itemName = "Unified Mobile A", qty = 2.0, rate = 200.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name),
                WindowsInvoiceMathEngine.LineInput(itemId = itemBId, itemName = "Unified Mobile B", qty = 2.0, rate = 300.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name)
            )
        )
        assertEquals(8.0, gDao.getGodownStockForItem(firmId, itemAId, "local_item_$itemAId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(5.0, gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId").first { it.godownId == branchG.id }.onHandQty, 0.01)
        assertEquals(-2.0, gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId").first { it.godownId == mainG.id }.onHandQty, 0.01)

        val editedVoucher = db.buildXDao().getVoucherById(invToEdit.id)!!
        repo.deleteVoucher(editedVoucher, null)
        assertEquals(10.0, gDao.getGodownStockForItem(firmId, itemAId, "local_item_$itemAId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(0.0, gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(5.0, gDao.getGodownStockForItem(firmId, itemBId, "local_item_$itemBId").first { it.godownId == branchG.id }.onHandQty, 0.01)

        // Scenario 29: Complete 12-Case Multi-Godown Split Allocation Parity Matrix
        val spItemId = repo.addStockItem(name = "Split Parity Product", hsnCode = "3304", unit = "PCS", quantity = 0, stockQuantity = 0.0, salePrice = 100.0, purchasePrice = 60.0, gstRate = 18, itemCode = "SPL-29")
        repo.saveSalesDoc(
            mode = SalesDocMode.PURCHASE,
            existingVoucher = null,
            party = null,
            docNumber = "PB-SPL-29",
            dateLabel = "08/12/2026",
            timeLabel = "14:00",
            totalAmount = 1200.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = spItemId, itemName = "Split Parity Product", qty = 10.0, rate = 60.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name),
                WindowsInvoiceMathEngine.LineInput(itemId = spItemId, itemName = "Split Parity Product", qty = 10.0, rate = 60.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name)
            )
        )
        setFirmSetting(firmId, "SET_GEN_STOP_NEG_STOCK", "true", stopNeg = true)

        // Test 1: Required 12, Main 10, Branch 10 -> Auto-suggest 10 + 2
        val t1 = ge.suggestGodownAllocations(firmId, 0, db.buildXDao().getStockItemById(spItemId)!!, 12.0, "SMART", mainG.id)
        assertEquals(0.0, t1.shortfall, 0.001)
        assertEquals(listOf(mainG.id to 10.0, branchG.id to 2.0), t1.allocations.map { it.godownId to it.qty })

        // Test 2: Required 12, Main 5, Branch 10 -> Auto-suggest 5 + 7
        val t2 = com.example.util.GodownSplitUtils.computeSmartSplitSuggestion(
            requestedQty = 12.0,
            preferredGodownId = mainG.id,
            godowns = listOf(
                com.example.util.SplitGodownOption(mainG.id, mainG.name, mainG.code, 5.0),
                com.example.util.SplitGodownOption(branchG.id, branchG.name, branchG.code, 10.0)
            )
        )
        assertEquals(0.0, t2.shortfall, 0.001)
        assertEquals(listOf(mainG.id to 5.0, branchG.id to 7.0), t2.allocations.map { it.godownId to it.qty })

        // Test 3: Required 12, Main 10, Branch 0 -> Shortage 2
        val t3 = com.example.util.GodownSplitUtils.computeSmartSplitSuggestion(
            requestedQty = 12.0,
            preferredGodownId = mainG.id,
            godowns = listOf(
                com.example.util.SplitGodownOption(mainG.id, mainG.name, mainG.code, 10.0),
                com.example.util.SplitGodownOption(branchG.id, branchG.name, branchG.code, 0.0)
            )
        )
        assertEquals(2.0, t3.shortfall, 0.001)
        assertEquals(listOf(mainG.id to 10.0), t3.allocations.map { it.godownId to it.qty })

        // Test 4: Required 12, Main 0, Branch 15 -> Allocate 12 from Branch
        val t4 = com.example.util.GodownSplitUtils.computeSmartSplitSuggestion(
            requestedQty = 12.0,
            preferredGodownId = mainG.id,
            godowns = listOf(
                com.example.util.SplitGodownOption(mainG.id, mainG.name, mainG.code, 0.0),
                com.example.util.SplitGodownOption(branchG.id, branchG.name, branchG.code, 15.0)
            )
        )
        assertEquals(0.0, t4.shortfall, 0.001)
        assertEquals(listOf(branchG.id to 12.0), t4.allocations.map { it.godownId to it.qty })

        val splitGOpts = listOf(
            com.example.util.SplitGodownOption(mainG.id, mainG.name, mainG.code, 10.0),
            com.example.util.SplitGodownOption(branchG.id, branchG.name, branchG.code, 10.0)
        )
        // Test 5: Manual 8 + 4 -> Accepted
        val t5 = com.example.util.GodownSplitUtils.validateGodownSplitAllocation(12.0, splitGOpts, mapOf(mainG.id to "8", branchG.id to "4"), true)
        assertTrue(t5.canConfirm)
        assertEquals(0.0, t5.remainingQty, 0.001)

        // Test 6: Manual 10 + 1 -> Done disabled
        val t6 = com.example.util.GodownSplitUtils.validateGodownSplitAllocation(12.0, splitGOpts, mapOf(mainG.id to "10", branchG.id to "1"), true)
        assertFalse(t6.canConfirm)
        assertEquals(1.0, t6.remainingQty, 0.001)

        // Test 7: Manual 10 + 3 -> Over-allocation blocked
        val t7 = com.example.util.GodownSplitUtils.validateGodownSplitAllocation(12.0, splitGOpts, mapOf(mainG.id to "10", branchG.id to "3"), true)
        assertFalse(t7.canConfirm)
        assertEquals(-1.0, t7.remainingQty, 0.001)

        // Test 8: Exceeds available stock with negative stock ON -> Blocked
        val t8 = com.example.util.GodownSplitUtils.validateGodownSplitAllocation(12.0, splitGOpts, mapOf(mainG.id to "11", branchG.id to "1"), true)
        assertFalse(t8.canConfirm)
        assertTrue(t8.exceedsAvailableStock)

        // Test 9: Negative stock OFF -> manual 12 from Main allowed
        val t9 = com.example.util.GodownSplitUtils.validateGodownSplitAllocation(12.0, splitGOpts, mapOf(mainG.id to "12", branchG.id to "0"), false)
        assertTrue(t9.canConfirm)
        assertFalse(t9.exceedsAvailableStock)

        // Save split invoice (8 + 4), then Test 10 (Edit 10 + 2), Test 11 (Delete), Test 12 (Consolidated)
        val alloc84 = JSONArray().apply {
            put(JSONObject().apply { put("godownId", mainG.id); put("godownName", mainG.name); put("qty", 8.0) })
            put(JSONObject().apply { put("godownId", branchG.id); put("godownName", branchG.name); put("qty", 4.0) })
        }.toString()
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = null,
            docNumber = "INV-SPL-29",
            dateLabel = "08/12/2026",
            timeLabel = "14:05",
            totalAmount = 1200.0,
            receivedAmount = 1200.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = spItemId, itemName = "Split Parity Product", qty = 12.0, rate = 100.0, gstRate = 18.0, godownId = mainG.id, allocationsJson = alloc84)
            )
        )
        assertEquals(2.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(6.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == branchG.id }.onHandQty, 0.01)
        assertEquals(8.0, db.buildXDao().getStockItemById(spItemId)!!.stockQuantity, 0.01)

        // Test 10: Edit split invoice to 10 + 2
        val spLine = db.buildXDao().getLineItemsForCompany(0).last { it.itemId == spItemId }
        val spVoucher = db.buildXDao().getVoucherById(spLine.voucherId)!!
        val alloc102 = JSONArray().apply {
            put(JSONObject().apply { put("godownId", mainG.id); put("godownName", mainG.name); put("qty", 10.0) })
            put(JSONObject().apply { put("godownId", branchG.id); put("godownName", branchG.name); put("qty", 2.0) })
        }.toString()
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = spVoucher,
            party = null,
            docNumber = "INV-SPL-29",
            dateLabel = "08/12/2026",
            timeLabel = "14:10",
            totalAmount = 1200.0,
            receivedAmount = 1200.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = spItemId, itemName = "Split Parity Product", qty = 12.0, rate = 100.0, gstRate = 18.0, godownId = mainG.id, allocationsJson = alloc102)
            )
        )
        assertEquals(0.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(8.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == branchG.id }.onHandQty, 0.01)
        assertEquals(8.0, db.buildXDao().getStockItemById(spItemId)!!.stockQuantity, 0.01)

        // Test 11 & 12: Delete restores exact original Godown stock (10 + 10 = 20 consolidated)
        repo.deleteVoucher(db.buildXDao().getVoucherById(spVoucher.id)!!, null)
        assertEquals(10.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(10.0, gDao.getGodownStockForItem(firmId, spItemId, "local_item_$spItemId").first { it.godownId == branchG.id }.onHandQty, 0.01)
        assertEquals(20.0, db.buildXDao().getStockItemById(spItemId)!!.stockQuantity, 0.01)

        // Scenario 30: Automatic Product Row Splitting from Multi-Godown Allocation (Tests 1-8)
        val lboId = repo.addStockItem(name = "LOUIS BODY OIL 250ML", hsnCode = "3304", unit = "PCS", quantity = 0, stockQuantity = 0.0, salePrice = 155.0, purchasePrice = 95.0, gstRate = 18, itemCode = "LBO-250")
        repo.saveSalesDoc(
            mode = SalesDocMode.PURCHASE,
            existingVoucher = null,
            party = null,
            docNumber = "PB-LBO-30",
            dateLabel = "08/12/2026",
            timeLabel = "15:00",
            totalAmount = 1900.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(itemId = lboId, itemName = "LOUIS BODY OIL 250ML", qty = 10.0, rate = 95.0, gstRate = 18.0, godownId = mainG.id, godownName = mainG.name),
                WindowsInvoiceMathEngine.LineInput(itemId = lboId, itemName = "LOUIS BODY OIL 250ML", qty = 10.0, rate = 95.0, gstRate = 18.0, godownId = branchG.id, godownName = branchG.name)
            )
        )

        val allocJson1 = JSONArray().apply {
            put(JSONObject().apply { put("godownId", mainG.id); put("godownName", mainG.name); put("qty", 10.0) })
            put(JSONObject().apply { put("godownId", branchG.id); put("godownName", branchG.name); put("qty", 2.0) })
        }.toString()
        val baseSaleLine = com.example.ui.components.SaleLineItem(
            id = 5001L,
            name = "LOUIS BODY OIL 250ML",
            hsnCode = "3304",
            batch = "",
            quantity = 12,
            unit = "pcs",
            rate = 155.0,
            discountPercent = 0.0,
            gstPercent = 18,
            stockItemId = lboId,
            fractionalQty = 12.0,
            isTaxInclusive = true,
            godownId = mainG.id,
            godownName = mainG.name,
            allocationsJson = allocJson1
        )
        // Test 1: Basic Split (Main 10 + Branch 2)
        val split1 = com.example.util.GodownSplitUtils.splitSaleLineItemByAllocations(baseSaleLine)
        assertEquals(2, split1.size)
        assertEquals(lboId, split1[0].stockItemId)
        assertEquals(lboId, split1[1].stockItemId)
        assertEquals(mainG.id, split1[0].godownId)
        assertEquals(10, split1[0].quantity)
        assertEquals(branchG.id, split1[1].godownId)
        assertEquals(2, split1[1].quantity)
        assertEquals(155.0, split1[0].rate, 0.01)
        assertEquals(155.0, split1[1].rate, 0.01)

        // Test 2: Different Allocation (Main 5 + Branch 7)
        val allocJson2 = JSONArray().apply {
            put(JSONObject().apply { put("godownId", mainG.id); put("godownName", mainG.name); put("qty", 5.0) })
            put(JSONObject().apply { put("godownId", branchG.id); put("godownName", branchG.name); put("qty", 7.0) })
        }.toString()
        val split2 = com.example.util.GodownSplitUtils.splitSaleLineItemByAllocations(baseSaleLine.copy(allocationsJson = allocJson2))
        assertEquals(listOf(mainG.id to 5, branchG.id to 7), split2.map { it.godownId to it.quantity })

        // Test 3: Single Godown -> keeps 1 row (Main 12)
        val allocJson3 = JSONArray().apply {
            put(JSONObject().apply { put("godownId", mainG.id); put("godownName", mainG.name); put("qty", 12.0) })
            put(JSONObject().apply { put("godownId", branchG.id); put("godownName", branchG.name); put("qty", 0.0) })
        }.toString()
        val split3 = com.example.util.GodownSplitUtils.splitSaleLineItemByAllocations(baseSaleLine.copy(allocationsJson = allocJson3))
        assertEquals(1, split3.size)
        assertEquals(mainG.id, split3[0].godownId)
        assertEquals(12, split3[0].quantity)

        // Test 4 & 5: Save 2-row split invoice -> Main 0, Branch 8, Total 8; Total = 1860
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = null,
            party = null,
            docNumber = "INV-LBO-30",
            dateLabel = "08/12/2026",
            timeLabel = "15:05",
            totalAmount = 1860.0,
            receivedAmount = 1860.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = split1.map {
                WindowsInvoiceMathEngine.LineInput(
                    itemId = it.stockItemId,
                    itemName = it.name,
                    hsnCode = it.hsnCode,
                    unit = it.unit,
                    qty = it.fractionalQty,
                    rate = it.rate,
                    gstRate = it.gstPercent.toDouble(),
                    isTaxInclusive = it.isTaxInclusive,
                    godownId = it.godownId,
                    godownName = it.godownName
                )
            }
        )
        assertEquals(0.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(8.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == branchG.id }.onHandQty, 0.01)
        assertEquals(8.0, db.buildXDao().getStockItemById(lboId)!!.stockQuantity, 0.01)
        val lboSavedLines = db.buildXDao().getLineItemsForCompany(0).filter { it.itemId == lboId }
        val lboVoucherId = lboSavedLines.last().voucherId
        val voucherLines = db.buildXDao().getLineItemsForVoucher(lboVoucherId)
        assertEquals(2, voucherLines.size)
        assertEquals(12.0, voucherLines.sumOf { it.qty }, 0.01)
        assertEquals(1860.0, voucherLines.sumOf { it.totalAmount }, 0.01)

        // Test 8: Bill Format collapses split rows into 1 clean customer-facing row
        val collapsedBillLines = com.example.util.GodownSplitUtils.collapseSplitPrintLineItems(voucherLines)
        assertEquals(1, collapsedBillLines.size)
        assertEquals(12.0, collapsedBillLines[0].qty, 0.01)
        assertEquals(1860.0, collapsedBillLines[0].totalAmount, 0.01)

        // Test 6: Edit split invoice to Main 5 + Branch 7 -> Closing Main 5, Branch 3
        val lboVoucher = db.buildXDao().getVoucherById(lboVoucherId)!!
        repo.saveSalesDoc(
            mode = SalesDocMode.SALE,
            existingVoucher = lboVoucher,
            party = null,
            docNumber = "INV-LBO-30",
            dateLabel = "08/12/2026",
            timeLabel = "15:10",
            totalAmount = 1860.0,
            receivedAmount = 1860.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "",
            lineItems = split2.map {
                WindowsInvoiceMathEngine.LineInput(
                    itemId = it.stockItemId,
                    itemName = it.name,
                    hsnCode = it.hsnCode,
                    unit = it.unit,
                    qty = it.fractionalQty,
                    rate = it.rate,
                    gstRate = it.gstPercent.toDouble(),
                    isTaxInclusive = it.isTaxInclusive,
                    godownId = it.godownId,
                    godownName = it.godownName
                )
            }
        )
        assertEquals(5.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(3.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == branchG.id }.onHandQty, 0.01)

        // Test 7: Cancel/Delete restores Main 10 + Branch 10
        repo.deleteVoucher(db.buildXDao().getVoucherById(lboVoucherId)!!, null)
        assertEquals(10.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == mainG.id }.onHandQty, 0.01)
        assertEquals(10.0, gDao.getGodownStockForItem(firmId, lboId, "local_item_$lboId").first { it.godownId == branchG.id }.onHandQty, 0.01)
    }
}
