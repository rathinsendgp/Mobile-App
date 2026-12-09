package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.domain.WindowsInvoiceMathEngine
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.computeBalanceSheetData
import com.example.ui.screens.reports.computeBillWiseProfitRows
import com.example.ui.screens.reports.computeCashFlowSummary
import com.example.ui.screens.reports.computePartyStatementData
import com.example.ui.screens.reports.computePnlMetrics
import com.example.ui.screens.reports.computeTrialBalanceAccounts
import com.example.ui.screens.reports.gstr1.computeGstr1Data
import com.example.ui.screens.reports.gstr3b.buildGstr3bPortalJson
import com.example.ui.screens.reports.gstr3b.computeGstr3bData
import com.example.ui.screens.reports.gstr9.computeGstr9Data
import org.json.JSONObject
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhaseEReportsParityTest {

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

    private suspend fun buildLiveUiState(): BuildXUiState {
        return BuildXUiState(
            activeCompany = CompanyProfile(
                id = 0,
                name = "Fresh Trading Co",
                email = "accounts@fresh.in",
                phone = "9830000001",
                gstin = "19AABCF1234D1Z5",
                state = "West Bengal (19)",
                bankAccounts = emptyList()
            ),
            parties = repo.parties.first(),
            vouchers = repo.vouchers.first(),
            stockItems = repo.stockItems.first(),
            voucherLineItems = repo.voucherLineItems.first(),
            stockMovements = repo.stockMovements.first(),
            journalVouchers = repo.journalVouchers.first(),
            journalLines = repo.journalLines.first(),
            expenses = repo.expenses.first(),
            incomes = repo.incomes.first(),
            contraVouchers = repo.contraVouchers.first(),
            bankAccounts = repo.bankAccounts.first()
        )
    }

    @Test
    fun accountingAndGstReportsMatchAuthoritativeDataWithZeroSyntheticDrift() = runBlocking {
        val dao = db.buildXDao()

        // 1. Create Customer (West Bengal, opening balance 1000 Dr) & Supplier (Maharashtra -> Inter-State IGST)
        val custId = repo.addParty(
            name = "Bengal Retail Mart",
            area = "Durgapur",
            partyGroup = "Customers",
            phone = "9830011111",
            balance = 1000.0,
            type = PartyType.RECEIVABLE,
            note = "Opening Dr",
            gstin = "19AABCB1111C1Z1",
            state = "West Bengal",
            stateCode = "19"
        )
        val suppId = repo.addParty(
            name = "Mumbai Steel Corp",
            area = "Mumbai",
            partyGroup = "Suppliers",
            phone = "9820022222",
            balance = 0.0,
            type = PartyType.SETTLED,
            note = "",
            gstin = "27AABCM2222D1Z2",
            state = "Maharashtra",
            stateCode = "27",
            partyRole = "SUPPLIER"
        )

        // 2. Create Stock Item (Opening 10 @ purchase cost 500, sale 1000, HSN 7214, 18% GST)
        val itemId = repo.addStockItem(
            name = "TMT Steel Bar 12mm",
            hsnCode = "7214",
            unit = "PCS",
            quantity = 10,
            stockQuantity = 10.0,
            salePrice = 1000.0,
            purchasePrice = 500.0,
            gstRate = 18
        )

        val cust = dao.getPartyById(custId)!!
        val supp = dao.getPartyById(suppId)!!
        val item = dao.getStockItemById(itemId)!!

        // 3. Purchase 5 pcs @ 500 = 2500 taxable + 450 IGST (27 vs 19) = 2950 total, paid 950 via Bank
        repo.savePurchaseVoucher(
            party = supp,
            billNumber = "",
            dateLabel = "15 Nov, 26",
            timeLabel = "10:00 AM",
            totalAmount = 0.0,
            paidAmount = 950.0,
            gstPercent = 18,
            paymentType = "UPI",
            notes = "Steel inward",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = "7214",
                    unit = "PCS",
                    qty = 5.0,
                    rate = 500.0,
                    gstRate = 18.0
                )
            )
        )

        // 4. Sale 4 pcs @ 1000 = 4000 taxable + 360 CGST + 360 SGST = 4720 total, paid 1720 Cash
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = cust,
            invoiceNumber = "",
            dateLabel = "16 Nov, 26",
            timeLabel = "11:00 AM",
            totalAmount = 0.0,
            receivedAmount = 1720.0,
            gstPercent = 18,
            paymentType = "CASH",
            notes = "Steel outward",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = "7214",
                    unit = "PCS",
                    qty = 4.0,
                    rate = 1000.0,
                    gstRate = 18.0
                )
            )
        )

        // 5. Credit Note (Sales Return) 1 pc @ 1000 = 1000 taxable + 90 CGST + 90 SGST = 1180 total
        repo.saveSalesDoc(
            mode = SalesDocMode.CREDIT_NOTE,
            existingVoucher = null,
            party = dao.getPartyById(custId)!!,
            docNumber = "",
            dateLabel = "17 Nov, 26",
            timeLabel = "12:00 PM",
            totalAmount = 0.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "",
            notes = "Returned 1 damaged bar",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemId = item.id,
                    itemName = item.name,
                    hsnCode = "7214",
                    unit = "PCS",
                    qty = 1.0,
                    rate = 1000.0,
                    gstRate = 18.0
                )
            )
        )

        // 6. Business Expense: Shop Rent 500 Cash
        repo.recordExpense(
            category = "Shop Rent",
            amount = 500.0,
            dateLabel = "18 Nov, 26",
            paymentMode = "CASH",
            notes = "Monthly Rent"
        )

        val state = buildLiveUiState()
        val filter = ReportFilterState(periodPreset = "All Time")

        // A. Trial Balance MUST balance to 0.00 difference (Dr === Cr) and have zero +12,500 cash!
        val tbAccounts = computeTrialBalanceAccounts(state, filter)
        val tbDr = tbAccounts.sumOf { it.debitAmount }
        val tbCr = tbAccounts.sumOf { it.creditAmount }
        assertTrue("Trial Balance must have accounts", tbAccounts.isNotEmpty())
        assertEquals("Trial Balance Dr must equal Cr", tbDr, tbCr, 0.01)

        val cashAcc = tbAccounts.first { it.name == "Cash Account" }
        // Cash = +1720 (Sale cash) - 500 (Rent cash) = 1220.00 (NOT 13,720!)
        assertEquals(1220.0, cashAcc.debitAmount, 0.01)

        // B. Cash Flow MUST start at 0.00 opening (NOT 25,000!)
        val cf = computeCashFlowSummary(state, filter)
        assertEquals(0.0, cf.openingBalance, 0.01)
        assertEquals(1720.0, cf.cashIn, 0.01)
        assertEquals(500.0, cf.cashOut, 0.01)

        // C. Profit & Loss MUST match exact taxable & real stock & real expenses
        // Opening Stock: 10 * 500 = 5000
        // Closing Stock: (10 + 5 - 4 + 1) = 12 * 500 = 6000 -> netStockImpact = +1000
        // Net Taxable Sales = 4000 - 1000 = 3000; Net Taxable Purchases = 2500
        // Gross Profit = 3000 - 2500 + 1000 = 1500; Operating Expense = 500 -> Net Profit = 1000!
        val pnl = computePnlMetrics(state, filter)
        assertEquals(5000.0, pnl.openingStock, 0.01)
        assertEquals(6000.0, pnl.closingStock, 0.01)
        assertEquals(1500.0, pnl.grossProfit, 0.01)
        assertEquals(500.0, pnl.directOperatingCosts, 0.01)
        assertEquals(1000.0, pnl.netProfit, 0.01)

        // D. Balance Sheet MUST have real zero-plug cash
        val bs = computeBalanceSheetData(state, filter)
        assertEquals(1220.0, bs.cashInHand, 0.01)
        assertEquals(6000.0, bs.closingStock, 0.01)

        // E. Party Statement MUST include opening (1000 Dr) + Sale (4720 Dr) - Cash Receipt (1720 Cr) - CN (1180 Cr) = 2820 Dr
        val stmt = computePartyStatementData(state, filter.copy(partyName = "BENGAL RETAIL MART"))
        assertEquals(1000.0, stmt.openingNet, 0.01)
        assertEquals(4720.0, stmt.totalDebit, 0.01)
        assertEquals(2900.0, stmt.totalCredit, 0.01)
        assertEquals(2820.0, stmt.closingNet, 0.01)

        // F. Bill-Wise Profit MUST use exact item purchasePrice (4 * 500 = 2000 COGS -> 2000 Profit, 50% Margin)
        val billProfit = computeBillWiseProfitRows(state, filter)
        assertEquals(1, billProfit.size)
        assertEquals(4000.0, billProfit.first().taxableSales, 0.01)
        assertEquals(2000.0, billProfit.first().costOfGoods, 0.01)
        assertEquals(2000.0, billProfit.first().profitAmount, 0.01)
        assertEquals(50.0, billProfit.first().marginPercent, 0.01)

        // G. GSTR-1 Table 12 HSN Summary MUST use exact stored VoucherLineItemEntity (HSN 7214, qty 4, taxable 4000, CGST 360, SGST 360)
        val gstr1 = computeGstr1Data(state, "FY 2026-27", "November 2026")
        assertEquals(1, gstr1.hsnRows.size)
        val hsnRow = gstr1.hsnRows.first()
        assertEquals("7214", hsnRow.hsnCode)
        assertEquals(4.0, hsnRow.quantity, 0.01)
        assertEquals(4000.0, hsnRow.taxableValue, 0.01)
        assertEquals(360.0, hsnRow.cgst, 0.01)
        assertEquals(360.0, hsnRow.sgst, 0.01)

        // H. GSTR-3B MUST net Credit Note against Outward Tax and apply Section 49 IGST ITC set-off!
        // Outward: Sale (4000 taxable, 360 CGST, 360 SGST) - CN (1000 taxable, 90 CGST, 90 SGST) = 3000 taxable, 270 CGST, 270 SGST
        // Inward ITC: Purchase (450 IGST) -> Set-off: 270 IGST used against CGST, 180 IGST used against SGST -> Cash payable = 90 SGST!
        val gstr3b = computeGstr3bData(state, "FY 2026-27", "November 2026")
        assertEquals(3000.0, gstr3b.outTaxableBase, 0.01)
        assertEquals(270.0, gstr3b.outCgst, 0.01)
        assertEquals(270.0, gstr3b.outSgst, 0.01)
        assertEquals(450.0, gstr3b.itcAvailIgst, 0.01)
        assertEquals(450.0, gstr3b.itcUsedIgst, 0.01)
        assertEquals(0.0, gstr3b.cashCgst, 0.01)
        assertEquals(90.0, gstr3b.cashSgst, 0.01)
        assertTrue(abs(gstr3b.netCashPayable - 90.0) < 0.01)
        assertEquals(450.0, gstr3b.netItcAvailable, 0.01)

        // I. GSTR-9 Table 4N must match GSTR-3B outward (Credit Notes deducted, Debit Notes NOT added to outward)
        val gstr9 = computeGstr9Data(state, "FY 2026-27", "Full Year (Consolidated)")
        assertEquals(3000.0, gstr9.net4NTaxable, 0.01)
        assertEquals(270.0, gstr9.net4NCgst, 0.01)
        assertEquals(270.0, gstr9.net4NSgst, 0.01)
        assertEquals(450.0, gstr9.totalItcAvailed, 0.01)

        // J. GSTR-3B Portal JSON must emit dynamic ret_period and non-zero isup_rev when RCM purchase exists
        val rcmSupp = dao.getPartyById(suppId)!!
        repo.savePurchaseVoucher(
            existingVoucher = null,
            party = rcmSupp,
            partyNameFallback = rcmSupp.name,
            billNumber = "PB-RCM-1",
            dateLabel = "20 Nov, 26",
            timeLabel = "01:00 PM",
            totalAmount = 0.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "RCM Legal Services",
            isRcm = true,
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "Legal Advisory",
                    hsnCode = "9982",
                    unit = "NOS",
                    qty = 1.0,
                    rate = 1000.0,
                    gstRate = 18.0
                )
            )
        )
        // Blocked Sec 17(5) purchase must NOT be double-subtracted from netItcAvailable
        repo.savePurchaseVoucher(
            existingVoucher = null,
            party = rcmSupp,
            partyNameFallback = rcmSupp.name,
            billNumber = "PB-BLK-1",
            dateLabel = "21 Nov, 26",
            timeLabel = "02:00 PM",
            totalAmount = 0.0,
            paidAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Sec 17(5) Blocked Catering",
            lineItems = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "Staff Catering",
                    hsnCode = "9963",
                    unit = "NOS",
                    qty = 1.0,
                    rate = 1000.0,
                    gstRate = 18.0
                )
            )
        )
        val stateWithRcm = buildLiveUiState()
        val gstr3bRcm = computeGstr3bData(stateWithRcm, "FY 2026-27", "November 2026")
        assertEquals(1000.0, gstr3bRcm.inwardRcmBase, 0.01)
        assertEquals(180.0, gstr3bRcm.inwardRcmIgst, 0.01)
        assertEquals(180.0, gstr3bRcm.itcReversedTotal, 0.01)
        // Eligible ITC = 450 (normal) + 180 (RCM) = 630; blocked 180 is NOT double-subtracted!
        assertEquals(630.0, gstr3bRcm.netItcAvailable, 0.01)
        // Cash payable must include RCM 180 IGST (Sec 49(4): RCM cannot be paid via ITC)
        assertEquals(180.0, gstr3bRcm.cashIgst, 0.01)

        val portalJson = JSONObject(buildGstr3bPortalJson(gstr3bRcm))
        assertEquals("112026", portalJson.getString("ret_period"))
        assertEquals(1000.0, portalJson.getJSONObject("sup_details").getJSONObject("isup_rev").getDouble("txval"), 0.01)
        assertEquals(180.0, portalJson.getJSONObject("sup_details").getJSONObject("isup_rev").getDouble("iamt"), 0.01)
    }
}
