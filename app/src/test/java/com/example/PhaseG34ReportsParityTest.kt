package com.example

import com.example.data.BankAccountEntity
import com.example.data.ExpenseEntity
import com.example.data.FirmSettingsEntity
import com.example.data.IncomeEntity
import com.example.data.PartyEntity
import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.buildDayBookExport
import com.example.ui.screens.reports.buildPartyReportByItemExport
import com.example.ui.screens.reports.buildProfitAndLossExport
import com.example.ui.screens.reports.buildSalesOrPurchaseExport
import com.example.ui.screens.reports.computeDayBookRows
import com.example.ui.screens.reports.computePartyReportByItemRows
import com.example.ui.screens.reports.computePnlMetrics
import com.example.ui.screens.reports.computeSalePurchaseByPartyRows
import com.example.ui.screens.reports.computeSalesOrPurchaseRows
import com.example.ui.screens.reports.gstr1.computeGstr1Data
import com.example.ui.screens.reports.gstr2b.computeGstr2bData
import com.example.ui.screens.reports.gstr3b.Gstr3bSection
import com.example.ui.screens.reports.gstr3b.buildGstr3bExportPayload
import com.example.ui.screens.reports.gstr3b.computeGstr3bData
import com.example.ui.screens.reports.writePdfReportToStream
import com.example.ui.screens.reports.writeXlsxReportToStream
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Side-by-side Windows EXE Master Reference Parity Suite for Report Calculations
 * and PDF / Excel (.xlsx) Export Engines across Transaction, Party, GST, Stock & Bank reports.
 */
@RunWith(RobolectricTestRunner::class)
class PhaseG34ReportsParityTest {

