package com.example.ui.screens

import com.example.data.StockItemEntity
import com.example.ui.components.SaleLineItem
import java.util.Locale

internal const val ITEM_SEARCH_ALL_CATEGORIES = "All Categories"
internal const val ITEM_SEARCH_PAGE_SIZE = 15

/**
 * Pure business logic helpers for Add/Edit Line Item (Sales & Purchase) and catalog search.
 * Extracted into standalone functions so JVM unit tests verify exact behavior directly.
 */
object ItemEntryFormLogic {

    fun defaultQuantity(editingItem: SaleLineItem?): Int =
        (editingItem?.quantity ?: 0).coerceAtLeast(0)

    fun initialQuantityText(editingItem: SaleLineItem?): String {
        val q = defaultQuantity(editingItem)
        return if (q > 0) q.toString() else ""
    }

    fun parseQuantity(raw: String): Int =
        (raw.toIntOrNull() ?: 0).coerceAtLeast(0)

    fun normalizeQuantityInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.isEmpty() -> ""
            digits.length > 1 -> digits.trimStart('0').ifEmpty { "0" }
            else -> digits
        }
    }

    fun stepQuantity(currentQty: Int, delta: Int): Int =
        (currentQty + delta).coerceAtLeast(0)

    fun validateQuantityForNext(qtyText: String): String? {
        val qty = parseQuantity(qtyText)
        return if (qtyText.isBlank() || qty <= 0) "Enter a valid quantity (> 0)" else null
    }

    fun resolvePreservedUnitCode(rawUnit: String): String {
        val upper = rawUnit.trim().uppercase(Locale.getDefault())
        return when {
            upper.isEmpty() -> "PCS"
            upper.startsWith("BOX") -> "BOX"
            upper.startsWith("BTL") -> "BTL"
            upper.startsWith("UNT") -> "UNT"
            upper.startsWith("KG") -> "KG"
            upper.startsWith("LTR") -> "LTR"
            else -> upper
        }
    }

    fun canAddItemToInvoice(
        itemName: String,
        quantity: Int,
        rate: Double
    ): Boolean = itemName.isNotBlank() && quantity > 0 && rate > 0.0

    /**
     * Exact barcode lookup against existing active Product Master records.
     * - Trims surrounding whitespace only (preserves leading zeros).
     * - Never performs partial barcode matching or name/SKU similarity fallback.
     */
    fun findProductsByBarcode(
        stockItems: List<StockItemEntity>,
        rawBarcode: String
    ): List<StockItemEntity> {
        val normalized = rawBarcode.trim()
        if (normalized.isEmpty()) return emptyList()
        return deduplicateCatalogItems(stockItems).filter { item ->
            !item.isDeleted &&
                item.isActive &&
                item.barcode.trim().equals(normalized, ignoreCase = true)
        }
    }

    fun filterByCategory(
        stockItems: List<StockItemEntity>,
        selectedCategory: String
    ): List<StockItemEntity> {
        val cleanItems = deduplicateCatalogItems(stockItems)
        if (selectedCategory == ITEM_SEARCH_ALL_CATEGORIES || selectedCategory.isBlank()) {
            return cleanItems
        }
        return cleanItems.filter {
            it.category.equals(selectedCategory, ignoreCase = true) ||
                it.brand.equals(selectedCategory, ignoreCase = true)
        }
    }

    /**
     * Returns ALL active, deduplicated matching catalog products (never silently capped at 6).
     * Matches case-insensitively across item name, SKU/itemCode, barcode, HSN code, and brand.
     */
    fun searchCatalogItems(
        stockItems: List<StockItemEntity>,
        selectedCategory: String = ITEM_SEARCH_ALL_CATEGORIES,
        query: String,
        selectedStockItemId: Long = 0L,
        allCategoriesSource: List<StockItemEntity> = stockItems
    ): List<StockItemEntity> {
        val scoped = filterByCategory(stockItems, selectedCategory)
        val q = query.trim()
        if (q.isEmpty()) {
            return if (selectedCategory != ITEM_SEARCH_ALL_CATEGORIES && selectedCategory.isNotBlank()) {
                scoped
            } else {
                emptyList()
            }
        }

        val selectedItemName = if (selectedStockItemId > 0L) {
            allCategoriesSource.firstOrNull { it.id == selectedStockItemId }?.name
        } else {
            null
        }
        if (!selectedItemName.isNullOrBlank() && selectedItemName.equals(q, ignoreCase = true)) {
            return emptyList()
        }

        val matches = scoped.filter { item ->
            item.name.contains(q, ignoreCase = true) ||
                item.itemCode.contains(q, ignoreCase = true) ||
                item.barcode.contains(q, ignoreCase = true) ||
                item.hsnCode.contains(q, ignoreCase = true) ||
                item.brand.contains(q, ignoreCase = true)
        }

        val lowerQ = q.lowercase(Locale.ROOT)
        return matches.sortedWith(
            compareBy<StockItemEntity>(
                { !it.name.lowercase(Locale.ROOT).startsWith(lowerQ) && !it.itemCode.lowercase(Locale.ROOT).startsWith(lowerQ) && !it.barcode.lowercase(Locale.ROOT).equals(lowerQ) },
                { it.name.lowercase(Locale.ROOT) },
                { it.id }
            )
        )
    }

    fun deduplicateCatalogItems(items: List<StockItemEntity>): List<StockItemEntity> {
        val seenIds = HashSet<Long>(items.size)
        val seenKeys = HashSet<String>(items.size)
        val out = ArrayList<StockItemEntity>(items.size)
        for (item in items) {
            if (item.isDeleted) continue
            if (item.id > 0L && !seenIds.add(item.id)) continue
            val semanticKey = buildString {
                append(item.name.trim().lowercase(Locale.ROOT))
                append('|')
                append(item.itemCode.trim().lowercase(Locale.ROOT))
                append('|')
                append(item.barcode.trim().lowercase(Locale.ROOT))
            }
            if (item.name.isNotBlank() && !seenKeys.add(semanticKey)) continue
            out.add(item)
        }
        return out
    }

    fun relevantDisplayPrice(item: StockItemEntity, isPurchase: Boolean): Double =
        if (isPurchase && item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
}
