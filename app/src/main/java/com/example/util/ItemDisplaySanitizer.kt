package com.example.util

import com.example.data.StockItemEntity
import java.util.Locale
import kotlin.math.abs

/**
 * Shared display, sanitization, and valuation helpers for Item Details,
 * Adjust Stock Ledger, Item Master, and LAN sync ingestion.
 */
object ItemDisplaySanitizer {

    const val ALL_PARTY_GROUPS_LABEL: String = "All Party Groups"
    const val ALL_ITEM_CATEGORIES_LABEL: String = "All Categories"

    fun isAllPartyGroups(value: String?): Boolean {
        val v = value?.trim().orEmpty()
        return v.isEmpty() ||
            v.equals(ALL_PARTY_GROUPS_LABEL, ignoreCase = true) ||
            v.equals("All Groups", ignoreCase = true) ||
            v.equals("ALL", ignoreCase = true)
    }

    fun isAllItemCategories(value: String?): Boolean {
        val v = value?.trim().orEmpty()
        return v.isEmpty() ||
            v.equals(ALL_ITEM_CATEGORIES_LABEL, ignoreCase = true) ||
            v.equals("All Categories (Consolidated)", ignoreCase = true) ||
            v.equals("All Groups", ignoreCase = true) ||
            v.equals("ALL", ignoreCase = true)
    }

    fun normalizePartyGroupOptions(groups: Iterable<String>): List<String> {
        val seen = LinkedHashMap<String, String>()
        for (raw in groups) {
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty() && !isAllPartyGroups(cleaned)) {
                seen.putIfAbsent(cleaned.lowercase(Locale.ROOT), cleaned)
            }
        }
        return listOf(ALL_PARTY_GROUPS_LABEL) + seen.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    fun normalizeItemCategoryOptions(categories: Iterable<String>): List<String> {
        val seen = LinkedHashMap<String, String>()
        for (raw in categories) {
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty() && !isAllItemCategories(cleaned)) {
                seen.putIfAbsent(cleaned.lowercase(Locale.ROOT), cleaned)
            }
        }
        return listOf(ALL_ITEM_CATEGORIES_LABEL) + seen.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    val ADJUSTMENT_REASON_OPTIONS: List<String> = listOf(
        "Physical Count Reconciliation",
        "Batch Inward / Stock Arrival",
        "Damaged / Expired Goods",
        "Correction of Entry Error",
        "Sample / Promotion Giveaway",
        "Direct Supplier Inward"
    )

    private val SYNTHETIC_ITEM_ID_REGEX = Regex(
        pattern = "^(?:item|itm|prod|prd|stk)[-_]\\d{6,}[a-z0-9_-]*$",
        option = RegexOption.IGNORE_CASE
    )

    private val UUID_REGEX = Regex(
        pattern = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
        option = RegexOption.IGNORE_CASE
    )

    private val PREFIXED_UUID_REGEX = Regex(
        pattern = "^([a-z]{2,6})[_-]([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$",
        option = RegexOption.IGNORE_CASE
    )

    private val EPOCH_SUFFIX_DOC_REGEX = Regex(
        pattern = "^([A-Za-z]+(?:-[A-Za-z0-9]+)*)-(\\d{10,})$"
    )

    private val SCREAMING_SNAKE_REGEX = Regex("^[A-Z0-9]+(?:_[A-Z0-9]+)+$")

    /**
     * Returns a clean user-authored SKU/Item Code, or null if the value is blank
     * or an auto-generated internal/sync identifier (such as `item-1796318490076-55-v9hp`
     * or a raw UUID matching the database serverId).
     */
    fun sanitizeDisplaySku(rawCode: String?, serverId: String? = null): String? {
        val trimmed = rawCode?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val trimmedServerId = serverId?.trim().orEmpty()
        if (trimmedServerId.isNotEmpty() && trimmed.equals(trimmedServerId, ignoreCase = true)) {
            return null
        }
        if (SYNTHETIC_ITEM_ID_REGEX.matches(trimmed)) return null
        if (UUID_REGEX.matches(trimmed)) return null
        if (PREFIXED_UUID_REGEX.matches(trimmed)) return null
        return trimmed
    }

    /**
     * Resolves the item's true valuation rate for stock adjustments:
     * links directly to `purchasePrice` when set (> 0), falling back to `salePrice` only if purchasePrice is unset.
     */
    fun resolveItemValuationRate(item: StockItemEntity?): Double {
        if (item == null) return 0.0
        return when {
            item.purchasePrice > 0.0 -> item.purchasePrice
            item.salePrice > 0.0 -> item.salePrice
            else -> 0.0
        }
    }

