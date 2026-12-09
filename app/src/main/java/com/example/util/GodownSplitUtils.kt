package com.example.util

import com.example.data.GodownAllocationEntry
import com.example.data.VoucherLineItemEntity
import com.example.ui.components.SaleLineItem
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SplitGodownOption(
    val godownId: String,
    val godownName: String,
    val godownCode: String,
    val availableQty: Double,
    val isDefaultSales: Boolean = false,
    val isDefault: Boolean = false,
    val type: String = ""
)

data class SplitSuggestionResult(
    val allocations: List<GodownAllocationEntry>,
    val shortfall: Double
)

data class SplitValidationResult(
    val requiredQty: Double,
    val allocatedQty: Double,
    val remainingQty: Double,
    val hasInvalidOrNegative: Boolean,
    val exceedsAvailableStock: Boolean,
    val canConfirm: Boolean,
    val blockingReason: String,
    val allocations: List<GodownAllocationEntry>
)

object GodownSplitUtils {
    fun roundQty(n: Double): Double = (n * 1000.0).roundToInt() / 1000.0

    fun formatTwoDecimals(n: Double): String = String.format(java.util.Locale.US, "%.2f", roundQty(n))

    fun computeSmartSplitSuggestion(
        requestedQty: Double,
        godowns: List<SplitGodownOption>,
        preferredGodownId: String = "",
        mode: String = "SMART"
    ): SplitSuggestionResult {
        val requested = roundQty(requestedQty)
        if (requested <= 0.0) return SplitSuggestionResult(emptyList(), 0.0)

        fun typeRank(t: String): Int = when (t.uppercase()) {
            "RETAIL_FLOOR" -> 1
            "MAIN" -> 2
            "BRANCH" -> 3
            else -> 4
        }

        val sorted = godowns.sortedWith { a, b ->
            if (preferredGodownId.isNotBlank()) {
                if (a.godownId == preferredGodownId && b.godownId != preferredGodownId) return@sortedWith -1
                if (b.godownId == preferredGodownId && a.godownId != preferredGodownId) return@sortedWith 1
            }
            if (a.isDefaultSales != b.isDefaultSales) return@sortedWith if (a.isDefaultSales) -1 else 1
            if (a.isDefault != b.isDefault) return@sortedWith if (a.isDefault) -1 else 1
            if (mode.equals("AUTO", ignoreCase = true) && a.availableQty != b.availableQty) {
                return@sortedWith b.availableQty.compareTo(a.availableQty)
            }
            val tr = typeRank(a.type).compareTo(typeRank(b.type))
            if (tr != 0) tr else a.godownCode.compareTo(b.godownCode)
        }

        val allocations = mutableListOf<GodownAllocationEntry>()
        var remaining = requested
        for (g in sorted) {
            if (remaining <= 0.0001) break
            val avail = roundQty(g.availableQty)
            if (avail <= 0.0001) continue
            val take = roundQty(min(remaining, avail))
            allocations.add(
                GodownAllocationEntry(
                    godownId = g.godownId,
                    godownName = g.godownName,
                    godownCode = g.godownCode,
                    qty = take
                )
            )
            remaining = roundQty(remaining - take)
        }
        return SplitSuggestionResult(allocations, remaining)
    }

    fun validateGodownSplitAllocation(
        requiredQty: Double,
        godowns: List<SplitGodownOption>,
        rawInputs: Map<String, String>,
        stopSaleOnNegativeStock: Boolean
    ): SplitValidationResult {
        val required = roundQty(requiredQty)
        var allocated = 0.0
        var hasInvalidOrNegative = false
        var exceedsAvailableStock = false
        var exceededMsg = ""
        val allocations = mutableListOf<GodownAllocationEntry>()

        for (g in godowns) {
            val raw = rawInputs[g.godownId]?.trim().orEmpty()
            if (raw.isEmpty()) continue
            val parsed = raw.toDoubleOrNull()
            if (parsed == null || !parsed.isFinite() || parsed < 0.0) {
                hasInvalidOrNegative = true
                continue
            }
            val q = roundQty(parsed)
            if (q > 0.0) {
                val safeAvail = max(0.0, roundQty(g.availableQty))
                if (stopSaleOnNegativeStock && q > safeAvail + 0.0001) {
                    exceedsAvailableStock = true
                    if (exceededMsg.isEmpty()) {
                        exceededMsg = "Allocation in ${g.godownName} (${formatTwoDecimals(q)}) exceeds available stock (${formatTwoDecimals(safeAvail)}) while Stop Sale on Negative Stock is ON."
                    }
                }
                allocated = roundQty(allocated + q)
                allocations.add(
                    GodownAllocationEntry(
                        godownId = g.godownId,
                        godownName = g.godownName,
                        godownCode = g.godownCode,
                        qty = q
                    )
                )
            }
        }

        val remaining = roundQty(required - allocated)
        val exactMatch = required > 0.0 && abs(remaining) <= 0.0001
        val canConfirm = required > 0.0 && !hasInvalidOrNegative && !exceedsAvailableStock && exactMatch

        val blockingReason = when {
            required <= 0.0 -> "Required quantity must be greater than zero."
            hasInvalidOrNegative -> "Negative or invalid allocation quantity is not allowed."
            exceedsAvailableStock -> exceededMsg
            remaining > 0.0001 -> "Incomplete allocation: remaining ${formatTwoDecimals(remaining)} to allocate."
            remaining < -0.0001 -> "Excess allocation: over-allocated by ${formatTwoDecimals(abs(remaining))}."
            else -> ""
        }

        return SplitValidationResult(
            requiredQty = required,
            allocatedQty = allocated,
            remainingQty = remaining,
            hasInvalidOrNegative = hasInvalidOrNegative,
            exceedsAvailableStock = exceedsAvailableStock,
            canConfirm = canConfirm,
            blockingReason = blockingReason,
            allocations = allocations
        )
    }

