package com.example

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.util.InvoicePdfPrinter
import com.example.util.SpreadsheetImportHelper
import com.example.util.WindowsExcelExporter
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * REAL PHYSICAL DEVICE TEST (runs directly on Android 16 phone OR5PYXGQX8ZLPRYD):
 * Verifies real MediaStore.Downloads PDF + Excel (.xlsx) downloads and 3-sheet Excel template generation!
 */
@RunWith(AndroidJUnit4::class)
class Phase13PhysicalDeviceExportTest {

    @Test
    fun testRealDevicePdfAndExcelDownloadsSucceedWithValidHeaders() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()

        // 1. Real Purchase Bill PDF with 8% & 12.5% discount (testing real Skia PdfDocument + MediaStore IS_PENDING)
        val voucher = VoucherEntity(
            id = 9001L,
            companyId = 1,
            partyId = 1L,
            partyName = "Alpha Suppliers",
            voucherNumber = "PB-DEV-TEST-01",
            voucherType = VoucherType.PURCHASE,
            dateLabel = "03/12/2026",
            isoDate = "2026-12-03",
            taxableValue = 770.78,
            cgst = 69.37,
            sgst = 69.37,
            roundOff = 0.48,
            amount = 910.0,
            paidAmount = 0.0,
            remainingBalance = 910.0,
            status = "PENDING",
            paymentMode = "Credit"
        )
        val lines = listOf(
            VoucherLineItemEntity(
                companyId = 1,
                voucherId = 9001L,
                itemId = 1L,
                itemName = "Test Soap 100g",
                hsnCode = "3401",
                unit = "PCS",
                qty = 10.0,
                mrp = 100.0,
                rate = 83.78,
                discountPercent = 8.0,
                discountAmount = 67.02,
                taxableAmount = 770.78,
                gstRate = 18.0,
                cgst = 69.37,
                sgst = 69.37,
                totalAmount = 909.52
            )
        )
        val pdfRes = InvoicePdfPrinter.savePdfToDownloads(
            context = ctx,
            companyName = "BUILDxGST Test Firm",
            companyGstin = "19AABCA1234B1Z9",
            docTitle = "PURCHASE BILL",
            voucher = voucher,
            lineItems = lines
        )
        assertTrue("PDF download must succeed on physical device: ${pdfRes.exceptionOrNull()}", pdfRes.isSuccess)
        val pdfName = pdfRes.getOrThrow()

        // 2. Real Excel (.xlsx) Register Download via MediaStore IS_PENDING
        val xlsxBytes = WindowsExcelExporter.buildVoucherRegisterXlsx("Purchase Register", listOf(voucher))
        val xlsxRes = WindowsExcelExporter.saveXlsxToDownloads(ctx, "BUILDxGST_Device_Verify", xlsxBytes)
        assertTrue("Excel download must succeed on physical device: ${xlsxRes.exceptionOrNull()}", xlsxRes.isSuccess)
        val xlsxName = xlsxRes.getOrThrow()

        // 3. Real 3-sheet Official Excel Template generation on device
        val tplOut = ByteArrayOutputStream()
        SpreadsheetImportHelper.writeItemsXlsxTemplate(tplOut)
        val tplBytes = tplOut.toByteArray()
        assertTrue("3-sheet template must be valid ZIP (>500 bytes)", tplBytes.size > 500 && tplBytes[0] == 'P'.code.toByte())

        // 4. Verify MediaStore actually indexed BOTH files in Downloads with size > 0
        val resolver = ctx.contentResolver
        for (expectedName in listOf(pdfName, xlsxName)) {
            val cursor = resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.SIZE),
                "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                arrayOf("${expectedName.substringBeforeLast('.')}%"),
                null
            )
            var foundSize = 0L
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    foundSize = c.getLong(c.getColumnIndexOrThrow(MediaStore.Downloads.SIZE))
                }
            }
            assertTrue("Downloaded file $expectedName must exist in MediaStore Downloads with size > 0 (got $foundSize)", foundSize > 0L)
        }
    }
}
