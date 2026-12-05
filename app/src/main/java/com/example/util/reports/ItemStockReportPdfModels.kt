package com.example.util.reports

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsStockValuationEngine
import com.example.ui.screens.reports.formatItemStockHeaderPeriodPill
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.ui.screens.reports.matchesItemStockDate
import com.example.util.ItemDisplaySanitizer
import com.example.viewmodel.BuildXUiState
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// =============================================================================
// 1. STOCK SUMMARY — A4 PORTRAIT (595 x 842)
// =============================================================================

data class StockSummaryPdfRow(
    val index: Int,
    val itemName: String,
    val category: String,
    val skuOrCode: String,
    val unit: String,
    val openingQty: Int,
    val inQty: Int,
    val outQty: Int,
    val currentQty: Int,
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
    val totalOpeningQty: Int,
    val totalInQty: Int,
    val totalOutQty: Int,
    val totalCurrentQty: Int,
    val totalStockValue: Double,
    val rows: List<StockSummaryPdfRow>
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
    val inwardQty: Int,
    val outwardQty: Int,
    val balanceQty: Int,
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
    val totalInwardQty: Int,
    val totalOutwardQty: Int,
    val netBalanceQty: Int,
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
    val currentQty: Int,
    val unit: String,
    val minReorder: Int,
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
    val totalMinReorder: Int,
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
    val openingQty: Int,
    val stockInQty: Int,
    val stockOutQty: Int,
    val currentQty: Int,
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
    val totalOpeningQty: Int,
    val totalStockInQty: Int,
    val totalStockOutQty: Int,
    val totalStockQty: Int,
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
    val soldQty: Int,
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
    val totalUnitsSold: Int,
    val totalGrossSales: Double,
    val totalDiscountGiven: Double,
    val netSalesTurnover: Double,
    val totalCogs: Double,
    val grossProfit: Double,
    val grossMarginPct: Double,
    val rows: List<ItemWisePnlPdfRow>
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
    val soldQty: Int,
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
    val totalSoldQty: Int,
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
    val qty: Int,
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
    val totalUnits: Int,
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
    val saleQty: Int,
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
    val totalSaleQty: Int,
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
        val activeItems = uiState.stockItems.filter { it.isActive && it.id !in uiState.inactiveItemIds && !it.isService }
        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val fifoResult = if (uiState.stockMovements.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(
                items = activeItems,
                movements = uiState.stockMovements,
                method = valuationMethod
            ).items.associateBy { it.itemId }
        } else {
            emptyMap()
        }

        val inByItem = mutableMapOf<Long, Int>()
        val outByItem = mutableMapOf<Long, Int>()
        val nonOpeningMovements = uiState.stockMovements.filter {
            !it.isDeleted &&
                !it.sourceDocumentType.equals("OPENING", ignoreCase = true) &&
                matchesItemStockDate(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso)
        }
        if (nonOpeningMovements.isNotEmpty()) {
            nonOpeningMovements.forEach { m ->
                val q = abs(m.quantity).roundToInt()
                if (m.movementType.equals("IN", ignoreCase = true)) {
                    inByItem[m.itemId] = (inByItem[m.itemId] ?: 0) + q
                } else {
                    outByItem[m.itemId] = (outByItem[m.itemId] ?: 0) + q
                }
            }
        } else {
            val validVouchers = uiState.vouchers.filter { v ->
                !v.isDeleted &&
                    !v.status.equals("CANCELLED", true) &&
                    matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
            }.associateBy { it.id }
            uiState.voucherLineItems.forEach { line ->
                val v = validVouchers[line.voucherId] ?: return@forEach
                val q = abs(line.qty + line.freeQty).roundToInt()
                when (v.voucherType) {
                    VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> inByItem[line.itemId] = (inByItem[line.itemId] ?: 0) + q
                    VoucherType.SALE, VoucherType.DEBIT_NOTE -> outByItem[line.itemId] = (outByItem[line.itemId] ?: 0) + q
                    else -> Unit
                }
            }
            uiState.stockAdjustments
                .filter { matchesItemStockDate(it.dateLabel, periodPreset, customStartIso, customEndIso) }
                .forEach { adj ->
                    if (adj.deltaQty > 0) {
                        inByItem[adj.itemId] = (inByItem[adj.itemId] ?: 0) + adj.deltaQty
                    } else if (adj.deltaQty < 0) {
                        outByItem[adj.itemId] = (outByItem[adj.itemId] ?: 0) + abs(adj.deltaQty)
                    }
                }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val filteredItems = activeItems.filter { item ->
            val cat = resolveCategory(item, uiState)
            val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert.toInt() else (uiState.itemLowStockAlerts[item.id] ?: 10)).coerceAtLeast(1)
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || cat.equals(selectedCategory, true)
            val matchesTab = when (statusTab) {
                "Low Stock" -> item.quantity in 1..reorder
                "Out of Stock" -> item.quantity <= 0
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
            val reorder = (if (item.minStockAlert > 0.0) item.minStockAlert.toInt() else (uiState.itemLowStockAlerts[item.id] ?: 10)).coerceAtLeast(1)
            val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            val inQty = inByItem[item.id] ?: 0
            val outQty = outByItem[item.id] ?: 0
            val currentQty = item.quantity
            val openingQty = currentQty - inQty + outQty
            val purchaseRate = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
            val sellingRate = item.salePrice
            val stockVal = fifoResult[item.id]?.closingValue ?: (item.stockQuantity.coerceAtLeast(0.0) * purchaseRate)
            val (statusLabel, statusTone) = when {
                currentQty < 0 -> "Neg. Stock" to ReportKpiTone.ROSE
                currentQty == 0 -> "Out of Stock" to ReportKpiTone.ROSE
                currentQty <= reorder -> "Low Stock" to ReportKpiTone.AMBER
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
            totalStockValue = rows.sumOf { it.stockValue },
            rows = rows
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
        val activeItems = uiState.stockItems.filter { it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }
        val itemById = uiState.stockItems.associateBy { it.id }
        val voucherById = uiState.vouchers.associateBy { it.id }

        data class RawEntry(
            val voucherNo: String,
            val dateIso: String,
            val partyName: String,
            val itemName: String,
            val category: String,
            val hsnCode: String,
            val kindLabel: String,
            val typeLabel: String,
            val inwardQty: Int,
            val outwardQty: Int,
            val rate: Double,
            val value: Double
        )

        val rawEntries = mutableListOf<RawEntry>()
        val itemsTouched = mutableSetOf<Long>()

        val movements = uiState.stockMovements
            .filter { !it.isDeleted && matchesItemStockDate(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso) }
            .sortedBy { it.id }

        if (movements.isNotEmpty()) {
            movements.forEach { m ->
                val stockItem = itemById[m.itemId]
                if (stockItem != null) itemsTouched += stockItem.id
                val linkedVoucher = if (m.sourceDocumentId > 0L) voucherById[m.sourceDocumentId] else null
                val party = linkedVoucher?.let { matchPartyForVoucher(it, uiState.parties) }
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
                val qty = abs(m.quantity).roundToInt().coerceAtLeast(1)
                val rate = m.unitRate.takeIf { it > 0.0 }
                    ?: stockItem?.purchasePrice?.takeIf { it > 0.0 }
                    ?: stockItem?.salePrice
                    ?: 0.0
                val rawDate = m.isoDate.ifBlank { linkedVoucher?.isoDate ?: linkedVoucher?.dateLabel.orEmpty() }
                val dateIso = DateAndSeriesUtils.toIsoDate(rawDate).ifBlank { rawDate.ifBlank { startIso } }
                val rawDocNo = m.sourceDocNumber.ifBlank {
                    linkedVoucher?.officialDocNo ?: linkedVoucher?.voucherNumber ?: "ADJ-${m.id}"
                }
                val cleanDocNo = ItemDisplaySanitizer.formatMovementRefNumber(
                    rawRef = rawDocNo,
                    matchedVoucherNo = linkedVoucher?.officialDocNo ?: linkedVoucher?.voucherNumber,
                    sourceDocType = m.sourceDocumentType,
                    fallbackId = m.id
                )
                rawEntries += RawEntry(
                    voucherNo = cleanDocNo,
                    dateIso = dateIso,
                    partyName = party?.name ?: linkedVoucher?.partyName?.ifBlank { "INTERNAL / WAREHOUSE" } ?: "INTERNAL / WAREHOUSE",
                    itemName = m.itemName.ifBlank { stockItem?.name ?: "Item #${m.itemId}" },
                    category = resolveCategory(stockItem, uiState),
                    hsnCode = stockItem?.hsnCode.orEmpty(),
                    kindLabel = kindLabel,
                    typeLabel = typeLabel,
                    inwardQty = if (isInward) qty else 0,
                    outwardQty = if (!isInward) qty else 0,
                    rate = rate,
                    value = rate * abs(m.quantity)
                )
            }
        } else {
            val validVouchers = uiState.vouchers.filter { v ->
                !v.isDeleted &&
                    !v.status.equals("CANCELLED", true) &&
                    v.voucherType in setOf(VoucherType.PURCHASE, VoucherType.SALE, VoucherType.CREDIT_NOTE, VoucherType.DEBIT_NOTE, VoucherType.DELIVERY_CHALLAN) &&
                    matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
            }.associateBy { it.id }

            uiState.voucherLineItems
                .filter { it.voucherId in validVouchers.keys }
                .forEach { line ->
                    val v = validVouchers[line.voucherId] ?: return@forEach
                    val stockItem = itemById[line.itemId]
                    if (stockItem != null) itemsTouched += stockItem.id
                    val party = matchPartyForVoucher(v, uiState.parties)
                    val isInward = v.voucherType == VoucherType.PURCHASE || v.voucherType == VoucherType.CREDIT_NOTE
                    val qty = abs(line.qty + line.freeQty).roundToInt().coerceAtLeast(1)
                    val typeLabel = when (v.voucherType) {
                        VoucherType.PURCHASE -> "Purchase Bill"
                        VoucherType.SALE -> "Tax Invoice (Sale)"
                        VoucherType.CREDIT_NOTE -> "Credit Note"
                        VoucherType.DEBIT_NOTE -> "Debit Note"
                        VoucherType.DELIVERY_CHALLAN -> "Delivery Challan"
                        else -> "Voucher"
                    }
                    val rawDate = v.isoDate.ifBlank { v.dateLabel }
                    rawEntries += RawEntry(
                        voucherNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "DOC-${v.id}" },
                        dateIso = DateAndSeriesUtils.toIsoDate(rawDate).ifBlank { rawDate },
                        partyName = party?.name ?: v.partyName.ifBlank { "Ledger" },
                        itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" },
                        category = resolveCategory(stockItem, uiState),
                        hsnCode = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() },
                        kindLabel = if (isInward) "Inward" else "Outward",
                        typeLabel = typeLabel,
                        inwardQty = if (isInward) qty else 0,
                        outwardQty = if (!isInward) qty else 0,
                        rate = line.rate,
                        value = line.taxableAmount.takeIf { it > 0.0 } ?: (line.rate * line.qty)
                    )
                }
        }

        var adjSeq = 1
        activeItems.forEach { item ->
            if (item.id !in itemsTouched && item.stockQuantity > 0.0) {
                val rate = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
                val qty = item.stockQuantity.roundToInt().coerceAtLeast(1)
                rawEntries += RawEntry(
                    voucherNo = "OPEN-${String.format(Locale.US, "%04d", adjSeq++)}",
                    dateIso = startIso,
                    partyName = "OPENING INVENTORY",
                    itemName = item.name,
                    category = resolveCategory(item, uiState),
                    hsnCode = item.hsnCode,
                    kindLabel = "Adjustments",
                    typeLabel = "Stock Adjustment",
                    inwardQty = qty,
                    outwardQty = 0,
                    rate = rate,
                    value = rate * item.stockQuantity
                )
            }
        }

        val runningByItem = mutableMapOf<String, Int>()
        val allBuilt = rawEntries.mapIndexed { idx, raw ->
            val opening = runningByItem[raw.itemName] ?: 0
            val closing = opening + raw.inwardQty - raw.outwardQty
            runningByItem[raw.itemName] = closing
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
        val inVal = filtered.filter { it.inwardQty > 0 }.sumOf { it.value }
        val outVal = filtered.filter { it.outwardQty > 0 }.sumOf { it.value }
        val netVal = inVal - outVal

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
            .filterNot { it.id in uiState.inactiveItemIds }
            .mapNotNull { item ->
                val minReorder = (if (item.minStockAlert > 0.0) item.minStockAlert.toInt() else (uiState.itemLowStockAlerts[item.id] ?: 10)).coerceAtLeast(1)
                if (item.quantity > minReorder) return@mapNotNull null
                val cat = resolveCategory(item, uiState)
                val unit = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                val purchaseRate = item.purchasePrice.takeIf { it > 0.0 } ?: item.salePrice.coerceAtLeast(0.0)
                val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || cat.equals(selectedCategory, true)
                val matchesBucket = when (bucketLabel) {
                    "Out / Negative" -> item.quantity <= 0
                    "Below Buffer" -> item.quantity in 1..minReorder
                    else -> true
                }
                val matchesSearch = qLower.isEmpty() ||
                    item.name.lowercase(Locale.US).contains(qLower) ||
                    cat.lowercase(Locale.US).contains(qLower) ||
                    item.hsnCode.lowercase(Locale.US).contains(qLower)
                if (!matchesCat || !matchesBucket || !matchesSearch) return@mapNotNull null
                val statusLabel = when {
                    item.quantity < 0 -> "Neg. Stock"
                    else -> "Low Stock"
                }
                Triple(item.quantity, minReorder - item.quantity, LowStockPdfRow(
                    index = 0,
                    sku = resolveDisplayCodeOrHsn(item, uiState),
                    productName = item.name,
                    category = cat,
                    purchaseRate = purchaseRate,
                    saleRate = item.salePrice,
                    currentQty = item.quantity,
                    unit = unit,
                    minReorder = minReorder,
                    stockValue = item.quantity.coerceAtLeast(0) * purchaseRate,
                    statusLabel = statusLabel
                ))
            }
            .sortedWith(compareBy<Triple<Int, Int, LowStockPdfRow>> { it.first }.thenByDescending { it.second }.thenBy { it.third.productName.lowercase(Locale.US) })
            .mapIndexed { idx, (_, _, row) -> row.copy(index = idx + 1) }

        val criticalCount = lowItems.count { it.currentQty <= 0 }
        val atRiskVal = lowItems.sumOf { it.stockValue }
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
        val activeItems = uiState.stockItems.filter { it.trackInventory && !it.isService && it.id !in uiState.inactiveItemIds }
        val inByItem = mutableMapOf<Long, Int>()
        val outByItem = mutableMapOf<Long, Int>()
        val nonOpeningMovements = uiState.stockMovements.filter {
            !it.isDeleted &&
                !it.sourceDocumentType.equals("OPENING", true) &&
                matchesItemStockDate(it.isoDate.ifBlank { it.remarks }, periodPreset, customStartIso, customEndIso)
        }
        if (nonOpeningMovements.isNotEmpty()) {
            nonOpeningMovements.forEach { m ->
                val q = abs(m.quantity).roundToInt()
                if (m.movementType.equals("IN", true)) inByItem[m.itemId] = (inByItem[m.itemId] ?: 0) + q
                else outByItem[m.itemId] = (outByItem[m.itemId] ?: 0) + q
            }
        } else {
            val validVouchers = uiState.vouchers
                .filter { !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesItemStockDate(it.isoDate.ifBlank { it.dateLabel }, periodPreset, customStartIso, customEndIso) }
                .associateBy { it.id }
            uiState.voucherLineItems.forEach { line ->
                val v = validVouchers[line.voucherId] ?: return@forEach
                val q = abs(line.qty + line.freeQty).roundToInt()
                when (v.voucherType) {
                    VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> inByItem[line.itemId] = (inByItem[line.itemId] ?: 0) + q
                    VoucherType.SALE, VoucherType.DEBIT_NOTE -> outByItem[line.itemId] = (outByItem[line.itemId] ?: 0) + q
                    else -> Unit
                }
            }
            uiState.stockAdjustments
                .filter { matchesItemStockDate(it.dateLabel, periodPreset, customStartIso, customEndIso) }
                .forEach { adj ->
                    if (adj.deltaQty > 0) inByItem[adj.itemId] = (inByItem[adj.itemId] ?: 0) + adj.deltaQty
                    else if (adj.deltaQty < 0) outByItem[adj.itemId] = (outByItem[adj.itemId] ?: 0) + abs(adj.deltaQty)
                }
        }

        val valuationMethod = runCatching {
            JSONObject(uiState.activeFirmSettings.extraSettingsJson.ifBlank { "{}" })
                .optString("stockValuationMethod", "FIFO")
        }.getOrDefault("FIFO")
        val fifoResult = if (uiState.stockMovements.isNotEmpty()) {
            WindowsStockValuationEngine.evaluateClosingStock(activeItems, uiState.stockMovements, valuationMethod).items.associateBy { it.itemId }
        } else {
            emptyMap()
        }

        data class ItemStat(
            val name: String,
            val opening: Int,
            val inQty: Int,
            val outQty: Int,
            val current: Int,
            val valAmt: Double,
            val isLow: Boolean
        )
        val grouped = linkedMapOf<String, MutableList<ItemStat>>()
        activeItems.forEach { item ->
            val cat = resolveCategory(item, uiState)
            val minBuffer = item.minStockAlert.roundToInt().takeIf { it > 0 } ?: (uiState.itemLowStockAlerts[item.id] ?: 10).coerceAtLeast(1)
            val sIn = inByItem[item.id] ?: 0
            val sOut = outByItem[item.id] ?: 0
            val cur = item.stockQuantity.roundToInt()
            val open = cur - sIn + sOut
            val unitCost = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
            val valAmt = fifoResult[item.id]?.closingValue ?: (if (item.stockQuantity > 0.0) item.stockQuantity * unitCost else 0.0)
            grouped.getOrPut(cat) { mutableListOf() }.add(ItemStat(item.name, open, sIn, sOut, cur, valAmt, cur <= minBuffer))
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
                valuation = stats.sumOf { it.valAmt },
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
            totalValuation = sorted.sumOf { it.valuation },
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
        val stockById = uiState.stockItems.associateBy { it.id }
        val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

        uiState.stockItems.forEach { item ->
            val cat = resolveCategory(item, uiState)
            byCat.getOrPut(cat) { linkedMapOf() }.getOrPut("sku_${item.id}") { ItemAcc(item.name) }
        }

        fun voucherTaxable(v: VoucherEntity): Double {
            if (v.taxableValue > 0.0) return v.taxableValue
            val rate = v.gstPercent.coerceAtLeast(0)
            return if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
        }

        uiState.vouchers.filter { v ->
            !v.isDeleted &&
                !v.status.equals("CANCELLED", true) &&
                !v.status.equals("VOID", true) &&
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
                    val amt = if (line.taxableAmount > 0.0) line.taxableAmount else (line.qty * line.rate - line.discountAmount).coerceAtLeast(0.0)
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
                val amt = voucherTaxable(v).coerceAtLeast(0.0)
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
            val s = itemMap.values.sumOf { it.sales }
            val sr = itemMap.values.sumOf { it.salesRet }
            val p = itemMap.values.sumOf { it.purch }
            val pr = itemMap.values.sumOf { it.purchRet }
            SalePurchaseCategoryPdfRow(
                index = 0,
                category = catName,
                itemCount = itemMap.size,
                totalSales = s,
                salesReturn = sr,
                netSales = (s - sr).coerceAtLeast(0.0),
                totalPurchase = p,
                purchaseReturn = pr,
                netPurchase = (p - pr).coerceAtLeast(0.0)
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
            totalSales = sorted.sumOf { it.totalSales },
            totalSalesReturns = sorted.sumOf { it.salesReturn },
            netSalesTurnover = sorted.sumOf { it.netSales },
            totalPurchase = sorted.sumOf { it.totalPurchase },
            totalPurchaseReturns = sorted.sumOf { it.purchaseReturn },
            netPurchaseVolume = sorted.sumOf { it.netPurchase },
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
        val stockById = uiState.stockItems.associateBy { it.id }
        val stockByName = uiState.stockItems.associateBy { it.name.trim().lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

        data class Acc(
            val itemName: String,
            val category: String,
            val sku: String,
            val hsn: String,
            val unit: String,
            var soldQty: Int = 0,
            var grossSales: Double = 0.0,
            var discount: Double = 0.0,
            var netSales: Double = 0.0,
            var cogs: Double = 0.0
        )
        val acc = linkedMapOf<String, Acc>()

        uiState.vouchers.filter { v ->
            v.voucherType == VoucherType.SALE &&
                !v.isDeleted &&
                !v.status.equals("CANCELLED", true) &&
                !v.status.equals("VOID", true) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            linesByVoucher[v.id].orEmpty().forEach { line ->
                val stockItem = stockById[line.itemId] ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
                val key = stockItem?.let { "sku_${it.id}" } ?: "name_${line.itemName.lowercase(Locale.US)}"
                val itemName = line.itemName.ifBlank { stockItem?.name ?: "Item" }
                val cat = resolveCategory(stockItem, uiState)
                val sku = stockItem?.let { resolveDisplayCodeOrHsn(it, uiState) } ?: line.hsnCode.ifBlank { "-" }
                val hsn = line.hsnCode.ifBlank { stockItem?.hsnCode.orEmpty() }
                val unit = line.unit.ifBlank { stockItem?.unit ?: "PCS" }.uppercase(Locale.US)
                val qty = line.qty.roundToInt().coerceAtLeast(1)
                val netTaxable = line.taxableAmount
                val disc = line.discountAmount
                val gross = netTaxable + disc
                val cogs = line.qty * (stockItem?.purchasePrice ?: 0.0)
                val entry = acc.getOrPut(key) { Acc(itemName, cat, sku, hsn, unit) }
                entry.soldQty += qty
                entry.grossSales += gross
                entry.discount += disc
                entry.netSales += netTaxable
                entry.cogs += cogs
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rawRows = acc.values.filter { r ->
            val gp = r.netSales - r.cogs
            val mp = if (r.netSales > 0.0) (gp / r.netSales) * 100.0 else 0.0
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, true)
            val matchesMode = when (scopeMode) {
                "Profitable" -> gp > 0.0
                "Low / Loss" -> gp <= 0.0 || mp < 10.0
                else -> true
            }
            val matchesSearch = qLower.isEmpty() ||
                r.itemName.lowercase(Locale.US).contains(qLower) ||
                r.category.lowercase(Locale.US).contains(qLower) ||
                r.hsn.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesMode && matchesSearch
        }.map { r ->
            val gp = r.netSales - r.cogs
            val mp = if (r.netSales > 0.0) (gp / r.netSales) * 100.0 else 0.0
            ItemWisePnlPdfRow(
                index = 0,
                itemName = r.itemName,
                sku = r.sku,
                soldQty = r.soldQty,
                unit = r.unit,
                grossSales = r.grossSales,
                discount = r.discount,
                netSales = r.netSales,
                cogs = r.cogs,
                grossProfit = gp,
                marginPct = mp
            )
        }

        val sorted = when (sortMode) {
            "Highest Profit" -> rawRows.sortedByDescending { it.grossProfit }
            "Highest Sales" -> rawRows.sortedByDescending { it.netSales }
            else -> rawRows.sortedByDescending { it.marginPct }
        }.mapIndexed { idx, r -> r.copy(index = idx + 1) }

        val netTurnover = sorted.sumOf { it.netSales }
        val cogsTotal = sorted.sumOf { it.cogs }
        val gpTotal = netTurnover - cogsTotal
        val marginTotal = if (netTurnover > 0.0) (gpTotal / netTurnover) * 100.0 else 0.0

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
            totalGrossSales = sorted.sumOf { it.grossSales },
            totalDiscountGiven = sorted.sumOf { it.discount },
            netSalesTurnover = netTurnover,
            totalCogs = cogsTotal,
            grossProfit = gpTotal,
            grossMarginPct = marginTotal,
            rows = sorted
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
        val stockById = uiState.stockItems.associateBy { it.id }
        val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.US) }
        val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

        data class ItemAcc(
            val itemName: String,
            var qtySold: Int = 0,
            var grossSales: Double = 0.0,
            var discount: Double = 0.0,
            var returns: Double = 0.0,
            var netSales: Double = 0.0,
            var cogs: Double = 0.0
        )
        val byCat = linkedMapOf<String, LinkedHashMap<String, ItemAcc>>()

        uiState.vouchers.filter { v ->
            !v.isDeleted &&
                !v.status.equals("CANCELLED", true) &&
                !v.status.equals("VOID", true) &&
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
                    val grossLine = (line.qty * line.rate).coerceAtLeast(0.0)
                    val disc = line.discountAmount.coerceAtLeast(0.0)
                    val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossLine - disc).coerceAtLeast(0.0)
                    val lineCogs = line.qty * (stockItem?.purchasePrice ?: 0.0).coerceAtLeast(0.0)
                    val acc = byCat.getOrPut(cat) { linkedMapOf() }.getOrPut(itemKey) { ItemAcc(line.itemName) }
                    if (isReturn) {
                        acc.qtySold = (acc.qtySold - line.qty.roundToInt()).coerceAtLeast(0)
                        acc.returns += netTaxable
                        acc.netSales = (acc.netSales - netTaxable).coerceAtLeast(0.0)
                        acc.cogs = (acc.cogs - lineCogs).coerceAtLeast(0.0)
                    } else {
                        acc.qtySold += line.qty.roundToInt()
                        acc.grossSales += grossLine
                        acc.discount += disc
                        acc.netSales += netTaxable
                        acc.cogs += lineCogs
                    }
                }
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val netTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
                val acc = byCat.getOrPut("General") { linkedMapOf() }.getOrPut("hdr_general") { ItemAcc("Invoice Supply (No Line Items)") }
                if (isReturn) {
                    acc.returns += netTaxable
                    acc.netSales = (acc.netSales - netTaxable).coerceAtLeast(0.0)
                } else {
                    acc.qtySold += 1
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
            val netS = itemsMap.values.sumOf { it.netSales }
            val cogs = itemsMap.values.sumOf { it.cogs }
            val diff = netS - cogs
            val margin = if (netS > 0.0) (diff / netS) * 100.0 else 0.0
            CategoryWisePnlPdfRow(
                index = 0,
                category = catName,
                itemCount = itemsMap.size,
                soldQty = itemsMap.values.sumOf { it.qtySold },
                grossSales = itemsMap.values.sumOf { it.grossSales },
                discount = itemsMap.values.sumOf { it.discount },
                returns = itemsMap.values.sumOf { it.returns },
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

        val totalNetS = sorted.sumOf { it.netSales }
        val totalCogs = sorted.sumOf { it.cogs }
        val netBal = totalNetS - totalCogs
        val avgMargin = if (totalNetS > 0.0) (netBal / totalNetS) * 100.0 else 0.0

        return CategoryWisePnlReportDoc(
            company = company,
            categoryScopeLabel = if (ItemDisplaySanitizer.isAllItemCategories(selectedCategory)) "All Categories" else selectedCategory,
            periodPreset = formatItemStockHeaderPeriodPill(periodPreset, startIso, endIso),
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedDateShort = windowsShortDate(now),
            totalCategories = sorted.size,
            totalSoldQty = sorted.sumOf { it.soldQty },
            totalGrossSales = sorted.sumOf { it.grossSales },
            totalDiscount = sorted.sumOf { it.discount },
            totalReturns = sorted.sumOf { it.returns },
            totalNetSales = totalNetS,
            totalCogs = totalCogs,
            totalGrossProfit = sorted.sumOf { it.grossProfit },
            totalGrossLoss = sorted.sumOf { it.grossLoss },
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
        val stockById = uiState.stockItems.associateBy { it.id }
        val stockByName = uiState.stockItems.associateBy { it.name.lowercase(Locale.US) }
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
            var qty: Int = 0,
            var gross: Double = 0.0,
            var discount: Double = 0.0,
            var retAmt: Double = 0.0,
            var netAmt: Double = 0.0
        )
        val aggMap = linkedMapOf<String, RelAcc>()

        uiState.vouchers.filter { v ->
            !v.isDeleted &&
                !v.status.equals("CANCELLED", true) &&
                !v.status.equals("VOID", true) &&
                (v.voucherType == targetType || v.voucherType == returnType) &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            val isReturn = v.voucherType == returnType
            val party = matchPartyForVoucher(v, uiState.parties)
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
                    val grossVal = (line.qty * line.rate).coerceAtLeast(0.0)
                    val discVal = line.discountAmount.coerceAtLeast(0.0)
                    val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossVal - discVal).coerceAtLeast(0.0)
                    val entry = aggMap.getOrPut(relKey) {
                        RelAcc(pName, gstLabel, pGroup, line.itemName.ifBlank { stockItem?.name ?: "Item" }, cat, skuHsn, unit = unit)
                    }
                    entry.docNumbers += docNo
                    if (isReturn) {
                        entry.qty -= line.qty.roundToInt()
                        entry.retAmt += netTaxable
                        entry.netAmt -= netTaxable
                    } else {
                        entry.qty += line.qty.roundToInt()
                        entry.gross += grossVal
                        entry.discount += discVal
                        entry.netAmt += netTaxable
                    }
                }
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val netTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
                val itemName = v.note.ifBlank { if (isPurchase) "Purchase Bill Supply" else "Sale Invoice Supply" }
                val relKey = "${pName.trim().lowercase(Locale.US)}||hdr_${itemName.lowercase(Locale.US)}"
                val entry = aggMap.getOrPut(relKey) {
                    RelAcc(pName, gstLabel, pGroup, itemName, "General", "-")
                }
                entry.docNumbers += docNo
                if (isReturn) {
                    entry.qty -= 1
                    entry.retAmt += netTaxable
                    entry.netAmt -= netTaxable
                } else {
                    entry.qty += 1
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
                    grossAmount = r.gross,
                    discountAmount = r.discount,
                    returnAmount = r.retAmt,
                    netAmount = r.netAmt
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
            totalGross = rows.sumOf { it.grossAmount },
            totalDiscount = rows.sumOf { it.discountAmount },
            totalReturn = rows.sumOf { it.returnAmount },
            totalNet = rows.sumOf { it.netAmount },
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
        val activeItems = uiState.stockItems.filterNot { it.id in uiState.inactiveItemIds }
        data class ItemAcc(
            val itemName: String,
            val sku: String,
            val category: String,
            val unit: String,
            var qtySold: Int = 0,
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
        uiState.vouchers.filter { v ->
            !v.isDeleted &&
                !v.status.equals("CANCELLED", true) &&
                !v.status.equals("VOID", true) &&
                v.voucherType == VoucherType.SALE &&
                matchesItemStockDate(v.isoDate.ifBlank { v.dateLabel }, periodPreset, customStartIso, customEndIso)
        }.forEach { v ->
            linesByVoucher[v.id].orEmpty().forEach { line ->
                val matched = (if (line.itemId > 0L) byItemId[line.itemId] else null)
                    ?: stockByName[line.itemName.lowercase(Locale.US)]?.let { byItemId[it.id] }
                    ?: return@forEach
                val grossAmt = (line.qty * line.rate).coerceAtLeast(0.0)
                val discAmt = line.discountAmount.coerceAtLeast(0.0)
                val netTaxable = if (line.taxableAmount > 0.0) line.taxableAmount else (grossAmt - discAmt).coerceAtLeast(0.0)
                matched.qtySold += line.qty.roundToInt()
                matched.grossSales += grossAmt
                matched.discountGiven += discAmt
                matched.netSales += netTaxable
            }
        }

        val qLower = searchQuery.trim().lowercase(Locale.US)
        val rawRows = byItemId.values.filter { r ->
            val matchesCat = ItemDisplaySanitizer.isAllItemCategories(selectedCategory) || r.category.equals(selectedCategory, true)
            val matchesScope = when (scopeFilter) {
                "Discounted Only" -> r.discountGiven > 0.0
                "With Sales" -> r.qtySold > 0
                else -> true
            }
            val matchesSearch = qLower.isEmpty() ||
                r.itemName.lowercase(Locale.US).contains(qLower) ||
                r.category.lowercase(Locale.US).contains(qLower) ||
                r.sku.lowercase(Locale.US).contains(qLower)
            matchesCat && matchesScope && matchesSearch
        }.map { r ->
            val pct = if (r.grossSales > 0.0) (r.discountGiven / r.grossSales) * 100.0 else 0.0
            ItemWiseDiscountPdfRow(
                index = 0,
                itemName = r.itemName,
                sku = r.sku,
                category = r.category,
                saleQty = r.qtySold,
                unit = r.unit,
                grossAmount = r.grossSales,
                discountAmount = r.discountGiven,
                netSalesValue = r.netSales,
                avgDiscPct = pct
            )
        }

        val sorted = when (sortMode) {
            "Highest Net Sales" -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.netSalesValue }.thenByDescending { it.discountAmount })
            "Highest Disc %" -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.avgDiscPct }.thenByDescending { it.discountAmount })
            else -> rawRows.sortedWith(compareByDescending<ItemWiseDiscountPdfRow> { it.discountAmount }.thenByDescending { it.netSalesValue }.thenBy { it.itemName.lowercase(Locale.US) })
        }.mapIndexed { idx, r -> r.copy(index = idx + 1) }

        val totalGross = sorted.sumOf { it.grossAmount }
        val totalDisc = sorted.sumOf { it.discountAmount }
        val totalNet = sorted.sumOf { it.netSalesValue }
        val overallPct = if (totalGross > 0.0) (totalDisc / totalGross) * 100.0 else 0.0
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
