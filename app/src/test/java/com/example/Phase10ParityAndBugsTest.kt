package com.example

import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.domain.WindowsInvoiceMathEngine
import com.example.sync.HostLanApiClient
import com.example.ui.components.SaleLineItem
import com.example.util.InvoicePdfPrinter
import com.example.viewmodel.CompanyProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Deterministic verification for Phase 2–9 parity:
 * - Product MRP exact preservation (₹100 stays ₹100, never auto-multiplied to ₹118)
 * - Tax Exclusive vs Inclusive + Trade Discount + CGST/SGST/IGST parity with Windows EXE
 * - Party Name & Address separation
 * - Business Profile full-field preservation
 * - Cloud HTTPS URL parsing (empty certFingerprint for standard CA Cloud server)
 * - Indian Rupee Amount in Words for Invoice PDF
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase10ParityAndBugsTest {

    @Test
    fun testMrpPreservedVerbatimAndExclusiveTaxMatchesWindows() {
        val stock = StockItemEntity(
            id = 10L,
            name = "Test Soap 100g",
            hsnCode = "3401",
            unit = "PCS",
            quantity = 50,
            salePrice = 100.0,
            mrp = 100.0,
            gstRate = 18,
            category = "Personal Care",
            isTaxInclusive = false
        )
        val line = SaleLineItem(
            id = 1L,
            name = stock.name,
            hsnCode = stock.hsnCode,
            batch = "",
            quantity = 2,
            unit = "PCS",
            rate = 100.0,
            discountPercent = 10.0,
            gstPercent = 18,
            stockItemId = stock.id,
            isTaxInclusive = false,
            mrp = stock.mrp
        )
        val winInput = line.toWindowsLineInput(listOf(stock))
        assertEquals("MRP must stay exact stored ₹100.00 (never ₹118.00)", 100.0, winInput.mrp, 0.001)

        val result = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(winInput),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isInterState = false,
                taxInclusiveDefault = false,
                roundOffEnabled = false
            )
        )
        // Qty 2 * 100 = 200; 10% trade disc = 20; Taxable = 180; GST 18% = 32.40 (CGST 16.20 + SGST 16.20); Total = 212.40
        assertEquals(180.0, result.taxableValue, 0.01)
        assertEquals(16.20, result.cgst, 0.01)
        assertEquals(16.20, result.sgst, 0.01)
        assertEquals(0.0, result.igst, 0.01)
        assertEquals(212.40, result.grandTotal, 0.01)
    }

    @Test
    fun testInclusiveTaxPricingMatchesWindows() {
        val stock = StockItemEntity(
            id = 11L,
            name = "Inclusive Item",
            hsnCode = "3304",
            unit = "PCS",
            quantity = 20,
            salePrice = 118.0,
            mrp = 100.0,
            gstRate = 18,
            category = "Cosmetics",
            isTaxInclusive = true
        )
        val line = SaleLineItem(
            id = 2L,
            name = stock.name,
            hsnCode = stock.hsnCode,
            batch = "",
            quantity = 1,
            unit = "PCS",
            rate = 118.0,
            discountPercent = 0.0,
            gstPercent = 18,
            stockItemId = stock.id,
            isTaxInclusive = true,
            mrp = stock.mrp
        )
        val winInput = line.toWindowsLineInput(listOf(stock))
        assertEquals(100.0, winInput.mrp, 0.001)
        assertEquals(100.0, line.taxableValue, 0.01)
        assertEquals(18.0, line.gstAmount, 0.01)
        assertEquals(118.0, line.lineTotal, 0.01)

        val result = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(winInput),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isInterState = true,
                taxInclusiveDefault = true,
                roundOffEnabled = false
            )
        )
        assertEquals(100.0, result.taxableValue, 0.01)
        assertEquals(18.0, result.igst, 0.01)
        assertEquals(118.0, result.grandTotal, 0.01)
    }

    @Test
    fun testPartyNameAndAddressRemainSeparateAndProfilePreservesAllFields() {
        val party = PartyEntity(
            id = 1L,
            name = "Sharma Traders",
            area = "Kolkata",
            billingAddress = "42 Park Street, Kolkata 700016",
            gstin = "19AABCS1234F1Z5",
            partyGroup = "Wholesale",
            balance = 5000.0,
            type = PartyType.RECEIVABLE,
            lastBillLabel = "INV-001"
        )
        assertTrue(!party.name.contains(party.billingAddress))
        assertEquals("Sharma Traders", party.name)
        assertEquals("42 Park Street, Kolkata 700016", party.billingAddress)

        val profile = CompanyProfile(
            id = 1,
            name = "Apex Distributors",
            email = "billing@apex.in",
            phone = "9876543210",
            gstin = "19AABCA1234B1Z9",
            pan = "AABCA1234B",
            businessType = "Wholesaler",
            businessCategory = "Cosmetics & Beauty",
            fullAddress = "12 MG Road",
            city = "Siliguri",
            pincode = "734001",
            state = "West Bengal (19)"
        )
        assertEquals("AABCA1234B", profile.pan)
        assertEquals("Siliguri", profile.city)
        assertEquals("734001", profile.pincode)
        assertEquals("Wholesaler", profile.businessType)
        assertEquals("Cosmetics & Beauty", profile.businessCategory)
    }

    @Test
    fun testCloudApiUrlAndInvoiceAmountInWords() {
        assertEquals(
            "Rupees One Thousand Two Hundred Fifty and Fifty Paise Only",
            InvoicePdfPrinter.amountToIndianWords(1250.50)
        )
        // Verify Cloud HTTPS URL works with empty certFingerprint (standard CA TLS)
        val cloudJson = """{"url":"https://cloud.buildxgst.com","fp":"","firmId":"firm_1"}"""
        val parsed = HostLanApiClient.parsePairingInput(cloudJson)
        assertNotNull(parsed)
        assertEquals("https://cloud.buildxgst.com", parsed!!.hostUrl)
        assertEquals("", parsed.certFingerprint)
    }
}