    /**
     * Converts a SaleLineItem with multi-godown allocationsJson into separate SaleLineItem rows
     * (one row per allocated Godown with qty > 0, combining duplicate Godowns).
     */
    fun splitSaleLineItemByAllocations(item: SaleLineItem): List<SaleLineItem> {
        val rawJson = item.allocationsJson.trim()
        if (rawJson.isBlank() || rawJson == "[]") return listOf(item.copy(allocationsJson = "[]"))

        val merged = linkedMapOf<String, GodownAllocationEntry>()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val gid = o.optString("godownId", "").trim()
                val q = roundQty(o.optDouble("qty", 0.0))
                if (gid.isEmpty() || q <= 0.0001) continue
                val prev = merged[gid]
                if (prev != null) {
                    merged[gid] = prev.copy(qty = roundQty(prev.qty + q))
                } else {
                    merged[gid] = GodownAllocationEntry(
                        godownId = gid,
                        godownName = o.optString("godownName", gid),
                        godownCode = o.optString("godownCode", ""),
                        qty = q
                    )
                }
            }
        } catch (_: Exception) {
            return listOf(item.copy(allocationsJson = "[]"))
        }

        val entries = merged.values.toList()
        if (entries.isEmpty()) return listOf(item.copy(allocationsJson = "[]"))
        if (entries.size == 1) {
            val single = entries.first()
            return listOf(
                item.copy(
                    quantity = single.qty.roundToInt().coerceAtLeast(1),
                    fractionalQty = single.qty,
                    godownId = single.godownId,
                    godownName = single.godownName,
                    allocationsJson = "[]"
                )
            )
        }

        val baseId = if (item.id > 0L) item.id else System.currentTimeMillis()
        return entries.mapIndexed { idx, alloc ->
            item.copy(
                id = if (idx == 0) item.id else baseId + idx.toLong(),
                quantity = alloc.qty.roundToInt().coerceAtLeast(1),
                fractionalQty = alloc.qty,
                godownId = alloc.godownId,
                godownName = alloc.godownName,
                allocationsJson = "[]"
            )
        }
    }

    /**
     * Consolidates identical-product internal Godown-split rows when projecting to the
     * customer-facing PDF/print bill so the bill format, columns, and row count stay unchanged.
     */
    fun collapseSplitPrintLineItems(items: List<VoucherLineItemEntity>): List<VoucherLineItemEntity> {
        if (items.size <= 1) return items
        val grouped = linkedMapOf<String, VoucherLineItemEntity>()
        for (it in items) {
            val key = listOf(
                it.itemId.toString(),
                it.itemName.trim().lowercase(java.util.Locale.US),
                it.hsnCode.trim().lowercase(java.util.Locale.US),
                it.unit.trim().lowercase(java.util.Locale.US),
                String.format(java.util.Locale.US, "%.4f", it.rate),
                String.format(java.util.Locale.US, "%.4f", it.mrp),
                String.format(java.util.Locale.US, "%.4f", it.gstRate),
                String.format(java.util.Locale.US, "%.4f", it.discountPercent),
                it.isTaxInclusive.toString(),
                it.batchNo.trim().lowercase(java.util.Locale.US)
            ).joinToString("|")
            val cur = grouped[key]
            if (cur == null) {
                grouped[key] = it
            } else {
                val sumQty = roundQty(cur.qty + it.qty)
                val sumFree = roundQty(cur.freeQty + it.freeQty)
                val sumDisc = ((cur.discountAmount + it.discountAmount) * 100.0).roundToInt() / 100.0
                val sumTaxable = ((cur.taxableAmount + it.taxableAmount) * 100.0).roundToInt() / 100.0
                val sumCgst = ((cur.cgst + it.cgst) * 100.0).roundToInt() / 100.0
                val sumSgst = ((cur.sgst + it.sgst) * 100.0).roundToInt() / 100.0
                val sumIgst = ((cur.igst + it.igst) * 100.0).roundToInt() / 100.0
                val sumCess = ((cur.cessAmount + it.cessAmount) * 100.0).roundToInt() / 100.0
                val sumTotal = ((cur.totalAmount + it.totalAmount) * 100.0).roundToInt() / 100.0
                grouped[key] = cur.copy(
                    qty = sumQty,
                    freeQty = sumFree,
                    discountAmount = sumDisc,
                    taxableAmount = sumTaxable,
                    cgst = sumCgst,
                    sgst = sumSgst,
                    igst = sumIgst,
                    cessAmount = sumCess,
                    totalAmount = sumTotal
                )
            }
        }
        return grouped.values.toList()
    }
}
