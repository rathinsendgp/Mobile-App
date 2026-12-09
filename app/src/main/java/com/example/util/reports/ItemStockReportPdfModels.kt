package com.example.util.reports

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsStockValuationEngine
import com.example.ui.screens.reports.formatItemStockHeaderPeriodPill
import com.example.ui.screens.reports.isBeforePeriodStart
import com.example.ui.screens.reports.isOnOrBeforePeriodEnd
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.ui.screens.reports.matchesItemStockDate
import com.example.ui.screens.reports.roundReportMoney
import com.example.util.ItemDisplaySanitizer
import com.example.viewmodel.BuildXUiState
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// =============================================================================
// 1. STOCK SUMMARY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class StockSummaryPdfRow(
    val index: Int,
    val itemName: String,
    val category: String,
    val skuOrCode: String,
    val unit: String,
    val openingQty: Double,
    val inQty: Double,
    val outQty: Double,
    val currentQty: Double,
    val purchaseRate: Double,
    val sellingRate: Double,
    val stockValue: Double,
    val statusLabel: String,
    val statusTone: ReportKpiTone
)

data class StockSummaryReportDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedOn: String,
    val categoryScopeLabel: String,
    val evaluatedCount: Int,
    val totalCatalogCount: Int,
    val totalItems: Int,
    val inStockCount: Int,
    val lowStockCount: Int,
    val outOfStockCount: Int,
    val totalOpeningQty: Double,
    val totalInQty: Double,
    val totalOutQty: Double,
    val totalCurrentQty: Double,
    val totalStockValue: Double,
    val rows: List<StockSummaryPdfRow>,
    val valuationMethodLabel: String = "FIFO"
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Stock Summary"
    override val fileBaseName: String = run {
        val catToken = if (categoryScopeLabel.startsWith("All Categories", ignoreCase = true)) {
            "All_Categories"
        } else {
            sanitizeFileToken(categoryScopeLabel)
        }
        "Stock_Summary_${catToken}_${periodStartIso}_to_${periodEndIso}"
    }
}

// =============================================================================
// 2. STOCK DETAIL MOVEMENT LEDGER — A4 LANDSCAPE (842 x 595)
// =============================================================================

data class StockDetailLedgerPdfRow(
    val index: Int,
    val dateIso: String,
    val voucherNo: String,
    val typeLabel: String,
    val partyName: String,
    val itemName: String,
    val category: String,
    val inwardQty: Double,
    val outwardQty: Double,
    val balanceQty: Double,
    val rate: Double,
    val value: Double
)

data class StockDetailLedgerReportDoc(
    override val company: ReportCompanyHeader,
    val itemScopeLabel: String,
    val categoryScopeLabel: String,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val totalMovements: Int,
    val totalInwardQty: Double,
    val totalOutwardQty: Double,
    val netBalanceQty: Double,
    val netMovementValue: Double,
    val rows: List<StockDetailLedgerPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = true
    override val documentTitle: String = "STOCK DETAIL MOVEMENT LEDGER"
    override val fileBaseName: String =
        "Stock_Detail_Ledger_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 3. LOW STOCK SUMMARY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class LowStockPdfRow(
    val index: Int,
    val sku: String,
    val productName: String,
    val category: String,
    val purchaseRate: Double,
    val saleRate: Double,
    val currentQty: Double,
    val unit: String,
    val minReorder: Double,
    val stockValue: Double,
    val statusLabel: String
)

data class LowStockSummaryReportDoc(
    override val company: ReportCompanyHeader,
    val categoryScopeLabel: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val lowStockCount: Int,
    val criticalReorderCount: Int,
    val atRiskValuation: Double,
    val totalMinReorder: Double,
    val reorderStatusLabel: String,
    val isHealthy: Boolean,
    val rows: List<LowStockPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "LOW STOCK SUMMARY"
    override val fileBaseName: String =
        "Low_Stock_Summary_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 4. STOCK SUMMARY BY CATEGORY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class StockCategoryPdfRow(
    val index: Int,
    val category: String,
    val itemCount: Int,
    val openingQty: Double,
    val stockInQty: Double,
    val stockOutQty: Double,
    val currentQty: Double,
    val valuation: Double,
    val lowStockCount: Int
)

data class StockSummaryByCategoryReportDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val totalItems: Int,
    val totalOpeningQty: Double,
    val totalStockInQty: Double,
    val totalStockOutQty: Double,
    val totalStockQty: Double,
    val totalValuation: Double,
    val totalLowStockItems: Int,
    val rows: List<StockCategoryPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "STOCK SUMMARY BY CATEGORY"
    override val fileBaseName: String =
        "Stock_Summary_By_Item_Category_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 5. SALE / PURCHASE BY CATEGORY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class SalePurchaseCategoryPdfRow(
    val index: Int,
    val category: String,
    val itemCount: Int,
    val totalSales: Double,
    val salesReturn: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val purchaseReturn: Double,
    val netPurchase: Double
)

data class SalePurchaseByCategoryReportDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val totalItems: Int,
    val totalSales: Double,
    val totalSalesReturns: Double,
    val netSalesTurnover: Double,
    val totalPurchase: Double,
    val totalPurchaseReturns: Double,
    val netPurchaseVolume: Double,
    val rows: List<SalePurchaseCategoryPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "SALE / PURCHASE BY CATEGORY"
    override val fileBaseName: String =
        "Sale_Purchase_By_Item_Category_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 6. ITEM WISE PROFIT AND LOSS — A4 PORTRAIT (595 x 842)
// =============================================================================

data class ItemWisePnlPdfRow(
    val index: Int,
    val itemName: String,
    val sku: String,
    val soldQty: Double,
    val unit: String,
    val grossSales: Double,
    val discount: Double,
    val netSales: Double,
    val cogs: Double,
    val grossProfit: Double,
    val marginPct: Double
)

data class ItemWisePnlReportDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val categoryScopeLabel: String,
    val itemScopeLabel: String,
    val totalItemsTraded: Int,
    val totalUnitsSold: Double,
    val totalGrossSales: Double,
    val totalDiscountGiven: Double,
    val netSalesTurnover: Double,
    val totalCogs: Double,
    val grossProfit: Double,
    val grossMarginPct: Double,
    val rows: List<ItemWisePnlPdfRow>,
    val valuationMethodLabel: String = "FIFO"
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Item Wise Profit And Loss"
    override val fileBaseName: String =
        "Item_Wise_Profit_Loss_${sanitizeFileToken(categoryScopeLabel)}_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 7. CATEGORY WISE PROFIT & LOSS — A4 PORTRAIT (595 x 842)
// =============================================================================

data class CategoryWisePnlPdfRow(
    val index: Int,
    val category: String,
    val itemCount: Int,
    val soldQty: Double,
    val grossSales: Double,
    val discount: Double,
    val returns: Double,
    val netSales: Double,
    val cogs: Double,
    val grossProfit: Double,
    val grossLoss: Double,
    val marginPct: Double
)

data class CategoryWisePnlReportDoc(
    override val company: ReportCompanyHeader,
    val categoryScopeLabel: String,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val totalCategories: Int,
    val totalSoldQty: Double,
    val totalGrossSales: Double,
    val totalDiscount: Double,
    val totalReturns: Double,
    val totalNetSales: Double,
    val totalCogs: Double,
    val totalGrossProfit: Double,
    val totalGrossLoss: Double,
    val netProfitBalance: Double,
    val averageMarginPct: Double,
    val rows: List<CategoryWisePnlPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "CATEGORY WISE PROFIT & LOSS"
    override val fileBaseName: String =
        "Item_Category_Wise_Profit_Loss_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 8. SALES / PURCHASE ITEM REPORT BY PARTY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class ItemByPartyPdfRow(
    val index: Int,
    val partyName: String,
    val gstinOrUrp: String,
    val partyGroup: String,
    val itemName: String,
    val qty: Double,
    val unit: String,
    val grossAmount: Double,
    val discountAmount: Double,
    val returnAmount: Double,
    val netAmount: Double
)

data class ItemReportByPartyReportDoc(
    override val company: ReportCompanyHeader,
    val isPurchase: Boolean,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedOn: String,
    val partyGroupScopeLabel: String,
    val categoryScopeLabel: String,
    val itemScopeLabel: String,
    val distinctPartiesCount: Int,
    val distinctItemsCount: Int,
    val totalUnits: Double,
    val totalGross: Double,
    val totalDiscount: Double,
    val totalReturn: Double,
    val totalNet: Double,
    val rows: List<ItemByPartyPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String =
        if (isPurchase) "Purchase Item Report By Party" else "Sales Item Report By Party"
    override val fileBaseName: String = run {
        val partyToken = if (partyGroupScopeLabel.startsWith("All Parties", ignoreCase = true)) {
            "All_Parties"
        } else {
            sanitizeFileToken(partyGroupScopeLabel)
        }
        val itemToken = if (itemScopeLabel.startsWith("All Items", ignoreCase = true)) {
            "All_Items"
        } else {
            sanitizeFileToken(itemScopeLabel)
        }
        "${if (isPurchase) "Purchase" else "Sales"}_Item_Report_By_Party_${partyToken}_${itemToken}_${periodStartIso}_to_${periodEndIso}"
    }
}

