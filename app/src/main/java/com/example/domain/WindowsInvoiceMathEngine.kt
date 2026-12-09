package com.example.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToLong

/**
 * Exact 1:1 Kotlin port of Windows BUILDxGST:
 * - `src/domain/math/invoiceMathEngine.ts`
 * - `src/domain/math/gstCalculationEngine.ts`
 * - `src/services/taxGstSettingsService.ts`
 *
 * Guarantees identical paisa-accurate GST, discount, round-off, and grand total outputs
 * between the locked Windows EXE and Android Mobile App.
 */
object WindowsInvoiceMathEngine {

    /** Matches JS `Math.round((Number(value) + Number.EPSILON) * 100) / 100`. */
    fun roundMoney(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return round((value + 1e-12) * 100.0) / 100.0
    }

    private fun finiteOrZero(value: Double): Double = if (value.isFinite()) value else 0.0

    data class LineInput(
        val itemId: Long = 0L,
        val serverItemId: String? = null,
        val itemName: String,
        val itemCode: String = "",
        val hsnCode: String = "",
        val unit: String = "PCS",
        val qty: Double,
        val freeQty: Double = 0.0,
        val rate: Double,
        val mrp: Double = 0.0,
        val discountPercent: Double = 0.0,
        val discountAmount: Double = 0.0,
        val gstRate: Double = 0.0,
        val cessRate: Double = 0.0,
        val isTaxInclusive: Boolean? = null,
        val batchNo: String = "",
        val expDate: String = "",
        val serialNumbersJson: String = "[]",
        val godownId: String = "",
        val godownName: String = "",
        val allocationsJson: String = "[]",
        val orderedQty: Double = 0.0,
        val receivedQty: Double = 0.0
    )

    data class InvoiceMathConfig(
        val isTaxActive: Boolean = true,
        val isComposition: Boolean = false,
        val isRcm: Boolean = false,
        val isPurchase: Boolean = false,
        val isInterState: Boolean = false,
        val taxInclusiveDefault: Boolean = false,
        val extraDiscPct: Double = 0.0,
        val extraDiscAmt: Double = 0.0,
        val discountType: String = "PRE_TAX", // PRE_TAX | POST_TAX
        val additionalCharges: Double = 0.0,
        val loyaltyDiscount: Double = 0.0,
        val roundOffEnabled: Boolean = true,
        val roundOffMethod: String = "Nearest", // Nearest | Ceiling | Floor
        val roundOffStep: Int = 1 // 1 | 5 | 10
    )

    data class ComputedLine(
        val input: LineInput,
        val isTaxInclusive: Boolean,
        val grossBeforeDisc: Double,
        val lineDiscountAmount: Double,
        val extraDiscountShare: Double,
        val taxableAmount: Double,
        val effectiveGstRate: Double,
        val cgst: Double,
        val sgst: Double,
        val igst: Double,
        val cessAmount: Double,
        val totalAmount: Double
    )

    data class ComputedInvoice(
        val lines: List<ComputedLine>,
        val subtotalGross: Double,
        val lineDiscountTotal: Double,
        val extraDiscountAmount: Double,
        val totalDiscount: Double,
        val taxableValue: Double,
        val cgst: Double,
        val sgst: Double,
        val igst: Double,
        val totalGst: Double,
        val cessAmount: Double,
        val additionalCharges: Double,
        val loyaltyDiscount: Double,
        val unroundedTotal: Double,
        val roundOff: Double,
        val grandTotal: Double,
        val payableToParty: Double,
        val rcmTaxLiability: Double,
        val isBillOfSupply: Boolean,
        val isInterState: Boolean,
        val dominantGstRate: Int
    )

    private val STATE_CODE_REGEX = Regex("""(?:\(|\[|^|\b)(\d{2})(?:\)|\]|\b)""")

