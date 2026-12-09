package com.example

import com.example.ui.screens.ItemEntryFormLogic
import org.junit.Assert.*
import org.junit.Test

class ItemEntryFocusAndUnitTest {

    @Test
    fun `Test A and B - new item quantity always starts blank`() {
        assertEquals("", ItemEntryFormLogic.initialQuantityText(null))
        val zeroLine = com.example.ui.components.SaleLineItem(
            id = 1L,
            name = "Test",
            hsnCode = "3304",
            batch = "",
            quantity = 0,
            unit = "pcs",
            rate = 100.0,
            discountPercent = 0.0,
            gstPercent = 18
        )
        assertEquals("", ItemEntryFormLogic.initialQuantityText(zeroLine))
        assertEquals("12", ItemEntryFormLogic.initialQuantityText(zeroLine.copy(quantity = 12)))
    }

    @Test
    fun `Test B and C - quantity normalization and stepping preserve valid values`() {
        assertEquals("12", ItemEntryFormLogic.normalizeQuantityInput("12"))
        assertEquals(12, ItemEntryFormLogic.parseQuantity("12"))
        assertEquals(13, ItemEntryFormLogic.stepQuantity(12, 1))
        assertEquals(12, ItemEntryFormLogic.stepQuantity(13, -1))
        assertEquals(0, ItemEntryFormLogic.stepQuantity(0, -1))
    }

    @Test
    fun `Test D and E - next button validation blocks empty or zero quantity and allows positive`() {
        assertNotNull(ItemEntryFormLogic.validateQuantityForNext(""))
        assertNotNull(ItemEntryFormLogic.validateQuantityForNext("0"))
        assertNull(ItemEntryFormLogic.validateQuantityForNext("1"))
        assertNull(ItemEntryFormLogic.validateQuantityForNext("12"))
    }

    @Test
    fun `Test F - unit preservation keeps PCS KG LTR BOX and custom units intact`() {
        assertEquals("PCS", ItemEntryFormLogic.resolvePreservedUnitCode("PCS"))
        assertEquals("PCS", ItemEntryFormLogic.resolvePreservedUnitCode(""))
        assertEquals("KG", ItemEntryFormLogic.resolvePreservedUnitCode("kg"))
        assertEquals("LTR", ItemEntryFormLogic.resolvePreservedUnitCode("ltr"))
        assertEquals("BOX", ItemEntryFormLogic.resolvePreservedUnitCode("BOX"))
        assertEquals("MTR", ItemEntryFormLogic.resolvePreservedUnitCode("mtr"))
    }

    @Test
    fun `Test G and H - canAddItemToInvoice requires item name, positive qty, and positive rate`() {
        assertTrue(ItemEntryFormLogic.canAddItemToInvoice("LOUIS BODY OIL 250ML", 12, 155.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("LOUIS BODY OIL 250ML", 0, 155.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("", 12, 155.0))
        assertFalse(ItemEntryFormLogic.canAddItemToInvoice("LOUIS BODY OIL 250ML", 12, 0.0))
    }

    @Test
    fun `Barcode lookup - exact match trims whitespace, preserves leading zeros, rejects partial and SKU similarity`() {
        val items = listOf(
            com.example.data.StockItemEntity(
                id = 1L, name = "Oil 250ml", hsnCode = "3304", unit = "PCS",
                quantity = 10, salePrice = 155.0, itemCode = "890123", barcode = "0089012345678"
            ),
            com.example.data.StockItemEntity(
                id = 2L, name = "Soap Bar", hsnCode = "3401", unit = "PCS",
                quantity = 5, salePrice = 45.0, itemCode = "SOAP-1", barcode = "89012345678"
            ),
            com.example.data.StockItemEntity(
                id = 3L, name = "Dup A", hsnCode = "3304", unit = "PCS",
                quantity = 4, salePrice = 99.0, itemCode = "DUP-A", barcode = "12345000"
            ),
            com.example.data.StockItemEntity(
                id = 4L, name = "Dup B", hsnCode = "3304", unit = "PCS",
                quantity = 7, salePrice = 109.0, itemCode = "DUP-B", barcode = "12345000"
            )
        )

        // Exact match with surrounding spaces & leading zeros preserved
        val exact = ItemEntryFormLogic.findProductsByBarcode(items, "  0089012345678  ")
        assertEquals(1, exact.size)
        assertEquals(1L, exact.first().id)

        // Leading zeros preserved: scanning without leading zeros does NOT match "0089012345678", matches "89012345678"
        val noLead = ItemEntryFormLogic.findProductsByBarcode(items, "89012345678")
        assertEquals(1, noLead.size)
        assertEquals(2L, noLead.first().id)

        // Partial barcode & SKU similarity must NOT match
        assertTrue(ItemEntryFormLogic.findProductsByBarcode(items, "890123").isEmpty())
        assertTrue(ItemEntryFormLogic.findProductsByBarcode(items, "UNKNOWN-999").isEmpty())

        // Multiple matches returned for user selection
        val multi = ItemEntryFormLogic.findProductsByBarcode(items, "12345000")
        assertEquals(2, multi.size)
    }
}
