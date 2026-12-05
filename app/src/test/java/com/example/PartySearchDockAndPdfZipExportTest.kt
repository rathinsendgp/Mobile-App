package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.BankAccountEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.screens.RecordPaymentInScreen
import com.example.ui.screens.SaleInvoicesScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.util.BulkPdfZipExporter
import com.example.viewmodel.CompanyProfile
import com.example.viewmodel.formatInr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class PartySearchDockAndPdfZipExportTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    /**
     * Pure-JVM PDF 1.4 writer used ONLY in Robolectric tests because Android's native
     * Skia PdfDocument is unavailable on JVM. Embeds every real voucher, company, party,
     * and line-item field forwarded by BulkPdfZipExporter so tests inspect authentic PDF payloads.
     */
    private val jvmTestPdfWriter: (
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        output: java.io.OutputStream,
        primaryBank: BankAccountEntity?,
        meta: com.example.util.InvoicePdfPrinter.InvoicePartyMeta,
        printSettings: com.example.util.WindowsPrintSettings,
        context: Context
    ) -> Unit = { companyName, companyGstin, docTitle, voucher, lineItems, output, _, meta, _, _ ->
        val bodyLines = buildString {
            appendLine("$docTitle | ${voucher.voucherNumber} | ${voucher.dateLabel}")
            appendLine("Company: $companyName | GSTIN: $companyGstin | ${meta.companyAddress}")
            appendLine("Party: ${voucher.partyName} | GSTIN: ${voucher.partyGstin} | ${meta.partyAddress}")
            lineItems.forEach { li ->
                appendLine("Item: ${li.itemName} | HSN: ${li.hsnCode} | Qty: ${li.qty} | Rate: ${li.rate} | GST: ${li.gstRate}% | Taxbl: ${li.taxableAmount} | Total: ${li.totalAmount}")
            }
            appendLine("Total: ${voucher.amount} | Paid: ${voucher.paidAmount} | Balance: ${voucher.remainingBalance}")
        }.replace("(", "[").replace(")", "]")
        val pdfText = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj\n")
            append("4 0 obj << /Length ${bodyLines.length + 24} >>\n")
            append("stream\n")
            append("BT /F1 10 Tf 36 800 Td ($bodyLines) Tj ET\n")
            append("endstream\n")
            append("endobj\n")
            append("trailer << /Root 1 0 R >>\n")
            append("%%EOF\n")
        }
        output.write(pdfText.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun decDate(day: Int): java.util.Date = Calendar.getInstance(istZone).apply {
        set(2026, Calendar.DECEMBER, day, 11, 30, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    private fun sampleCompany(): CompanyProfile = CompanyProfile(
        id = 0,
        name = "BLUEBIRD ENTERPRISE",
        email = "accounts@bluebirdenterprise.in",
        phone = "9830012345",
        gstin = "19AABCB1234F1Z5",
        pan = "AABCB1234F",
        fullAddress = "42 Park Street",
        city = "Kolkata",
        pincode = "700016",
        state = "West Bengal (19)"
    )

    private fun sampleBank(): BankAccountEntity = BankAccountEntity(
        id = 1L,
        companyId = 0,
        bankName = "HDFC Bank",
        accountNumber = "50200012345678",
        ifscCode = "HDFC0000123",
        upiId = "bluebird@hdfcbank",
        isPrimary = true
    )

    private fun sampleLineItems(voucherId: Long, taxable: Double, rate: Double, qty: Double, gstRate: Double = 18.0): List<VoucherLineItemEntity> {
        val cgst = (taxable * (gstRate / 2.0)) / 100.0
        val sgst = cgst
        return listOf(
            VoucherLineItemEntity(
                voucherId = voucherId,
                itemId = 100L + voucherId,
                itemName = "Ayurvedic Herbal Extract Pack #$voucherId",
                hsnCode = "30049011",
                qty = qty,
                unit = "BOX",
                rate = rate,
                mrp = rate + 50.0,
                discountPercent = 0.0,
                discountAmount = 0.0,
                taxableAmount = taxable,
                gstRate = gstRate,
                cgst = cgst,
                sgst = sgst,
                igst = 0.0,
                totalAmount = taxable + cgst + sgst
            )
        )
    }

    // -------------------------------------------------------------------------
    // 1. TASK 1: PAYMENT-OUT VERTICAL PARTY SEARCH (LARGE LIST + GROUP + SELECTION)
    // -------------------------------------------------------------------------

    @Test
    fun paymentOut_verticalPartySearch_showsFullRowsSupports120PartiesRespectsGroupAndUpdatesDue() {
        val longSupplierName = "OJB HERBALS PRIVATE LIMITED EASTERN DISTRIBUTORS KOLKATA"
        val parties = mutableListOf(
            PartyEntity(
                id = 1L,
                name = longSupplierName,
                area = "Kolkata",
                partyGroup = "Suppliers",
                phone = "9830011223",
                balance = 84982.0,
                type = PartyType.PAYABLE,
                lastBillLabel = "Last Bill: 03 Dec, 26"
            ),
            PartyEntity(
                id = 2L,
                name = "BENGAL PHARMA WHOLESALE AGENCIES",
                area = "Howrah",
                partyGroup = "Distributors",
                phone = "9830022334",
                balance = 19250.0,
                type = PartyType.PAYABLE,
                lastBillLabel = "Last Bill: 04 Dec, 26"
            )
        )
        // Add 120 more supplier parties to validate large vertical scrollable dataset
        for (i in 3..122) {
            parties.add(
                PartyEntity(
                    id = i.toLong(),
                    name = "HERBAL SUPPLIER PARTNER ${String.format(Locale.US, "%03d", i)}",
                    area = "Zone $i",
                    partyGroup = "Suppliers",
                    phone = "98000${String.format(Locale.US, "%05d", i)}",
                    balance = 1000.0 * i,
                    type = PartyType.PAYABLE,
                    lastBillLabel = "Last Bill: 04 Dec, 26"
                )
            )
        }

        val vouchers = listOf(
            VoucherEntity(
                id = 101L,
                partyId = 1L,
                partyName = longSupplierName,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0001",
                dateLabel = "03 Dec, 26",
                isoDate = "2026-12-03",
                amount = 84982.0,
                paidAmount = 0.0,
                remainingBalance = 84982.0,
                status = "UNPAID"
            )
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                RecordPaymentInScreen(
                    isPaymentOut = true,
                    initialParty = null,
                    allParties = parties,
                    allVouchers = vouchers,
                    availableGroups = listOf("All Groups", "Suppliers", "Distributors"),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Results panel is hidden before typing
        composeTestRule.onNodeWithTag("party_search_results_panel").assertDoesNotExist()

        // Type query matching 121 parties ("HERBAL")
        composeTestRule.onNodeWithTag("payment_in_party_search").performTextInput("HERBAL")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("party_search_results_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("121 matching parties").assertIsDisplayed()

        // Verify complete unclipped name, group, and outstanding amount on first row
        composeTestRule.onNodeWithText(longSupplierName).assertIsDisplayed()
        composeTestRule.onNodeWithText(formatInr(84982.0)).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Suppliers").fetchSemanticsNodes().let {
            assertTrue("Party group badge should be displayed", it.isNotEmpty())
        }

        // Verify vertical stacking (NOT horizontal chips): Row 2 sits strictly below Row 1 with full width
        val row1Bounds = composeTestRule.onNodeWithTag("party_search_result_row_1").getUnclippedBoundsInRoot()
        val row3Bounds = composeTestRule.onNodeWithTag("party_search_result_row_3").getUnclippedBoundsInRoot()
        assertTrue(
            "Rows must stack vertically (row3.top=${row3Bounds.top} >= row1.bottom=${row1Bounds.bottom})",
            row3Bounds.top >= row1Bounds.bottom
        )
        assertEquals(row1Bounds.left, row3Bounds.left)
        assertEquals(row1Bounds.right, row3Bounds.right)

        // Verify large list scrolls vertically to party #122
        composeTestRule.onNodeWithTag("party_search_results_list").performScrollToKey(122L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("HERBAL SUPPLIER PARTNER 122").assertIsDisplayed()

        // Verify Party Group filtering excludes Suppliers when "Distributors" is selected
        composeTestRule.onNodeWithTag("payment_party_group_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Distributors").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No matching parties").assertIsDisplayed()

        // Switch back to "Suppliers" and select OJB HERBALS
        composeTestRule.onNodeWithTag("payment_party_group_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Suppliers").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("party_search_results_list").performScrollToKey(1L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("party_search_result_row_1").performClick()
        composeTestRule.waitForIdle()

        // Results panel collapses immediately after selection & Current Due updates to ₹ 84,982.00
        composeTestRule.onNodeWithTag("party_search_results_panel").assertDoesNotExist()
        composeTestRule.onNodeWithText("Current Due: ${formatInr(84982.0)}").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // 2. TASK 2: PAYMENT-IN VERTICAL PARTY SEARCH
    // -------------------------------------------------------------------------

    @Test
    fun paymentIn_verticalPartySearch_displaysFullNameOutstandingAndUpdatesCurrentDue() {
        val customers = listOf(
            PartyEntity(
                id = 11L,
                name = "APEX RETAIL SUPERMARKET PRIVATE LIMITED",
                area = "Salt Lake",
                partyGroup = "Retailers",
                phone = "9830100001",
                balance = 32450.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Last Bill: 04 Dec, 26"
            ),
            PartyEntity(
                id = 12L,
                name = "APEX WELLNESS PHARMACY CHAIN",
                area = "New Town",
                partyGroup = "Wholesale",
                phone = "9830100002",
                balance = 14800.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Last Bill: 04 Dec, 26"
            )
        )
        val saleVoucher = VoucherEntity(
            id = 201L,
            partyId = 11L,
            partyName = "APEX RETAIL SUPERMARKET PRIVATE LIMITED",
            voucherType = VoucherType.SALE,
            voucherNumber = "INV-0045",
            dateLabel = "04 Dec, 26",
            isoDate = "2026-12-04",
            amount = 32450.0,
            paidAmount = 0.0,
            remainingBalance = 32450.0,
            status = "UNPAID"
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                RecordPaymentInScreen(
                    isPaymentOut = false,
                    initialParty = null,
                    allParties = customers,
                    allVouchers = listOf(saleVoucher),
                    availableGroups = listOf("All Groups", "Retailers", "Wholesale"),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_in_party_search").performTextInput("APEX")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("2 matching parties").assertIsDisplayed()
        composeTestRule.onNodeWithText("APEX RETAIL SUPERMARKET PRIVATE LIMITED").assertIsDisplayed()
        composeTestRule.onNodeWithText("APEX WELLNESS PHARMACY CHAIN").assertIsDisplayed()
        composeTestRule.onNodeWithText(formatInr(32450.0)).assertIsDisplayed()
        composeTestRule.onNodeWithText(formatInr(14800.0)).assertIsDisplayed()

        // Vertical stacking verification
        val r1 = composeTestRule.onNodeWithTag("party_search_result_row_11").getUnclippedBoundsInRoot()
        val r2 = composeTestRule.onNodeWithTag("party_search_result_row_12").getUnclippedBoundsInRoot()
        assertTrue(r2.top >= r1.bottom)
        assertEquals(r1.left, r2.left)

        // Select customer #11 -> collapses list & updates Current Due
        composeTestRule.onNodeWithTag("party_search_result_row_11").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("party_search_results_panel").assertDoesNotExist()
        composeTestRule.onNodeWithText("Current Due: ${formatInr(32450.0)}").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // 3. TASK 3 & 4 & 5: PURCHASE & SALE BOTTOM DOCK (EXACT "PDF Export", NO EXCEL, NO GLOBAL NAV)
    // -------------------------------------------------------------------------

    @Test
    fun purchaseBillsAndSaleBills_bottomDockShowsOnlyPdfExportAndAddButton_noExcelWording() {
        val supplier = PartyEntity(
            id = 1L,
            name = "OJB HERBALS PVT LTD",
            area = "Kolkata",
            partyGroup = "Suppliers",
            balance = 84982.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "Last Bill: 03 Dec, 26"
        )
        val purchaseBill = VoucherEntity(
            id = 10L,
            partyId = 1L,
            partyName = supplier.name,
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PB-0001",
            dateLabel = "03 Dec, 26",
            isoDate = "2026-12-03",
            amount = 10148.0,
            paidAmount = 0.0,
            remainingBalance = 10148.0,
            status = "UNPAID"
        )

        var mode = SalesDocMode.PURCHASE
        val modeState = androidx.compose.runtime.mutableStateOf(mode)

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = modeState.value,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = listOf(purchaseBill),
                    parties = listOf(supplier),
                    availableGroups = listOf("All Groups", "Suppliers"),
                    companyProfile = sampleCompany(),
                    voucherLineItems = sampleLineItems(10L, 8600.0, 860.0, 10.0),
                    primaryBank = sampleBank(),
                    referenceDate = decDate(5),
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

        // Purchase Bills bottom dock: ONLY "PDF Export" and "+ Add Purchase"
        composeTestRule.onNodeWithTag("sale_invoices_bottom_dock").assertIsDisplayed()
        composeTestRule.onNodeWithText("PDF Export").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add Purchase").assertIsDisplayed()

        // Strictly zero Excel options or global 5-item bottom nav labels
        composeTestRule.onAllNodesWithText("Excel", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Pay-In").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Pay-Out").assertCountEquals(0)

        // Switch to Sale Bills: exact "PDF Export" and "+ Add Sale", zero Excel options
        composeTestRule.runOnUiThread { modeState.value = SalesDocMode.SALE }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("PDF Export").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add Sale").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Excel", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    // -------------------------------------------------------------------------
    // 4. TASK 4: REAL PURCHASE BILLS PDF ZIP EXPORT (EVERY PDF INSPECTED)
    // -------------------------------------------------------------------------

    @Test
    fun purchaseBills_bulkPdfZipExport_createsValidZipWithAllIndividualPdfsAndCleansTempFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDownloads = File(context.cacheDir, "test_downloads_purchase_${System.nanoTime()}").apply { mkdirs() }
        try {
            val supplier = PartyEntity(
                id = 1L,
                name = "OJB HERBALS PVT LTD",
                area = "Kolkata",
                partyGroup = "Suppliers",
                phone = "9830011223",
                gstin = "19AAACO1234K1Z2",
                billingAddress = "18 Industrial Estate, Kolkata",
                state = "West Bengal (19)",
                balance = 84982.0,
                type = PartyType.PAYABLE,
                lastBillLabel = "Last Bill: 05 Dec, 26"
            )
            val pb1 = VoucherEntity(
                id = 1L,
                partyId = 1L,
                partyName = supplier.name,
                partyGstin = supplier.gstin,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0001",
                dateLabel = "03 Dec, 26",
                isoDate = "2026-12-03",
                taxableValue = 8600.0,
                cgst = 774.0,
                sgst = 774.0,
                amount = 10148.0,
                paidAmount = 0.0,
                remainingBalance = 10148.0,
                status = "UNPAID"
            )
            val pb2 = VoucherEntity(
                id = 2L,
                partyId = 1L,
                partyName = supplier.name,
                partyGstin = supplier.gstin,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0002",
                dateLabel = "04 Dec, 26",
                isoDate = "2026-12-04",
                taxableValue = 63418.64,
                cgst = 5707.68,
                sgst = 5707.68,
                amount = 74834.0,
                paidAmount = 20000.0,
                remainingBalance = 54834.0,
                status = "PARTIAL"
            )
            val pb3 = VoucherEntity(
                id = 3L,
                partyId = 1L,
                partyName = supplier.name,
                partyGstin = supplier.gstin,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0003",
                dateLabel = "05 Dec, 26",
                isoDate = "2026-12-05",
                taxableValue = 5000.0,
                cgst = 450.0,
                sgst = 450.0,
                amount = 5900.0,
                paidAmount = 5900.0,
                remainingBalance = 0.0,
                status = "PAID"
            )

            val progressEvents = mutableListOf<Triple<Int, Int, String>>()
            val exportInputs = listOf(
                BulkPdfZipExporter.BulkPdfBillInput(pb1, supplier, sampleLineItems(1L, 8600.0, 860.0, 10.0)),
                BulkPdfZipExporter.BulkPdfBillInput(pb2, supplier, sampleLineItems(2L, 63418.64, 634.19, 100.0)),
                BulkPdfZipExporter.BulkPdfBillInput(pb3, supplier, sampleLineItems(3L, 5000.0, 500.0, 10.0))
            )

            val result = BulkPdfZipExporter.exportBillsToDownloadsZip(
                context = context,
                docMode = SalesDocMode.PURCHASE,
                companyName = "BLUEBIRD ENTERPRISE",
                companyProfile = sampleCompany(),
                primaryBank = sampleBank(),
                items = exportInputs,
                exportDate = decDate(5),
                timeZone = istZone,
                overrideDownloadsDir = tempDownloads,
                pdfGenerator = jvmTestPdfWriter,
                onProgress = { c, t, doc -> progressEvents.add(Triple(c, t, doc)) }
            ).getOrThrow()

            assertEquals("BUILDxGST_Purchase_Bills_20261205.zip", result.zipFileName)
            assertEquals(3, result.pdfCount)
            assertEquals(listOf("PB-0001.pdf", "PB-0002.pdf", "PB-0003.pdf"), result.entryNames)
            assertEquals(3, progressEvents.size)
            assertEquals(Triple(3, 3, "PB-0003"), progressEvents.last())

            val zipFile = File(result.localFilePath!!)
            assertTrue("ZIP file must exist on disk", zipFile.exists())
            assertTrue("ZIP file must be non-empty", zipFile.length() > 300L)

            // Inspect EVERY PDF inside the ZIP
            ZipFile(zipFile).use { zf ->
                assertEquals(3, zf.size())
                listOf("PB-0001.pdf", "PB-0002.pdf", "PB-0003.pdf").forEach { name ->
                    val entry = zf.getEntry(name)
                    assertNotNull("Missing PDF entry: $name", entry)
                    val bytes = zf.getInputStream(entry).readBytes()
                    assertTrue("$name too small (${bytes.size} bytes)", bytes.size > 200)
                    val content = String(bytes, Charsets.UTF_8)
                    assertTrue("$name must start with %PDF-", content.startsWith("%PDF-"))
                    assertTrue("$name must end with %%EOF", content.trimEnd().endsWith("%%EOF"))
                    assertTrue("$name must include company name", content.contains("BLUEBIRD ENTERPRISE"))
                    assertTrue("$name must include supplier name", content.contains("OJB HERBALS PVT LTD"))
                    assertTrue("$name must include HSN code", content.contains("30049011"))
                    assertTrue("$name must include bill number", content.contains(name.removeSuffix(".pdf")))
                }
            }

            // Confirm staging temp files were cleaned up
            val stagingDir = File(context.cacheDir, "bulk_pdf_zip_tmp")
            assertTrue(
                "Staging directory should be empty or removed",
                !stagingDir.exists() || stagingDir.listFiles().isNullOrEmpty()
            )
        } finally {
            tempDownloads.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 5. TASK 5: REAL SALE BILLS PDF ZIP EXPORT
    // -------------------------------------------------------------------------

    @Test
    fun saleBills_bulkPdfZipExport_createsValidZipWithDescriptiveFilenameAndValidPdfs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDownloads = File(context.cacheDir, "test_downloads_sale_${System.nanoTime()}").apply { mkdirs() }
        try {
            val customer = PartyEntity(
                id = 20L,
                name = "METRO MEDICAL STORES",
                area = "Durgapur",
                partyGroup = "Retailers",
                phone = "9830299887",
                gstin = "19AABCM7788E1Z1",
                billingAddress = "City Centre, Durgapur",
                state = "West Bengal (19)",
                balance = 11800.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Last Bill: 05 Dec, 26"
            )
            val inv1 = VoucherEntity(
                id = 501L,
                partyId = 20L,
                partyName = customer.name,
                partyGstin = customer.gstin,
                voucherType = VoucherType.SALE,
                voucherNumber = "INV-0001",
                dateLabel = "04 Dec, 26",
                isoDate = "2026-12-04",
                taxableValue = 10000.0,
                cgst = 900.0,
                sgst = 900.0,
                amount = 11800.0,
                paidAmount = 5000.0,
                remainingBalance = 6800.0,
                status = "PARTIAL"
            )
            val inv2 = VoucherEntity(
                id = 502L,
                partyId = 20L,
                partyName = customer.name,
                partyGstin = customer.gstin,
                voucherType = VoucherType.SALE,
                voucherNumber = "INV-0002",
                dateLabel = "05 Dec, 26",
                isoDate = "2026-12-05",
                taxableValue = 4000.0,
                cgst = 360.0,
                sgst = 360.0,
                amount = 4720.0,
                paidAmount = 4720.0,
                remainingBalance = 0.0,
                status = "PAID"
            )

            val result = BulkPdfZipExporter.exportBillsToDownloadsZip(
                context = context,
                docMode = SalesDocMode.SALE,
                companyName = "BLUEBIRD ENTERPRISE",
                companyProfile = sampleCompany(),
                primaryBank = sampleBank(),
                items = listOf(
                    BulkPdfZipExporter.BulkPdfBillInput(inv1, customer, sampleLineItems(501L, 10000.0, 1000.0, 10.0)),
                    BulkPdfZipExporter.BulkPdfBillInput(inv2, customer, sampleLineItems(502L, 4000.0, 800.0, 5.0))
                ),
                exportDate = decDate(5),
                timeZone = istZone,
                overrideDownloadsDir = tempDownloads,
                pdfGenerator = jvmTestPdfWriter
            ).getOrThrow()

            assertEquals("BUILDxGST_Sale_Bills_20261205.zip", result.zipFileName)
            assertEquals(2, result.pdfCount)
            assertEquals(listOf("INV-0001.pdf", "INV-0002.pdf"), result.entryNames)

            ZipFile(File(result.localFilePath!!)).use { zf ->
                assertEquals(2, zf.size())
                listOf("INV-0001.pdf", "INV-0002.pdf").forEach { name ->
                    val content = String(zf.getInputStream(zf.getEntry(name)).readBytes(), Charsets.UTF_8)
                    assertTrue(content.startsWith("%PDF-"))
                    assertTrue(content.contains("BLUEBIRD ENTERPRISE"))
                    assertTrue(content.contains("METRO MEDICAL STORES"))
                    assertTrue(content.contains(name.removeSuffix(".pdf")))
                }
            }
        } finally {
            tempDownloads.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 6. FILTERED EXPORTS VIA UI BUTTON (DATE + GROUP + SEARCH + STATUS + EMPTY STATE)
    // -------------------------------------------------------------------------

    @Test
    fun filteredPurchaseExport_respectsDateGroupSearchAndStatusFilters_andHandlesEmptyCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDownloads = File(context.cacheDir, "test_downloads_filtered_${System.nanoTime()}").apply { mkdirs() }
        try {
            val supplierA = PartyEntity(id = 1L, name = "OJB HERBALS PVT LTD", area = "Kolkata", partyGroup = "Suppliers", balance = 10148.0, type = PartyType.PAYABLE, lastBillLabel = "Last Bill: 04 Dec, 26")
            val supplierB = PartyEntity(id = 2L, name = "EASTERN PACKAGING", area = "Howrah", partyGroup = "Packaging", balance = 5000.0, type = PartyType.PAYABLE, lastBillLabel = "Last Bill: 04 Dec, 26")

            val decUnpaidSupplierA = VoucherEntity(
                id = 1L, partyId = 1L, partyName = supplierA.name, voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0001", dateLabel = "03 Dec, 26", isoDate = "2026-12-03",
                amount = 10148.0, paidAmount = 0.0, remainingBalance = 10148.0, status = "UNPAID"
            )
            val decPaidSupplierA = VoucherEntity(
                id = 2L, partyId = 1L, partyName = supplierA.name, voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0002", dateLabel = "04 Dec, 26", isoDate = "2026-12-04",
                amount = 12000.0, paidAmount = 12000.0, remainingBalance = 0.0, status = "PAID"
            )
            val decUnpaidSupplierB = VoucherEntity(
                id = 3L, partyId = 2L, partyName = supplierB.name, voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0003", dateLabel = "04 Dec, 26", isoDate = "2026-12-04",
                amount = 5000.0, paidAmount = 0.0, remainingBalance = 5000.0, status = "UNPAID"
            )
            val novUnpaidSupplierA = VoucherEntity(
                id = 4L, partyId = 1L, partyName = supplierA.name, voucherType = VoucherType.PURCHASE,
                voucherNumber = "PB-0000-NOV", dateLabel = "15 Nov, 26", isoDate = "2026-11-15",
                amount = 9000.0, paidAmount = 0.0, remainingBalance = 9000.0, status = "UNPAID"
            )

            val feedbackMessages = mutableListOf<String>()

            composeTestRule.setContent {
                BuildXGstTheme {
                    SaleInvoicesScreen(
                        docMode = SalesDocMode.PURCHASE,
                        companyName = "BLUEBIRD ENTERPRISE",
                        vouchers = listOf(decUnpaidSupplierA, decPaidSupplierA, decUnpaidSupplierB, novUnpaidSupplierA),
                        parties = listOf(supplierA, supplierB),
                        availableGroups = listOf("All Groups", "Suppliers", "Packaging"),
                        companyProfile = sampleCompany(),
                        voucherLineItems = sampleLineItems(1L, 8600.0, 860.0, 10.0) +
                            sampleLineItems(2L, 10169.49, 1016.95, 10.0) +
                            sampleLineItems(3L, 4237.29, 423.73, 10.0),
                        primaryBank = sampleBank(),
                        referenceDate = decDate(5),
                        timeZone = istZone,
                        exportDownloadsDirOverride = tempDownloads,
                        exportPdfGeneratorOverride = jvmTestPdfWriter,
                        onBack = {},
                        onAddSaleClick = {},
                        onEditInvoiceClick = {},
                        onRecordPaymentClick = {},
                        onShowFeedback = { msg -> feedbackMessages.add(msg) }
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Active default date filter is Dec 2026 (excludes PB-0000-NOV).
            // Apply Group = "Suppliers" AND Status = "Overdue/Unpaid" AND Search = "OJB" -> matches ONLY PB-0001!
            composeTestRule.onNodeWithTag("sale_group_dropdown").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Suppliers").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("sale_tab_overdue").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("sale_invoices_search_input").performTextInput("OJB")
            composeTestRule.waitForIdle()

            // Tap real PDF Export button
            composeTestRule.onNodeWithTag("sale_invoices_export_button").performClick()
            composeTestRule.waitUntil(timeoutMillis = 10_000L) {
                feedbackMessages.any { it.contains("Exported 1 PDF") }
            }

            val exportedZips = tempDownloads.listFiles { f -> f.extension == "zip" }.orEmpty()
            assertEquals(1, exportedZips.size)
            ZipFile(exportedZips.first()).use { zf ->
                assertEquals(1, zf.size())
                assertNotNull(zf.getEntry("PB-0001.pdf"))
                assertEquals(null, zf.getEntry("PB-0002.pdf"))
                assertEquals(null, zf.getEntry("PB-0003.pdf"))
                assertEquals(null, zf.getEntry("PB-0000-NOV.pdf"))
            }

            // Empty filter result -> shows clear feedback, does NOT create another ZIP
            composeTestRule.onNodeWithTag("sale_invoices_search_input").performTextInput("NONEXISTENT_XYZ")
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("sale_invoices_export_button").performClick()
            composeTestRule.waitForIdle()

            assertTrue(
                "Expected empty-export message in $feedbackMessages",
                feedbackMessages.any { it.contains("No matching", ignoreCase = true) }
            )
            assertEquals(1, tempDownloads.listFiles { f -> f.extension == "zip" }.orEmpty().size)
        } finally {
            tempDownloads.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 7. SCALE TEST: 110+ BILLS -> ZERO MISSING, ZERO DUPLICATES, CLEAN TEMP FILES
    // -------------------------------------------------------------------------

    @Test
    fun bulkPdfZipExport_moreThan100Bills_containsAll110DistinctValidPdfsWithNoDuplicates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDownloads = File(context.cacheDir, "test_downloads_110_${System.nanoTime()}").apply { mkdirs() }
        try {
            val supplier = PartyEntity(
                id = 99L,
                name = "NATIONAL PHARMA SUPPLY CORP",
                area = "Kolkata",
                partyGroup = "Suppliers",
                gstin = "19AAACN9999K1Z5",
                balance = 550000.0,
                type = PartyType.PAYABLE,
                lastBillLabel = "Last Bill: 04 Dec, 26"
            )
            val count = 110
            val inputs = (1..count).map { idx ->
                val billNo = "PB-${String.format(Locale.US, "%04d", idx)}"
                val voucher = VoucherEntity(
                    id = idx.toLong(),
                    partyId = supplier.id,
                    partyName = supplier.name,
                    partyGstin = supplier.gstin,
                    voucherType = VoucherType.PURCHASE,
                    voucherNumber = billNo,
                    dateLabel = "04 Dec, 26",
                    isoDate = "2026-12-04",
                    taxableValue = 4237.29,
                    cgst = 381.36,
                    sgst = 381.35,
                    amount = 5000.0,
                    paidAmount = 0.0,
                    remainingBalance = 5000.0,
                    status = "UNPAID"
                )
                BulkPdfZipExporter.BulkPdfBillInput(
                    voucher = voucher,
                    party = supplier,
                    lineItems = sampleLineItems(idx.toLong(), 4237.29, 423.73, 10.0)
                )
            }

            var lastCompleted = 0
            val result = BulkPdfZipExporter.exportBillsToDownloadsZip(
                context = context,
                docMode = SalesDocMode.PURCHASE,
                companyName = "BLUEBIRD ENTERPRISE",
                companyProfile = sampleCompany(),
                primaryBank = sampleBank(),
                items = inputs,
                exportDate = decDate(5),
                timeZone = istZone,
                overrideDownloadsDir = tempDownloads,
                pdfGenerator = jvmTestPdfWriter,
                onProgress = { c, t, _ ->
                    assertEquals(count, t)
                    lastCompleted = c
                }
            ).getOrThrow()

            assertEquals(count, lastCompleted)
            assertEquals(count, result.pdfCount)
            assertEquals(count, result.entryNames.distinct().size)

            ZipFile(File(result.localFilePath!!)).use { zf ->
                assertEquals(count, zf.size())
                val seen = HashSet<String>()
                for (idx in 1..count) {
                    val expectedName = "PB-${String.format(Locale.US, "%04d", idx)}.pdf"
                    assertTrue("Duplicate entry $expectedName", seen.add(expectedName))
                    val entry = zf.getEntry(expectedName)
                    assertNotNull("Missing entry $expectedName", entry)
                    val bytes = zf.getInputStream(entry).readBytes()
                    assertTrue("$expectedName invalid PDF header", bytes.size > 200 && String(bytes.copyOfRange(0, 5), Charsets.US_ASCII) == "%PDF-")
                }
            }

            // Empty input fails gracefully
            val emptyRes = BulkPdfZipExporter.exportBillsToDownloadsZip(
                context = context,
                docMode = SalesDocMode.PURCHASE,
                companyName = "BLUEBIRD ENTERPRISE",
                companyProfile = sampleCompany(),
                primaryBank = sampleBank(),
                items = emptyList(),
                overrideDownloadsDir = tempDownloads
            )
            assertFalse("Empty export should return failure", emptyRes.isSuccess)
        } finally {
            tempDownloads.deleteRecursively()
        }
    }
}
