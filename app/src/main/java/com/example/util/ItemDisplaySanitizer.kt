package com.example.util

import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.VoucherEntity
import com.example.domain.DateAndSeriesUtils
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

    private val DOC_NO_IN_TEXT_REGEX = Regex(
        pattern = "\\b([A-Za-z]{2,6}-(?:\\d{2}-\\d{2}[-/])?\\d{1,8})\\b"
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

    fun isCancellationMovement(mv: StockMovementEntity): Boolean {
        val src = mv.sourceDocumentType.trim().uppercase(Locale.US)
        val rem = mv.remarks.trim()
        return src.contains("CANCEL") ||
            src == "REVERSAL" ||
            src.endsWith("_VOID") ||
            rem.contains("Reversed ", ignoreCase = true) ||
            rem.contains("Cancelled", ignoreCase = true)
    }

    fun isVoucherCancelledOrDeleted(voucher: VoucherEntity): Boolean {
        if (voucher.isDeleted) return true
        val st = voucher.status.trim().uppercase(Locale.US)
        return st == "CANCELLED" || st == "VOID" || st == "DELETED"
    }

    fun stripUuidPrefix(value: String): String {
        val trimmed = value.trim()
        val m = PREFIXED_UUID_REGEX.matchEntire(trimmed)
        return if (m != null) m.groupValues[2] else trimmed
    }

    fun extractDocNumberFromText(text: String?): String? {
        val cleaned = text?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val match = DOC_NO_IN_TEXT_REGEX.find(cleaned) ?: return null
        val token = match.groupValues[1].trim()
        if (token.startsWith("OFF-", ignoreCase = true) || token.startsWith("TEMP-", ignoreCase = true)) return null
        return cleanEpochSuffix(token.uppercase(Locale.US))
    }

    fun findMatchingVoucherForMovement(
        mv: StockMovementEntity,
        vouchers: List<VoucherEntity>
    ): VoucherEntity? {
        if (vouchers.isEmpty()) return null
        if (mv.sourceDocumentId > 0L) {
            vouchers.firstOrNull { it.id == mv.sourceDocumentId }?.let { return it }
        }
        val rawRef = mv.sourceDocNumber.trim()
        if (rawRef.isNotEmpty() && !rawRef.equals("null", ignoreCase = true)) {
            val rawLower = rawRef.lowercase(Locale.US)
            val strippedLower = stripUuidPrefix(rawRef).lowercase(Locale.US)
            val cleanedLower = cleanEpochSuffix(rawRef).lowercase(Locale.US)
            vouchers.firstOrNull { v ->
                val sid = v.serverId?.trim().orEmpty()
                val sidLower = sid.lowercase(Locale.US)
                val sidStripped = stripUuidPrefix(sid).lowercase(Locale.US)
                val offNo = v.officialDocNo?.trim().orEmpty()
                val vNo = v.voucherNumber.trim()
                val tmp = v.localTempRef?.trim().orEmpty()
                (sidLower.isNotEmpty() && (sidLower == rawLower || sidStripped == strippedLower)) ||
                    (offNo.isNotEmpty() && (offNo.equals(rawRef, ignoreCase = true) || cleanEpochSuffix(offNo).lowercase(Locale.US) == cleanedLower)) ||
                    (vNo.isNotEmpty() && (vNo.equals(rawRef, ignoreCase = true) || cleanEpochSuffix(vNo).lowercase(Locale.US) == cleanedLower)) ||
                    (tmp.isNotEmpty() && tmp.equals(rawRef, ignoreCase = true))
            }?.let { return it }
        }
        val fromRemarks = extractDocNumberFromText(mv.remarks)
        if (!fromRemarks.isNullOrBlank()) {
            vouchers.firstOrNull { v ->
                v.officialDocNo.equals(fromRemarks, ignoreCase = true) ||
                    v.voucherNumber.equals(fromRemarks, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    /**
     * Filters out deleted stock movements, cancellation/reversal stock movements (`PURCHASE_BILL_CANCEL`,
     * `SALE_INVOICE_CANCEL`, `REVERSAL`, etc.), their paired original cancelled bill movements, and any
     * movements belonging to cancelled/deleted vouchers.
     */
    fun filterActiveStockMovements(
        stockMovements: List<StockMovementEntity>,
        vouchers: List<VoucherEntity> = emptyList()
    ): List<StockMovementEntity> {
        val nonDeleted = stockMovements.filter { !it.isDeleted }
        if (nonDeleted.isEmpty()) return emptyList()

        val activeVoucherKeys = HashSet<String>()
        val cancelledVoucherKeys = HashSet<String>()
        for (v in vouchers) {
            val keys = buildList {
                if (v.id > 0L) add("id:${v.id}")
                v.serverId?.trim()?.takeIf { it.isNotEmpty() }?.let { sid ->
                    add("ref:${sid.lowercase(Locale.US)}")
                    add("ref:${stripUuidPrefix(sid).lowercase(Locale.US)}")
                }
                v.officialDocNo?.trim()?.takeIf { it.isNotEmpty() }?.let { off ->
                    add("ref:${off.lowercase(Locale.US)}")
                    add("ref:${cleanEpochSuffix(off).lowercase(Locale.US)}")
                }
                v.voucherNumber.trim().takeIf { it.isNotEmpty() }?.let { vn ->
                    add("ref:${vn.lowercase(Locale.US)}")
                    add("ref:${cleanEpochSuffix(vn).lowercase(Locale.US)}")
                }
                v.localTempRef?.trim()?.takeIf { it.isNotEmpty() }?.let { tmp ->
                    add("ref:${tmp.lowercase(Locale.US)}")
                }
            }
            if (isVoucherCancelledOrDeleted(v)) {
                cancelledVoucherKeys.addAll(keys)
            } else {
                activeVoucherKeys.addAll(keys)
            }
        }

        fun docKeysForMovement(mv: StockMovementEntity, matchedVoucher: VoucherEntity?): Set<String> {
            val keys = LinkedHashSet<String>()
            if (mv.sourceDocumentId > 0L) keys.add("id:${mv.sourceDocumentId}")
            if (matchedVoucher != null && matchedVoucher.id > 0L) keys.add("id:${matchedVoucher.id}")
            val rawRef = mv.sourceDocNumber.trim()
            if (rawRef.isNotEmpty() && !rawRef.equals("null", ignoreCase = true)) {
                keys.add("ref:${rawRef.lowercase(Locale.US)}")
                keys.add("ref:${stripUuidPrefix(rawRef).lowercase(Locale.US)}")
                keys.add("ref:${cleanEpochSuffix(rawRef).lowercase(Locale.US)}")
            }
            val formatted = formatMovementRefNumber(
                rawRef = rawRef,
                matchedVoucherNo = matchedVoucher?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) },
                sourceDocType = mv.sourceDocumentType,
                fallbackId = mv.id,
                remarks = mv.remarks
            ).trim()
            if (formatted.isNotEmpty() && !formatted.startsWith("MOV-") && !formatted.startsWith("ADJ-")) {
                keys.add("fmt:${formatted.lowercase(Locale.US)}")
            }
            extractDocNumberFromText(mv.remarks)?.let { token ->
                keys.add("ref:${token.lowercase(Locale.US)}")
                keys.add("fmt:${token.lowercase(Locale.US)}")
            }
            return keys
        }

        fun itemKeyForMovement(mv: StockMovementEntity): String =
            if (mv.itemId > 0L) "item:${mv.itemId}" else "name:${mv.itemName.trim().lowercase(Locale.US)}"

        val matchedByMovIndex = nonDeleted.map { mv ->
            findMatchingVoucherForMovement(mv, vouchers)
        }
        val keysByMovIndex = nonDeleted.mapIndexed { idx, mv ->
            docKeysForMovement(mv, matchedByMovIndex[idx])
        }

        val excludedIndices = HashSet<Int>()
        val cancelIndices = mutableListOf<Int>()

        nonDeleted.forEachIndexed { idx, mv ->
            val matched = matchedByMovIndex[idx]
            if (isCancellationMovement(mv)) {
                excludedIndices.add(idx)
                cancelIndices.add(idx)
            } else if (matched != null && isVoucherCancelledOrDeleted(matched)) {
                excludedIndices.add(idx)
            }
        }

        // Pair each cancellation movement with its original movement (and also exclude all movements
        // sharing a cancelled doc key that does not belong to any currently active voucher).
        val cancelledDocKeys = HashSet<String>()
        for (cIdx in cancelIndices) {
            val cMov = nonDeleted[cIdx]
            val cKeys = keysByMovIndex[cIdx]
            cancelledDocKeys.addAll(cKeys)
            val cItemKey = itemKeyForMovement(cMov)
            val cQty = abs(cMov.quantity)

            // Find best matching non-cancellation movement for the same item & document reference
            var pairedIdx = -1
            for (i in nonDeleted.indices) {
                if (i in excludedIndices) continue
                val candidate = nonDeleted[i]
                if (itemKeyForMovement(candidate) != cItemKey) continue
                val candidateKeys = keysByMovIndex[i]
                if (candidateKeys.any { it in cKeys }) {
                    pairedIdx = i
                    if (abs(abs(candidate.quantity) - cQty) < 1e-4) break
                }
            }
            if (pairedIdx >= 0) {
                excludedIndices.add(pairedIdx)
            }
        }

        // Any remaining movement whose doc key is in cancelledDocKeys or cancelledVoucherKeys
        // (and NOT in activeVoucherKeys) belongs to a cancelled bill and must be excluded.
        nonDeleted.forEachIndexed { idx, _ ->
            if (idx in excludedIndices) return@forEachIndexed
            val mKeys = keysByMovIndex[idx]
            val hasActiveVoucher = mKeys.any { it in activeVoucherKeys }
            if (!hasActiveVoucher && mKeys.any { it in cancelledDocKeys || it in cancelledVoucherKeys }) {
                excludedIndices.add(idx)
            }
        }

        return nonDeleted.filterIndexed { idx, _ -> idx !in excludedIndices }
    }

    /**
     * Produces a clean, concise document reference for Item Transaction History cards,
     * preferring the matched human-readable voucher number and avoiding raw UUIDs or 13-digit epoch timestamps.
     */
    fun formatMovementRefNumber(
        rawRef: String,
        matchedVoucherNo: String?,
        sourceDocType: String,
        fallbackId: Long,
        remarks: String = ""
    ): String {
        val voucherCandidate = matchedVoucherNo?.trim().orEmpty()
        if (voucherCandidate.isNotEmpty() &&
            !voucherCandidate.equals("null", ignoreCase = true) &&
            !isRawInternalDocId(voucherCandidate)
        ) {
            return cleanEpochSuffix(voucherCandidate)
        }
        val trimmed = rawRef.trim()
        if ((trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true) || isRawInternalDocId(trimmed)) && remarks.isNotBlank()) {
            extractDocNumberFromText(remarks)?.let { return it }
        }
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

    fun cleanEpochSuffix(value: String): String {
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
