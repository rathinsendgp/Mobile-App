package com.example.domain

import com.example.data.FirmSettingsEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Canonical date conversion and Windows-compatible document series helper.
 *
 * CRITICAL LOCKED-WINDOWS ADAPTATION:
 * The locked Windows Host `processHostSyncPush` falls back to timestamp-based numbers
 * (`INV-482910`) if `invoiceNo`/`billNo`/`voucherNo` is empty or starts with `OFF-`/`TEMP-`.
 * By keeping `OFF-...` strictly in `localTempRef` and passing the firm's base series hint
 * (e.g., `INV-0001`, `PB-0001`, `REC-0001`, `PMT-0001`, `CN-0001`, `DN-0001`), the locked
 * Windows Host invokes `resolveNextSeriesNumberForSave` and allocates exact sequential `MAX+1`
 * numbers (`INV-0001`, `INV-0002`, ...) with zero gaps or jumps.
 */
object DateAndSeriesUtils {

    private val ISO_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val PARSE_FORMATS = listOf(
        "yyyy-MM-dd",
        "dd/MM/yyyy",
        "dd-MM-yyyy",
        "dd MMM, yy",
        "dd MMM, yyyy",
        "dd MMM yyyy",
        "dd MMMM yyyy"
    )

    fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun todayDisplayDate(): String = SimpleDateFormat("dd MMM, yy", Locale.ENGLISH).format(Date())

