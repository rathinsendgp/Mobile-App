package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.ExpenseEntity
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.LoyaltyTransactionEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.AndroidRbacGuard
import com.example.domain.PartyOutstandingEngine
import com.example.domain.WindowsAccountingGuard
import com.example.domain.WindowsDoubleEntryEngine
import com.example.domain.WindowsInvoiceMathEngine
import com.example.domain.WindowsLoyaltyEngine
import com.example.domain.WindowsStockValuationEngine
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.computeCashFlowSummary
import com.example.ui.screens.reports.gstr1.buildGstr1PortalJson
import com.example.ui.screens.reports.gstr1.computeGstr1Data
import com.example.ui.screens.reports.gstr3b.computeGstr3bData
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WindowsParityVerificationTest {

    @Test
    fun invoiceMath_mixedInclusiveCess_hamiltonExtraDiscount_andRoundOffSteps() {
        // 1. Line discount: discPct strictly overrides discAmt; freeQty does not add to gross
        val discRes = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "Face Cream",
                    qty = 2.0,
                    freeQty = 1.0,
                    rate = 500.0,
                    discountPercent = 10.0,
                    discountAmount = 999.0,
                    gstRate = 18.0
                )
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, roundOffEnabled = false)
        )
        // Gross = 2 * 500 = 1000; 10% line discount = 100 (ignores 999); taxable = 900; GST 18% = 162 -> 1062
        assertEquals(1000.0, discRes.subtotalGross, 0.001)
        assertEquals(100.0, discRes.lineDiscountTotal, 0.001)
        assertEquals(900.0, discRes.taxableValue, 0.001)
        assertEquals(162.0, discRes.totalGst, 0.001)
        assertEquals(1062.0, discRes.grandTotal, 0.001)

        // 2. Mixed inclusive + exclusive lines + Cess inclusive divisor (1 + (gst + cess) / 100)
        val mixedRes = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "Aerated Drink",
                    qty = 1.0,
                    rate = 140.0,
                    gstRate = 28.0,
                    cessRate = 12.0,
                    isTaxInclusive = true
                ),
                WindowsInvoiceMathEngine.LineInput(
                    itemName = "Bottle Deposit",
                    qty = 1.0,
                    rate = 100.0,
                    gstRate = 18.0,
                    isTaxInclusive = false
                )
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = true, roundOffEnabled = false)
        )
        // Line 1 inclusive @ 28%+12%=40%: taxable = 140 / 1.40 = 100.00, gst = 28.00, cess = 12.00
        // Line 2 exclusive @ 18%: taxable = 100.00, gst = 18.00
        assertEquals(200.0, mixedRes.taxableValue, 0.01)
        assertEquals(46.0, mixedRes.igst, 0.01)
        assertEquals(12.0, mixedRes.cessAmount, 0.01)
        assertEquals(258.0, mixedRes.grandTotal, 0.01)

        // 3. PRE_TAX extra discount % is computed on Sum(qty * rate) BEFORE line discounts, capped at post-line-discount subtotal
        val preTaxRes = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(itemName = "A", qty = 1.0, rate = 1000.0, discountPercent = 10.0, gstRate = 18.0),
                WindowsInvoiceMathEngine.LineInput(itemName = "B", qty = 1.0, rate = 1000.0, discountPercent = 0.0, gstRate = 5.0)
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                extraDiscPct = 5.0, // 5% on gross 2000 = 100.00
                discountType = "PRE_TAX",
                additionalCharges = 50.0,
                loyaltyDiscount = 40.0,
                roundOffEnabled = false
            )
        )
        assertEquals(100.0, preTaxRes.extraDiscountAmount, 0.001)
        assertEquals(1800.0, preTaxRes.taxableValue, 0.01) // (900 + 1000) - 100 = 1800
        assertEquals(50.0, preTaxRes.additionalCharges, 0.001)
        assertEquals(40.0, preTaxRes.loyaltyDiscount, 0.001)

        // 4. POST_TAX extra discount subtracts after GST; roundOff Ceiling step 5 & Floor step 10
        val postTaxCeil = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "C", qty = 1.0, rate = 100.0, gstRate = 18.0)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                extraDiscAmt = 10.0,
                discountType = "POST_TAX",
                roundOffEnabled = true,
                roundOffMethod = "Ceiling",
                roundOffStep = 5
            )
        )
        // 118 - 10 = 108 -> Ceiling step 5 = 110 (roundOff = +2.0)
        assertEquals(108.0, postTaxCeil.unroundedTotal, 0.01)
        assertEquals(2.0, postTaxCeil.roundOff, 0.01)
        assertEquals(110.0, postTaxCeil.grandTotal, 0.01)

        val floorStep10 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "D", qty = 1.0, rate = 100.0, gstRate = 18.0)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                roundOffEnabled = true,
                roundOffMethod = "Floor",
                roundOffStep = 10
            )
        )
        // 118 -> Floor step 10 = 110 (roundOff = -8.0)
        assertEquals(-8.0, floorStep10.roundOff, 0.01)
        assertEquals(110.0, floorStep10.grandTotal, 0.01)
    }

    @Test
    fun stockValuation_strictlyFifo_noRetailFallback_threeTierPurchaseReturn_andSaleReturnAtCost() {
        val itemWithNoPurchaseCost = StockItemEntity(
            id = 1L,
            name = "Sample Perfume",
            hsnCode = "3303",
            unit = "PCS",
            quantity = 5,
            stockQuantity = 5.0,
            salePrice = 1000.0,
            purchasePrice = 0.0
        )
        val noCostSummary = WindowsStockValuationEngine.evaluateClosingStock(
            items = listOf(itemWithNoPurchaseCost),
            movements = emptyList(),
            method = "WAC" // Must still enforce FIFO only
        )
        assertEquals("FIFO", noCostSummary.method)
        assertEquals("Missing purchase cost must evaluate to 0.00 (never 0.7 * salePrice)", 0.0, noCostSummary.totalClosingValue, 0.001)

        val serum = StockItemEntity(
            id = 2L,
            name = "Vitamin C Serum",
            hsnCode = "3304",
            unit = "PCS",
            quantity = 0,
            stockQuantity = 10.0,
            openingStock = 0.0,
            salePrice = 999.0,
            purchasePrice = 100.0
        )
        val movements = listOf(
            // Purchase Batch B1 @ 100 (10 units)
            StockMovementEntity(
                id = 1L, itemId = 2L, itemName = "Vitamin C Serum", movementType = "IN",
                quantity = 10.0, unitRate = 100.0, sourceDocumentType = "PURCHASE_BILL",
                sourceDocNumber = "PB-001", batchNumber = "B1", isoDate = "2026-04-01", createdAt = 100L
            ),
            // Purchase Batch B2 @ 200 (10 units)
            StockMovementEntity(
                id = 2L, itemId = 2L, itemName = "Vitamin C Serum", movementType = "IN",
                quantity = 10.0, unitRate = 200.0, sourceDocumentType = "PURCHASE_BILL",
                sourceDocNumber = "PB-002", batchNumber = "B2", isoDate = "2026-04-02", createdAt = 200L
            ),
            // Debit Note / Purchase Return of 4 units specifically against Batch B2 (Tier-1 batch match)
            StockMovementEntity(
                id = 3L, itemId = 2L, itemName = "Vitamin C Serum", movementType = "OUT",
                quantity = 4.0, unitRate = 200.0, sourceDocumentType = "DEBIT_NOTE",
                sourceDocNumber = "PB-002", batchNumber = "B2", isoDate = "2026-04-03", createdAt = 300L
            ),
            // Sale of 8 units consumes 8 from oldest Batch B1 (@100), leaving 2@100 + 6@200 = 8 units
            StockMovementEntity(
                id = 4L, itemId = 2L, itemName = "Vitamin C Serum", movementType = "OUT",
                quantity = 8.0, unitRate = 999.0, sourceDocumentType = "SALE_INVOICE",
                sourceDocNumber = "INV-001", isoDate = "2026-04-04", createdAt = 400L
            ),
            // Sale Return (Credit Note) of 2 units even though unitRate was stamped 999 retail -> re-valued at effective cost (150.0 weighted inward avg)
            StockMovementEntity(
                id = 5L, itemId = 2L, itemName = "Vitamin C Serum", movementType = "IN",
                quantity = 2.0, unitRate = 999.0, sourceDocumentType = "SALE_RETURN",
                sourceDocNumber = "CN-001", isoDate = "2026-04-05", createdAt = 500L
            )
        )
        // Remaining stock: 2@100 (B1) + 6@200 (B2) + 2@150 (CN re-valued at effective purchase cost 150) = 10 units
        // Closing value = 200 + 1200 + 300 = 1700.00 (never inflated by 999 retail!)
        val eval = WindowsStockValuationEngine.evaluateClosingStock(listOf(serum), movements)
        assertEquals("FIFO", eval.method)
        assertEquals(1700.0, eval.totalClosingValue, 0.01)

        // Forward COGS for next sale of 4 units: consumes 2@100 + 2@200 = 600.00
        val cogs = WindowsStockValuationEngine.calculateFifoCogs(serum, 4.0, movements)
        assertEquals(600.0, cogs, 0.01)
    }

    @Test
    fun loyaltyEngine_walkInBlocked_postTaxRedemptionAndEarn_proportionalCnReversal() = runTest {
        val settings = FirmSettingsEntity(
            firmKey = "local_0",
            extraSettingsJson = """{"partySettings":{"enableLoyalty":true,"earnRupeesPerPoint":"100","pointCashValue":"1","minBillThreshold":"500","maxRedemptionCapPct":"25","calcBasis":"Grand Total"}}"""
        )
        val cfg = WindowsLoyaltyEngine.parseConfig(settings)
        assertTrue(cfg.enabled)
        assertEquals(100.0, cfg.earningRateAmount, 0.01)
        assertEquals(500.0, cfg.minBillThreshold, 0.01)
        assertEquals(25.0, cfg.maxRedemptionCapPct, 0.01)

        // Walk-in customer blocked
        assertTrue(WindowsLoyaltyEngine.isWalkInParty(0L, "Cash Customer"))
        assertTrue(WindowsLoyaltyEngine.isWalkInParty(10L, "Cash Customer"))
        assertFalse(WindowsLoyaltyEngine.isWalkInParty(10L, "Asha Enterprises"))

        // Tiers: 500 Gold, 1000 Platinum
        assertEquals("Silver", WindowsLoyaltyEngine.computeTier(499))
        assertEquals("Gold", WindowsLoyaltyEngine.computeTier(500))
        assertEquals("Platinum", WindowsLoyaltyEngine.computeTier(1000))

        // Post-tax checkout: ₹1000 bill, customer has 600 pts, requests 300 pts -> capped at 25% = 250 pts = ₹250 discount, net = ₹750, earns 7 pts
        val checkout = WindowsLoyaltyEngine.calculateLoyaltyCheckout(
            grossBillTotal = 1000.0,
            taxableSubtotal = 847.46,
            availablePoints = 600,
            requestedRedeemPoints = 300,
            isCustomerEligible = true,
            config = cfg
        )
        assertEquals(250, checkout.maxRedeemablePoints)
        assertEquals(250, checkout.redeemedPoints)
        assertEquals(250.0, checkout.loyaltyDiscount, 0.01)
        assertEquals(750.0, checkout.netPayableBeforeRoundOff, 0.01)
        assertEquals(7, checkout.pointsEarned)

        // Proportional Credit Note reversal: orig bill ₹1000 earned 10 pts, return ₹450 -> floor(10 * 0.45) = 4 pts
        val revPts = WindowsLoyaltyEngine.calculateCreditNoteProportionalReversal(
            origGrandTotal = 1000.0,
            origEarnedPoints = 10,
            returnGrandTotal = 450.0,
            partyAvailablePoints = 10
        )
        assertEquals(4, revPts)

        // Ledger summary & Room proportional CN reversal integration
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()
            repo.saveFirmSettings(settings.copy(companyId = 0))
            val partyId = repo.addParty("Asha Enterprises", "Kolkata", "General", "9830098300", 0.0, PartyType.SETTLED, "")
            val party = dao.getPartyById(partyId)!!
            val itemId = repo.addStockItem("Cream", "3304", "PCS", 10, 500.0, 18, purchasePrice = 250.0)
            val lines = listOf(WindowsInvoiceMathEngine.LineInput(itemId = itemId, itemName = "Cream", hsnCode = "3304", qty = 2.0, rate = 500.0, gstRate = 18.0))
            // Save Sale Invoice ₹1180 (1180 / 100 = 11 pts earned)
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE,
                existingVoucher = null,
                party = party,
                docNumber = "INV-L1",
                dateLabel = "01 Dec, 26",
                timeLabel = "10:00 AM",
                totalAmount = 1180.0,
                receivedAmount = 1180.0,
                gstPercent = 18,
                paymentType = "UPI",
                notes = "",
                lineItems = lines
            )
            // Credit Note for half the bill (₹590 -> floor(11 * 0.5) = 5 pts reversed)
            repo.saveSalesDoc(
                mode = SalesDocMode.CREDIT_NOTE,
                existingVoucher = null,
                party = party,
                docNumber = "CN-L1",
                dateLabel = "02 Dec, 26",
                timeLabel = "11:00 AM",
                totalAmount = 590.0,
                receivedAmount = 0.0,
                gstPercent = 18,
                paymentType = "Credit A/c Adjust",
                notes = "",
                lineItems = listOf(lines.first().copy(qty = 1.0)),
                linkedDocNo = "INV-L1"
            )
            val ledger = dao.observeLoyaltyTransactionsByCompany(0).first().filter { it.partyId == partyId }
            val summary = WindowsLoyaltyEngine.summarizePartyLedger(ledger)
            assertEquals(6, summary.availablePoints)
        } finally {
            db.close()
        }
    }

    @Test
    fun sec17_5_blockedItc_capitalizesGstIntoAs2CostAndPurchaseAccount() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()
            val supplierId = repo.addParty("Motor Dealer", "Kolkata", "General", "9800000001", 0.0, PartyType.SETTLED, "")
            val supplier = dao.getPartyById(supplierId)!!
            val itemId = repo.addStockItem("Motor Car Part", "8708", "PCS", 0, 1500.0, 18, purchasePrice = 0.0)

            val voucherId = repo.saveSalesDoc(
                mode = SalesDocMode.PURCHASE,
                existingVoucher = null,
                party = supplier,
                docNumber = "PB-BLK1",
                dateLabel = "01 Dec, 26",
                timeLabel = "10:00 AM",
                totalAmount = 1180.0,
                receivedAmount = 0.0,
                gstPercent = 18,
                paymentType = "Credit",
                notes = "",
                lineItems = listOf(
                    WindowsInvoiceMathEngine.LineInput(
                        itemId = itemId,
                        itemName = "Motor Car Part",
                        hsnCode = "8708",
                        qty = 1.0,
                        rate = 1000.0,
                        gstRate = 18.0
                    )
                ),
                isBlockedItc = true
            )
            val savedVoucher = dao.getVoucherById(voucherId)!!
            assertTrue(savedVoucher.note.contains("17(5)"))
            // Stock movement & stock item purchasePrice capitalized to 1180.0 (1000 + 180 GST)
            val mov = dao.getStockMovementsForCompany(0).first { it.sourceDocumentId == voucherId }
            assertEquals(1180.0, mov.unitRate, 0.01)
            assertEquals(1180.0, dao.getStockItemById(itemId)!!.purchasePrice, 0.01)

            // Double-entry Journal debits Purchase Account for 1180 and posts ZERO Input CGST/SGST
            val built = WindowsDoubleEntryEngine.buildJournalForVoucher(savedVoucher, 0, "local_0")!!
            val purchaseLine = built.second.first { it.accountName == "Purchase Account" }
            assertEquals(1180.0, purchaseLine.debit, 0.01)
            assertFalse(built.second.any { it.accountName.startsWith("Input ") })
        } finally {
            db.close()
        }
    }

    @Test
    fun rbacGuard_and_sec269St_strictGreaterThan_parity() {
        val biller = FirmCacheEntity(firmId = "f1", localCompanyId = 0, name = "F1", role = "BILLER")
        assertTrue(AndroidRbacGuard.canCreateSale(biller, true))
        assertTrue(AndroidRbacGuard.canEditSale(biller, true))
        assertFalse(AndroidRbacGuard.canDeleteSale(biller, true))
        assertFalse(AndroidRbacGuard.canDeletePurchase(biller, true))

        // Granular override: disallow sales.edit even when sales.create is true
        val noEditBiller = biller.copy(permissionsJson = """{"sales.create":true,"sales.edit":false,"sales.delete":false}""")
        assertTrue(AndroidRbacGuard.canCreateSale(noEditBiller, true))
        assertFalse(AndroidRbacGuard.canEditSale(noEditBiller, true))

        val settings = FirmSettingsEntity(firmKey = "f1", cashCeilingEnforced = true, cashCeilingLimit = 200000.0)
        // Exactly ₹2,00,000 is allowed (Windows uses amount > 200000)
        val exactLimit = WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE,
            isoDate = "2026-12-01",
            amount = 200000.0,
            paymentMode = "CASH",
            candidateDocNo = "INV-1",
            settings = settings,
            existingVouchers = emptyList()
        )
        assertTrue("Sec 269ST must allow amount == 200000 (strictly >)", exactLimit.allowed)

        val overLimit = WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE,
            isoDate = "2026-12-01",
            amount = 200000.01,
            paymentMode = "CASH",
            candidateDocNo = "INV-2",
            settings = settings,
            existingVouchers = emptyList()
        )
        assertFalse("Sec 269ST must block amount > 200000", overLimit.allowed)
        assertEquals("CASH_CEILING_EXCEEDED", overLimit.errorCode)
    }

    @Test
    fun gstr1_and_gstr3b_statutoryParity_regex_notif12_2024_phase3Hsn_and_sec49SetOff() {
        val partyReg = PartyEntity(
            id = 1L, companyId = 0, name = "Valid B2B", area = "MH", partyGroup = "General",
            balance = 0.0, type = PartyType.SETTLED, lastBillLabel = "",
            gstin = "27AABCU9603R1ZM", state = "Maharashtra", stateCode = "27"
        )
        val partyBadGstin = PartyEntity(
            id = 2L, companyId = 0, name = "Bad Regex Party", area = "DL", partyGroup = "General",
            balance = 0.0, type = PartyType.SETTLED, lastBillLabel = "",
            gstin = "99INVALIDGSTIN1", state = "Delhi", stateCode = "07"
        )
        val b2bSale = VoucherEntity(
            id = 1L, companyId = 0, partyId = 1L, partyName = "Valid B2B", voucherType = VoucherType.SALE,
            voucherNumber = "INV-101", amount = 118000.0, taxableValue = 100000.0, igst = 18000.0,
            isInterState = true, gstPercent = 18, dateLabel = "10 May, 25", isoDate = "2025-05-10", status = "PAID"
        )
        // Inter-state unregistered > ₹1,00,000 in 2025 -> B2CL under Notification 12/2024 (2024-08-01 onward)
        val b2clNotif2024Sale = VoucherEntity(
            id = 2L, companyId = 0, partyId = 2L, partyName = "Bad Regex Party", voucherType = VoucherType.SALE,
            voucherNumber = "INV-102", amount = 150000.0, taxableValue = 127118.64, igst = 22881.36,
            isInterState = true, gstPercent = 18, dateLabel = "15 May, 25", isoDate = "2025-05-15", status = "PAID",
            placeOfSupply = "07-Delhi"
        )
        // Eligible inward IGST purchase ₹10,000 tax + Blocked 17(5) purchase ₹5,000 tax + RCM purchase ₹1,000 tax
        val purEligible = VoucherEntity(
            id = 3L, companyId = 0, partyName = "Supplier A", voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-101", amount = 65555.56, taxableValue = 55555.56, igst = 10000.0,
            isInterState = true, gstPercent = 18, dateLabel = "10 May, 25", isoDate = "2025-05-10", status = "PAID"
        )
        val purBlocked = VoucherEntity(
            id = 4L, companyId = 0, partyName = "Supplier B", voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-102", amount = 25000.0, taxableValue = 20000.0, igst = 5000.0,
            isInterState = true, gstPercent = 28, dateLabel = "12 May, 25", isoDate = "2025-05-12", status = "PAID",
            note = "Sec 17(5) Blocked ITC"
        )
        val purRcm = VoucherEntity(
            id = 5L, companyId = 0, partyName = "GTA", voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-103", amount = 20000.0, taxableValue = 20000.0, cgst = 500.0, sgst = 500.0,
            isInterState = false, gstPercent = 5, dateLabel = "14 May, 25", isoDate = "2025-05-14", status = "PAID",
            isRcm = true
        )

        val state = BuildXUiState(
            activeCompany = CompanyProfile(
                name = "Test Firm",
                email = "test@firm.in",
                phone = "9830000000",
                gstin = "19AABCU9603R1ZP",
                state = "West Bengal (19)"
            ),
            parties = listOf(partyReg, partyBadGstin),
            vouchers = listOf(b2bSale, b2clNotif2024Sale, purEligible, purBlocked, purRcm)
        )

        val gstr1 = computeGstr1Data(state, "FY 2025-26", "Q1 (Apr-Jun)")
        assertEquals(1, gstr1.b2bInvoices.size)
        assertEquals("Bad GSTIN must route to B2CL (Notif 12/2024 > ₹1L), not B2B", 1, gstr1.b2clInvoices.size)
        val json = JSONObject(buildGstr1PortalJson(gstr1))
        val hsnObj = json.getJSONObject("hsn")
        assertTrue("Phase-3 HSN must include b2b_data from Apr 2025", hsnObj.has("b2b_data"))
        assertTrue("Phase-3 HSN must include b2c_data from Apr 2025", hsnObj.has("b2c_data"))

        val gstr3b = computeGstr3bData(state, "FY 2025-26", "Q1 (Apr-Jun)")
        assertEquals(40881.36, gstr3b.outIgst, 0.01) // 18000 + 22881.36
        // Eligible ITC = 10000 (PB-101) + 1000 (PB-103 RCM eligible ITC; blocked PB-102 excluded)
        assertEquals(10000.0, gstr3b.itcAvailIgst, 0.01)
        assertEquals(500.0, gstr3b.itcAvailCgst, 0.01)
        assertEquals(500.0, gstr3b.itcAvailSgst, 0.01)
        assertEquals(5000.0, gstr3b.itcReversedTotal, 0.01)
        // Sec 49 set-off: IGST 10000 + CGST 500 + SGST 500 = 11000 offsets Out IGST (40881.36 -> 29881.36 cash IGST)
        // Plus RCM CGST 500 & SGST 500 must be paid in CASH
        assertEquals(29881.36, gstr3b.cashIgst, 0.01)
        assertEquals(500.0, gstr3b.cashCgst, 0.01)
        assertEquals(500.0, gstr3b.cashSgst, 0.01)
    }

    @Test
    fun cashFlow_usesCashAccountSettingsAndAsOfDateCutoff() {
        val state = BuildXUiState(
            activeFirmSettings = FirmSettingsEntity(
                firmKey = "local_0",
                extraSettingsJson = """{"cashAccountSettings":{"openingBalance":15000.0,"asOfDate":"2026-05-01"}}"""
            ),
            vouchers = listOf(
                VoucherEntity(
                    id = 1L, companyId = 0, partyName = "Old Cash Sale", voucherType = VoucherType.SALE,
                    voucherNumber = "INV-1", amount = 5000.0, paidAmount = 5000.0, paymentMode = "CASH",
                    dateLabel = "20 Apr, 26", isoDate = "2026-04-20", status = "PAID"
                ),
                VoucherEntity(
                    id = 2L, companyId = 0, partyName = "New Cash Sale", voucherType = VoucherType.SALE,
                    voucherNumber = "INV-2", amount = 2000.0, paidAmount = 2000.0, paymentMode = "CASH",
                    dateLabel = "05 May, 26", isoDate = "2026-05-05", status = "PAID"
                )
            ),
            expenses = listOf(
                ExpenseEntity(
                    id = 1L, companyId = 0, voucherNo = "EXP-1", category = "Tea",
                    amount = 300.0, paymentMode = "CASH", isoDate = "2026-05-06"
                )
            )
        )
        val cf = computeCashFlowSummary(state, ReportFilterState(periodPreset = "All Time"))
        assertEquals(15000.0, cf.openingBalance, 0.01)
        assertEquals("Pre-cutoff cash entry must be ignored", 2000.0, cf.totalIn, 0.01)
        assertEquals("Cash expense must be included in outflows", 300.0, cf.totalOut, 0.01)
        assertEquals(16700.0, cf.closingBalance, 0.01)
    }

    @Test
    fun partyOutstanding_4StageFifoAndCashDiscount_neverNegativeBalance() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = BuildXRepository(db.buildXDao())
            val dao = db.buildXDao()
            val partyId = repo.addParty("Riya Traders", "Kolkata", "General", "9830011223", 0.0, PartyType.SETTLED, "")
            val party = dao.getPartyById(partyId)!!
            val itemId = repo.addStockItem("Toner", "3304", "PCS", 20, 500.0, 0, purchasePrice = 200.0)
            val lines = listOf(WindowsInvoiceMathEngine.LineInput(itemId = itemId, itemName = "Toner", hsnCode = "3304", qty = 2.0, rate = 500.0, gstRate = 0.0))
            // Two credit invoices: INV-1 (₹1000) and INV-2 (₹1000)
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE, existingVoucher = null, party = party,
                docNumber = "INV-1", dateLabel = "01 Dec, 26", timeLabel = "10:00 AM",
                totalAmount = 1000.0, receivedAmount = 0.0, gstPercent = 18,
                paymentType = "Credit", notes = "", lineItems = lines
            )
            repo.saveSalesDoc(
                mode = SalesDocMode.SALE, existingVoucher = null, party = party,
                docNumber = "INV-2", dateLabel = "02 Dec, 26", timeLabel = "10:00 AM",
                totalAmount = 1000.0, receivedAmount = 0.0, gstPercent = 18,
                paymentType = "Credit", notes = "", lineItems = lines
            )
            // Payment-In of ₹1200 cash + ₹300 cash discount = ₹1500 gross settlement FIFO across INV-1 (1000 PAID) & INV-2 (500 PARTIAL)
            repo.recordPaymentIn(
                party = dao.getPartyById(partyId)!!,
                partyNameFallback = "Riya Traders",
                voucherNumber = "REC-1",
                dateLabel = "03 Dec, 26",
                receivedAmount = 1200.0,
                discountAmount = 300.0,
                paymentMode = "UPI",
                linkedInvoice = null,
                remarks = "",
                referenceNumber = "UTR-1"
            )
            val vouchers = dao.observeVouchersByCompany(0).first()
            val inv1 = vouchers.first { it.voucherNumber == "INV-1" }
            val inv2 = vouchers.first { it.voucherNumber == "INV-2" }
            assertEquals("PAID", inv1.status)
            assertEquals(0.0, inv1.remainingBalance, 0.01)
            assertEquals("PARTIAL", inv2.status)
            assertEquals(500.0, inv2.remainingBalance, 0.01)

            val reconciled = PartyOutstandingEngine.reconcileParties(dao.observePartiesByCompany(0).first(), vouchers)
            assertEquals(500.0, reconciled.totalReceivable, 0.01)
        } finally {
            db.close()
        }
    }

    @Test
    fun migration11To12_preservesDataAndAddsLoyaltyAndCreatorColumns() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_11_12_${System.nanoTime()}.db"
        // Build a true Room v11 database by creating v6 base schema and applying MIGRATION_6_7..MIGRATION_10_11
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(11) {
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
                        listOf(
                            BuildXDatabase.MIGRATION_6_7,
                            BuildXDatabase.MIGRATION_7_8,
                            BuildXDatabase.MIGRATION_8_9,
                            BuildXDatabase.MIGRATION_9_10,
                            BuildXDatabase.MIGRATION_10_11
                        ).forEach { it.migrate(db) }

                        db.execSQL("INSERT INTO vouchers (companyId, partyId, partyName, voucherType, voucherNumber, amount, remainingBalance, gstPercent, dateLabel, timeLabel, status, note, createdAt, firmId, version, syncStatus, isDeleted, lastSyncedAt, payloadJson, isoDate, dueDate, partyGstin, placeOfSupply, isInterState, taxableValue, cgst, sgst, igst, cessAmount, discountAmount, extraDiscPct, extraDiscAmt, discountType, additionalCharges, loyaltyDiscount, roundOff, paidAmount, paymentMode, bankAccountId, linkedDocNo, supplierInvoiceNo, supplierInvoiceDate, isRcm, isBillOfSupply, referenceNumber) VALUES (0, 1, 'Migrated Customer', 'SALE', 'INV-009', 500.0, 0.0, 18, '01 Dec, 26', '10:00 AM', 'PAID', '', 1000, 'local_0', 1, 'LOCAL_ONLY', 0, 0, '{}', '2026-12-01', '', '', '', 0, 423.73, 38.14, 38.14, 0.0, 0.0, 0.0, 0.0, 0.0, 'PRE_TAX', 0.0, 0.0, 0.0, 500.0, 'CASH', '', '', '', '', 0, 0, '')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val db = Room.databaseBuilder(ctx, BuildXDatabase::class.java, dbName)
            .addMigrations(
                BuildXDatabase.MIGRATION_11_12,
                BuildXDatabase.MIGRATION_12_13,
                BuildXDatabase.MIGRATION_13_14,
                BuildXDatabase.MIGRATION_14_15
            )
            .allowMainThreadQueries()
            .build()
        try {
            val v = db.buildXDao().observeVouchersByCompany(0).first().first()
            assertEquals("INV-009", v.voucherNumber)
            assertEquals(0, v.loyaltyPointsEarned)
            assertEquals("", v.createdByUserId)
        } finally {
            db.close()
            ctx.deleteDatabase(dbName)
        }
    }
}