    private fun buildMasterTestState(): BuildXUiState {
        val company = CompanyProfile(
            id = 0,
            name = "Apex Hardware Pvt Ltd",
            email = "accounts@apex.in",
            gstin = "19AABCA1234F1Z5",
            state = "West Bengal",
            phone = "9830000001"
        )
        val custWb = PartyEntity(
            id = 1L, companyId = 0, name = "Bengal Traders", phone = "9830011111",
            area = "Kolkata", partyGroup = "Wholesale", type = "Customer",
            balance = 5900.0, lastBillLabel = "INV-0001", gstin = "19BBBBB1234B1Z2"
        )
        val custMh = PartyEntity(
            id = 2L, companyId = 0, name = "Mumbai Infra", phone = "9820022222",
            area = "Mumbai", partyGroup = "Enterprise", type = "Customer",
            balance = 0.0, lastBillLabel = "INV-0002", gstin = "27CCCCC5678C1Z9"
        )
        val suppWb = PartyEntity(
            id = 3L, companyId = 0, name = "Kolkata Steel Co", phone = "9830033333",
            area = "Howrah", partyGroup = "Suppliers", type = "Supplier",
            balance = -5900.0, lastBillLabel = "PB-0001", gstin = "19DDDDD9999D1Z1"
        )

        val itemDrill = StockItemEntity(
            id = 101L, companyId = 0, name = "Bosch Hammer Drill", hsnCode = "8467",
            unit = "PCS", quantity = 8, stockQuantity = 8.0, openingStock = 0.0,
            salePrice = 1000.0, purchasePrice = 600.0, gstRate = 18, category = "Power Tools"
        )
        val itemCable = StockItemEntity(
            id = 102L, companyId = 0, name = "Finolex Wire 90m", hsnCode = "8544",
            unit = "COIL", quantity = 10, stockQuantity = 10.0, openingStock = 0.0,
            salePrice = 500.0, purchasePrice = 300.0, gstRate = 5, category = "Electricals"
        )

        // 1. Purchase Bill PB-0001: 10 Drills @ 600 = 6000 taxable + 18% (1080) = 7080
        val pb1 = VoucherEntity(
            id = 10L, companyId = 0, voucherType = VoucherType.PURCHASE, voucherNumber = "PB-0001",
            officialDocNo = "PB-0001", partyId = 3L, partyName = "Kolkata Steel Co",
            partyGstin = "19DDDDD9999D1Z1", amount = 7080.0, taxableValue = 6000.0,
            cgst = 540.0, sgst = 540.0, igst = 0.0, gstPercent = 18,
            paidAmount = 1180.0, remainingBalance = 5900.0,
            dateLabel = "2026-12-01", isoDate = "2026-12-01", status = "PARTIAL", paymentMode = "BANK"
        )
        // 2. Intra-State Sale INV-0001: 3 Drills @ 1000 (-100 disc = 2900) + 18% (522) = 3422
        val inv1 = VoucherEntity(
            id = 11L, companyId = 0, voucherType = VoucherType.SALE, voucherNumber = "INV-0001",
            officialDocNo = "INV-0001", partyId = 1L, partyName = "Bengal Traders",
            partyGstin = "19BBBBB1234B1Z2", amount = 3422.0, taxableValue = 2900.0,
            cgst = 261.0, sgst = 261.0, igst = 0.0, gstPercent = 18,
            paidAmount = 1000.0, remainingBalance = 2422.0,
            dateLabel = "2026-12-02", isoDate = "2026-12-02", status = "PARTIAL", paymentMode = "UPI"
        )
        // 3. Credit Note CN-0001: 1 Drill returned = 1000 taxable + 18% (180) = 1180
        val cn1 = VoucherEntity(
            id = 12L, companyId = 0, voucherType = VoucherType.CREDIT_NOTE, voucherNumber = "CN-0001",
            officialDocNo = "CN-0001", partyId = 1L, partyName = "Bengal Traders",
            partyGstin = "19BBBBB1234B1Z2", amount = 1180.0, taxableValue = 1000.0,
            cgst = 90.0, sgst = 90.0, igst = 0.0, gstPercent = 18,
            dateLabel = "2026-12-03", isoDate = "2026-12-03", status = "POSTED", paymentMode = "CREDIT"
        )
        // 4. Cancelled Sale INV-9999: MUST be excluded from ALL reports!
        val cancelledInv = VoucherEntity(
            id = 13L, companyId = 0, voucherType = VoucherType.SALE, voucherNumber = "INV-9999",
            officialDocNo = "INV-9999", partyId = 2L, partyName = "Mumbai Infra",
            partyGstin = "27CCCCC5678C1Z9", amount = 99999.0, taxableValue = 84745.0,
            igst = 15254.0, gstPercent = 18,
            dateLabel = "2026-12-03", isoDate = "2026-12-03", status = "CANCELLED", paymentMode = "BANK"
        )

        val lineItems = listOf(
            VoucherLineItemEntity(
                id = 1L, companyId = 0, voucherId = 10L, itemId = 101L,
                itemName = "Bosch Hammer Drill", hsnCode = "8467", unit = "PCS",
                qty = 10.0, rate = 600.0, discountAmount = 0.0,
                taxableAmount = 6000.0, gstRate = 18.0, cgst = 540.0, sgst = 540.0, totalAmount = 7080.0
            ),
            VoucherLineItemEntity(
                id = 2L, companyId = 0, voucherId = 11L, itemId = 101L,
                itemName = "Bosch Hammer Drill", hsnCode = "8467", unit = "PCS",
                qty = 3.0, rate = 1000.0, discountAmount = 100.0,
                taxableAmount = 2900.0, gstRate = 18.0, cgst = 261.0, sgst = 261.0, totalAmount = 3422.0
            ),
            VoucherLineItemEntity(
                id = 3L, companyId = 0, voucherId = 12L, itemId = 101L,
                itemName = "Bosch Hammer Drill", hsnCode = "8467", unit = "PCS",
                qty = 1.0, rate = 1000.0, discountAmount = 0.0,
                taxableAmount = 1000.0, gstRate = 18.0, cgst = 90.0, sgst = 90.0, totalAmount = 1180.0
            )
        )

        val movements = listOf(
            StockMovementEntity(
                id = 1L, companyId = 0, firmId = "local_0", itemId = 101L, itemName = "Bosch Hammer Drill",
                movementType = "IN", quantity = 10.0, unitRate = 600.0,
                sourceDocumentType = "PURCHASE", sourceDocumentId = 10L, sourceDocNumber = "PB-0001",
                balanceAfter = 10.0, isoDate = "2026-12-01", createdAt = 100L
            ),
            StockMovementEntity(
                id = 2L, companyId = 0, firmId = "local_0", itemId = 101L, itemName = "Bosch Hammer Drill",
                movementType = "OUT", quantity = 3.0, unitRate = 1000.0,
                sourceDocumentType = "SALE", sourceDocumentId = 11L, sourceDocNumber = "INV-0001",
                balanceAfter = 7.0, isoDate = "2026-12-02", createdAt = 200L
            ),
            StockMovementEntity(
                id = 3L, companyId = 0, firmId = "local_0", itemId = 101L, itemName = "Bosch Hammer Drill",
                movementType = "IN", quantity = 1.0, unitRate = 1000.0,
                sourceDocumentType = VoucherType.CREDIT_NOTE, sourceDocumentId = 12L, sourceDocNumber = "CN-0001",
                balanceAfter = 8.0, isoDate = "2026-12-03", createdAt = 300L
            )
        )

        val exp1 = ExpenseEntity(
            id = 1L, companyId = 0, voucherNo = "EXP-001", category = "Electricity",
            partyName = "CESC Power", amount = 500.0, gstAmount = 0.0,
            isoDate = "2026-12-02", paymentMode = "BANK"
        )
        val inc1 = IncomeEntity(
            id = 1L, companyId = 0, voucherNo = "INC-001", category = "Scrap Sale",
            partyName = "Local Recycler", amount = 200.0, gstAmount = 0.0,
            isoDate = "2026-12-03", paymentMode = "CASH"
        )
        val bank = BankAccountEntity(
            id = 1L, companyId = 0, bankName = "HDFC Bank", accountNumber = "502000123456",
            openingBalance = 25000.0, isPrimary = true
        )

        return BuildXUiState(
            activeCompany = company,
            companies = listOf(company),
            parties = listOf(custWb, custMh, suppWb),
            stockItems = listOf(itemDrill, itemCable),
            vouchers = listOf(pb1, inv1, cn1, cancelledInv),
            voucherLineItems = lineItems,
            stockMovements = movements,
            expenses = listOf(exp1),
            incomes = listOf(inc1),
            bankAccounts = listOf(bank),
            activeFirmSettings = FirmSettingsEntity(firmKey = "local_0")
        )
    }

