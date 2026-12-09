package com.example.util

import android.content.Context
import com.example.data.FirmSettingsEntity
import com.example.data.VoucherType
import com.example.ui.screens.settings.SettingsPrefsStore
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Authoritative Android Print Settings model, 18-format Certified PDF Layout Library,
 * 25-column Item Table customization schema, and 12-document-type mapping.
 *
 * Persists per-firm in both `SettingsPrefsStore` (firmKey-scoped SharedPreferences)
 * and `FirmSettingsEntity.extraSettingsJson["printSettings"]` (Room + LAN Sync).
 */
data class CertifiedTemplateOption(
    val id: String,
    val name: String,
    val cardName: String,
    val description: String,
    val category: String,
    val paperSizes: List<String>,
    val accentColorHex: Long,
    val available: Boolean,
    val isPopular: Boolean = false
)

data class DocumentPrintSpec(
    val voucherType: String,
    val titleKey: String,
    val defaultTitle: String,
    val docNumberLabel: String,
    val isPurchase: Boolean,
    val isTaxStatutoryDoc: Boolean,
    val usesValidUntil: Boolean = false,
    val showsSavingsBanner: Boolean = false,
    val isPaymentDoc: Boolean = false
)

data class PrintColumnConfig(
    val key: String,
    val title: String,
    val show: Boolean,
    val width: Int,
    val category: String
)

/**
 * Firm-level master feature locks from Item Settings (`item_settings`).
 * Columns whose master feature is OFF are clearly marked `Master OFF` in Column Customization
 * and excluded from rendered PDF tables so empty tracking columns never clutter invoices.
 */
data class PrintColumnMasterLocks(
    val batchEnabled: Boolean = false,
    val expiryEnabled: Boolean = false,
    val mfgDateEnabled: Boolean = true,
    val modelNoEnabled: Boolean = true,
    val sizeColorEnabled: Boolean = true,
    val hsnEnabled: Boolean = true
) {
    fun isMasterOff(colKey: String): Boolean = when (colKey) {
        "col_batch" -> !batchEnabled
        "col_exp" -> !expiryEnabled
        "col_mfg" -> !mfgDateEnabled
        "col_model" -> !modelNoEnabled
        "col_size" -> !sizeColorEnabled
        "col_hsn" -> !hsnEnabled
        else -> false
    }
}

