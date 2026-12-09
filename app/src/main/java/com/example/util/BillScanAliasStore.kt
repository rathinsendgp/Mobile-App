package com.example.util

import android.content.Context
import com.example.data.StockItemEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class LearnedAliasEntry(
    val normalizedAlias: String,
    val rawAlias: String,
    val stockItemId: Long,
    val stockItemName: String,
    val updatedAt: Long,
    val supplierKey: String = "",
    val supplierName: String = "",
    val preferredUnit: String = "",
    val preferredGstPercent: Int? = null,
    val preferredDiscountPercent: Double? = null,
    val hitCount: Int = 1
) {
    val ruleId: String
        get() = "${supplierKey.ifBlank { "*" }}|$normalizedAlias"

    val isSupplierSpecific: Boolean
        get() = supplierKey.isNotBlank()
}

data class SupplierParsingHint(
    val supplierKey: String,
    val supplierName: String,
    val defaultGstPercent: Int? = null,
    val prefersTaxInclusive: Boolean = false,
    val correctionCount: Int = 0,
    val updatedAt: Long = 0L
)

data class FirmLearningBundle(
    val firmKey: String,
    val aliases: Map<String, LearnedAliasEntry> = emptyMap(),
    val supplierHints: Map<String, SupplierParsingHint> = emptyMap()
)

data class LearnedAliasLookupResult(
    val stockItem: StockItemEntity,
    val isExactAlias: Boolean,
    val isSupplierSpecific: Boolean,
    val confidence: Double,
    val matchedAliasText: String,
    val entry: LearnedAliasEntry
)

data class ImportRulesResult(
    val success: Boolean,
    val importedAliases: Int = 0,
    val importedHints: Int = 0,
    val errorMessage: String? = null
)

/**
 * 100% Local, On-Device Per-Firm & Per-Supplier Self-Learning Memory for the Offline Bill Scanner.
 * Stores:
 * - Learned product name aliases (supplier-specific + firm-wide) along with corrected Unit / GST % / Discount %
 * - Supplier-specific parsing hints (dominant GST slab, tax mode preferences)
 * - JSON export/import and individual rule inspection/deletion with zero cloud/network usage.
 */
object BillScanAliasStore {

    private const val PREFS_NAME = "buildxgst_bill_scan_aliases_v1"
    private const val MAX_ALIASES_PER_FIRM = 800
    private const val MAX_HINTS_PER_FIRM = 200
    private const val SCHEMA_VERSION = 2

    private fun legacyPrefKey(firmKey: String): String {
        val clean = firmKey.trim().ifBlank { "local_0" }
        return "aliases_$clean"
    }

    private fun v2PrefKey(firmKey: String): String {
        val clean = firmKey.trim().ifBlank { "local_0" }
        return "rules_v2_$clean"
    }

    fun normalizeAliasKey(rawText: String): String {
        return rawText.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun normalizeSupplierKey(partyId: Long?, partyName: String?): String {
        if (partyId != null && partyId > 0L) return "party_$partyId"
        val normName = normalizeAliasKey(partyName.orEmpty())
        return if (normName.length >= 2) "name_$normName" else ""
    }

    fun loadBundle(context: Context, firmKey: String): FirmLearningBundle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawV2 = prefs.getString(v2PrefKey(firmKey), null)
        if (!rawV2.isNullOrBlank()) {
            return parseBundleJson(rawV2, firmKey)
        }
        // Seamless migration from v1 firm-wide aliases if present
        val rawLegacy = prefs.getString(legacyPrefKey(firmKey), null) ?: return FirmLearningBundle(firmKey)
        val legacyAliases = parseLegacyAliases(rawLegacy)
        return FirmLearningBundle(firmKey = firmKey, aliases = legacyAliases)
    }

    fun loadAliases(context: Context, firmKey: String): Map<String, LearnedAliasEntry> {
        return loadBundle(context, firmKey).aliases
    }

    fun getSupplierHint(context: Context, firmKey: String, supplierKey: String): SupplierParsingHint? {
        if (supplierKey.isBlank()) return null
        return loadBundle(context, firmKey).supplierHints[supplierKey]
    }

    fun learnAlias(
        context: Context,
        firmKey: String,
        detectedBillText: String,
        stockItem: StockItemEntity
    ): Boolean {
        return learnCorrection(
            context = context,
            firmKey = firmKey,
            supplierKey = "",
            supplierName = "",
            detectedBillText = detectedBillText,
            stockItem = stockItem
        )
    }