// =============================================================================
// 9. ITEM WISE DISCOUNT — A4 PORTRAIT (595 x 842)
// =============================================================================

data class ItemWiseDiscountPdfRow(
    val index: Int,
    val itemName: String,
    val sku: String,
    val category: String,
    val saleQty: Double,
    val unit: String,
    val grossAmount: Double,
    val discountAmount: Double,
    val netSalesValue: Double,
    val avgDiscPct: Double
)

data class ItemWiseDiscountReportDoc(
    override val company: ReportCompanyHeader,
    val categoryScopeLabel: String,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedDateShort: String,
    val totalSaleQty: Double,
    val totalGrossSales: Double,
    val totalDiscountGiven: Double,
    val netRealizedValue: Double,
    val overallDiscountPct: Double,
    val rows: List<ItemWiseDiscountPdfRow>
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "ITEM WISE DISCOUNT"
    override val fileBaseName: String =
        "Item_Wise_Discount_Report_${periodStartIso}_to_${periodEndIso}"
}

private fun sanitizeFileToken(raw: String): String {
    return raw.trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .ifBlank { "All" }
        .take(48)
}

// =============================================================================
// BUILDERS FOR ALL 9 WINDOWS-PARITY ITEM & STOCK REPORT PDFs
// =============================================================================

object ItemStockReportPdfBuilder {

    fun windowsLongTimestamp(now: Date = Date()): String =
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(now)
            .replace("AM", "am")
            .replace("PM", "pm")

    fun windowsShortDate(now: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(now)

    private fun resolveCategory(item: com.example.data.StockItemEntity?, uiState: BuildXUiState): String {
        return item?.category?.takeIf { it.isNotBlank() }
            ?: item?.let { uiState.itemCategories[it.id] }?.takeIf { it.isNotBlank() }
            ?: "General"
    }

    private fun resolveDisplayCodeOrHsn(item: com.example.data.StockItemEntity, uiState: BuildXUiState): String {
        val raw = item.itemCode.ifBlank { uiState.itemBarcodes[item.id].orEmpty() }
        return ItemDisplaySanitizer.sanitizeDisplaySku(raw, item.serverId)
            ?: item.hsnCode.trim().ifBlank { "-" }
    }

    private fun resolveStrictSkuOrDash(item: com.example.data.StockItemEntity?, uiState: BuildXUiState): String {
        if (item == null) return "-"
        val raw = item.itemCode.ifBlank { uiState.itemBarcodes[item.id].orEmpty() }
        return ItemDisplaySanitizer.sanitizeDisplaySku(raw, item.serverId) ?: "-"
    }

    // -------------------------------------------------------------------------
    // 1. STOCK SUMMARY
    // -------------------------------------------------------------------------
    fun buildStockSummaryDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        statusTab: String = "All Items",
        searchQuery: String = "",
        now: Date = Date()
    ): StockSummaryReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter {
            !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds
        }
        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val valuationLabel = when {
            valuationMethod.contains("WEIGHTED", true) || valuationMethod.contains("AVG", true) -> "Weighted Average"
            valuationMethod.contains("LIFO", true) -> "LIFO"
            else -> "FIFO (First In, First Out)"
        }
        val allNonDeletedMovements = uiState.stockMovements.filter { !it.isDeleted }
        val movementsUpToEnd = allNonDeletedMovements.filter {
            isOnOrBeforePeriodEnd(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso)
        }
        val fifoResult = if (movementsUpToEnd.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(
                items = activeItems,
                movements = movementsUpToEnd,
                method = valuationMethod
            ).items.associateBy { it.itemId }
        } else {
            emptyMap()
        }