data class WindowsPrintSettings(
    val printerType: String = "laser",              // "laser" | "thermal"
    val templateId: String = "modern",              // "modern" | "tally" | "landscape" | "minimal" | "executive" | "thermal_3inch" | "thermal_2inch"
    val thermalWidth: String = "80mm",              // "80mm" | "58mm"
    val masterOption: String = "A4_PORTRAIT",       // "A4_PORTRAIT" | "A4_LANDSCAPE" | "A5_PORTRAIT" | "A5_LANDSCAPE"
    val companyNameSize: String = "Medium (13pt)",  // "Small (11pt)" | "Medium (13pt)" | "Large (16pt)"
    val invoiceTextSize: String = "Standard (9.5pt)", // "Compact (8pt)" | "Standard (9.5pt)" | "Large (11pt)"
    val topMarginMm: Int = 0,                       // 0..50 mm
    val printLegalName: Boolean = true,
    val printLogo: Boolean = true,
    val includeGstin: Boolean = true,
    val includeContactEmail: Boolean = true,
    val copyStampMode: String = "NONE",             // "NONE" | "ORIGINAL" | "DUPLICATE" | "TRIPLICATE"
    val stretchItemTable: Boolean = false,
    val showProductImage: Boolean = false,
    val showQuantitySummation: Boolean = true,
    val displayDecimals: Boolean = true,
    val displayDecimalPlaces: Int = 2,
    val minLineRows: Int = 0,                       // 0..50
    val displayTaxSummary: Boolean = true,
    val printAmountInWords: Boolean = true,
    val includeYouSavedBanner: Boolean = true,
    val showTotalMrpDiscount: Boolean = true,
    val showBankQr: Boolean = true,
    val printTerms: Boolean = true,
    val defaultTermsText: String = DEFAULT_TERMS_TEXT,
    val printDispatchVerification: Boolean = false,
    val showSignatoryBox: Boolean = true,
    val showRoundOffLine: Boolean = true,
    val showPrevClosingBal: Boolean = false,
    val showDeclaration: Boolean = true,
    val authSignatoryName: String = "Authorized Signatory",
    val signatoryRole: String = "",
    val signatoryActive: Boolean = true,
    val signatureImage: String? = null,
    val signatureFileName: String = "",
    val preparedByName: String = "",
    val checkedByName: String = "",
    val docTitles: Map<String, String> = DEFAULT_DOC_TITLES,
    val columns: List<PrintColumnConfig> = defaultPrintColumns(),
    val updatedAt: Long = 0L
) {
    val isThermal: Boolean
        get() = printerType.equals("thermal", ignoreCase = true) ||
            templateId == "thermal_3inch" || templateId == "thermal_2inch"

    val effectiveMasterOption: String
        get() = if (!isThermal && templateId == "landscape") {
            if (masterOption.startsWith("A5")) "A5_LANDSCAPE" else "A4_LANDSCAPE"
        } else {
            masterOption
        }

    val effectiveThermalWidth: String
        get() = when {
            templateId == "thermal_2inch" -> "58mm"
            templateId == "thermal_3inch" -> "80mm"
            thermalWidth == "58mm" -> "58mm"
            else -> "80mm"
        }

    val effectiveDecimalPlaces: Int
        get() = if (displayDecimals) displayDecimalPlaces.coerceIn(1, 4) else 0

    val companyNamePt: Float
        get() = when {
            companyNameSize.contains("11") || companyNameSize.startsWith("Small", true) -> 11f
            companyNameSize.contains("16") || companyNameSize.startsWith("Large", true) -> 16f
            else -> 13f
        }

    val invoiceBodyPt: Float
        get() = when {
            invoiceTextSize.contains("8") || invoiceTextSize.startsWith("Compact", true) -> 8f
            invoiceTextSize.contains("11") || invoiceTextSize.startsWith("Large", true) -> 10.5f
            else -> 9.2f
        }

    val copyStampLabel: String
        get() = when (copyStampMode.uppercase(Locale.US)) {
            "ORIGINAL" -> "Original for Recipient"
            "DUPLICATE" -> "Duplicate for Transporter"
            "TRIPLICATE" -> "Triplicate for Supplier"
            else -> ""
        }

    fun resolveDocumentTitle(voucherType: String, isBillOfSupply: Boolean = false): String {
        val norm = voucherType.trim().uppercase(Locale.US)
        if (norm == "EXPENSE" || norm == "EXPENSE VOUCHER") {
            return "EXPENSE VOUCHER"
        }
        val spec = WindowsPrintCatalog.resolveDocSpec(voucherType, isBillOfSupply)
        val custom = docTitles[spec.titleKey]?.trim()
        return if (!custom.isNullOrBlank()) custom.uppercase(Locale.US) else spec.defaultTitle
    }

    fun toJson(): JSONObject {
        val titlesObj = JSONObject()
        docTitles.forEach { (k, v) -> titlesObj.put(k, v) }
        val colsArr = JSONArray()
        columns.forEach { c ->
            colsArr.put(
                JSONObject().apply {
                    put("key", c.key)
                    put("title", c.title)
                    put("show", if (c.key == "col_name") true else c.show)
                    put("width", c.width.coerceIn(20, 500))
                    put("category", c.category)
                }
            )
        }
        val opt = effectiveMasterOption
        val pageSizeShort = if (opt.startsWith("A5")) "A5" else "A4"
        val orientShort = if (opt.endsWith("LANDSCAPE")) "landscape" else "portrait"
        return JSONObject().apply {
            put("printerType", if (isThermal) "thermal" else "laser")
            put("templateId", templateId)
            put("thermalWidth", effectiveThermalWidth)
            put("masterOption", opt)
            put("pageSize", pageSizeShort)
            put("orientation", orientShort)
            put("companyNameSize", companyNameSize)
            put("invoiceTextSize", invoiceTextSize)
            put("topMarginSpacing", topMarginMm.coerceIn(0, 50).toString())
            put("printLegalName", printLegalName)
            put("printLogo", printLogo)
            put("includeGstin", includeGstin)
            put("includeContactEmail", includeContactEmail)
            put("printCopyStamp", copyStampMode != "NONE")
            put("copyStampMode", copyStampMode)
            put("stretchItemTable", stretchItemTable)
            put("showProductImage", showProductImage)
            put("showQuantitySummation", showQuantitySummation)
            put("displayDecimals", displayDecimals)
            put("displayDecimalPlaces", displayDecimalPlaces.coerceIn(0, 4))
            put("minLineRows", minLineRows.coerceIn(0, 50).toString())
            put("displayTaxSummary", displayTaxSummary)
            put("printAmountInWords", printAmountInWords)
            put("includeYouSavedBanner", includeYouSavedBanner)
            put("showTotalMrpDiscount", showTotalMrpDiscount)
            put("showBankQr", showBankQr)
            put("printTerms", printTerms)
            put("defaultTermsText", defaultTermsText)
            put("printDispatchVerification", printDispatchVerification)
            put("showSignatoryBox", showSignatoryBox)
            put("showRoundOffLine", showRoundOffLine)
            put("showPrevClosingBal", showPrevClosingBal)
            put("showDeclaration", showDeclaration)
            put("authSignatoryName", authSignatoryName)
            put("signatoryRole", signatoryRole)
            put("signatoryActive", signatoryActive)
            if (!signatureImage.isNullOrBlank()) put("signatureImage", signatureImage)
            put("signatureFileName", signatureFileName)
            put("preparedByName", preparedByName)
            put("checkedByName", checkedByName)
            put("docTitle", docTitles["SALE_INVOICE"] ?: "TAX INVOICE")
            put("docTitles", titlesObj)
            put("columns", colsArr)
            put("updatedAt", if (updatedAt > 0L) updatedAt else System.currentTimeMillis())

            // Backward-compatible legacy keys so older readers remain consistent
            put("docTheme", WindowsPrintCatalog.findTemplate(templateId).cardName)
            put("topMarginMm", topMarginMm.coerceIn(0, 50))
            put("printCompanyGstin", includeGstin)
            put("printBankQr", showBankQr)
            put("showAmountInWords", printAmountInWords)
            put("showTaxSplitSummary", displayTaxSummary)
            put("showSavingsBanner", includeYouSavedBanner)
            put("showTermsAndConditions", printTerms)
            put("showReceiverSignBox", printDispatchVerification)
            put("signatoryName", authSignatoryName)
        }
    }

    fun saveForFirm(context: Context, firmKey: String) {
        val safeKey = firmKey.ifBlank { "default" }
        SettingsPrefsStore.saveJson(context, PREF_KEY_PRINT, toJson(), safeKey)
    }

    companion object {
        const val PREF_KEY_PRINT = "print_settings"
        const val PREF_KEY_ITEM = "item_settings"
        const val DEFAULT_TERMS_TEXT =
            "1. Goods once sold will not be taken back or exchanged.\n" +
            "2. Interest @ 18% p.a. will be charged if bill is not paid on due date.\n" +
            "3. Subject to local jurisdiction only."

        val DEFAULT_DOC_TITLES: Map<String, String> = linkedMapOf(
            "SALE_INVOICE" to "TAX INVOICE",
            "BILL_OF_SUPPLY" to "BILL OF SUPPLY",
            "CREDIT_NOTE" to "CREDIT NOTE / SALES RETURN",
            "ESTIMATE" to "ESTIMATES / QUOTATION",
            "PROFORMA" to "PROFORMA INVOICE",
            "DELIVERY_CHALLAN" to "DELIVERY CHALLAN",
            "SALE_ORDER" to "SALE ORDER",
            "PURCHASE_ORDER" to "PURCHASE ORDER",
            "PURCHASE_BILL" to "PURCHASE BILL",
            "DEBIT_NOTE" to "DEBIT NOTE / PURCHASE RETURN",
            "PAYMENT_IN" to "PAYMENT RECEIPT",
            "PAYMENT_OUT" to "PAYMENT VOUCHER"
        )

        /**
         * Complete 25-column Item Table schema.
         * Default visible set matches the 10 crisp GST invoice columns shown across the 5 templates
         * (Sl. No., Item Name, HSN/SAC, Qty, MRP, Price, Disc %, Taxable Price, GST %, Total),
         * while all 25 columns can be freely toggled, reordered, and resized.
         */
        fun defaultPrintColumns(): List<PrintColumnConfig> = listOf(
            PrintColumnConfig("col_sl", "Sl. No.", true, 32, "Item Information"),
            PrintColumnConfig("col_name", "Item Name", true, 360, "Item Information"),
            PrintColumnConfig("col_code", "Item Code", false, 85, "Item Information"),
            PrintColumnConfig("col_hsn", "HSN / SAC", true, 86, "Item Information"),
            PrintColumnConfig("col_batch", "Batch No.", false, 85, "Tracking & Batch"),
            PrintColumnConfig("col_exp", "Exp Date", false, 80, "Tracking & Batch"),
            PrintColumnConfig("col_mfg", "Mfg Date", false, 80, "Tracking & Batch"),
            PrintColumnConfig("col_model", "Model No.", false, 85, "Tracking & Batch"),
            PrintColumnConfig("col_size", "Size / Color", false, 85, "Tracking & Batch"),
            PrintColumnConfig("col_qty", "Quantity", true, 66, "Quantity & Packaging"),
            PrintColumnConfig("col_unit", "Unit", false, 58, "Quantity & Packaging"),
            PrintColumnConfig("col_mrp", "MRP", true, 80, "Quantity & Packaging"),
            PrintColumnConfig("col_rate", "Price / Unit", true, 78, "Pricing & GST"),
            PrintColumnConfig("col_disc_pct", "Disc %", true, 58, "Pricing & GST"),
            PrintColumnConfig("col_disc_amt", "Disc. (₹)", false, 80, "Pricing & GST"),
            PrintColumnConfig("col_taxable", "Taxable Price", true, 92, "Pricing & GST"),
            PrintColumnConfig("col_gst_rate", "GST %", true, 56, "Pricing & GST"),
            PrintColumnConfig("col_cgst_pct", "CGST %", false, 68, "Pricing & GST"),
            PrintColumnConfig("col_cgst_amt", "CGST Amount (₹)", false, 82, "Pricing & GST"),
            PrintColumnConfig("col_sgst_pct", "SGST %", false, 68, "Pricing & GST"),
            PrintColumnConfig("col_sgst_amt", "SGST Amount (₹)", false, 82, "Pricing & GST"),
            PrintColumnConfig("col_igst_pct", "IGST %", false, 68, "Pricing & GST"),
            PrintColumnConfig("col_tax_total", "Tax (₹)", false, 82, "Pricing & GST"),
            PrintColumnConfig("col_total", "Total (₹)", true, 96, "Pricing & GST"),
            PrintColumnConfig("col_barcode", "Barcode", false, 90, "Quantity & Packaging")
        )

        /** Ensures all 25 standard columns exist while preserving user order, visibility, and widths. */
        fun normalizeColumns(rawCols: List<PrintColumnConfig>): List<PrintColumnConfig> {
            val defaults = defaultPrintColumns()
            if (rawCols.isEmpty()) return defaults
            val defaultByKey = defaults.associateBy { it.key }
            val seen = LinkedHashSet<String>()
            val merged = mutableListOf<PrintColumnConfig>()
            rawCols.forEach { col ->
                if (col.key in defaultByKey && seen.add(col.key)) {
                    val def = defaultByKey.getValue(col.key)
                    merged.add(
                        col.copy(
                            title = col.title.ifBlank { def.title },
                            show = if (col.key == "col_name") true else col.show,
                            width = col.width.coerceIn(20, 500),
                            category = col.category.ifBlank { def.category }
                        )
                    )
                }
            }
            defaults.forEach { def ->
                if (def.key !in seen) {
                    merged.add(def)
                }
            }
            return merged
        }

        fun fromJson(raw: JSONObject?): WindowsPrintSettings {
            if (raw == null) return WindowsPrintSettings()
            val rawPrinter = raw.optString("printerType", "laser").lowercase(Locale.US)
            val isThermalType = rawPrinter.contains("thermal")

            val rawTemplate = raw.optString("templateId", "").trim()
            val legacyTheme = raw.optString("docTheme", "").trim()
            val resolvedTemplate = when {
                rawTemplate.isNotBlank() && WindowsPrintCatalog.isActiveTemplate(rawTemplate) -> rawTemplate
                legacyTheme.contains("Tally", true) -> "tally"
                legacyTheme.contains("Landscape", true) -> "landscape"
                legacyTheme.contains("Minimal", true) -> "minimal"
                legacyTheme.contains("Executive", true) -> "executive"
                legacyTheme.contains("58", true) || legacyTheme.contains("2-Inch", true) -> "thermal_2inch"
                legacyTheme.contains("80", true) || legacyTheme.contains("3-Inch", true) -> "thermal_3inch"
                isThermalType -> {
                    val tw = raw.optString("thermalWidth", raw.optString("pageSize", "80mm"))
                    if (tw.contains("58")) "thermal_2inch" else "thermal_3inch"
                }
                else -> "modern"
            }

            val rawThermalWidth = raw.optString("thermalWidth", "").trim()
            val rawPageSize = raw.optString("pageSize", "").trim()
            val resolvedThermalWidth = when {
                resolvedTemplate == "thermal_2inch" || rawThermalWidth.contains("58") || rawPageSize.contains("58") -> "58mm"
                else -> "80mm"
            }

            val rawMaster = raw.optString("masterOption", "").uppercase(Locale.US)
            val rawOrient = raw.optString("orientation", "").lowercase(Locale.US)
            val resolvedMaster = when {
                rawMaster in setOf("A4_PORTRAIT", "A4_LANDSCAPE", "A5_PORTRAIT", "A5_LANDSCAPE") -> rawMaster
                rawPageSize.contains("A5", true) && (rawOrient == "landscape" || resolvedTemplate == "landscape") -> "A5_LANDSCAPE"
                rawPageSize.contains("A5", true) -> "A5_PORTRAIT"
                rawOrient == "landscape" || resolvedTemplate == "landscape" -> "A4_LANDSCAPE"
                else -> "A4_PORTRAIT"
            }

            val resolvedPrinter = if (isThermalType || resolvedTemplate == "thermal_3inch" || resolvedTemplate == "thermal_2inch" || rawPageSize.contains("Thermal", true)) {
                "thermal"
            } else {
                "laser"
            }

            val topMargin = raw.optString("topMarginSpacing", "").toIntOrNull()
                ?: raw.optInt("topMarginMm", 0)
            val minRows = raw.optString("minLineRows", "").toIntOrNull()
                ?: raw.optInt("minLineRows", 0)

            val rawCopyMode = raw.optString("copyStampMode", "").uppercase(Locale.US)
            val legacyCopy = raw.optString("copyMarkingStamp", "").uppercase(Locale.US)
            val copyMode = when {
                rawCopyMode in setOf("NONE", "ORIGINAL", "DUPLICATE", "TRIPLICATE") -> rawCopyMode
                legacyCopy.contains("ORIGINAL") -> "ORIGINAL"
                legacyCopy.contains("DUPLICATE") -> "DUPLICATE"
                legacyCopy.contains("TRIPLICATE") -> "TRIPLICATE"
                else -> "NONE"
            }

            val titles = DEFAULT_DOC_TITLES.toMutableMap()
            val titlesJson = raw.optJSONObject("docTitles") ?: raw.optJSONObject("headings")
            if (titlesJson != null) {
                DEFAULT_DOC_TITLES.keys.forEach { key ->
                    val v = titlesJson.optString(key, "").trim()
                    if (v.isNotBlank()) titles[key] = v.take(60)
                }
            }

            val cols = mutableListOf<PrintColumnConfig>()
            val colsArr = raw.optJSONArray("columns")
            if (colsArr != null && colsArr.length() > 0) {
                for (i in 0 until colsArr.length()) {
                    val o = colsArr.optJSONObject(i) ?: continue
                    val key = o.optString("key", "").trim()
                    if (key.isBlank() || key == "col_freeqty" || key == "col_igst_amt") continue
                    cols.add(
                        PrintColumnConfig(
                            key = key,
                            title = o.optString("title", key),
                            show = if (key == "col_name") true else o.optBoolean("show", true),
                            width = o.optInt("width", 85).coerceIn(20, 500),
                            category = o.optString("category", "Pricing & GST")
                        )
                    )
                }
            }

            fun optBoolPair(primary: String, legacy: String, defaultVal: Boolean): Boolean = when {
                raw.has(primary) -> raw.optBoolean(primary, defaultVal)
                raw.has(legacy) -> raw.optBoolean(legacy, defaultVal)
                else -> defaultVal
            }

            return WindowsPrintSettings(
                printerType = resolvedPrinter,
                templateId = resolvedTemplate,
                thermalWidth = resolvedThermalWidth,
                masterOption = resolvedMaster,
                companyNameSize = raw.optString("companyNameSize", "Medium (13pt)").ifBlank { "Medium (13pt)" },
                invoiceTextSize = raw.optString("invoiceTextSize", "Standard (9.5pt)").ifBlank { "Standard (9.5pt)" },
                topMarginMm = topMargin.coerceIn(0, 50),
                printLegalName = raw.optBoolean("printLegalName", true),
                printLogo = raw.optBoolean("printLogo", true),
                includeGstin = optBoolPair("includeGstin", "printCompanyGstin", true),
                includeContactEmail = raw.optBoolean("includeContactEmail", true),
                copyStampMode = copyMode,
                stretchItemTable = raw.optBoolean("stretchItemTable", false),
                showProductImage = raw.optBoolean("showProductImage", false),
                showQuantitySummation = raw.optBoolean("showQuantitySummation", true),
                displayDecimals = raw.optBoolean("displayDecimals", true),
                displayDecimalPlaces = raw.optInt("displayDecimalPlaces", 2).coerceIn(0, 4),
                minLineRows = minRows.coerceIn(0, 50),
                displayTaxSummary = optBoolPair("displayTaxSummary", "showTaxSplitSummary", true),
                printAmountInWords = optBoolPair("printAmountInWords", "showAmountInWords", true),
                includeYouSavedBanner = optBoolPair("includeYouSavedBanner", "showSavingsBanner", true),
                showTotalMrpDiscount = raw.optBoolean("showTotalMrpDiscount", true),
                showBankQr = optBoolPair("showBankQr", "printBankQr", true),
                printTerms = optBoolPair("printTerms", "showTermsAndConditions", true),
                defaultTermsText = raw.optString("defaultTermsText", DEFAULT_TERMS_TEXT).ifBlank { DEFAULT_TERMS_TEXT },
                printDispatchVerification = optBoolPair("printDispatchVerification", "showReceiverSignBox", false),
                showSignatoryBox = raw.optBoolean("showSignatoryBox", true),
                showRoundOffLine = raw.optBoolean("showRoundOffLine", true),
                showPrevClosingBal = raw.optBoolean("showPrevClosingBal", false),
                showDeclaration = raw.optBoolean("showDeclaration", true),
                authSignatoryName = raw.optString("authSignatoryName", raw.optString("signatoryName", "Authorized Signatory")).ifBlank { "Authorized Signatory" },
                signatoryRole = raw.optString("signatoryRole", ""),
                signatoryActive = raw.optBoolean("signatoryActive", true),
                signatureImage = raw.optString("signatureImage", "").takeIf { it.isNotBlank() },
                signatureFileName = raw.optString("signatureFileName", ""),
                preparedByName = raw.optString("preparedByName", ""),
                checkedByName = raw.optString("checkedByName", ""),
                docTitles = titles,
                columns = normalizeColumns(cols),
                updatedAt = raw.optLong("updatedAt", 0L)
            )
        }

        /**
         * Loads authoritative firm-scoped Print Settings:
         * 1. FirmSettingsEntity.extraSettingsJson["printSettings"] (Room / LAN-synced)
         * 2. SettingsPrefsStore (firmKey-scoped SharedPreferences)
         * 3. Clean defaults
         */
        fun loadForFirm(
            context: Context,
            firmSettings: FirmSettingsEntity? = null,
            firmKey: String? = null
        ): WindowsPrintSettings {
            val resolvedKey = firmKey?.takeIf { it.isNotBlank() }
                ?: firmSettings?.firmKey?.takeIf { it.isNotBlank() }
                ?: "default"
            val roomJson = runCatching {
                val extra = firmSettings?.extraSettingsJson
                if (!extra.isNullOrBlank()) JSONObject(extra).optJSONObject("printSettings") else null
            }.getOrNull()
            val prefJson = runCatching {
                val loaded = SettingsPrefsStore.loadJson(context, PREF_KEY_PRINT, resolvedKey)
                if (loaded.length() > 0) loaded else null
            }.getOrNull()

            val chosen = when {
                roomJson != null && prefJson != null -> {
                    if (prefJson.optLong("updatedAt", 0L) >= roomJson.optLong("updatedAt", 0L)) prefJson else roomJson
                }
                prefJson != null -> prefJson
                roomJson != null -> roomJson
                else -> null
            }
            return fromJson(chosen)
        }

        /**
         * Reads firm-level Item Settings to determine whether Batch No. and Exp Date
         * master tracking toggles are ON or OFF.
         */
        fun loadMasterColumnLocks(
            context: Context,
            firmSettings: FirmSettingsEntity? = null,
            firmKey: String? = null
        ): PrintColumnMasterLocks {
            val resolvedKey = firmKey?.takeIf { it.isNotBlank() }
                ?: firmSettings?.firmKey?.takeIf { it.isNotBlank() }
                ?: "default"
            val itemJson = runCatching {
                val extra = firmSettings?.extraSettingsJson
                val fromRoom = if (!extra.isNullOrBlank()) JSONObject(extra).optJSONObject("itemSettings") else null
                val fromPref = SettingsPrefsStore.loadJson(context, PREF_KEY_ITEM, resolvedKey).takeIf { it.length() > 0 }
                fromPref ?: fromRoom
            }.getOrNull()

            val taxJson = runCatching {
                val extra = firmSettings?.extraSettingsJson
                val fromRoom = if (!extra.isNullOrBlank()) JSONObject(extra).optJSONObject("taxSettings") else null
                val fromPref = SettingsPrefsStore.loadJson(context, "general_taxes_settings", resolvedKey).takeIf { it.length() > 0 }
                fromPref ?: fromRoom
            }.getOrNull()
            val hsnActive = when {
                taxJson == null -> true
                taxJson.has("hsnEnforcement") -> taxJson.optBoolean("hsnEnforcement", true)
                taxJson.has("showHsnColumn") -> taxJson.optBoolean("showHsnColumn", true)
                else -> true
            }

            if (itemJson == null) {
                return PrintColumnMasterLocks(
                    batchEnabled = false,
                    expiryEnabled = false,
                    mfgDateEnabled = true,
                    modelNoEnabled = true,
                    sizeColorEnabled = true,
                    hsnEnabled = hsnActive
                )
            }
            return PrintColumnMasterLocks(
                batchEnabled = itemJson.optBoolean("trackBatchNo", false),
                expiryEnabled = itemJson.optBoolean("trackExpiryDate", false),
                mfgDateEnabled = itemJson.optBoolean("trackMfgDate", true),
                modelNoEnabled = itemJson.optBoolean("trackModelNo", true),
                sizeColorEnabled = itemJson.optBoolean("trackSizeColor", true),
                hsnEnabled = hsnActive
            )
        }
    }
}

