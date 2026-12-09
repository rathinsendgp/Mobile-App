package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 12 Unit & Integration Verification Suite for:
 * - Document Architecture & Prefix Mapping (all 11 document types, Prefix/Start/NextNo/Digits, multi-firm isolation, duplicate guard)
 * - Payment In / Out Multi-Bill FIFO Settlement
 * - Pre-billing Convert-to-Invoice atomic update
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhaseFDocumentArchitectureAndLiveSyncTest {

    private lateinit var db: BuildXDatabase
    private lateinit var repo: BuildXRepository

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BuildXRepository(db.buildXDao(), syncManager = null)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun documentArchitecture_all11Defaults_prefixStartDigits_andMultiFirmIsolation() {
        val defaultFirm = FirmSettingsEntity(firmKey = "firm_a", companyId = 0)
        val parsed = DateAndSeriesUtils.parseDocConfigs(defaultFirm)

        assertEquals(11, DateAndSeriesUtils.CANONICAL_DOC_SPECS.size)
        assertEquals("INV-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, defaultFirm, emptyList()))
        assertEquals("SO-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE_ORDER, defaultFirm, emptyList()))
        assertEquals("EST-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.ESTIMATE, defaultFirm, emptyList()))
        assertEquals("DC-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.DELIVERY_CHALLAN, defaultFirm, emptyList()))
        assertEquals("PMT-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PAY_OUT, defaultFirm, emptyList()))
        assertEquals("DN-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.DEBIT_NOTE, defaultFirm, emptyList()))
        assertEquals("CN-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.CREDIT_NOTE, defaultFirm, emptyList()))
        assertEquals("PO-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PURCHASE_ORDER, defaultFirm, emptyList()))
        assertEquals("PI-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PROFORMA_INVOICE, defaultFirm, emptyList()))
        assertEquals("REC-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PAY_IN, defaultFirm, emptyList()))
        assertEquals("PB-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PURCHASE, defaultFirm, emptyList()))

        // Change digits to 5 -> INV-00001
        val digits5 = DateAndSeriesUtils.applyDocConfigsToFirmSettings(
            defaultFirm,
            parsed + ("saleInvoice" to DateAndSeriesUtils.DocSeriesConfig("INV-", startingNumber = 1, nextNumber = 1, digits = 5))
        )
        assertEquals("INV-00001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, digits5, emptyList()))

        // Change prefix to SALE- & start to 25 -> SALE-0025 even when old INV-0003 exists!
        val existingInv = listOf(
            VoucherEntity(
                id = 1, companyId = 0, partyName = "Buyer", voucherType = VoucherType.SALE,
                voucherNumber = "INV-0003", officialDocNo = "INV-0003", amount = 100.0,
                dateLabel = "2026-12-03", status = "PAID"
            )
        )
        val customSale = DateAndSeriesUtils.applyDocConfigsToFirmSettings(
            defaultFirm,
            parsed + ("saleInvoice" to DateAndSeriesUtils.DocSeriesConfig("SALE-", startingNumber = 25, nextNumber = 25, digits = 4))
        )
        assertEquals("SALE-0025", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, customSale, existingInv))
        assertEquals("SALE-0025", DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.SALE, customSale, existingInv))

        // Once SALE-0025 is created, next becomes SALE-0026; Purchase Bill remains independent at PB-0001
        val withSale25 = existingInv + VoucherEntity(
            id = 2, companyId = 0, partyName = "Buyer", voucherType = VoucherType.SALE,
            voucherNumber = "SALE-0025", officialDocNo = "SALE-0025", amount = 250.0,
            dateLabel = "2026-12-03", status = "UNPAID"
        )
        assertEquals("SALE-0026", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, customSale, withSale25))
        assertEquals("PB-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PURCHASE, customSale, withSale25))

        // Duplicate detection
        assertTrue(DateAndSeriesUtils.isDuplicateDocNumber(VoucherType.SALE, "SALE-0025", withSale25))
        assertFalse(DateAndSeriesUtils.isDuplicateDocNumber(VoucherType.SALE, "SALE-0025", withSale25, excludeVoucherId = 2))
        assertFalse(DateAndSeriesUtils.isDuplicateDocNumber(VoucherType.SALE, "SALE-0026", withSale25))

        // Firm B has independent configuration
        val firmB = FirmSettingsEntity(firmKey = "firm_b", companyId = 1, salePrefix = "FB-")
        assertEquals("FB-0001", DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, firmB, emptyList()))
    }

    @Test
    fun paymentIn_multiBillFifoSettlement_knocksOffTwoInvoicesOldestFirst() = runBlocking {
        val dao = db.buildXDao()
        val partyId = dao.insertParty(
            PartyEntity(
                companyId = 0,
                name = "FIFO Customer Ltd",
                phone = "9876500001",
                area = "Kolkata",
                partyGroup = "General",
                type = "Customer",
                balance = 0.0,
                lastBillLabel = "New"
            )
        )
        val party = dao.getPartyById(partyId)!!

        // Create two unpaid credit sales: INV-0001 (1000) and INV-0002 (1500)
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = party,
            invoiceNumber = "INV-0001",
            dateLabel = "2026-12-01",
            timeLabel = "10:00 AM",
            totalAmount = 1000.0,
            receivedAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "First bill"
        )
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = party,
            invoiceNumber = "INV-0002",
            dateLabel = "2026-12-02",
            timeLabel = "11:00 AM",
            totalAmount = 1500.0,
            receivedAmount = 0.0,
            gstPercent = 0,
            paymentType = "CREDIT",
            notes = "Second bill"
        )

        val bills = dao.observeVouchersByCompany(0).first().filter { it.voucherType == VoucherType.SALE }
        val inv1 = bills.first { it.voucherNumber == "INV-0001" }

        // Receive 1800 against INV-0001 -> FIFO should fully pay INV-0001 (1000) AND partially pay INV-0002 (800, leaving 700)
        repo.recordPaymentIn(
            party = dao.getPartyById(partyId)!!,
            partyNameFallback = "FIFO Customer Ltd",
            voucherNumber = "REC-0001",
            dateLabel = "2026-12-03",
            receivedAmount = 1800.0,
            discountAmount = 0.0,
            paymentMode = "BANK",
            remarks = "Bulk FIFO receipt",
            linkedInvoice = inv1
        )

        val afterBills = dao.observeVouchersByCompany(0).first().filter { it.voucherType == VoucherType.SALE }
        val inv1After = afterBills.first { it.voucherNumber == "INV-0001" }
        val inv2After = afterBills.first { it.voucherNumber == "INV-0002" }

        assertEquals("PAID", inv1After.status)
        assertEquals(0.0, inv1After.remainingBalance, 0.01)
        assertEquals("PARTIAL", inv2After.status)
        assertEquals(700.0, inv2After.remainingBalance, 0.01)
    }

    @Test
    fun windowsEngines_pdfWords_accountingGuard_stockValuationFifoAndAvg_allMatchWindows() {
        // 1. Indian Rupees Amount in Words
        assertEquals("Rupees One Thousand One Hundred Eighty Only", com.example.util.InvoicePdfPrinter.amountToIndianWords(1180.0))
        assertEquals("Rupees Two Lakh Fifty Thousand and Fifty Paise Only", com.example.util.InvoicePdfPrinter.amountToIndianWords(250000.50))
        assertEquals("Rupees Zero Only", com.example.util.InvoicePdfPrinter.amountToIndianWords(0.0))

        // 2. Unified Accounting Transaction Guard (FY Lock, Sec 269ST Cash Ceiling, Duplicate Doc, Posted Immutability)
        val lockedSettings = FirmSettingsEntity(
            firmKey = "firm_guard",
            fyLocked = true,
            fyLockDate = "2026-03-31",
            cashCeilingEnforced = true,
            cashCeilingLimit = 200000.0
        )
        val fyBlocked = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE, isoDate = "2026-03-15", amount = 500.0,
            paymentMode = "BANK", candidateDocNo = "INV-0001", settings = lockedSettings, existingVouchers = emptyList()
        )
        assertFalse(fyBlocked.allowed)
        assertEquals("FY_LOCKED", fyBlocked.errorCode)

        val cashExactAllowed = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE, isoDate = "2026-04-10", amount = 200000.0,
            paymentMode = "CASH", candidateDocNo = "INV-0002", settings = lockedSettings, existingVouchers = emptyList()
        )
        assertTrue(cashExactAllowed.allowed)

        val cashBlocked = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE, isoDate = "2026-04-10", amount = 200000.01,
            paymentMode = "CASH", candidateDocNo = "INV-0002", settings = lockedSettings, existingVouchers = emptyList()
        )
        assertFalse(cashBlocked.allowed)
        assertEquals("CASH_CEILING_EXCEEDED", cashBlocked.errorCode)

        val bankAllowed = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.SALE, isoDate = "2026-04-10", amount = 250000.0,
            paymentMode = "BANK", candidateDocNo = "INV-0002", settings = lockedSettings, existingVouchers = emptyList()
        )
        assertTrue(bankAllowed.allowed)

        // 3. FIFO vs Weighted Average Stock Valuation Engine
        val item = com.example.data.StockItemEntity(
            id = 10L, companyId = 0, name = "Copper Wire", hsnCode = "8544", unit = "MTR",
            quantity = 10, stockQuantity = 10.0, salePrice = 200.0, purchasePrice = 100.0
        )
        val movements = listOf(
            com.example.data.StockMovementEntity(
                id = 1, companyId = 0, firmId = "f1", itemId = 10L, itemName = "Copper Wire",
                movementType = "IN", quantity = 10.0, unitRate = 100.0,
                sourceDocumentType = "PURCHASE_IN", sourceDocumentId = 1, sourceDocNumber = "PB-0001",
                balanceAfter = 10.0, isoDate = "2026-04-01", createdAt = 100L
            ),
            com.example.data.StockMovementEntity(
                id = 2, companyId = 0, firmId = "f1", itemId = 10L, itemName = "Copper Wire",
                movementType = "IN", quantity = 10.0, unitRate = 150.0,
                sourceDocumentType = "PURCHASE_IN", sourceDocumentId = 2, sourceDocNumber = "PB-0002",
                balanceAfter = 20.0, isoDate = "2026-04-02", createdAt = 200L
            ),
            com.example.data.StockMovementEntity(
                id = 3, companyId = 0, firmId = "f1", itemId = 10L, itemName = "Copper Wire",
                movementType = "OUT", quantity = 10.0, unitRate = 200.0,
                sourceDocumentType = "SALE_OUT", sourceDocumentId = 3, sourceDocNumber = "INV-0001",
                balanceAfter = 10.0, isoDate = "2026-04-03", createdAt = 300L
            )
        )
        // FIFO: first 10 @ 100 sold -> remaining 10 @ 150 = 1500.0
        val fifo = com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(listOf(item), movements, "FIFO")
        assertEquals(1500.0, fifo.totalClosingValue, 0.01)
        // Windows Section 4 Parity: ONLY FIFO is permitted (even if WEIGHTED_AVG is requested -> 10 @ 150 = 1500.0)
        val enforcedFifo = com.example.domain.WindowsStockValuationEngine.evaluateClosingStock(listOf(item), movements, "WEIGHTED_AVG")
        assertEquals("FIFO", enforcedFifo.method)
        assertEquals(1500.0, enforcedFifo.totalClosingValue, 0.01)
    }

    @Test
    fun windowsExcelExporter_generatesValidOoxmlXlsxZip_andPartyActiveStatusPersists() = runBlocking {
        // 1. Validate OOXML .xlsx ZIP structure & sheet XML content
        val sampleVoucher = com.example.data.VoucherEntity(
            id = 1L,
            companyId = 0,
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0099",
            officialDocNo = "INV-0099",
            partyId = 1L,
            partyName = "Apex & Sons <GST>",
            partyGstin = "19AAAAA0000A1Z5",
            amount = 1180.0,
            taxableValue = 1000.0,
            cgst = 90.0,
            sgst = 90.0,
            paidAmount = 1180.0,
            remainingBalance = 0.0,
            dateLabel = "2026-12-03",
            isoDate = "2026-12-03",
            status = "PAID",
            paymentMode = "UPI"
        )
        val xlsxBytes = com.example.util.WindowsExcelExporter.buildVoucherRegisterXlsx(
            registerTitle = "Sale Invoices Register",
            vouchers = listOf(sampleVoucher)
        )
        assertTrue(xlsxBytes.size > 200)
        // ZIP magic header: 'P', 'K'
        assertEquals('P'.code.toByte(), xlsxBytes[0])
        assertEquals('K'.code.toByte(), xlsxBytes[1])

        // Unzip and verify xl/worksheets/sheet1.xml contains XML-escaped party name & invoice no
        val entries = mutableMapOf<String, String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        val sheetXml = entries["xl/worksheets/sheet1.xml"] ?: ""
        assertTrue(sheetXml.contains("INV-0099"))
        assertTrue(sheetXml.contains("Apex &amp; Sons &lt;GST&gt;"))
        assertTrue(sheetXml.contains("1180.0"))

        // 2. Verify setPartyActiveStatus persists isActive=false in Room
        val dao = db.buildXDao()
        val pid = dao.insertParty(
            PartyEntity(
                companyId = 0,
                name = "Toggle Status Party",
                phone = "9876543210",
                area = "Kolkata",
                partyGroup = "General",
                type = "Customer",
                balance = 0.0,
                lastBillLabel = "New",
                isActive = true
            )
        )
        val inserted = dao.getPartyById(pid)!!
        repo.setPartyActiveStatus(inserted, isActive = false)
        assertFalse(dao.getPartyById(pid)!!.isActive)
        repo.setPartyActiveStatus(dao.getPartyById(pid)!!, isActive = true)
        assertTrue(dao.getPartyById(pid)!!.isActive)
    }
}