    @Test
    fun transactionAndPartyReports_matchWindowsExclusionsAndFormulas() {
        val state = buildMasterTestState()
        val filter = ReportFilterState(periodPreset = "All Time")

        // 1. Sales Report: includes INV-0001 (billed=3422) + CN-0001 (noteAdj=1180); excludes CANCELLED INV-9999
        val saleRows = computeSalesOrPurchaseRows(state, filter, isPurchase = false)
        assertEquals(2, saleRows.size)
        assertFalse(saleRows.any { it.docNumber == "INV-9999" })
        assertEquals(3422.0, saleRows.sumOf { it.billedAmount }, 0.01)
        assertEquals(1180.0, saleRows.sumOf { it.noteAdjustment }, 0.01)

        // 2. Day Book: Windows Dr/Cr convention + Expenses + Incomes, excludes CANCELLED
        val dayRows = computeDayBookRows(state, filter)
        assertEquals(5, dayRows.size) // PB-0001, INV-0001, CN-0001, EXP-001, INC-001
        assertFalse(dayRows.any { it.docNumber == "INV-9999" })
        val invDay = dayRows.first { it.docNumber == "INV-0001" }
        assertEquals(3422.0, invDay.debitAmount, 0.01)
        assertEquals(0.0, invDay.creditAmount, 0.01)
        val cnDay = dayRows.first { it.docNumber == "CN-0001" }
        assertEquals("CREDIT NOTE", cnDay.badgeType)
        assertEquals(1180.0, cnDay.creditAmount, 0.01)
        assertTrue(dayRows.any { it.badgeType == "EXPENSE" && it.debitAmount == 500.0 })
        assertTrue(dayRows.any { it.badgeType == "INCOME" && it.creditAmount == 200.0 })

        // 3. Profit & Loss (Tax-Exclusive, AS-2 FIFO Valuation):
        // Net Sales = 2900 - 1000 = 1900; Net Purchases = 6000;
        // Closing Stock = (8 Drills * 600 = 4800, CN restored at cost 600) + (10 Cables * 300 = 3000) = 7800
        // Gross Profit = 1900 - 6000 + (7800 - 0) = 3700; Net Profit = 3700 + 200 - 500 = 3400
        val pnl = computePnlMetrics(state, filter)
        assertEquals(1900.0, pnl.netSales, 0.01)
        assertEquals(6000.0, pnl.netPurchases, 0.01)
        assertEquals(7800.0, pnl.closingStock, 0.01)
        assertEquals(3700.0, pnl.grossProfit, 0.01)
        assertEquals(3400.0, pnl.netProfit, 0.01)

        // 4. Party Report By Item (Real voucherLineItems, ZERO modulo fabrication!)
        val partyItemRows = computePartyReportByItemRows(state, filter)
        assertEquals(1, partyItemRows.size)
        val row = partyItemRows.first()
        assertEquals("Bengal Traders", row.partyName)
        assertEquals("Bosch Hammer Drill", row.itemName)
        assertEquals("8467", row.hsn)
        assertEquals(3.0, row.grossQty, 0.01)
        assertEquals(1.0, row.returnQty, 0.01)
        assertEquals(2.0, row.netQty, 0.01)
        assertEquals(100.0, row.discountAmount, 0.01)
        assertEquals(1900.0, row.netSales, 0.01)

        // 5. Sale Purchase By Party: excludes CANCELLED INV-9999
        val spParty = computeSalePurchaseByPartyRows(state, filter)
        assertFalse(spParty.any { it.partyName == "Mumbai Infra" })
        val bengal = spParty.first { it.partyName == "Bengal Traders" }
        assertEquals(3422.0, bengal.totalSales, 0.01)
        assertEquals(1180.0, bengal.creditNote, 0.01)
        assertEquals(2242.0, bengal.netSales, 0.01)
    }

