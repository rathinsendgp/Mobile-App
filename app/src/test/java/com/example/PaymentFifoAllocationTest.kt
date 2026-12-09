package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.PartyOutstandingEngine
import com.example.ui.screens.BillAllocationStage
import com.example.ui.screens.PaymentFormCalculations
import com.example.ui.screens.RecordPaymentInScreen
import com.example.ui.theme.BuildXGstTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PaymentFifoAllocationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

    @Test
    fun findPartyPendingBillsFifo_sortsOldestFirstAcrossDateFormatsAndSyncedBills() {
        val customer = PartyEntity(
            id = 10L,
            name = "BENGAL TRADERS",
            area = "Kolkata",
            partyGroup = "Retailers",
            balance = 2500.0,
            type = PartyType.RECEIVABLE,
            lastBillLabel = "Last Bill: 10 Dec, 26"
        )
        // Deliberately pass newest bill FIRST (simulating Room ORDER BY id DESC)
        val bill3 = VoucherEntity(
            id = 30L,
            partyId = 10L,
            partyName = "BENGAL TRADERS",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0003",
            dateLabel = "10 Dec, 26",
            isoDate = "2026-12-10",
            amount = 700.0,
            remainingBalance = 700.0,
            status = "UNPAID",
            createdAt = 3000L
        )
        val bill2SyncedNoRem = VoucherEntity(
            id = 20L,
            partyId = 10L,
            partyName = "BENGAL TRADERS",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0002",
            dateLabel = "05 Dec, 26",
            isoDate = "", // Blank isoDate should fall back to dateLabel!
            amount = 800.0,
            remainingBalance = 0.0, // Synced UNPAID bill with remainingBalance=0
            paidAmount = 0.0,
            status = "UNPAID",
            createdAt = 2000L
        )
        val bill1 = VoucherEntity(
            id = 10L,
            partyId = 10L,
            partyName = "BENGAL TRADERS",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0001",
            dateLabel = "01 Dec, 26",
            isoDate = "2026-12-01",
            amount = 1000.0,
            remainingBalance = 1000.0,
            status = "UNPAID",
            createdAt = 1000L
        )

        val ordered = PartyOutstandingEngine.findPartyPendingBillsFifo(
            party = customer,
            vouchers = listOf(bill3, bill2SyncedNoRem, bill1),
            isPaymentOut = false
        )

        assertEquals(listOf("INV-0001", "INV-0002", "INV-0003"), ordered.map { it.voucherNumber })

        val eligibleDue = PaymentFormCalculations.resolveEligibleDue(customer, ordered, isPaymentOut = false)
        assertEquals(2500.0, eligibleDue, 0.01)

        // Paying ₹1,300 clears Bill 1 (₹1,000) and partially pays Bill 2 (₹300 paid, ₹500 due)
        val preview = PaymentFormCalculations.computeFifoAllocationPreview(
            pendingBills = ordered,
            pinnedBill = null,
            totalSettled = 1300.0
        )
        assertEquals(1300.0, preview.totalAllocated, 0.01)
        assertEquals(0.0, preview.unallocatedAdvance, 0.01)
        assertEquals(1, preview.clearedBillsCount)
        assertEquals(1, preview.partialBillsCount)

        assertEquals("INV-0001", preview.rows[0].billNumber)
        assertEquals(BillAllocationStage.CLEARED, preview.rows[0].stage)
        assertEquals(1000.0, preview.rows[0].allocatedAmount, 0.01)
        assertEquals(0.0, preview.rows[0].postRemainingDue, 0.01)

        assertEquals("INV-0002", preview.rows[1].billNumber)
        assertEquals(BillAllocationStage.PARTIAL, preview.rows[1].stage)
        assertEquals(300.0, preview.rows[1].allocatedAmount, 0.01)
        assertEquals(500.0, preview.rows[1].postRemainingDue, 0.01)

        assertEquals("INV-0003", preview.rows[2].billNumber)
        assertEquals(BillAllocationStage.UNTOUCHED, preview.rows[2].stage)
        assertEquals(0.0, preview.rows[2].allocatedAmount, 0.01)
        assertEquals(700.0, preview.rows[2].postRemainingDue, 0.01)
    }

    @Test
    fun paymentIn_autoFifoClearsBill1ThenBill2AndHandlesEditAndAdvance() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = false))

        val custId = repo.addParty(
            name = "MAA ELECTRONICS",
            area = "Kolkata",
            partyGroup = "Customers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.RECEIVABLE,
            note = ""
        )
        val cust = dao.getPartyById(custId)!!

        // Bill 1: ₹500 on 01 Dec, 26
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = cust,
            invoiceNumber = "INV-0001",
            dateLabel = "01 Dec, 26",
            timeLabel = "10:00 AM",
            totalAmount = 500.0,
            receivedAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "Bill 1"
        )
        // Bill 2: ₹800 on 05 Dec, 26
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = cust,
            invoiceNumber = "INV-0002",
            dateLabel = "05 Dec, 26",
            timeLabel = "11:00 AM",
            totalAmount = 800.0,
            receivedAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "Bill 2"
        )

        // Receive ₹900 with linkedInvoice = null (Auto FIFO) -> Bill 1 cleared (₹500), Bill 2 partial (₹400 paid, ₹400 left)
        val recId = repo.recordPaymentIn(
            party = dao.getPartyById(custId),
            partyNameFallback = cust.name,
            voucherNumber = "REC-0001",
            dateLabel = "06 Dec, 26",
            receivedAmount = 900.0,
            discountAmount = 0.0,
            paymentMode = "UPI / QR",
            linkedInvoice = null,
            remarks = "Part FIFO payment"
        )

        var vouchers = dao.observeVouchersByCompany(0).first()
        var inv1 = vouchers.first { it.voucherNumber == "INV-0001" }
        var inv2 = vouchers.first { it.voucherNumber == "INV-0002" }
        var rec = dao.getVoucherById(recId)!!

        assertEquals("PAID", inv1.status)
        assertEquals(0.0, inv1.remainingBalance, 0.01)
        assertEquals("PARTIAL", inv2.status)
        assertEquals(400.0, inv2.remainingBalance, 0.01)
        assertEquals("INV-0001, INV-0002", rec.linkedDocNo)
        assertTrue(rec.note.contains("INV-0001 (Cleared)"))
        assertTrue(rec.note.contains("INV-0002 (Partial"))
        assertEquals(0.0, rec.remainingBalance, 0.01)
        assertEquals("SETTLED", rec.status)

        val partyAfter1 = dao.getPartyById(custId)!!
        assertEquals(PartyType.RECEIVABLE, partyAfter1.type)
        assertEquals(400.0, partyAfter1.balance, 0.01)

        // Now edit REC-0001 from ₹900 -> ₹1,450:
        // Both Bill 1 (₹500) AND Bill 2 (₹800) clear, leaving ₹150 as unallocated advance!
        repo.recordPaymentIn(
            existingVoucher = rec,
            party = partyAfter1,
            partyNameFallback = cust.name,
            voucherNumber = "REC-0001",
            dateLabel = "06 Dec, 26",
            receivedAmount = 1450.0,
            discountAmount = 0.0,
            paymentMode = "UPI / QR",
            linkedInvoice = null,
            remarks = "Part FIFO payment"
        )

        vouchers = dao.observeVouchersByCompany(0).first()
        inv1 = vouchers.first { it.voucherNumber == "INV-0001" }
        inv2 = vouchers.first { it.voucherNumber == "INV-0002" }
        rec = dao.getVoucherById(recId)!!
        val partyFinal = dao.getPartyById(custId)!!

        assertEquals("PAID", inv1.status)
        assertEquals(0.0, inv1.remainingBalance, 0.01)
        assertEquals("PAID", inv2.status)
        assertEquals(0.0, inv2.remainingBalance, 0.01)
        assertEquals(150.0, rec.remainingBalance, 0.01)
        assertEquals("PARTIAL", rec.status)
        assertEquals("INV-0001, INV-0002", rec.linkedDocNo)
        assertTrue(rec.note.contains("INV-0001 (Cleared)"))
        assertTrue(rec.note.contains("INV-0002 (Cleared)"))
        assertEquals(PartyType.PAYABLE, partyFinal.type)
        assertEquals(150.0, partyFinal.balance, 0.01)
    }

    @Test
    fun paymentOut_autoFifoWithDiscountClearsBill1ThenBill2() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = false))

        val suppId = repo.addParty(
            name = "BHARAT WHOLESALE",
            area = "Siliguri",
            partyGroup = "Suppliers",
            phone = "9830044556",
            balance = 0.0,
            type = PartyType.PAYABLE,
            note = ""
        )
        val supp = dao.getPartyById(suppId)!!

        repo.savePurchaseVoucher(
            party = supp,
            billNumber = "PB-0001",
            dateLabel = "02 Dec, 26",
            timeLabel = "10:00 AM",
            totalAmount = 1000.0,
            paidAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "Supplier Bill 1"
        )
        repo.savePurchaseVoucher(
            party = supp,
            billNumber = "PB-0002",
            dateLabel = "06 Dec, 26",
            timeLabel = "11:00 AM",
            totalAmount = 2000.0,
            paidAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "Supplier Bill 2"
        )

        // Pay ₹1,500 + ₹100 discount = ₹1,600 total settled -> clears PB-0001 (₹1,000) & puts ₹600 on PB-0002 (₹1,400 due)
        val pmtId = repo.recordPaymentOut(
            party = dao.getPartyById(suppId),
            partyNameFallback = supp.name,
            voucherNumber = "PMT-0001",
            dateLabel = "07 Dec, 26",
            paidAmount = 1500.0,
            discountAmount = 100.0,
            paymentMode = "Cash in Hand",
            linkedBill = null,
            remarks = "Bill 1 + part Bill 2"
        )

        val vouchers = dao.observeVouchersByCompany(0).first()
        val pb1 = vouchers.first { it.voucherNumber == "PB-0001" }
        val pb2 = vouchers.first { it.voucherNumber == "PB-0002" }
        val pmt = dao.getVoucherById(pmtId)!!
        val suppAfter = dao.getPartyById(suppId)!!

        assertEquals("PAID", pb1.status)
        assertEquals(0.0, pb1.remainingBalance, 0.01)
        assertEquals("PARTIAL", pb2.status)
        assertEquals(1400.0, pb2.remainingBalance, 0.01)
        assertEquals("PB-0001, PB-0002", pmt.linkedDocNo)
        assertTrue(pmt.note.contains("PB-0001 (Cleared)"))
        assertTrue(pmt.note.contains("PB-0002 (Partial"))
        assertEquals(PartyType.PAYABLE, suppAfter.type)
        assertEquals(1400.0, suppAfter.balance, 0.01)
    }

    @Test
    fun recordPaymentInScreen_displaysFifoOrderOldestFirstAndLiveBillClearing() {
        val customer = PartyEntity(
            id = 5L,
            name = "SHARMA HARDWARE",
            area = "Howrah",
            partyGroup = "Retailers",
            phone = "9831122334",
            balance = 1300.0,
            type = PartyType.RECEIVABLE,
            lastBillLabel = "Last Bill: 05 Dec, 26"
        )
        // Newest bill passed first in list to ensure UI enforces chronological FIFO (Bill 1 = INV-0001)
        val bill2 = VoucherEntity(
            id = 52L,
            partyId = 5L,
            partyName = "SHARMA HARDWARE",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0002",
            dateLabel = "05 Dec, 26",
            isoDate = "2026-12-05",
            amount = 800.0,
            remainingBalance = 800.0,
            status = "UNPAID"
        )
        val bill1 = VoucherEntity(
            id = 51L,
            partyId = 5L,
            partyName = "SHARMA HARDWARE",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0001",
            dateLabel = "01 Dec, 26",
            isoDate = "2026-12-01",
            amount = 500.0,
            remainingBalance = 500.0,
            status = "UNPAID"
        )

        var savedAmount = 0.0
        var savedLinkedInvoice: VoucherEntity? = bill1 // sentinel so we assert null (Auto FIFO) is passed

        composeTestRule.setContent {
            BuildXGstTheme {
                RecordPaymentInScreen(
                    isPaymentOut = false,
                    initialParty = customer,
                    allParties = listOf(customer),
                    allVouchers = listOf(bill2, bill1),
                    availableGroups = listOf("All Party Groups", "Retailers"),
                    onBack = {},
                    onShowFeedback = {},
                    onSavePaymentWithDetails = { _, _, _, received, _, _, linked, _, _, _ ->
                        savedAmount = received
                        savedLinkedInvoice = linked
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // FIFO preview displays INV-0001 in Row 1 and INV-0002 in Row 2
        composeTestRule.onNodeWithTag("payment_fifo_preview_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_fifo_row_1").performScrollTo().assertTextContains("INV-0001", substring = true)
        composeTestRule.onNodeWithTag("payment_fifo_row_2").performScrollTo().assertTextContains("INV-0002", substring = true)

        // Enter ₹900 -> Bill 1 CLEARED, Bill 2 PARTIAL (and NOT a false Advance!)
        composeTestRule.onNodeWithTag("payment_in_amount_field").performScrollTo().performTextReplacement("900")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_fifo_row_1").performScrollTo().assertTextContains("CLEARED", substring = true)
        composeTestRule.onNodeWithTag("payment_fifo_row_2").performScrollTo().assertTextContains("PARTIAL", substring = true)
        composeTestRule.onNodeWithText("1 Cleared").performScrollTo().assertIsDisplayed()

        // Tap Save and confirm Auto FIFO mode (linkedInvoice == null) + ₹900.00 saved
        composeTestRule.onNodeWithTag("payment_in_save_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(900.0, savedAmount, 0.01)
        assertNull("Default FIFO save passes linkedInvoice = null", savedLinkedInvoice)
    }

    @Test
    fun recordPaymentOutScreen_quickBill1AndAllDueChipsPopulateExactFifoPreview() {
        val supplier = PartyEntity(
            id = 7L,
            name = "EASTERN DISTRIBUTORS",
            area = "Durgapur",
            partyGroup = "Suppliers",
            phone = "9832233445",
            balance = 3000.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "Last Bill: 06 Dec, 26"
        )
        val pb2 = VoucherEntity(
            id = 72L,
            partyId = 7L,
            partyName = "EASTERN DISTRIBUTORS",
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0002",
            dateLabel = "06 Dec, 26",
            isoDate = "2026-12-06",
            amount = 2000.0,
            remainingBalance = 2000.0,
            status = "UNPAID"
        )
        val pb1 = VoucherEntity(
            id = 71L,
            partyId = 7L,
            partyName = "EASTERN DISTRIBUTORS",
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0001",
            dateLabel = "02 Dec, 26",
            isoDate = "2026-12-02",
            amount = 1000.0,
            remainingBalance = 1000.0,
            status = "UNPAID"
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                RecordPaymentInScreen(
                    isPaymentOut = true,
                    initialParty = supplier,
                    allParties = listOf(supplier),
                    allVouchers = listOf(pb2, pb1),
                    availableGroups = listOf("All Party Groups", "Suppliers"),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap Bill 1 chip -> clears PB-0001, leaves PB-0002 PENDING
        composeTestRule.onNodeWithTag("payment_quick_bill1_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_fifo_row_1").performScrollTo().assertTextContains("CLEARED", substring = true)
        composeTestRule.onNodeWithTag("payment_fifo_row_2").performScrollTo().assertTextContains("PENDING", substring = true)

        // Tap All Due chip -> clears BOTH PB-0001 and PB-0002
        composeTestRule.onNodeWithTag("payment_quick_full_due_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_fifo_row_1").performScrollTo().assertTextContains("CLEARED", substring = true)
        composeTestRule.onNodeWithTag("payment_fifo_row_2").performScrollTo().assertTextContains("CLEARED", substring = true)
        composeTestRule.onNodeWithText("2 Cleared").performScrollTo().assertIsDisplayed()
    }
}