object WindowsPrintCatalog {

    /**
     * Complete 18-format Certified PDF Layout Library:
     * 7 active (`available = true`): 5 Laser + 2 Thermal.
     * 11 specialized catalog entries (`available = false`): clearly marked UNAVAILABLE.
     */
    val CERTIFIED_TEMPLATES: List<CertifiedTemplateOption> = listOf(
        // --- 7 Active Layouts ---
        CertifiedTemplateOption(
            id = "modern",
            name = "Modern B2B GST",
            cardName = "Modern B2B GST",
            description = "Precision GST calculation grid with separate CGST/SGST/IGST breakdown, HSN assessment table, and offline UPI QR code.",
            category = "GST Standard",
            paperSizes = listOf("A4 Portrait", "A4 Landscape", "A5 Portrait", "A5 Landscape"),
            accentColorHex = 0xFF0F172AL,
            available = true,
            isPopular = true
        ),
        CertifiedTemplateOption(
            id = "tally",
            name = "Tally Dual Ledger Classical",
            cardName = "Tally Classical",
            description = "Traditional serif accounting ledger with double outer borders, Rule 46 CGST underlined masthead, and classic line-item grid.",
            category = "GST Standard",
            paperSizes = listOf("A4 Portrait", "A4 Landscape", "A5 Portrait", "A5 Landscape"),
            accentColorHex = 0xFF1E3A8AL,
            available = true
        ),
        CertifiedTemplateOption(
            id = "landscape",
            name = "Landscape Ledger Wide",
            cardName = "Landscape Ledger",
            description = "Native landscape 3-column masthead (Supplier | Receiver | Invoice Grid) with wide multi-column room for HSN, Batch, Rate, Discount, and GST.",
            category = "GST Standard",
            paperSizes = listOf("A4 Landscape", "A5 Landscape"),
            accentColorHex = 0xFF0891B2L,
            available = true
        ),
        CertifiedTemplateOption(
            id = "minimal",
            name = "Minimal Clean Lines",
            cardName = "Minimal Tax",
            description = "Soft-framed typographic layout with borderless header and metadata strips, generous whitespace, and clear GST summary.",
            category = "Modern & Creative",
            paperSizes = listOf("A4 Portrait", "A4 Landscape", "A5 Portrait", "A5 Landscape"),
            accentColorHex = 0xFF475569L,
            available = true
        ),
        CertifiedTemplateOption(
            id = "executive",
            name = "Executive Corporate Navy",
            cardName = "Executive Theme",
            description = "Full-bleed deep navy corporate header band, horizontal metadata strip, navy item table header, and corporate seal block.",
            category = "Modern & Creative",
            paperSizes = listOf("A4 Portrait", "A4 Landscape", "A5 Portrait", "A5 Landscape"),
            accentColorHex = 0xFF0B1F3BL,
            available = true
        ),
        CertifiedTemplateOption(
            id = "thermal_3inch",
            name = "3-Inch POS Thermal Receipt (80mm)",
            cardName = "Thermal 80mm (3-Inch)",
            description = "80mm continuous thermal roll receipt with itemized HSN/GST breakdown, UOM totals, and offline UPI QR.",
            category = "Thermal & Compact",
            paperSizes = listOf("80mm Continuous Roll"),
            accentColorHex = 0xFF16A34AL,
            available = true,
            isPopular = true
        ),
        CertifiedTemplateOption(
            id = "thermal_2inch",
            name = "2-Inch POS Thermal Receipt (58mm)",
            cardName = "Thermal 58mm (2-Inch)",
            description = "Compact 58mm thermal roll layout formatted to fit narrow 2-inch receipt printers without clipping.",
            category = "Thermal & Compact",
            paperSizes = listOf("58mm Continuous Roll"),
            accentColorHex = 0xFF65A30DL,
            available = true
        ),
        // --- 11 Catalog Entries (`available = false`) ---
        CertifiedTemplateOption("pharma", "Pharma & Healthcare Pro", "Pharma Pro", "Batch, Expiry, Mfg Date and Drug License columns for medical distributors.", "Industry Specific", listOf("A4 Portrait", "A5 Landscape"), 0xFF059669L, false),
        CertifiedTemplateOption("fmcg_wholesale", "FMCG & Bulk Wholesale", "FMCG Wholesale", "Case/Box packaging and scheme discount matrix for bulk wholesalers.", "Industry Specific", listOf("A4 Portrait", "A5 Landscape"), 0xFFD97706L, false),
        CertifiedTemplateOption("electronics_serial", "Electronics & Hardware Trace", "Electronics Trace", "IMEI and serial number tracking grid for electronics & hardware dealers.", "Industry Specific", listOf("A4 Portrait", "A5 Portrait"), 0xFF7C3AEDL, false),
        CertifiedTemplateOption("textile_fashion", "Textiles, Apparel & Garments", "Textile & Apparel", "Size, color, style and bale metadata layout for garment traders.", "Industry Specific", listOf("A4 Portrait", "A5 Landscape"), 0xFFDB2777L, false),
        CertifiedTemplateOption("automobile_workshop", "Automobile & Service Center", "Auto Workshop", "Vehicle registration, odometer, chassis and labour/parts split.", "Industry Specific", listOf("A4 Portrait"), 0xFFEA580CL, false),
        CertifiedTemplateOption("services_consultancy", "Service, Freelance & Agency", "Services & Agency", "SAC-focused milestone and retainer billing layout for service firms.", "Modern & Creative", listOf("A4 Portrait"), 0xFF2563EBL, false),
        CertifiedTemplateOption("dotmatrix_preprinted", "Dot-Matrix Pre-Printed Stationery", "Dot-Matrix", "Continuous sprocket feed condensed text layout for pre-printed forms.", "GST Standard", listOf("Continuous Sprocket Feed"), 0xFF64748BL, false),
        CertifiedTemplateOption("e_invoice_qr", "Dedicated IRN & E-Invoice Sheet", "E-Invoice IRN", "Dedicated IRN hash, Ack No/Date and NIC signed QR header layout.", "GST Standard", listOf("A4 Portrait"), 0xFF1E293BL, false),
        CertifiedTemplateOption("diamond_luxury", "Jewellery & Precious Metals", "Jewellery & Metals", "Gross/Net weight, purity, making charges and hallmarking grid.", "Industry Specific", listOf("A4 Portrait", "A5 Portrait"), 0xFFB45309L, false),
        CertifiedTemplateOption("proforma_estimate", "Dedicated Bid & Proposal Layout", "Bid & Proposal", "Commercial proposal header with validity and scope terms.", "Modern & Creative", listOf("A4 Portrait"), 0xFF3B82F6L, false),
        CertifiedTemplateOption("delivery_challan", "Dedicated Gate Pass & Dispatch Slip", "Gate Pass Slip", "Transporter, LR/GR, vehicle and receiver acknowledgement layout.", "GST Standard", listOf("A4 Portrait", "A5 Landscape"), 0xFF4338CAL, false)
    )

