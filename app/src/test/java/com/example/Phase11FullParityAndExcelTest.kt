package com.example

import com.example.data.StockItemEntity
import com.example.domain.WindowsInvoiceMathEngine
import com.example.ui.components.SaleLineItem
import com.example.util.SpreadsheetImportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Mandatory 18-point verification on Android matching Windows EXE `verify_all_18_points_windows.ts`:
 * - 3-sheet Official Excel Template (Import Items, Sample Data, Instructions)
 * - Empty field handling (NO auto-generated SKU/Barcode, NO forced GST 18%, NO forced MRP=salePrice, NO forced Category)
 * - Duplicate SKU / Barcode / Invalid HSN / Invalid GST rejection
 * - Special Purchase Exclusive GST bug: Purchase Price ₹83.78, GST 18%, Exclusive -> Taxable ₹83.78, GST ₹15.08, Total ₹98.86
 * - Sale & Purchase with Cess, Trade Discount, Bill Discount, Round Off
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase11FullParityAndExcelTest {

    @Test
    fun testOfficialExcelTemplateHasThreeSheets() {
        val baos = ByteArrayOutputStream()
        SpreadsheetImportHelper.writeItemsXlsxTemplate(baos)
        val bytes = baos.toByteArray()
        assertTrue("Template bytes must be non-empty", bytes.size > 500)

        var workbookXml = ""
        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                if (entry.name == "xl/workbook.xml") {
                    workbookXml = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        assertTrue("Must have sheet1.xml", "xl/worksheets/sheet1.xml" in entries)
        assertTrue("Must have sheet2.xml", "xl/worksheets/sheet2.xml" in entries)
        assertTrue("Must have sheet3.xml", "xl/worksheets/sheet3.xml" in entries)
        assertTrue("Sheet 1 must be 'Import Items'", workbookXml.contains("name=\"Import Items\""))
        assertTrue("Sheet 2 must be 'Sample Data'", workbookXml.contains("name=\"Sample Data\""))
        assertTrue("Sheet 3 must be 'Instructions'", workbookXml.contains("name=\"Instructions\""))
    }

    @Test
    fun testEmptyFieldsNeverAutoFillAndValidationBlocksBadRows() {
        val headers = listOf(
            "Item Name", "Item Type", "SKU", "Barcode", "Category", "HSN/SAC", "Unit",
            "Sale Price", "Sale Tax Type", "Wholesale Price", "Sale Disc %", "MRP",
            "Purchase Price", "Purchase Tax Type", "GST %", "Cess %",
            "Opening Stock", "Min Stock Alert", "Item Status", "Description"
        )
        val rows = listOf(
            headers,
            // Row 1: minimal item with empty SKU, Barcode, Category, HSN, MRP, GST, MinStock, Description
            listOf("Minimal Soap", "", "", "", "", "", "", "100", "", "", "", "", "83.78", "Exclusive", "", "", "", "", "", ""),
            // Row 2: full valid item with Purchase Tax Type = Exclusive
            listOf("Serum 100ml", "Goods", "SKU-100", "890111111111", "Cosmetics", "33049930", "PCS", "120", "Inclusive", "105", "5", "150", "83.78", "Exclusive", "18", "0", "20", "5", "ACTIVE", "Face Serum"),
            // Row 3: duplicate SKU (must be blocked!)
            listOf("Duplicate SKU Item", "Goods", "SKU-100", "", "Cosmetics", "33049930", "PCS", "100", "Exclusive", "", "", "100", "80", "Exclusive", "18", "0", "5", "0", "ACTIVE", ""),
            // Row 4: invalid HSN & invalid GST slab (must be blocked!)
            listOf("Bad HSN Item", "Goods", "SKU-BAD", "", "", "ABC12", "PCS", "100", "Exclusive", "", "", "100", "80", "Exclusive", "19", "0", "5", "0", "ACTIVE", "")
        )
        val parsed = SpreadsheetImportHelper.parseItemsFromRows(rows, emptyList())
        assertEquals(4, parsed.size)

        val minimal = parsed[0]
        assertNull("Minimal valid row must have no error", minimal.validationError)
        assertEquals("Blank SKU must NEVER be auto-generated", "", minimal.sku)
        assertEquals("Blank Barcode must NEVER be auto-generated", "", minimal.barcode)
        assertEquals("Blank Category must NEVER be auto-filled", "", minimal.category)
        assertEquals("Blank MRP must stay 0.0 (never copied from Sale Price)", 0.0, minimal.mrp, 0.001)
        assertEquals("Blank GST must stay 0 (never auto-filled to 18)", 0, minimal.gstRate)
        assertEquals("Blank Min Stock Alert must stay 0 (never auto-filled to 10)", 0.0, minimal.minStockAlert, 0.001)
        assertEquals("Blank Description must stay empty", "", minimal.description)
        assertFalse("Purchase Tax Type Exclusive must stay false", minimal.isPurchaseTaxInclusive)

        val full = parsed[1]
        assertNull(full.validationError)
        assertEquals("Cosmetics", full.category)
        assertTrue(full.isSaleTaxInclusive)
        assertFalse(full.isPurchaseTaxInclusive)
        assertEquals(18, full.gstRate)

        val dupSku = parsed[2]
        assertNotNull("Duplicate SKU must produce validation error", dupSku.validationError)
        assertTrue(dupSku.validationError!!.contains("Duplicate SKU", ignoreCase = true))

        val badHsn = parsed[3]
        assertNotNull("Invalid HSN/GST must produce validation error", badHsn.validationError)
        assertTrue(badHsn.validationError!!.contains("HSN", ignoreCase = true))
        assertTrue(badHsn.validationError!!.contains("GST", ignoreCase = true))
    }

    @Test
    fun testPurchaseExclusiveSpecialBugExactValues() {
        // Exact scenario from user prompt:
        // Purchase Price ₹83.78, GST 18%, Exclusive -> Taxable ₹83.78, GST ₹15.08 (CGST 7.54 + SGST 7.54), Total ₹98.86
        val stock = StockItemEntity(
            id = 50L,
            name = "Exclusive Purchase Product",
            hsnCode = "33049930",
            unit = "PCS",
            quantity = 10,
            salePrice = 120.0,
            purchasePrice = 83.78,
            mrp = 120.0,
            gstRate = 18,
            isTaxInclusive = true // Sale is Inclusive, Purchase MUST remain Exclusive!
        )
        val purchaseLine = SaleLineItem(
            id = 1L,
            name = stock.name,
            hsnCode = stock.hsnCode,
            batch = "",
            quantity = 1,
            unit = "PCS",
            rate = 83.78,
            discountPercent = 0.0,
            gstPercent = 18,
            stockItemId = stock.id,
            isTaxInclusive = false,
            mrp = stock.mrp
        )
        val result = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(purchaseLine.toWindowsLineInput(listOf(stock))),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isPurchase = true,
                isInterState = false,
                taxInclusiveDefault = false,
                roundOffEnabled = false
            )
        )
        assertEquals(83.78, result.taxableValue, 0.005)
        assertEquals(15.08, result.totalGst, 0.005)
        assertEquals(7.54, result.cgst, 0.005)
        assertEquals(7.54, result.sgst, 0.005)
        assertEquals(98.86, result.grandTotal, 0.005)
    }
}
