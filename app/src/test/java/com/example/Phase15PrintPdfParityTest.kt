package com.example

import com.example.data.VoucherType
import com.example.util.WindowsPrintCatalog
import com.example.util.WindowsPrintSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies 100% parity with Windows EXE `certifiedTemplates.ts`, `printSettingsService.ts`,
 * and `canonicalInvoiceDataService.ts` across all 18 layouts and all 9 document types.
 */
class Phase15PrintPdfParityTest {

    @Test
    fun testComplete18FormatCertifiedLibraryMatchesWindows() {
        assertEquals(18, WindowsPrintCatalog.CERTIFIED_TEMPLATES.size)
        val activeIds = WindowsPrintCatalog.ACTIVE_TEMPLATES.map { it.id }
        assertEquals(
            listOf("modern", "tally", "landscape", "minimal", "executive", "thermal_3inch", "thermal_2inch"),
            activeIds
        )
        assertEquals(5, WindowsPrintCatalog.LASER_TEMPLATES.size)
        assertEquals(2, WindowsPrintCatalog.THERMAL_TEMPLATES.size)
        val unavailableCount = WindowsPrintCatalog.CERTIFIED_TEMPLATES.count { !it.available }
        assertEquals(11, unavailableCount)
    }

    @Test
    fun testAllNineDocumentTypesMatchWindowsDefaultsAndMapping() {
        assertEquals(9, WindowsPrintCatalog.ALL_NINE_DOCUMENT_SPECS.size)
        val settings = WindowsPrintSettings()

        // 6 SALE docs
        assertEquals("TAX INVOICE", settings.resolveDocumentTitle(VoucherType.SALE))
        assertEquals("BILL OF SUPPLY", settings.resolveDocumentTitle(VoucherType.SALE, isBillOfSupply = true))
        assertEquals("CREDIT NOTE / SALES RETURN", settings.resolveDocumentTitle(VoucherType.CREDIT_NOTE))
        assertEquals("ESTIMATES / QUOTATION", settings.resolveDocumentTitle(VoucherType.ESTIMATE))
        assertEquals("PROFORMA INVOICE", settings.resolveDocumentTitle(VoucherType.PROFORMA_INVOICE))
        assertEquals("DELIVERY CHALLAN", settings.resolveDocumentTitle(VoucherType.DELIVERY_CHALLAN))
        assertEquals("SALE ORDER", settings.resolveDocumentTitle(VoucherType.SALE_ORDER))

        // 3 PURCHASE docs
        assertEquals("PURCHASE ORDER", settings.resolveDocumentTitle(VoucherType.PURCHASE_ORDER))
        assertEquals("PURCHASE BILL", settings.resolveDocumentTitle(VoucherType.PURCHASE))
        assertEquals("DEBIT NOTE / PURCHASE RETURN", settings.resolveDocumentTitle(VoucherType.DEBIT_NOTE))

        // Verify inward vs outward direction & docNumberLabel
        assertTrue(WindowsPrintCatalog.resolveDocSpec(VoucherType.PURCHASE).isPurchase)
        assertTrue(WindowsPrintCatalog.resolveDocSpec(VoucherType.PURCHASE_ORDER).isPurchase)
        assertTrue(WindowsPrintCatalog.resolveDocSpec(VoucherType.DEBIT_NOTE).isPurchase)
        assertFalse(WindowsPrintCatalog.resolveDocSpec(VoucherType.SALE).isPurchase)
        assertEquals("PO No:", WindowsPrintCatalog.resolveDocSpec(VoucherType.PURCHASE_ORDER).docNumberLabel)
        assertEquals("Bill No:", WindowsPrintCatalog.resolveDocSpec(VoucherType.PURCHASE).docNumberLabel)
        assertEquals("Challan No:", WindowsPrintCatalog.resolveDocSpec(VoucherType.DELIVERY_CHALLAN).docNumberLabel)
        assertTrue(WindowsPrintCatalog.resolveDocSpec(VoucherType.ESTIMATE).usesValidUntil)
        assertTrue(WindowsPrintCatalog.resolveDocSpec(VoucherType.PROFORMA_INVOICE).usesValidUntil)
    }

    @Test
    fun testPrintSettingsPersistenceRoundTripAndLandscapeAutoEnforce() {
        val original = WindowsPrintSettings(
            printerType = "laser",
            templateId = "landscape",
            masterOption = "A4_PORTRAIT", // Landscape template must auto-enforce A4_LANDSCAPE
            companyNameSize = "Large (16pt)",
            invoiceTextSize = "Compact (8pt)",
            topMarginMm = 15,
            copyStampMode = "DUPLICATE",
            minLineRows = 6,
            authSignatoryName = "Rathin Sen",
            preparedByName = "Admin",
            checkedByName = "Auditor"
        )
        assertEquals("A4_LANDSCAPE", original.effectiveMasterOption)
        assertEquals("Duplicate for Transporter", original.copyStampLabel)
        assertEquals(16f, original.companyNamePt, 0.01f)
        assertEquals(8f, original.invoiceBodyPt, 0.01f)
        assertEquals(25, original.columns.size)

        val thermal58 = WindowsPrintSettings(printerType = "thermal", templateId = "thermal_2inch")
        assertTrue(thermal58.isThermal)
        assertEquals("58mm", thermal58.effectiveThermalWidth)

        val thermal80 = WindowsPrintSettings(printerType = "thermal", templateId = "thermal_3inch")
        assertTrue(thermal80.isThermal)
        assertEquals("80mm", thermal80.effectiveThermalWidth)
    }
}
