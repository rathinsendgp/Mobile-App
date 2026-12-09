package com.example.util

import com.example.data.StockItemEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Structured product specifications extracted from an invoice line or inventory item.
 * Used by the Strict Attribute & Spec Mismatch Guard to prevent blind auto-matching
 * between conflicting variants (e.g., 9W vs 12W, 500ml vs 1L, 1kg vs 500g, 4" vs 6").
 */
data class ProductSpecs(
    val wattageW: Double? = null,
    val volumeMl: Double? = null,
    val weightGm: Double? = null,
    val lengthMm: Double? = null,
    val areaSqMm: Double? = null,
    val gridDimension: String? = null,
    val voltageV: Double? = null,
    val currentA: Double? = null,
    val capacityAh: Double? = null,
    val packCount: Int? = null,
    val apparelSize: String? = null,
    val variantTokens: Set<String> = emptySet(),
    val modelCodes: Set<String> = emptySet()
) {
    val isEmpty: Boolean
        get() = wattageW == null &&
            volumeMl == null &&
            weightGm == null &&
            lengthMm == null &&
            areaSqMm == null &&
            gridDimension == null &&
            voltageV == null &&
            currentA == null &&
            capacityAh == null &&
            packCount == null &&
            apparelSize == null &&
            variantTokens.isEmpty() &&
            modelCodes.isEmpty()
}

data class SpecConflict(
    val attribute: String,
    val billValue: String,
    val stockValue: String
) {
    fun toShortMessage(): String = "$attribute mismatch: Bill $billValue vs Stock $stockValue"
}

/**
 * 100% offline, deterministic attribute/spec extractor & comparator.
 * Product Name remains the primary match key, while conflicting specs block silent auto-matching.
 */
object ProductSpecGuard {

