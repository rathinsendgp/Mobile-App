package com.example.domain

import com.example.data.JournalLineEntity
import com.example.data.JournalVoucherEntity
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import java.util.Locale
import kotlin.math.abs

enum class DataCheckSeverity { PASS, WARNING, ERROR }

data class DataIntegrityCheckResult(
    val id: String,
    val title: String,
    val category: String,
    val severity: DataCheckSeverity,
    val summary: String,
    val details: List<String> = emptyList()
)

data class DataIntegrityReport(
    val checks: List<DataIntegrityCheckResult>,
    val passedCount: Int,
    val warningCount: Int,
    val errorCount: Int,
    val checkedParties: Int,
    val checkedItems: Int,
    val checkedVouchers: Int,
    val checkedJournals: Int,
    val generatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure, read-only data consistency verifier matching Windows Verify My Data checks.
 * NEVER mutates or deletes any business records.
 */
object DataIntegrityVerifier {

    private val gstinRegex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")

    fun runAudit(
        parties: List<PartyEntity>,
        partyGroups: List<PartyGroupEntity>,
        stockItems: List<StockItemEntity>,
        vouchers: List<VoucherEntity>,
        voucherLineItems: List<VoucherLineItemEntity>,
        journalVouchers: List<JournalVoucherEntity>,
        journalLines: List<JournalLineEntity>,
        pendingOutboxCount: Int = 0,
        failedOutboxCount: Int = 0,
        openConflictCount: Int = 0
    ): DataIntegrityReport {
        val checks = mutableListOf<DataIntegrityCheckResult>()

        // 1. Duplicate Parties (name / GSTIN)
        val partyNameGroups = parties.groupBy { it.name.trim().lowercase(Locale.US) }.filter { it.key.isNotBlank() && it.value.size > 1 }
        val partyGstinGroups = parties.filter { it.gstin.isNotBlank() }
            .groupBy { it.gstin.trim().uppercase(Locale.US) }
            .filter { it.value.size > 1 }
        val dupPartyDetails = buildList {
            partyNameGroups.forEach { (_, list) -> add("Duplicate party name: ${list.first().name} (${list.size} records)") }
            partyGstinGroups.forEach { (gstin, list) -> add("Duplicate GSTIN $gstin: ${list.joinToString { it.name }}") }
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "dup_parties",
                title = "Duplicate Parties Check",
                category = "Parties",
                severity = if (dupPartyDetails.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.WARNING,
                summary = if (dupPartyDetails.isEmpty()) "No duplicate party names or GSTINs across ${parties.size} parties" else "${dupPartyDetails.size} duplicate party issue(s) found",
                details = dupPartyDetails
            )
        )

        // 2. Invalid Party GSTIN Format
        val invalidGstins = parties.filter { it.gstin.isNotBlank() && !gstinRegex.matches(it.gstin.trim().uppercase(Locale.US)) }
            .map { "${it.name}: invalid GSTIN \"${it.gstin}\"" }
        checks.add(
            DataIntegrityCheckResult(
                id = "gstin_format",
                title = "Party GSTIN Format Validation",
                category = "GST Compliance",
                severity = if (invalidGstins.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.ERROR,
                summary = if (invalidGstins.isEmpty()) "All recorded party GSTINs match 15-character GST format" else "${invalidGstins.size} party record(s) have invalid GSTIN format",
                details = invalidGstins
            )
        )

        // 3. Party Group Linkage Check
        val validGroupNorms = partyGroups.filter { !it.isDeleted }.map { it.name.trim().lowercase(Locale.US) }.toSet()
        val unlinkedGroupParties = if (partyGroups.isNotEmpty()) {
            parties.filter { p ->
                val g = p.partyGroup.trim()
                g.isNotBlank() && !g.equals("General", true) && g.lowercase(Locale.US) !in validGroupNorms
            }.map { "${it.name}: references unlinked group \"${it.partyGroup}\"" }
        } else emptyList()
        checks.add(
            DataIntegrityCheckResult(
                id = "party_group_refs",
                title = "Party Group Reference Integrity",
                category = "Parties",
                severity = if (unlinkedGroupParties.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.WARNING,
                summary = if (unlinkedGroupParties.isEmpty()) "All party group assignments are consistent (${partyGroups.size} groups)" else "${unlinkedGroupParties.size} party record(s) reference missing/unlinked groups",
                details = unlinkedGroupParties
            )
        )

        // 4. Duplicate Items & Duplicate Barcodes
        val dupItemNames = stockItems.groupBy { it.name.trim().lowercase(Locale.US) }.filter { it.key.isNotBlank() && it.value.size > 1 }
        val dupBarcodes = stockItems.filter { it.barcode.isNotBlank() }
            .groupBy { it.barcode.trim().lowercase(Locale.US) }
            .filter { it.value.size > 1 }
        val dupItemDetails = buildList {
            dupItemNames.forEach { (_, list) -> add("Duplicate item name: ${list.first().name} (${list.size} records)") }
            dupBarcodes.forEach { (code, list) -> add("Duplicate barcode $code: ${list.joinToString { it.name }}") }
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "dup_items",
                title = "Duplicate Items & Barcodes Check",
                category = "Inventory",
                severity = if (dupItemDetails.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.ERROR,
                summary = if (dupItemDetails.isEmpty()) "No duplicate item names or barcodes across ${stockItems.size} items" else "${dupItemDetails.size} duplicate item/barcode conflict(s) found",
                details = dupItemDetails
            )
        )

        // 5. Negative Stock & Invalid Prices
        val negStockDetails = buildList {
            stockItems.filter { it.trackInventory && !it.isService && it.stockQuantity < -0.0001 }
                .forEach { add("${it.name}: negative stock (${String.format(Locale.US, "%.2f", it.stockQuantity)} ${it.unit})") }
            stockItems.filter { it.salePrice < 0.0 || it.purchasePrice < 0.0 }
                .forEach { add("${it.name}: negative price detected") }
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "stock_sanity",
                title = "Stock Quantity & Pricing Sanity",
                category = "Inventory",
                severity = if (negStockDetails.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.WARNING,
                summary = if (negStockDetails.isEmpty()) "No negative stock or invalid prices detected" else "${negStockDetails.size} stock/pricing anomaly(ies) found",
                details = negStockDetails
            )
        )

        // 6. Voucher Party & Line-Item Reference Check
        val partyIdSet = parties.map { it.id }.toSet()
        val itemIdSet = stockItems.map { it.id }.toSet()
        val voucherRefIssues = buildList {
            vouchers.filter { !it.isDeleted && it.partyId > 0L && it.partyId !in partyIdSet }
                .forEach { add("${it.voucherType} #${it.voucherNumber}: references missing partyId=${it.partyId} (${it.partyName})") }
            voucherLineItems.filter { it.itemId > 0L && it.itemId !in itemIdSet }
                .take(20)
                .forEach { add("Line item \"${it.itemName}\" (voucher #${it.voucherId}) references missing/deleted itemId=${it.itemId}") }
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "voucher_refs",
                title = "Voucher & Line-Item References",
                category = "Transactions",
                severity = if (voucherRefIssues.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.WARNING,
                summary = if (voucherRefIssues.isEmpty()) "All ${vouchers.size} vouchers & ${voucherLineItems.size} lines have valid references" else "${voucherRefIssues.size} missing reference warning(s) found",
                details = voucherRefIssues
            )
        )

        // 7. Double-Entry Journal Balance Check
        val linesByJv = journalLines.groupBy { it.journalVoucherId }
        val unbalancedJournals = journalVouchers.filter { !it.isVoided }.mapNotNull { jv ->
            val lines = linesByJv[jv.id].orEmpty()
            val dr = lines.sumOf { it.debit }
            val cr = lines.sumOf { it.credit }
            if (abs(dr - cr) > 0.02) {
                "JV #${jv.voucherNo} (${jv.sourceDocNo}): Dr=${String.format(Locale.US, "%.2f", dr)} vs Cr=${String.format(Locale.US, "%.2f", cr)}"
            } else null
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "journal_balance",
                title = "Double-Entry Journal Balance",
                category = "Accounting",
                severity = if (unbalancedJournals.isEmpty()) DataCheckSeverity.PASS else DataCheckSeverity.ERROR,
                summary = if (unbalancedJournals.isEmpty()) "All ${journalVouchers.count { !it.isVoided }} active journal entries are balanced (Dr = Cr)" else "${unbalancedJournals.size} unbalanced journal entry(ies) detected",
                details = unbalancedJournals
            )
        )

        // 8. Sync Outbox & Conflict Health
        val syncIssues = buildList {
            if (openConflictCount > 0) add("$openConflictCount open sync conflict(s) require manual resolution")
            if (failedOutboxCount > 0) add("$failedOutboxCount failed sync operation(s) in outbox")
            if (pendingOutboxCount > 0) add("$pendingOutboxCount pending offline operation(s) waiting to sync")
        }
        val syncSeverity = when {
            openConflictCount > 0 || failedOutboxCount > 0 -> DataCheckSeverity.ERROR
            pendingOutboxCount > 0 -> DataCheckSeverity.WARNING
            else -> DataCheckSeverity.PASS
        }
        checks.add(
            DataIntegrityCheckResult(
                id = "sync_health",
                title = "Host Sync & Outbox Queue Health",
                category = "Synchronization",
                severity = syncSeverity,
                summary = if (syncIssues.isEmpty()) "Sync queue is clean (0 pending, 0 failed, 0 conflicts)" else syncIssues.joinToString(" • "),
                details = syncIssues
            )
        )

        return DataIntegrityReport(
            checks = checks,
            passedCount = checks.count { it.severity == DataCheckSeverity.PASS },
            warningCount = checks.count { it.severity == DataCheckSeverity.WARNING },
            errorCount = checks.count { it.severity == DataCheckSeverity.ERROR },
            checkedParties = parties.size,
            checkedItems = stockItems.size,
            checkedVouchers = vouchers.size,
            checkedJournals = journalVouchers.count { !it.isVoided }
        )
    }
}