    val ACTIVE_TEMPLATES: List<CertifiedTemplateOption>
        get() = CERTIFIED_TEMPLATES.filter { it.available }

    val LASER_TEMPLATES: List<CertifiedTemplateOption>
        get() = ACTIVE_TEMPLATES.filter { !it.id.startsWith("thermal") }

    val THERMAL_TEMPLATES: List<CertifiedTemplateOption>
        get() = ACTIVE_TEMPLATES.filter { it.id.startsWith("thermal") }

    fun isActiveTemplate(id: String): Boolean = ACTIVE_TEMPLATES.any { it.id == id }

    fun findTemplate(id: String): CertifiedTemplateOption =
        CERTIFIED_TEMPLATES.firstOrNull { it.id == id } ?: CERTIFIED_TEMPLATES.first()

    /**
     * Complete mapping for all 12 supported business documents
     * (Sale Invoice, Bill of Supply, Purchase Bill, Credit Note, Debit Note,
     * Sale Order, Purchase Order, Estimate, Proforma, Delivery Challan,
     * Payment In Receipt, Payment Out Voucher).
     */
    val ALL_NINE_DOCUMENT_SPECS: List<DocumentPrintSpec> = listOf(
        // SALE (6)
        DocumentPrintSpec(VoucherType.SALE, "SALE_INVOICE", "TAX INVOICE", "Invoice:", isPurchase = false, isTaxStatutoryDoc = true, usesValidUntil = false, showsSavingsBanner = true),
        DocumentPrintSpec(VoucherType.CREDIT_NOTE, "CREDIT_NOTE", "CREDIT NOTE / SALES RETURN", "Credit Note:", isPurchase = false, isTaxStatutoryDoc = true),
        DocumentPrintSpec(VoucherType.ESTIMATE, "ESTIMATE", "ESTIMATES / QUOTATION", "Estimate No:", isPurchase = false, isTaxStatutoryDoc = false, usesValidUntil = true),
        DocumentPrintSpec(VoucherType.PROFORMA_INVOICE, "PROFORMA", "PROFORMA INVOICE", "Proforma No:", isPurchase = false, isTaxStatutoryDoc = false, usesValidUntil = true),
        DocumentPrintSpec(VoucherType.DELIVERY_CHALLAN, "DELIVERY_CHALLAN", "DELIVERY CHALLAN", "Challan No:", isPurchase = false, isTaxStatutoryDoc = false),
        DocumentPrintSpec(VoucherType.SALE_ORDER, "SALE_ORDER", "SALE ORDER", "Order No:", isPurchase = false, isTaxStatutoryDoc = false),
        // PURCHASE (3)
        DocumentPrintSpec(VoucherType.PURCHASE_ORDER, "PURCHASE_ORDER", "PURCHASE ORDER", "PO No:", isPurchase = true, isTaxStatutoryDoc = false),
        DocumentPrintSpec(VoucherType.PURCHASE, "PURCHASE_BILL", "PURCHASE BILL", "Bill No:", isPurchase = true, isTaxStatutoryDoc = true),
        DocumentPrintSpec(VoucherType.DEBIT_NOTE, "DEBIT_NOTE", "DEBIT NOTE / PURCHASE RETURN", "Debit Note:", isPurchase = true, isTaxStatutoryDoc = true)
    )