    private val WATT_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(k?w|watts?)\b""", RegexOption.IGNORE_CASE)
    private val VOLUME_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(ml|ltrs?|litres?|liters?|l)\b""", RegexOption.IGNORE_CASE)
    private val WEIGHT_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(kgs?|kilos?|gms?|grams?|mg|g)\b""", RegexOption.IGNORE_CASE)
    private val SQMM_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(?:sq\.?\s*mm|mm2)\b""", RegexOption.IGNORE_CASE)
    private val GRID_DIM_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*[xX×]\s*(\d+(?:\.\d+)?)(?:\s*[xX×]\s*(\d+(?:\.\d+)?))?\b""")
    private val LENGTH_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(mm|cm|mtrs?|meters?|ft|feet|inch(?:es)?|in)\b""", RegexOption.IGNORE_CASE)
    private val INCH_QUOTE_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(?:"|'')""")
    private val VOLTAGE_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(kv|volts?|v)\b""", RegexOption.IGNORE_CASE)
    private val CURRENT_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(amps?|ampere|a)\b""", RegexOption.IGNORE_CASE)
    private val CAPACITY_AH_REGEX = Regex("""\b(\d+(?:\.\d+)?)\s*(mah|ah)\b""", RegexOption.IGNORE_CASE)
    private val PACK_REGEX = Regex("""\b(?:pack\s*of\s*|pk\s*of\s*|set\s*of\s*|p)(\d{1,3})\b|\b(\d{1,3})\s*(?:pack|pkt|pcs\s*pack|s)\b""", RegexOption.IGNORE_CASE)
    private val APPAREL_SIZE_REGEX = Regex("""\b(?:size\s*[:\-]?\s*)?(xxxl|xxl|xl|xs|2xl|3xl|4xl|small|medium|large)\b""", RegexOption.IGNORE_CASE)
    private val VARIANT_WORDS = setOf(
        "pro", "max", "mini", "lite", "plus", "ultra", "heavy", "light", "deluxe", "dlx",
        "super", "premium", "eco", "regular", "classic", "gold", "silver", "matte", "gloss",
        "warm", "cool", "daylight", "white", "black", "red", "blue", "green", "yellow",
        "single", "double", "triple", "1ph", "3ph", "ac", "dc"
    )
    // Alphanumeric model/variant codes (e.g. MK-200, A15, V2, B22, E27, C16) excluding pure unit expressions
    private val MODEL_CODE_REGEX = Regex("""\b([a-z]{1,4}[-/]?\d{1,5}[a-z]?|\d{1,3}[-/][a-z]{1,4})\b""", RegexOption.IGNORE_CASE)
    private val UNIT_SUFFIXES = setOf(
        "w", "kw", "ml", "l", "ltr", "g", "gm", "gms", "kg", "kgs", "mg",
        "mm", "cm", "m", "ft", "in", "v", "kv", "a", "ah", "mah", "pcs", "pc", "nos", "pkt", "box"
    )

    fun extractSpecs(text: String): ProductSpecs {
        val raw = text.trim()
        if (raw.isEmpty()) return ProductSpecs()

        val wattageW = WATT_REGEX.find(raw)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            val u = m.groupValues[2].lowercase(Locale.US)
            if (u.startsWith("k")) v * 1000.0 else v
        }

        val volumeMl = VOLUME_REGEX.find(raw)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            val u = m.groupValues[2].lowercase(Locale.US)
            if (u == "ml") v else v * 1000.0
        }

        val weightGm = WEIGHT_REGEX.find(raw)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            val u = m.groupValues[2].lowercase(Locale.US)
            when {
                u.startsWith("kg") || u.startsWith("kilo") -> v * 1000.0
                u == "mg" -> v / 1000.0
                else -> v
            }
        }

        val areaSqMm = SQMM_REGEX.find(raw)?.groupValues?.get(1)?.toDoubleOrNull()

        val gridDimension = GRID_DIM_REGEX.find(raw)?.let { m ->
            val a = cleanDimNum(m.groupValues[1])
            val b = cleanDimNum(m.groupValues[2])
            val c = m.groupValues[3].takeIf { it.isNotBlank() }?.let { cleanDimNum(it) }
            if (c != null) "${a}x${b}x$c" else "${a}x$b"
        }

        // Only parse linear length if not already captured as sqmm
        val cleanedForLength = SQMM_REGEX.replace(raw, " ")
        val lengthMm = LENGTH_REGEX.find(cleanedForLength)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            when (m.groupValues[2].lowercase(Locale.US)) {
                "mm" -> v
                "cm" -> v * 10.0
                "m", "mtr", "mtrs", "meter", "meters" -> v * 1000.0
                "ft", "feet" -> v * 304.8
                "in", "inch", "inches" -> v * 25.4
                else -> v
            }
        } ?: INCH_QUOTE_REGEX.find(cleanedForLength)?.groupValues?.get(1)?.toDoubleOrNull()?.let { it * 25.4 }

        val voltageV = VOLTAGE_REGEX.find(raw)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            val u = m.groupValues[2].lowercase(Locale.US)
            if (u == "kv") v * 1000.0 else v
        }

        val currentA = CURRENT_REGEX.find(raw)?.groupValues?.get(1)?.toDoubleOrNull()

        val capacityAh = CAPACITY_AH_REGEX.find(raw)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
            val u = m.groupValues[2].lowercase(Locale.US)
            if (u == "mah") v / 1000.0 else v
        }

        val packCount = PACK_REGEX.find(raw)?.let { m ->
            (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
        }

        val apparelSize = APPAREL_SIZE_REGEX.find(raw)?.groupValues?.get(1)?.uppercase(Locale.US)?.let { sz ->
            when (sz) {
                "SMALL" -> "S"
                "MEDIUM" -> "M"
                "LARGE" -> "L"
                "2XL" -> "XXL"
                "3XL" -> "XXXL"
                else -> sz
            }
        }

        val words = raw.lowercase(Locale.US)
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.isNotEmpty() }
            .toSet()
        val variantTokens = words.intersect(VARIANT_WORDS)

        // Extract genuine alphanumeric model/variant codes (excluding measurement tokens)
        val modelCodes = MODEL_CODE_REGEX.findAll(raw)
            .map { it.groupValues[1].uppercase(Locale.US).replace("-", "").replace("/", "") }
            .filter { code ->
                val lettersOnly = code.replace(Regex("""\d"""), "").lowercase(Locale.US)
                val digitsOnly = code.replace(Regex("""[^0-9]"""), "")
                lettersOnly.isNotEmpty() &&
                    digitsOnly.isNotEmpty() &&
                    lettersOnly !in UNIT_SUFFIXES &&
                    !(lettersOnly == "p" && packCount != null)
            }
            .toSet()

        return ProductSpecs(
            wattageW = wattageW,
            volumeMl = volumeMl,
            weightGm = weightGm,
            lengthMm = lengthMm,
            areaSqMm = areaSqMm,
            gridDimension = gridDimension,
            voltageV = voltageV,
            currentA = currentA,
            capacityAh = capacityAh,
            packCount = packCount,
            apparelSize = apparelSize,
            variantTokens = variantTokens,
            modelCodes = modelCodes
        )
    }

    fun extractStockSpecs(stock: StockItemEntity): ProductSpecs {
        val combined = buildString {
            append(stock.name)
            if (stock.itemCode.isNotBlank()) {
                append(" ")
                append(stock.itemCode)
            }
            if (stock.brand.isNotBlank()) {
                append(" ")
                append(stock.brand)
            }
        }
        return extractSpecs(combined)
    }

    /**
     * Compares extracted specs from the scanned bill item against a candidate inventory item.
     * Returns a non-empty list of [SpecConflict] whenever any concrete attribute contradicts.
     */
    fun detectConflicts(billText: String, stock: StockItemEntity): List<SpecConflict> {
        return detectConflicts(extractSpecs(billText), extractStockSpecs(stock))
    }

    fun detectConflicts(bill: ProductSpecs, stock: ProductSpecs): List<SpecConflict> {
        val conflicts = mutableListOf<SpecConflict>()

        if (bill.wattageW != null && stock.wattageW != null && !nearlyEqual(bill.wattageW, stock.wattageW)) {
            conflicts.add(SpecConflict("Wattage", formatWatts(bill.wattageW), formatWatts(stock.wattageW)))
        }
        if (bill.volumeMl != null && stock.volumeMl != null && !nearlyEqual(bill.volumeMl, stock.volumeMl)) {
            conflicts.add(SpecConflict("Volume", formatVolume(bill.volumeMl), formatVolume(stock.volumeMl)))
        }
        if (bill.weightGm != null && stock.weightGm != null && !nearlyEqual(bill.weightGm, stock.weightGm)) {
            conflicts.add(SpecConflict("Weight", formatWeight(bill.weightGm), formatWeight(stock.weightGm)))
        }
        if (bill.areaSqMm != null && stock.areaSqMm != null && !nearlyEqual(bill.areaSqMm, stock.areaSqMm)) {
            conflicts.add(SpecConflict("Wire/Gauge", "${cleanNum(bill.areaSqMm)} sqmm", "${cleanNum(stock.areaSqMm)} sqmm"))
        }
        if (bill.gridDimension != null && stock.gridDimension != null && bill.gridDimension != stock.gridDimension) {
            conflicts.add(SpecConflict("Dimensions", bill.gridDimension, stock.gridDimension))
        }
        if (bill.lengthMm != null && stock.lengthMm != null && !nearlyEqual(bill.lengthMm, stock.lengthMm)) {
            conflicts.add(SpecConflict("Size/Length", formatLength(bill.lengthMm), formatLength(stock.lengthMm)))
        }
        if (bill.voltageV != null && stock.voltageV != null && !nearlyEqual(bill.voltageV, stock.voltageV)) {
            conflicts.add(SpecConflict("Voltage", "${cleanNum(bill.voltageV)}V", "${cleanNum(stock.voltageV)}V"))
        }
        if (bill.currentA != null && stock.currentA != null && !nearlyEqual(bill.currentA, stock.currentA)) {
            conflicts.add(SpecConflict("Current", "${cleanNum(bill.currentA)}A", "${cleanNum(stock.currentA)}A"))
        }
        if (bill.capacityAh != null && stock.capacityAh != null && !nearlyEqual(bill.capacityAh, stock.capacityAh)) {
            conflicts.add(SpecConflict("Capacity", "${cleanNum(bill.capacityAh)}Ah", "${cleanNum(stock.capacityAh)}Ah"))
        }
        if (bill.packCount != null && stock.packCount != null && bill.packCount != stock.packCount) {
            conflicts.add(SpecConflict("Pack Size", "Pack of ${bill.packCount}", "Pack of ${stock.packCount}"))
        }
        if (bill.apparelSize != null && stock.apparelSize != null && bill.apparelSize != stock.apparelSize) {
            conflicts.add(SpecConflict("Size", bill.apparelSize, stock.apparelSize))
        }

        // Model/variant code conflict: both specify explicit alphanumeric model codes with zero overlap
        if (bill.modelCodes.isNotEmpty() && stock.modelCodes.isNotEmpty() &&
            bill.modelCodes.intersect(stock.modelCodes).isEmpty()
        ) {
            conflicts.add(
                SpecConflict(
                    "Model/Code",
                    bill.modelCodes.joinToString("/"),
                    stock.modelCodes.joinToString("/")
                )
            )
        }

        // Mutually exclusive tier/color/phase variant conflict (e.g. "Warm" vs "Cool", "Pro" vs "Lite", "1Ph" vs "3Ph")
        val exclusiveGroups = listOf(
            setOf("warm", "cool", "daylight"),
            setOf("pro", "lite", "mini", "max", "ultra"),
            setOf("heavy", "light", "eco"),
            setOf("matte", "gloss"),
            setOf("white", "black", "red", "blue", "green", "yellow"),
            setOf("single", "double", "triple"),
            setOf("1ph", "3ph"),
            setOf("ac", "dc")
        )
        for (group in exclusiveGroups) {
            val billSet = bill.variantTokens.intersect(group)
            val stockSet = stock.variantTokens.intersect(group)
            if (billSet.isNotEmpty() && stockSet.isNotEmpty() && billSet.intersect(stockSet).isEmpty()) {
                conflicts.add(
                    SpecConflict(
                        "Variant",
                        billSet.joinToString("/").replaceFirstChar { it.uppercase(Locale.US) },
                        stockSet.joinToString("/").replaceFirstChar { it.uppercase(Locale.US) }
                    )
                )
            }
        }

        return conflicts
    }

    /**
     * Bonus score when specs explicitly agree between scanned bill text and inventory stock item.
     */
    fun specAgreementBonus(billText: String, stock: StockItemEntity): Double {
        val bill = extractSpecs(billText)
        if (bill.isEmpty) return 0.0
        val st = extractStockSpecs(stock)
        var agreements = 0
        if (bill.wattageW != null && st.wattageW != null && nearlyEqual(bill.wattageW, st.wattageW)) agreements++
        if (bill.volumeMl != null && st.volumeMl != null && nearlyEqual(bill.volumeMl, st.volumeMl)) agreements++
        if (bill.weightGm != null && st.weightGm != null && nearlyEqual(bill.weightGm, st.weightGm)) agreements++
        if (bill.lengthMm != null && st.lengthMm != null && nearlyEqual(bill.lengthMm, st.lengthMm)) agreements++
        if (bill.areaSqMm != null && st.areaSqMm != null && nearlyEqual(bill.areaSqMm, st.areaSqMm)) agreements++
        if (bill.gridDimension != null && st.gridDimension != null && bill.gridDimension == st.gridDimension) agreements++
        if (bill.voltageV != null && st.voltageV != null && nearlyEqual(bill.voltageV, st.voltageV)) agreements++
        if (bill.currentA != null && st.currentA != null && nearlyEqual(bill.currentA, st.currentA)) agreements++
        if (bill.modelCodes.isNotEmpty() && bill.modelCodes.intersect(st.modelCodes).isNotEmpty()) agreements++
        return (agreements * 0.06).coerceAtMost(0.14)
    }

    private fun nearlyEqual(a: Double, b: Double): Boolean {
        return abs(a - b) / max(max(abs(a), abs(b)), 1.0) <= 0.015
    }

    private fun cleanDimNum(raw: String): String {
        val v = raw.toDoubleOrNull() ?: return raw
        return cleanNum(v)
    }

    private fun cleanNum(v: Double): String {
        return if (abs(v - v.toInt()) < 0.005) v.toInt().toString() else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    }

    private fun formatWatts(w: Double): String = if (w >= 1000.0 && w % 100.0 == 0.0) "${cleanNum(w / 1000.0)}kW" else "${cleanNum(w)}W"

    private fun formatVolume(ml: Double): String = if (ml >= 1000.0) "${cleanNum(ml / 1000.0)}L" else "${cleanNum(ml)}ml"

    private fun formatWeight(g: Double): String = if (g >= 1000.0) "${cleanNum(g / 1000.0)}kg" else "${cleanNum(g)}g"

    private fun formatLength(mm: Double): String {
        val inches = mm / 25.4
        return if (abs(inches - Math.round(inches)) < 0.02 && inches >= 1.0 && inches <= 100.0) {
            "${Math.round(inches)}\""
        } else if (mm >= 1000.0) {
            "${cleanNum(mm / 1000.0)}m"
        } else {
            "${cleanNum(mm)}mm"
        }
    }
}
