package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.BankAccountEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.util.InvoicePdfPrinter
import com.example.util.WindowsPrintCatalog
import com.example.util.WindowsPrintSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real Physical Device Instrumented Test (`OR5PYXGQX8ZLPRYD`, RMX3940, Android 16):
 * 1. Renders real PDFs via `InvoicePdfPrinter` + `PdfRenderer` for ALL 7 active Windows layouts
 *    (verifying exact dimensions: Landscape width > height, Thermal 80mm/58mm narrow width).
 * 2. Renders real PDFs for ALL 9 Sale & Purchase document types.
 * 3. Downloads a verified PDF into MediaStore Downloads (`/sdcard/Download`).
 */
@RunWith(AndroidJUnit4::class)
class Phase15PhysicalDevicePrintPdfTest {

    private fun sampleVoucher(type: String, number: String) = VoucherEntity(
        id = 77L,
        companyId = 1,
        partyId = 10L,
        partyName = "DEV AGENCY (PLUM)",
        voucherType = type,
        voucherNumber = number,
        amount = 118.0,
        remainingBalance = 118.0,
        gstPercent = 18,
        dateLabel = "04 Dec 2026",
        timeLabel = "11:00 AM",
        status = "PENDING",
        taxableValue = 100.0,
        cgst = 9.0,
        sgst = 9.0,
        partyGstin = "19ABCDE1234F1Z5",
        placeOfSupply = "West Bengal"
    )

    private val sampleLines = listOf(
        VoucherLineItemEntity(
            voucherId = 77L,
            itemName = "Plum 10% Rice Water Serum 10ml @100",
            hsnCode = "33049930",
            qty = 1.0,
            unit = "PCS",
            mrp = 100.0,
            rate = 100.0,
            discountPercent = 0.0,
            discountAmount = 0.0,
            taxableAmount = 100.0,
            gstRate = 18.0,
            cgst = 9.0,
            sgst = 9.0,
            totalAmount = 118.0
        )
    )

    private val sampleBank = BankAccountEntity(
        companyId = 1,
        bankName = "State Bank of India",
        accountNumber = "382910456789",
        ifscCode = "SBIN0001234",
        upiId = "buildxgst@sbi",
        isPrimary = true
    )

    @Test
    fun testAllSevenLayoutsAndAllNineDocumentTypesRenderRealPdfsOnDevice() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext

        // 0. Verify real Android org.json.JSONObject Print Settings persistence round-trip
        val customSettings = WindowsPrintSettings(
            printerType = "laser",
            templateId = "landscape",
            masterOption = "A4_PORTRAIT",
            companyNameSize = "Large (16pt)",
            invoiceTextSize = "Compact (8pt)",
            topMarginMm = 15,
            copyStampMode = "DUPLICATE",
            minLineRows = 6,
            authSignatoryName = "Rathin Sen"
        )
        val restored = WindowsPrintSettings.fromJson(customSettings.toJson())
        assertEquals("landscape", restored.templateId)
        assertEquals("A4_LANDSCAPE", restored.effectiveMasterOption)
        assertEquals("Large (16pt)", restored.companyNameSize)
        assertEquals("Compact (8pt)", restored.invoiceTextSize)
        assertEquals(15, restored.topMarginMm)
        assertEquals("DUPLICATE", restored.copyStampMode)
        assertEquals(6, restored.minLineRows)
        assertEquals("Rathin Sen", restored.authSignatoryName)
        assertEquals(25, restored.columns.size)

        // 1. Verify ALL 7 active Windows layouts produce valid PDFs & expected page aspect ratios
        for (tpl in WindowsPrintCatalog.ACTIVE_TEMPLATES) {
            val settings = WindowsPrintSettings(
                printerType = if (tpl.id.startsWith("thermal")) "thermal" else "laser",
                templateId = tpl.id,
                thermalWidth = if (tpl.id == "thermal_2inch") "58mm" else "80mm",
                masterOption = if (tpl.id == "landscape") "A4_LANDSCAPE" else "A4_PORTRAIT",
                showBankQr = true
            )
            val pdfFile = InvoicePdfPrinter.generatePreviewPdfFile(
                context = ctx,
                companyName = "BUILDxGST Enterprise",
                companyGstin = "19GFRTGDHY12FRSZI",
                docTitle = "TAX INVOICE",
                voucher = sampleVoucher("SALE", "INV-TPL-${tpl.id}"),
                lineItems = sampleLines,
                primaryBank = sampleBank,
                printSettings = settings
            )
            assertTrue("PDF for ${tpl.id} must exist and be > 500 bytes", pdfFile.exists() && pdfFile.length() > 500)
            val pages = InvoicePdfPrinter.renderPdfPagesToBitmaps(pdfFile, maxPages = 1)
            assertEquals("PdfRenderer must render 1 page for ${tpl.id}", 1, pages.size)
            val bmp = pages.first()
            when (tpl.id) {
                "landscape" -> assertTrue("Landscape PDF must be wider than tall", bmp.width > bmp.height)
                "thermal_3inch" -> assertEquals("80mm Thermal width must be 226*2=452px", 452, bmp.width)
                "thermal_2inch" -> assertEquals("58mm Thermal width must be 164*2=328px", 328, bmp.width)
                else -> assertTrue("Portrait PDF must be taller than wide", bmp.height > bmp.width)
            }
        }

        // 2. Verify ALL 9 Sale & Purchase document types generate valid PDFs
        for (spec in WindowsPrintCatalog.ALL_NINE_DOCUMENT_SPECS) {
            val pdfFile = InvoicePdfPrinter.generatePreviewPdfFile(
                context = ctx,
                companyName = "BUILDxGST Enterprise",
                companyGstin = "19GFRTGDHY12FRSZI",
                docTitle = spec.defaultTitle,
                voucher = sampleVoucher(spec.voucherType, "DOC-${spec.titleKey}"),
                lineItems = sampleLines,
                primaryBank = sampleBank,
                printSettings = WindowsPrintSettings(templateId = "executive", showBankQr = true)
            )
            assertTrue("PDF for ${spec.titleKey} must exist and be > 500 bytes", pdfFile.exists() && pdfFile.length() > 500)
        }

        // 3. Verify real MediaStore Downloads export on Android 16 device
        val dlRes = InvoicePdfPrinter.savePdfToDownloads(
            context = ctx,
            companyName = "BUILDxGST Enterprise",
            companyGstin = "19GFRTGDHY12FRSZI",
            docTitle = "TAX INVOICE",
            voucher = sampleVoucher("SALE", "INV-PRINT-PARITY-01"),
            lineItems = sampleLines,
            primaryBank = sampleBank,
            printSettings = WindowsPrintSettings(templateId = "tally", showBankQr = true)
        )
        assertTrue("savePdfToDownloads must succeed: ${dlRes.exceptionOrNull()?.message}", dlRes.isSuccess)
    }
}