    fun nowTimeLabel(): String = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())

    fun toIsoDateOrNull(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (ISO_REGEX.matches(clean)) return clean
        val isoPrefix = clean.take(10)
        if (ISO_REGEX.matches(isoPrefix)) return isoPrefix
        for (pattern in PARSE_FORMATS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val parsed = sdf.parse(clean)
                if (parsed != null) {
                    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun toIsoDate(raw: String?): String {
        return toIsoDateOrNull(raw) ?: todayIsoDate()
    }

    fun formatDisplayDate(isoOrLabel: String?): String {
        val iso = toIsoDate(isoOrLabel)
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)
            if (d != null) SimpleDateFormat("dd MMM, yy", Locale.ENGLISH).format(d) else iso
        } catch (_: Exception) {
            iso
        }
    }

    data class DocSeriesSpec(
        val key: String,
        val label: String,
        val voucherType: String,
        val defaultPrefix: String
    )

    data class DocSeriesConfig(
        val prefix: String,
        val startingNumber: Int = 1,
        val nextNumber: Int = 1,
        val digits: Int = 4
    ) {
        fun preview(effectiveNext: Int = nextNumber): String = formatDocNumber(prefix, effectiveNext, digits)
    }

    /** Canonical 11 document types matching Windows EXE TransactionSettingsTab & docNumberService.ts */
    val CANONICAL_DOC_SPECS: List<DocSeriesSpec> = listOf(
        DocSeriesSpec("saleInvoice", "Sale Invoice", VoucherType.SALE, "INV-"),
        DocSeriesSpec("saleOrder", "Sale Order", VoucherType.SALE_ORDER, "SO-"),
        DocSeriesSpec("estimateQuotation", "Estimate / Quotation", VoucherType.ESTIMATE, "EST-"),
        DocSeriesSpec("deliveryChallan", "Delivery Challan", VoucherType.DELIVERY_CHALLAN, "DC-"),
        DocSeriesSpec("paymentOut", "Payment Voucher (Out)", VoucherType.PAY_OUT, "PMT-"),
        DocSeriesSpec("debitNote", "Purchase Return / Debit Note", VoucherType.DEBIT_NOTE, "DN-"),
        DocSeriesSpec("creditNote", "Credit Note / Sale Return", VoucherType.CREDIT_NOTE, "CN-"),
        DocSeriesSpec("purchaseOrder", "Purchase Order", VoucherType.PURCHASE_ORDER, "PO-"),
        DocSeriesSpec("proformaInvoice", "Proforma Invoice", VoucherType.PROFORMA_INVOICE, "PI-"),
        DocSeriesSpec("paymentIn", "Payment Receipt (In)", VoucherType.PAY_IN, "REC-"),
        DocSeriesSpec("purchaseBill", "Purchase Bill", VoucherType.PURCHASE, "PB-")
    )

    fun docTypeKeyForVoucherType(voucherType: String): String = when (voucherType) {
        VoucherType.SALE -> "saleInvoice"
        VoucherType.SALE_ORDER -> "saleOrder"
        VoucherType.ESTIMATE -> "estimateQuotation"
        VoucherType.DELIVERY_CHALLAN -> "deliveryChallan"
        VoucherType.PAY_OUT -> "paymentOut"
        VoucherType.DEBIT_NOTE -> "debitNote"
        VoucherType.CREDIT_NOTE -> "creditNote"
        VoucherType.PURCHASE_ORDER -> "purchaseOrder"
        VoucherType.PROFORMA_INVOICE -> "proformaInvoice"
        VoucherType.PAY_IN -> "paymentIn"
        VoucherType.PURCHASE -> "purchaseBill"
        else -> "saleInvoice"
    }

    fun formatDocNumber(prefix: String, sequenceNumber: Int, digits: Int): String {
        val safeNum = sequenceNumber.coerceAtLeast(1)
        val safeDigits = digits.coerceIn(3, 6)
        return "${prefix}${safeNum.toString().padStart(safeDigits, '0')}"
    }

    private fun prefixFromSettingsColumn(docKey: String, settings: FirmSettingsEntity?): String {
        val spec = CANONICAL_DOC_SPECS.find { it.key == docKey }
        val fallback = spec?.defaultPrefix ?: "DOC-"
        if (settings == null) return fallback
        val raw = when (docKey) {
            "saleInvoice" -> settings.salePrefix
            "saleOrder" -> settings.saleOrderPrefix
            "estimateQuotation" -> settings.estimatePrefix
            "deliveryChallan" -> settings.deliveryChallanPrefix
            "paymentOut" -> settings.paymentOutPrefix
            "debitNote" -> settings.debitNotePrefix
            "creditNote" -> settings.creditNotePrefix
            "purchaseOrder" -> settings.purchaseOrderPrefix
            "proformaInvoice" -> settings.proformaPrefix
            "paymentIn" -> settings.paymentInPrefix
            "purchaseBill" -> settings.purchasePrefix
            else -> fallback
        }
        return raw.ifBlank { fallback }
    }

    fun parseDocConfigs(settings: FirmSettingsEntity?): Map<String, DocSeriesConfig> {
        val jsonMap = mutableMapOf<String, DocSeriesConfig>()
        val rawJson = settings?.docConfigsJson?.trim().orEmpty()
        if (rawJson.startsWith("{")) {
            try {
                val obj = org.json.JSONObject(rawJson)
                for (spec in CANONICAL_DOC_SPECS) {
                    val item = obj.optJSONObject(spec.key) ?: continue
                    val pfx = item.optString("prefix", "").ifBlank { prefixFromSettingsColumn(spec.key, settings) }
                    val start = item.optInt("startingNumber", 1).coerceAtLeast(1)
                    val next = item.optInt("nextNumber", start).coerceAtLeast(start)
                    val digits = item.optInt("digits", 4).coerceIn(3, 6)
                    jsonMap[spec.key] = DocSeriesConfig(pfx, start, next, digits)
                }
            } catch (_: Exception) {}
        }
        return CANONICAL_DOC_SPECS.associate { spec ->
            val fromJson = jsonMap[spec.key]
            val pfx = fromJson?.prefix ?: prefixFromSettingsColumn(spec.key, settings)
            val start = fromJson?.startingNumber ?: 1
            val next = fromJson?.nextNumber ?: start
            val digits = fromJson?.digits ?: 4
            spec.key to DocSeriesConfig(pfx, start, next, digits)
        }
    }

    fun serializeDocConfigs(configs: Map<String, DocSeriesConfig>): String {
        val root = org.json.JSONObject()
        for (spec in CANONICAL_DOC_SPECS) {
            val cfg = configs[spec.key] ?: DocSeriesConfig(spec.defaultPrefix)
            val obj = org.json.JSONObject()
            obj.put("prefix", cfg.prefix)
            obj.put("startingNumber", cfg.startingNumber.coerceAtLeast(1))
            obj.put("nextNumber", cfg.nextNumber.coerceAtLeast(cfg.startingNumber.coerceAtLeast(1)))
            obj.put("digits", cfg.digits.coerceIn(3, 6))
            root.put(spec.key, obj)
        }
        return root.toString()
    }

    fun applyDocConfigsToFirmSettings(
        settings: FirmSettingsEntity,
        configs: Map<String, DocSeriesConfig>
    ): FirmSettingsEntity {
        return settings.copy(
            salePrefix = configs["saleInvoice"]?.prefix ?: settings.salePrefix,
            saleOrderPrefix = configs["saleOrder"]?.prefix ?: settings.saleOrderPrefix,
            estimatePrefix = configs["estimateQuotation"]?.prefix ?: settings.estimatePrefix,
            deliveryChallanPrefix = configs["deliveryChallan"]?.prefix ?: settings.deliveryChallanPrefix,
            paymentOutPrefix = configs["paymentOut"]?.prefix ?: settings.paymentOutPrefix,
            debitNotePrefix = configs["debitNote"]?.prefix ?: settings.debitNotePrefix,
            creditNotePrefix = configs["creditNote"]?.prefix ?: settings.creditNotePrefix,
            purchaseOrderPrefix = configs["purchaseOrder"]?.prefix ?: settings.purchaseOrderPrefix,
            proformaPrefix = configs["proformaInvoice"]?.prefix ?: settings.proformaPrefix,
            paymentInPrefix = configs["paymentIn"]?.prefix ?: settings.paymentInPrefix,
            purchasePrefix = configs["purchaseBill"]?.prefix ?: settings.purchasePrefix,
            docConfigsJson = serializeDocConfigs(configs)
        )
    }

    fun resolveDocSeriesConfig(
        voucherType: String,
        settings: FirmSettingsEntity? = null
    ): DocSeriesConfig {
        val key = docTypeKeyForVoucherType(voucherType)
        return parseDocConfigs(settings)[key]
            ?: DocSeriesConfig(prefix = prefixFromSettingsColumn(key, settings))
    }

    /**
     * Exact Windows EXE rule (docNumberAllocator.ts:calculateSmartNextNumber & sqliteInvoiceRepository.ts):
     * - Retained docs = non-deleted docs of same voucherType matching configured prefix (case-insensitive).
     *   CANCELLED rows with isDeleted == false still reserve their number for GST/audit compliance.
     * - If 0 retained docs match prefix -> configured startingNumber.
     * - Otherwise -> max(startingNumber, maxRetainedSeq + 1).
     */
    fun computeSmartNextNumber(
        voucherType: String,
        config: DocSeriesConfig,
        existingVouchers: List<VoucherEntity>
    ): Int {
        val pfx = config.prefix
        var maxSeq = 0
        for (v in existingVouchers) {
            if (v.voucherType != voucherType || v.isDeleted) continue
            val doc = (v.officialDocNo?.ifBlank { null } ?: v.voucherNumber).trim()
            if (doc.startsWith("OFF-", ignoreCase = true) || doc.startsWith("TEMP-", ignoreCase = true)) continue
            if (pfx.isEmpty() || doc.startsWith(pfx, ignoreCase = true)) {
                val remainder = if (pfx.isEmpty()) doc else doc.substring(pfx.length)
                val num = remainder.toIntOrNull()
                if (num != null && num > maxSeq) maxSeq = num
            }
        }
        val floorStart = config.startingNumber.coerceAtLeast(1)
        val computed = if (maxSeq > 0) maxOf(floorStart, maxSeq + 1) else floorStart
        return maxOf(computed, config.nextNumber.coerceAtLeast(floorStart))
    }

    /**
     * Returns `<configuredPrefix><paddedStart>` strictly honoring FirmSettingsEntity's configured
     * prefix, startingNumber, and digits. Only falls back to inferring from existing synced docs
     * when `settings == null`.
     */
    fun hostBaseSeriesHint(
        voucherType: String,
        settings: FirmSettingsEntity? = null,
        existingVouchers: List<VoucherEntity> = emptyList()
    ): String {
        if (settings != null) {
            val cfg = resolveDocSeriesConfig(voucherType, settings)
            return formatDocNumber(cfg.prefix, cfg.startingNumber, cfg.digits)
        }
        val sampleOfficial = existingVouchers
            .asSequence()
            .filter { it.voucherType == voucherType && !it.officialDocNo.isNullOrBlank() && !it.officialDocNo.startsWith("OFF-") }
            .mapNotNull { it.officialDocNo?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .firstOrNull()
        if (sampleOfficial != null) {
            val m = Regex("""^(.*?)(\d+)$""").matchEntire(sampleOfficial)
            if (m != null) {
                val pfx = m.groupValues[1]
                val digitsLen = m.groupValues[2].length.coerceIn(3, 6)
                if (pfx.isNotEmpty() && !pfx.startsWith("OFF-") && !pfx.startsWith("TEMP-")) {
                    return pfx + "1".padStart(digitsLen, '0')
                }
            }
        }
        val cfg = resolveDocSeriesConfig(voucherType, null)
        return formatDocNumber(cfg.prefix, cfg.startingNumber, cfg.digits)
    }

    /** Computes next local sequential preview number honoring Prefix, Start, Next No., and Digits. */
    fun nextLocalSequentialNumber(
        voucherType: String,
        settings: FirmSettingsEntity? = null,
        existingVouchers: List<VoucherEntity> = emptyList()
    ): String {
        val cfg = resolveDocSeriesConfig(voucherType, settings)
        val nextSeq = computeSmartNextNumber(voucherType, cfg, existingVouchers)
        return formatDocNumber(cfg.prefix, nextSeq, cfg.digits)
    }

    fun isDuplicateDocNumber(
        voucherType: String,
        candidateDocNo: String,
        existingVouchers: List<VoucherEntity>,
        excludeVoucherId: Long? = null
    ): Boolean {
        val clean = candidateDocNo.trim()
        if (clean.isEmpty() || clean.startsWith("OFF-", ignoreCase = true)) return false
        return existingVouchers.any { v ->
            !v.isDeleted &&
                v.voucherType == voucherType &&
                (excludeVoucherId == null || v.id != excludeVoucherId) &&
                (v.voucherNumber.equals(clean, ignoreCase = true) ||
                    (v.officialDocNo != null && v.officialDocNo.equals(clean, ignoreCase = true)))
        }
    }

    /**
     * Resolves the authoritative human-readable document number for display, PDFs, filenames,
     * and WhatsApp sharing. Prefers confirmed Host [VoucherEntity.officialDocNo] (if non-OFF/TEMP),
     * then [VoucherEntity.voucherNumber], falling back only as last resort to [VoucherEntity.localTempRef]
     * or `DOC-<id>`.
     */
    fun resolveDisplayDocNo(voucher: VoucherEntity): String {
        val official = voucher.officialDocNo?.trim().orEmpty()
        if (official.isNotEmpty() &&
            !official.startsWith("OFF-", ignoreCase = true) &&
            !official.startsWith("TEMP-", ignoreCase = true)
        ) {
            return official
        }
        val local = voucher.voucherNumber.trim()
        if (local.isNotEmpty() &&
            !local.startsWith("OFF-", ignoreCase = true) &&
            !local.startsWith("TEMP-", ignoreCase = true)
        ) {
            return local
        }
        if (local.isNotEmpty()) return local
        return voucher.localTempRef?.trim().orEmpty().ifBlank { "DOC-${voucher.id}" }
    }
}