    /**
     * Records a user mapping or field correction (Product match, Unit, GST %, Discount %)
     * locally for the active firm and (when selected) specific supplier/party.
     */
    fun learnCorrection(
        context: Context,
        firmKey: String,
        supplierKey: String,
        supplierName: String,
        detectedBillText: String,
        stockItem: StockItemEntity,
        correctedUnit: String = "",
        correctedGstPercent: Int? = null,
        correctedDiscountPercent: Double? = null,
        taxInclusiveHint: Boolean? = null
    ): Boolean {
        val normKey = normalizeAliasKey(detectedBillText)
        if (normKey.length < 2) return false

        val bundle = loadBundle(context, firmKey)
        val updatedAliases = bundle.aliases.toMutableMap()
        val updatedHints = bundle.supplierHints.toMutableMap()
        val now = System.currentTimeMillis()
        val cleanRaw = detectedBillText.trim()
        val cleanUnit = correctedUnit.trim().uppercase(Locale.US)

        fun upsertRule(scopeSupplierKey: String, scopeSupplierName: String) {
            val id = "${scopeSupplierKey.ifBlank { "*" }}|$normKey"
            val prev = updatedAliases[id]
            val sameTarget = prev != null && (
                prev.stockItemId == stockItem.id ||
                    prev.stockItemName.equals(stockItem.name, ignoreCase = true)
                )
            updatedAliases[id] = LearnedAliasEntry(
                normalizedAlias = normKey,
                rawAlias = cleanRaw,
                stockItemId = stockItem.id,
                stockItemName = stockItem.name,
                updatedAt = now,
                supplierKey = scopeSupplierKey,
                supplierName = scopeSupplierName,
                preferredUnit = cleanUnit.ifBlank { if (sameTarget) prev.preferredUnit else "" },
                preferredGstPercent = correctedGstPercent ?: (if (sameTarget) prev.preferredGstPercent else null),
                preferredDiscountPercent = correctedDiscountPercent ?: (if (sameTarget) prev.preferredDiscountPercent else null),
                hitCount = if (sameTarget) prev.hitCount + 1 else 1
            )
        }

        // Always store supplier-specific rule when a party/supplier is active
        if (supplierKey.isNotBlank()) {
            upsertRule(supplierKey, supplierName.trim())
            val prevHint = updatedHints[supplierKey]
            updatedHints[supplierKey] = SupplierParsingHint(
                supplierKey = supplierKey,
                supplierName = supplierName.trim().ifBlank { prevHint?.supplierName.orEmpty() },
                defaultGstPercent = correctedGstPercent ?: prevHint?.defaultGstPercent,
                prefersTaxInclusive = taxInclusiveHint ?: prevHint?.prefersTaxInclusive ?: false,
                correctionCount = (prevHint?.correctionCount ?: 0) + 1,
                updatedAt = now
            )
        }

        // Also store firm-wide rule so scans before selecting a party still benefit
        upsertRule("", "")

        saveBundle(context, FirmLearningBundle(firmKey, updatedAliases, updatedHints))
        return true
    }

    fun deleteAlias(context: Context, firmKey: String, ruleId: String): Boolean {
        val bundle = loadBundle(context, firmKey)
        if (!bundle.aliases.containsKey(ruleId)) return false
        val nextAliases = bundle.aliases.toMutableMap().apply { remove(ruleId) }
        saveBundle(context, bundle.copy(aliases = nextAliases))
        return true
    }

    fun getAliasCount(context: Context, firmKey: String): Int {
        return loadBundle(context, firmKey).aliases.size
    }

    fun clearAliases(context: Context, firmKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(v2PrefKey(firmKey))
            .remove(legacyPrefKey(firmKey))
            .apply()
    }

    fun exportRulesJson(context: Context, firmKey: String): String {
        val bundle = loadBundle(context, firmKey)
        return serializeBundleJson(bundle, pretty = true)
    }

