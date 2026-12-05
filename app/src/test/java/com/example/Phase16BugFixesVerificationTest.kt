package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmSettingsEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.WindowsInvoiceMathEngine
import com.example.ui.components.SaleLineItem
import com.example.ui.screens.ItemEntryFormLogic
import com.example.ui.screens.PaymentFormCalculations
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase16BugFixesVerificationTest {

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

    // -------------------------------------------------------------------------
    // ISSUE 2: QUANTITY DEFAULT MUST BE ZERO (SALES & PURCHASE)
    // -------------------------------------------------------------------------

    @Test
    fun newItemQuantityDefaultsToZeroAndBlocksAddUntilPositive() {
        assertEquals(0, ItemEntryFormLogic.defaultQuantity(null))
        assertEquals(0, ItemEntryFormLogic.parseQuantity(""))
        assertEquals(0, ItemEntryFormLogic.parseQuantity("0"))
        assertEquals(0, ItemEntryFormLogic.stepQuantity(0, -1))
        assertEquals(1, ItemEntryFormLogic.stepQuantity(0, 1))
        assertEquals("5", ItemEntryFormLogic.normalizeQuantityInput("05"))
        assertEquals("7", ItemEntryFormLogic.normalizeQuantityInput("-7"))

        // Even with valid item & rate > 0, quantity == 0 disables Add to Invoice
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("LOUIS NEEM F/W 50ML @69", 0, 69.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("LOUIS NEEM F/W 50ML @69", -2, 69.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("", 1, 69.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("LOUIS NEEM F/W 50ML @69", 1, 0.0))
        assertTrue(ItemEntryFormLogic.canAddItemToInvoice("LOUIS NEEM F/W 50ML @69", 1, 69.0))

        // Edit mode preserves existing positive quantity
        val editing = SaleLineItem(
            id = 1L,
            name = "Test",
            hsnCode = "3304",
            batch = "",
            quantity = 4,
            unit = "pcs",
            rate = 100.0,
            discountPercent = 0.0,
            gstPercent = 18
        )
        assertEquals(4, ItemEntryFormLogic.defaultQuantity(editing))
    }

    // -------------------------------------------------------------------------
    // ISSUE 3: PRODUCT SEARCH RETURNS ALL ~65 LOUIS RESULTS + SKU/BARCODE + PERF
    // -------------------------------------------------------------------------

    @Test
    fun productSearchReturnsAll65LouisItemsDeduplicatedAndFast() {
        val items = mutableListOf<StockItemEntity>()
        for (i in 1..65) {
            items.add(
                StockItemEntity(
                    id = i.toLong(),
                    companyId = 1,
                    name = "LOUIS HERBAL ITEM ${i.toString().padStart(2, '0')} @${100 + i}",
                    hsnCode = "330499",
                    unit = "PCS",
                    itemCode = "SKU-LH-$i",
                    barcode = "8901000${100 + i}",
                    category = "LOUIS",
                    brand = "LOUIS",
                    salePrice = (100 + i).toDouble(),
                    purchasePrice = (70 + i).toDouble(),
                    quantity = 10
                )
            )
        }
        // Inject a duplicate semantic copy + extra non-matching items
        items.add(items.first().copy(id = 999L))
        for (j in 1..1500) {
            items.add(
                StockItemEntity(
                    id = (2000 + j).toLong(),
                    companyId = 1,
                    name = "OTHER COSMETIC PRODUCT $j",
                    itemCode = "SKU-OTH-$j",
                    hsnCode = "330499",
                    unit = "PCS",
                    quantity = 10,
                    barcode = "8909999$j",
                    salePrice = 50.0,
                    purchasePrice = 35.0
                )
            )
        }

        val startMs = System.currentTimeMillis()
        val matchesLower = ItemEntryFormLogic.searchCatalogItems(
            stockItems = items,
            selectedCategory = "All Categories",
            query = "louis"
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals("All 65 LOUIS items must be returned without 6-item cutoff", 65, matchesLower.size)
        assertTrue("Search over 1566 items must be fast (<500ms), took ${elapsedMs}ms", elapsedMs < 500)

        // SKU and Barcode lookup (case-insensitive)
        val skuMatches = ItemEntryFormLogic.searchCatalogItems(stockItems = items, query = "sku-lh-42")
        assertEquals(1, skuMatches.size)
        assertEquals("SKU-LH-42", skuMatches.first().itemCode)

        val barcodeMatches = ItemEntryFormLogic.searchCatalogItems(stockItems = items, query = "8901000165")
        assertEquals(1, barcodeMatches.size)
        assertEquals("LOUIS HERBAL ITEM 65 @165", barcodeMatches.first().name)

        // Relevant display price for Sales vs Purchase
        val sample = matchesLower.first { it.id == 1L }
        assertEquals(101.0, ItemEntryFormLogic.relevantDisplayPrice(sample, isPurchase = false), 0.001)
        assertEquals(71.0, ItemEntryFormLogic.relevantDisplayPrice(sample, isPurchase = true), 0.001)
    }

    // -------------------------------------------------------------------------
    // ISSUE 4: PAYMENT-OUT & PAYMENT-IN DEFAULT 0.00, QUICK ACTIONS & DB LEDGER
    // -------------------------------------------------------------------------

    @Test
    fun paymentOutAndInDefaultZeroAndQuickActionsMatchWindowsMath() {
        // New Payment-Out and Payment-In both initialize to 0.00 (never prefilling due)
        assertEquals("0.00", PaymentFormCalculations.initialAmountText(null))
        assertEquals("0.00", PaymentFormCalculations.initialDiscountText(null))
        assertEquals("0.00", PaymentFormCalculations.defaultAmountOnSelectionChanged())

        val due = 10148.00
        val initSummary = PaymentFormCalculations.computeSettlementSummary(due, "0.00", "0.00")
        assertEquals(0.0, initSummary.paidAmount, 0.001)
        assertEquals(0.0, initSummary.totalSettled, 0.001)
        assertEquals(10148.0, initSummary.remainingBalance, 0.001)
        assertNotNull(PaymentFormCalculations.validateBeforeSave(hasParty = true, isPaymentOut = true, summary = initSummary))

        // Full Due
        val (fullAmt, fullDisc) = PaymentFormCalculations.applyFullDue(due)
        assertEquals("10148.00", fullAmt)
        assertEquals("0.00", fullDisc)

        // Half (50%)
        val (halfAmt, halfDisc) = PaymentFormCalculations.applyHalfDue(due)
        assertEquals("5074.00", halfAmt)
        assertEquals("0.00", halfDisc)

        // 2% Disc on ₹10,148.00 -> Disc ₹202.96, Net Paid ₹9,945.04, Settled ₹10,148.00
        val (disc2Paid, disc2Disc) = PaymentFormCalculations.applyTwoPercentDiscount(due)
        assertEquals("9945.04", disc2Paid)
        assertEquals("202.96", disc2Disc)
        val disc2Summary = PaymentFormCalculations.computeSettlementSummary(due, disc2Paid, disc2Disc)
        assertEquals(10148.0, disc2Summary.totalSettled, 0.001)
        assertEquals(0.0, disc2Summary.remainingBalance, 0.001)

        // Fractional 2% Disc invariant: paid + disc always equals exact due
        val (fracPaid, fracDisc) = PaymentFormCalculations.applyTwoPercentDiscount(100.25)
        assertEquals("2.01", fracDisc)
        assertEquals("98.24", fracPaid)

        // Settle Diff: manual paid ₹10,000.00 on ₹10,148.00 -> Discount = ₹148.00
        val settleDiffDisc = PaymentFormCalculations.applySettleDiff(due, 10000.00)
        assertEquals("148.00", settleDiffDisc)
        val settleDiffSummary = PaymentFormCalculations.computeSettlementSummary(due, "10000.00", settleDiffDisc)
        assertEquals(10148.0, settleDiffSummary.totalSettled, 0.001)
        assertEquals(0.0, settleDiffSummary.remainingBalance, 0.001)

        // Clear resets both fields to 0.00
        val (clrAmt, clrDisc) = PaymentFormCalculations.applyClear()
        assertEquals("0.00", clrAmt)
        assertEquals("0.00", clrDisc)

        // Sanitizer avoids "0.005" glitch & blocks negative signs
        assertEquals("5", PaymentFormCalculations.sanitizeCurrencyInput("0.00", "0.005"))
        assertEquals("123.45", PaymentFormCalculations.sanitizeCurrencyInput("123.4", "-123.456"))
    }

    @Test
    fun paymentOutSettlementUpdatesRoomAllocationsPartyBalanceAndBalancedJournal() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = true, roundOffEnabled = true))

        val supplierId = repo.addParty(
            name = "OJB HERBALS PVT LTD",
            area = "8th Floor Kolkata",
            partyGroup = "Suppliers",
            phone = "9830098300",
            balance = 0.0,
            type = PartyType.PAYABLE,
            note = ""
        )
        val supplierAfterCreate = dao.getPartyById(supplierId)!!

        repo.savePurchaseVoucher(
            party = supplierAfterCreate,
            billNumber = "PB-0001",
            dateLabel = "2026-12-03",
            timeLabel = "11:08 AM",
            totalAmount = 10148.00,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "Credit",
            notes = "Supplier Purchase Bill",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "HERBAL BASE PACK",
                    qty = 100.0,
                    rate = 86.0,
                    gstRate = 18.0
                )
            )
        )

        val cid = repo.currentCompanyId()
        val pb0001 = dao.observeVouchersByCompany(cid).first().first { it.voucherNumber == "PB-0001" }
        assertEquals(10148.00, pb0001.remainingBalance, 0.01)
        val supplierWithDue = dao.getPartyById(supplierId)!!
        assertEquals(PartyType.PAYABLE, supplierWithDue.type)
        assertEquals(10148.00, supplierWithDue.balance, 0.01)

        // Record Payment-Out using 2% Disc values (Paid 9945.04 + Disc 202.96 = Total Settled 10148.00)
        repo.recordPaymentOut(
            party = supplierWithDue,
            partyNameFallback = supplierWithDue.name,
            voucherNumber = "PAY-0001",
            dateLabel = "2026-12-04",
            paidAmount = 9945.04,
            discountAmount = 202.96,
            paymentMode = "Cash in Hand",
            linkedBill = pb0001,
            remarks = "2% early settlement"
        )

        val vouchers = dao.observeVouchersByCompany(cid).first()
        val updatedBill = vouchers.first { it.voucherNumber == "PB-0001" }
        val payOutVoucher = vouchers.first { it.voucherType == VoucherType.PAY_OUT }
        val supplierFinal = dao.getPartyById(supplierId)!!

        // Verify Bill status & remaining balance, Voucher amounts, and Party Ledger balance
        assertEquals("PAID", updatedBill.status)
        assertEquals(0.0, updatedBill.remainingBalance, 0.01)
        assertEquals(10148.00, updatedBill.paidAmount, 0.01)

        assertEquals(9945.04, payOutVoucher.amount, 0.01)
        assertEquals(202.96, payOutVoucher.discountAmount, 0.01)
        assertEquals(0.0, supplierFinal.balance, 0.01)
        assertEquals(PartyType.SETTLED, supplierFinal.type)

        // Verify FIFO Allocation Record
        val allocs = dao.getAllocationsForVoucher(payOutVoucher.id)
        assertEquals(1, allocs.size)
        assertEquals(10148.00, allocs.first().allocatedAmount, 0.01)

        // Verify Balanced Double-Entry Journal (Dr Creditors 10148 == Cr Cash 9945.04 + Cr Disc Recv 202.96)
        val payJv = dao.observeJournalVouchersByCompany(cid).first().first { it.sourceVoucherId == payOutVoucher.id }
        assertEquals(10148.00, payJv.totalDebit, 0.01)
        assertEquals(10148.00, payJv.totalCredit, 0.01)
        val payLines = dao.getActiveJournalLinesForCompany(cid).filter { it.journalVoucherId == payJv.id }
        val cashCredit = payLines.filter { it.credit > 0 && it.accountName.contains("Cash", ignoreCase = true) }.sumOf { it.credit }
        val discCredit = payLines.filter { it.credit > 0 && it.accountName.contains("Discount", ignoreCase = true) }.sumOf { it.credit }
        assertEquals(9945.04, cashCredit, 0.01)
        assertEquals(202.96, discCredit, 0.01)
        assertNull(PaymentFormCalculations.validateBeforeSave(hasParty = true, isPaymentOut = true, summary = PaymentFormCalculations.computeSettlementSummary(10148.0, "9945.04", "202.96")))
    }
}