    fun formatValuationRateInput(rate: Double): String {
        if (rate <= 0.0) return ""
        return String.format(Locale.US, "%.2f", rate)
    }

    fun resolveStockDouble(stockQuantity: Double, fallbackIntQty: Int): Double {
        return if (abs(stockQuantity) > 1e-6 || fallbackIntQty == 0) {
            stockQuantity
        } else {
            fallbackIntQty.toDouble()
        }
    }

    fun formatQuantityValue(qty: Double): String {
        val rounded = kotlin.math.round(qty)
        return if (abs(qty - rounded) < 1e-4) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", qty)
        }
    }

    /**
     * Converts raw internal enum strings like `PURCHASE_BILL_CANCEL` into crisp readable labels.
     */
    fun formatMovementDocTypeLabel(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Stock Movement"
        val upper = trimmed.uppercase(Locale.US)
        return when (upper) {
            "PURCHASE_BILL" -> "Purchase Bill"
            "PURCHASE_BILL_CANCEL", "PURCHASE_CANCEL" -> "Purchase Bill Cancelled"
            "PURCHASE_RETURN", "DEBIT_NOTE" -> "Purchase Return"
            "SALE_INVOICE", "SALES_INVOICE" -> "Sale Invoice"
            "SALE_INVOICE_CANCEL", "SALES_INVOICE_CANCEL", "SALE_CANCEL" -> "Sale Invoice Cancelled"
            "SALE_RETURN", "SALES_RETURN", "CREDIT_NOTE" -> "Sale Return"
            "STOCK_ADJUSTMENT", "ADJUSTMENT" -> "Stock Adjustment"
            "OPENING_STOCK" -> "Opening Stock"
            "MOVEMENT" -> "Stock Movement"
            else -> if (SCREAMING_SNAKE_REGEX.matches(trimmed)) {
                trimmed.split("_")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { word ->
                        word.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                    }
            } else {
                trimmed
            }
        }
    }

    /**
     * Produces a clean, concise document reference for Item Transaction History cards,
     * preferring the matched human-readable voucher number and avoiding raw UUIDs or 13-digit epoch timestamps.
     */
    fun formatMovementRefNumber(
        rawRef: String,
        matchedVoucherNo: String?,
        sourceDocType: String,
        fallbackId: Long
    ): String {
        val voucherCandidate = matchedVoucherNo?.trim().orEmpty()
        if (voucherCandidate.isNotEmpty() &&
            !voucherCandidate.equals("null", ignoreCase = true) &&
            !isRawInternalDocId(voucherCandidate)
        ) {
            return cleanEpochSuffix(voucherCandidate)
        }
        val trimmed = rawRef.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) {
            return "${docPrefixForType(sourceDocType)}-${fallbackId.coerceAtLeast(1L)}"
        }
        val prefixedUuid = PREFIXED_UUID_REGEX.matchEntire(trimmed)
        if (prefixedUuid != null) {
            val prefix = docPrefixForType(sourceDocType).ifBlank {
                prefixedUuid.groupValues[1].uppercase(Locale.US)
            }
            val shortHex = prefixedUuid.groupValues[2].replace("-", "").take(6).uppercase(Locale.US)
            return "$prefix-$shortHex"
        }
        if (UUID_REGEX.matches(trimmed)) {
            val shortHex = trimmed.replace("-", "").take(6).uppercase(Locale.US)
            return "${docPrefixForType(sourceDocType)}-$shortHex"
        }
        return cleanEpochSuffix(trimmed)
    }

    private fun isRawInternalDocId(value: String): Boolean {
        return PREFIXED_UUID_REGEX.matches(value) ||
            UUID_REGEX.matches(value) ||
            SYNTHETIC_ITEM_ID_REGEX.matches(value)
    }

    private fun cleanEpochSuffix(value: String): String {
        val match = EPOCH_SUFFIX_DOC_REGEX.matchEntire(value) ?: return value
        val prefix = match.groupValues[1]
        val digits = match.groupValues[2]
        return "$prefix-${digits.takeLast(4)}"
    }

    private fun docPrefixForType(sourceDocType: String): String {
        val upper = sourceDocType.uppercase(Locale.US)
        return when {
            upper.contains("PURCHASE_RETURN") || upper.contains("DEBIT_NOTE") -> "DN"
            upper.contains("PURCHASE") -> "PB"
            upper.contains("SALE_RETURN") || upper.contains("CREDIT_NOTE") -> "CN"
            upper.contains("SALE") -> "INV"
            upper.contains("ADJUST") -> "ADJ"
            else -> "MOV"
        }
    }
}