    fun importRulesJson(
        context: Context,
        firmKey: String,
        jsonText: String,
        replaceExisting: Boolean = false
    ): ImportRulesResult {
        return runCatching {
            val trimmedText = jsonText.trim()
            if (trimmedText.isEmpty()) {
                return ImportRulesResult(success = false, errorMessage = "Selected file is empty")
            }
            val parsed = parseBundleJson(trimmedText, firmKey)
            if (parsed.aliases.isEmpty() && parsed.supplierHints.isEmpty()) {
                return ImportRulesResult(
                    success = false,
                    errorMessage = "No valid alias rules found in JSON file"
                )
            }
            val current = if (replaceExisting) {
                FirmLearningBundle(firmKey)
            } else {
                loadBundle(context, firmKey)
            }
            val mergedAliases = current.aliases.toMutableMap()
            parsed.aliases.forEach { (id, entry) ->
                val existing = mergedAliases[id]
                if (existing == null || entry.updatedAt >= existing.updatedAt) {
                    mergedAliases[id] = entry
                }
            }
            val mergedHints = current.supplierHints.toMutableMap()
            parsed.supplierHints.forEach { (sKey, hint) ->
                val existing = mergedHints[sKey]
                if (existing == null || hint.updatedAt >= existing.updatedAt) {
                    mergedHints[sKey] = hint
                }
            }
            saveBundle(context, FirmLearningBundle(firmKey, mergedAliases, mergedHints))
            ImportRulesResult(
                success = true,
                importedAliases = parsed.aliases.size,
                importedHints = parsed.supplierHints.size
            )
        }.getOrElse { err ->
            ImportRulesResult(
                success = false,
                errorMessage = "Invalid rules file: ${err.message ?: "Parse error"}"
            )
        }
    }

    /**
     * Looks up a learned alias with strict priority:
     * 1) Supplier-specific exact alias
     * 2) Firm-wide exact alias
     * 3) Supplier-specific fuzzy alias (>= 0.74 similarity, blocked if specs conflict!)
     * 4) Firm-wide fuzzy alias (>= 0.74 similarity, blocked if specs conflict!)
     */
    fun findLearnedMatch(
        detectedBillText: String,
        aliases: Map<String, LearnedAliasEntry>,
        stockItems: List<StockItemEntity>,
        supplierKey: String = ""
    ): LearnedAliasLookupResult? {
        if (aliases.isEmpty() || stockItems.isEmpty()) return null
        val normQuery = normalizeAliasKey(detectedBillText)
        if (normQuery.length < 2) return null

        val activeStock = stockItems.filter { !it.isDeleted }
        if (activeStock.isEmpty()) return null

        fun resolveStock(entry: LearnedAliasEntry): StockItemEntity? {
            return activeStock.firstOrNull { it.id == entry.stockItemId }
                ?: activeStock.firstOrNull { it.name.equals(entry.stockItemName, ignoreCase = true) }
        }

        val supplierAliases = if (supplierKey.isNotBlank()) {
            aliases.values.filter { it.supplierKey == supplierKey }
        } else {
            emptyList()
        }
        val firmAliases = aliases.values.filter { it.supplierKey.isBlank() }

        // 1. Supplier-specific exact normalized alias match
        supplierAliases.firstOrNull { it.normalizedAlias == normQuery }?.let { exactEntry ->
            resolveStock(exactEntry)?.let { stock ->
                return LearnedAliasLookupResult(
                    stockItem = stock,
                    isExactAlias = true,
                    isSupplierSpecific = true,
                    confidence = 1.0,
                    matchedAliasText = exactEntry.rawAlias,
                    entry = exactEntry
                )
            }
        }

        // 2. Firm-wide exact normalized alias match
        firmAliases.firstOrNull { it.normalizedAlias == normQuery }?.let { exactEntry ->
            resolveStock(exactEntry)?.let { stock ->
                return LearnedAliasLookupResult(
                    stockItem = stock,
                    isExactAlias = true,
                    isSupplierSpecific = false,
                    confidence = 0.99,
                    matchedAliasText = exactEntry.rawAlias,
                    entry = exactEntry
                )
            }
        }

        // 3. Supplier-specific fuzzy alias match (strictly rejects conflicting specs!)
        findBestFuzzyAlias(detectedBillText, normQuery, supplierAliases, ::resolveStock, isSupplierScope = true)?.let {
            return it
        }

        // 4. Firm-wide fuzzy alias match (strictly rejects conflicting specs!)
        return findBestFuzzyAlias(detectedBillText, normQuery, firmAliases, ::resolveStock, isSupplierScope = false)
    }

