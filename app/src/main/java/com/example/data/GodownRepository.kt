package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

data class GodownReportColumn(
    val key: String,
    val label: String,
    val alignRight: Boolean = false
)

data class GodownReportFilterState(
    val godownId: String = "ALL",
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val category: String = "ALL",
    val startDate: String = "",
    val endDate: String = "",
    val stockStatus: String = "ALL",
    val searchQuery: String = "",
    val godownType: String = "ALL",
    val codeOrDocQuery: String = ""
)

data class GodownReportOutput(
    val reportId: String,
    val title: String,
    val columns: List<GodownReportColumn>,
    val rows: List<Map<String, String>>,
    val totals: Map<String, Double>
)

data class GodownAllocationSuggestionResult(
    val allocations: List<GodownAllocationEntry>,
    val shortfall: Double,
    val mode: String
)

data class TransferReceiveLineRequest(
    val serverItemId: String,
    val itemId: Long = 0L,
    val receiveQty: Double,
    val damagedQty: Double = 0.0,
    val serialNumbers: List<String> = emptyList()
)

data class ReconciliationLineInput(
    val itemId: Long,
    val serverItemId: String = "",
    val physicalQty: Double,
    val unitCost: Double = 0.0,
    val remarks: String = ""
)

data class OpeningStockImportRow(
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val itemCode: String = "",
    val godownId: String = "",
    val godownCode: String = "",
    val openingQty: Double = 0.0,
    val rawQtyText: String? = null,
    val rowNumber: Int = 0,
    val unitCost: Double = 0.0,
    val rawCostText: String? = null,
    val minStockAlert: Double? = null,
    val reorderLevel: Double? = null
)

data class OpeningStockImportResult(
    val importedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val errors: List<String> = emptyList(),
    val skippedDetails: List<String> = emptyList()
)

data class TransferVoucherDraftLine(
    val itemId: Long,
    val qtyInput: String
)

data class TransferVoucherValidationResult(
    val valid: Boolean,
    val error: String? = null,
    val lineErrors: Map<Long, String> = emptyMap()
)

data class TransferEntryTableRow(
    val rowKey: String,
    val itemId: Long = 0L,
    val searchQuery: String = "",
    val qtyInput: String = ""
)

data class RowAssignResult(
    val rows: List<TransferEntryTableRow>,
    val mergedIntoRowNumber: Int? = null,
    val message: String? = null
)

data class BulkAddVoucherLinesResult(
    val addedCount: Int,
    val skippedDuplicates: Int,
    val skippedOutOfStock: Int,
    val lines: List<TransferVoucherDraftLine>
)

object StockTransferVoucherHelpers {
    fun resolveItemCategory(item: StockItemEntity, categoryOverrides: Map<Long, String> = emptyMap()): String {
        val ov = categoryOverrides[item.id]?.trim().orEmpty()
        if (ov.isNotEmpty()) return ov
        return item.category.trim()
    }

    fun collectAvailableCategories(
        items: List<StockItemEntity>,
        categoryOverrides: Map<Long, String> = emptyMap()
    ): List<String> {
        val seen = linkedMapOf<String, String>()
        for ((_, rawOv) in categoryOverrides) {
            val clean = rawOv.trim()
            if (clean.isEmpty() || clean.equals("ALL", ignoreCase = true)) continue
            val key = clean.lowercase()
            if (!seen.containsKey(key)) seen[key] = clean
        }
        for (item in items) {
            if (item.isDeleted || !item.isActive || item.isService) continue
            val cat = resolveItemCategory(item, categoryOverrides)
            if (cat.isEmpty()) continue
            val key = cat.lowercase()
            if (!seen.containsKey(key)) seen[key] = cat
        }
        return seen.values.sortedBy { it.lowercase() }
    }

    fun buildSourceAvailMap(
        items: List<StockItemEntity>,
        godownStock: List<ProductGodownStockEntity>,
        fromGodownId: String
    ): Map<Long, Double> {
        if (fromGodownId.isBlank()) return emptyMap()
        val byItemId = hashMapOf<Long, ProductGodownStockEntity>()
        val byServerId = hashMapOf<String, ProductGodownStockEntity>()
        for (s in godownStock) {
            if (s.isDeleted || s.godownId != fromGodownId) continue
            if (s.itemId > 0L) byItemId[s.itemId] = s
            if (s.serverItemId.isNotBlank()) byServerId[s.serverItemId] = s
        }
        val result = hashMapOf<Long, Double>()
        for (item in items) {
            val serverKey = item.serverId?.takeIf { it.isNotBlank() } ?: "local_item_${item.id}"
            val row = byItemId[item.id] ?: byServerId[serverKey] ?: byServerId["local_item_${item.id}"]
            val avail = if (row != null) kotlin.math.round((row.onHandQty - row.reservedQty) * 1000.0) / 1000.0 else 0.0
            result[item.id] = avail
        }
        return result
    }

