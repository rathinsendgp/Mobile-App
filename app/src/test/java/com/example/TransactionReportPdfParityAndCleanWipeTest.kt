package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CleanResetCoordinator
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.resolveVoucherStatus
import com.example.util.reports.TransactionReportPdfBuilder
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TransactionReportPdfParityAndCleanWipeTest {

    private fun sampleUiState(): BuildXUiState {
        val company = CompanyProfile(
            id = 0,
            name = "BLUEBIRD ENTERPRISE",
            email = "RATHINSENDGP@GMAIL.COM",
            phone = "9734287678",
            gstin = "19GFRTGDHY12FRSZI",
            fullAddress = "5/15, VIDYASAGAR PALLY, BENACHITY"
        )
        val customer = PartyEntity(
            id = 1L,
            name = "NEW MAA JOGAT GOURI (LOUIS) - BENACHITY",
            area = "BENACHITY",
            partyGroup = "General",
            phone = "8170981092",
            gstin = "",
            type = PartyType.RECEIVABLE,
            balance = 1043.0,
            lastBillLabel = "2026-12-04"
        )
        val supplier = PartyEntity(
            id = 2L,
            name = "OJB HERBALS PVT LTD",
            area = "KOLKATA",
            partyGroup = "Suppliers",
            phone = "9830000001",
            gstin = "19AABCO1234F1Z5",
            type = PartyType.PAYABLE,
            balance = 84982.0,
            lastBillLabel = "2026-12-04"
        )
        val saleVoucher = VoucherEntity(
            id = 10L,
            partyId = 1L,
            partyName = customer.name,
            voucherNumber = "INV-001",
            voucherType = VoucherType.SALE,
            amount = 1043.0,
            taxableValue = 883.90,
            cgst = 79.55,
            sgst = 79.55,
            gstPercent = 18,
            paidAmount = 0.0,
            remainingBalance = 1043.0,
            paymentMode = "Credit",
            dateLabel = "2026-12-04",
            isoDate = "2026-12-04",
            status = "UNPAID"
        )
        val purchase1 = VoucherEntity(
            id = 20L,
            partyId = 2L,
            partyName = supplier.name,
            voucherNumber = "PB-0001",
            voucherType = VoucherType.PURCHASE,
            amount = 10148.0,
            taxableValue = 8600.0,
            cgst = 774.0,
            sgst = 774.0,
            gstPercent = 18,
            paidAmount = 0.0,
            remainingBalance = 10148.0,
            paymentMode = "Credit",
            dateLabel = "2026-12-03",
            isoDate = "2026-12-03",
            status = "UNPAID"
        )
        val purchase2 = VoucherEntity(
            id = 21L,
            partyId = 2L,
            partyName = supplier.name,
            voucherNumber = "PB-0002",
            voucherType = VoucherType.PURCHASE,
            amount = 74834.0,
            taxableValue = 64409.42,
            cgst = 5212.04,
            sgst = 5212.04,
            gstPercent = 18,
            paidAmount = 0.0,
            remainingBalance = 74834.0,
            paymentMode = "Credit",
            dateLabel = "2026-12-04",
            isoDate = "2026-12-04",
            status = "UNPAID"
        )
        val stockItem = StockItemEntity(
            id = 100L,
            name = "LOUIS BODY OIL 525ML",
            hsnCode = "33049990",
            unit = "PCS",
            quantity = 345,
            salePrice = 280.0,
            purchasePrice = 184.4775,
            stockQuantity = 345.145,
            openingStock = 0.0,
            trackInventory = true,
            isService = false
        )
        val saleLine = VoucherLineItemEntity(
            id = 1L,
            voucherId = 10L,
            itemId = 100L,
            itemName = stockItem.name,
            qty = 4.0,
            unit = "PCS",
            rate = 220.975,
            taxableAmount = 883.90,
            gstRate = 18.0,
            totalAmount = 1043.0
        )
        return BuildXUiState(
            activeCompany = company,
            companies = listOf(company),
            parties = listOf(customer, supplier),
            vouchers = listOf(saleVoucher, purchase1, purchase2),
            voucherLineItems = listOf(saleLine),
            stockItems = listOf(stockItem)
        )
    }

    @Test
    fun resolveVoucherStatus_neverTreatsUnpaidAsPaid() {
        val unpaid = VoucherEntity(
            id = 1L,
            partyId = 1L,
            partyName = "Test",
            voucherNumber = "PB-0001",
            voucherType = VoucherType.PURCHASE,
            amount = 10148.0,
            remainingBalance = 10148.0,
            dateLabel = "2026-12-03",
            status = "UNPAID"
        )
        val paid = unpaid.copy(remainingBalance = 0.0, paidAmount = 10148.0, status = "PAID")
        val partial = unpaid.copy(remainingBalance = 5000.0, paidAmount = 5148.0, status = "UNPAID")

        assertEquals("Unpaid", resolveVoucherStatus(unpaid))
        assertEquals("Paid", resolveVoucherStatus(paid))
        assertEquals("Partial", resolveVoucherStatus(partial))
    }

    @Test
    fun purchaseAndSalesDocs_matchWindowsRunningBalanceAnd12Kpis() {
        val uiState = sampleUiState()
        val filter = ReportFilterState(periodPreset = "All Time")

        val purchaseDoc = TransactionReportPdfBuilder.buildSalesOrPurchaseDoc(uiState, filter, isPurchase = true)
        assertTrue(purchaseDoc.isLandscape)
        assertEquals("PURCHASE REPORT (TRANSACTION-WISE)", purchaseDoc.badgeTitle)
        assertEquals(2, purchaseDoc.rows.size)
        assertEquals(10148.0, purchaseDoc.rows[0].runningBalance, 0.01)
        assertEquals(84982.0, purchaseDoc.rows[1].runningBalance, 0.01)
        assertEquals(84982.0, purchaseDoc.grandTotalBalance, 0.01)
        assertEquals(6, purchaseDoc.kpiRow1.size)
        assertEquals(6, purchaseDoc.kpiRow2.size)
        assertTrue(purchaseDoc.balanceRuleText.contains("1 Supplier"))

        val salesDoc = TransactionReportPdfBuilder.buildSalesOrPurchaseDoc(uiState, filter, isPurchase = false)
        assertEquals("SALES REPORT (TRANSACTION-WISE)", salesDoc.badgeTitle)
        assertEquals(1, salesDoc.rows.size)
        assertEquals("Invoice", salesDoc.rows[0].txLabel)
        assertEquals(1043.0, salesDoc.grandTotalBalance, 0.01)
    }

    @Test
    fun dayBook_profitAndLoss_billWiseProfit_balanceSheet_matchWindowsStructure() {
        val uiState = sampleUiState()
        val filter = ReportFilterState(periodPreset = "All Time")

        val dayBook = TransactionReportPdfBuilder.buildDayBookDoc(uiState, filter)
        assertTrue(dayBook.isLandscape)
        assertEquals(3, dayBook.rows.size)
        assertEquals(1043.0, dayBook.totalDebit, 0.01)
        assertEquals(84982.0, dayBook.totalCredit, 0.01)
        assertEquals(2, dayBook.distinctParties)

        val pnl = TransactionReportPdfBuilder.buildProfitAndLossDoc(uiState, filter)
        assertFalse(pnl.isLandscape)
        assertEquals(4, pnl.kpiRow1.size)
        assertEquals(4, pnl.kpiRow2.size)
        assertEquals(6, pnl.sections.size)
        assertEquals("1. SALES", pnl.sections[0].title)
        assertEquals("2. PURCHASE", pnl.sections[1].title)
        assertEquals("3. DIRECT EXPENSES", pnl.sections[2].title)
        assertEquals("4. TAX", pnl.sections[3].title)
        assertEquals("5. STOCK / STOCK MOVEMENT", pnl.sections[4].title)
        assertEquals("5. PROFIT & LOSS CALCULATION", pnl.sections[5].title)

        val billProfit = TransactionReportPdfBuilder.buildBillWiseProfitDoc(uiState, filter)
        assertTrue(billProfit.isLandscape)
        assertEquals(1, billProfit.rows.size)
        assertEquals("UNPAID", billProfit.rows[0].status)
        assertEquals("GSTIN: URP", billProfit.rows[0].gstinLabel)
        assertEquals(4, billProfit.kpiRow1.size)
        assertEquals(4, billProfit.kpiRow2.size)

        val bs = TransactionReportPdfBuilder.buildBalanceSheetDoc(uiState, filter)
        assertFalse(bs.isLandscape)
        assertEquals(4, bs.kpiCards.size)
        assertEquals(1, bs.scheduleACreditors.size)
        assertEquals("OJB HERBALS PVT LTD", bs.scheduleACreditors[0].first)
        assertEquals(1, bs.scheduleBDebtors.size)
        assertEquals("NEW MAA JOGAT GOURI (LOUIS) - BENACHITY", bs.scheduleBDebtors[0].first)
    }

    @Test
    fun cleanResetCoordinator_runsExactlyOnceAndSurvivesProfilePrefsClear() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(CleanResetCoordinator.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        assertTrue(CleanResetCoordinator.shouldRunOneTimeCleanWipe(context))
        CleanResetCoordinator.markOneTimeCleanWipeDone(context)
        assertFalse(CleanResetCoordinator.shouldRunOneTimeCleanWipe(context))

        // Clearing business profile prefs must NOT reset the one-time wipe marker
        context.getSharedPreferences("buildx_business_profiles", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(CleanResetCoordinator.shouldRunOneTimeCleanWipe(context))
    }

    @Test
    fun allFivePartyReportPdfs_matchWindowsOrientationStructureAndRouting() {
        val uiState = sampleUiState()
        val filter = ReportFilterState(periodPreset = "All Time")
        val dummyPayload = com.example.ui.screens.reports.ReportExportPayload(
            title = "Fallback",
            subtitle = "",
            companyName = uiState.activeCompany.name,
            periodLabel = "All Time",
            kpiPairs = emptyList(),
            headers = emptyList(),
            rows = emptyList(),
            footerNote = ""
        )

        val statement = TransactionReportPdfBuilder.buildForReportType(
            com.example.ui.screens.reports.TransactionReportType.PARTY_STATEMENT,
            uiState,
            filter.copy(partyName = "NEW MAA JOGAT GOURI (LOUIS) - BENACHITY"),
            dummyPayload
        ) as com.example.util.reports.PartyStatementReportDoc
        assertFalse(statement.isLandscape)
        assertEquals("STATUS: NET RECEIVABLE", statement.statusBadgeText)
        assertEquals(1, statement.rows.size)
        assertEquals(1043.0, statement.totalDebit, 0.01)
        assertEquals(1043.0, statement.closingNet, 0.01)
        assertTrue(statement.fileBaseName.startsWith("Party_Statement_"))

        val partyPnl = TransactionReportPdfBuilder.buildForReportType(
            com.example.ui.screens.reports.TransactionReportType.PARTY_WISE_PNL,
            uiState,
            filter,
            dummyPayload
        ) as com.example.util.reports.PartyWisePnlReportDoc
        assertFalse(partyPnl.isLandscape)
        assertEquals(1, partyPnl.rows.size)
        assertEquals(883.90, partyPnl.totalSalesTurnover, 0.01)
        assertEquals("High Profit", partyPnl.rows[0].statusLabel)
        assertTrue(partyPnl.fileBaseName.startsWith("Party_Profit_Loss_"))

        val partyByItem = TransactionReportPdfBuilder.buildForReportType(
            com.example.ui.screens.reports.TransactionReportType.PARTY_REPORT_BY_ITEM,
            uiState,
            filter,
            dummyPayload
        ) as com.example.util.reports.PartyReportByItemDoc
        assertTrue(partyByItem.isLandscape)
        assertEquals(1, partyByItem.rows.size)
        assertEquals("-", partyByItem.rows[0].itemCode)
        assertEquals(4.0, partyByItem.netQty, 0.01)
        assertTrue(partyByItem.fileBaseName.startsWith("Party_Report_By_Item_"))

        val salePurchaseByParty = TransactionReportPdfBuilder.buildForReportType(
            com.example.ui.screens.reports.TransactionReportType.SALE_PURCHASE_BY_PARTY,
            uiState,
            filter,
            dummyPayload
        ) as com.example.util.reports.SalePurchaseByPartyDoc
        assertFalse(salePurchaseByParty.isLandscape)
        assertEquals(2, salePurchaseByParty.rows.size)
        assertEquals(1043.0, salePurchaseByParty.netSales, 0.01)
        assertEquals(84982.0, salePurchaseByParty.netPurchase, 0.01)
        assertTrue(salePurchaseByParty.fileBaseName.startsWith("Sale_Purchase_By_Party_"))

        val salePurchaseByGroup = TransactionReportPdfBuilder.buildForReportType(
            com.example.ui.screens.reports.TransactionReportType.SALE_PURCHASE_BY_GROUP,
            uiState,
            filter,
            dummyPayload
        ) as com.example.util.reports.SalePurchaseByPartyGroupDoc
        assertFalse(salePurchaseByGroup.isLandscape)
        assertEquals(2, salePurchaseByGroup.rows.size)
        assertEquals(1043.0, salePurchaseByGroup.netSales, 0.01)
        assertEquals(84982.0, salePurchaseByGroup.netPurchase, 0.01)
        assertTrue(salePurchaseByGroup.fileBaseName.startsWith("Sale_Purchase_By_Party_Group_"))
    }

    @Test
    fun customDateRange_filtersTransactionsAndItemStockAndResolvesPdfBounds() {
        val customFilter = ReportFilterState(
            periodPreset = "Custom Range",
            customStartIso = "2026-12-03",
            customEndIso = "2026-12-04"
        )
        assertTrue(com.example.ui.screens.reports.matchesPeriod("2026-12-03", customFilter))
        assertTrue(com.example.ui.screens.reports.matchesPeriod("2026-12-04", customFilter))
        assertFalse(com.example.ui.screens.reports.matchesPeriod("2026-12-02", customFilter))
        assertFalse(com.example.ui.screens.reports.matchesPeriod("2026-12-05", customFilter))

        // Reversed custom dates should still match inclusively between min and max
        assertTrue(
            com.example.ui.screens.reports.matchesPeriod(
                dateLabel = "2026-12-04",
                preset = "Custom Range",
                customStartIso = "2026-12-10",
                customEndIso = "2026-12-01"
            )
        )
        assertTrue(
            com.example.ui.screens.reports.matchesItemStockDate(
                dateLabel = "2026-12-04",
                preset = "Custom Range",
                customStartIso = "2026-12-01",
                customEndIso = "2026-12-05"
            )
        )
        assertFalse(
            com.example.ui.screens.reports.matchesItemStockDate(
                dateLabel = "2026-11-28",
                preset = "Custom Range",
                customStartIso = "2026-12-01",
                customEndIso = "2026-12-05"
            )
        )

        assertTrue(customFilter.dateRangeSubtitle(isAsOfDate = false).contains("Dec 03"))
        assertTrue(customFilter.dateRangeSubtitle(isAsOfDate = false).contains("Dec 04"))

        // Verify Transaction PDF builder uses custom date bounds and filters vouchers accurately
        val uiState = sampleUiState()
        val onlyDec03Filter = ReportFilterState(
            periodPreset = "Custom Range",
            customStartIso = "2026-12-03",
            customEndIso = "2026-12-03"
        )
        val purchaseDoc = TransactionReportPdfBuilder.buildSalesOrPurchaseDoc(uiState, onlyDec03Filter, isPurchase = true)
        assertEquals(1, purchaseDoc.rows.size)
        assertEquals("PB-0001", purchaseDoc.rows[0].docNo)
        assertEquals("2026-12-03", purchaseDoc.periodStartIso)
        assertEquals("2026-12-03", purchaseDoc.periodEndIso)

        // Verify Party Group & Item Category normalizers always keep unified default label first
        val groups = com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(listOf("", "All Groups", "LOUIS", "louis"))
        assertEquals(listOf("All Party Groups", "LOUIS"), groups)
        val categories = com.example.util.ItemDisplaySanitizer.normalizeItemCategoryOptions(listOf("All Categories (Consolidated)", "Hair Care", "hair care"))
        assertEquals(listOf("All Categories", "Hair Care"), categories)
    }

    @Test
    fun allNineItemStockReportPdfs_matchWindowsOrientationStructureAndFilters() {
        val base = sampleUiState()
        val lowItem = StockItemEntity(
            id = 101L,
            name = "LOUIS HERBAL SHAMPOO 200ML",
            hsnCode = "33051010",
            unit = "PCS",
            quantity = 3,
            minStockAlert = 10.0,
            salePrice = 160.0,
            purchasePrice = 95.0,
            stockQuantity = 3.0,
            trackInventory = true,
            isService = false
        )
        val discountedSale = VoucherEntity(
            id = 11L,
            partyId = 1L,
            partyName = base.parties.first().name,
            voucherNumber = "INV-002",
            voucherType = VoucherType.SALE,
            amount = 330.40,
            taxableValue = 280.0,
            cgst = 25.20,
            sgst = 25.20,
            gstPercent = 18,
            paidAmount = 330.40,
            remainingBalance = 0.0,
            paymentMode = "Cash",
            dateLabel = "2026-12-04",
            isoDate = "2026-12-04",
            status = "PAID"
        )
        val discountedLine = VoucherLineItemEntity(
            id = 2L,
            voucherId = 11L,
            itemId = 101L,
            itemName = lowItem.name,
            qty = 2.0,
            unit = "PCS",
            rate = 160.0,
            discountAmount = 40.0,
            taxableAmount = 280.0,
            gstRate = 18.0,
            totalAmount = 330.40
        )
        val uiState = base.copy(
            stockItems = base.stockItems + lowItem,
            vouchers = base.vouchers + discountedSale,
            voucherLineItems = base.voucherLineItems + discountedLine,
            itemCategories = mapOf(100L to "LOUIS", 101L to "Hair Care"),
            itemBarcodes = mapOf(100L to "item-1796318490076-55-v9hp", 101L to "SKU-SHMP-200")
        )

        // 1. Stock Summary (Portrait)
        val stockSummary = com.example.util.reports.ItemStockReportPdfBuilder.buildStockSummaryDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(stockSummary.isLandscape)
        assertEquals(2, stockSummary.rows.size)
        assertEquals("Stock_Summary_All_Categories_2026-12-01_to_2026-12-31", stockSummary.fileBaseName)
        // Internal item-... UUID must never leak as SKU
        assertEquals("33049990", stockSummary.rows.first { it.itemName.contains("BODY OIL") }.skuOrCode)

        // 2. Stock Detail Movement Ledger (Landscape)
        val stockDetail = com.example.util.reports.ItemStockReportPdfBuilder.buildStockDetailLedgerDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertTrue(stockDetail.isLandscape)
        assertTrue(stockDetail.rows.isNotEmpty())
        assertEquals("Stock_Detail_Ledger_2026-12-01_to_2026-12-31", stockDetail.fileBaseName)

        // 3. Low Stock Summary (Portrait)
        val lowStock = com.example.util.reports.ItemStockReportPdfBuilder.buildLowStockSummaryDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(lowStock.isLandscape)
        assertFalse(lowStock.isHealthy)
        assertEquals(1, lowStock.lowStockCount)
        assertEquals("SKU-SHMP-200", lowStock.rows[0].sku)
        assertEquals("Low_Stock_Summary_2026-12-01_to_2026-12-31", lowStock.fileBaseName)

        // 4. Stock Summary By Category (Portrait)
        val byCat = com.example.util.reports.ItemStockReportPdfBuilder.buildStockSummaryByCategoryDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(byCat.isLandscape)
        assertEquals(2, byCat.rows.size)
        assertEquals("Stock_Summary_By_Item_Category_2026-12-01_to_2026-12-31", byCat.fileBaseName)

        // 5. Sale / Purchase By Category (Portrait)
        val spByCat = com.example.util.reports.ItemStockReportPdfBuilder.buildSalePurchaseByCategoryDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(spByCat.isLandscape)
        assertTrue(spByCat.netSalesTurnover > 0.0)
        assertTrue(spByCat.netPurchaseVolume > 0.0)
        assertEquals("Sale_Purchase_By_Item_Category_2026-12-01_to_2026-12-31", spByCat.fileBaseName)

        // 6. Item Wise P&L (Portrait)
        val itemPnl = com.example.util.reports.ItemStockReportPdfBuilder.buildItemWisePnlDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(itemPnl.isLandscape)
        assertEquals(2, itemPnl.totalItemsTraded)
        assertEquals(40.0, itemPnl.totalDiscountGiven, 0.01)
        assertEquals("Item_Wise_Profit_Loss_All_2026-12-01_to_2026-12-31", itemPnl.fileBaseName)

        // 7. Category Wise P&L (Portrait)
        val catPnl = com.example.util.reports.ItemStockReportPdfBuilder.buildCategoryWisePnlDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(catPnl.isLandscape)
        assertEquals(2, catPnl.totalCategories)
        assertEquals("Item_Category_Wise_Profit_Loss_2026-12-01_to_2026-12-31", catPnl.fileBaseName)

        // 8. Item Report By Party (Portrait, Sale + Purchase + Party Group filter)
        val itemByPartySale = com.example.util.reports.ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
            uiState = uiState,
            isPurchase = false,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31"
        )
        assertFalse(itemByPartySale.isLandscape)
        assertEquals(2, itemByPartySale.rows.size)
        assertEquals("Sales_Item_Report_By_Party_All_Parties_All_Items_2026-12-01_to_2026-12-31", itemByPartySale.fileBaseName)

        val itemByPartyPurchase = com.example.util.reports.ItemStockReportPdfBuilder.buildItemReportByPartyDoc(
            uiState = uiState,
            isPurchase = true,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31",
            selectedPartyGroup = "Suppliers"
        )
        assertFalse(itemByPartyPurchase.isLandscape)
        assertTrue(itemByPartyPurchase.isPurchase)
        assertEquals(1, itemByPartyPurchase.rows.size)

        // 9. Item Wise Discount (Portrait)
        val itemDisc = com.example.util.reports.ItemStockReportPdfBuilder.buildItemWiseDiscountDoc(
            uiState = uiState,
            periodPreset = "Custom Range",
            customStartIso = "2026-12-01",
            customEndIso = "2026-12-31",
            scopeFilter = "Discounted Only"
        )
        assertFalse(itemDisc.isLandscape)
        assertEquals(1, itemDisc.rows.size)
        assertEquals(40.0, itemDisc.totalDiscountGiven, 0.01)
        assertEquals("SKU-SHMP-200", itemDisc.rows[0].sku)
        assertEquals("Item_Wise_Discount_Report_2026-12-01_to_2026-12-31", itemDisc.fileBaseName)
    }
}