        val inByItem = mutableMapOf<Long, Double>()
        val outByItem = mutableMapOf<Long, Double>()
        val afterInByItem = mutableMapOf<Long, Double>()
        val afterOutByItem = mutableMapOf<Long, Double>()
        val allNonOpeningMovements = allNonDeletedMovements.filter {
            !it.sourceDocumentType.equals("OPENING", ignoreCase = true)
        }
        if (allNonOpeningMovements.isNotEmpty()) {
            allNonOpeningMovements.forEach { m ->
                val rawDate = m.isoDate.ifBlank { m.remarks }
                val q = abs(m.quantity).takeIf { it.isFinite() } ?: 0.0
                val isIn = m.movementType.equals("IN", ignoreCase = true)
                when {
                    matchesItemStockDate(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) inByItem[m.itemId] = (inByItem[m.itemId] ?: 0.0) + q
                        else outByItem[m.itemId] = (outByItem[m.itemId] ?: 0.0) + q
                    }
                    !isOnOrBeforePeriodEnd(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) afterInByItem[m.itemId] = (afterInByItem[m.itemId] ?: 0.0) + q
                        else afterOutByItem[m.itemId] = (afterOutByItem[m.itemId] ?: 0.0) + q
                    }
                }
            }
        } else {
            val validVouchers = uiState.vouchers.filter { v ->
                isValidReportVoucher(v)
            }.associateBy { it.id }
            uiState.voucherLineItems.forEach { line ->
                val v = validVouchers[line.voucherId] ?: return@forEach
                val rawDate = v.isoDate.ifBlank { v.dateLabel }
                val q = abs(line.qty + line.freeQty).takeIf { it.isFinite() } ?: 0.0
                val isIn = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
                val isOut = v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.DEBIT_NOTE
                if (!isIn && !isOut) return@forEach
                when {
                    matchesItemStockDate(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) inByItem[line.itemId] = (inByItem[line.itemId] ?: 0.0) + q
                        else outByItem[line.itemId] = (outByItem[line.itemId] ?: 0.0) + q
                    }
                    !isOnOrBeforePeriodEnd(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) afterInByItem[line.itemId] = (afterInByItem[line.itemId] ?: 0.0) + q
                        else afterOutByItem[line.itemId] = (afterOutByItem[line.itemId] ?: 0.0) + q
                    }
                }
            }
            uiState.stockAdjustments.forEach { adj ->
                val delta = adj.deltaQty.toDouble()
                when {
                    matchesItemStockDate(adj.dateLabel, periodPreset, customStartIso, customEndIso) -> {
                        if (delta > 0.0) inByItem[adj.itemId] = (inByItem[adj.itemId] ?: 0.0) + delta
                        else if (delta < 0.0) outByItem[adj.itemId] = (outByItem[adj.itemId] ?: 0.0) + abs(delta)
                    }
                    !isOnOrBeforePeriodEnd(adj.dateLabel, periodPreset, customStartIso, customEndIso) -> {
                        if (delta > 0.0) afterInByItem[adj.itemId] = (afterInByItem[adj.itemId] ?: 0.0) + delta
                        else if (delta < 0.0) afterOutByItem[adj.itemId] = (afterOutByItem[adj.itemId] ?: 0.0) + abs(delta)
                    }
                }
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val filteredItems = activeItems.filter { item ->
            val cat = resolveCategory(item, uiState)
            val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
            val closingAsOf = (item.stockQuantity - (afterInByItem[item.id] ?: 0.0) + (afterOutByItem[item.id] ?: 0.0))
                .takeIf { it.isFinite() } ?: 0.0
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || cat.equals(selectedCategory, true)
            val matchesTab = when (statusTab) {
                "Low Stock" -> closingAsOf > 0.0001 && closingAsOf <= reorder + 0.0001
                "Out of Stock" -> closingAsOf <= 0.0001
                else -> true
            }
            val code = resolveDisplayCodeOrHsn(item, uiState)
            val matchesQuery = qLower.isEmpty() ||
                item.name.lowercase(Locale.US).contains(qLower) ||
                cat.lowercase(Locale.US).contains(qLower) ||
                item.hsnCode.lowercase(Locale.US).contains(qLower) ||
                code.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesTab && matchesQuery
        }.sortedBy { it.name.lowercase(Locale.US) }

        val rows = filteredItems.mapIndexed { idx, item ->
            val cat = resolveCategory(item, uiState)
            val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
            val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            val inQty = inByItem[item.id] ?: 0.0
            val outQty = outByItem[item.id] ?: 0.0
            val currentQty = (item.stockQuantity - (afterInByItem[item.id] ?: 0.0) + (afterOutByItem[item.id] ?: 0.0))
                .takeIf { it.isFinite() } ?: 0.0
            val openingQty = currentQty - inQty + outQty
            val purchaseRate = (if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice).takeIf { it.isFinite() } ?: 0.0
            val sellingRate = item.salePrice.takeIf { it.isFinite() } ?: 0.0
            val stockVal = roundReportMoney(
                fifoResult[item.id]?.closingValue ?: (currentQty.coerceAtLeast(0.0) * purchaseRate)
            )
            val (statusLabel, statusTone) = when {
                currentQty < -0.0001 -> "Neg. Stock" to ReportKpiTone.ROSE
                currentQty <= 0.0001 -> "Out of Stock" to ReportKpiTone.ROSE
                currentQty <= reorder + 0.0001 -> "Low Stock" to ReportKpiTone.AMBER
                else -> "In Stock" to ReportKpiTone.EMERALD
            }
            StockSummaryPdfRow(
                index = idx + 1,
                itemName = item.name,
                category = cat,
                skuOrCode = resolveDisplayCodeOrHsn(item, uiState),
                unit = unit,
                openingQty = openingQty,
                inQty = inQty,
                outQty = outQty,
                currentQty = currentQty,
                purchaseRate = purchaseRate,
                sellingRate = sellingRate,
                stockValue = stockVal,
                statusLabel = statusLabel,
                statusTone = statusTone
            )
        }

        val scopeCat = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) {
            "All Categories (Consolidated)"
        } else {
            selectedCategory
        }

        return StockSummaryReportDoc(
            company = company,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedOn = windowsLongTimestamp(now),
            categoryScopeLabel = scopeCat,
            evaluatedCount = rows.size,
            totalCatalogCount = activeItems.size,
            totalItems = rows.size,
            inStockCount = rows.count { it.statusTone == ReportKpiTone.EMERALD },
            lowStockCount = rows.count { it.statusTone == ReportKpiTone.AMBER },
            outOfStockCount = rows.count { it.statusTone == ReportKpiTone.ROSE },
            totalOpeningQty = rows.sumOf { it.openingQty },
            totalInQty = rows.sumOf { it.inQty },
            totalOutQty = rows.sumOf { it.outQty },
            totalCurrentQty = rows.sumOf { it.currentQty },
            totalStockValue = roundReportMoney(rows.sumOf { it.stockValue }),
            rows = rows,
            valuationMethodLabel = valuationLabel
        )
    }

    // -------------------------------------------------------------------------
    // 2. STOCK DETAIL MOVEMENT LEDGER (A4 LANDSCAPE)
    // -------------------------------------------------------------------------
    fun buildStockDetailLedgerDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        selectedItem: String = "All Items",
        selectedType: String = "All Movements",
        searchQuery: String = ""
    ): StockDetailLedgerReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter {
            !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds
        }
        val itemById = uiState.stockItems.filter { !it.isDeleted }.associateBy { it.id }
        val activeParties = uiState.parties.filter { !it.isDeleted }
        val voucherById = uiState.vouchers.associateBy { it.id }

        data class RawEntry(
            val itemKey: String,
            val voucherNo: String,
            val dateIso: String,
            val sortId: Long,
            val partyName: String,
            val itemName: String,
            val category: String,
            val hsnCode: String,
            val kindLabel: String,
            val typeLabel: String,
            val inwardQty: Double,
            val outwardQty: Double,
            val rate: Double,
            val value: Double
        )

        val rawEntries = mutableListOf<RawEntry>()
        val itemsTouched = mutableSetOf<Long>()
        val broughtForwardByItem = mutableMapOf<String, Double>()

        val allNonDeletedMovements = ItemDisplaySanitizer.filterActiveStockMovements(
            stockMovements = uiState.stockMovements,
            vouchers = uiState.vouchers
        )
        if (allNonDeletedMovements.isNotEmpty()) {
            // Seed brought-forward opening balance strictly before period start
            activeItems.forEach { item ->
                val hasExplicitOpeningMove = allNonDeletedMovements.any {
                    it.itemId == item.id && it.sourceDocumentType.equals("OPENING", ignoreCase = true)
                }
                if (!hasExplicitOpeningMove && item.openingStock != 0.0) {
                    broughtForwardByItem["id_${item.id}"] = item.openingStock
                }
            }
            allNonDeletedMovements.forEach { m ->
                val rawDate = m.isoDate.ifBlank { m.remarks }
                if (isBeforePeriodStart(rawDate, periodPreset, customStartIso, customEndIso)) {
                    val key = if (m.itemId > 0L) "id_${m.itemId}" else "nm_${m.itemName.trim().lowercase(Locale.US)}"
                    val q = abs(m.quantity).takeIf { it.isFinite() } ?: 0.0
                    val isIn = m.movementType.equals("IN", true) ||
                        m.sourceDocumentType.equals("OPENING", true) ||
                        m.sourceDocumentType.equals("PURCHASE_BILL", true) ||
                        m.sourceDocumentType.equals("CREDIT_NOTE", true)
                    broughtForwardByItem[key] = (broughtForwardByItem[key] ?: 0.0) + if (isIn) q else -q
                }
            }

            val movements = allNonDeletedMovements
                .filter { matchesItemStockDate(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso) }
                .sortedWith(compareBy<com.example.data.StockMovementEntity>({
                    DateAndSeriesUtils.toIsoDate(it.isoDate.ifBlank { it.remarks }).ifBlank { it.isoDate }
                }, { it.id }))

            movements.forEach { m ->
                val stockItem = itemById[m.itemId]
                if (stockItem != null) itemsTouched += stockItem.id
                val linkedVoucher = (if (m.sourceDocumentId > 0L) voucherById[m.sourceDocumentId] else null)
                    ?: ItemDisplaySanitizer.findMatchingVoucherForMovement(m, uiState.vouchers)
                val party = linkedVoucher?.let { matchPartyForVoucher(it, activeParties) }
                val isInward = m.movementType.equals("IN", true) ||
                    m.sourceDocumentType.equals("OPENING", true) ||
                    m.sourceDocumentType.equals("PURCHASE_BILL", true) ||
                    m.sourceDocumentType.equals("CREDIT_NOTE", true)
                val isAdjustment = m.sourceDocumentType.contains("ADJUST", true) || m.sourceDocumentType.equals("OPENING", true)
                val kindLabel = when {
                    isAdjustment -> "Adjustments"
                    isInward -> "Inward"
                    else -> "Outward"
                }
                val typeLabel = when (m.sourceDocumentType.uppercase(Locale.US)) {
                    "PURCHASE_BILL" -> "Purchase Bill"
                    "CREDIT_NOTE" -> "Credit Note"
                    "DEBIT_NOTE" -> "Debit Note"
                    "DELIVERY_CHALLAN" -> "Delivery Challan"
                    "SALE_INVOICE" -> "Tax Invoice (Sale)"
                    "OPENING" -> "Opening Stock"
                    else -> "Stock Adjustment"
                }
                val qty = abs(m.quantity).takeIf { it.isFinite() } ?: 0.0
                if (qty <= 0.0001) return@forEach
                val rate = m.unitRate.takeIf { it.isFinite() && it > 0.0 }
                    ?: stockItem?.purchasePrice?.takeIf { it.isFinite() && it > 0.0 }
                    ?: stockItem?.salePrice?.takeIf { it.isFinite() }
                    ?: 0.0
                val rawDate = m.isoDate.ifBlank { linkedVoucher?.isoDate ?: linkedVoucher?.dateLabel.orEmpty() }
                val dateIso = DateAndSeriesUtils.toIsoDate(rawDate).ifBlank { rawDate.ifBlank { startIso } }
                val matchedDocNo = linkedVoucher?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
                val rawDocNo = m.sourceDocNumber.ifBlank {
                    matchedDocNo ?: "ADJ-${m.id}"
                }
                val cleanDocNo = ItemDisplaySanitizer.formatMovementRefNumber(
                    rawRef = rawDocNo,
                    matchedVoucherNo = matchedDocNo,
                    sourceDocType = m.sourceDocumentType,
                    fallbackId = m.id,
                    remarks = m.remarks
                )
                val itemName = m.itemName.ifBlank { stockItem?.name ?: "Item #${m.itemId}" }
                val itemKey = if (m.itemId > 0L) "id_${m.itemId}" else "nm_${itemName.trim().lowercase(Locale.US)}"
                rawEntries += RawEntry(
                    itemKey = itemKey,
                    voucherNo = cleanDocNo,
                    dateIso = dateIso,
                    sortId = m.id,
                    partyName = party?.name ?: linkedVoucher?.partyName?.ifBlank { "INTERNAL / WAREHOUSE" } ?: "INTERNAL / WAREHOUSE",
                    itemName = itemName,
                    category = resolveCategory(stockItem, uiState),
                    hsnCode = stockItem?.hsnCode.orEmpty(),
                    kindLabel = kindLabel,
                    typeLabel = typeLabel,
                    inwardQty = if (isInward) qty else 0.0,
                    outwardQty = if (!isInward) qty else 0.0,
                    rate = rate,
                    value = roundReportMoney(rate * qty)
                )
            }
        } else {
            activeItems.forEach { item ->
                if (item.openingStock != 0.0) broughtForwardByItem["id_${item.id}"] = item.openingStock
            }
            val validAllVouchers = uiState.vouchers.filter { v ->
                isValidReportVoucher(v) &&
                    v.voucherType in setOf(VoucherType.PURCHASE, VoucherType.SALE, VoucherType.CREDIT_NOTE, VoucherType.DEBIT_NOTE, VoucherType.DELIVERY_CHALLAN)
            }.associateBy { it.id }

            uiState.voucherLineItems
                .filter { it.voucherId in validAllVouchers.keys }
                .forEach { line ->
                    val v = validAllVouchers[line.voucherId] ?: return@forEach
                    val rawDate = v.isoDate.ifBlank { v.dateLabel }
                    val isInward = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
                    val qty = abs(line.qty + line.freeQty).takeIf { it.isFinite() } ?: 0.0
                    if (qty <= 0.0001) return@forEach
                    val stockItem = itemById[line.itemId]
                    val itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" }
                    val itemKey = if (line.itemId > 0L) "id_${line.itemId}" else "nm_${itemName.trim().lowercase(Locale.US)}"
                    if (isBeforePeriodStart(rawDate, periodPreset, customStartIso, customEndIso)) {
                        broughtForwardByItem[itemKey] = (broughtForwardByItem[itemKey] ?: 0.0) + if (isInward) qty else -qty
                        return@forEach
                    }
                    if (!matchesItemStockDate(rawDate, periodPreset, customStartIso, customEndIso)) return@forEach
                    if (stockItem != null) itemsTouched += stockItem.id
                    val party = matchPartyForVoucher(v, activeParties)
                    val typeLabel = when (v.voucherType) {
                        VoucherType.PURCHASE -> "Purchase Bill"
                        VoucherType.SALE -> "Tax Invoice (Sale)"
                        VoucherType.CREDIT_NOTE -> "Credit Note"
                        VoucherType.DEBIT_NOTE -> "Debit Note"
                        VoucherType.DELIVERY_CHALLAN -> "Delivery Challan"
                        else -> "Voucher"
                    }
                    rawEntries += RawEntry(
                        itemKey = itemKey,
                        voucherNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "DOC-${v.id}" },
                        dateIso = DateAndSeriesUtils.toIsoDate(rawDate).ifBlank { rawDate },
                        sortId = line.id,
                        partyName = party?.name ?: v.partyName.ifBlank { "Ledger" },
                        itemName = itemName,
                        category = resolveCategory(stockItem, uiState),
                        hsnCode = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() },
                        kindLabel = if (isInward) "Inward" else "Outward",
                        typeLabel = typeLabel,
                        inwardQty = if (isInward) qty else 0.0,
                        outwardQty = if (!isInward) qty else 0.0,
                        rate = line.rate,
                        value = roundReportMoney(line.taxableAmount.takeIf { it > 0.0 } ?: (line.rate * line.qty))
                    )
                }
        }

        var adjSeq = 1
        activeItems.forEach { item ->
            val bfQty = broughtForwardByItem["id_${item.id}"] ?: item.stockQuantity
            if (item.id !in itemsTouched && bfQty > 0.0001) {
                val rate = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
                broughtForwardByItem["id_${item.id}"] = 0.0
                rawEntries += RawEntry(
                    itemKey = "id_${item.id}",
                    voucherNo = "OPEN-${String.format(Locale.US, "%04d", adjSeq++)}",
                    dateIso = startIso,
                    sortId = -1L,
                    partyName = "OPENING INVENTORY",
                    itemName = item.name,
                    category = resolveCategory(item, uiState),
                    hsnCode = item.hsnCode,
                    kindLabel = "Adjustments",
                    typeLabel = "Opening Stock",
                    inwardQty = bfQty,
                    outwardQty = 0.0,
                    rate = rate,
                    value = roundReportMoney(rate * bfQty)
                )
            }
        }

        val chronological = rawEntries.sortedWith(compareBy<RawEntry>({ it.dateIso }, { it.sortId }))
        val runningByItem = broughtForwardByItem.toMutableMap()
        val allBuilt = chronological.mapIndexed { idx, raw ->
            val opening = runningByItem[raw.itemKey] ?: 0.0
            val closing = opening + raw.inwardQty - raw.outwardQty
            runningByItem[raw.itemKey] = closing
            StockDetailLedgerPdfRow(
                index = idx + 1,
                dateIso = raw.dateIso,
                voucherNo = raw.voucherNo,
                typeLabel = raw.typeLabel,
                partyName = raw.partyName,
                itemName = raw.itemName,
                category = raw.category,
                inwardQty = raw.inwardQty,
                outwardQty = raw.outwardQty,
                balanceQty = closing,
                rate = raw.rate,
                value = raw.value
            ) to raw
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val filtered = allBuilt.filter { (row, raw) ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) ||
                row.category.equals(selectedCategory, true)
            val matchesItem = selectedItem == "All Items" || row.itemName.equals(selectedItem, true)
            val matchesType = selectedType == "All Movements" || raw.kindLabel.equals(selectedType, true)
            val matchesQuery = qLower.isEmpty() ||
                row.itemName.lowercase(Locale.US).contains(qLower) ||
                row.voucherNo.lowercase(Locale.US).contains(qLower) ||
                row.partyName.lowercase(Locale.US).contains(qLower) ||
                row.category.lowercase(Locale.US).contains(qLower) ||
                raw.hsnCode.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesItem && matchesType && matchesQuery
        }.mapIndexed { idx, (row, _) -> row.copy(index = idx + 1) }

        val totalIn = filtered.sumOf { it.inwardQty }
        val totalOut = filtered.sumOf { it.outwardQty }
        val inVal = filtered.filter { it.inwardQty > 0.0001 }.sumOf { it.value }
        val outVal = filtered.filter { it.outwardQty > 0.0001 }.sumOf { it.value }
        val netVal = roundReportMoney(inVal - outVal)

        val catScope = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "All" else selectedCategory

        return StockDetailLedgerReportDoc(
            company = company,
            itemScopeLabel = selectedItem.ifBlank { "All Items" },
            categoryScopeLabel = catScope,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            totalMovements = filtered.size,
            totalInwardQty = totalIn,
            totalOutwardQty = totalOut,
            netBalanceQty = totalIn - totalOut,
            netMovementValue = netVal,
            rows = filtered
        )
    }

    // -------------------------------------------------------------------------
    // 3. LOW STOCK SUMMARY (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildLowStockSummaryDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        bucketLabel: String = "All Low Stock",
        searchQuery: String = "",
        now: Date = Date()
    ): LowStockSummaryReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val qLower = searchQuery.trim().lowercase(Locale.US)
        val lowItems = uiState.stockItems
            .filter { !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }
            .mapNotNull { item ->
                val curQty = item.stockQuantity.takeIf { it.isFinite() } ?: 0.0
                val minReorder = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
                if (curQty > minReorder + 0.0001) return@mapNotNull null
                val cat = resolveCategory(item, uiState)
                val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                val purchaseRate = item.purchasePrice.takeIf { it.isFinite() && it > 0.0 } ?: item.salePrice.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || cat.equals(selectedCategory, true)
                val matchesBucket = when (bucketLabel) {
                    "Out / Negative" -> curQty <= 0.0001
                    "Below Buffer" -> curQty > 0.0001 && curQty <= minReorder + 0.0001
                    else -> true
                }
                val matchesSearch = qLower.isEmpty() ||
                    item.name.lowercase(Locale.US).contains(qLower) ||
                    cat.lowercase(Locale.US).contains(qLower) ||
                    item.hsnCode.lowercase(Locale.US).contains(qLower)
                if (!matchesCat || !matchesBucket || !matchesSearch) return@mapNotNull null
                val statusLabel = when {
                    curQty < -0.0001 -> "Neg. Stock"
                    curQty <= 0.0001 -> "Out of Stock"
                    else -> "Low Stock"
                }
                Triple(curQty, minReorder - curQty, LowStockPdfRow(
                    index = 0,
                    sku = resolveDisplayCodeOrHsn(item, uiState),
                    productName = item.name,
                    category = cat,
                    purchaseRate = purchaseRate,
                    saleRate = item.salePrice.takeIf { it.isFinite() } ?: 0.0,
                    currentQty = curQty,
                    unit = unit,
                    minReorder = minReorder,
                    stockValue = roundReportMoney(curQty.coerceAtLeast(0.0) * purchaseRate),
                    statusLabel = statusLabel
                ))
            }
            .sortedWith(compareBy<Triple<Double, Double, LowStockPdfRow>> { it.first }.thenByDescending { it.second }.thenBy { it.third.productName.lowercase(Locale.US) })
            .mapIndexed { idx, (_, _, row) -> row.copy(index = idx + 1) }

        val criticalCount = lowItems.count { it.currentQty <= 0.0001 }
        val atRiskVal = roundReportMoney(lowItems.sumOf { it.stockValue })
        val totalMin = lowItems.sumOf { it.minReorder }
        val catLabel = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "All" else selectedCategory

        return LowStockSummaryReportDoc(
            company = company,
            categoryScopeLabel = catLabel,
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            lowStockCount = lowItems.size,
            criticalReorderCount = criticalCount,
            atRiskValuation = atRiskVal,
            totalMinReorder = totalMin,
            reorderStatusLabel = if (lowItems.isEmpty()) "ALL STOCK HEALTHY" else "ATTENTION REQUIRED",
            isHealthy = lowItems.isEmpty(),
            rows = lowItems
        )
    }

    // -------------------------------------------------------------------------
    // 4. STOCK SUMMARY BY CATEGORY (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildStockSummaryByCategoryDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        sortByValue: Boolean = true,
        searchQuery: String = "",
        now: Date = Date()
    ): StockSummaryByCategoryReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter {
            !it.isDeleted && it.isActive && it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds
        }
        val inByItem = mutableMapOf<Long, Double>()
        val outByItem = mutableMapOf<Long, Double>()
        val afterInByItem = mutableMapOf<Long, Double>()
        val afterOutByItem = mutableMapOf<Long, Double>()
        val allNonDeletedMovements = ItemDisplaySanitizer.filterActiveStockMovements(
            stockMovements = uiState.stockMovements,
            vouchers = uiState.vouchers
        )
        val allNonOpeningMovements = allNonDeletedMovements.filter {
            !it.sourceDocumentType.equals("OPENING", true)
        }
        if (allNonOpeningMovements.isNotEmpty()) {
            allNonOpeningMovements.forEach { m ->
                val rawDate = m.isoDate.ifBlank { m.remarks }
                val q = abs(m.quantity).takeIf { it.isFinite() } ?: 0.0
                val isIn = m.movementType.equals("IN", true)
                when {
                    matchesItemStockDate(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) inByItem[m.itemId] = (inByItem[m.itemId] ?: 0.0) + q
                        else outByItem[m.itemId] = (outByItem[m.itemId] ?: 0.0) + q
                    }
                    !isOnOrBeforePeriodEnd(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) afterInByItem[m.itemId] = (afterInByItem[m.itemId] ?: 0.0) + q
                        else afterOutByItem[m.itemId] = (afterOutByItem[m.itemId] ?: 0.0) + q
                    }
                }
            }
        } else {
            val validVouchers = uiState.vouchers
                .filter { isValidReportVoucher(it) }
                .associateBy { it.id }
            uiState.voucherLineItems.forEach { line ->
                val v = validVouchers[line.voucherId] ?: return@forEach
                val rawDate = v.isoDate.ifBlank { v.dateLabel }
                val q = abs(line.qty + line.freeQty).takeIf { it.isFinite() } ?: 0.0
                val isIn = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
                val isOut = v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.DEBIT_NOTE
                if (!isIn && !isOut) return@forEach
                when {
                    matchesItemStockDate(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) inByItem[line.itemId] = (inByItem[line.itemId] ?: 0.0) + q
                        else outByItem[line.itemId] = (outByItem[line.itemId] ?: 0.0) + q
                    }
                    !isOnOrBeforePeriodEnd(rawDate, periodPreset, customStartIso, customEndIso) -> {
                        if (isIn) afterInByItem[line.itemId] = (afterInByItem[line.itemId] ?: 0.0) + q
                        else afterOutByItem[line.itemId] = (afterOutByItem[line.itemId] ?: 0.0) + q
                    }
                }
            }
            uiState.stockAdjustments.forEach { adj ->
                val delta = adj.deltaQty.toDouble()
                when {
                    matchesItemStockDate(adj.dateLabel, periodPreset, customStartIso, customEndIso) -> {
                        if (delta > 0.0) inByItem[adj.itemId] = (inByItem[adj.itemId] ?: 0.0) + delta
                        else if (delta < 0.0) outByItem[adj.itemId] = (outByItem[adj.itemId] ?: 0.0) + abs(delta)
                    }
                    !isOnOrBeforePeriodEnd(adj.dateLabel, periodPreset, customStartIso, customEndIso) -> {
                        if (delta > 0.0) afterInByItem[adj.itemId] = (afterInByItem[adj.itemId] ?: 0.0) + delta
                        else if (delta < 0.0) afterOutByItem[adj.itemId] = (afterOutByItem[adj.itemId] ?: 0.0) + abs(delta)
                    }
                }
            }
        }

        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val movementsUpToEnd = allNonDeletedMovements.filter {
            isOnOrBeforePeriodEnd(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso)
        }
        val fifoResult = if (movementsUpToEnd.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(activeItems, movementsUpToEnd, valuationMethod).items.associateBy { it.itemId }
        } else {
            emptyMap()
        }

        data class ItemStat(
            val name: String,
            val opening: Double,
            val inQty: Double,
            val outQty: Double,
            val current: Double,
            val valAmt: Double,
            val isLow: Boolean
        )
        val grouped = linkedMapOf<String, MutableList<ItemStat>>()
        activeItems.forEach { item ->
            val cat = resolveCategory(item, uiState)
            val minBuffer = (if (item.minStockAlert > 0.0) item.minStockAlert else (uiState.itemLowStockAlerts[item.id]?.toDouble() ?: 10.0)).coerceAtLeast(1.0)
            val sIn = inByItem[item.id] ?: 0.0
            val sOut = outByItem[item.id] ?: 0.0
            val cur = (item.stockQuantity - (afterInByItem[item.id] ?: 0.0) + (afterOutByItem[item.id] ?: 0.0))
                .takeIf { it.isFinite() } ?: 0.0
            val open = cur - sIn + sOut
            val unitCost = (if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice).takeIf { it.isFinite() } ?: 0.0
            val valAmt = roundReportMoney(
                fifoResult[item.id]?.closingValue ?: (if (cur > 0.0) cur * unitCost else 0.0)
            )
            grouped.getOrPut(cat) { mutableListOf() }.add(ItemStat(item.name, open, sIn, sOut, cur, valAmt, cur <= minBuffer + 0.0001))
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val unsorted = grouped.entries.filter { (catName, stats) ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || catName.equals(selectedCategory, true)
            val matchesSearch = qLower.isEmpty() ||
                catName.lowercase(Locale.US).contains(qLower) ||
                stats.any { it.name.lowercase(Locale.US).contains(qLower) }
            matchesCat && matchesSearch
        }.map { (catName, stats) ->
            StockCategoryPdfRow(
                index = 0,
                category = catName,
                itemCount = stats.size,
                openingQty = stats.sumOf { it.opening },
                stockInQty = stats.sumOf { it.inQty },
                stockOutQty = stats.sumOf { it.outQty },
                currentQty = stats.sumOf { it.current },
                valuation = roundReportMoney(stats.sumOf { it.valAmt }),
                lowStockCount = stats.count { it.isLow }
            )
        }
        val sorted = (if (sortByValue) {
            unsorted.sortedWith(compareByDescending<StockCategoryPdfRow> { it.valuation }.thenByDescending { it.currentQty })
        } else {
            unsorted.sortedWith(compareByDescending<StockCategoryPdfRow> { it.currentQty }.thenByDescending { it.valuation })
        }).mapIndexed { idx, r -> r.copy(index = idx + 1) }

        return StockSummaryByCategoryReportDoc(
            company = company,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            totalItems = sorted.sumOf { it.itemCount },
            totalOpeningQty = sorted.sumOf { it.openingQty },
            totalStockInQty = sorted.sumOf { it.stockInQty },
            totalStockOutQty = sorted.sumOf { it.stockOutQty },
            totalStockQty = sorted.sumOf { it.currentQty },
            totalValuation = roundReportMoney(sorted.sumOf { it.valuation }),
            totalLowStockItems = sorted.sumOf { it.lowStockCount },
            rows = sorted
        )
    }

    // -------------------------------------------------------------------------
    // 5. SALE / PURCHASE BY CATEGORY (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildSalePurchaseByCategoryDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        sortBySales: Boolean = true,
        searchQuery: String = "",
        now: Date = Date()
    ): SalePurchaseByCategoryReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        data class ItemAcc(
            val name: String,
            var sales: Double = 0.0,
            var salesRet: Double = 0.0,
            var purch: Double = 0.0,
            var purchRet: Double = 0.0
        )
        val byCat = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()
        val activeCatalog = uiState.stockItems.filter { !it.isDeleted && it.isActive && it.id !in uiState.inactiveItemIds }
        val stockById = activeCatalog.associateBy { it.id }
        val stockByName = activeCatalog.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

        activeCatalog.forEach { item ->
            val cat = resolveCategory(item, uiState)
            byCat.getOrPut(cat) { linkedMapOf() }.getOrPut("sku_${item.id}") { ItemAcc(item.name) }
        }

        fun voucherTaxable(v: VoucherEntity): Double {
            if (v.taxableValue > 0.0) return v.taxableValue
            val rate = v.gstPercent.coerceAtLeast(0)
            return if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
        }

        uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                v.voucherType in setOf(VoucherType.SALE, VoucherType.CREDIT_NOTE, VoucherType.PURCHASE, VoucherType.DEBIT_NOTE) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val lines = linesByVoucher[v.id].orEmpty()
            if (lines.isNotEmpty()) {
                lines.forEach { line ->
                    val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                        ?: stockByName[line.itemName.lowercase(Locale.US)]
                    val cat = resolveCategory(stockItem, uiState)
                    val key = stockItem?.let { "sku_${it.id}" } ?: "line_${line.itemName.lowercase(Locale.US)}"
                    val amt = (if (line.taxableAmount > 0.0) line.taxableAmount else (line.qty * line.rate - line.discountAmount).coerceAtLeast(0.0))
                        .takeIf { it.isFinite() } ?: 0.0
                    val acc = byCat.getOrPut(cat) { linkedMapOf() }.getOrPut(key) { ItemAcc(line.itemName) }
                    when (v.voucherType) {
                        VoucherType.SALE -> acc.sales += amt
                        VoucherType.CREDIT_NOTE -> acc.salesRet += amt
                        VoucherType.PURCHASE -> acc.purch += amt
                        VoucherType.DEBIT_NOTE -> acc.purchRet += amt
                        else -> Unit
                    }
                }
            } else {
                val amt = voucherTaxable(v).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val acc = byCat.getOrPut("General") { linkedMapOf() }.getOrPut("hdr_general") { ItemAcc("Voucher Supply (No Line Items)") }
                when (v.voucherType) {
                    VoucherType.SALE -> acc.sales += amt
                    VoucherType.CREDIT_NOTE -> acc.salesRet += amt
                    VoucherType.PURCHASE -> acc.purch += amt
                    VoucherType.DEBIT_NOTE -> acc.purchRet += amt
                    else -> Unit
                }
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val filtered = byCat.entries.filter { (catName, itemMap) ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || catName.equals(selectedCategory, true)
            val matchesSearch = qLower.isEmpty() ||
                catName.lowercase(Locale.US).contains(qLower) ||
                itemMap.values.any { it.name.lowercase(Locale.US).contains(qLower) }
            matchesCat && matchesSearch
        }.map { (catName, itemMap) ->
            val s = roundReportMoney(itemMap.values.sumOf { it.sales })
            val sr = roundReportMoney(itemMap.values.sumOf { it.salesRet })
            val p = roundReportMoney(itemMap.values.sumOf { it.purch })
            val pr = roundReportMoney(itemMap.values.sumOf { it.purchRet })
            SalePurchaseCategoryPdfRow(
                index = 0,
                category = catName,
                itemCount = itemMap.size,
                totalSales = s,
                salesReturn = sr,
                netSales = roundReportMoney(s - sr),
                totalPurchase = p,
                purchaseReturn = pr,
                netPurchase = roundReportMoney(p - pr)
            )
        }
        val sorted = (if (sortBySales) {
            filtered.sortedWith(compareByDescending<SalePurchaseCategoryPdfRow> { it.netSales }.thenByDescending { it.netPurchase })
        } else {
            filtered.sortedWith(compareByDescending<SalePurchaseCategoryPdfRow> { it.netPurchase }.thenByDescending { it.netSales })
        }).mapIndexed { idx, r -> r.copy(index = idx + 1) }

        return SalePurchaseByCategoryReportDoc(
            company = company,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            totalItems = sorted.sumOf { it.itemCount },
            totalSales = roundReportMoney(sorted.sumOf { it.totalSales }),
            totalSalesReturns = roundReportMoney(sorted.sumOf { it.salesReturn }),
            netSalesTurnover = roundReportMoney(sorted.sumOf { it.netSales }),
            totalPurchase = roundReportMoney(sorted.sumOf { it.totalPurchase }),
            totalPurchaseReturns = roundReportMoney(sorted.sumOf { it.purchaseReturn }),
            netPurchaseVolume = roundReportMoney(sorted.sumOf { it.netPurchase }),
            rows = sorted
        )
    }

    // -------------------------------------------------------------------------
    // 6. ITEM WISE PROFIT AND LOSS (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildItemWisePnlDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        scopeMode: String = "All Items",
        sortMode: String = "Highest Margin %",
        searchQuery: String = "",
        now: Date = Date()
    ): ItemWisePnlReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter { !it.isDeleted }
        val stockById = activeItems.associateBy { it.id }
        val stockByName = activeItems.associateBy { it.name.trim().lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val valuationLabel = when {
            valuationMethod.contains("WEIGHTED", true) || valuationMethod.contains("AVG", true) -> "Weighted Average"
            valuationMethod.contains("LIFO", true) -> "LIFO"
            else -> "FIFO"
        }
        val valuedUnitCostByItem = if (uiState.stockMovements.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(
                items = activeItems,
                movements = ItemDisplaySanitizer.filterActiveStockMovements(uiState.stockMovements, uiState.vouchers),
                method = valuationMethod
            ).items.associate { it.itemId to it.unitCost }
        } else {
            emptyMap()
        }

        data class Acc(
            val itemName: String,
            val category: String,
            val sku: String,
            val hsn: String,
            val unit: String,
            var soldQty: Double = 0.0,
            var grossSales: Double = 0.0,
            var discount: Double = 0.0,
            var netSales: Double = 0.0,
            var cogs: Double = 0.0
        )
        val acc = linkedMapOf<String, Acc>()

        uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
            val sign = if (isReturn) -1.0 else 1.0
            val lines = linesByVoucher[v.id].orEmpty()
            if (lines.isNotEmpty()) {
                lines.forEach { line ->
                    val stockItem = stockById[line.itemId] ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
                    val key = stockItem?.let { "sku_${it.id}" } ?: "name_${line.itemName.lowercase(Locale.US)}"
                    val itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" }
                    val cat = resolveCategory(stockItem, uiState)
                    val sku = stockItem?.let { resolveDisplayCodeOrHsn(it, uiState) } ?: line.hsnCode.ifBlank { "-" }
                    val hsn = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() }
                    val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                    val qty = abs(line.qty).takeIf { it.isFinite() } ?: 0.0
                    val disc = line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    val netTaxable = (if (line.taxableAmount > 0.0) line.taxableAmount else (qty * line.rate - disc).coerceAtLeast(0.0))
                        .takeIf { it.isFinite() } ?: 0.0
                    val gross = netTaxable + disc
                    val unitCost = stockItem?.let { valuedUnitCostByItem[it.id]?.takeIf { c -> c > 0.0 } ?: it.purchasePrice } ?: 0.0
                    val cogs = qty * unitCost.coerceAtLeast(0.0)
                    val entry = acc.getOrPut(key) { Acc(itemName, cat, sku, hsn, unit) }
                    entry.soldQty += sign * qty
                    entry.grossSales += sign * gross
                    entry.discount += sign * disc
                    entry.netSales += sign * netTaxable
                    entry.cogs += sign * cogs
                }
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val netTaxable = (if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount)
                    .takeIf { it.isFinite() } ?: 0.0
                val entry = acc.getOrPut("hdr_general") { Acc("Invoice Supply (No Line Items)", "General", "-", "", "NOS") }
                entry.soldQty += sign * 1.0
                entry.grossSales += sign * netTaxable
                entry.netSales += sign * netTaxable
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rawRows = acc.values.filter { r ->
            val gp = roundReportMoney(r.netSales - r.cogs)
            val mp = if (abs(r.netSales) > 0.004) (gp / r.netSales) * 100.0 else 0.0
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, true)
            val matchesMode = when (scopeMode) {
                "Profitable" -> gp > 0.004
                "Low / Loss" -> gp <= 0.004 || mp < 10.0
                else -> true
            }
            val matchesSearch = qLower.isEmpty() ||
                r.itemName.lowercase(Locale.US).contains(qLower) ||
                r.category.lowercase(Locale.US).contains(qLower) ||
                r.hsn.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesMode && matchesSearch
        }.map { r ->
            val netS = roundReportMoney(r.netSales)
            val cogs = roundReportMoney(r.cogs)
            val gp = roundReportMoney(netS - cogs)
            val mp = if (abs(netS) > 0.004) (gp / netS) * 100.0 else 0.0
            ItemWisePnlPdfRow(
                index = 0,
                itemName = r.itemName,
                sku = r.sku,
                soldQty = r.soldQty,
                unit = r.unit,
                grossSales = roundReportMoney(r.grossSales),
                discount = roundReportMoney(r.discount),
                netSales = netS,
                cogs = cogs,
                grossProfit = gp,
                marginPct = mp
            )
        }

        val sorted = when (sortMode) {
            "Highest Profit" -> rawRows.sortedByDescending { it.grossProfit }
            "Highest Sales" -> rawRows.sortedByDescending { it.netSales }
            else -> rawRows.sortedByDescending { it.marginPct }
        }.mapIndexed { idx, r -> r.copy(index = idx + 1) }

        val netTurnover = roundReportMoney(sorted.sumOf { it.netSales })
        val cogsTotal = roundReportMoney(sorted.sumOf { it.cogs })
        val gpTotal = roundReportMoney(netTurnover - cogsTotal)
        val marginTotal = if (abs(netTurnover) > 0.004) (gpTotal / netTurnover) * 100.0 else 0.0

        val catScope = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "All" else selectedCategory
        val scopeLabel = if (scopeMode == "All Items") "All" else scopeMode

        return ItemWisePnlReportDoc(
            company = company,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            categoryScopeLabel = catScope,
            itemScopeLabel = scopeLabel,
            totalItemsTraded = sorted.size,
            totalUnitsSold = sorted.sumOf { it.soldQty },
            totalGrossSales = roundReportMoney(sorted.sumOf { it.grossSales }),
            totalDiscountGiven = roundReportMoney(sorted.sumOf { it.discount }),
            netSalesTurnover = netTurnover,
            totalCogs = cogsTotal,
            grossProfit = gpTotal,
            grossMarginPct = marginTotal,
            rows = sorted,
            valuationMethodLabel = valuationLabel
        )
    }

    // -------------------------------------------------------------------------
    // 7. CATEGORY WISE PROFIT & LOSS (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildCategoryWisePnlDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        sortMode: String = "Highest Margin %",
        searchQuery: String = "",
        now: Date = Date()
    ): CategoryWisePnlReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter { !it.isDeleted }
        val stockById = activeItems.associateBy { it.id }
        val stockByName = activeItems.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val valuedUnitCostByItem = if (uiState.stockMovements.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(
                items = activeItems,
                movements = ItemDisplaySanitizer.filterActiveStockMovements(uiState.stockMovements, uiState.vouchers),
                method = valuationMethod
            ).items.associate { it.itemId to it.unitCost }
        } else {
            emptyMap()
        }

        data class ItemAcc(
            val itemName: String,
            var qtySold: Double = 0.0,
            var grossSales: Double = 0.0,
            var discount: Double = 0.0,
            var returns: Double = 0.0,
            var netSales: Double = 0.0,
            var cogs: Double = 0.0
        )
        val byCat = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()

        uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val isReturn = v.voucherType == VoucherType.CREDIT_NOTE
            val lines = linesByVoucher[v.id].orEmpty()
            if (lines.isNotEmpty()) {
                lines.forEach { line ->
                    val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                        ?: stockByName[line.itemName.lowercase(Locale.US)]
                    val itemKey = stockItem?.let { "sku_${it.id}" } ?: "line_${line.itemName.lowercase(Locale.US)}"
                    val cat = resolveCategory(stockItem, uiState)
                    val qty = abs(line.qty).takeIf { it.isFinite() } ?: 0.0
                    val grossLine = (qty * line.rate).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    val disc = line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    val netTaxable = (if (line.taxableAmount > 0.0) line.taxableAmount else (grossLine - disc).coerceAtLeast(0.0))
                        .takeIf { it.isFinite() } ?: 0.0
                    val unitCost = stockItem?.let { valuedUnitCostByItem[it.id]?.takeIf { c -> c > 0.0 } ?: it.purchasePrice } ?: 0.0
                    val lineCogs = qty * unitCost.coerceAtLeast(0.0)
                    val acc = byCat.getOrPut(cat) { linkedMapOf() }.getOrPut(itemKey) { ItemAcc(line.itemName) }
                    if (isReturn) {
                        acc.qtySold -= qty
                        acc.returns += netTaxable
                        acc.netSales -= netTaxable
                        acc.cogs -= lineCogs
                    } else {
                        acc.qtySold += qty
                        acc.grossSales += grossLine
                        acc.discount += disc
                        acc.netSales += netTaxable
                        acc.cogs += lineCogs
                    }
                }
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val netTaxable = (if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount)
                    .takeIf { it.isFinite() } ?: 0.0
                val acc = byCat.getOrPut("General") { linkedMapOf() }.getOrPut("hdr_general") { ItemAcc("Invoice Supply (No Line Items)") }
                if (isReturn) {
                    acc.qtySold -= 1.0
                    acc.returns += netTaxable
                    acc.netSales -= netTaxable
                } else {
                    acc.qtySold += 1.0
                    acc.grossSales += netTaxable
                    acc.netSales += netTaxable
                }
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rawRows = byCat.entries.filter { (catName, itemsMap) ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || catName.equals(selectedCategory, true)
            val matchesSearch = qLower.isEmpty() ||
                catName.lowercase(Locale.US).contains(qLower) ||
                itemsMap.values.any { it.itemName.lowercase(Locale.US).contains(qLower) }
            matchesCat && matchesSearch
        }.map { (catName, itemsMap) ->
            val netS = roundReportMoney(itemsMap.values.sumOf { it.netSales })
            val cogs = roundReportMoney(itemsMap.values.sumOf { it.cogs })
            val diff = roundReportMoney(netS - cogs)
            val margin = if (abs(netS) > 0.004) (diff / netS) * 100.0 else 0.0
            CategoryWisePnlPdfRow(
                index = 0,
                category = catName,
                itemCount = itemsMap.size,
                soldQty = itemsMap.values.sumOf { it.qtySold },
                grossSales = roundReportMoney(itemsMap.values.sumOf { it.grossSales }),
                discount = roundReportMoney(itemsMap.values.sumOf { it.discount }),
                returns = roundReportMoney(itemsMap.values.sumOf { it.returns }),
                netSales = netS,
                cogs = cogs,
                grossProfit = if (diff >= 0.0) diff else 0.0,
                grossLoss = if (diff < 0.0) abs(diff) else 0.0,
                marginPct = margin
            )
        }

        val sorted = when (sortMode) {
            "Highest Profit" -> rawRows.sortedByDescending { it.grossProfit - it.grossLoss }
            "Highest Sales" -> rawRows.sortedByDescending { it.netSales }
            else -> rawRows.sortedByDescending { it.marginPct }
        }.mapIndexed { idx, r -> r.copy(index = idx + 1) }

        val totalNetS = roundReportMoney(sorted.sumOf { it.netSales })
        val totalCogs = roundReportMoney(sorted.sumOf { it.cogs })
        val netBal = roundReportMoney(totalNetS - totalCogs)
        val avgMargin = if (abs(totalNetS) > 0.004) (netBal / totalNetS) * 100.0 else 0.0

        return CategoryWisePnlReportDoc(
            company = company,
            categoryScopeLabel = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "All Categories" else selectedCategory,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            totalCategories = sorted.size,
            totalSoldQty = sorted.sumOf { it.soldQty },
            totalGrossSales = roundReportMoney(sorted.sumOf { it.grossSales }),
            totalDiscount = roundReportMoney(sorted.sumOf { it.discount }),
            totalReturns = roundReportMoney(sorted.sumOf { it.returns }),
            totalNetSales = totalNetS,
            totalCogs = totalCogs,
            totalGrossProfit = roundReportMoney(sorted.sumOf { it.grossProfit }),
            totalGrossLoss = roundReportMoney(sorted.sumOf { it.grossLoss }),
            netProfitBalance = netBal,
            averageMarginPct = avgMargin,
            rows = sorted
        )
    }

    // -------------------------------------------------------------------------
    // 8. SALES / PURCHASE ITEM REPORT BY PARTY (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildItemReportByPartyDoc(
        uiState: BuildXUiState,
        isPurchase: Boolean,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        selectedPartyGroup: String = ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
        searchQuery: String = "",
        now: Date = Date()
    ): ItemReportByPartyReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter { !it.isDeleted }
        val activeParties = uiState.parties.filter { !it.isDeleted }
        val stockById = activeItems.associateBy { it.id }
        val stockByName = activeItems.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
        val targetType = if (isPurchase) VoucherType.PURCHASE else VoucherType.SALE
        val returnType = if (isPurchase) VoucherType.DEBIT_NOTE else VoucherType.CREDIT_NOTE

        data class RelAcc(
            val partyName: String,
            val gstinOrUrp: String,
            val partyGroup: String,
            val itemName: String,
            val category: String,
            val skuOrHsn: String,
            val docNumbers: MutableSet<String> = linkedSetOf(),
            var unit: String = "PCS",
            var qty: Double = 0.0,
            var gross: Double = 0.0,
            var discount: Double = 0.0,
            var retAmt: Double = 0.0,
            var netAmt: Double = 0.0
        )
        val aggMap = linkedMapOf<String, RelAcc>()

        uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                (v.voucherType == targetType || v.voucherType == returnType) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val isReturn = v.voucherType == returnType
            val party = matchPartyForVoucher(v, activeParties)
            val pName = party?.name ?: v.partyName.ifBlank { if (isPurchase) "Cash Supplier" else "Walk-in Customer" }
            val pGroup = party?.partyGroup?.takeIf { it.isNotBlank() } ?: "General"
            val rawGstin = party?.gstin?.trim().orEmpty()
            val gstLabel = if (rawGstin.length >= 15 && !rawGstin.equals("URP", true)) "GSTIN: $rawGstin" else "URP"
            val docNo = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber).ifBlank { "DOC-${v.id}" }

            val lines = linesByVoucher[v.id].orEmpty()
            if (lines.isNotEmpty()) {
                lines.forEach { line ->
                    val stockItem = (if (line.itemId > 0L) stockById[line.itemId] else null)
                        ?: stockByName[line.itemName.lowercase(Locale.US)]
                    val cat = resolveCategory(stockItem, uiState)
                    val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                    val skuHsn = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() }
                    val itemKey = stockItem?.let { "id_${it.id}" } ?: "nm_${line.itemName.trim().lowercase(Locale.US)}"
                    val relKey = "${pName.trim().lowercase(Locale.US)}||$itemKey"
                    val qty = abs(line.qty).takeIf { it.isFinite() } ?: 0.0
                    val grossVal = (qty * line.rate).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    val discVal = line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                    val netTaxable = (if (line.taxableAmount > 0.0) line.taxableAmount else (grossVal - discVal).coerceAtLeast(0.0))
                        .takeIf { it.isFinite() } ?: 0.0
                    val entry = aggMap.getOrPut(relKey) {
                        RelAcc(pName, gstLabel, pGroup, line.itemName.ifBlank { stockItem?.name ?: "Item" }, cat, skuHsn, unit = unit)
                    }
                    entry.docNumbers += docNo
                    if (isReturn) {
                        entry.qty -= qty
                        entry.retAmt += netTaxable
                        entry.netAmt -= netTaxable
                    } else {
                        entry.qty += qty
                        entry.gross += grossVal
                        entry.discount += discVal
                        entry.netAmt += netTaxable
                    }
                }
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val netTaxable = (if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount)
                    .takeIf { it.isFinite() } ?: 0.0
                val itemName = v.note.ifBlank { if (isPurchase) "Purchase Bill Supply" else "Sale Invoice Supply" }
                val relKey = "${pName.trim().lowercase(Locale.US)}||hdr_${itemName.lowercase(Locale.US)}"
                val entry = aggMap.getOrPut(relKey) {
                    RelAcc(pName, gstLabel, pGroup, itemName, "General", "-")
                }
                entry.docNumbers += docNo
                if (isReturn) {
                    entry.qty -= 1.0
                    entry.retAmt += netTaxable
                    entry.netAmt -= netTaxable
                } else {
                    entry.qty += 1.0
                    entry.gross += netTaxable
                    entry.netAmt += netTaxable
                }
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rows = aggMap.values.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, true)
            val matchesGroup = ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup) || r.partyGroup.equals(selectedPartyGroup, true)
            val matchesSearch = qLower.isEmpty() ||
                r.partyName.lowercase(Locale.US).contains(qLower) ||
                r.itemName.lowercase(Locale.US).contains(qLower) ||
                r.skuOrHsn.lowercase(Locale.US).contains(qLower) ||
                r.category.lowercase(Locale.US).contains(qLower) ||
                r.partyGroup.lowercase(Locale.US).contains(qLower) ||
                r.docNumbers.any { it.lowercase(Locale.US).contains(qLower) }
            matchesCat && matchesGroup && matchesSearch
        }
            .sortedWith(compareBy<RelAcc> { it.partyName.lowercase(Locale.US) }.thenBy { it.itemName.lowercase(Locale.US) })
            .mapIndexed { idx, r ->
                ItemByPartyPdfRow(
                    index = idx + 1,
                    partyName = r.partyName,
                    gstinOrUrp = r.gstinOrUrp,
                    partyGroup = r.partyGroup,
                    itemName = r.itemName,
                    qty = r.qty,
                    unit = r.unit,
                    grossAmount = roundReportMoney(r.gross),
                    discountAmount = roundReportMoney(r.discount),
                    returnAmount = roundReportMoney(r.retAmt),
                    netAmount = roundReportMoney(r.netAmt)
                )
            }

        val distinctParties = rows.map { it.partyName.trim().lowercase(Locale.US) }.distinct().size
        val distinctItems = rows.map { it.itemName.trim().lowercase(Locale.US) }.distinct().size
        val partyScope = if (ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup)) {
            "All Parties (Consolidated)"
        } else {
            selectedPartyGroup
        }
        val catScope = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "all" else selectedCategory

        return ItemReportByPartyReportDoc(
            company = company,
            isPurchase = isPurchase,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedOn = windowsLongTimestamp(now),
            partyGroupScopeLabel = partyScope,
            categoryScopeLabel = catScope,
            itemScopeLabel = "All Items (Catalog)",
            distinctPartiesCount = distinctParties,
            distinctItemsCount = distinctItems,
            totalUnits = rows.sumOf { it.qty },
            totalGross = roundReportMoney(rows.sumOf { it.grossAmount }),
            totalDiscount = roundReportMoney(rows.sumOf { it.discountAmount }),
            totalReturn = roundReportMoney(rows.sumOf { it.returnAmount }),
            totalNet = roundReportMoney(rows.sumOf { it.netAmount }),
            rows = rows
        )
    }

    // -------------------------------------------------------------------------
    // 9. ITEM WISE DISCOUNT (A4 PORTRAIT)
    // -------------------------------------------------------------------------
    fun buildItemWiseDiscountDoc(
        uiState: BuildXUiState,
        periodPreset: String,
        customStartIso: String = "",
        customEndIso: String = "",
        selectedCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
        scopeFilter: String = "All Items",
        sortMode: String = "Highest Discount",
        searchQuery: String = "",
        now: Date = Date()
    ): ItemWiseDiscountReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(
            periodPreset = periodPreset,
            customStartIso = customStartIso,
            customEndIso = customEndIso
        )
        val activeItems = uiState.stockItems.filter { !it.isDeleted && it.isActive && it.id !in uiState.inactiveItemIds }
        data class ItemAcc(
            val itemName: String,
            val sku: String,
            val category: String,
            val unit: String,
            var qtySold: Double = 0.0,
            var grossSales: Double = 0.0,
            var discountGiven: Double = 0.0,
            var netSales: Double = 0.0
        )
        val byItemId = linkedMapOf<Long, ItemAcc>()
        activeItems.forEach { item ->
            byItemId[item.id] = ItemAcc(
                itemName = item.name,
                sku = resolveStrictSkuOrDash(item, uiState),
                category = resolveCategory(item, uiState),
                unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            )
        }

        val stockByName = activeItems.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
        val unmappedKeyToId = mutableMapOf<String, Long>()
        var nextSyntheticId = -1L

        uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val sign = if (v.voucherType == VoucherType.CREDIT_NOTE) -1.0 else 1.0
            linesByVoucher[v.id].orEmpty().forEach { line ->
                val matched = (if (line.itemId > 0L) byItemId[line.itemId] else null)
                    ?: stockByName[line.itemName.lowercase(Locale.US)]?.let { byItemId[it.id] }
                    ?: run {
                        val norm = line.itemName.trim().lowercase(Locale.US).ifBlank { "unmapped" }
                        val synId = unmappedKeyToId.getOrPut(norm) { nextSyntheticId-- }
                        byItemId.getOrPut(synId) {
                            ItemAcc(
                                itemName = line.itemName.ifBlank { "Unmapped Item" },
                                sku = line.hsnCode.ifBlank { "-" },
                                category = "General",
                                unit = line.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                            )
                        }
                    }
                val qty = abs(line.qty).takeIf { it.isFinite() } ?: 0.0
                val grossAmt = (qty * line.rate).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val discAmt = line.discountAmount.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val netTaxable = (if (line.taxableAmount > 0.0) line.taxableAmount else (grossAmt - discAmt).coerceAtLeast(0.0))
                    .takeIf { it.isFinite() } ?: 0.0
                matched.qtySold += sign * qty
                matched.grossSales += sign * grossAmt
                matched.discountGiven += sign * discAmt
                matched.netSales += sign * netTaxable
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rawRows = byItemId.values.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, true)
            val matchesScope = when (scopeFilter) {
                "Discounted Only" -> r.discountGiven > 0.004
                "With Sales" -> r.qtySold > 0.0001 || abs(r.netSales) > 0.004
                else -> true
            }
            val matchesSearch = qLower.isEmpty() ||
                r.itemName.lowercase(Locale.US).contains(qLower) ||
                r.category.lowercase(Locale.US).contains(qLower) ||
                r.sku.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesScope && matchesSearch
        }.map { r ->
            val grossS = roundReportMoney(r.grossSales)
            val discS = roundReportMoney(r.discountGiven)
            val netS = roundReportMoney(r.netSales)
            val pct = if (abs(grossS) > 0.004) (discS / grossS) * 100.0 else 0.0
            ItemWiseDiscountPdfRow(
                index = 0,
                itemName = r.itemName,
                sku = r.sku,
                category = r.category,
                saleQty = r.qtySold,
                unit = r.unit,
                grossAmount = grossS,
                discountAmount = discS,
                netSalesValue = netS,
                avgDiscPct = pct
            )
        }

        val sorted = when (sortMode) {
            "Highest Net Sales" -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.netSalesValue }.thenByDescending { it.discountAmount })
            "Highest Disc %" -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.avgDiscPct }.thenByDescending { it.discountAmount })
            else -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.discountAmount }.thenByDescending { it.netSalesValue }.thenBy { it.itemName.lowercase(Locale.US) })
        }.mapIndexed { idx, r -> r.copy(index = idx + 1) }

        val totalGross = roundReportMoney(sorted.sumOf { it.grossAmount })
        val totalDisc = roundReportMoney(sorted.sumOf { it.discountAmount })
        val totalNet = roundReportMoney(sorted.sumOf { it.netSalesValue })
        val overallPct = if (abs(totalGross) > 0.004) (totalDisc / totalGross) * 100.0 else 0.0
        val catLabel = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "all" else selectedCategory

        return ItemWiseDiscountReportDoc(
            company = company,
            categoryScopeLabel = catLabel,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            totalSaleQty = sorted.sumOf { it.saleQty },
            totalGrossSales = totalGross,
            totalDiscountGiven = totalDisc,
            netRealizedValue = totalNet,
            overallDiscountPct = overallPct,
            rows = sorted
        )
    }
}