    fun filterTransferProducts(
        items: List<StockItemEntity>,
        query: String,
        selectedCategory: String = "ALL",
        categoryOverrides: Map<Long, String> = emptyMap()
    ): List<StockItemEntity> {
        val q = query.trim().lowercase()
        val catFilter = selectedCategory.trim()
        val filterByCategory = catFilter.isNotEmpty() && !catFilter.equals("ALL", ignoreCase = true)
        return items
            .filter { item ->
                !item.isDeleted && item.isActive && !item.isService &&
                    (!filterByCategory || resolveItemCategory(item, categoryOverrides).equals(catFilter, ignoreCase = true)) &&
                    (
                        q.isEmpty() ||
                            item.name.lowercase().contains(q) ||
                            item.itemCode.lowercase().contains(q) ||
                            item.barcode.lowercase().contains(q)
                        )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun resolveSourceAvailableQty(
        item: StockItemEntity,
        godownStock: List<ProductGodownStockEntity>,
        fromGodownId: String
    ): Double {
        if (fromGodownId.isBlank()) return 0.0
        val serverKey = item.serverId?.takeIf { it.isNotBlank() } ?: "local_item_${item.id}"
        val row = godownStock.firstOrNull { s ->
            !s.isDeleted &&
                s.godownId == fromGodownId &&
                ((s.itemId > 0L && s.itemId == item.id) ||
                    (s.serverItemId.isNotBlank() && s.serverItemId == serverKey) ||
                    s.serverItemId.removePrefix("local_item_").toLongOrNull() == item.id)
        } ?: return 0.0
        return kotlin.math.round((row.onHandQty - row.reservedQty) * 1000.0) / 1000.0
    }

    fun addProductToVoucherLines(
        lines: List<TransferVoucherDraftLine>,
        product: StockItemEntity,
        godownStock: List<ProductGodownStockEntity>,
        fromGodownId: String,
        availOverride: Double? = null
    ): Triple<Boolean, List<TransferVoucherDraftLine>, String?> {
        if (lines.any { it.itemId == product.id }) {
            return Triple(false, lines, "\"${product.name}\" is already added to this voucher.")
        }
        val avail = availOverride ?: resolveSourceAvailableQty(product, godownStock, fromGodownId)
        val defaultQty = if (avail > 0.0 && avail < 1.0) avail.toString() else "1"
        return Triple(true, lines + TransferVoucherDraftLine(product.id, defaultQty), null)
    }

    fun addMultipleProductsToVoucherLines(
        lines: List<TransferVoucherDraftLine>,
        products: List<StockItemEntity>,
        sourceAvailMap: Map<Long, Double>
    ): BulkAddVoucherLinesResult {
        val existingIds = lines.map { it.itemId }.toHashSet()
        val appended = mutableListOf<TransferVoucherDraftLine>()
        var skippedDuplicates = 0
        var skippedOutOfStock = 0
        for (product in products) {
            if (!existingIds.add(product.id)) {
                skippedDuplicates++
                continue
            }
            val avail = sourceAvailMap[product.id] ?: 0.0
            if (avail <= 0.0001) {
                skippedOutOfStock++
                existingIds.remove(product.id)
                continue
            }
            val defaultQty = if (avail < 1.0) avail.toString() else "1"
            appended.add(TransferVoucherDraftLine(product.id, defaultQty))
        }
        return BulkAddVoucherLinesResult(
            addedCount = appended.size,
            skippedDuplicates = skippedDuplicates,
            skippedOutOfStock = skippedOutOfStock,
            lines = if (appended.isEmpty()) lines else lines + appended
        )
    }

    fun validateTransferVoucher(
        fromGodownId: String,
        toGodownId: String,
        lines: List<TransferVoucherDraftLine>,
        godownStock: List<ProductGodownStockEntity>,
        itemsById: Map<Long, StockItemEntity>,
        sourceAvailMapOverride: Map<Long, Double>? = null
    ): TransferVoucherValidationResult {
        val lineErrors = mutableMapOf<Long, String>()
        if (fromGodownId.isBlank() || toGodownId.isBlank()) {
            return TransferVoucherValidationResult(false, "Both Source and Destination Godowns are required.")
        }
        if (fromGodownId == toGodownId) {
            return TransferVoucherValidationResult(false, "Source and Destination Godown cannot be the same.")
        }
        if (lines.isEmpty()) {
            return TransferVoucherValidationResult(false, "Search and add at least one product to transfer.")
        }
        val availMap = sourceAvailMapOverride ?: buildSourceAvailMap(itemsById.values.toList(), godownStock, fromGodownId)
        val seen = mutableSetOf<Long>()
        var firstError: String? = null
        for (line in lines) {
            if (!seen.add(line.itemId)) {
                val msg = "Duplicate product row."
                lineErrors[line.itemId] = msg
                if (firstError == null) firstError = "Duplicate product rows are not allowed."
                continue
            }
            val item = itemsById[line.itemId]
            val avail = availMap[line.itemId] ?: 0.0
            val qty = line.qtyInput.trim().toDoubleOrNull()
            val label = item?.name ?: line.itemId.toString()
            if (qty == null || !qty.isFinite() || qty <= 0.0) {
                val msg = "Enter a quantity greater than 0."
                lineErrors[line.itemId] = msg
                if (firstError == null) firstError = "$label: $msg"
            } else if (avail <= 0.0001) {
                val msg = "No available stock in Source Godown."
                lineErrors[line.itemId] = msg
                if (firstError == null) firstError = "$label: $msg"
            } else if (qty > avail + 0.0001) {
                val msg = "Exceeds available stock (${"%.2f".format(avail)})."
                lineErrors[line.itemId] = msg
                if (firstError == null) firstError = "$label: $msg"
            }
        }
        if (firstError != null) {
            return TransferVoucherValidationResult(false, firstError, lineErrors)
        }
        return TransferVoucherValidationResult(true, null, lineErrors)
    }

    fun filterPositiveLocatorGodowns(result: SmartStockLocatorResult): List<SmartLocatorGodownRow> {
        return result.godownBreakdown.filter { it.availableQty > 0.0001 }
    }

    fun filterLocatorResults(
        results: List<SmartStockLocatorResult>,
        query: String,
        selectedCategory: String = "ALL",
        categoryOverrides: Map<Long, String> = emptyMap()
    ): List<SmartStockLocatorResult> {
        val q = query.trim().lowercase()
        val cat = selectedCategory.trim()
        val filterByCat = cat.isNotEmpty() && !cat.equals("ALL", ignoreCase = true)
        return results.filter { res ->
            val it = res.item
            if (it.isDeleted || !it.isActive || it.isService) return@filter false
            if (filterByCat && !resolveItemCategory(it, categoryOverrides).equals(cat, ignoreCase = true)) {
                return@filter false
            }
            if (q.isEmpty()) return@filter true
            it.name.lowercase().contains(q) ||
                it.itemCode.lowercase().contains(q) ||
                it.barcode.lowercase().contains(q)
        }
    }

    fun createEmptyTransferRow(seed: Int): TransferEntryTableRow {
        return TransferEntryTableRow(rowKey = "tr_row_$seed")
    }

    fun formatProductSkuAndCode(item: StockItemEntity?): String {
        return item?.itemCode?.trim().orEmpty()
    }

    fun assignProductToTransferRow(
        rows: List<TransferEntryTableRow>,
        rowKey: String,
        product: StockItemEntity,
        sourceAvailMap: Map<Long, Double>,
        nextRowSeed: Int
    ): RowAssignResult {
        val avail = sourceAvailMap[product.id] ?: 0.0
        val dupIdx = rows.indexOfFirst { it.itemId == product.id && it.rowKey != rowKey }
        if (dupIdx >= 0) {
            val existing = rows[dupIdx]
            val currentQty = existing.qtyInput.trim().toDoubleOrNull() ?: 0.0
            val step = if (avail > 0.0 && avail < 1.0) avail else 1.0
            val nextQty = kotlin.math.round((currentQty + step) * 1000.0) / 1000.0
            val qtyStr = if (nextQty % 1.0 == 0.0) nextQty.toInt().toString() else nextQty.toString()
            val updated = rows.mapIndexed { idx, r ->
                when {
                    idx == dupIdx -> r.copy(qtyInput = qtyStr)
                    r.rowKey == rowKey -> r.copy(itemId = 0L, searchQuery = "", qtyInput = "")
                    else -> r
                }
            }
            return RowAssignResult(
                rows = updated,
                mergedIntoRowNumber = dupIdx + 1,
                message = "Merged \"${product.name}\" into Row #${dupIdx + 1} (Qty: $qtyStr)."
            )
        }
        val defaultQty = if (avail > 0.0 && avail < 1.0) avail.toString() else "1"
        val updated = rows.map { r ->
            if (r.rowKey == rowKey) r.copy(itemId = product.id, searchQuery = product.name, qtyInput = defaultQty)
            else r
        }.toMutableList()
        if (updated.lastOrNull()?.rowKey == rowKey) {
            updated.add(createEmptyTransferRow(nextRowSeed))
        }
        return RowAssignResult(rows = updated)
    }

    fun removeTransferEntryRow(
        rows: List<TransferEntryTableRow>,
        rowKey: String,
        nextRowSeed: Int
    ): List<TransferEntryTableRow> {
        val filtered = rows.filterNot { it.rowKey == rowKey }
        return if (filtered.isNotEmpty()) filtered else listOf(createEmptyTransferRow(nextRowSeed))
    }

    fun toDraftLines(rows: List<TransferEntryTableRow>): List<TransferVoucherDraftLine> {
        return rows.filter { it.itemId > 0L }.map { TransferVoucherDraftLine(it.itemId, it.qtyInput) }
    }
}

class GodownRepository(
    private val dao: BuildXDao,
    private val godownDao: GodownDao,
    private val db: BuildXDatabase? = null
) {
    private suspend fun <T> runInTransaction(block: suspend () -> T): T {
        return if (db != null) db.withTransaction { block() } else block()
    }

    private suspend fun loadFirmStockItems(firmId: String, companyId: Int): List<StockItemEntity> {
        val byFirm = godownDao.getStockItemsForFirm(firmId)
        if (byFirm.isNotEmpty()) return byFirm
        return godownDao.getStockItemsForCompany(companyId)
    }

    companion object {
        fun defaultMainGodownId(firmId: String): String {
            val safe = firmId.ifBlank { "firm_primary_default" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            return "gd_main_$safe"
        }

        fun stockRowId(firmId: String, itemKey: String, godownId: String): String {
            return "${firmId}__${itemKey}__${godownId}"
        }

        fun roundQty(n: Double): Double = round(n * 1000.0) / 1000.0
        fun roundMoney(n: Double): Double = round(n * 100.0) / 100.0

        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
    }

    fun observeGodowns(firmId: String): Flow<List<GodownEntity>> = godownDao.observeGodownsForFirm(firmId)
    fun observeGodownUsers(firmId: String): Flow<List<GodownUserEntity>> = godownDao.observeGodownUsers(firmId)
    fun observeGodownStock(firmId: String): Flow<List<ProductGodownStockEntity>> = godownDao.observeGodownStockForFirm(firmId)
    fun observeTransfers(firmId: String): Flow<List<StockTransferEntity>> = godownDao.observeTransfersForFirm(firmId)
    fun observeTransferItems(firmId: String): Flow<List<StockTransferItemEntity>> = godownDao.observeAllTransferItemsForFirm(firmId)
    fun observeReservations(firmId: String): Flow<List<StockReservationEntity>> = godownDao.observeReservationsForFirm(firmId)
    fun observeAdjustments(firmId: String): Flow<List<StockAdjustmentRecordEntity>> = godownDao.observeAdjustmentsForFirm(firmId)
    fun observeReconciliations(firmId: String): Flow<List<StockReconciliationEntity>> = godownDao.observeReconciliationsForFirm(firmId)

    private fun resolveItemSyncKey(item: StockItemEntity): String {
        return item.serverId?.takeIf { it.isNotBlank() } ?: "local_item_${item.id}"
    }

    private suspend fun isStopNegativeStockEnabled(firmId: String): Boolean {
        val fs = dao.getFirmSettings(firmId) ?: return false
        return fs.stopSaleOnNegativeStock
    }

    suspend fun isGodownManagementEnabled(firmId: String): Boolean {
        val entry = dao.getSettingEntry("SET_GEN_GODOWN_ENABLED", "FIRM", firmId)
        if (entry != null) {
            return entry.valueJson.trim().equals("true", ignoreCase = true)
        }
        val fs = dao.getFirmSettings(firmId) ?: return false
        return try {
            val ex = if (fs.extraSettingsJson.isNotBlank()) JSONObject(fs.extraSettingsJson) else JSONObject()
            val ts = ex.optJSONObject("taxSettings") ?: ex
            ts.optBoolean("godownManagementEnabled", false)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isGodownDefaultAllocationEnabled(firmId: String): Boolean {
        val entry = dao.getSettingEntry("SET_GEN_GODOWN_DEFAULTS", "FIRM", firmId)
        if (entry != null && entry.valueJson.trim().startsWith("{")) {
            return try {
                val obj = JSONObject(entry.valueJson)
                if (obj.has("godownDefaultAllocationEnabled")) obj.optBoolean("godownDefaultAllocationEnabled", true) else true
            } catch (_: Exception) {
                true
            }
        }
        val fs = dao.getFirmSettings(firmId) ?: return true
        return try {
            val ex = if (fs.extraSettingsJson.isNotBlank()) JSONObject(fs.extraSettingsJson) else JSONObject()
            val ts = ex.optJSONObject("taxSettings") ?: ex
            val gd = ts.optJSONObject("godownDefaults")
            if (gd != null && gd.has("godownDefaultAllocationEnabled")) {
                gd.optBoolean("godownDefaultAllocationEnabled", true)
            } else {
                true
            }
        } catch (_: Exception) {
            true
        }
    }

    suspend fun ensureDefaultGodown(firmId: String, companyId: Int = 0): GodownEntity = runInTransaction {
        val existing = godownDao.getGodownsForFirm(firmId).firstOrNull()
        if (existing != null) return@runInTransaction existing
        val id = defaultMainGodownId(firmId)
        val created = GodownEntity(
            id = id,
            firmId = firmId,
            companyId = companyId,
            code = "GD-001",
            name = "Main Godown",
            type = "MAIN",
            isDefault = true,
            isDefaultPurchase = true,
            isDefaultSales = true,
            isActive = true,
            syncStatus = SyncEntityStatus.LOCAL_ONLY
        )
        godownDao.upsertGodown(created)
        created
    }

    /**
     * Idempotently seeds pre-existing Single Stock item balances into Default Main Godown
     * without double-counting when Multi-Godown Management is switched ON.
     */
    suspend fun ensureFirmStockSeeded(firmId: String, companyId: Int = 0): GodownEntity = runInTransaction {
        val defGodown = ensureDefaultGodown(firmId, companyId)
        val items = loadFirmStockItems(firmId, companyId)
        val allPgs = godownDao.getGodownStockForFirm(firmId)
        val seededItemKeys = allPgs.mapTo(mutableSetOf()) { it.serverItemId.ifBlank { "local_item_${it.itemId}" } }
        val seededLocalIds = allPgs.mapTo(mutableSetOf()) { it.itemId }

        for (item in items) {
            val itemKey = resolveItemSyncKey(item)
            if (seededItemKeys.contains(itemKey) || (item.id > 0 && seededLocalIds.contains(item.id))) continue
            val cur = roundQty(item.stockQuantity)
            val op = roundQty(item.openingStock)
            if (abs(cur) > 0.0001 || abs(op) > 0.0001) {
                val row = ProductGodownStockEntity(
                    id = stockRowId(firmId, itemKey, defGodown.id),
                    firmId = firmId,
                    companyId = item.companyId.takeIf { it > 0 } ?: companyId,
                    itemId = item.id,
                    serverItemId = itemKey,
                    godownId = defGodown.id,
                    openingQty = op,
                    onHandQty = cur,
                    minStockAlert = item.minStockAlert,
                    reorderLevel = item.minStockAlert,
                    syncStatus = SyncEntityStatus.LOCAL_ONLY
                )
                godownDao.upsertGodownStock(row)
            }
        }
        defGodown
    }

    suspend fun ensureProductGodownRow(
        firmId: String,
        companyId: Int,
        item: StockItemEntity,
        godownId: String,
        skipSeedCheck: Boolean = false
    ): ProductGodownStockEntity = runInTransaction {
        val def = if (skipSeedCheck) ensureDefaultGodown(firmId, companyId) else ensureFirmStockSeeded(firmId, companyId)
        val targetGid = godownId.ifBlank { def.id }
        val itemKey = resolveItemSyncKey(item)
        val existing = godownDao.getBalanceRow(firmId, targetGid, item.id, itemKey)
        if (existing != null) return@runInTransaction existing

        val created = ProductGodownStockEntity(
            id = stockRowId(firmId, itemKey, targetGid),
            firmId = firmId,
            companyId = companyId,
            itemId = item.id,
            serverItemId = itemKey,
            godownId = targetGid,
            minStockAlert = item.minStockAlert,
            reorderLevel = item.minStockAlert,
            syncStatus = SyncEntityStatus.LOCAL_ONLY
        )
        godownDao.upsertGodownStock(created)
        created
    }

    suspend fun getPermittedGodowns(
        firmId: String,
        userId: String?,
        userRole: String?,
        action: String = "view"
    ): List<GodownEntity> {
        val active = godownDao.getGodownsForFirm(firmId).filter { it.isActive && !it.isDeleted }
        val upperRole = userRole.orEmpty().trim().uppercase()
        if (userId.isNullOrBlank() || upperRole == "SUPER_ADMIN" || upperRole == "ADMIN" || upperRole == "OWNER") {
            return active
        }
        val fs = dao.getFirmSettings(firmId)
        if (fs == null || !fs.userManagementEnabled) return active
        val entries = godownDao.getGodownUsersForFirm(firmId).filter { it.userId == userId && !it.isDeleted }
        if (entries.isEmpty()) return emptyList()
        val byGodown = entries.associateBy { it.godownId }
        return active.filter { g ->
            val e = byGodown[g.id] ?: return@filter false
            when (action.lowercase()) {
                "purchase" -> e.canPurchase
                "sale" -> e.canSale
                "transfer_out" -> e.canTransferOut
                "transfer_in" -> e.canTransferIn
                "adjust" -> e.canAdjust
                "approve" -> e.canApproveTransfer
                else -> e.canView
            }
        }
    }

    private suspend fun requireActiveGodown(
        firmId: String,
        godownId: String,
        label: String = "Godown"
    ): GodownEntity {
        val cleanId = godownId.trim()
        require(cleanId.isNotEmpty()) { "$label is required." }
        val g = godownDao.getGodownById(cleanId, firmId)
            ?: throw IllegalStateException("$label '$cleanId' not found in this firm.")
        if (g.isDeleted || !g.isActive) {
            throw IllegalStateException("$label '${g.name}' (${g.code}) is inactive or deleted and cannot be used for stock operations.")
        }
        return g
    }

    suspend fun saveGodown(
        firmId: String,
        companyId: Int,
        input: GodownEntity,
        enqueueOutbox: Boolean = true
    ): GodownEntity = runInTransaction {
        val cleanName = input.name.trim()
        require(cleanName.isNotEmpty()) { "Godown Name is required." }

        val existing = godownDao.getGodownById(input.id, firmId)
        var code = input.code.trim().uppercase()
        if (code.isEmpty()) {
            val allCount = godownDao.getGodownsForFirm(firmId).size + 1
            code = "GD-${allCount.toString().padStart(3, '0')}"
        }
        val dup = godownDao.getGodownByCode(firmId, code)
        if (dup != null && dup.id != input.id) {
            throw IllegalStateException("Godown Code '$code' already exists in this firm.")
        }
        if (input.isDefault && !input.isActive) {
            throw IllegalStateException("Default Godown must remain active.")
        }
        if (existing != null && existing.isDefault && !input.isDefault) {
            val hasOtherDefault = godownDao.getGodownsForFirm(firmId).any {
                it.id != existing.id && it.isDefault && it.isActive && !it.isDeleted
            }
            if (!hasOtherDefault) {
                throw IllegalStateException("Cannot unset the sole Default Godown. Assign another default first.")
            }
        }
        if (existing != null && !input.isActive) {
            assertCanDeactivateGodown(firmId, existing)
        }

        val id = input.id.ifBlank { "gd-${UUID.randomUUID().toString().take(12)}" }
        val isCreate = existing == null
        val saved = input.copy(
            id = id,
            firmId = firmId,
            companyId = companyId,
            code = code,
            name = cleanName,
            version = (existing?.version ?: 0) + 1,
            syncStatus = SyncEntityStatus.PENDING,
            localTempRef = if (isCreate) id else existing?.localTempRef,
            updatedAt = System.currentTimeMillis()
        )
        if (saved.isDefault) godownDao.clearDefaultGodownExcept(firmId, id)
        if (saved.isDefaultPurchase) godownDao.clearDefaultPurchaseExcept(firmId, id)
        if (saved.isDefaultSales) godownDao.clearDefaultSalesExcept(firmId, id)
        godownDao.upsertGodown(saved)

        if (enqueueOutbox) {
            enqueueGodownOutbox(firmId, "GODOWN", id, if (isCreate) "CREATE" else "UPDATE", saved.toJson().toString())
        }
        saved
    }

    private suspend fun assertCanDeactivateGodown(firmId: String, existing: GodownEntity) {
        if (existing.isDefault) {
            throw IllegalStateException("Cannot deactivate the default Godown. Assign another default first.")
        }
        if (godownDao.countPendingTransfersForGodown(firmId, existing.id) > 0) {
            throw IllegalStateException("Cannot deactivate Godown '${existing.name}': pending stock transfers exist. Complete or close pending transfers first.")
        }
        if (godownDao.countPendingStockForGodown(firmId, existing.id) > 0) {
            throw IllegalStateException("Cannot deactivate Godown '${existing.name}': active reserved or in-transit stock exists.")
        }
    }

    suspend fun toggleGodownActive(firmId: String, godownId: String, active: Boolean) = runInTransaction {
        val g = godownDao.getGodownById(godownId, firmId) ?: throw IllegalArgumentException("Godown not found.")
        if (!active) {
            assertCanDeactivateGodown(firmId, g)
        }
        val now = System.currentTimeMillis()
        godownDao.setGodownActive(godownId, firmId, active, now, SyncEntityStatus.PENDING)
        val updated = g.copy(isActive = active, version = g.version + 1, updatedAt = now)
        enqueueGodownOutbox(firmId, "GODOWN", godownId, "UPDATE", updated.toJson().toString())
    }

    suspend fun deleteGodown(firmId: String, godownId: String) = runInTransaction {
        val g = godownDao.getGodownById(godownId, firmId) ?: throw IllegalArgumentException("Godown not found.")
        if (g.isDefault) throw IllegalStateException("Cannot delete the default Godown.")
        if (godownDao.countNonZeroStockInGodown(firmId, godownId) > 0) {
            throw IllegalStateException("Cannot delete Godown with active, reserved, damaged, or in-transit stock. Deactivate it instead.")
        }
        if (
            godownDao.countMovementsForGodown(firmId, godownId) > 0 ||
            godownDao.countTransfersForGodown(firmId, godownId) > 0 ||
            godownDao.countVouchersForGodown(firmId, godownId) > 0
        ) {
            throw IllegalStateException("Cannot delete Godown referenced in historical vouchers, movements, or transfers. Deactivate it instead.")
        }
        val now = System.currentTimeMillis()
        godownDao.softDeleteGodown(godownId, firmId, now, SyncEntityStatus.PENDING)
        enqueueGodownOutbox(firmId, "GODOWN", godownId, "DELETE", JSONObject().apply {
            put("id", godownId)
            put("firmId", firmId)
            put("isDeleted", true)
        }.toString())
    }

    suspend fun saveGodownUserAccess(firmId: String, access: GodownUserEntity, enqueueOutbox: Boolean = true): GodownUserEntity = runInTransaction {
        val id = access.id.ifBlank { "gu_${firmId}_${access.godownId}_${access.userId}" }
        val existing = godownDao.getGodownUserAccess(firmId, access.godownId, access.userId)
        val saved = access.copy(
            id = id,
            firmId = firmId,
            version = (existing?.version ?: 0) + 1,
            syncStatus = SyncEntityStatus.PENDING,
            updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertGodownUser(saved)
        if (enqueueOutbox) {
            enqueueGodownOutbox(firmId, "GODOWN_USER", id, if (existing == null) "CREATE" else "UPDATE", saved.toJson().toString())
        }
        saved
    }

    suspend fun applyGodownStockDelta(
        firmId: String,
        companyId: Int,
        item: StockItemEntity,
        godownId: String,
        delta: Double,
        bucket: String,
        transactionType: String,
        sourceDocumentType: String,
        sourceDocumentId: Long,
        sourceDocNumber: String,
        unitRate: Double = 0.0,
        batchNumber: String = "",
        remarks: String = "",
        isoDate: String = todayIso(),
        toGodownId: String = "",
        userId: String = "",
        enforceNonNegative: Boolean? = null,
        emitMovementRow: Boolean = true,
        skipSeedCheck: Boolean = false
    ): Double = runInTransaction {
        val def = if (skipSeedCheck) ensureDefaultGodown(firmId, companyId) else ensureFirmStockSeeded(firmId, companyId)
        val targetGid = godownId.ifBlank { def.id }
        val pgs = ensureProductGodownRow(firmId, companyId, item, targetGid, skipSeedCheck)
        val cleanDelta = roundQty(delta)

        val shouldBlockNeg = enforceNonNegative ?: isStopNegativeStockEnabled(firmId)
        if (cleanDelta < 0 && shouldBlockNeg) {
            val available = roundQty(pgs.onHandQty - pgs.reservedQty)
            if (available + 0.0001 < abs(cleanDelta)) {
                val gName = godownDao.getGodownById(targetGid, firmId)?.name ?: targetGid
                throw IllegalStateException(
                    "Insufficient available stock for '${item.name}' in '$gName' (available $available, requested ${abs(cleanDelta)})."
                )
            }
        }

        val nextOnHand = roundQty(pgs.onHandQty + cleanDelta)
        val updatedPgs = when (bucket.uppercase()) {
            "OPENING" -> pgs.copy(openingQty = roundQty(pgs.openingQty + cleanDelta))
            "PURCHASE" -> pgs.copy(purchaseInQty = roundQty(pgs.purchaseInQty + cleanDelta))
            "PURCHASE_RETURN" -> pgs.copy(purchaseReturnOutQty = roundQty(pgs.purchaseReturnOutQty + (-cleanDelta)))
            "SALE" -> pgs.copy(salesOutQty = roundQty(pgs.salesOutQty + (-cleanDelta)))
            "SALE_RETURN" -> pgs.copy(salesReturnInQty = roundQty(pgs.salesReturnInQty + cleanDelta))
            "TRANSFER_IN" -> pgs.copy(transferInQty = roundQty(pgs.transferInQty + cleanDelta))
            "TRANSFER_OUT" -> pgs.copy(transferOutQty = roundQty(pgs.transferOutQty + (-cleanDelta)))
            else -> pgs.copy(adjustmentQty = roundQty(pgs.adjustmentQty + cleanDelta))
        }.copy(
            onHandQty = nextOnHand,
            version = pgs.version + 1,
            updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertGodownStock(updatedPgs)

        val consolidated = if (item.id > 0) {
            roundQty(godownDao.getConsolidatedOnHandForItem(firmId, item.id))
        } else {
            roundQty(item.stockQuantity + cleanDelta)
        }

        val updatedItem = item.copy(
            stockQuantity = consolidated,
            quantity = consolidated.toInt().coerceAtLeast(0),
            syncStatus = if (item.serverId == null) SyncEntityStatus.PENDING else item.syncStatus
        )
        dao.updateStockItem(updatedItem)

        if (emitMovementRow) {
            dao.insertStockMovement(
                StockMovementEntity(
                    companyId = companyId,
                    firmId = firmId,
                    itemId = item.id,
                    serverItemId = item.serverId,
                    itemName = item.name,
                    movementType = if (cleanDelta >= 0) "IN" else "OUT",
                    quantity = abs(cleanDelta),
                    unitRate = unitRate,
                    sourceDocumentType = sourceDocumentType,
                    sourceDocumentId = sourceDocumentId,
                    sourceDocNumber = sourceDocNumber,
                    batchNumber = batchNumber,
                    balanceAfter = consolidated,
                    remarks = remarks,
                    isoDate = isoDate,
                    syncStatus = SyncEntityStatus.SYNCED,
                    godownId = targetGid,
                    toGodownId = toGodownId,
                    transactionType = transactionType,
                    userId = userId,
                    godownBalanceAfter = nextOnHand
                )
            )
        }
        nextOnHand
    }

    suspend fun suggestGodownAllocations(
        firmId: String,
        companyId: Int,
        item: StockItemEntity,
        requestedQty: Double,
        mode: String = "SMART",
        preferredGodownId: String = "",
        userId: String? = null,
        userRole: String? = null,
        allowNegative: Boolean? = null
    ): GodownAllocationSuggestionResult {
        ensureFirmStockSeeded(firmId, companyId)
        val requested = roundQty(requestedQty)
        if (requested <= 0) return GodownAllocationSuggestionResult(emptyList(), 0.0, mode)

        val godowns = getPermittedGodowns(firmId, userId, userRole, "sale")
        val itemKey = resolveItemSyncKey(item)
        val balances = godownDao.getGodownStockForItem(firmId, item.id, itemKey).associateBy { it.godownId }

        fun typeRank(t: String): Int = when (t.uppercase()) {
            "RETAIL_FLOOR" -> 1
            "MAIN" -> 2
            "BRANCH" -> 3
            else -> 4
        }

        val sorted = godowns.sortedWith { a, b ->
            if (preferredGodownId.isNotBlank()) {
                if (a.id == preferredGodownId && b.id != preferredGodownId) return@sortedWith -1
                if (b.id == preferredGodownId && a.id != preferredGodownId) return@sortedWith 1
            }
            if (a.isDefaultSales != b.isDefaultSales) return@sortedWith if (a.isDefaultSales) -1 else 1
            if (a.isDefault != b.isDefault) return@sortedWith if (a.isDefault) -1 else 1
            if (mode.equals("AUTO", ignoreCase = true)) {
                val avA = balances[a.id]?.availableQty ?: 0.0
                val avB = balances[b.id]?.availableQty ?: 0.0
                if (avA != avB) return@sortedWith avB.compareTo(avA)
            }
            val tr = typeRank(a.type).compareTo(typeRank(b.type))
            if (tr != 0) tr else a.code.compareTo(b.code)
        }

        val allocations = mutableListOf<GodownAllocationEntry>()
        var remaining = requested
        for (g in sorted) {
            if (remaining <= 0.0001) break
            val b = balances[g.id]
            val avail = roundQty((b?.onHandQty ?: 0.0) - (b?.reservedQty ?: 0.0))
            if (avail <= 0.0001) continue
            val take = roundQty(min(remaining, avail))
            allocations.add(GodownAllocationEntry(godownId = g.id, godownName = g.name, godownCode = g.code, qty = take))
            remaining = roundQty(remaining - take)
        }

        // Smart Auto-Suggest Split only allocates positive available stock across eligible godowns
        // and reports any unfulfilled remainder as shortfall (never silently forces negative balance).
        val canNeg = allowNegative == true
        if (remaining > 0.0001 && canNeg && sorted.isNotEmpty()) {
            val target = sorted.first()
            val idx = allocations.indexOfFirst { it.godownId == target.id }
            if (idx >= 0) {
                allocations[idx] = allocations[idx].copy(qty = roundQty(allocations[idx].qty + remaining))
            } else {
                allocations.add(GodownAllocationEntry(godownId = target.id, godownName = target.name, godownCode = target.code, qty = remaining))
            }
            remaining = 0.0
        }

        return GodownAllocationSuggestionResult(allocations, remaining, mode)
    }

    // ==================== STOCK RESERVATIONS, DAMAGED, ADJUSTMENTS & RECONCILIATION ====================

    suspend fun createReservation(
        firmId: String,
        companyId: Int,
        item: StockItemEntity,
        godownId: String,
        qty: Double,
        referenceType: String = "MANUAL",
        referenceNumber: String = "",
        remarks: String = "",
        createdBy: String = "",
        enqueueOutbox: Boolean = true
    ): StockReservationEntity = runInTransaction {
        val cleanQty = roundQty(qty)
        require(cleanQty > 0) { "Reservation quantity must be positive." }
        requireActiveGodown(firmId, godownId, "Reservation Godown")
        val pgs = ensureProductGodownRow(firmId, companyId, item, godownId)
        val avail = roundQty(pgs.onHandQty - pgs.reservedQty)
        if (avail + 0.0001 < cleanQty) {
            throw IllegalStateException("Insufficient available stock to reserve ($avail available < $cleanQty).")
        }
        godownDao.upsertGodownStock(pgs.copy(reservedQty = roundQty(pgs.reservedQty + cleanQty), version = pgs.version + 1, updatedAt = System.currentTimeMillis()))
        val id = "res-${UUID.randomUUID().toString().take(12)}"
        val res = StockReservationEntity(
            id = id,
            firmId = firmId,
            companyId = companyId,
            itemId = item.id,
            serverItemId = resolveItemSyncKey(item),
            godownId = godownId,
            referenceType = referenceType,
            referenceNumber = referenceNumber,
            qty = cleanQty,
            status = "ACTIVE",
            remarks = remarks,
            createdBy = createdBy,
            syncStatus = SyncEntityStatus.PENDING
        )
        godownDao.upsertReservation(res)
        if (enqueueOutbox) {
            enqueueGodownOutbox(firmId, "STOCK_RESERVATION", id, "CREATE", res.toJson().toString())
        }
        res
    }

    suspend fun updateReservationStatus(firmId: String, reservationId: String, action: String, enqueueOutbox: Boolean = true): StockReservationEntity = runInTransaction {
        val res = godownDao.getReservationById(reservationId, firmId) ?: throw IllegalArgumentException("Reservation not found.")
        if (res.status != "ACTIVE") return@runInTransaction res
        val remaining = roundQty(res.qty - res.fulfilledQty)
        val item = dao.getStockItemById(res.itemId) ?: loadFirmStockItems(firmId, res.companyId).firstOrNull { it.serverId == res.serverItemId }
        if (item != null) {
            val pgs = ensureProductGodownRow(firmId, res.companyId, item, res.godownId)
            godownDao.upsertGodownStock(
                pgs.copy(reservedQty = (pgs.reservedQty - remaining).coerceAtLeast(0.0), version = pgs.version + 1, updatedAt = System.currentTimeMillis())
            )
        }
        val nextStatus = when (action.uppercase()) {
            "FULFILL" -> "FULFILLED"
            "CANCEL" -> "CANCELLED"
            else -> "RELEASED"
        }
        val updated = res.copy(
            status = nextStatus,
            fulfilledQty = if (nextStatus == "FULFILLED") res.qty else res.fulfilledQty,
            version = res.version + 1,
            syncStatus = SyncEntityStatus.PENDING,
            updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertReservation(updated)
        if (enqueueOutbox) {
            enqueueGodownOutbox(firmId, "STOCK_RESERVATION", reservationId, "UPDATE", updated.toJson().toString())
        }
        updated
    }

    suspend fun recordGodownAdjustment(
        firmId: String,
        companyId: Int,
        item: StockItemEntity,
        godownId: String,
        adjustmentType: String,
        quantity: Double,
        unitCost: Double = item.purchasePrice,
        reason: String = "",
        remarks: String = "",
        batchNumber: String = "",
        adjustmentDate: String = todayIso(),
        createdBy: String = "",
        enqueueOutbox: Boolean = true
    ): StockAdjustmentRecordEntity = runInTransaction {
        val qty = abs(roundQty(quantity))
        require(qty > 0) { "Adjustment quantity must be positive." }
        requireActiveGodown(firmId, godownId, "Adjustment Godown")
        val pgs = ensureProductGodownRow(firmId, companyId, item, godownId)
        val adjId = "adj-${UUID.randomUUID().toString().take(12)}"
        val upperType = adjustmentType.uppercase()

        when (upperType) {
            "DAMAGED" -> {
                val avail = roundQty(pgs.onHandQty - pgs.reservedQty)
                if (isStopNegativeStockEnabled(firmId) && avail + 0.0001 < qty) {
                    throw IllegalStateException("Cannot mark $qty damaged; only $avail available.")
                }
                applyGodownStockDelta(firmId, companyId, item, godownId, -qty, "ADJUSTMENT", "DAMAGE_OUT", "DAMAGED_STOCK", 0L, adjId, unitCost, batchNumber, reason.ifBlank { "Marked Damaged" }, adjustmentDate, userId = createdBy)
                val refreshed = ensureProductGodownRow(firmId, companyId, item, godownId)
                godownDao.upsertGodownStock(refreshed.copy(damagedQty = roundQty(refreshed.damagedQty + qty), updatedAt = System.currentTimeMillis()))
            }
            "DAMAGE_WRITE_OFF" -> {
                if (pgs.damagedQty + 0.0001 < qty) throw IllegalStateException("Damaged stock (${pgs.damagedQty}) is less than write-off ($qty).")
                godownDao.upsertGodownStock(pgs.copy(damagedQty = roundQty(pgs.damagedQty - qty), version = pgs.version + 1, updatedAt = System.currentTimeMillis()))
            }
            "DAMAGE_RECOVER" -> {
                if (pgs.damagedQty + 0.0001 < qty) throw IllegalStateException("Damaged stock (${pgs.damagedQty}) is less than recovery ($qty).")
                godownDao.upsertGodownStock(pgs.copy(damagedQty = roundQty(pgs.damagedQty - qty), updatedAt = System.currentTimeMillis()))
                applyGodownStockDelta(firmId, companyId, item, godownId, qty, "ADJUSTMENT", "DAMAGE_RECOVER_IN", "DAMAGED_RECOVERY", 0L, adjId, unitCost, batchNumber, reason.ifBlank { "Recovered Damaged Stock" }, adjustmentDate, userId = createdBy)
            }
            else -> {
                val isOut = upperType == "DECREASE"
                val delta = if (isOut) -qty else qty
                val bucket = if (upperType == "OPENING_IMPORT") "OPENING" else "ADJUSTMENT"
                val txType = when (upperType) {
                    "OPENING_IMPORT" -> "OPENING"
                    "RECONCILIATION" -> if (isOut) "RECONCILIATION_OUT" else "RECONCILIATION_IN"
                    else -> if (isOut) "ADJUSTMENT_OUT" else "ADJUSTMENT_IN"
                }
                applyGodownStockDelta(firmId, companyId, item, godownId, delta, bucket, txType, if (upperType == "OPENING_IMPORT") "OPENING" else "ADJUSTMENT", 0L, adjId, unitCost, batchNumber, reason.ifBlank { upperType }, adjustmentDate, userId = createdBy)
            }
        }

        val rec = StockAdjustmentRecordEntity(
            id = adjId,
            firmId = firmId,
            companyId = companyId,
            itemId = item.id,
            serverItemId = resolveItemSyncKey(item),
            godownId = godownId,
            adjustmentType = upperType,
            quantity = qty,
            unitCost = unitCost,
            reason = reason,
            remarks = remarks,
            batchNumber = batchNumber,
            adjustmentDate = adjustmentDate,
            createdBy = createdBy,
            syncStatus = SyncEntityStatus.PENDING
        )
        godownDao.upsertAdjustment(rec)
        if (enqueueOutbox) {
            val payload = rec.toJson().apply {
                put("itemName", item.name)
                put("itemCode", item.itemCode)
            }
            enqueueGodownOutbox(firmId, "STOCK_ADJUSTMENT", adjId, "CREATE", payload.toString())
        }
        rec
    }

    suspend fun importOpeningStockBatch(
        firmId: String,
        companyId: Int,
        rows: List<OpeningStockImportRow>,
        createdBy: String = ""
    ): OpeningStockImportResult = runInTransaction {
        ensureFirmStockSeeded(firmId, companyId)
        val allItems = loadFirmStockItems(firmId, companyId)
        val allGodowns = godownDao.getGodownsForFirm(firmId)
        val existingAdjustments = godownDao.getAdjustmentsForFirm(firmId)
        val existingPgs = godownDao.getGodownStockForFirm(firmId)
        val seenPairs = mutableSetOf<String>()
        val errors = mutableListOf<String>()
        val skippedDetails = mutableListOf<String>()
        var importedCount = 0
        var skippedCount = 0
        var failedCount = 0

        for ((idx, r) in rows.withIndex()) {
            val rowNum = if (r.rowNumber > 0) r.rowNumber else idx + 1
            val itemCodeIn = r.itemCode.trim()
            val serverItemIn = r.serverItemId.trim()
            val godownCodeIn = r.godownCode.trim()
            val godownIdIn = r.godownId.trim()

            if (r.itemId <= 0L && serverItemIn.isBlank() && itemCodeIn.isBlank()) {
                failedCount++
                errors.add("Row $rowNum: Missing Item Code.")
                continue
            }

            val item = allItems.firstOrNull { it ->
                !it.isDeleted && (
                    (r.itemId > 0L && it.id == r.itemId) ||
                        (serverItemIn.isNotBlank() && it.serverId == serverItemIn) ||
                        (itemCodeIn.isNotBlank() && (
                            it.itemCode.trim().equals(itemCodeIn, ignoreCase = true) ||
                                it.barcode.trim().equals(itemCodeIn, ignoreCase = true)
                            ))
                    )
            }
            if (item == null) {
                failedCount++
                errors.add("Row $rowNum: Invalid Item Code '${serverItemIn.ifBlank { itemCodeIn }}' — product not found.")
                continue
            }
            if (!item.isActive) {
                failedCount++
                errors.add("Row $rowNum: Product '${item.name}' (${itemCodeIn.ifBlank { item.itemCode }}) is inactive.")
                continue
            }

            if (godownIdIn.isBlank() && godownCodeIn.isBlank()) {
                failedCount++
                errors.add("Row $rowNum: Missing Godown Code.")
                continue
            }

            val godown = allGodowns.firstOrNull { g ->
                !g.isDeleted && (
                    (godownIdIn.isNotBlank() && g.id == godownIdIn) ||
                        (godownIdIn.isBlank() && g.code.trim().equals(godownCodeIn, ignoreCase = true))
                    )
            }
            if (godown == null) {
                failedCount++
                errors.add("Row $rowNum: Invalid Godown Code '${godownIdIn.ifBlank { godownCodeIn }}' — no matching godown found.")
                continue
            }
            if (!godown.isActive) {
                failedCount++
                errors.add("Row $rowNum: Godown '${godown.name} (${godown.code})' is inactive.")
                continue
            }

            if (r.rawQtyText != null) {
                val parsedRaw = r.rawQtyText.trim().toDoubleOrNull()
                if (parsedRaw == null || !parsedRaw.isFinite() || parsedRaw <= 0.0) {
                    failedCount++
                    errors.add("Row $rowNum: Invalid opening quantity '${r.rawQtyText}' — must be a positive number.")
                    continue
                }
            }
            val qty = roundQty(r.openingQty)
            if (!qty.isFinite() || qty <= 0.0) {
                failedCount++
                errors.add("Row $rowNum: Opening quantity must be greater than 0.")
                continue
            }

            if (r.rawCostText != null && r.rawCostText.trim().isNotEmpty()) {
                val parsedCost = r.rawCostText.trim().toDoubleOrNull()
                if (parsedCost == null || !parsedCost.isFinite() || parsedCost < 0.0) {
                    failedCount++
                    errors.add("Row $rowNum: Invalid unit cost '${r.rawCostText}' — must be 0 or greater.")
                    continue
                }
            }
            if (!r.unitCost.isFinite() || r.unitCost < 0.0) {
                failedCount++
                errors.add("Row $rowNum: Unit cost cannot be negative.")
                continue
            }

            val itemKey = resolveItemSyncKey(item)
            val pairKey = "${itemKey}::${godown.id}"
            if (!seenPairs.add(pairKey)) {
                skippedCount++
                skippedDetails.add("Row $rowNum: Duplicate row for '${itemCodeIn.ifBlank { item.itemCode }}' in godown '${godown.code}' skipped to prevent double-counting.")
                continue
            }

            val hasPriorOpeningAdj = existingAdjustments.any { adj ->
                !adj.isDeleted &&
                    adj.godownId == godown.id &&
                    adj.adjustmentType.equals("OPENING_IMPORT", ignoreCase = true) &&
                    ((adj.itemId > 0L && adj.itemId == item.id) || (adj.serverItemId.isNotBlank() && adj.serverItemId == itemKey))
            }
            if (hasPriorOpeningAdj) {
                skippedCount++
                skippedDetails.add("Row $rowNum: Opening stock already imported for '${itemCodeIn.ifBlank { item.itemCode }}' in godown '${godown.code}' — skipped to prevent duplicate import.")
                continue
            }

            val currentRow = existingPgs.firstOrNull { pgs ->
                !pgs.isDeleted &&
                    pgs.godownId == godown.id &&
                    ((pgs.itemId > 0L && pgs.itemId == item.id) || (pgs.serverItemId.isNotBlank() && pgs.serverItemId == itemKey))
            }
            if (currentRow != null && (abs(roundQty(currentRow.onHandQty)) > 0.0001 || abs(roundQty(currentRow.openingQty)) > 0.0001)) {
                skippedCount++
                skippedDetails.add("Row $rowNum: Existing stock (${roundQty(currentRow.onHandQty)}) already present for '${itemCodeIn.ifBlank { item.itemCode }}' in godown '${godown.code}' — skipped without overwriting.")
                continue
            }

            recordGodownAdjustment(
                firmId = firmId,
                companyId = companyId,
                item = item,
                godownId = godown.id,
                adjustmentType = "OPENING_IMPORT",
                quantity = qty,
                unitCost = if (r.unitCost > 0.0) r.unitCost else item.purchasePrice,
                reason = "Opening Stock Import (${godown.code})",
                createdBy = createdBy
            )

            if (r.minStockAlert != null || r.reorderLevel != null) {
                val pgs = ensureProductGodownRow(firmId, companyId, item, godown.id)
                godownDao.upsertGodownStock(
                    pgs.copy(
                        minStockAlert = r.minStockAlert ?: pgs.minStockAlert,
                        reorderLevel = r.reorderLevel ?: pgs.reorderLevel,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            importedCount++
        }

        OpeningStockImportResult(
            importedCount = importedCount,
            skippedCount = skippedCount,
            failedCount = failedCount,
            errors = errors,
            skippedDetails = skippedDetails
        )
    }

    suspend fun postPhysicalReconciliation(
        firmId: String,
        companyId: Int,
        godownId: String,
        lines: List<ReconciliationLineInput>,
        remarks: String = "",
        reconciliationDate: String = todayIso(),
        createdBy: String = "",
        reconciliationId: String = ""
    ): StockReconciliationEntity = runInTransaction {
        if (reconciliationId.isNotBlank()) {
            godownDao.getReconciliationsForFirm(firmId).firstOrNull { it.id == reconciliationId && !it.isDeleted }?.let {
                return@runInTransaction it
            }
        }
        requireActiveGodown(firmId, godownId, "Reconciliation Godown")
        val count = godownDao.getReconciliationsForFirm(firmId).size + 1
        val recNo = "REC-${count.toString().padStart(4, '0')}"
        val recId = reconciliationId.ifBlank { "rec-${UUID.randomUUID().toString().take(12)}" }
        var totalVarQty = 0.0
        var totalVarVal = 0.0
        val arr = JSONArray()

        for (l in lines) {
            val item = dao.getStockItemById(l.itemId) ?: loadFirmStockItems(firmId, companyId).firstOrNull { it.serverId == l.serverItemId } ?: continue
            val pgs = ensureProductGodownRow(firmId, companyId, item, godownId)
            val cost = if (l.unitCost > 0) l.unitCost else item.purchasePrice
            val sysQty = roundQty(pgs.onHandQty)
            val physQty = roundQty(l.physicalQty)
            val variance = roundQty(physQty - sysQty)
            val varVal = roundMoney(variance * cost)
            totalVarQty = roundQty(totalVarQty + variance)
            totalVarVal = roundMoney(totalVarVal + varVal)
            if (abs(variance) > 0.0001) {
                applyGodownStockDelta(
                    firmId, companyId, item, godownId, variance, "ADJUSTMENT",
                    if (variance >= 0) "RECONCILIATION_IN" else "RECONCILIATION_OUT",
                    "RECONCILIATION", 0L, recNo, cost, "", l.remarks.ifBlank { remarks }, reconciliationDate,
                    userId = createdBy, enforceNonNegative = false
                )
            }
            val updatedPgs = ensureProductGodownRow(firmId, companyId, item, godownId)
            godownDao.upsertGodownStock(updatedPgs.copy(lastReconciledAt = reconciliationDate, updatedAt = System.currentTimeMillis()))
            arr.put(JSONObject().apply {
                put("itemId", resolveItemSyncKey(item))
                put("itemName", item.name)
                put("itemCode", item.itemCode)
                put("unit", item.unit.ifBlank { "PCS" })
                put("systemQty", sysQty)
                put("physicalQty", physQty)
                put("varianceQty", variance)
                put("unitCost", cost)
                put("varianceValue", varVal)
            })
        }
        val rec = StockReconciliationEntity(
            id = recId,
            firmId = firmId,
            companyId = companyId,
            godownId = godownId,
            reconciliationNumber = recNo,
            reconciliationDate = reconciliationDate,
            status = "POSTED",
            itemsJson = arr.toString(),
            totalVarianceQty = totalVarQty,
            totalVarianceValue = totalVarVal,
            remarks = remarks,
            createdBy = createdBy,
            syncStatus = SyncEntityStatus.PENDING
        )
        godownDao.upsertReconciliation(rec)
        enqueueGodownOutbox(firmId, "STOCK_RECONCILIATION", recId, "CREATE", rec.toJson().toString())
        rec
    }

    // ==================== 9-STATE STOCK TRANSFER ENGINE ====================

    suspend fun saveTransferDraft(
        firmId: String,
        companyId: Int,
        fromGodownId: String,
        toGodownId: String,
        lines: List<StockTransferItemEntity>,
        transferDate: String = todayIso(),
        remarks: String = "",
        createdBy: String = "",
        submitForApproval: Boolean = false,
        transferId: String = ""
    ): StockTransferEntity = runInTransaction {
        require(fromGodownId.isNotBlank() && toGodownId.isNotBlank()) { "Both source and destination Godowns are required." }
        require(fromGodownId != toGodownId) { "Source and destination Godown cannot be the same." }
        require(lines.isNotEmpty()) { "Add at least one item for stock transfer." }
        requireActiveGodown(firmId, fromGodownId, "Source Godown")
        requireActiveGodown(firmId, toGodownId, "Destination Godown")

        val existing = if (transferId.isNotBlank()) godownDao.getTransferById(transferId, firmId) else null
        if (existing != null && existing.status !in listOf("DRAFT", "PENDING_APPROVAL")) {
            throw IllegalStateException("Cannot edit Stock Transfer in status '${existing.status}'.")
        }

        ensureFirmStockSeeded(firmId, companyId)
        val allItems = godownDao.getStockItemsForFirm(firmId).ifEmpty { godownDao.getStockItemsForCompany(companyId) }
        val itemById = allItems.associateBy { it.id }
        val itemByServer = allItems.mapNotNull { it.serverId?.takeIf { s -> s.isNotBlank() }?.let { s -> s to it } }.toMap()
        val fromRows = godownDao.getGodownStockForFirm(firmId).filter { it.godownId == fromGodownId && !it.isDeleted }
        val pgsByItemId = fromRows.filter { it.itemId > 0 }.associateBy { it.itemId }
        val pgsByServer = fromRows.filter { it.serverItemId.isNotBlank() }.associateBy { it.serverItemId }

        val cumulativeRequestedByItem = linkedMapOf<String, Double>()
        for (li in lines) {
            require(li.transferQty > 0) { "Transfer quantity must be greater than zero." }
            val item = (if (li.itemId > 0) itemById[li.itemId] else null)
                ?: li.serverItemId.takeIf { it.isNotBlank() }?.let { itemByServer[it] }
                ?: throw IllegalArgumentException("Product '${li.itemName}' not found.")
            val key = resolveItemSyncKey(item)
            val pgs = pgsByItemId[item.id] ?: pgsByServer[key]
                ?: ensureProductGodownRow(firmId, companyId, item, fromGodownId, skipSeedCheck = true)
            val avail = roundQty(pgs.onHandQty - pgs.reservedQty)
            val nextCumulative = roundQty((cumulativeRequestedByItem[key] ?: 0.0) + li.transferQty)
            cumulativeRequestedByItem[key] = nextCumulative
            if (nextCumulative > avail + 0.0001) {
                throw IllegalStateException("Cannot transfer $nextCumulative of '${item.name}': only $avail available in source Godown.")
            }
        }

        val id = transferId.ifBlank { "trf-${UUID.randomUUID().toString().take(12)}" }
        val nextNo = existing?.transferNumber ?: "TRF-${(godownDao.getTransfersForFirm(firmId).size + 1).toString().padStart(4, '0')}"
        val nextStatus = if (submitForApproval) "PENDING_APPROVAL" else "DRAFT"
        val trailArr = try { JSONArray(existing?.auditTrailJson ?: "[]") } catch (_: Exception) { JSONArray() }
        trailArr.put(JSONObject().apply {
            put("status", nextStatus)
            put("at", nowIso())
            put("by", createdBy)
        })

        val transfer = StockTransferEntity(
            id = id,
            firmId = firmId,
            companyId = companyId,
            transferNumber = nextNo,
            transferDate = transferDate,
            fromGodownId = fromGodownId,
            toGodownId = toGodownId,
            status = nextStatus,
            remarks = remarks,
            createdBy = existing?.createdBy?.ifBlank { createdBy } ?: createdBy,
            auditTrailJson = trailArr.toString(),
            version = (existing?.version ?: 0) + 1,
            syncStatus = SyncEntityStatus.PENDING,
            localTempRef = if (existing == null) id else existing.localTempRef,
            updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertTransfer(transfer)
        godownDao.deleteTransferItems(id)
        val savedLines = lines.mapIndexed { idx, l ->
            val item = (if (l.itemId > 0) itemById[l.itemId] else null)
                ?: l.serverItemId.takeIf { it.isNotBlank() }?.let { itemByServer[it] }
            l.copy(
                id = "${id}_line_${idx + 1}",
                transferId = id,
                firmId = firmId,
                itemId = item?.id ?: l.itemId,
                serverItemId = item?.let { resolveItemSyncKey(it) } ?: l.serverItemId,
                itemName = item?.name ?: l.itemName,
                itemCode = item?.itemCode ?: l.itemCode,
                barcode = item?.barcode ?: l.barcode,
                unit = item?.unit ?: l.unit,
                unitCost = if (l.unitCost > 0) l.unitCost else (item?.purchasePrice ?: 0.0),
                dispatchedQty = 0.0,
                receivedQty = 0.0,
                damagedQty = 0.0,
                inTransitQty = 0.0
            )
        }
        godownDao.upsertTransferItems(savedLines)
        enqueueGodownOutbox(
            firmId,
            "STOCK_TRANSFER",
            id,
            if (existing == null) "CREATE" else "UPDATE",
            transferToJson(
                transfer,
                savedLines,
                action = if (submitForApproval) "submit" else "create"
            ).toString()
        )
        transfer
    }

    suspend fun approveTransfer(firmId: String, transferId: String, actor: String = ""): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status !in listOf("DRAFT", "PENDING_APPROVAL")) throw IllegalStateException("Cannot approve from '${tr.status}'.")
        requireActiveGodown(firmId, tr.fromGodownId, "Source Godown")
        requireActiveGodown(firmId, tr.toGodownId, "Destination Godown")
        ensureFirmStockSeeded(firmId, tr.companyId)
        val lines = godownDao.getTransferItems(transferId)
        val allItems = loadFirmStockItems(firmId, tr.companyId)
        val itemById = allItems.associateBy { it.id }
        val itemByServer = allItems.mapNotNull { it.serverId?.takeIf { s -> s.isNotBlank() }?.let { s -> s to it } }.toMap()
        val fromRows = godownDao.getGodownStockForFirm(firmId).filter { it.godownId == tr.fromGodownId && !it.isDeleted }
        val pgsByItemId = fromRows.filter { it.itemId > 0 }.associateBy { it.itemId }
        val pgsByServer = fromRows.filter { it.serverItemId.isNotBlank() }.associateBy { it.serverItemId }
        val cumulativeRequestedByItem = linkedMapOf<String, Double>()
        for (li in lines) {
            val item = (if (li.itemId > 0) itemById[li.itemId] else null)
                ?: li.serverItemId.takeIf { it.isNotBlank() }?.let { itemByServer[it] }
                ?: continue
            val key = resolveItemSyncKey(item)
            val pgs = pgsByItemId[item.id] ?: pgsByServer[key]
                ?: ensureProductGodownRow(firmId, tr.companyId, item, tr.fromGodownId, skipSeedCheck = true)
            val avail = roundQty(pgs.onHandQty - pgs.reservedQty)
            val nextCumulative = roundQty((cumulativeRequestedByItem[key] ?: 0.0) + li.transferQty)
            cumulativeRequestedByItem[key] = nextCumulative
            if (nextCumulative > avail + 0.0001) throw IllegalStateException("Insufficient stock for '${li.itemName}': $avail available.")
        }
        val now = nowIso()
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "APPROVED"); put("at", now); put("by", actor) })
        val updated = tr.copy(status = "APPROVED", approvedBy = actor, approvedAt = now, auditTrailJson = trail.toString(), version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis())
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, lines, action = "approve").toString())
        updated
    }

    suspend fun rejectTransfer(firmId: String, transferId: String, reason: String, actor: String = ""): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status !in listOf("DRAFT", "PENDING_APPROVAL", "APPROVED")) throw IllegalStateException("Cannot reject from '${tr.status}'.")
        val lines = godownDao.getTransferItems(transferId)
        val now = nowIso()
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "REJECTED"); put("at", now); put("by", actor); put("reason", reason) })
        val updated = tr.copy(status = "REJECTED", rejectionReason = reason, auditTrailJson = trail.toString(), version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis())
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, lines, action = "reject", reason = reason).toString())
        updated
    }

    suspend fun dispatchTransfer(firmId: String, transferId: String, actor: String = "", markInTransit: Boolean = false): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.dispatchedAt.isNotBlank() || tr.status in listOf("DISPATCHED", "IN_TRANSIT", "PARTIALLY_RECEIVED", "RECEIVED", "COMPLETED")) {
            throw IllegalStateException("Duplicate dispatch blocked: transfer already dispatched.")
        }
        if (tr.status != "APPROVED") throw IllegalStateException("Transfer must be APPROVED before dispatch.")
        val lines = godownDao.getTransferItems(transferId)
        val allItems = loadFirmStockItems(firmId, tr.companyId)
        val updatedLines = mutableListOf<StockTransferItemEntity>()

        for (li in lines) {
            val item = allItems.firstOrNull { (li.itemId > 0 && it.id == li.itemId) || it.serverId == li.serverItemId }
                ?: throw IllegalStateException("Product '${li.itemName}' missing for dispatch.")
            val qty = roundQty(li.transferQty)
            applyGodownStockDelta(
                firmId = firmId, companyId = tr.companyId, item = item, godownId = tr.fromGodownId,
                delta = -qty, bucket = "TRANSFER_OUT", transactionType = "TRANSFER_OUT",
                sourceDocumentType = "STOCK_TRANSFER", sourceDocumentId = 0L, sourceDocNumber = tr.transferNumber,
                unitRate = li.unitCost, batchNumber = li.batchNumber, remarks = "Transfer Dispatch ${tr.transferNumber}",
                isoDate = tr.transferDate, toGodownId = tr.toGodownId, userId = actor, enforceNonNegative = true
            )
            val destPgs = ensureProductGodownRow(firmId, tr.companyId, item, tr.toGodownId)
            godownDao.upsertGodownStock(destPgs.copy(inTransitQty = roundQty(destPgs.inTransitQty + qty), version = destPgs.version + 1, updatedAt = System.currentTimeMillis()))
            updatedLines.add(li.copy(dispatchedQty = qty, inTransitQty = qty))
        }
        godownDao.upsertTransferItems(updatedLines)

        val now = nowIso()
        val nextStatus = if (markInTransit) "IN_TRANSIT" else "DISPATCHED"
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "DISPATCHED"); put("at", now); put("by", actor) })
        if (markInTransit) trail.put(JSONObject().apply { put("status", "IN_TRANSIT"); put("at", now); put("by", actor) })

        val updated = tr.copy(
            status = nextStatus, dispatchedBy = actor, dispatchedAt = now,
            auditTrailJson = trail.toString(), version = tr.version + 1,
            syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(
            firmId,
            "STOCK_TRANSFER",
            transferId,
            "UPDATE",
            transferToJson(updated, updatedLines, action = if (markInTransit) "in-transit" else "dispatch").toString()
        )
        updated
    }

    suspend fun markTransferInTransit(firmId: String, transferId: String, actor: String = ""): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status == "IN_TRANSIT") return@runInTransaction tr
        if (tr.status != "DISPATCHED") throw IllegalStateException("Cannot mark IN_TRANSIT from '${tr.status}'.")
        val lines = godownDao.getTransferItems(transferId)
        val now = nowIso()
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "IN_TRANSIT"); put("at", now); put("by", actor) })
        val updated = tr.copy(status = "IN_TRANSIT", auditTrailJson = trail.toString(), version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis())
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, lines, action = "in-transit").toString())
        updated
    }

    suspend fun receiveTransfer(
        firmId: String,
        transferId: String,
        requests: List<TransferReceiveLineRequest>,
        actor: String = ""
    ): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status !in listOf("DISPATCHED", "IN_TRANSIT", "PARTIALLY_RECEIVED")) {
            throw IllegalStateException("Cannot receive goods in status '${tr.status}'.")
        }
        val lines = godownDao.getTransferItems(transferId)
        val allItems = loadFirmStockItems(firmId, tr.companyId)
        val reqMap = requests.associateBy { it.serverItemId.ifBlank { "local_item_${it.itemId}" } }
        var anyApplied = false
        val nextLines = mutableListOf<StockTransferItemEntity>()

        for (li in lines) {
            val req = reqMap[li.serverItemId] ?: requests.firstOrNull { li.itemId > 0 && it.itemId == li.itemId }
            if (req == null) {
                nextLines.add(li)
                continue
            }
            val rQty = roundQty(req.receiveQty.coerceAtLeast(0.0))
            val dQty = roundQty(req.damagedQty.coerceAtLeast(0.0))
            if (rQty == 0.0 && dQty == 0.0) {
                nextLines.add(li)
                continue
            }
            val remaining = roundQty(li.dispatchedQty - li.receivedQty - li.damagedQty)
            if (rQty + dQty > remaining + 0.0001) {
                throw IllegalStateException("Over-receipt blocked for '${li.itemName}': remaining $remaining, attempted ${rQty + dQty}.")
            }
            anyApplied = true
            val item = allItems.firstOrNull { (li.itemId > 0 && it.id == li.itemId) || it.serverId == li.serverItemId }
                ?: throw IllegalStateException("Product '${li.itemName}' missing for receiving.")
            if (rQty > 0) {
                applyGodownStockDelta(
                    firmId = firmId, companyId = tr.companyId, item = item, godownId = tr.toGodownId,
                    delta = rQty, bucket = "TRANSFER_IN", transactionType = "TRANSFER_IN",
                    sourceDocumentType = "STOCK_TRANSFER", sourceDocumentId = 0L, sourceDocNumber = tr.transferNumber,
                    unitRate = li.unitCost, batchNumber = li.batchNumber, remarks = "Transfer Receive ${tr.transferNumber}",
                    isoDate = todayIso(), toGodownId = tr.toGodownId, userId = actor
                )
            }
            val destPgs = ensureProductGodownRow(firmId, tr.companyId, item, tr.toGodownId)
            godownDao.upsertGodownStock(
                destPgs.copy(
                    inTransitQty = (destPgs.inTransitQty - (rQty + dQty)).coerceAtLeast(0.0),
                    damagedQty = roundQty(destPgs.damagedQty + dQty),
                    version = destPgs.version + 1,
                    updatedAt = System.currentTimeMillis()
                )
            )
            val newRec = roundQty(li.receivedQty + rQty)
            val newDmg = roundQty(li.damagedQty + dQty)
            val newTransit = roundQty((li.dispatchedQty - newRec - newDmg).coerceAtLeast(0.0))
            nextLines.add(li.copy(receivedQty = newRec, damagedQty = newDmg, inTransitQty = newTransit))
        }
        require(anyApplied) { "Enter at least one received or damaged quantity." }

        godownDao.upsertTransferItems(nextLines)
        val allCleared = nextLines.all { it.inTransitQty <= 0.0001 }
        val nextStatus = if (allCleared) "RECEIVED" else "PARTIALLY_RECEIVED"
        val now = nowIso()
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", nextStatus); put("at", now); put("by", actor) })
        val updated = tr.copy(status = nextStatus, receivedBy = actor, receivedAt = now, auditTrailJson = trail.toString(), version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis())
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(
            firmId,
            "STOCK_TRANSFER",
            transferId,
            "UPDATE",
            transferToJson(updated, nextLines, action = "receive", receivedItems = requests).toString()
        )
        updated
    }

    suspend fun completeTransfer(firmId: String, transferId: String, actor: String = ""): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status == "COMPLETED") return@runInTransaction tr
        if (tr.status !in listOf("APPROVED", "DISPATCHED", "IN_TRANSIT", "RECEIVED", "PARTIALLY_RECEIVED")) {
            throw IllegalStateException("Cannot complete transfer from '${tr.status}'.")
        }
        ensureFirmStockSeeded(firmId, tr.companyId)
        val lines = godownDao.getTransferItems(transferId)
        val allItems = loadFirmStockItems(firmId, tr.companyId)
        val itemById = allItems.associateBy { it.id }
        val itemByServer = allItems.mapNotNull { it.serverId?.takeIf { s -> s.isNotBlank() }?.let { s -> s to it } }.toMap()
        val now = nowIso()
        val txDate = todayIso()

        if (tr.status == "APPROVED") {
            val nextLines = lines.map { li ->
                val item = (if (li.itemId > 0) itemById[li.itemId] else null)
                    ?: li.serverItemId.takeIf { it.isNotBlank() }?.let { itemByServer[it] }
                    ?: throw IllegalArgumentException("Product '${li.itemName}' not found.")
                val qty = roundQty(li.transferQty)
                applyGodownStockDelta(
                    firmId, tr.companyId, item, tr.fromGodownId, -qty, "TRANSFER_OUT", "TRANSFER_OUT",
                    "STOCK_TRANSFER", 0L, tr.transferNumber, li.unitCost, li.batchNumber, "Transfer to ${tr.toGodownId}",
                    tr.transferDate.ifBlank { txDate }, userId = actor, toGodownId = tr.toGodownId, enforceNonNegative = true, skipSeedCheck = true
                )
                applyGodownStockDelta(
                    firmId, tr.companyId, item, tr.toGodownId, qty, "TRANSFER_IN", "TRANSFER_IN",
                    "STOCK_TRANSFER", 0L, tr.transferNumber, li.unitCost, li.batchNumber, "Transfer from ${tr.fromGodownId}",
                    txDate, userId = actor, toGodownId = tr.toGodownId, skipSeedCheck = true
                )
                li.copy(dispatchedQty = qty, receivedQty = qty, damagedQty = 0.0, inTransitQty = 0.0)
            }
            godownDao.upsertTransferItems(nextLines)
            val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
            trail.put(JSONObject().apply { put("status", "COMPLETED"); put("at", now); put("by", actor) })
            val updated = tr.copy(
                status = "COMPLETED",
                dispatchedBy = tr.dispatchedBy.ifBlank { actor },
                dispatchedAt = tr.dispatchedAt.ifBlank { now },
                receivedBy = tr.receivedBy.ifBlank { actor },
                receivedAt = tr.receivedAt.ifBlank { now },
                completedAt = now,
                auditTrailJson = trail.toString(),
                version = tr.version + 1,
                syncStatus = SyncEntityStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
            godownDao.upsertTransfer(updated)
            enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, nextLines, action = "complete").toString())
            return@runInTransaction updated
        }

        if (tr.status in listOf("DISPATCHED", "IN_TRANSIT")) {
            val nextLines = lines.map { li ->
                val rem = roundQty(if (li.inTransitQty > 0.0) li.inTransitQty else (li.dispatchedQty - li.receivedQty - li.damagedQty)).coerceAtLeast(0.0)
                if (rem > 0.0001) {
                    val item = allItems.firstOrNull { (li.itemId > 0 && it.id == li.itemId) || it.serverId == li.serverItemId }
                    if (item != null) {
                        applyGodownStockDelta(
                            firmId, tr.companyId, item, tr.toGodownId, rem, "TRANSFER_IN", "TRANSFER_IN",
                            "STOCK_TRANSFER", 0L, tr.transferNumber, li.unitCost, li.batchNumber, "Transfer from ${tr.fromGodownId}",
                            txDate, userId = actor, toGodownId = tr.toGodownId
                        )
                        val destPgs = ensureProductGodownRow(firmId, tr.companyId, item, tr.toGodownId)
                        godownDao.upsertGodownStock(
                            destPgs.copy(
                                inTransitQty = (destPgs.inTransitQty - rem).coerceAtLeast(0.0),
                                version = destPgs.version + 1,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    li.copy(receivedQty = roundQty(li.receivedQty + rem), inTransitQty = 0.0)
                } else li
            }
            godownDao.upsertTransferItems(nextLines)
            val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
            trail.put(JSONObject().apply { put("status", "COMPLETED"); put("at", now); put("by", actor) })
            val updated = tr.copy(
                status = "COMPLETED",
                receivedBy = tr.receivedBy.ifBlank { actor },
                receivedAt = tr.receivedAt.ifBlank { now },
                completedAt = now,
                auditTrailJson = trail.toString(),
                version = tr.version + 1,
                syncStatus = SyncEntityStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
            godownDao.upsertTransfer(updated)
            enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, nextLines, action = "complete").toString())
            return@runInTransaction updated
        }

        val nextLines = if (tr.status == "PARTIALLY_RECEIVED") {
            lines.map { li ->
                val rem = roundQty(li.inTransitQty)
                if (rem > 0.0001) {
                    val item = allItems.firstOrNull { (li.itemId > 0 && it.id == li.itemId) || it.serverId == li.serverItemId }
                    if (item != null) {
                        val destPgs = ensureProductGodownRow(firmId, tr.companyId, item, tr.toGodownId)
                        godownDao.upsertGodownStock(destPgs.copy(inTransitQty = (destPgs.inTransitQty - rem).coerceAtLeast(0.0), updatedAt = System.currentTimeMillis()))
                        applyGodownStockDelta(firmId, tr.companyId, item, tr.fromGodownId, rem, "TRANSFER_IN", "TRANSFER_SHORT_CLOSE_RETURN", "STOCK_TRANSFER", 0L, tr.transferNumber, userId = actor)
                    }
                    li.copy(inTransitQty = 0.0)
                } else li
            }
        } else lines
        godownDao.upsertTransferItems(nextLines)
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "COMPLETED"); put("at", now); put("by", actor) })
        val updated = tr.copy(status = "COMPLETED", completedAt = now, auditTrailJson = trail.toString(), version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis())
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, nextLines, action = "complete").toString())
        updated
    }

    suspend fun cancelTransfer(firmId: String, transferId: String, actor: String = "", reason: String = ""): StockTransferEntity = runInTransaction {
        val tr = godownDao.getTransferById(transferId, firmId) ?: throw IllegalArgumentException("Stock Transfer not found.")
        if (tr.status == "CANCELLED") return@runInTransaction tr
        if (tr.status in listOf("RECEIVED", "COMPLETED", "PARTIALLY_RECEIVED")) {
            throw IllegalStateException("Cannot cancel transfer after receiving has started.")
        }
        val lines = godownDao.getTransferItems(transferId)
        val allItems = loadFirmStockItems(firmId, tr.companyId)
        val nextLines = if (tr.status in listOf("DISPATCHED", "IN_TRANSIT")) {
            lines.map { li ->
                val transit = roundQty(li.inTransitQty)
                if (transit > 0.0001) {
                    val item = allItems.firstOrNull { (li.itemId > 0 && it.id == li.itemId) || it.serverId == li.serverItemId }
                    if (item != null) {
                        val destPgs = ensureProductGodownRow(firmId, tr.companyId, item, tr.toGodownId)
                        godownDao.upsertGodownStock(destPgs.copy(inTransitQty = (destPgs.inTransitQty - transit).coerceAtLeast(0.0), updatedAt = System.currentTimeMillis()))
                        applyGodownStockDelta(firmId, tr.companyId, item, tr.fromGodownId, transit, "TRANSFER_IN", "TRANSFER_CANCEL_IN", "STOCK_TRANSFER", 0L, tr.transferNumber, userId = actor, remarks = reason.ifBlank { "Transfer cancelled" })
                    }
                    li.copy(inTransitQty = 0.0)
                } else li
            }
        } else lines
        godownDao.upsertTransferItems(nextLines)
        val now = nowIso()
        val trail = try { JSONArray(tr.auditTrailJson) } catch (_: Exception) { JSONArray() }
        trail.put(JSONObject().apply { put("status", "CANCELLED"); put("at", now); put("by", actor); put("reason", reason) })
        val updated = tr.copy(
            status = "CANCELLED", cancelledBy = actor, cancelledAt = now,
            rejectionReason = reason.ifBlank { tr.rejectionReason }, auditTrailJson = trail.toString(),
            version = tr.version + 1, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis()
        )
        godownDao.upsertTransfer(updated)
        enqueueGodownOutbox(firmId, "STOCK_TRANSFER", transferId, "UPDATE", transferToJson(updated, nextLines, action = "cancel", reason = reason).toString())
        updated
    }

    // ==================== SMART STOCK LOCATOR & 16 GODOWN REPORTS ====================

    suspend fun searchSmartStockLocator(
        firmId: String,
        companyId: Int,
        query: String = "",
        category: String = "ALL",
        categoryOverrides: Map<Long, String> = emptyMap()
    ): List<SmartStockLocatorResult> {
        ensureFirmStockSeeded(firmId, companyId)
        val q = query.trim().lowercase()
        val cat = category.trim()
        val hasCat = cat.isNotEmpty() && !cat.equals("ALL", ignoreCase = true)
        val items = loadFirmStockItems(firmId, companyId)
            .filter {
                !it.isDeleted && it.isActive && !it.isService &&
                    (!hasCat || StockTransferVoucherHelpers.resolveItemCategory(it, categoryOverrides).equals(cat, ignoreCase = true)) &&
                    (
                        q.isEmpty() ||
                            it.name.lowercase().contains(q) ||
                            it.itemCode.lowercase().contains(q) ||
                            it.barcode.lowercase().contains(q) ||
                            it.brand.lowercase().contains(q) ||
                            it.hsnCode.lowercase().contains(q) ||
                            StockTransferVoucherHelpers.resolveItemCategory(it, categoryOverrides).lowercase().contains(q)
                        )
            }
        val godowns = godownDao.getGodownsForFirm(firmId).associateBy { it.id }
        val allPgs = godownDao.getGodownStockForFirm(firmId)
        return items.map { item ->
            val itemKey = resolveItemSyncKey(item)
            val rows = allPgs.filter {
                godowns.containsKey(it.godownId) &&
                    ((item.id > 0 && it.itemId == item.id) || (itemKey.isNotBlank() && it.serverItemId == itemKey))
            }
                .map { pgs ->
                    val g = godowns[pgs.godownId]
                    SmartLocatorGodownRow(
                        godownId = pgs.godownId,
                        godownCode = g?.code ?: "",
                        godownName = g?.name ?: pgs.godownId,
                        godownType = g?.type ?: "MAIN",
                        onHandQty = roundQty(pgs.onHandQty),
                        reservedQty = roundQty(pgs.reservedQty),
                        availableQty = roundQty(pgs.onHandQty - pgs.reservedQty),
                        damagedQty = roundQty(pgs.damagedQty),
                        inTransitQty = roundQty(pgs.inTransitQty),
                        minStockAlert = if (pgs.minStockAlert > 0) pgs.minStockAlert else item.minStockAlert,
                        reorderLevel = pgs.reorderLevel
                    )
                }
            SmartStockLocatorResult(
                item = item,
                totalOnHand = roundQty(rows.sumOf { it.onHandQty }),
                totalReserved = roundQty(rows.sumOf { it.reservedQty }),
                totalAvailable = roundQty(rows.sumOf { it.availableQty }),
                totalDamaged = roundQty(rows.sumOf { it.damagedQty }),
                totalInTransit = roundQty(rows.sumOf { it.inTransitQty }),
                godownBreakdown = rows
            )
        }
    }

    suspend fun generateGodownReport(
        firmId: String,
        companyId: Int,
        reportId: String,
        filters: GodownReportFilterState = GodownReportFilterState()
    ): GodownReportOutput {
        ensureFirmStockSeeded(firmId, companyId)
        val godowns = godownDao.getGodownsForFirm(firmId)
        val gMap = godowns.associateBy { it.id }
        val filterGid = filters.godownId.takeIf { it.isNotBlank() && !it.equals("ALL", true) }
        val filterCat = filters.category.takeIf { it.isNotBlank() && !it.equals("ALL", true) }?.lowercase()
        val filterType = filters.godownType.takeIf { it.isNotBlank() && !it.equals("ALL", true) }
        val filterStatus = filters.stockStatus.trim().uppercase(Locale.US)
        val hasStatusFilter = filterStatus.isNotEmpty() && filterStatus != "ALL" && filterStatus != "ALL STATUS"
        val q = filters.searchQuery.trim().lowercase()
        val codeQ = filters.codeOrDocQuery.trim().lowercase()
        val items = loadFirmStockItems(firmId, companyId)
        val itemMap = items.associateBy { it.id }
        val itemByServerId = items.mapNotNull { it.serverId?.let { sid -> sid to it } }.toMap()

        fun findItem(itemId: Long, serverId: String): StockItemEntity? =
            itemMap[itemId] ?: itemByServerId[serverId]

        fun matchesStockStatus(onHand: Double, damaged: Double, minAlert: Double): Boolean {
            if (!hasStatusFilter) return true
            val threshold = if (minAlert > 0.0) minAlert else 5.0
            return when (filterStatus) {
                "IN_STOCK", "POSITIVE", "IN STOCK" -> onHand > 0.0001
                "LOW_STOCK", "LOW", "LOW STOCK" -> onHand > 0.0001 && onHand <= threshold
                "ZERO_STOCK", "ZERO", "ZERO STOCK" -> abs(onHand) <= 0.0001
                "NEGATIVE_STOCK", "NEGATIVE", "NEGATIVE STOCK" -> onHand < -0.0001
                "DAMAGED" -> damaged > 0.0001
                else -> true
            }
        }

        fun matchesTransferStatus(status: String): Boolean {
            if (!hasStatusFilter) return true
            val norm = status.trim().uppercase(Locale.US)
            return when (filterStatus) {
                "COMPLETED" -> norm == "COMPLETED"
                "IN_TRANSIT", "IN TRANSIT" -> norm == "IN_TRANSIT" || norm == "DISPATCHED" || norm == "PARTIALLY_RECEIVED" || norm == "RECEIVED"
                "PENDING", "PENDING_APPROVAL" -> norm == "PENDING_APPROVAL" || norm == "DRAFT" || norm == "APPROVED"
                else -> norm == filterStatus
            }
        }

        fun dateInRange(d: String): Boolean {
            val s = d.trim().take(10)
            if (filters.startDate.isNotBlank() && (s.isBlank() || s < filters.startDate)) return false
            if (filters.endDate.isNotBlank() && (s.isBlank() || s > filters.endDate)) return false
            return true
        }

        val allPgs = godownDao.getGodownStockForFirm(firmId)

        return when (reportId) {
            "godown_stock_summary" -> {
                val candidateGodowns = godowns.filter { g ->
                    (filterGid == null || g.id == filterGid) &&
                        (filterType == null || g.type.equals(filterType, ignoreCase = true)) &&
                        (codeQ.isEmpty() || g.code.lowercase().contains(codeQ))
                }
                val rows = candidateGodowns.mapNotNull { g ->
                    val godownMatchesQuery = q.isEmpty() ||
                        "${g.name} ${g.code} ${g.type}".lowercase().contains(q)
                    val baseRows = allPgs.filter { r ->
                        if (r.godownId != g.id) return@filter false
                        val it = findItem(r.itemId, r.serverItemId) ?: return@filter false
                        if (filters.itemId > 0 && it.id != filters.itemId) return@filter false
                        if (filterCat != null && it.category.lowercase() != filterCat) return@filter false
                        true
                    }
                    val matchedRows = if (godownMatchesQuery) {
                        baseRows
                    } else {
                        baseRows.filter { r ->
                            val it = findItem(r.itemId, r.serverItemId)
                            it != null && "${it.name} ${it.itemCode} ${it.barcode}".lowercase().contains(q)
                        }
                    }
                    if (!godownMatchesQuery && matchedRows.isEmpty()) return@mapNotNull null

                    val onHand = roundQty(matchedRows.sumOf { it.onHandQty })
                    val reserved = roundQty(matchedRows.sumOf { it.reservedQty })
                    val available = roundQty(onHand - reserved)
                    val inTransit = roundQty(matchedRows.sumOf { it.inTransitQty })
                    val damaged = roundQty(matchedRows.sumOf { it.damagedQty })
                    val stockVal = roundMoney(
                        matchedRows.sumOf { r ->
                            r.onHandQty * (findItem(r.itemId, r.serverItemId)?.purchasePrice ?: 0.0)
                        }
                    )
                    if (hasStatusFilter && !matchesStockStatus(onHand, damaged, 5.0)) {
                        return@mapNotNull null
                    }
                    mapOf(
                        "godownId" to g.id,
                        "godownCode" to g.code,
                        "godownName" to g.name,
                        "godownType" to g.type,
                        "skuCount" to matchedRows.size.toString(),
                        "onHandQty" to onHand.toString(),
                        "reservedQty" to reserved.toString(),
                        "availableQty" to available.toString(),
                        "inTransitQty" to inTransit.toString(),
                        "damagedQty" to damaged.toString(),
                        "stockValue" to stockVal.toString()
                    )
                }
                val totalOnHand = roundQty(rows.sumOf { it["onHandQty"]?.toDoubleOrNull() ?: 0.0 })
                val totalAvail = roundQty(rows.sumOf { it["availableQty"]?.toDoubleOrNull() ?: 0.0 })
                val totalVal = roundMoney(rows.sumOf { it["stockValue"]?.toDoubleOrNull() ?: 0.0 })
                GodownReportOutput(
                    reportId = reportId,
                    title = "Godown-wise Stock Summary",
                    columns = listOf(
                        GodownReportColumn("godownCode", "Code"),
                        GodownReportColumn("godownName", "Godown Name"),
                        GodownReportColumn("godownType", "Type"),
                        GodownReportColumn("skuCount", "SKUs", true),
                        GodownReportColumn("onHandQty", "On-Hand", true),
                        GodownReportColumn("availableQty", "Available", true),
                        GodownReportColumn("stockValue", "Value", true)
                    ),
                    rows = rows,
                    totals = mapOf(
                        "onHandQty" to totalOnHand,
                        "availableQty" to totalAvail,
                        "stockValue" to totalVal,
                        "godownCount" to rows.size.toDouble()
                    )
                )
            }
            "godown_stock_details" -> {
                val filteredRows = allPgs.filter { r ->
                    if (filterGid != null && r.godownId != filterGid) return@filter false
                    val it = findItem(r.itemId, r.serverItemId) ?: return@filter false
                    val g = gMap[r.godownId]
                    if (filters.itemId > 0 && it.id != filters.itemId) return@filter false
                    if (filterCat != null && it.category.lowercase() != filterCat) return@filter false
                    val alertLevel = if (r.minStockAlert > 0.0) r.minStockAlert else it.minStockAlert
                    if (!matchesStockStatus(r.onHandQty, r.damagedQty, alertLevel)) return@filter false
                    if (codeQ.isNotEmpty()) {
                        val codeHay = "${it.itemCode} ${r.serverItemId} ${g?.code.orEmpty()}".lowercase()
                        if (!codeHay.contains(codeQ)) return@filter false
                    }
                    if (q.isNotEmpty()) {
                        val hay = "${it.name} ${it.itemCode} ${it.barcode} ${it.category} ${g?.name.orEmpty()} ${g?.code.orEmpty()}".lowercase()
                        if (!hay.contains(q)) return@filter false
                    }
                    true
                }.sortedWith(
                    compareBy<ProductGodownStockEntity>(
                        { (findItem(it.itemId, it.serverItemId)?.name ?: "").lowercase() },
                        { (gMap[it.godownId]?.name ?: "").lowercase() }
                    )
                )
                val rows = filteredRows.map { r ->
                    val g = gMap[r.godownId]
                    val it = findItem(r.itemId, r.serverItemId)
                    val sku = it?.itemCode?.ifBlank { r.serverItemId } ?: r.serverItemId
                    mapOf(
                        "itemCode" to (it?.itemCode ?: ""),
                        "sku" to sku,
                        "itemName" to (it?.name ?: ""),
                        "category" to (it?.category ?: ""),
                        "unit" to (it?.unit ?: "PCS"),
                        "godownId" to r.godownId,
                        "godownCode" to (g?.code ?: ""),
                        "godownName" to (g?.name ?: ""),
                        "onHandQty" to roundQty(r.onHandQty).toString(),
                        "reservedQty" to roundQty(r.reservedQty).toString(),
                        "availableQty" to roundQty(r.availableQty).toString(),
                        "inTransitQty" to roundQty(r.inTransitQty).toString(),
                        "damagedQty" to roundQty(r.damagedQty).toString()
                    )
                }
                val totalOnHand = roundQty(rows.sumOf { it["onHandQty"]?.toDoubleOrNull() ?: 0.0 })
                val totalAvail = roundQty(rows.sumOf { it["availableQty"]?.toDoubleOrNull() ?: 0.0 })
                GodownReportOutput(
                    reportId = reportId,
                    title = "Godown Stock Details",
                    columns = listOf(
                        GodownReportColumn("itemCode", "SKU"),
                        GodownReportColumn("itemName", "Product"),
                        GodownReportColumn("godownName", "Godown"),
                        GodownReportColumn("onHandQty", "On-Hand", true),
                        GodownReportColumn("availableQty", "Available", true),
                        GodownReportColumn("inTransitQty", "In-Transit", true)
                    ),
                    rows = rows,
                    totals = mapOf(
                        "onHandQty" to totalOnHand,
                        "availableQty" to totalAvail,
                        "rowCount" to rows.size.toDouble()
                    )
                )
            }
            "godown_transfer_register" -> {
                val allLines = godownDao.getAllTransferItemsForFirm(firmId).groupBy { it.transferId }
                val transfers = godownDao.getTransfersForFirm(firmId)
                    .filter { t ->
                        if (filterGid != null && t.fromGodownId != filterGid && t.toGodownId != filterGid) return@filter false
                        if (!dateInRange(t.transferDate)) return@filter false
                        if (!matchesTransferStatus(t.status)) return@filter false
                        if (codeQ.isNotEmpty() && !t.transferNumber.lowercase().contains(codeQ)) return@filter false
                        val lines = allLines[t.id].orEmpty()
                        if (filterCat != null) {
                            val hasCat = lines.any { l ->
                                findItem(l.itemId, l.serverItemId)?.category?.lowercase() == filterCat
                            }
                            if (!hasCat) return@filter false
                        }
                        if (q.isNotEmpty()) {
                            val fromName = gMap[t.fromGodownId]?.name.orEmpty()
                            val fromCode = gMap[t.fromGodownId]?.code.orEmpty()
                            val toName = gMap[t.toGodownId]?.name.orEmpty()
                            val toCode = gMap[t.toGodownId]?.code.orEmpty()
                            val lineHay = lines.joinToString(" ") { l ->
                                val item = findItem(l.itemId, l.serverItemId)
                                "${l.itemName} ${l.itemCode} ${item?.name.orEmpty()} ${item?.itemCode.orEmpty()}"
                            }
                            val hay = "${t.transferNumber} $fromName $fromCode $toName $toCode ${t.remarks} $lineHay".lowercase()
                            if (!hay.contains(q)) return@filter false
                        }
                        true
                    }
                    .sortedWith(compareByDescending<StockTransferEntity> { it.transferDate }.thenByDescending { it.createdAt })

                val rows = transfers.map { t ->
                    val lines = allLines[t.id].orEmpty()
                    val firstLineName = lines.firstOrNull()?.let { l ->
                        l.itemName.ifBlank { findItem(l.itemId, l.serverItemId)?.name ?: "Stock Item" }
                    } ?: "Stock Transfer"
                    val productSummary = if (lines.size > 1) {
                        "$firstLineName + ${lines.size - 1} more"
                    } else {
                        firstLineName
                    }
                    val totalQty = roundQty(lines.sumOf { it.transferQty })
                    val receivedQty = roundQty(
                        lines.sumOf { l ->
                            if (l.receivedQty > 0.0001) l.receivedQty
                            else if (t.status.equals("COMPLETED", true) || t.status.equals("RECEIVED", true)) l.transferQty
                            else 0.0
                        }
                    )
                    mapOf(
                        "transferId" to t.id,
                        "transferNumber" to t.transferNumber,
                        "transferDate" to t.transferDate,
                        "fromGodownName" to (gMap[t.fromGodownId]?.name ?: t.fromGodownId),
                        "toGodownName" to (gMap[t.toGodownId]?.name ?: t.toGodownId),
                        "status" to t.status,
                        "productSummary" to productSummary,
                        "lineCount" to lines.size.toString(),
                        "totalQty" to totalQty.toString(),
                        "receivedQty" to receivedQty.toString()
                    )
                }
                val sumTransferQty = roundQty(rows.sumOf { it["totalQty"]?.toDoubleOrNull() ?: 0.0 })
                val sumReceivedQty = roundQty(rows.sumOf { it["receivedQty"]?.toDoubleOrNull() ?: 0.0 })
                GodownReportOutput(
                    reportId = reportId,
                    title = "Stock Transfer Register",
                    columns = listOf(
                        GodownReportColumn("transferNumber", "Transfer No"),
                        GodownReportColumn("transferDate", "Date"),
                        GodownReportColumn("fromGodownName", "From"),
                        GodownReportColumn("toGodownName", "To"),
                        GodownReportColumn("status", "Status"),
                        GodownReportColumn("totalQty", "Qty", true),
                        GodownReportColumn("receivedQty", "Received", true)
                    ),
                    rows = rows,
                    totals = mapOf(
                        "transferQty" to sumTransferQty,
                        "receivedQty" to sumReceivedQty,
                        "transferCount" to rows.size.toDouble()
                    )
                )
            }
            "godown_sales_report", "godown_purchase_report" -> {
                val isSale = reportId == "godown_sales_report"
                val vouchers = godownDao.getVouchersForFirm(firmId)
                    .filter { v ->
                        !v.isDeleted &&
                            !v.status.equals("CANCELLED", true) &&
                            v.voucherType == (if (isSale) VoucherType.SALE else VoucherType.PURCHASE) &&
                            dateInRange(v.isoDate)
                    }
                    .sortedWith(compareByDescending<VoucherEntity> { it.isoDate }.thenByDescending { it.createdAt })
                val vLinesByVoucher = godownDao.getVoucherLineItemsForFirm(firmId).groupBy { it.voucherId }
                val pgsByItemAndGodown = allPgs.associateBy { "${it.itemId}|${it.godownId}" }
                val pgsByServerAndGodown = allPgs.filter { it.serverItemId.isNotBlank() }.associateBy { "${it.serverItemId}|${it.godownId}" }
                val fallbackMainGid = defaultMainGodownId(firmId)
                val rows = mutableListOf<Map<String, String>>()
                val matchedVoucherIds = mutableSetOf<Long>()

                for (v in vouchers) {
                    if (codeQ.isNotEmpty() && !v.voucherNumber.lowercase().contains(codeQ)) continue
                    for (li in vLinesByVoucher[v.id].orEmpty()) {
                        val item = findItem(li.itemId, li.serverItemId.orEmpty())
                        if (filters.itemId > 0 && li.itemId != filters.itemId) continue
                        if (filterCat != null && item?.category?.lowercase() != filterCat) continue

                        data class AllocSlice(
                            val godownId: String,
                            val godownNameFallback: String,
                            val qty: Double,
                            val taxable: Double,
                            val total: Double
                        )
                        val slices = mutableListOf<AllocSlice>()
                        val rawTaxable = if (li.taxableAmount > 0.0001) li.taxableAmount else li.totalAmount
                        val parsedAlloc = runCatching {
                            if (li.allocationsJson.isNotBlank() && li.allocationsJson.trim().startsWith("[")) {
                                JSONArray(li.allocationsJson)
                            } else null
                        }.getOrNull()

                        if (parsedAlloc != null && parsedAlloc.length() > 0) {
                            var allocQtySum = 0.0
                            val entries = mutableListOf<Triple<String, String, Double>>()
                            for (idx in 0 until parsedAlloc.length()) {
                                val obj = parsedAlloc.optJSONObject(idx) ?: continue
                                val aGid = obj.optString("godownId").ifBlank { fallbackMainGid }
                                val aGName = obj.optString("godownName")
                                val aQty = obj.optDouble("qty", 0.0)
                                if (aQty > 0.0001) {
                                    allocQtySum += aQty
                                    entries.add(Triple(aGid, aGName, aQty))
                                }
                            }
                            val denom = if (allocQtySum > 0.0001) allocQtySum else li.qty.coerceAtLeast(1.0)
                            for ((aGid, aGName, aQty) in entries) {
                                val ratio = aQty / denom
                                slices.add(
                                    AllocSlice(
                                        godownId = aGid,
                                        godownNameFallback = aGName,
                                        qty = aQty,
                                        taxable = rawTaxable * ratio,
                                        total = li.totalAmount * ratio
                                    )
                                )
                            }
                        }
                        if (slices.isEmpty()) {
                            val gid = li.godownId.ifBlank { v.godownId }.ifBlank { fallbackMainGid }
                            slices.add(
                                AllocSlice(
                                    godownId = gid,
                                    godownNameFallback = li.godownName,
                                    qty = li.qty,
                                    taxable = rawTaxable,
                                    total = li.totalAmount
                                )
                            )
                        }

                        for (slice in slices) {
                            if (filterGid != null && slice.godownId != filterGid) continue
                            val g = gMap[slice.godownId]
                            val gName = g?.name ?: slice.godownNameFallback.ifBlank { "Main Godown" }
                            val gCode = g?.code.orEmpty()
                            if (hasStatusFilter) {
                                val pgs = pgsByItemAndGodown["${li.itemId}|${slice.godownId}"]
                                    ?: li.serverItemId?.let { pgsByServerAndGodown["$it|${slice.godownId}"] }
                                val onHand = pgs?.onHandQty ?: 0.0
                                val damaged = pgs?.damagedQty ?: 0.0
                                val alertLevel = (pgs?.minStockAlert ?: 0.0).takeIf { it > 0.0 } ?: (item?.minStockAlert ?: 5.0)
                                if (!matchesStockStatus(onHand, damaged, alertLevel)) continue
                            }
                            if (q.isNotEmpty()) {
                                val hay = "${li.itemName} ${li.itemCode} ${v.voucherNumber} ${v.partyName} $gName $gCode ${item?.category.orEmpty()}".lowercase()
                                if (!hay.contains(q)) continue
                            }
                            matchedVoucherIds.add(v.id)
                            rows.add(
                                mapOf(
                                    "voucherId" to v.id.toString(),
                                    "docNumber" to v.voucherNumber,
                                    "date" to v.isoDate,
                                    "godownId" to slice.godownId,
                                    "godownCode" to gCode,
                                    "godownName" to gName,
                                    "itemName" to li.itemName,
                                    "itemCode" to li.itemCode,
                                    "category" to (item?.category ?: ""),
                                    "quantity" to roundQty(slice.qty).toString(),
                                    "taxableAmount" to roundMoney(slice.taxable).toString(),
                                    "totalAmount" to roundMoney(slice.total).toString()
                                )
                            )
                        }
                    }
                }
                val sumQty = roundQty(rows.sumOf { it["quantity"]?.toDoubleOrNull() ?: 0.0 })
                val sumTaxable = roundMoney(rows.sumOf { it["taxableAmount"]?.toDoubleOrNull() ?: 0.0 })
                val sumTotal = roundMoney(rows.sumOf { it["totalAmount"]?.toDoubleOrNull() ?: 0.0 })
                GodownReportOutput(
                    reportId = reportId,
                    title = if (isSale) "Godown-wise Sales Report" else "Godown-wise Purchase Report",
                    columns = listOf(
                        GodownReportColumn("docNumber", if (isSale) "Invoice No" else "Bill No"),
                        GodownReportColumn("date", "Date"),
                        GodownReportColumn("godownName", "Godown"),
                        GodownReportColumn("itemName", "Product"),
                        GodownReportColumn("quantity", "Qty", true),
                        GodownReportColumn("taxableAmount", "Taxable", true),
                        GodownReportColumn("totalAmount", "Total", true)
                    ),
                    rows = rows,
                    totals = mapOf(
                        "totalQty" to sumQty,
                        "totalTaxable" to sumTaxable,
                        "totalAmount" to sumTotal,
                        "docCount" to matchedVoucherIds.size.toDouble()
                    )
                )
            }
            else -> GodownReportOutput(reportId, "Godown Report", emptyList(), emptyList(), emptyMap())
        }
    }

    // ==================== OUTBOX & JSON HELPERS ====================

    private suspend fun enqueueGodownOutbox(
        firmId: String,
        entityType: String,
        entityId: String,
        opType: String,
        payloadJson: String
    ) {
        val now = System.currentTimeMillis()
        val idempotencyUuid = UUID.randomUUID().toString()
        dao.insertOutboxOperation(
            OfflineOutboxEntity(
                operationId = "op_${entityType.lowercase()}_${UUID.randomUUID().toString().take(10)}",
                idempotencyKey = idempotencyUuid,
                firmId = firmId,
                entityType = entityType,
                localEntityId = 0L,
                serverEntityId = entityId,
                operationType = opType,
                payloadJson = payloadJson,
                baseVersion = 1,
                status = "PENDING",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun GodownEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("firmId", firmId); put("code", code); put("name", name)
        put("type", type); put("address", address); put("contactPerson", contactPerson)
        put("mobile", mobile); put("isDefault", isDefault)
        put("isDefaultPurchase", isDefaultPurchase); put("isDefaultSales", isDefaultSales)
        put("isActive", isActive); put("isDeleted", isDeleted); put("version", version)
    }

    private fun GodownUserEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("firmId", firmId); put("godownId", godownId); put("userId", userId)
        put("canView", canView); put("canPurchase", canPurchase); put("canSale", canSale)
        put("canTransferOut", canTransferOut); put("canTransferIn", canTransferIn)
        put("canAdjust", canAdjust); put("canApproveTransfer", canApproveTransfer)
        put("isDeleted", isDeleted); put("version", version)
    }

    private fun StockReservationEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("firmId", firmId); put("itemId", serverItemId); put("godownId", godownId)
        put("referenceType", referenceType); put("referenceId", referenceId)
        put("referenceNumber", referenceNumber); put("qty", qty)
        put("fulfilledQty", fulfilledQty); put("status", status); put("remarks", remarks)
        put("createdBy", createdBy); put("isDeleted", isDeleted); put("version", version)
    }

    private fun StockAdjustmentRecordEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("firmId", firmId); put("itemId", serverItemId); put("godownId", godownId)
        put("adjustmentType", adjustmentType); put("quantity", quantity)
        put("unitCost", unitCost); put("reason", reason); put("remarks", remarks)
        put("batchNumber", batchNumber); put("adjustmentDate", adjustmentDate)
        put("createdBy", createdBy); put("version", version)
    }

    private fun StockReconciliationEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("firmId", firmId); put("godownId", godownId)
        put("reconciliationNumber", reconciliationNumber); put("reconciliationDate", reconciliationDate)
        put("status", status); put("itemsJson", itemsJson)
        put("totalVarianceQty", totalVarianceQty); put("totalVarianceValue", totalVarianceValue)
        put("remarks", remarks); put("createdBy", createdBy); put("version", version)
    }

    private fun transferToJson(
        tr: StockTransferEntity,
        lines: List<StockTransferItemEntity>,
        action: String? = null,
        reason: String? = null,
        receivedItems: List<TransferReceiveLineRequest>? = null
    ): JSONObject {
        val arr = JSONArray()
        for (l in lines) {
            arr.put(JSONObject().apply {
                put("id", l.id); put("itemId", l.serverItemId); put("itemName", l.itemName)
                put("itemCode", l.itemCode); put("barcode", l.barcode); put("unit", l.unit)
                put("transferQty", l.transferQty); put("dispatchedQty", l.dispatchedQty)
                put("receivedQty", l.receivedQty); put("damagedQty", l.damagedQty)
                put("inTransitQty", l.inTransitQty); put("unitCost", l.unitCost)
                put("batchNumber", l.batchNumber); put("remarks", l.remarks)
                val serials = try { JSONArray(l.serialNumbersJson.ifBlank { "[]" }) } catch (_: Exception) { JSONArray() }
                if (serials.length() > 0) {
                    put("serialNumbers", serials)
                }
            })
        }
        return JSONObject().apply {
            put("id", tr.id); put("firmId", tr.firmId); put("transferNumber", tr.transferNumber)
            put("transferDate", tr.transferDate); put("fromGodownId", tr.fromGodownId)
            put("toGodownId", tr.toGodownId); put("status", tr.status)
            if (!action.isNullOrBlank()) put("action", action)
            if (!reason.isNullOrBlank()) put("reason", reason)
            put("remarks", tr.remarks); put("rejectionReason", tr.rejectionReason)
            put("createdBy", tr.createdBy); put("approvedBy", tr.approvedBy)
            put("approvedAt", tr.approvedAt); put("dispatchedBy", tr.dispatchedBy)
            put("dispatchedAt", tr.dispatchedAt); put("receivedBy", tr.receivedBy)
            put("receivedAt", tr.receivedAt); put("completedAt", tr.completedAt)
            put("cancelledBy", tr.cancelledBy); put("cancelledAt", tr.cancelledAt)
            put("auditTrailJson", tr.auditTrailJson); put("version", tr.version)
            put("items", arr)
            if (!receivedItems.isNullOrEmpty()) {
                val recArr = JSONArray()
                for (r in receivedItems) {
                    recArr.put(JSONObject().apply {
                        put("itemId", r.serverItemId.ifBlank { "local_item_${r.itemId}" })
                        put("receivedQty", r.receiveQty)
                        put("damagedQty", r.damagedQty)
                        if (r.serialNumbers.isNotEmpty()) {
                            put("serialNumbers", JSONArray(r.serialNumbers))
                        }
                    })
                }
                put("receivedItems", recArr)
            }
        }
    }
}
