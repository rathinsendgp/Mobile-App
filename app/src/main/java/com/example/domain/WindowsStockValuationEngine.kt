package com.example.domain

import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity

/**
 * Stock Valuation Engine matching Windows EXE `stockValuationEngine.ts`.
 * Supports FIFO (First-In-First-Out) and Weighted Average closing stock valuation.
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

    fun evaluateClosingStock(
        items: List<StockItemEntity>,
        movements: List<StockMovementEntity>,
        method: String = "FIFO"
    ): ValuationSummary {
        val useWeightedAvg = method.contains("WEIGHTED", ignoreCase = true) || method.contains("AVG", ignoreCase = true)
        val normalizedMethod = if (useWeightedAvg) "WEIGHTED_AVG" else "FIFO"
        val movByItem = movements
            .filter { !it.isDeleted }
            .groupBy { it.itemId }

        val results = items
            .filter { !it.isDeleted && !it.isService && it.trackInventory }
            .map { item ->
                val itemMovs = movByItem[item.id].orEmpty()
                    .sortedWith(compareBy<StockMovementEntity> { it.isoDate.ifBlank { "9999-99-99" } }.thenBy { it.createdAt })
                val fallbackRate = if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice * 0.7

                if (itemMovs.isEmpty()) {
                    val qty = item.stockQuantity.coerceAtLeast(0.0)
                    val value = WindowsInvoiceMathEngine.roundMoney(qty * fallbackRate)
                    ItemValuation(item.id, item.name, qty, fallbackRate, value, normalizedMethod)
                } else if (useWeightedAvg) {
                    var qtyOnHand = 0.0
                    var avgCost = fallbackRate
                    for (m in itemMovs) {
                        val isIn = m.movementType.equals("IN", ignoreCase = true) ||
                            m.movementType.contains("IN", ignoreCase = true) ||
                            m.movementType.equals("OPENING", ignoreCase = true)
                        val isSaleReturn = m.sourceDocumentType.contains("CREDIT", ignoreCase = true) ||
                            m.sourceDocumentType.contains("SALE_RETURN", ignoreCase = true) ||
                            m.sourceDocumentType.contains("SALES_RETURN", ignoreCase = true)
                        val q = kotlin.math.abs(m.quantity)
                        val rate = if (isSaleReturn) fallbackRate else if (m.unitRate > 0.0) m.unitRate else fallbackRate
                        if (isIn) {
                            val totalCost = (qtyOnHand * avgCost) + (q * rate)
                            qtyOnHand += q
                            if (qtyOnHand > 0.0001) avgCost = totalCost / qtyOnHand
                        } else {
                            qtyOnHand = (qtyOnHand - q).coerceAtLeast(0.0)
                        }
                    }
                    val finalQty = item.stockQuantity.coerceAtLeast(0.0)
                    val value = WindowsInvoiceMathEngine.roundMoney(finalQty * avgCost)
                    ItemValuation(item.id, item.name, finalQty, WindowsInvoiceMathEngine.roundMoney(avgCost), value, normalizedMethod)
                } else {
                    // FIFO layers
                    val layers = ArrayDeque<Pair<Double, Double>>() // qty to unitRate
                    for (m in itemMovs) {
                        val isIn = m.movementType.equals("IN", ignoreCase = true) ||
                            m.movementType.contains("IN", ignoreCase = true) ||
                            m.movementType.equals("OPENING", ignoreCase = true)
                        val isSaleReturn = m.sourceDocumentType.contains("CREDIT", ignoreCase = true) ||
                            m.sourceDocumentType.contains("SALE_RETURN", ignoreCase = true) ||
                            m.sourceDocumentType.contains("SALES_RETURN", ignoreCase = true)
                        val q = kotlin.math.abs(m.quantity)
                        val rate = if (isSaleReturn) fallbackRate else if (m.unitRate > 0.0) m.unitRate else fallbackRate
                        if (isIn) {
                            if (q > 0.0) layers.addLast(q to rate)
                        } else {
                            var rem = q
                            while (rem > 0.0001 && layers.isNotEmpty()) {
                                val (headQty, headRate) = layers.removeFirst()
                                if (headQty <= rem + 0.0001) {
                                    rem -= headQty
                                } else {
                                    layers.addFirst((headQty - rem) to headRate)
                                    rem = 0.0
                                }
                            }
                        }
                    }
                    val layerQty = layers.sumOf { it.first }
                    val layerVal = layers.sumOf { it.first * it.second }
                    val finalQty = item.stockQuantity.coerceAtLeast(0.0)
                    val unitCost = if (layerQty > 0.0001) layerVal / layerQty else fallbackRate
                    val finalVal = if (kotlin.math.abs(layerQty - finalQty) < 0.001) {
                        WindowsInvoiceMathEngine.roundMoney(layerVal)
                    } else {
                        WindowsInvoiceMathEngine.roundMoney(finalQty * unitCost)
                    }
                    ItemValuation(item.id, item.name, finalQty, WindowsInvoiceMathEngine.roundMoney(unitCost), finalVal, normalizedMethod)
                }
            }

        return ValuationSummary(
            method = normalizedMethod,
            totalClosingValue = WindowsInvoiceMathEngine.roundMoney(results.sumOf { it.closingValue }),
            items = results
        )
    }
}
