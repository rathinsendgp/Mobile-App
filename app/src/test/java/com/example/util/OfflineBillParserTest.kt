package com.example.util

import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.WindowsInvoiceMathEngine
import com.example.ui.components.SaleLineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineBillParserTest {

    @Test
    fun parsesOcrDecimalSpacesCurrencyAndIndianCommas() {
        val lines = listOf(
            "Description  HSN  Qty  Rate  GST  Amount",
            "1. Asian Paints Apex 20L  3209  2 PCS  ₹1, 250. 50  18%  ₹2, 951. 18",
            "2. Steel Girder Heavy  7216  2 NOS  Rs. 1,25,000.00  18%  Rs. 2,95,000.00",
            "3. PVC Pipe 4 inch  3917  5 PCS  120. 00  18%  708. 00"
        )

        val items = OfflineBillParser.parseExtractedLines(lines)
        assertEquals(3, items.size)

        assertEquals(2.0, items[0].quantity, 0.01)
        assertEquals(1250.50, items[0].rate, 0.01)
        assertEquals(18, items[0].gstPercent)

        assertEquals(2.0, items[1].quantity, 0.01)
        assertEquals(125000.00, items[1].rate, 0.01)
        assertEquals(18, items[1].gstPercent)

        assertEquals(5.0, items[2].quantity, 0.01)
        assertEquals(120.00, items[2].rate, 0.01)
        assertEquals(18, items[2].gstPercent)
    }

    @Test
    fun separatesMrpUnitPriceDiscountTaxableAndLineTotal() {
        val lines = listOf(
            "Particulars  HSN  Qty  MRP  Rate  Disc%  Taxable  GST%  Total",
            "1. Lakme Cream 50g  3304  3 PCS  200.00  150.00  10%  405.00  18%  477.90",
            "2. Dove Shampoo 180ml  3305  4 BTL  250.00  180.00  5%  684.00  18%  807.12"
        )

        val items = OfflineBillParser.parseExtractedLines(lines)
        assertEquals(2, items.size)

        assertEquals(3.0, items[0].quantity, 0.01)
        assertEquals(150.00, items[0].rate, 0.01)
        assertEquals(200.00, items[0].mrp, 0.01)
        assertEquals(10.0, items[0].discountPercent, 0.01)
        assertEquals(18, items[0].gstPercent)

        assertEquals(4.0, items[1].quantity, 0.01)
        assertEquals(180.00, items[1].rate, 0.01)
        assertEquals(250.00, items[1].mrp, 0.01)
        assertEquals(5.0, items[1].discountPercent, 0.01)
        assertEquals(18, items[1].gstPercent)
    }

    @Test
    fun derivesUnitPriceWhenRateColumnMissingOrOcrDropped() {
        val lines = listOf(
            "Item Name  Qty  Taxable  GST  Total",
            "1. LED Bulb 9W  5 PCS  1000.00  18%  1180.00",
            "2. Copper Wire Roll  4 NOS  18%  472.00"
        )

        val items = OfflineBillParser.parseExtractedLines(lines)
        assertEquals(2, items.size)

        // Never grabs 1000.00 (Taxable) or 1180.00 (Line Total) as Unit Price!
        assertEquals(5.0, items[0].quantity, 0.01)
        assertEquals(200.00, items[0].rate, 0.01)
        assertEquals(18, items[0].gstPercent)

        // Never grabs 472.00 (Line Total) as Unit Price!
        assertEquals(4.0, items[1].quantity, 0.01)
        assertEquals(100.00, items[1].rate, 0.01)
        assertEquals(18, items[1].gstPercent)
    }

    @Test
    fun defaultsToScannedUnitPriceOverInventoryPriceAndCalculatesTaxIdenticallyToManualEntry() {
        val stock = listOf(
            StockItemEntity(
                id = 10L,
                name = "Lakme Face Cream 50g",
                hsnCode = "3304",
                unit = "PCS",
                quantity = 25,
                salePrice = 195.0,
                purchasePrice = 140.0,
                mrp = 200.0,
                gstRate = 18,
                isTaxInclusive = true
            )
        )
        val lines = listOf(
            "Particulars  HSN  Qty  Rate  Disc%  GST%  Amount",
            "1. Lakme Face Cream 50g  3304  3 PCS  150.00  10%  18%  477.90"
        )

        val matched = OfflineBillParser.parseAndMatchBill(
            lines = lines,
            stockItems = stock,
            isPurchase = false
        )
        assertEquals(1, matched.size)
        val item = matched.first()
        assertNotNull(item.matchedStockItem)
        // Defaults to scanned bill unit price (150.0), not inventory price (195.0)
        assertEquals(150.00, item.scannedUnitPrice, 0.01)
        assertEquals(150.00, item.rate, 0.01)

        // Verify voucher calculation matches manual entry identically (pre-tax unit price -> isTaxInclusive = false)
        val saleLine = SaleLineItem(
            id = 1L,
            name = item.matchedStockItem!!.name,
            hsnCode = item.hsnCode,
            batch = "",
            quantity = 3,
            unit = item.unit,
            rate = item.rate,
            discountPercent = item.discountPercent,
            gstPercent = item.gstPercent,
            stockItemId = item.matchedStockItem!!.id,
            fractionalQty = item.quantity,
            isTaxInclusive = false,
            mrp = item.mrp
        )
        val invoice = WindowsInvoiceMathEngine.calculateInvoiceTotals(
            lines = listOf(saleLine.toWindowsLineInput(stock)),
            config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                isTaxActive = true,
                isComposition = false,
                isPurchase = false,
                isInterState = false,
                roundOffEnabled = false
            )
        )
        assertEquals(405.00, invoice.taxableValue, 0.01)
        assertEquals(36.45, invoice.cgst, 0.01)
        assertEquals(36.45, invoice.sgst, 0.01)
        assertEquals(72.90, invoice.totalGst, 0.01)
        assertEquals(477.90, invoice.payableToParty, 0.01)
        assertTrue(saleLine.rate > 0.0)
    }

    @Test
    fun blocksBlindAutoMatchOnConflictingWattageAndVolumeSpecs() {
        val stockOnly12WAnd1L = listOf(
            StockItemEntity(
                id = 101L,
                name = "Syska LED Bulb 12W",
                hsnCode = "8539",
                unit = "PCS",
                quantity = 50,
                salePrice = 140.0,
                purchasePrice = 95.0,
                gstRate = 18
            ),
            StockItemEntity(
                id = 102L,
                name = "Dove Hair Shampoo 1L",
                hsnCode = "3305",
                unit = "BTL",
                quantity = 20,
                salePrice = 620.0,
                purchasePrice = 480.0,
                gstRate = 18
            )
        )
        val lines = listOf(
            "Particulars  HSN  Qty  Rate  GST%  Amount",
            "1. Syska LED Bulb 9W  8539  10 PCS  75.00  18%  885.00",
            "2. Dove Hair Shampoo 500ml  3305  4 BTL  310.00  18%  1463.20"
        )

        val matched = OfflineBillParser.parseAndMatchBill(
            lines = lines,
            stockItems = stockOnly12WAnd1L,
            isPurchase = true
        )
        assertEquals(2, matched.size)

        // 9W must NOT blind-match 12W
        val bulb = matched[0]
        assertNull(bulb.matchedStockItem)
        assertEquals(BillItemMatchSource.SPEC_CONFLICT, bulb.matchSource)
        assertNotNull(bulb.conflictCandidateItem)
        assertEquals(101L, bulb.conflictCandidateItem!!.id)
        assertTrue(bulb.hasSpecConflict)
        assertTrue(bulb.specConflicts.any { it.attribute == "Wattage" })

        // 500ml must NOT blind-match 1L
        val shampoo = matched[1]
        assertNull(shampoo.matchedStockItem)
        assertEquals(BillItemMatchSource.SPEC_CONFLICT, shampoo.matchSource)
        assertEquals(102L, shampoo.conflictCandidateItem!!.id)
        assertTrue(shampoo.specConflicts.any { it.attribute == "Volume" })

        // When exact 9W variant IS in inventory alongside 12W, auto-matches 9W cleanly
        val stockWithBoth = stockOnly12WAnd1L + StockItemEntity(
            id = 103L,
            name = "Syska LED Bulb 9W",
            hsnCode = "8539",
            unit = "PCS",
            quantity = 40,
            salePrice = 110.0,
            purchasePrice = 72.0,
            gstRate = 18
        )
        val matchedWithExact = OfflineBillParser.parseAndMatchBill(
            lines = listOf(
                "Particulars  HSN  Qty  Rate  GST%  Amount",
                "1. Syska LED Bulb 9W  8539  10 PCS  75.00  18%  885.00"
            ),
            stockItems = stockWithBoth,
            isPurchase = true
        )
        assertEquals(1, matchedWithExact.size)
        assertNotNull(matchedWithExact[0].matchedStockItem)
        assertEquals(103L, matchedWithExact[0].matchedStockItem!!.id)
        assertFalse(matchedWithExact[0].hasSpecConflict)
    }

    @Test
    fun prioritizesSupplierSpecificAliasAndBlocksFuzzyAliasAcrossSpecConflict() {
        val stockA = StockItemEntity(
            id = 201L,
            name = "Havells LED Bulb 9W Cool White",
            hsnCode = "8539",
            unit = "PCS",
            quantity = 30,
            salePrice = 120.0,
            purchasePrice = 80.0,
            gstRate = 12
        )
        val stockB = StockItemEntity(
            id = 202L,
            name = "Philips LED Bulb 9W Cool White",
            hsnCode = "8539",
            unit = "PCS",
            quantity = 30,
            salePrice = 130.0,
            purchasePrice = 85.0,
            gstRate = 18
        )
        val stock = listOf(stockA, stockB)
        val normAlias = BillScanAliasStore.normalizeAliasKey("LED BLB 9W CW")
        val supplierKey = BillScanAliasStore.normalizeSupplierKey(55L, "Metro Electricals")

        val firmRule = LearnedAliasEntry(
            normalizedAlias = normAlias,
            rawAlias = "LED BLB 9W CW",
            stockItemId = stockA.id,
            stockItemName = stockA.name,
            updatedAt = 1000L,
            supplierKey = "",
            preferredGstPercent = 12
        )
        val supplierRule = LearnedAliasEntry(
            normalizedAlias = normAlias,
            rawAlias = "LED BLB 9W CW",
            stockItemId = stockB.id,
            stockItemName = stockB.name,
            updatedAt = 2000L,
            supplierKey = supplierKey,
            supplierName = "Metro Electricals",
            preferredUnit = "BOX",
            preferredGstPercent = 18
        )
        val aliases = mapOf(
            firmRule.ruleId to firmRule,
            supplierRule.ruleId to supplierRule
        )

        // Supplier-specific alias wins over firm-wide alias & applies learned unit/GST
        val fromMetro = OfflineBillParser.parseAndMatchBill(
            lines = listOf(
                "Description  Qty  Rate  Amount",
                "1. LED BLB 9W CW  5  85.00  425.00"
            ),
            stockItems = stock,
            isPurchase = true,
            learnedAliases = aliases,
            supplierKey = supplierKey
        )
        assertEquals(1, fromMetro.size)
        assertEquals(BillItemMatchSource.SUPPLIER_LEARNED, fromMetro[0].matchSource)
        assertEquals(stockB.id, fromMetro[0].matchedStockItem?.id)
        assertEquals("BOX", fromMetro[0].unit)
        assertEquals(18, fromMetro[0].gstPercent)

        // Conflicting wattage (12W) must NEVER fuzzy-match the 9W learned alias
        val conflictingLookup = BillScanAliasStore.findLearnedMatch(
            detectedBillText = "LED BLB 12W CW",
            aliases = aliases,
            stockItems = stock,
            supplierKey = supplierKey
        )
        assertNull(conflictingLookup)
    }

    @Test
    fun extractsBillSummaryTotalsFlagsMathDiscrepancyAndDetectsDuplicateInvoice() {
        val stock = listOf(
            StockItemEntity(
                id = 301L,
                name = "Anchor Switch 6A",
                hsnCode = "8536",
                unit = "PCS",
                quantity = 100,
                salePrice = 45.0,
                purchasePrice = 30.0,
                gstRate = 18
            )
        )
        val billLines = listOf(
            "METRO ELECTRICAL DISTRIBUTORS",
            "Tax Invoice No: ME/26-27/0419   Date: 06/12/2026",
            "Description  HSN  Qty  Rate  GST%  Amount",
            "1. Anchor Switch 6A  8536  10 PCS  30.00  18%  354.00",
            "Subtotal Taxable Value: 300.00",
            "CGST 9%: 27.00",
            "SGST 9%: 27.00",
            "Grand Total: 354.00"
        )

        val parsedDoc = OfflineBillParser.parseBillDocumentAndMatch(
            lines = billLines,
            stockItems = stock,
            isPurchase = true
        )
        assertEquals("ME/26-27/0419", parsedDoc.detectedInvoiceNumber)
        assertEquals(300.00, parsedDoc.detectedBillSubtotal ?: 0.0, 0.01)
        assertEquals(54.00, parsedDoc.detectedBillGst ?: 0.0, 0.01)
        assertEquals(354.00, parsedDoc.detectedBillGrandTotal ?: 0.0, 0.01)

        // Row math check: consistent vs discrepant
        assertNull(
            OfflineBillParser.checkRowMathDiscrepancy(
                taxableAmount = 300.0,
                lineTotal = 354.0,
                lineTotalHint = 354.0
            )
        )
        val discrepancy = OfflineBillParser.checkRowMathDiscrepancy(
            taxableAmount = 300.0,
            lineTotal = 354.0,
            lineTotalHint = 450.0
        )
        assertNotNull(discrepancy)
        assertEquals(-96.0, discrepancy!!.difference, 0.01)

        // Duplicate invoice detection (Purchase note "Sup Inv: ME/26-27/0419")
        val existingVouchers = listOf(
            VoucherEntity(
                id = 9001L,
                partyName = "Metro Electrical Distributors",
                voucherType = VoucherType.PURCHASE,
                voucherNumber = "PUR-0012",
                amount = 354.0,
                dateLabel = "06/12/2026",
                status = "UNPAID",
                note = "Sup Inv: ME/26-27/0419 (06/12/2026) • Goods received"
            )
        )
        val dup = OfflineBillParser.findDuplicateVoucher(
            detectedInvoiceNo = parsedDoc.detectedInvoiceNumber,
            existingVouchers = existingVouchers,
            isPurchase = true
        )
        assertNotNull(dup)
        assertEquals(9001L, dup!!.id)

        // Sale voucher with same number is NOT flagged when scanning a Purchase bill (direction-aware)
        val noDupSale = OfflineBillParser.findDuplicateVoucher(
            detectedInvoiceNo = parsedDoc.detectedInvoiceNumber,
            existingVouchers = existingVouchers,
            isPurchase = false
        )
        assertNull(noDupSale)
    }

    @Test
    fun keepsPurchaseRateAndSaleRateStrictlySeparatedWhenScannedRateMissing() {
        val stockOnlySalePrice = listOf(
            StockItemEntity(
                id = 401L,
                name = "Orient Ceiling Fan 1200mm",
                hsnCode = "8414",
                unit = "PCS",
                quantity = 12,
                salePrice = 2450.0,
                purchasePrice = 0.0, // Purchase rate not set yet!
                gstRate = 18
            )
        )
        val syntheticItem = ScannedBillItem(
            id = 1L,
            detectedName = "Orient Ceiling Fan 1200mm",
            hsnCode = "8414",
            quantity = 2.0,
            unit = "PCS",
            rate = 0.0,
            scannedUnitPrice = 0.0
        )

        // Purchase scan must NOT leak salePrice (2450.0) into purchase rate!
        val purchaseMatched = OfflineBillParser.matchItemToInventory(
            scanned = syntheticItem,
            stockItems = stockOnlySalePrice,
            isPurchase = true
        )
        assertEquals(401L, purchaseMatched.matchedStockItem?.id)
        assertEquals(0.0, purchaseMatched.rate, 0.01)

        // Sale scan DOES fall back to salePrice (2450.0) when scanned rate is 0
        val saleMatched = OfflineBillParser.matchItemToInventory(
            scanned = syntheticItem,
            stockItems = stockOnlySalePrice,
            isPurchase = false
        )
        assertEquals(401L, saleMatched.matchedStockItem?.id)
        assertEquals(2450.0, saleMatched.rate, 0.01)
    }

    @Test
    fun parsesAttachedUnitsPipesAtRatesMultiPageSubtotalsAndProductsContainingFor() {
        val lines = listOf(
            "SL | Item Name | HSN | Qty | Rate | Total",
            "1 | Fast Charger for Phone | 8504 | 5PCS | @250.00 | 1250.00",
            "2 | Filter Cartridge for RO | 8421 | 10NOS | 180.00 | 1800.00",
            "Sub Total: 3050.00",
            "Page 1 of 2",
            "Item | Qty | Rate | Total",
            "3 | Extension Cord 5M | 2BOX | 450.00 | 900.00",
            "Grand Total: 3950.00"
        )
        val items = OfflineBillParser.parseExtractedLines(lines)
        assertEquals(3, items.size)

        assertTrue(items[0].detectedName.contains("Fast Charger for Phone"))
        assertEquals(5.0, items[0].quantity, 0.01)
        assertEquals("PCS", items[0].unit)
        assertEquals(250.00, items[0].rate, 0.01)

        assertTrue(items[1].detectedName.contains("Filter Cartridge for RO"))
        assertEquals(10.0, items[1].quantity, 0.01)
        assertEquals("NOS", items[1].unit)
        assertEquals(180.00, items[1].rate, 0.01)

        // Multi-page continuation past "Sub Total" onto Page 2 header!
        assertTrue(items[2].detectedName.contains("Extension Cord 5M"))
        assertEquals(2.0, items[2].quantity, 0.01)
        assertEquals("BOX", items[2].unit)
        assertEquals(450.00, items[2].rate, 0.01)
    }

    @Test
    fun parsesSinglePriceThermalRowsInsideDetectedTable() {
        val lines = listOf(
            "Description  Amt",
            "1. Bisleri Water 1L  20.00",
            "2. Parle G Biscuit 100g  10.00",
            "Total Payable: 30.00"
        )
        val items = OfflineBillParser.parseExtractedLines(lines)
        assertEquals(2, items.size)
        assertEquals(1.0, items[0].quantity, 0.01)
        assertEquals(20.00, items[0].rate, 0.01)
        assertEquals(1.0, items[1].quantity, 0.01)
        assertEquals(10.00, items[1].rate, 0.01)
    }

    @Test
    fun resolveDisplayDocNoPrefersRealSequentialOrOfficialNoOverOfflineTempRef() {
        val syncedOfficial = VoucherEntity(
            id = 1L,
            partyName = "Cash",
            voucherType = VoucherType.SALE,
            voucherNumber = "OFF-INV-20261206-A1B2",
            officialDocNo = "INV-0008",
            localTempRef = "OFF-INV-20261206-A1B2",
            amount = 500.0,
            dateLabel = "06/12/2026",
            status = "SYNCED"
        )
        assertEquals("INV-0008", com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(syncedOfficial))

        val localClean = VoucherEntity(
            id = 2L,
            partyName = "Supplier",
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "PUR-0014",
            officialDocNo = "OFF-PB-20261206-XYZ",
            localTempRef = "OFF-PB-20261206-XYZ",
            amount = 1200.0,
            dateLabel = "06/12/2026",
            status = "UNPAID"
        )
        assertEquals("PUR-0014", com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(localClean))
    }
}