    fun extractStateCode(text: String?): String? {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) return null
        // GSTIN first 2 digits take priority when 15-char GSTIN is passed
        if (clean.length == 15 && clean[0].isDigit() && clean[1].isDigit()) {
            return clean.substring(0, 2)
        }
        val m = STATE_CODE_REGEX.find(clean)
        return m?.groupValues?.getOrNull(1)
    }

    /**
     * Exact match to Windows `determineSupplyTaxType` (`taxGstSettingsService.ts:716-748`)
     * & `resolveSupplyType` (`gstStatutoryHelpers.ts:46-83`).
     */
    fun determineIsInterState(
        supplierState: String,
        supplierGstin: String,
        placeOfSupply: String,
        partyGstin: String,
        enablePosDetermination: Boolean = true
    ): Boolean {
        if (!enablePosDetermination) return false
        val suppCode = extractStateCode(supplierGstin) ?: extractStateCode(supplierState)
        val posCode = extractStateCode(placeOfSupply) ?: extractStateCode(partyGstin)
        if (suppCode != null && posCode != null) {
            return suppCode != posCode
        }
        val cleanSupp = supplierState.trim().lowercase()
        val cleanPos = placeOfSupply.trim().lowercase()
        if (cleanSupp.isNotEmpty() && cleanPos.isNotEmpty()) {
            return cleanSupp != cleanPos
        }
        return false
    }

    /** Matches Windows `calculateLineDiscount`: `%` takes precedence over flat `₹`. */
    fun calculateLineDiscount(qty: Double, rate: Double, discPct: Double, discAmt: Double): Double {
        val cleanQty = max(0.0, finiteOrZero(qty))
        val cleanRate = max(0.0, finiteOrZero(rate))
        val cleanPct = max(0.0, finiteOrZero(discPct))
        val cleanAmt = max(0.0, finiteOrZero(discAmt))
        val gross = cleanQty * cleanRate
        return when {
            cleanPct > 0.0 -> (gross * cleanPct) / 100.0
            cleanAmt > 0.0 -> min(gross, cleanAmt)
            else -> 0.0
        }
    }

    /** Matches Windows `allocateDiscount` (Hamilton Largest Remainder Method in integer paise). */
    fun allocateDiscountHamilton(weights: List<Double>, totalDiscount: Double): List<Double> {
        val cleanTotal = finiteOrZero(totalDiscount)
        if (weights.isEmpty() || cleanTotal <= 0.0) return List(weights.size) { 0.0 }
        val cleanWeights = weights.map { max(0.0, finiteOrZero(it)) }
        val totalWeight = cleanWeights.sum()
        if (totalWeight <= 0.0) return List(weights.size) { 0.0 }

        val targetPaise = (roundMoney(cleanTotal) * 100.0).roundToLong()
        val exactPaise = cleanWeights.map { (it / totalWeight) * targetPaise }
        val floorPaise = exactPaise.map { floor(it).toLong() }.toMutableList()
        var remainder = targetPaise - floorPaise.sum()

        val order = exactPaise.indices.sortedByDescending { exactPaise[it] - floorPaise[it] }
        var idx = 0
        while (remainder > 0 && order.isNotEmpty()) {
            floorPaise[order[idx % order.size]] += 1L
            remainder--
            idx++
        }
        return floorPaise.map { it / 100.0 }
    }

    /** Matches Windows `calculateRoundOff` (`invoiceMathEngine.ts:192-228`). */
    fun calculateRoundOff(
        unroundedTotal: Double,
        enabled: Boolean,
        method: String = "Nearest",
        step: Int = 1
    ): Pair<Double, Double> {
        val cleanUnrounded = roundMoney(unroundedTotal)
        if (!enabled) {
            return cleanUnrounded to 0.0
        }
        val safeStep = if (step == 5 || step == 10) step.toDouble() else 1.0
        val rounded = when (method.trim().lowercase()) {
            "ceiling", "up", "upward" -> ceil(cleanUnrounded / safeStep) * safeStep
            "floor", "down", "downward" -> floor(cleanUnrounded / safeStep) * safeStep
            // Use floor(x + 0.5) instead of kotlin.math.round (IEEE half-to-even) to match
            // Windows JavaScript Math.round() / Indian GST commercial HALF_UP rounding on .50 totals (e.g., 324.50 -> 325.00).
            else -> floor((cleanUnrounded / safeStep) + 0.5) * safeStep
        }
        val grand = roundMoney(rounded)
        val diff = roundMoney(grand - cleanUnrounded)
        return grand to diff
    }

    /**
     * Authoritative invoice calculation reproducing Windows `calculateInvoiceTotals` +
     * `reconcileInvoiceTaxes` to the exact paisa (including intra-state `CGST === SGST`
     * odd-paisa invariant!).
     */
    fun calculateInvoiceTotals(
        lines: List<LineInput>,
        config: InvoiceMathConfig
    ): ComputedInvoice {
        @Suppress("NAME_SHADOWING")
        val config = config.copy(
            extraDiscPct = finiteOrZero(config.extraDiscPct).coerceAtLeast(0.0),
            extraDiscAmt = finiteOrZero(config.extraDiscAmt).coerceAtLeast(0.0),
            additionalCharges = finiteOrZero(config.additionalCharges).coerceAtLeast(0.0),
            loyaltyDiscount = finiteOrZero(config.loyaltyDiscount).coerceAtLeast(0.0)
        )
        @Suppress("NAME_SHADOWING")
        val lines = lines.map { l ->
            l.copy(
                qty = finiteOrZero(l.qty).coerceAtLeast(0.0),
                freeQty = finiteOrZero(l.freeQty).coerceAtLeast(0.0),
                rate = finiteOrZero(l.rate).coerceAtLeast(0.0),
                mrp = finiteOrZero(l.mrp).coerceAtLeast(0.0),
                discountPercent = finiteOrZero(l.discountPercent).coerceAtLeast(0.0),
                discountAmount = finiteOrZero(l.discountAmount).coerceAtLeast(0.0),
                gstRate = finiteOrZero(l.gstRate).coerceAtLeast(0.0),
                cessRate = finiteOrZero(l.cessRate).coerceAtLeast(0.0)
            )
        }
        if (lines.isEmpty()) {
            val baseTotal = max(0.0, roundMoney(config.additionalCharges - config.loyaltyDiscount))
            val (grand, roundOff) = calculateRoundOff(
                baseTotal,
                config.roundOffEnabled,
                config.roundOffMethod,
                config.roundOffStep
            )
            return ComputedInvoice(
                lines = emptyList(),
                subtotalGross = 0.0,
                lineDiscountTotal = 0.0,
                extraDiscountAmount = 0.0,
                totalDiscount = 0.0,
                taxableValue = 0.0,
                cgst = 0.0,
                sgst = 0.0,
                igst = 0.0,
                totalGst = 0.0,
                cessAmount = 0.0,
                additionalCharges = roundMoney(config.additionalCharges),
                loyaltyDiscount = roundMoney(config.loyaltyDiscount),
                unroundedTotal = baseTotal,
                roundOff = roundOff,
                grandTotal = grand,
                payableToParty = grand,
                rcmTaxLiability = 0.0,
                isBillOfSupply = config.isComposition && !config.isPurchase,
                isInterState = config.isInterState,
                dominantGstRate = 0
            )
        }

        val isBillOfSupply = config.isComposition && !config.isPurchase
        val taxEnabled = config.isTaxActive && !isBillOfSupply

        data class PreLine(
            val input: LineInput,
            val inclusive: Boolean,
            val effRate: Double,
            val grossBeforeDisc: Double,
            val lineDisc: Double,
            val netTaxableOrGross: Double,
            val lineGrossTotal: Double,
            val discountWeight: Double
        )

        val preLines = lines.map { line ->
            val inclusive = line.isTaxInclusive ?: config.taxInclusiveDefault
            val effRate = if (taxEnabled) max(0.0, line.gstRate) else 0.0
            val grossBefore = max(0.0, line.qty) * max(0.0, line.rate)
            val lineDisc = calculateLineDiscount(line.qty, line.rate, line.discountPercent, line.discountAmount)
            val netVal = max(0.0, grossBefore - lineDisc)
            val lineGross = if (!inclusive && effRate > 0.0) {
                netVal + (netVal * effRate / 100.0)
            } else {
                netVal
            }
            val weight = if (inclusive) lineGross else netVal
            PreLine(line, inclusive, effRate, grossBefore, lineDisc, netVal, lineGross, weight)
        }

        val paiseCap = roundMoney(preLines.sumOf { it.discountWeight })
        val originalEligibleSubtotal = preLines.sumOf { it.grossBeforeDisc }
        val extraDiscount = when {
            config.extraDiscAmt > 0.0 -> min(paiseCap, roundMoney(config.extraDiscAmt))
            config.extraDiscPct > 0.0 -> min(paiseCap, roundMoney((originalEligibleSubtotal * config.extraDiscPct) / 100.0))
            else -> 0.0
        }

        val isPostTax = config.discountType.equals("POST_TAX", ignoreCase = true)
        val allocations = if (!isPostTax && extraDiscount > 0.0) {
            allocateDiscountHamilton(preLines.map { it.discountWeight }, extraDiscount)
        } else {
            List(preLines.size) { 0.0 }
        }

        // Compute per-line taxable & raw tax
        var anyInclusive = false
        val lineTaxables = DoubleArray(preLines.size)
        val lineUnroundedTaxables = DoubleArray(preLines.size)
        val lineGrosses = DoubleArray(preLines.size)
        val lineCesses = DoubleArray(preLines.size)

        for (i in preLines.indices) {
            val pl = preLines[i]
            val netBase = max(0.0, pl.discountWeight - allocations[i])
            val effCessRate = if (taxEnabled) max(0.0, pl.input.cessRate) else 0.0
            if (pl.inclusive) {
                anyInclusive = true
                val gross = roundMoney(netBase)
                val combinedRatePct = pl.effRate + effCessRate
                val unroundedTax = if (combinedRatePct > 0.0) gross / (1.0 + combinedRatePct / 100.0) else gross
                lineGrosses[i] = gross
                lineUnroundedTaxables[i] = unroundedTax
                lineTaxables[i] = roundMoney(unroundedTax)
            } else {
                val taxable = roundMoney(netBase)
                lineUnroundedTaxables[i] = taxable
                lineTaxables[i] = taxable
                lineGrosses[i] = roundMoney(taxable * (1.0 + pl.effRate / 100.0))
            }
            lineCesses[i] = if (effCessRate > 0.0) {
                roundMoney(lineTaxables[i] * effCessRate / 100.0)
            } else 0.0
        }

        var totalTaxable = roundMoney(lineTaxables.sum())
        val totalGrossLines = roundMoney(lineGrosses.sum())
        val totalCess = roundMoney(lineCesses.sum())

        val targetCgst: Double
        val targetSgst: Double
        val targetIgst: Double

        if (!taxEnabled) {
            targetCgst = 0.0
            targetSgst = 0.0
            targetIgst = 0.0
        } else if (anyInclusive) {
            val inclusiveCessSum = roundMoney(
                preLines.indices.filter { preLines[it].inclusive }.sumOf { lineCesses[it] }
            )
            val rawTax = max(0.0, roundMoney(totalGrossLines - totalTaxable - inclusiveCessSum))
            if (config.isInterState) {
                targetIgst = rawTax
                targetCgst = 0.0
                targetSgst = 0.0
            } else {
                val rawPaise = (rawTax * 100.0).roundToLong()
                if (rawPaise % 2L == 0L) {
                    val half = (rawPaise / 2L) / 100.0
                    targetCgst = half
                    targetSgst = half
                    targetIgst = 0.0
                } else {
                    // Windows odd-paisa invariant: CGST === SGST, +0.01 goes to taxableValue so taxable + tax === gross
                    val half = ((rawPaise - 1L) / 2L) / 100.0
                    targetCgst = half
                    targetSgst = half
                    targetIgst = 0.0
                    totalTaxable = roundMoney(totalTaxable + 0.01)
                    // Attribute +0.01 to the inclusive line with largest positive fractional remainder
                    val bestIdx = preLines.indices
                        .filter { preLines[it].inclusive && preLines[it].effRate > 0.0 }
                        .maxByOrNull { lineUnroundedTaxables[it] - lineTaxables[it] } ?: 0
                    lineTaxables[bestIdx] = roundMoney(lineTaxables[bestIdx] + 0.01)
                }
            }
        } else {
            // All lines tax-exclusive: aggregate per GST slab (matching Windows reconcileInvoiceTaxes)
            val slabTaxables = linkedMapOf<Double, Double>()
            for (i in preLines.indices) {
                val r = preLines[i].effRate
                slabTaxables[r] = roundMoney((slabTaxables[r] ?: 0.0) + lineTaxables[i])
            }
            if (config.isInterState) {
                targetIgst = roundMoney(slabTaxables.entries.sumOf { (r, t) -> roundMoney(t * r / 100.0) })
                targetCgst = 0.0
                targetSgst = 0.0
            } else {
                val cgstSum = roundMoney(slabTaxables.entries.sumOf { (r, t) -> roundMoney(t * (r / 2.0) / 100.0) })
                targetCgst = cgstSum
                targetSgst = cgstSum
                targetIgst = 0.0
            }
        }

        val totalGst = roundMoney(targetCgst + targetSgst + targetIgst)

        // Distribute reconciled header tax back across lines proportionally (exact sum invariant)
        val rawLineTaxes = DoubleArray(preLines.size) { i ->
            if (taxEnabled && preLines[i].effRate > 0.0) {
                if (preLines[i].inclusive) max(0.0, roundMoney(lineGrosses[i] - lineTaxables[i]))
                else roundMoney(lineTaxables[i] * preLines[i].effRate / 100.0)
            } else 0.0
        }
        val lineCgsts = DoubleArray(preLines.size)
        val lineSgsts = DoubleArray(preLines.size)
        val lineIgsts = DoubleArray(preLines.size)

        if (taxEnabled && totalGst > 0.0) {
            if (config.isInterState) {
                val allocIgst = allocateDiscountHamilton(rawLineTaxes.toList(), targetIgst)
                for (i in preLines.indices) lineIgsts[i] = allocIgst[i]
            } else {
                val allocHalf = allocateDiscountHamilton(rawLineTaxes.toList(), targetCgst)
                for (i in preLines.indices) {
                    lineCgsts[i] = allocHalf[i]
                    lineSgsts[i] = allocHalf[i]
                }
            }
        }

        val computedLines = preLines.indices.map { i ->
            val pl = preLines[i]
            val lineTax = roundMoney(lineCgsts[i] + lineSgsts[i] + lineIgsts[i])
            val lineFinalTotal = roundMoney(lineTaxables[i] + lineTax + lineCesses[i])
            ComputedLine(
                input = pl.input,
                isTaxInclusive = pl.inclusive,
                grossBeforeDisc = roundMoney(pl.grossBeforeDisc),
                lineDiscountAmount = roundMoney(pl.lineDisc),
                extraDiscountShare = roundMoney(allocations[i]),
                taxableAmount = lineTaxables[i],
                effectiveGstRate = pl.effRate,
                cgst = lineCgsts[i],
                sgst = lineSgsts[i],
                igst = lineIgsts[i],
                cessAmount = lineCesses[i],
                totalAmount = lineFinalTotal
            )
        }

        val lineDiscountTotal = roundMoney(computedLines.sumOf { it.lineDiscountAmount })
        val totalDiscount = roundMoney(lineDiscountTotal + extraDiscount)
        val linesGrandSum = roundMoney(computedLines.sumOf { it.totalAmount })
        val grossBillTotal = roundMoney(linesGrandSum + config.additionalCharges)
        val unroundedTotal = max(
            0.0,
            roundMoney(grossBillTotal - (if (isPostTax) extraDiscount else 0.0) - config.loyaltyDiscount)
        )
        val (grandTotal, roundOff) = calculateRoundOff(
            unroundedTotal,
            config.roundOffEnabled,
            config.roundOffMethod,
            config.roundOffStep
        )

        val rcmLiability = if (config.isPurchase && config.isRcm && taxEnabled) totalGst else 0.0
        val payableToParty = if (rcmLiability > 0.0) {
            max(0.0, roundMoney(grandTotal - rcmLiability))
        } else {
            grandTotal
        }

        val dominantRate = computedLines
            .filter { it.taxableAmount > 0.0 }
            .maxByOrNull { it.taxableAmount }
            ?.effectiveGstRate?.toInt() ?: 0

        return ComputedInvoice(
            lines = computedLines,
            subtotalGross = roundMoney(originalEligibleSubtotal),
            lineDiscountTotal = lineDiscountTotal,
            extraDiscountAmount = extraDiscount,
            totalDiscount = totalDiscount,
            taxableValue = totalTaxable,
            cgst = targetCgst,
            sgst = targetSgst,
            igst = targetIgst,
            totalGst = totalGst,
            cessAmount = totalCess,
            additionalCharges = roundMoney(config.additionalCharges),
            loyaltyDiscount = roundMoney(config.loyaltyDiscount),
            unroundedTotal = unroundedTotal,
            roundOff = roundOff,
            grandTotal = grandTotal,
            payableToParty = payableToParty,
            rcmTaxLiability = rcmLiability,
            isBillOfSupply = isBillOfSupply,
            isInterState = config.isInterState,
            dominantGstRate = dominantRate
        )
    }
}