    private fun findBestFuzzyAlias(
        rawBillText: String,
        normQuery: String,
        pool: List<LearnedAliasEntry>,
        resolveStock: (LearnedAliasEntry) -> StockItemEntity?,
        isSupplierScope: Boolean
    ): LearnedAliasLookupResult? {
        if (pool.isEmpty()) return null
        var bestEntry: LearnedAliasEntry? = null
        var bestStock: StockItemEntity? = null
        var bestScore = 0.0

        for (entry in pool) {
            val sim = aliasSimilarity(normQuery, entry.normalizedAlias)
            if (sim > bestScore) {
                val stock = resolveStock(entry) ?: continue
                // Never allow a fuzzy alias to cross-match conflicting specs (e.g., 9W vs 12W or 500ml vs 1L)
                if (ProductSpecGuard.detectConflicts(rawBillText, stock).isNotEmpty()) continue
                bestScore = sim
                bestEntry = entry
                bestStock = stock
            }
        }

        return if (bestEntry != null && bestStock != null && bestScore >= 0.74) {
            val baseConfidence = if (isSupplierScope) 0.90 else 0.86
            LearnedAliasLookupResult(
                stockItem = bestStock,
                isExactAlias = false,
                isSupplierSpecific = isSupplierScope,
                confidence = (baseConfidence + (bestScore - 0.74) * 0.35).coerceIn(baseConfidence, 0.98),
                matchedAliasText = bestEntry.rawAlias,
                entry = bestEntry
            )
        } else {
            null
        }
    }

    private fun saveBundle(context: Context, bundle: FirmLearningBundle) {
        val trimmedAliases = if (bundle.aliases.size > MAX_ALIASES_PER_FIRM) {
            bundle.aliases.values
                .sortedByDescending { it.updatedAt }
                .take(MAX_ALIASES_PER_FIRM)
                .associateBy { it.ruleId }
        } else {
            bundle.aliases
        }
        val trimmedHints = if (bundle.supplierHints.size > MAX_HINTS_PER_FIRM) {
            bundle.supplierHints.values
                .sortedByDescending { it.updatedAt }
                .take(MAX_HINTS_PER_FIRM)
                .associateBy { it.supplierKey }
        } else {
            bundle.supplierHints
        }
        val json = serializeBundleJson(
            bundle.copy(aliases = trimmedAliases, supplierHints = trimmedHints),
            pretty = false
        )
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(v2PrefKey(bundle.firmKey), json).apply()
    }

    internal fun serializeBundleJson(bundle: FirmLearningBundle, pretty: Boolean): String {
        val root = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("firmKey", bundle.firmKey)
            put("exportedAt", System.currentTimeMillis())
        }
        val aliasArr = JSONArray()
        bundle.aliases.values.sortedByDescending { it.updatedAt }.forEach { entry ->
            aliasArr.put(
                JSONObject().apply {
                    put("normalizedAlias", entry.normalizedAlias)
                    put("rawAlias", entry.rawAlias)
                    put("stockItemId", entry.stockItemId)
                    put("stockItemName", entry.stockItemName)
                    put("updatedAt", entry.updatedAt)
                    put("supplierKey", entry.supplierKey)
                    put("supplierName", entry.supplierName)
                    put("preferredUnit", entry.preferredUnit)
                    if (entry.preferredGstPercent != null) {
                        put("preferredGstPercent", entry.preferredGstPercent)
                    }
                    if (entry.preferredDiscountPercent != null) {
                        put("preferredDiscountPercent", entry.preferredDiscountPercent)
                    }
                    put("hitCount", entry.hitCount)
                }
            )
        }
        root.put("aliases", aliasArr)

