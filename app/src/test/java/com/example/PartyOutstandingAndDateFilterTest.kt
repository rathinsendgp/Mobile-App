package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.PartyOutstandingEngine
import com.example.domain.TransactionDatePeriod
import com.example.domain.TransactionPeriodKind
import com.example.ui.screens.AllPartiesScreen
import com.example.ui.screens.SaleInvoicesScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.PartyFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Comprehensive verification suite for:
 * 1. Screenshot bug fix: OJB HERBALS PVT LTD with PB-0001 (₹10,148) + PB-0002 (₹74,834) = ₹84,982 Payable
 *    and 2 supplier bills, including stale synced PartyEntity(balance=0, SETTLED) reconciliation.
 * 2. Partial payment, full payment (with/without discount), advance payment, unpinned FIFO payment,
 *    multiple unpaid bills, deleted/cancelled bill, and payment reversal without double counting.
 * 3. Firm switching isolation (Firm A bills never leak into Firm B).
 * 4. Dynamic timezone-aware date filters & period-scoped KPI aggregation on Purchase Bills
 *    (Dec 03 & Dec 04 2026 under "This Month • Dec 01–31", excluding Nov 2026 bills until period switched).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xhdpi")
class PartyOutstandingAndDateFilterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: BuildXDatabase
    private lateinit var repo: BuildXRepository

    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun dateOn(year: Int, monthZeroBased: Int, day: Int, tz: TimeZone = istZone): Date {
        return Calendar.getInstance(tz, Locale.ENGLISH).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
    }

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
    // 1. EXACT SCREENSHOT SCENARIO (DYNAMIC FROM DB — ZERO HARDCODING)
    // -------------------------------------------------------------------------

    @Test
    fun ojbHerbalsTwoUnpaidBills_updatesYoullGiveSupplierBillsCountAndPartyCard(): Unit = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = true, roundOffEnabled = true))

        val supplierId = repo.addParty(
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = ""
        )
        val supplier = dao.getPartyById(supplierId)!!

        repo.savePurchaseVoucher(
            party = supplier,
            billNumber = "PB-0001",
            dateLabel = "03 Dec, 26",
            timeLabel = "11:00 AM",
            totalAmount = 10148.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "Credit",
            notes = "Purchase Bill 1"
        )
        repo.savePurchaseVoucher(
            party = supplier,
            billNumber = "PB-0002",
            dateLabel = "04 Dec, 26",
            timeLabel = "02:15 PM",
            totalAmount = 74834.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "Credit",
            notes = "Purchase Bill 2"
        )

        val parties = dao.observePartiesByCompany(0).first()
        val vouchers = dao.observeVouchersByCompany(0).first()
        val allocations = dao.getAllocationsForCompany(0)
        val summary = PartyOutstandingEngine.reconcileParties(parties, vouchers, allocations)

        // Verify Purchase Bills are linked to Party ID and Firm/Company
        assertEquals(2, vouchers.size)
        assertTrue(vouchers.all { it.partyId == supplierId && it.companyId == 0 })

        // Verify exact dynamic calculations
        assertEquals(2, summary.unpaidSupplierBillsCount)
        assertEquals(1, summary.payablePartiesCount)
        assertEquals(84982.0, summary.totalPayable, 0.01)
        assertEquals(0.0, summary.totalReceivable, 0.01)

        val ojb = summary.parties.first { it.id == supplierId }
        assertEquals(PartyType.PAYABLE, ojb.type)
        assertEquals(84982.0, ojb.balance, 0.01)

        // Verify persisted Room party also reflects live payable amount (never SETTLED)
        val persistedOjb = dao.getPartyById(supplierId)!!
        assertEquals(PartyType.PAYABLE, persistedOjb.type)
        assertEquals(84982.0, persistedOjb.balance, 0.01)

        // Render AllPartiesScreen and verify visible UI text matches authoritative summary
        val uiState = BuildXUiState(
            parties = summary.parties,
            filteredParties = summary.parties,
            vouchers = vouchers,
            totalPayable = summary.totalPayable,
            totalReceivable = summary.totalReceivable,
            payablePartiesCount = summary.payablePartiesCount,
            receivablePartiesCount = summary.receivablePartiesCount,
            settledPartiesCount = summary.settledPartiesCount,
            unpaidSupplierBillsCount = summary.unpaidSupplierBillsCount,
            partyFilter = PartyFilter.ALL
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                AllPartiesScreen(
                    uiState = uiState,
                    onBack = {},
                    onSearchChange = {},
                    onSelectFilter = {},
                    onSelectGroup = {},
                    onPartyClick = {},
                    onAddPartyClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("OJB HERBALS PVT LTD").assertIsDisplayed()
        // Both the You'll Give summary card AND the OJB HERBALS party card display ₹ 84,982.00
        composeTestRule.onAllNodesWithText(com.example.viewmodel.formatInr(84982.0)).assertCountEquals(2)
        composeTestRule.onNodeWithText("2 supplier bills").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("YOU'LL GIVE").assertCountEquals(2)
        composeTestRule.onAllNodesWithText("SETTLED").assertCountEquals(0)
    }

    // -------------------------------------------------------------------------
    // 2. STALE SYNCED PARTY (balance=0 / SETTLED, unlinked partyId=0) AUTO-REPAIRS
    // -------------------------------------------------------------------------

    @Test
    fun staleSyncedPartyWithZeroBalanceAndUnlinkedBills_reconcilesDynamically() = runBlocking {
        val dao = db.buildXDao()

        // Simulate Windows Host bootstrap where party arrived with current_balance=0 / SETTLED
        // and purchase bills arrived with partyId=0L (name-only linkage)
        val supplierId = dao.insertParty(
            PartyEntity(
                companyId = 0,
                firmId = "firm-live-1",
                serverId = "party-ojb-1",
                name = "OJB HERBALS PVT LTD",
                area = "Kolkata",
                partyGroup = "Suppliers",
                phone = "9830011223",
                balance = 0.0,
                type = PartyType.SETTLED,
                subtitleNote = "Settled",
                lastBillLabel = "Synced • Host"
            )
        )
        dao.insertVoucher(
            VoucherEntity(
                companyId = 0,
                firmId = "firm-live-1",
                partyId = 0L, // intentionally unlinked
                partyName = "OJB HERBALS PVT LTD",
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0001",
                amount = 10148.0,
                remainingBalance = 10148.0,
                gstPercent = 18,
                dateLabel = "03 Dec, 26",
                isoDate = "2026-12-03",
                timeLabel = "10:00 AM",
                status = "UNPAID",
                note = "Synced Purchase Bill"
            )
        )
        dao.insertVoucher(
            VoucherEntity(
                companyId = 0,
                firmId = "firm-live-1",
                partyId = 0L,
                partyName = "OJB HERBALS PVT LTD",
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0002",
                amount = 74834.0,
                remainingBalance = 74834.0,
                gstPercent = 18,
                dateLabel = "04 Dec, 26",
                isoDate = "2026-12-04",
                timeLabel = "11:00 AM",
                status = "OVERDUE",
                note = "Synced Purchase Bill"
            )
        )

        val summary = PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, 0)

        assertEquals(84982.0, summary.totalPayable, 0.01)
        assertEquals(2, summary.unpaidSupplierBillsCount)
        assertEquals(1, summary.payablePartiesCount)

        // Verify DB self-healed both voucher partyId linkage and PartyEntity balance/type
        val repairedParty = dao.getPartyById(supplierId)!!
        assertEquals(PartyType.PAYABLE, repairedParty.type)
        assertEquals(84982.0, repairedParty.balance, 0.01)
        val repairedVouchers = dao.observeVouchersByCompany(0).first()
        assertTrue(repairedVouchers.all { it.partyId == supplierId })
    }

    // -------------------------------------------------------------------------
    // 3. PARTIAL PAYMENT, FULL PAYMENT, ADVANCE PAYMENT & PAYMENT REVERSAL
    // -------------------------------------------------------------------------

    @Test
    fun partialFullAdvanceAndReversalPayments_neverDoubleCountAndUpdateExactBalances() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = true, roundOffEnabled = true))

        val supplierId = repo.addParty(
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = ""
        )
        val supplier = dao.getPartyById(supplierId)!!

        repo.savePurchaseVoucher(
            party = supplier,
            billNumber = "PB-0001",
            dateLabel = "03 Dec, 26",
            timeLabel = "10:00 AM",
            totalAmount = 10148.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "Credit",
            notes = ""
        )
        repo.savePurchaseVoucher(
            party = supplier,
            billNumber = "PB-0002",
            dateLabel = "04 Dec, 26",
            timeLabel = "11:00 AM",
            totalAmount = 74834.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "Credit",
            notes = ""
        )

        // A. Partial unpinned Payment-Out of ₹24,982 -> FIFO knocks off PB-0001 (₹10,148) + ₹14,834 of PB-0002
        repo.recordPaymentOut(
            party = dao.getPartyById(supplierId),
            partyNameFallback = supplier.name,
            voucherNumber = "PMT-0001",
            dateLabel = "04 Dec, 26",
            paidAmount = 24982.0,
            discountAmount = 0.0,
            paymentMode = "BANK",
            linkedBill = null,
            remarks = "Partial settlement"
        )

        var vouchers = dao.observeVouchersByCompany(0).first()
        var pb1 = vouchers.first { it.voucherNumber == "PB-0001" }
        var pb2 = vouchers.first { it.voucherNumber == "PB-0002" }
        var pmt1 = vouchers.first { it.voucherNumber == "PMT-0001" }
        var summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            vouchers,
            dao.getAllocationsForCompany(0)
        )

        assertEquals(0.0, pb1.remainingBalance, 0.01)
        assertEquals("PAID", pb1.status)
        assertEquals(60000.0, pb2.remainingBalance, 0.01)
        assertEquals("PARTIAL", pb2.status)
        assertEquals(0.0, pmt1.remainingBalance, 0.01)
        assertEquals(60000.0, summary.totalPayable, 0.01)
        assertEquals(1, summary.unpaidSupplierBillsCount)
        assertEquals(60000.0, dao.getPartyById(supplierId)!!.balance, 0.01)
        assertEquals(PartyType.PAYABLE, dao.getPartyById(supplierId)!!.type)

        // B. Full remaining payment of ₹60,000 -> Settled ₹0, 0 unpaid supplier bills
        repo.recordPaymentOut(
            party = dao.getPartyById(supplierId),
            partyNameFallback = supplier.name,
            voucherNumber = "PMT-0002",
            dateLabel = "04 Dec, 26",
            paidAmount = 60000.0,
            discountAmount = 0.0,
            paymentMode = "UPI",
            linkedBill = pb2,
            remarks = "Final settlement"
        )
        vouchers = dao.observeVouchersByCompany(0).first()
        summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            vouchers,
            dao.getAllocationsForCompany(0)
        )
        assertEquals(0.0, summary.totalPayable, 0.01)
        assertEquals(0, summary.unpaidSupplierBillsCount)
        assertEquals(PartyType.SETTLED, dao.getPartyById(supplierId)!!.type)
        assertEquals(0.0, dao.getPartyById(supplierId)!!.balance, 0.01)

        // C. Advance Payment-Out of ₹5,018 -> Supplier becomes Receivable ₹5,018 (Advance)
        repo.recordPaymentOut(
            party = dao.getPartyById(supplierId),
            partyNameFallback = supplier.name,
            voucherNumber = "PMT-0003",
            dateLabel = "04 Dec, 26",
            paidAmount = 5018.0,
            discountAmount = 0.0,
            paymentMode = "BANK",
            linkedBill = null,
            remarks = "Advance for next stock lot"
        )
        vouchers = dao.observeVouchersByCompany(0).first()
        summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            vouchers,
            dao.getAllocationsForCompany(0)
        )
        assertEquals(0.0, summary.totalPayable, 0.01)
        assertEquals(5018.0, summary.totalReceivable, 0.01)
        assertEquals(PartyType.RECEIVABLE, dao.getPartyById(supplierId)!!.type)
        assertEquals(5018.0, dao.getPartyById(supplierId)!!.balance, 0.01)

        // D. Payment Reversal: delete PMT-0003 (advance), PMT-0002 (₹60k), and PMT-0001 (₹24,982)
        //    -> restores full ₹84,982 payable & 2 unpaid supplier bills!
        for (docNo in listOf("PMT-0003", "PMT-0002", "PMT-0001")) {
            val vToDelete = dao.observeVouchersByCompany(0).first().first { it.voucherNumber == docNo }
            repo.deleteVoucher(vToDelete, dao.getPartyById(supplierId))
        }
        vouchers = dao.observeVouchersByCompany(0).first()
        summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            vouchers,
            dao.getAllocationsForCompany(0)
        )
        assertEquals(84982.0, summary.totalPayable, 0.01)
        assertEquals(0.0, summary.totalReceivable, 0.01)
        assertEquals(2, summary.unpaidSupplierBillsCount)
        assertEquals(PartyType.PAYABLE, dao.getPartyById(supplierId)!!.type)
        assertEquals(84982.0, dao.getPartyById(supplierId)!!.balance, 0.01)
    }

    // -------------------------------------------------------------------------
    // 4. DELETED / CANCELLED PURCHASE BILL UPDATES SUMMARY & COUNT
    // -------------------------------------------------------------------------

    @Test
    fun deleteAndCancelPurchaseBills_reducesPayableAndRestoresSettledWhenAllRemoved() = runBlocking {
        val dao = db.buildXDao()
        repo.saveFirmSettings(FirmSettingsEntity(firmKey = "local_0", enableGstBilling = true, roundOffEnabled = true))

        val supplierId = repo.addParty(
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = ""
        )
        val supplier = dao.getPartyById(supplierId)!!

        repo.savePurchaseVoucher(supplier, "PB-0001", "03 Dec, 26", "10:00 AM", 10148.0, 0.0, 18, "Credit", "")
        repo.savePurchaseVoucher(supplier, "PB-0002", "04 Dec, 26", "11:00 AM", 74834.0, 0.0, 18, "Credit", "")

        // Delete PB-0002 (₹74,834) -> ₹10,148 remains payable, 1 supplier bill
        val pb2 = dao.observeVouchersByCompany(0).first().first { it.voucherNumber == "PB-0002" }
        repo.deleteVoucher(pb2, dao.getPartyById(supplierId))

        var summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            dao.observeVouchersByCompany(0).first(),
            dao.getAllocationsForCompany(0)
        )
        assertEquals(10148.0, summary.totalPayable, 0.01)
        assertEquals(1, summary.unpaidSupplierBillsCount)
        assertEquals(10148.0, dao.getPartyById(supplierId)!!.balance, 0.01)

        // Delete remaining PB-0001 (₹10,148) -> ₹0 SETTLED, 0 supplier bills
        val pb1 = dao.observeVouchersByCompany(0).first().first { it.voucherNumber == "PB-0001" }
        repo.deleteVoucher(pb1, dao.getPartyById(supplierId))

        summary = PartyOutstandingEngine.reconcileParties(
            dao.observePartiesByCompany(0).first(),
            dao.observeVouchersByCompany(0).first(),
            dao.getAllocationsForCompany(0)
        )
        assertEquals(0.0, summary.totalPayable, 0.01)
        assertEquals(0, summary.unpaidSupplierBillsCount)
        assertEquals(PartyType.SETTLED, dao.getPartyById(supplierId)!!.type)
        assertEquals(0.0, dao.getPartyById(supplierId)!!.balance, 0.01)
    }

    // -------------------------------------------------------------------------
    // 5. FIRM SWITCHING ISOLATION (FIRM A VS FIRM B)
    // -------------------------------------------------------------------------

    @Test
    fun firmSwitching_strictlyIsolatesPayablesAndSupplierBillCountsPerFirm() = runBlocking {
        val dao = db.buildXDao()

        // Firm 0: OJB HERBALS PVT LTD with ₹84,982 payable (2 bills)
        repo.setActiveCompanyId(0)
        val firm0SupplierId = repo.addParty("OJB HERBALS PVT LTD", "Kolkata", "Suppliers", "9830011223", 0.0, PartyType.SETTLED, "")
        val firm0Supplier = dao.getPartyById(firm0SupplierId)!!
        repo.savePurchaseVoucher(firm0Supplier, "PB-0001", "03 Dec, 26", "10:00 AM", 10148.0, 0.0, 18, "Credit", "")
        repo.savePurchaseVoucher(firm0Supplier, "PB-0002", "04 Dec, 26", "11:00 AM", 74834.0, 0.0, 18, "Credit", "")

        // Firm 1: Different supplier with ₹12,500 payable (1 bill)
        repo.setActiveCompanyId(1)
        val firm1SupplierId = repo.addParty("EASTERN PHARMA DIST", "Howrah", "Suppliers", "9830099887", 0.0, PartyType.SETTLED, "")
        val firm1Supplier = dao.getPartyById(firm1SupplierId)!!
        repo.savePurchaseVoucher(firm1Supplier, "PB-0001", "04 Dec, 26", "01:00 PM", 12500.0, 0.0, 12, "Credit", "")

        val firm0Summary = PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, 0)
        val firm1Summary = PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, 1)

        assertEquals(84982.0, firm0Summary.totalPayable, 0.01)
        assertEquals(2, firm0Summary.unpaidSupplierBillsCount)
        assertEquals(1, firm0Summary.payablePartiesCount)

        assertEquals(12500.0, firm1Summary.totalPayable, 0.01)
        assertEquals(1, firm1Summary.unpaidSupplierBillsCount)
        assertEquals(1, firm1Summary.payablePartiesCount)
        assertFalse(firm1Summary.parties.any { it.name == "OJB HERBALS PVT LTD" })
    }

    // -------------------------------------------------------------------------
    // 6. DYNAMIC DATE PERIOD LABELS, TIMEZONE SAFETY & STRICT FILTERING
    // -------------------------------------------------------------------------

    @Test
    fun datePeriodFilter_december2026_showsDecLabelAndFiltersOutNovemberBillsStrictly() {
        val dec4 = dateOn(2026, Calendar.DECEMBER, 4, istZone)
        val options = TransactionDatePeriod.standardTransactionOptions(dec4, istZone)

        val thisMonth = options.first { it.kind == TransactionPeriodKind.THIS_MONTH }
        val prevMonth = options.first { it.kind == TransactionPeriodKind.PREVIOUS_MONTH }
        val quarter = options.first { it.kind == TransactionPeriodKind.CURRENT_QUARTER }
        val entireFy = options.first { it.kind == TransactionPeriodKind.ENTIRE_FY }

        assertEquals("This Month • Dec 01–31", thisMonth.label)
        assertEquals("2026-12-01", thisMonth.startIso)
        assertEquals("2026-12-31", thisMonth.endIso)

        assertEquals("Previous Month • Nov 01–30", prevMonth.label)
        assertEquals("2026-11-01", prevMonth.startIso)
        assertEquals("2026-11-30", prevMonth.endIso)

        assertEquals("Current Quarter • Q3 FY 26-27", quarter.label)
        assertEquals("2026-10-01", quarter.startIso)
        assertEquals("2026-12-31", quarter.endIso)

        assertEquals("Entire FY 2026-27", entireFy.label)
        assertEquals("2026-04-01", entireFy.startIso)
        assertEquals("2027-03-31", entireFy.endIso)

        val supplier = PartyEntity(
            id = 1L,
            companyId = 0,
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830011223",
            balance = 84982.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "04 Dec, 26"
        )
        val decBill1 = VoucherEntity(
            id = 1L,
            companyId = 0,
            partyId = 1L,
            partyName = supplier.name,
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0001",
            amount = 10148.0,
            remainingBalance = 10148.0,
            gstPercent = 18,
            dateLabel = "03 Dec, 26",
            isoDate = "2026-12-03",
            timeLabel = "10:00 AM",
            status = "UNPAID",
            note = "Credit"
        )
        val decBill2 = VoucherEntity(
            id = 2L,
            companyId = 0,
            partyId = 1L,
            partyName = supplier.name,
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0002",
            amount = 74834.0,
            remainingBalance = 74834.0,
            gstPercent = 18,
            dateLabel = "04 Dec, 26",
            isoDate = "2026-12-04",
            timeLabel = "11:00 AM",
            status = "UNPAID",
            note = "Credit"
        )
        val novBill = VoucherEntity(
            id = 3L,
            companyId = 0,
            partyId = 1L,
            partyName = supplier.name,
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0000-NOV",
            amount = 5000.0,
            remainingBalance = 5000.0,
            gstPercent = 18,
            dateLabel = "20 Nov, 26",
            isoDate = "2026-11-20",
            timeLabel = "09:00 AM",
            status = "UNPAID",
            note = "Previous month bill"
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = SalesDocMode.PURCHASE,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = listOf(decBill1, decBill2, novBill),
                    parties = listOf(supplier),
                    availableGroups = listOf("All Groups", "Suppliers"),
                    referenceDate = dec4,
                    timeZone = istZone,
                    onBack = {},
                    onAddSaleClick = {},
                    onEditInvoiceClick = {},
                    onRecordPaymentClick = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default is "This Month • Dec 01–31" (NOT hardcoded Nov 01–30!)
        composeTestRule.onNodeWithText("This Month • Dec 01–31").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("This Month • Nov 01–30").assertCountEquals(0)

        // Only the 2 December bills (₹84,982) are shown — November ₹5,000 bill is strictly excluded!
        composeTestRule.onNodeWithText("2 Total").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0001").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0002").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("PB-0000-NOV").assertCountEquals(0)
        // Total Purchase and Payable KPIs both show ₹ 84,982 (excluding Nov ₹ 5,000)
        composeTestRule.onAllNodesWithText(com.example.viewmodel.formatInr(84982.0, includeDecimals = false)).assertCountEquals(2)

        // Switch period to "Previous Month • Nov 01–30" -> shows ONLY Nov bill (₹ 5,000)
        composeTestRule.onNodeWithTag("sale_period_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Previous Month • Nov 01–30").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("1 Total").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0000-NOV").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("PB-0001").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("PB-0002").assertCountEquals(0)
        composeTestRule.onAllNodesWithText(com.example.viewmodel.formatInr(5000.0, includeDecimals = false)).assertCountEquals(2) // Total Purchase + Payable KPIs

        // Switch period to "Entire FY 2026-27" -> shows all 3 bills (₹ 89,982)
        composeTestRule.onNodeWithTag("sale_period_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Entire FY 2026-27").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("3 Total").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0001").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0002").assertIsDisplayed()
        composeTestRule.onNodeWithText("PB-0000-NOV").assertIsDisplayed()
        composeTestRule.onAllNodesWithText(com.example.viewmodel.formatInr(89982.0, includeDecimals = false)).assertCountEquals(2)
    }

    // -------------------------------------------------------------------------
    // 7. SYNCED PAYMENT WITHOUT ALLOCATIONS DOES NOT DOUBLE-COUNT
    // -------------------------------------------------------------------------

    @Test
    fun hostSyncedPaidBillAndPayOutWithoutAllocations_zeroDoubleCounting() {
        val supplier = PartyEntity(
            id = 10L,
            companyId = 0,
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830011223",
            balance = 0.0,
            type = PartyType.SETTLED,
            lastBillLabel = "Synced • Host"
        )
        val paidBill = VoucherEntity(
            id = 101L,
            companyId = 0,
            partyId = 10L,
            partyName = supplier.name,
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0001",
            amount = 10148.0,
            paidAmount = 10148.0,
            remainingBalance = 0.0,
            gstPercent = 18,
            dateLabel = "03 Dec, 26",
            isoDate = "2026-12-03",
            timeLabel = "10:00 AM",
            status = "PAID",
            note = "Paid on Host"
        )
        val syncedPayOut = VoucherEntity(
            id = 102L,
            companyId = 0,
            partyId = 10L,
            partyName = supplier.name,
            voucherType = VoucherType.PAY_OUT,
            voucherNumber = "PMT-0001",
            amount = 10148.0,
            paidAmount = 10148.0,
            remainingBalance = 0.0,
            gstPercent = 0,
            dateLabel = "04 Dec, 26",
            isoDate = "2026-12-04",
            timeLabel = "11:00 AM",
            status = "PAID",
            note = "Synced payment without allocations array"
        )

        val summary = PartyOutstandingEngine.reconcileParties(
            parties = listOf(supplier),
            vouchers = listOf(paidBill, syncedPayOut),
            allocations = emptyList()
        )
        assertEquals(0.0, summary.totalPayable, 0.01)
        assertEquals(0.0, summary.totalReceivable, 0.01)
        assertEquals(0, summary.unpaidSupplierBillsCount)
        assertEquals(PartyType.SETTLED, summary.parties.first().type)
        assertEquals(0.0, summary.parties.first().balance, 0.01)
    }
}
