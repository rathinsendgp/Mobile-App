package com.example.domain

import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import kotlin.math.abs
import kotlin.math.min

/**
 * Exact 1:1 Kotlin port of Windows EXE `stockValuationEngine.ts`:
 * - Strictly FIFO closing stock valuation (no Weighted Average or 0.7 * salePrice fallback).
 * - Missing purchase cost defaults to ₹0.00 (never retail price * 0.7).
 * - 3-tier Purchase Return / Debit Note netting (batch -> sourceDoc -> oldest).
 * - Sale Return / Credit Note re-entry at effectiveItemCost.
 * - Walks remaining layers newest-to-oldest for closing stock value, and oldest-to-newest for FIFO COGS.
 */
object WindowsStockValuationEngine {

    data class ItemValuation(
        val itemId: Long,
        val itemName: String,
        val closingQty: Double,
        val unitCost: Double,
        val closingValue: Double,
        val method: String
    )

    data class ValuationSummary(
        val method: String,
        val totalClosingValue: Double,
        val items: List<ItemValuation>
    )

    private data class Layer(
        var qty: Double,
        val rate: Double,
        val batchNo: String,
        val sourceDocNo: String
    )

    private fun isInward(m: StockMovementEntity): Boolean =
        !com.example.util.ItemDisplaySanitizer.isCancellationMovement(m) && (
            m.movementType.equals("IN", ignoreCase = true) ||
                m.movementType.contains("IN", ignoreCase = true) ||
                m.movementType.equals("OPENING", ignoreCase = true) ||
                (m.sourceDocumentType.contains("PURCHASE", ignoreCase = true) && !m.sourceDocumentType.contains("RETURN", ignoreCase = true)) ||
                m.sourceDocumentType.contains("SALE_RETURN", ignoreCase = true) ||
                m.sourceDocumentType.contains("SALES_RETURN", ignoreCase = true) ||
                m.sourceDocumentType.contains("CREDIT_NOTE", ignoreCase = true)
            )

    private fun isSaleReturn(m: StockMovementEntity): Boolean =
        m.sourceDocumentType.contains("CREDIT", ignoreCase = true) ||
            m.sourceDocumentType.contains("SALE_RETURN", ignoreCase = true) ||
            m.sourceDocumentType.contains("SALES_RETURN", ignoreCase = true)

    private fun isPurchaseReturn(m: StockMovementEntity): Boolean =
        m.sourceDocumentType.contains("DEBIT", ignoreCase = true) ||
            m.sourceDocumentType.contains("PURCHASE_RETURN", ignoreCase = true)

    private fun computeEffectiveFallbackCost(
        item: StockItemEntity,
        itemMovs: List<StockMovementEntity>
    ): Double {
        var totalPurchaseQty = 0.0
        var totalPurchaseVal = 0.0
        for (m in itemMovs) {
            if (!isSaleReturn(m) && isInward(m) && m.unitRate > 0.0 && m.unitRate.isFinite()) {
                val q = abs(m.quantity)
                if (q > 0.0) {
                    totalPurchaseQty += q
                    totalPurchaseVal += q * m.unitRate
                }
            }
        }
        if (totalPurchaseQty > 0.0001 && totalPurchaseVal > 0.0) {
            return totalPurchaseVal / totalPurchaseQty
        }
        return if (item.purchasePrice > 0.0 && item.purchasePrice.isFinite()) item.purchasePrice else 0.0
    }

    private fun buildSortedMovements(movements: List<StockMovementEntity>): Map<Long, List<StockMovementEntity>> =
        com.example.util.ItemDisplaySanitizer.filterActiveStockMovements(movements)
            .groupBy { it.itemId }
            .mapValues { (_, list) ->
                list.sortedWith(
                    compareBy<StockMovementEntity> { it.isoDate.ifBlank { "9999-99-99" } }
                        .thenBy { it.createdAt }
                        .thenBy { it.id }
                )
            }