        val hintsArr = JSONArray()
        bundle.supplierHints.values.sortedByDescending { it.updatedAt }.forEach { hint ->
            hintsArr.put(
                JSONObject().apply {
                    put("supplierKey", hint.supplierKey)
                    put("supplierName", hint.supplierName)
                    if (hint.defaultGstPercent != null) {
                        put("defaultGstPercent", hint.defaultGstPercent)
                    }
                    put("prefersTaxInclusive", hint.prefersTaxInclusive)
                    put("correctionCount", hint.correctionCount)
                    put("updatedAt", hint.updatedAt)
                }
            )
        }
        root.put("supplierHints", hintsArr)
        return if (pretty) root.toString(2) else root.toString()
    }

    internal fun parseBundleJson(rawJson: String, firmKey: String): FirmLearningBundle {
        val root = JSONObject(rawJson)
        val aliases = linkedMapOf<String, LearnedAliasEntry>()
        val hints = linkedMapOf<String, SupplierParsingHint>()

        val aliasArr = root.optJSONArray("aliases")
        if (aliasArr != null) {
            for (i in 0 until aliasArr.length()) {
                val obj = aliasArr.optJSONObject(i) ?: continue
                val normAlias = normalizeAliasKey(
                    obj.optString("normalizedAlias", obj.optString("rawAlias", ""))
                )
                val stockId = obj.optLong("stockItemId", 0L)
                val stockName = obj.optString("stockItemName", "").trim()
                if (normAlias.length >= 2 && (stockId > 0L || stockName.isNotEmpty())) {
                    val entry = LearnedAliasEntry(
                        normalizedAlias = normAlias,
                        rawAlias = obj.optString("rawAlias", normAlias),
                        stockItemId = stockId,
                        stockItemName = stockName,
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        supplierKey = obj.optString("supplierKey", ""),
                        supplierName = obj.optString("supplierName", ""),
                        preferredUnit = obj.optString("preferredUnit", ""),
                        preferredGstPercent = if (obj.has("preferredGstPercent")) obj.optInt("preferredGstPercent") else null,
                        preferredDiscountPercent = if (obj.has("preferredDiscountPercent")) obj.optDouble("preferredDiscountPercent") else null,
                        hitCount = obj.optInt("hitCount", 1).coerceAtLeast(1)
                    )
                    aliases[entry.ruleId] = entry
                }
            }
        } else {
            // Support importing legacy v1 key-value JSON format too
            aliases.putAll(parseLegacyAliases(rawJson))
        }

        val hintsArr = root.optJSONArray("supplierHints")
        if (hintsArr != null) {
            for (i in 0 until hintsArr.length()) {
                val obj = hintsArr.optJSONObject(i) ?: continue
                val sKey = obj.optString("supplierKey", "").trim()
                if (sKey.isNotEmpty()) {
                    hints[sKey] = SupplierParsingHint(
                        supplierKey = sKey,
                        supplierName = obj.optString("supplierName", ""),
                        defaultGstPercent = if (obj.has("defaultGstPercent")) obj.optInt("defaultGstPercent") else null,
                        prefersTaxInclusive = obj.optBoolean("prefersTaxInclusive", false),
                        correctionCount = obj.optInt("correctionCount", 1),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                }
            }
        }

        return FirmLearningBundle(firmKey = firmKey, aliases = aliases, supplierHints = hints)
    }

    private fun parseLegacyAliases(rawJson: String): Map<String, LearnedAliasEntry> {
        return runCatching {
            val root = JSONObject(rawJson)
            val result = linkedMapOf<String, LearnedAliasEntry>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val stockId = obj.optLong("stockItemId", 0L)
                val stockName = obj.optString("stockItemName", "").trim()
                val normKey = normalizeAliasKey(key)
                if (normKey.length >= 2 && (stockId > 0L || stockName.isNotEmpty())) {
                    val entry = LearnedAliasEntry(
                        normalizedAlias = normKey,
                        rawAlias = obj.optString("rawAlias", key),
                        stockItemId = stockId,
                        stockItemName = stockName,
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                    result[entry.ruleId] = entry
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun aliasSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) return 0.0

        val aTokens = a.split(" ").filter { it.isNotEmpty() }.toSet()
        val bTokens = b.split(" ").filter { it.isNotEmpty() }.toSet()
        val tokenJaccard = if (aTokens.isNotEmpty() && bTokens.isNotEmpty()) {
            aTokens.intersect(bTokens).size.toDouble() / aTokens.union(bTokens).size.toDouble()
        } else 0.0

        val aBigrams = (0 until a.length - 1).map { a.substring(it, it + 2) }.toSet()
        val bBigrams = (0 until b.length - 1).map { b.substring(it, it + 2) }.toSet()
        val dice = (2.0 * aBigrams.intersect(bBigrams).size) / (aBigrams.size + bBigrams.size).toDouble()

        val editSim = 1.0 - (levenshtein(a, b).toDouble() / max(a.length, b.length).toDouble())
        return max(dice * 0.55 + editSim * 0.45, tokenJaccard * 0.50 + dice * 0.50)
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }
}
