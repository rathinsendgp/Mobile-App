package com.example

import com.example.domain.WindowsInvoiceMathEngine
import com.example.util.InvoicePdfPrinter
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Exact 1:1 Android parity verification against Windows `verify_12_roundoff_windows.ts`
 * + Phase 2 PDF Discount decimal formatting checks (0%, 5%, 8%, 10%, 12.5%, binary float artefacts).
 */
class Phase13RoundOffAndPdfFormatTest {

    @Test
    fun testAllRoundOffCasesMatchWindowsToTheExactPaisa() {
        // Case 1: Exclusive GST Sale (MRP 100, Rate 100, Qty 2, Disc 10%, GST 18%, RoundOff ON)
        val c1 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item1", qty = 2.0, rate = 100.0, mrp = 100.0, discountPercent = 10.0, gstRate = 18.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(180.0, c1.taxableValue, 0.001)
        assertEquals(16.20, c1.cgst, 0.001)
        assertEquals(16.20, c1.sgst, 0.001)
        assertEquals(212.40, c1.unroundedTotal, 0.001)
        assertEquals(-0.40, c1.roundOff, 0.001)
        assertEquals(212.00, c1.grandTotal, 0.001)

        // Case 2: Inclusive GST Sale (Rate 118, Qty 1, GST 18%, RoundOff ON)
        val c2 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item2", qty = 1.0, rate = 118.0, mrp = 118.0, gstRate = 18.0, isTaxInclusive = true)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = true, roundOffEnabled = true)
        )
        assertEquals(100.0, c2.taxableValue, 0.001)
        assertEquals(9.0, c2.cgst, 0.001)
        assertEquals(9.0, c2.sgst, 0.001)
        assertEquals(0.0, c2.roundOff, 0.001)
        assertEquals(118.0, c2.grandTotal, 0.001)

        // Case 3: Local CGST + SGST (Positive Round-Off: 83.78 @ 18% Excl -> 98.86 -> 99.00, +0.14)
        val c3 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item3", qty = 1.0, rate = 83.78, gstRate = 18.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(83.78, c3.taxableValue, 0.001)
        assertEquals(7.54, c3.cgst, 0.001)
        assertEquals(7.54, c3.sgst, 0.001)
        assertEquals(98.86, c3.unroundedTotal, 0.001)
        assertEquals(0.14, c3.roundOff, 0.001)
        assertEquals(99.00, c3.grandTotal, 0.001)

        // Case 4: Interstate IGST (Rate 250, Qty 3, Disc 8%, GST 12% Excl -> 772.80 -> 773.00, +0.20)
        val c4 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item4", qty = 3.0, rate = 250.0, discountPercent = 8.0, gstRate = 12.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = true, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(690.0, c4.taxableValue, 0.001)
        assertEquals(82.80, c4.igst, 0.001)
        assertEquals(772.80, c4.unroundedTotal, 0.001)
        assertEquals(0.20, c4.roundOff, 0.001)
        assertEquals(773.00, c4.grandTotal, 0.001)

        // Case 5: Fixed Amount Discount (Qty 2, Rate 150, DiscAmt 25, GST 18% Excl -> 324.50 -> 325.00, +0.50)
        val c5 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item5", qty = 2.0, rate = 150.0, discountAmount = 25.0, gstRate = 18.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(275.0, c5.taxableValue, 0.001)
        assertEquals(24.75, c5.cgst, 0.001)
        assertEquals(24.75, c5.sgst, 0.001)
        assertEquals(324.50, c5.unroundedTotal, 0.001)
        assertEquals(0.50, c5.roundOff, 0.001)
        assertEquals(325.00, c5.grandTotal, 0.001)

        // Case 6: Multi-Slab Items + Fractional Qty (1.5 @ 100 5% + 2.5 @ 80 18%)
        val c6 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(
                WindowsInvoiceMathEngine.LineInput(itemName = "A", qty = 1.5, rate = 100.0, gstRate = 5.0, isTaxInclusive = false),
                WindowsInvoiceMathEngine.LineInput(itemName = "B", qty = 2.5, rate = 80.0, gstRate = 18.0, isTaxInclusive = false)
            ),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(350.0, c6.taxableValue, 0.001)
        assertEquals(21.75, c6.cgst, 0.001)
        assertEquals(21.75, c6.sgst, 0.001)
        assertEquals(393.50, c6.unroundedTotal, 0.001)
        assertEquals(0.50, c6.roundOff, 0.001)
        assertEquals(394.00, c6.grandTotal, 0.001)

        // Case 7: Invoice-Level Extra Discount 5% Pre-Tax
        val c7 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item7", qty = 2.0, rate = 200.0, gstRate = 18.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, extraDiscPct = 5.0, taxInclusiveDefault = false, roundOffEnabled = true)
        )
        assertEquals(380.0, c7.taxableValue, 0.001)
        assertEquals(34.20, c7.cgst, 0.001)
        assertEquals(34.20, c7.sgst, 0.001)
        assertEquals(448.40, c7.unroundedTotal, 0.001)
        assertEquals(-0.40, c7.roundOff, 0.001)
        assertEquals(448.00, c7.grandTotal, 0.001)

        // Case 8: Round-Off OFF
        val c8 = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(WindowsInvoiceMathEngine.LineInput(itemName = "Item8", qty = 2.0, rate = 100.0, discountPercent = 10.0, gstRate = 18.0, isTaxInclusive = false)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(isTaxActive = true, isInterState = false, taxInclusiveDefault = false, roundOffEnabled = false)
        )
        assertEquals(212.40, c8.unroundedTotal, 0.001)
        assertEquals(0.0, c8.roundOff, 0.001)
        assertEquals(212.40, c8.grandTotal, 0.001)
    }

    @Test
    fun testPdfDiscountFormattingEliminatesFloatingPointArtefacts() {
        assertEquals("0%", InvoicePdfPrinter.formatDiscPct(0.0))
        assertEquals("5%", InvoicePdfPrinter.formatDiscPct(5.0))
        assertEquals("8%", InvoicePdfPrinter.formatDiscPct(8.00019360229172))
        assertEquals("8%", InvoicePdfPrinter.formatDiscPct(7.999790224459827))
        assertEquals("10%", InvoicePdfPrinter.formatDiscPct(10.0))
        assertEquals("12.5%", InvoicePdfPrinter.formatDiscPct(12.5))
        assertEquals("7.75%", InvoicePdfPrinter.formatDiscPct(7.75))
    }
}