    /**
     * Build chronological FIFO inward layers after applying outward deductions and 3-tier purchase returns.
     */
    private fun buildRemainingFifoLayers(
        item: StockItemEntity,
        itemMovs: List<StockMovementEntity>,
        effectiveFallbackCost: Double,
        voucherIdToExclude: Long? = null
    ): MutableList<Layer> {
        val layers = mutableListOf<Layer>()
        if (item.openingStock > 0.0 && effectiveFallbackCost > 0.0) {
            // Only seed opening stock if not already explicitly logged as OPENING movement
            val hasOpeningMov = itemMovs.any {
                it.movementType.equals("OPENING", ignoreCase = true) ||
                    it.sourceDocumentType.equals("OPENING", ignoreCase = true)
            }
            if (!hasOpeningMov) {
                layers.add(Layer(item.openingStock, effectiveFallbackCost, "", "OPENING"))
            }
        }

        for (m in itemMovs) {
            if (voucherIdToExclude != null && m.sourceDocumentId == voucherIdToExclude) continue
            val q = abs(m.quantity)
            if (q <= 0.0001) continue
            val inward = m.movementType.equals("IN", ignoreCase = true) ||
                m.movementType.contains("_IN", ignoreCase = true) ||
                m.movementType.equals("OPENING", ignoreCase = true) ||
                (!m.movementType.contains("OUT", ignoreCase = true) && isInward(m))

            if (inward) {
                val rate = if (isSaleReturn(m)) {
                    effectiveFallbackCost
                } else if (m.unitRate > 0.0 && m.unitRate.isFinite()) {
                    m.unitRate
                } else {
                    effectiveFallbackCost
                }
                layers.add(
                    Layer(
                        qty = q,
                        rate = rate,
                        batchNo = m.batchNumber.trim(),
                        sourceDocNo = m.sourceDocNumber.trim()
                    )
                )
            } else if (isPurchaseReturn(m)) {
                // 3-tier Debit Note / Purchase Return netting:
                // 1. Matching batchNumber newest->oldest
                // 2. Matching sourceDocNumber newest->oldest
                // 3. Earliest FIFO batch (oldest->newest)
                var rem = q
                val targetBatch = m.batchNumber.trim()
                val targetSourceDoc = m.sourceDocNumber.trim()

                if (targetBatch.isNotEmpty()) {
                    for (idx in layers.indices.reversed()) {
                        if (rem <= 0.0001) break
                        val l = layers[idx]
                        if (l.qty > 0.0001 && l.batchNo.equals(targetBatch, ignoreCase = true)) {
                            val take = min(rem, l.qty)
                            l.qty -= take
                            rem -= take
                        }
                    }
                }
                if (rem > 0.0001 && targetSourceDoc.isNotEmpty()) {
                    for (idx in layers.indices.reversed()) {
                        if (rem <= 0.0001) break
                        val l = layers[idx]
                        if (l.qty > 0.0001 && l.sourceDocNo.equals(targetSourceDoc, ignoreCase = true)) {
                            val take = min(rem, l.qty)
                            l.qty -= take
                            rem -= take
                        }
                    }
                }
                var idx = 0
                while (rem > 0.0001 && idx < layers.size) {
                    val l = layers[idx]
                    if (l.qty > 0.0001) {
                        val take = min(rem, l.qty)
                        l.qty -= take
                        rem -= take
                    }
                    idx++
                }
            } else {
                // Standard outward deduction consumes oldest->newest FIFO layers
                var rem = q
                var idx = 0
                while (rem > 0.0001 && idx < layers.size) {
                    val l = layers[idx]
                    if (l.qty > 0.0001) {
                        val take = min(rem, l.qty)
                        l.qty -= take
                        rem -= take
                    }
                    idx++
                }
            }
        }
        return layers.filter { it.qty > 0.0001 }.toMutableList()
    }