    val ALL_TWELVE_DOCUMENT_SPECS: List<DocumentPrintSpec> = ALL_NINE_DOCUMENT_SPECS + listOf(
        DocumentPrintSpec(VoucherType.SALE, "BILL_OF_SUPPLY", "BILL OF SUPPLY", "Invoice:", isPurchase = false, isTaxStatutoryDoc = false, showsSavingsBanner = true),
        DocumentPrintSpec(VoucherType.PAY_IN, "PAYMENT_IN", "PAYMENT RECEIPT", "Receipt No:", isPurchase = false, isTaxStatutoryDoc = false, isPaymentDoc = true),
        DocumentPrintSpec(VoucherType.PAY_OUT, "PAYMENT_OUT", "PAYMENT VOUCHER", "Voucher No:", isPurchase = true, isTaxStatutoryDoc = false, isPaymentDoc = true)
    )

    fun resolveDocSpec(voucherType: String, isBillOfSupply: Boolean = false): DocumentPrintSpec {
        val norm = voucherType.trim().uppercase(Locale.US)
        if ((norm == VoucherType.SALE || norm == "SALE INVOICE" || norm == "TAX INVOICE") && isBillOfSupply) {
            return ALL_TWELVE_DOCUMENT_SPECS[9]
        }
        return when (norm) {
            VoucherType.SALE, "SALE INVOICE", "TAX INVOICE" -> ALL_NINE_DOCUMENT_SPECS[0]
            VoucherType.CREDIT_NOTE, "SALE RETURN", "SALES RETURN" -> ALL_NINE_DOCUMENT_SPECS[1]
            VoucherType.ESTIMATE, "QUOTATION" -> ALL_NINE_DOCUMENT_SPECS[2]
            VoucherType.PROFORMA_INVOICE, "PROFORMA" -> ALL_NINE_DOCUMENT_SPECS[3]
            VoucherType.DELIVERY_CHALLAN, "CHALLAN" -> ALL_NINE_DOCUMENT_SPECS[4]
            VoucherType.SALE_ORDER -> ALL_NINE_DOCUMENT_SPECS[5]
            VoucherType.PURCHASE_ORDER -> ALL_NINE_DOCUMENT_SPECS[6]
            VoucherType.PURCHASE, "PURCHASE BILL" -> ALL_NINE_DOCUMENT_SPECS[7]
            VoucherType.DEBIT_NOTE, "PURCHASE RETURN" -> ALL_NINE_DOCUMENT_SPECS[8]
            VoucherType.PAY_IN, "PAYMENT_IN", "PAYMENT IN", "PAYMENT RECEIPT" -> ALL_TWELVE_DOCUMENT_SPECS[10]
            VoucherType.PAY_OUT, "PAYMENT_OUT", "PAYMENT OUT", "PAYMENT VOUCHER" -> ALL_TWELVE_DOCUMENT_SPECS[11]
            else -> ALL_NINE_DOCUMENT_SPECS[0]
        }
    }
}
