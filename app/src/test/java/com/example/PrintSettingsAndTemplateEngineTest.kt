package com.example

import android.content.Context
import android.print.PrintAttributes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.BankAccountEntity
import com.example.data.FirmSettingsEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.ui.screens.settings.SettingsPrintScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.util.InvoiceDocumentPlanner
import com.example.util.InvoicePdfPrinter
import com.example.util.PrintColumnMasterLocks
import com.example.util.TemplateArchitecture
import com.example.util.WindowsPrintCatalog
import com.example.util.WindowsPrintSettings
import com.example.viewmodel.CompanyProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class PrintSettingsAndTemplateEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleBluebirdVoucher(): Pair<VoucherEntity, List<VoucherLineItemEntity>> {
        val voucher = VoucherEntity(
            id = 101L,
            voucherNumber = "INV-001",
            voucherType = VoucherType.SALE,
            partyId = 10L,
            partyName = "NEW MAA JOGAT GOURI (LOUIS) - BENACHITY",
            partyGstin = "",
            dateLabel = "2026-12-04",
            timeLabel = "17:29",
            dueDate = "2027-01-03",
            placeOfSupply = "West Bengal (19)",
            paymentMode = "CREDIT",
            amount = 1043.00,
            paidAmount = 0.0,
            remainingBalance = 1043.00,
            taxableValue = 883.90,
            cgst = 79.55,
            sgst = 79.55,
            igst = 0.0,
            cessAmount = 0.0,
            gstPercent = 18,
            discountAmount = 447.00,
            roundOff = 0.0,
            isInterState = false,
            status = "UNPAID"
        )
        val items = listOf(
            VoucherLineItemEntity(
                id = 1L,
                voucherId = 101L,
                itemId = 1001L,
                itemName = "LOUIS BODY OIL 525ML @ 280",
                itemCode = "LBO-525",
                hsnCode = "33049990",
                batchNo = "B2026A",
                expDate = "12/2028",
                qty = 2.0,
                unit = "PCS",
                mrp = 280.0,
                rate = 280.0,
                discountPercent = 30.0,
                discountAmount = 168.0,
                taxableAmount = 332.21,
                gstRate = 18.0,
                cgst = 29.90,
                sgst = 29.90,
                igst = 0.0,
                totalAmount = 392.00
            ),
            VoucherLineItemEntity(
                id = 2L,
                voucherId = 101L,
                itemId = 1002L,
                itemName = "LOUIS BODY OIL 250ML @155",
                itemCode = "LBO-250",
                hsnCode = "33049990",
                batchNo = "B2026B",
                expDate = "11/2028",
                qty = 6.0,
                unit = "PCS",
                mrp = 155.0,
                rate = 155.0,
                discountPercent = 30.0,
                discountAmount = 279.0,
                taxableAmount = 551.69,
                gstRate = 18.0,
                cgst = 49.65,
                sgst = 49.65,
                igst = 0.0,
                totalAmount = 651.00
            )
        )
        return voucher to items
    }

    private fun sampleBank(): BankAccountEntity = BankAccountEntity(
        id = 1L,
        bankName = "STATE BANK OF INDIA",
        accountNumber = "896532658952",
        ifscCode = "SVBGT1254",
        upiId = "BLUT@SBI",
        accountHolderName = "BLUEBIRD ENTERPRISE"
    )

    private fun sampleMeta(): InvoicePdfPrinter.InvoicePartyMeta = InvoicePdfPrinter.InvoicePartyMeta(
        companyAddress = "5/15, VIDYASAGAR PALLY, BENACHITY",
        companyPhone = "9734287678",
        companyEmail = "RATHINSENDGP@GMAIL.COM",
        companyState = "West Bengal (19)",
        partyAddress = "DESAI MARKET, BENACHITY, Durgapur, West Bengal - 713213 India",
        partyPhone = "9830011223",
        partyState = "West Bengal (19)"
    )

    @Test
    fun testPerFirmPersistenceIsolationAndFullFieldRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firmAKey = "firm_alpha_test"
        val firmBKey = "firm_beta_test"

        val customColsA = WindowsPrintSettings.defaultPrintColumns().map { col ->
            when (col.key) {
                "col_code" -> col.copy(show = true, width = 120)
                "col_mrp" -> col.copy(show = false)
                else -> col
            }
        }
        val settingsA = WindowsPrintSettings(
            printerType = "laser",
            templateId = "executive",
            masterOption = "A4_LANDSCAPE",
            companyNameSize = "Large (16pt)",
            invoiceTextSize = "Compact (8pt)",
            topMarginMm = 18,
            printLegalName = true,
            includeGstin = true,
            includeContactEmail = false,
            copyStampMode = "ORIGINAL",
            stretchItemTable = true,
            showProductImage = true,
            showQuantitySummation = true,
            displayDecimals = true,
            displayDecimalPlaces = 2,
            minLineRows = 12,
            displayTaxSummary = true,
            printAmountInWords = true,
            includeYouSavedBanner = true,
            showTotalMrpDiscount = true,
            showBankQr = true,
            printTerms = true,
            defaultTermsText = "1. Payment due within 15 days.\n2. Subject to Durgapur jurisdiction.",
            printDispatchVerification = true,
            showSignatoryBox = true,
            authSignatoryName = "Rathin Sen",
            signatoryRole = "Proprietor",
            signatoryActive = true,
            signatureImage = "data:image/png;base64,iVBORw0KGgo=",
            signatureFileName = "rathin_sign.png",
            preparedByName = "Amit",
            checkedByName = "Sumit",
            docTitles = WindowsPrintSettings.DEFAULT_DOC_TITLES + ("SALE_INVOICE" to "GST TAX BILL"),
            columns = customColsA,
            updatedAt = 2000L
        )
        val settingsB = WindowsPrintSettings(
            printerType = "laser",
            templateId = "tally",
            masterOption = "A5_PORTRAIT",
            displayDecimals = false,
            copyStampMode = "TRIPLICATE",
            showSignatoryBox = false,
            authSignatoryName = "Beta Manager",
            updatedAt = 2000L
        )

        settingsA.saveForFirm(context, firmAKey)
        settingsB.saveForFirm(context, firmBKey)

        val reloadedA = WindowsPrintSettings.loadForFirm(context, firmSettings = FirmSettingsEntity(firmAKey), firmKey = firmAKey)
        val reloadedB = WindowsPrintSettings.loadForFirm(context, firmSettings = FirmSettingsEntity(firmBKey), firmKey = firmBKey)

        // Firm A exact round-trip verification
        assertEquals("executive", reloadedA.templateId)
        assertEquals("A4_LANDSCAPE", reloadedA.effectiveMasterOption)
        assertEquals(18, reloadedA.topMarginMm)
        assertFalse(reloadedA.includeContactEmail)
        assertEquals("ORIGINAL", reloadedA.copyStampMode)
        assertEquals("Original for Recipient", reloadedA.copyStampLabel)
        assertTrue(reloadedA.stretchItemTable)
        assertTrue(reloadedA.showProductImage)
        assertEquals(12, reloadedA.minLineRows)
        assertEquals("Rathin Sen", reloadedA.authSignatoryName)
        assertEquals("Proprietor", reloadedA.signatoryRole)
        assertTrue(reloadedA.signatoryActive)
        assertEquals("data:image/png;base64,iVBORw0KGgo=", reloadedA.signatureImage)
        assertEquals("rathin_sign.png", reloadedA.signatureFileName)
        assertEquals("Amit", reloadedA.preparedByName)
        assertEquals("Sumit", reloadedA.checkedByName)
        assertEquals("GST TAX BILL", reloadedA.resolveDocumentTitle(VoucherType.SALE))
        assertTrue(reloadedA.columns.first { it.key == "col_code" }.show)
        assertEquals(120, reloadedA.columns.first { it.key == "col_code" }.width)
        assertFalse(reloadedA.columns.first { it.key == "col_mrp" }.show)

        // Firm B completely isolated from Firm A
        assertEquals("tally", reloadedB.templateId)
        assertEquals("A5_PORTRAIT", reloadedB.effectiveMasterOption)
        assertFalse(reloadedB.displayDecimals)
        assertEquals(0, reloadedB.effectiveDecimalPlaces)
        assertEquals("TRIPLICATE", reloadedB.copyStampMode)
        assertFalse(reloadedB.showSignatoryBox)
        assertEquals("Beta Manager", reloadedB.authSignatoryName)
        assertEquals("TAX INVOICE", reloadedB.resolveDocumentTitle(VoucherType.SALE))

        // Verify Room FirmSettingsEntity.extraSettingsJson newer timestamp wins over stale prefs
        val newerRoomJson = JSONObject().apply {
            put("printSettings", settingsB.copy(templateId = "minimal", updatedAt = 9999L).toJson())
        }.toString()
        val loadedFromRoom = WindowsPrintSettings.loadForFirm(
            context = context,
            firmSettings = FirmSettingsEntity(firmKey = firmBKey, extraSettingsJson = newerRoomJson),
            firmKey = firmBKey
        )
        assertEquals("minimal", loadedFromRoom.templateId)
    }

    @Test
    fun testAllFiveLaserTemplatesAndThermalGeometryAndPrintAttributes() {
        val (voucher, items) = sampleBluebirdVoucher()

        // 1. Modern B2B GST — A4 Portrait
        val modern = WindowsPrintSettings(templateId = "modern", masterOption = "A4_PORTRAIT")
        val modernPlan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = modern)
        assertEquals(TemplateArchitecture.MODERN_B2B_GST, modernPlan.architecture)
        assertEquals(595, modernPlan.geometry.pageWidthPt)
        assertEquals(842, modernPlan.geometry.pageHeightPt)
        assertFalse(modernPlan.geometry.isLandscape)
        assertEquals(PrintAttributes.MediaSize.ISO_A4.asPortrait(), InvoiceDocumentPlanner.buildPrintAttributes(modern).mediaSize)

        // 2. Landscape Ledger — forces Landscape even if masterOption was A4_PORTRAIT
        val landscape = WindowsPrintSettings(templateId = "landscape", masterOption = "A4_PORTRAIT")
        val landscapePlan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = landscape)
        assertEquals(TemplateArchitecture.LANDSCAPE_LEDGER, landscapePlan.architecture)
        assertEquals(842, landscapePlan.geometry.pageWidthPt)
        assertEquals(595, landscapePlan.geometry.pageHeightPt)
        assertTrue(landscapePlan.geometry.isLandscape)
        assertEquals(PrintAttributes.MediaSize.ISO_A4.asLandscape(), InvoiceDocumentPlanner.buildPrintAttributes(landscape).mediaSize)

        // 3. Tally Classical — Rule 46 CGST legal title + A5 Portrait geometry
        val tally = WindowsPrintSettings(templateId = "tally", masterOption = "A5_PORTRAIT")
        val tallyPlan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = tally)
        assertEquals(TemplateArchitecture.TALLY_CLASSICAL, tallyPlan.architecture)
        assertEquals("TAX INVOICE (RULE 46 CGST)", tallyPlan.legalHeaderTitle)
        assertEquals(420, tallyPlan.geometry.pageWidthPt)
        assertEquals(595, tallyPlan.geometry.pageHeightPt)
        assertTrue(tallyPlan.geometry.isA5)
        assertEquals(PrintAttributes.MediaSize.ISO_A5.asPortrait(), InvoiceDocumentPlanner.buildPrintAttributes(tally).mediaSize)

        // 4. Executive Theme — A5 Landscape geometry
        val executive = WindowsPrintSettings(templateId = "executive", masterOption = "A5_LANDSCAPE")
        val executivePlan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = executive)
        assertEquals(TemplateArchitecture.EXECUTIVE_THEME, executivePlan.architecture)
        assertEquals(595, executivePlan.geometry.pageWidthPt)
        assertEquals(420, executivePlan.geometry.pageHeightPt)
        assertTrue(executivePlan.geometry.isA5 && executivePlan.geometry.isLandscape)
        assertEquals(PrintAttributes.MediaSize.ISO_A5.asLandscape(), InvoiceDocumentPlanner.buildPrintAttributes(executive).mediaSize)

        // 5. Minimal Tax — A4 Portrait
        val minimal = WindowsPrintSettings(templateId = "minimal", masterOption = "A4_PORTRAIT")
        val minimalPlan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = minimal)
        assertEquals(TemplateArchitecture.MINIMAL_TAX, minimalPlan.architecture)
        assertEquals("TAX INVOICE", minimalPlan.legalHeaderTitle)

        // 6. Thermal 80mm & 58mm
        val thermal80 = WindowsPrintSettings(printerType = "thermal", templateId = "thermal_3inch", thermalWidth = "80mm")
        val t80Plan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = thermal80)
        assertEquals(TemplateArchitecture.THERMAL_80MM, t80Plan.architecture)
        assertEquals(226, t80Plan.geometry.pageWidthPt)
        assertTrue(t80Plan.geometry.isThermal)
        assertEquals("THERMAL_80MM", InvoiceDocumentPlanner.buildPrintAttributes(thermal80).mediaSize?.id)

        val thermal58 = WindowsPrintSettings(printerType = "thermal", templateId = "thermal_2inch", thermalWidth = "58mm")
        val t58Plan = InvoiceDocumentPlanner.buildPlan("BLUEBIRD ENTERPRISE", "19GFRTGDHY12FRSZI", "TAX INVOICE", voucher, items, sampleBank(), meta = sampleMeta(), settings = thermal58)
        assertEquals(TemplateArchitecture.THERMAL_58MM, t58Plan.architecture)
        assertEquals(164, t58Plan.geometry.pageWidthPt)
        assertEquals("THERMAL_58MM", InvoiceDocumentPlanner.buildPrintAttributes(thermal58).mediaSize?.id)
    }

    @Test
    fun testAll25ColumnsVisibilityReorderWidthsRequiredAndMasterOffLocks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (voucher, items) = sampleBluebirdVoucher()
        val stockMap = mapOf(
            1001L to StockItemEntity(
                id = 1001L,
                name = "LOUIS BODY OIL 525ML @ 280",
                itemCode = "LBO-525",
                barcode = "8901234567890",
                hsnCode = "33049990",
                unit = "PCS",
                quantity = 50,
                salePrice = 280.0,
                brand = "LOUIS",
                category = "Body Care"
            )
        )

        // Case A: Attempt to hide col_name (Required) and enable col_batch/col_exp while Master OFF
        val reversedAndModified = WindowsPrintSettings.defaultPrintColumns()
            .map { col ->
                when (col.key) {
                    "col_name" -> col.copy(show = false, width = 260) // MUST stay visible
                    "col_batch" -> col.copy(show = true, width = 100) // Master OFF -> MUST be excluded
                    "col_exp" -> col.copy(show = true, width = 95)    // Master OFF -> MUST be excluded
                    "col_hsn" -> col.copy(show = true, width = 140)
                    else -> col
                }
            }
            .let { list ->
                // Reorder: move col_hsn ahead of col_name
                val hsn = list.first { it.key == "col_hsn" }
                listOf(hsn) + list.filter { it.key != "col_hsn" }
            }

        val settings = WindowsPrintSettings(templateId = "modern", columns = reversedAndModified)
        val masterOffLocks = PrintColumnMasterLocks(batchEnabled = false, expiryEnabled = false)
        val planLocked = InvoiceDocumentPlanner.buildPlan(
            companyName = "BLUEBIRD ENTERPRISE",
            companyGstin = "19GFRTGDHY12FRSZI",
            explicitDocTitle = "TAX INVOICE",
            voucher = voucher,
            lineItems = items,
            settings = settings,
            masterLocks = masterOffLocks,
            stockItemsById = stockMap
        )

        val keysLocked = planLocked.columns.map { it.key }
        assertEquals("col_hsn", keysLocked.first()) // Custom reorder preserved!
        assertTrue("col_name must always remain visible", "col_name" in keysLocked)
        assertFalse("col_batch must be hidden when Master OFF", "col_batch" in keysLocked)
        assertFalse("col_exp must be hidden when Master OFF", "col_exp" in keysLocked)

        // Exact width partition with zero overlap
        assertEquals(0f, planLocked.columns.first().leftPt, 0.01f)
        assertEquals(planLocked.geometry.contentWidth, planLocked.columns.last().rightPt, 0.01f)
        for (i in 0 until planLocked.columns.lastIndex) {
            assertEquals(planLocked.columns[i].rightPt, planLocked.columns[i + 1].leftPt, 0.01f)
            assertTrue(planLocked.columns[i].widthPt > 0f)
        }

        // Case B: Enable ALL 25 columns with Master Batch & Expiry ON via SettingsPrefsStore
        val firmKey = "firm_batch_enabled"
        SettingsPrefsStore.saveJson(
            context,
            WindowsPrintSettings.PREF_KEY_ITEM,
            JSONObject().apply {
                put("trackBatchNo", true)
                put("trackExpiryDate", true)
            },
            firmKey
        )
        val loadedLocks = WindowsPrintSettings.loadMasterColumnLocks(context, firmKey = firmKey)
        assertTrue(loadedLocks.batchEnabled)
        assertTrue(loadedLocks.expiryEnabled)

        val all25Visible = WindowsPrintSettings.defaultPrintColumns().map { it.copy(show = true) }
        val planAll25 = InvoiceDocumentPlanner.buildPlan(
            companyName = "BLUEBIRD ENTERPRISE",
            companyGstin = "19GFRTGDHY12FRSZI",
            explicitDocTitle = "TAX INVOICE",
            voucher = voucher,
            lineItems = items,
            settings = WindowsPrintSettings(templateId = "landscape", columns = all25Visible),
            masterLocks = loadedLocks,
            stockItemsById = stockMap
        )
        assertEquals(25, planAll25.columns.size)
        val firstRow = planAll25.rows.first()
        assertEquals("1", firstRow.cells["col_sl"])
        assertEquals("LBO-525", firstRow.cells["col_code"])
        assertEquals("33049990", firstRow.cells["col_hsn"])
        assertEquals("B2026A", firstRow.cells["col_batch"])
        assertEquals("12/2028", firstRow.cells["col_exp"])
        assertEquals("LOUIS", firstRow.cells["col_model"])
        assertEquals("Body Care", firstRow.cells["col_size"])
        assertEquals("8901234567890", firstRow.cells["col_barcode"])
        assertEquals("29.90", firstRow.cells["col_cgst_amt"])
        assertEquals("29.90", firstRow.cells["col_sgst_amt"])
        assertEquals("59.80", firstRow.cells["col_tax_total"])
        assertEquals("392.00", firstRow.cells["col_total"])
    }

    @Test
    fun testAll12DocumentTypesAndCustomTitleAliases() {
        val customTitles = mapOf(
            "SALE_INVOICE" to "RETAIL TAX INVOICE",
            "BILL_OF_SUPPLY" to "COMPOSITION BILL",
            "PURCHASE_BILL" to "INWARD PURCHASE BILL",
            "CREDIT_NOTE" to "SALES CREDIT MEMO",
            "DEBIT_NOTE" to "PURCHASE DEBIT MEMO",
            "SALE_ORDER" to "CUSTOMER SO",
            "PURCHASE_ORDER" to "VENDOR PO",
            "ESTIMATE" to "PRICE QUOTE",
            "PROFORMA" to "PROFORMA BILL",
            "DELIVERY_CHALLAN" to "DISPATCH CHALLAN",
            "PAYMENT_IN" to "OFFICIAL RECEIPT",
            "PAYMENT_OUT" to "SUPPLIER PAYOUT SLIP"
        )
        val settings = WindowsPrintSettings(docTitles = customTitles)
        val (_, items) = sampleBluebirdVoucher()

        val testCases = listOf(
            Triple(VoucherType.SALE, false, "RETAIL TAX INVOICE"),
            Triple(VoucherType.SALE, true, "COMPOSITION BILL"),
            Triple(VoucherType.PURCHASE, false, "INWARD PURCHASE BILL"),
            Triple(VoucherType.CREDIT_NOTE, false, "SALES CREDIT MEMO"),
            Triple(VoucherType.DEBIT_NOTE, false, "PURCHASE DEBIT MEMO"),
            Triple(VoucherType.SALE_ORDER, false, "CUSTOMER SO"),
            Triple(VoucherType.PURCHASE_ORDER, false, "VENDOR PO"),
            Triple(VoucherType.ESTIMATE, false, "PRICE QUOTE"),
            Triple(VoucherType.PROFORMA_INVOICE, false, "PROFORMA BILL"),
            Triple(VoucherType.DELIVERY_CHALLAN, false, "DISPATCH CHALLAN"),
            Triple(VoucherType.PAY_IN, false, "OFFICIAL RECEIPT"),
            Triple(VoucherType.PAY_OUT, false, "SUPPLIER PAYOUT SLIP")
        )
        assertEquals(12, WindowsPrintCatalog.ALL_TWELVE_DOCUMENT_SPECS.size)

        testCases.forEach { (vType, isBos, expectedTitle) ->
            val v = VoucherEntity(
                id = 500L,
                voucherNumber = "DOC-500",
                voucherType = vType,
                partyName = "OJB HERBALS PVT LTD",
                dateLabel = "2026-12-04",
                amount = 1043.0,
                status = "UNPAID",
                isBillOfSupply = isBos,
                paymentMode = "UPI",
                referenceNumber = "UTR123456"
            )
            val plan = InvoiceDocumentPlanner.buildPlan(
                companyName = "BLUEBIRD ENTERPRISE",
                companyGstin = "19GFRTGDHY12FRSZI",
                explicitDocTitle = "",
                voucher = v,
                lineItems = if (vType == VoucherType.PAY_IN || vType == VoucherType.PAY_OUT) emptyList() else items,
                settings = settings
            )
            assertEquals("Title mismatch for $vType (bos=$isBos)", expectedTitle, plan.displayTitle)
            if (vType == VoucherType.PAY_IN || vType == VoucherType.PAY_OUT) {
                assertNotNull("Payment doc $vType must build PaymentReceiptSummary", plan.paymentReceipt)
                assertEquals(vType == VoucherType.PAY_OUT, plan.paymentReceipt!!.isPaymentOut)
                assertTrue(plan.rows.isEmpty())
            } else {
                assertNull(plan.paymentReceipt)
                assertEquals(2, plan.rows.size)
            }
            if (plan.spec.isPurchase) {
                assertEquals("DETAILS OF SUPPLIER | VENDOR:", plan.partyHeading)
            } else {
                assertEquals("DETAILS OF RECEIVER | BILLED TO:", plan.partyHeading)
            }
        }
    }

    @Test
    fun testGstFinancialReconciliationDecimalsAndRealOnlyYouSaved() {
        val (voucher, items) = sampleBluebirdVoucher()
        val plan = InvoiceDocumentPlanner.buildPlan(
            companyName = "BLUEBIRD ENTERPRISE",
            companyGstin = "19GFRTGDHY12FRSZI",
            explicitDocTitle = "TAX INVOICE",
            voucher = voucher,
            lineItems = items,
            primaryBank = sampleBank(),
            meta = sampleMeta(),
            settings = WindowsPrintSettings(displayDecimals = true, displayDecimalPlaces = 2)
        )

        // Exact screenshot reconciliation
        assertEquals(1043.00, plan.financials.grossSubTotal, 0.01)
        assertEquals(1490.00, plan.financials.totalMrp, 0.01)
        assertEquals(447.00, plan.financials.totalDiscount, 0.01)
        assertEquals(883.90, plan.financials.netTaxableValue, 0.01)
        assertEquals(79.55, plan.financials.totalCgst, 0.01)
        assertEquals(79.55, plan.financials.totalSgst, 0.01)
        assertEquals(159.10, plan.financials.totalTax, 0.01)
        assertEquals(1043.00, plan.financials.grandTotal, 0.01)
        assertEquals(447.00, plan.financials.youSavedAmount, 0.01)
        assertEquals("Rupees One Thousand Forty Three Only", plan.financials.amountInWords)
        assertEquals(1, plan.financials.hsnSlabs.size)
        assertEquals("33049990", plan.financials.hsnSlabs.first().hsnCode)
        assertEquals(159.10, plan.financials.hsnSlabs.first().totalTax, 0.01)
        assertEquals(8.0, plan.financials.uomTotals["PCS"] ?: 0.0, 0.001)
        assertEquals("₹1,043.00", plan.totalRowCells["col_total"])

        // Zero-discount invoice MUST NEVER fabricate savings
        val zeroDiscVoucher = voucher.copy(amount = 500.0, taxableValue = 500.0, cgst = 0.0, sgst = 0.0, discountAmount = 0.0)
        val zeroDiscItem = items.first().copy(qty = 1.0, mrp = 500.0, rate = 500.0, discountPercent = 0.0, discountAmount = 0.0, taxableAmount = 500.0, cgst = 0.0, sgst = 0.0, totalAmount = 500.0)
        val zeroPlan = InvoiceDocumentPlanner.buildPlan(
            companyName = "BLUEBIRD ENTERPRISE",
            companyGstin = "19GFRTGDHY12FRSZI",
            explicitDocTitle = "TAX INVOICE",
            voucher = zeroDiscVoucher,
            lineItems = listOf(zeroDiscItem),
            settings = WindowsPrintSettings(displayDecimals = false)
        )
        assertEquals(0.0, zeroPlan.financials.youSavedAmount, 0.001)
        assertEquals(0, zeroPlan.decimalPlaces)
        assertEquals("500", zeroPlan.rows.first().cells["col_total"])
    }

    @Test
    fun testMultiPagePagination45RowsMultipleHsnSlabsMinRowsAndStretch() {
        val rates = listOf(5.0, 12.0, 18.0)
        val hsns = listOf("10063020", "33049990", "85171290")
        val items45 = (1..45).map { idx ->
            val slab = idx % 3
            val gst = rates[slab]
            val taxable = 100.0 * idx
            val tax = taxable * gst / 100.0
            VoucherLineItemEntity(
                id = idx.toLong(),
                voucherId = 900L,
                itemId = idx.toLong(),
                itemName = "LONG MULTI-LINE PRODUCT DESCRIPTION ITEM #$idx PREMIUM GRADE PACK OF 12 UNITS",
                hsnCode = hsns[slab],
                qty = 2.0,
                unit = "PCS",
                mrp = 120.0 * idx,
                rate = 100.0 * idx,
                discountPercent = 0.0,
                discountAmount = 0.0,
                taxableAmount = taxable,
                gstRate = gst,
                cgst = tax / 2.0,
                sgst = tax / 2.0,
                igst = 0.0,
                totalAmount = taxable + tax
            )
        }
        val voucher45 = VoucherEntity(
            id = 900L,
            voucherNumber = "INV-MULTI-045",
            voucherType = VoucherType.SALE,
            partyName = "ENTERPRISE DISTRIBUTORS LTD",
            dateLabel = "2026-12-04",
            amount = items45.sumOf { it.totalAmount },
            taxableValue = items45.sumOf { it.taxableAmount },
            cgst = items45.sumOf { it.cgst },
            sgst = items45.sumOf { it.sgst },
            status = "UNPAID"
        )

        listOf("A4_PORTRAIT", "A5_PORTRAIT").forEach { paper ->
            val plan = InvoiceDocumentPlanner.buildPlan(
                companyName = "BLUEBIRD ENTERPRISE",
                companyGstin = "19GFRTGDHY12FRSZI",
                explicitDocTitle = "TAX INVOICE",
                voucher = voucher45,
                lineItems = items45,
                primaryBank = sampleBank(),
                meta = sampleMeta(),
                settings = WindowsPrintSettings(templateId = "modern", masterOption = paper)
            )
            assertTrue("Expected multi-page for 45 rows on $paper", plan.pageSlices.size >= 2)
            assertEquals(3, plan.financials.hsnSlabs.size)

            // Verify zero dropped or duplicated rows across all pages
            val allIndices = plan.pageSlices.flatMap { slice -> slice.rows.map { it.index } }
            assertEquals("Every row 0..44 must appear exactly once on $paper", (0..44).toList(), allIndices)

            // Bottom summary & footer MUST only appear on the last page
            plan.pageSlices.dropLast(1).forEach { slice ->
                assertFalse("Intermediate page must not render bottom totals", slice.includesBottomSections)
            }
            assertTrue("Final page must render bottom totals", plan.pageSlices.last().includesBottomSections)
            assertEquals(1, plan.pageSlices.count { it.includesTableFooterTotal })
        }

        // Verify minLineRows & stretchItemTable on a short 2-item invoice
        val (shortVoucher, shortItems) = sampleBluebirdVoucher()
        val stretchedPlan = InvoiceDocumentPlanner.buildPlan(
            companyName = "BLUEBIRD ENTERPRISE",
            companyGstin = "19GFRTGDHY12FRSZI",
            explicitDocTitle = "TAX INVOICE",
            voucher = shortVoucher,
            lineItems = shortItems,
            primaryBank = sampleBank(),
            meta = sampleMeta(),
            settings = WindowsPrintSettings(
                templateId = "modern",
                masterOption = "A4_PORTRAIT",
                minLineRows = 12,
                stretchItemTable = true
            )
        )
        assertEquals(1, stretchedPlan.pageSlices.size)
        assertEquals(10, stretchedPlan.pageSlices.first().blankFillerRows) // 12 - 2 = 10 blank filler rows
        assertTrue(stretchedPlan.pageSlices.first().stretchExtraHeightPt >= 0f)
    }

    @Test
    fun testSettingsPrintScreenUiResetConfirmationSaveAndCancel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firmKey = "ui_test_firm_print"
        var savedFirmEntity: FirmSettingsEntity? = null
        var lastFeedback = ""

        val initial = WindowsPrintSettings(templateId = "modern", topMarginMm = 4)
        initial.saveForFirm(context, firmKey)

        composeTestRule.setContent {
            BuildXGstTheme {
                SettingsPrintScreen(
                    companyName = "BLUEBIRD ENTERPRISE",
                    gstin = "19GFRTGDHY12FRSZI",
                    firmSettings = FirmSettingsEntity(firmKey = firmKey),
                    companyProfile = CompanyProfile(
                        name = "BLUEBIRD ENTERPRISE",
                        gstin = "19GFRTGDHY12FRSZI",
                        phone = "9734287678",
                        email = "RATHINSENDGP@GMAIL.COM",
                        state = "West Bengal (19)",
                        fullAddress = "5/15, VIDYASAGAR PALLY, BENACHITY"
                    ),
                    primaryBank = sampleBank(),
                    onUpdateFirmSettings = { savedFirmEntity = it },
                    onBack = {},
                    onShowFeedback = { lastFeedback = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Header badge & primary controls visible
        composeTestRule.onNodeWithText("Tax Invoice Template Engine").assertIsDisplayed()
        composeTestRule.onNodeWithText("V2.4 ACTIVE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("print_reset_defaults_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("print_pdf_preview_btn").assertIsDisplayed()

        // Tap Reset Defaults -> Confirmation dialog MUST appear (never silent reset)
        composeTestRule.onNodeWithTag("print_reset_defaults_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Reset Print Defaults?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("print_reset_cancel_btn").performClick()
        composeTestRule.waitForIdle()

        // Switch template to Executive Theme and save
        composeTestRule.onNodeWithText("Executive Theme").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("print_save_changes_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull("onUpdateFirmSettings callback should receive persisted FirmSettingsEntity", savedFirmEntity)
        val reloaded = WindowsPrintSettings.loadForFirm(context, savedFirmEntity, firmKey)
        assertEquals("executive", reloaded.templateId)
        assertTrue(lastFeedback.contains("saved", ignoreCase = true))

        // Change template to Minimal Tax then tap Cancel -> unsaved change discarded
        composeTestRule.onNodeWithText("Minimal Tax").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("print_cancel_btn").performClick()
        composeTestRule.waitForIdle()
        val afterCancel = WindowsPrintSettings.loadForFirm(context, savedFirmEntity, firmKey)
        assertEquals("executive", afterCancel.templateId)
        assertTrue(abs(afterCancel.topMarginMm - 4) == 0)
    }

    @Test
    fun testAllFiveTemplatesAcrossA4A5PortraitLandscapeWindowsParity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (voucher, items) = sampleBluebirdVoucher()
        val templates = listOf("executive", "minimal", "modern", "landscape", "tally")
        val sheets = listOf("A4_PORTRAIT", "A4_LANDSCAPE", "A5_PORTRAIT", "A5_LANDSCAPE")

        // Verify clean Windows defaults (no unsolicited receiver verification or role text)
        val defaults = WindowsPrintSettings()
        assertFalse("printDispatchVerification should default to false", defaults.printDispatchVerification)
        assertEquals("signatoryRole should default to empty", "", defaults.signatoryRole)

        templates.forEach { tpl ->
            sheets.forEach { sheet ->
                // Default compact mode (stretchItemTable = false) MUST produce 0 blank filler rows
                // even when minLineRows is configured to 8
                val settings = WindowsPrintSettings(
                    templateId = tpl,
                    masterOption = sheet,
                    stretchItemTable = false,
                    minLineRows = 8
                )
                val plan = InvoiceDocumentPlanner.buildPlan(
                    companyName = "BLUEBIRD ENTERPRISE",
                    companyGstin = "19GFRTGDHY12FRSZI",
                    explicitDocTitle = "TAX INVOICE",
                    voucher = voucher,
                    lineItems = items,
                    primaryBank = sampleBank(),
                    meta = sampleMeta(),
                    settings = settings
                )
                assertEquals("Compact 2-item invoice must fit on 1 page ($tpl/$sheet)", 1, plan.pageSlices.size)
                assertEquals(
                    "Default compact mode must NOT insert blank rows ($tpl/$sheet)",
                    0,
                    plan.pageSlices.first().blankFillerRows
                )
                assertEquals(
                    "Compact mode must have 0 extra stretch height ($tpl/$sheet)",
                    0f,
                    plan.pageSlices.first().stretchExtraHeightPt,
                    0.01f
                )
                assertEquals(
                    "SL. header should be compact single-line ($tpl/$sheet)",
                    "SL.",
                    plan.columns.first { it.key == "col_sl" }.headerLabel
                )
                assertEquals(
                    "Row qty should be pure numeric without PCS suffix ($tpl/$sheet)",
                    "2.00",
                    plan.rows.first().cells["col_qty"]
                )
                assertEquals(
                    "Column edges must span full contentWidth without overflow ($tpl/$sheet)",
                    plan.geometry.contentWidth,
                    plan.columns.last().rightPt,
                    0.01f
                )
                assertTrue(
                    "Every column must have positive width ($tpl/$sheet)",
                    plan.columns.all { it.widthPt >= 14f }
                )

                // Verify expected sheet orientation & A4/A5 dimensions
                val expectLandscape = sheet.endsWith("LANDSCAPE") || tpl == "landscape"
                val expectA5 = sheet.startsWith("A5_")
                assertEquals("Orientation mismatch for $tpl/$sheet", expectLandscape, plan.geometry.isLandscape)
                assertEquals("A5 flag mismatch for $tpl/$sheet", expectA5, plan.geometry.isA5)

                // Verify bundled font resources exist for authentic Serif / Sans / Mono rendering
                assertTrue(context.resources.getResourceEntryName(R.font.inter) == "inter")
                assertTrue(context.resources.getResourceEntryName(R.font.noto_serif) == "noto_serif")
                assertTrue(context.resources.getResourceEntryName(R.font.jetbrains_mono) == "jetbrains_mono")

                // Verify PrintManager MediaSize matches expected A4/A5 Portrait/Landscape
                val expectedMedia = when {
                    expectA5 && expectLandscape -> PrintAttributes.MediaSize.ISO_A5.asLandscape()
                    expectA5 -> PrintAttributes.MediaSize.ISO_A5.asPortrait()
                    expectLandscape -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                    else -> PrintAttributes.MediaSize.ISO_A4.asPortrait()
                }
                assertEquals("PrintAttributes mediaSize mismatch ($tpl/$sheet)", expectedMedia, InvoiceDocumentPlanner.buildPrintAttributes(settings).mediaSize)
            }
        }
    }

    @Test
    fun testCustomColumnWidthsVisibilityOrderAndTitlesLinkedAcrossAllFiveTemplates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (voucher, items) = sampleBluebirdVoucher()
        val firmKey = "firm_custom_cols_5tpl"

        // Customize Sl. No. to 25px (below previous 35px floor), Item Name to 300px, enable Unit + Code, reorder Code before HSN
        val baseCols = WindowsPrintSettings.defaultPrintColumns().map { col ->
            when (col.key) {
                "col_sl" -> col.copy(show = true, width = 25)
                "col_name" -> col.copy(show = true, width = 300)
                "col_code" -> col.copy(show = true, width = 75)
                "col_unit" -> col.copy(show = true, width = 50)
                "col_hsn" -> col.copy(show = true, width = 110)
                "col_mrp" -> col.copy(show = false)
                else -> col
            }
        }
        val codeCol = baseCols.first { it.key == "col_code" }
        val reordered = buildList {
            baseCols.filter { it.key != "col_code" }.forEach { col ->
                if (col.key == "col_hsn") add(codeCol)
                add(col)
            }
        }
        val customTitles = WindowsPrintSettings.DEFAULT_DOC_TITLES.toMutableMap().apply {
            put("SALE_INVOICE", "CUSTOM GST TAX BILL")
            put("PURCHASE_BILL", "CUSTOM SUPPLIER BILL")
            put("PAYMENT_IN", "CUSTOM RECEIPT")
        }

        // Persist and reload for firm — verifies 25px width & custom titles survive JSON round-trip
        val saved = WindowsPrintSettings(
            templateId = "modern",
            docTitles = customTitles,
            columns = reordered,
            updatedAt = System.currentTimeMillis()
        )
        saved.saveForFirm(context, firmKey)
        val reloaded = WindowsPrintSettings.loadForFirm(context, firmKey = firmKey)
        assertEquals(25, reloaded.columns.first { it.key == "col_sl" }.width)
        assertEquals(300, reloaded.columns.first { it.key == "col_name" }.width)
        assertEquals("CUSTOM GST TAX BILL", reloaded.resolveDocumentTitle(VoucherType.SALE, false))
        assertEquals("CUSTOM SUPPLIER BILL", reloaded.resolveDocumentTitle(VoucherType.PURCHASE, false))
        assertEquals("CUSTOM RECEIPT", reloaded.resolveDocumentTitle(VoucherType.PAY_IN, false))
        assertEquals("EXPENSE VOUCHER", reloaded.resolveDocumentTitle("EXPENSE", false))

        // Verify ALL 5 PDF templates link to the exact customized column visibility, order, and px weights
        val allFiveTemplates = listOf("modern", "tally", "landscape", "minimal", "executive")
        allFiveTemplates.forEach { tpl ->
            val tplSettings = reloaded.copy(templateId = tpl, masterOption = "A4_PORTRAIT")
            val plan = InvoiceDocumentPlanner.buildPlan(
                companyName = "BLUEBIRD ENTERPRISE",
                companyGstin = "19GFRTGDHY12FRSZI",
                explicitDocTitle = "TAX INVOICE",
                voucher = voucher,
                lineItems = items,
                primaryBank = sampleBank(),
                meta = sampleMeta(),
                settings = tplSettings
            )
            val keys = plan.columns.map { it.key }
            assertEquals("Custom title must apply on $tpl", "CUSTOM GST TAX BILL", plan.displayTitle)
            assertTrue("col_code must be visible on $tpl", "col_code" in keys)
            assertTrue("col_unit must be visible on $tpl", "col_unit" in keys)
            assertFalse("col_mrp must be hidden on $tpl", "col_mrp" in keys)
            assertTrue("col_code must appear before col_hsn on $tpl", keys.indexOf("col_code") < keys.indexOf("col_hsn"))
            assertEquals("Sl. No. custom 25px weight must link on $tpl", 25, plan.columns.first { it.key == "col_sl" }.weightPx)
            assertEquals("Item Name custom 300px weight must link on $tpl", 300, plan.columns.first { it.key == "col_name" }.weightPx)
            assertEquals("HSN custom 110px weight must link on $tpl", 110, plan.columns.first { it.key == "col_hsn" }.weightPx)
            assertEquals(plan.geometry.contentWidth, plan.columns.last().rightPt, 0.01f)
        }
    }
}