    /**
     * Authoritative Windows EXE `evaluateClosingStock` (FIFO only).
     */
    fun evaluateClosingStock(
        items: List<StockItemEntity>,
        movements: List<StockMovementEntity>,
        @Suppress("UNUSED_PARAMETER") method: String = "FIFO",
        purchasePriceTrackingEnabled: Boolean = true
    ): ValuationSummary {
        val movByItem = buildSortedMovements(movements)
        val results = items
            .filter { !it.isDeleted && !it.isService && it.trackInventory }
            .map { item ->
                val closingQty = item.stockQuantity.coerceAtLeast(0.0)
                if (!purchasePriceTrackingEnabled || closingQty <= 0.0001) {
                    return@map ItemValuation(item.id, item.name, closingQty, 0.0, 0.0, "FIFO")
                }

                val itemMovs = movByItem[item.id].orEmpty()
                val fallbackCost = computeEffectiveFallbackCost(item, itemMovs)

                if (itemMovs.isEmpty()) {
                    val value = WindowsInvoiceMathEngine.roundMoney(closingQty * fallbackCost)
                    return@map ItemValuation(
                        itemId = item.id,
                        itemName = item.name,
                        closingQty = closingQty,
                        unitCost = WindowsInvoiceMathEngine.roundMoney(fallbackCost),
                        closingValue = value,
                        method = "FIFO"
                    )
                }

                val remainingLayers = buildRemainingFifoLayers(item, itemMovs, fallbackCost)
                // Walk remaining inward layers newest-to-oldest up to closingQty
                var rem = closingQty
                var totalVal = 0.0
                for (idx in remainingLayers.indices.reversed()) {
                    if (rem <= 0.0001) break
                    val l = remainingLayers[idx]
                    val take = min(rem, l.qty)
                    totalVal += take * l.rate
                    rem -= take
                }
                if (rem > 0.0001) {
                    totalVal += rem * fallbackCost
                }
                val roundedVal = WindowsInvoiceMathEngine.roundMoney(totalVal)
                val unitCost = if (closingQty > 0.0001) WindowsInvoiceMathEngine.roundMoney(roundedVal / closingQty) else 0.0
                ItemValuation(
                    itemId = item.id,
                    itemName = item.name,
                    closingQty = closingQty,
                    unitCost = unitCost,
                    closingValue = roundedVal,
                    method = "FIFO"
                )
            }

        return ValuationSummary(
            method = "FIFO",
            totalClosingValue = WindowsInvoiceMathEngine.roundMoney(results.sumOf { it.closingValue }),
            items = results
        )
    }

    /**
     * Exact Windows forward FIFO COGS calculation for Bill-Wise Profit & Item-Wise P&L.
     * Consumes earliest remaining positive batches oldest-to-newest after subtracting other outward movements.
     */
    fun calculateFifoCogs(
        item: StockItemEntity?,
        soldQty: Double,
        movementsForItem: List<StockMovementEntity>,
        voucherIdToExclude: Long? = null
    ): Double {
        val cleanQty = soldQty.coerceAtLeast(0.0)
        if (cleanQty <= 0.0001 || item == null) return 0.0
        val sorted = com.example.util.ItemDisplaySanitizer.filterActiveStockMovements(movementsForItem)
            .sortedWith(
                compareBy<StockMovementEntity> { it.isoDate.ifBlank { "9999-99-99" } }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
        val fallbackCost = computeEffectiveFallbackCost(item, sorted)
        val layers = buildRemainingFifoLayers(item, sorted, fallbackCost, voucherIdToExclude = voucherIdToExclude)

        var rem = cleanQty
        var cogs = 0.0
        for (l in layers) {
            if (rem <= 0.0001) break
            val take = min(rem, l.qty)
            cogs += take * l.rate
            rem -= take
        }
        if (rem > 0.0001) {
            cogs += rem * fallbackCost
        }
        return WindowsInvoiceMathEngine.roundMoney(cogs)
    }
}
