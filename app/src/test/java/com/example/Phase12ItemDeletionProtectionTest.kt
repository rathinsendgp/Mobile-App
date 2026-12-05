package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import kotlinx.coroutines.runBlocking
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

/**
 * Real Room in-memory database functional verification for Phase 7–8:
 * - Create Purchase -> Try Delete Item -> BLOCKED
 * - Delete Purchase -> Stock reversed to 0 -> Repeat Delete idempotent -> Delete Item ALLOWED
 * - Multiple Purchase Bills -> Delete 1 -> still BLOCKED -> Delete 2nd -> ALLOWED
 * - Active Sale Invoice -> BLOCKED -> Delete Sale Invoice -> ALLOWED
 * - Cross-firm isolation (companyId 1 vs companyId 2)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase12ItemDeletionProtectionTest {

    private lateinit var db: BuildXDatabase
    private lateinit var repo: BuildXRepository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            BuildXDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = BuildXRepository(db.buildXDao(), null)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun testCreatePurchaseDeletePurchaseThenDeleteItem() = runBlocking {
        val dao = db.buildXDao()
        val partyId = dao.insertParty(
            PartyEntity(
                companyId = 1,
                name = "Alpha Supplier",
                area = "Kolkata",
                partyGroup = "Suppliers",
                balance = 0.0,
                type = PartyType.SETTLED,
                lastBillLabel = ""
            )
        )
        val itemId = dao.insertStockItem(
            StockItemEntity(
                companyId = 1,
                name = "Test Soap 100g",
                hsnCode = "3401",
                unit = "PCS",
                quantity = 0,
                stockQuantity = 0.0,
                openingStock = 0.0,
                salePrice = 100.0,
                purchasePrice = 83.78,
                mrp = 100.0,
                gstRate = 18
            )
        )
        val party = dao.getPartyById(partyId)!!

        // Create Purchase Bill (qty 10 -> stock becomes 10)
        val voucherId = dao.insertVoucher(
            VoucherEntity(
                companyId = 1,
                partyId = partyId,
                partyName = party.name,
                voucherNumber = "PB-001",
                voucherType = VoucherType.PURCHASE,
                dateLabel = "03/12/2026",
                amount = 988.60,
                remainingBalance = 988.60,
                status = "PENDING"
            )
        )
        dao.insertVoucherLineItems(
            listOf(
                VoucherLineItemEntity(
                    companyId = 1,
                    voucherId = voucherId,
                    itemId = itemId,
                    itemName = "Test Soap 100g",
                    hsnCode = "3401",
                    unit = "PCS",
                    qty = 10.0,
                    rate = 83.78,
                    gstRate = 18.0,
                    taxableAmount = 837.80,
                    cgst = 75.40,
                    sgst = 75.40,
                    totalAmount = 988.60
                )
            )
        )
        dao.updateStockItem(dao.getStockItemById(itemId)!!.copy(quantity = 10, stockQuantity = 10.0))

        // 1. Try deleting item while Purchase Bill is ACTIVE -> MUST BE BLOCKED
        val blockErr = repo.deleteStockItem(dao.getStockItemById(itemId)!!)
        assertNotNull("Item with active Purchase Bill must be blocked", blockErr)
        assertTrue(blockErr!!.contains("active purchase bill", ignoreCase = true))

        // 2. Delete Purchase Bill -> stock must reverse to 0
        val voucher = dao.getVoucherById(voucherId)!!
        repo.deleteVoucher(voucher, party)
        val stockAfterDelete = dao.getStockItemById(itemId)!!.stockQuantity
        assertEquals(0.0, stockAfterDelete, 0.001)

        // 3. Repeat deletion -> idempotent (stock stays 0)
        repo.deleteVoucher(voucher, party)
        assertEquals(0.0, dao.getStockItemById(itemId)!!.stockQuantity, 0.001)

        // 4. Now delete the previously linked Item -> MUST BE ALLOWED
        val delErr = repo.deleteStockItem(dao.getStockItemById(itemId)!!)
        assertNull("Item must be deletable after Purchase Bill is deleted, got: $delErr", delErr)
        assertTrue("Item should be marked soft-deleted", dao.getStockItemById(itemId)!!.isDeleted)
    }

    @Test
    fun testMultipleBillsAndActiveSaleProtectionAndFirmIsolation() = runBlocking {
        val dao = db.buildXDao()
        val itemId = dao.insertStockItem(
            StockItemEntity(
                companyId = 1,
                name = "Multi Link Item",
                hsnCode = "3304",
                unit = "PCS",
                quantity = 0,
                stockQuantity = 0.0,
                openingStock = 0.0,
                salePrice = 200.0,
                purchasePrice = 150.0,
                mrp = 200.0,
                gstRate = 18
            )
        )

        // Two active Sales Invoices in companyId = 1
        val sale1Id = dao.insertVoucher(
            VoucherEntity(companyId = 1, partyId = 1L, partyName = "Cust A", voucherNumber = "INV-1", voucherType = VoucherType.SALE, dateLabel = "03/12/2026", amount = 236.0, status = "PAID")
        )
        val sale2Id = dao.insertVoucher(
            VoucherEntity(companyId = 1, partyId = 1L, partyName = "Cust A", voucherNumber = "INV-2", voucherType = VoucherType.SALE, dateLabel = "03/12/2026", amount = 236.0, status = "PAID")
        )
        dao.insertVoucherLineItems(
            listOf(
                VoucherLineItemEntity(companyId = 1, voucherId = sale1Id, itemId = itemId, itemName = "Multi Link Item", qty = 1.0, rate = 200.0, gstRate = 18.0, taxableAmount = 200.0, totalAmount = 236.0),
                VoucherLineItemEntity(companyId = 1, voucherId = sale2Id, itemId = itemId, itemName = "Multi Link Item", qty = 1.0, rate = 200.0, gstRate = 18.0, taxableAmount = 200.0, totalAmount = 236.0)
            )
        )

        // Active Sale blocks deletion
        val errBoth = repo.deleteStockItem(dao.getStockItemById(itemId)!!)
        assertNotNull(errBoth)
        assertTrue(errBoth!!.contains("2 active sales invoice", ignoreCase = true))

        // Delete 1st Sale -> still blocked by 2nd Sale
        dao.updateVoucher(dao.getVoucherById(sale1Id)!!.copy(isDeleted = true, status = "CANCELLED"))
        val errOne = repo.deleteStockItem(dao.getStockItemById(itemId)!!)
        assertNotNull(errOne)
        assertTrue(errOne!!.contains("1 active sales invoice", ignoreCase = true))

        // Firm isolation: same item name in companyId = 2 has 0 active vouchers -> allowed!
        val firm2ItemId = dao.insertStockItem(
            StockItemEntity(companyId = 2, name = "Multi Link Item", hsnCode = "3304", unit = "PCS", quantity = 0, stockQuantity = 0.0, openingStock = 0.0, salePrice = 200.0, gstRate = 18)
        )
        assertNull("Company 2 item must not be blocked by Company 1 invoices", repo.deleteStockItem(dao.getStockItemById(firm2ItemId)!!))

        // Delete 2nd Sale in companyId = 1 -> now allowed!
        dao.updateVoucher(dao.getVoucherById(sale2Id)!!.copy(isDeleted = true, status = "CANCELLED"))
        assertNull("Company 1 item must be allowed once all active sales are deleted", repo.deleteStockItem(dao.getStockItemById(itemId)!!))
    }
}