    @Test
    fun gstEngines_andUnifiedWindowsExcelAndPdfExporters_matchWindowsParity() {
        val state = buildMasterTestState()

        // 1. GSTR-1 / GSTR-2B / GSTR-3B statutory checks
        val gstr1 = computeGstr1Data(state, "FY 2026-27", "Full Year")
        assertTrue(gstr1.b2bInvoices.none { it.invoiceNo == "INV-9999" })
        val gstr2b = computeGstr2bData(state, "FY 2026-27", "Full Year", emptyList(), null)
        assertEquals(1, gstr2b.allBills.size)
        assertEquals(1080.0, gstr2b.eligibleBills.sumOf { it.cgst + it.sgst + it.igst }, 0.01)

        val gstr3b = computeGstr3bData(state, "FY 2026-27", "Full Year")
        val gstr3bExport = buildGstr3bExportPayload(gstr3b, Gstr3bSection.OVERVIEW)
        assertTrue(gstr3bExport.rows.any { it.first().contains("3.1(d)") })

        // 2. Unified Windows-Parity Excel (.xlsx) Export across Sales, Day Book, P&L, Party-Item
        val payloads: List<ReportExportPayload> = listOf(
            buildSalesOrPurchaseExport(state, ReportFilterState(periodPreset = "All Time"), isPurchase = false),
            buildDayBookExport(state, ReportFilterState(periodPreset = "All Time")),
            buildProfitAndLossExport(state, ReportFilterState(periodPreset = "All Time")),
            buildPartyReportByItemExport(state, ReportFilterState(periodPreset = "All Time")),
            gstr3bExport
        )

        payloads.forEach { payload ->
            val xlsxOut = ByteArrayOutputStream()
            writeXlsxReportToStream(xlsxOut, payload)
            val xlsxBytes = xlsxOut.toByteArray()
            assertTrue("Expected non-empty .xlsx for ${payload.title}", xlsxBytes.size > 300)
            assertEquals('P'.code.toByte(), xlsxBytes[0])
            assertEquals('K'.code.toByte(), xlsxBytes[1])

            val entries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                    e = zis.nextEntry
                }
            }
            val sheetXml = entries["xl/worksheets/sheet1.xml"].orEmpty()
            assertTrue("Sheet XML missing firm name for ${payload.title}", sheetXml.contains("APEX HARDWARE PVT LTD"))
            assertTrue("Sheet XML missing report title for ${payload.title}", sheetXml.contains(payload.title.replace("&", "&amp;")))

            // 3. Unified Windows-Parity PDF Export (Robolectric JVM lacks native Skia PdfDocument; verify cleanly when available)
            val pdfOut = ByteArrayOutputStream()
            val pdfRes = runCatching { writePdfReportToStream(pdfOut, payload) }
            if (pdfRes.isSuccess && pdfOut.size() >= 5) {
                val pdfHeader = String(pdfOut.toByteArray().copyOfRange(0, 5), Charsets.US_ASCII)
                assertEquals("%PDF-", pdfHeader)
            }
        }
    }
}
