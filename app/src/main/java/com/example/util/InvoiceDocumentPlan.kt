package com.example.util

import android.print.PrintAttributes
import com.example.data.BankAccountEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.domain.DateAndSeriesUtils
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

enum class TemplateArchitecture(val id: String) {
    MODERN_B2B_GST("modern"),
    LANDSCAPE_LEDGER("landscape"),
    TALLY_CLASSICAL("tally"),
    EXECUTIVE_THEME("executive"),
    MINIMAL_TAX("minimal"),
    THERMAL_80MM("thermal_3inch"),
    THERMAL_58MM("thermal_2inch");

    val isThermal: Boolean get() = this == THERMAL_80MM || this == THERMAL_58MM

    companion object {
        fun resolve(settings: WindowsPrintSettings): TemplateArchitecture = when {
            settings.isThermal && settings.effectiveThermalWidth == "58mm" -> THERMAL_58MM
            settings.isThermal -> THERMAL_80MM
            settings.templateId == "landscape" -> LANDSCAPE_LEDGER
            settings.templateId == "tally" -> TALLY_CLASSICAL
            settings.templateId == "executive" -> EXECUTIVE_THEME
            settings.templateId == "minimal" -> MINIMAL_TAX
            else -> MODERN_B2B_GST
        }
    }
}

data class PageGeometry(
    val pageWidthPt: Int,
    val pageHeightPt: Int,
    val marginPt: Float,
    val topOffsetPt: Float,
    val isLandscape: Boolean,
    val isA5: Boolean,
    val isThermal: Boolean,
    val thermalWidthMm: Int,
    val scale: Float
) {
    val contentLeft: Float get() = marginPt
    val contentRight: Float get() = pageWidthPt - marginPt
    val contentWidth: Float get() = contentRight - contentLeft
    val contentTop: Float get() = marginPt + topOffsetPt
    val contentBottom: Float get() = pageHeightPt - marginPt
}

data class ResolvedTableColumn(
    val key: String,
    val headerLabel: String,
    val weightPx: Int,
    val widthPt: Float,
    val leftPt: Float,
    val rightPt: Float,
    val alignRight: Boolean,
    val alignCenter: Boolean
)

data class ResolvedTableRow(
    val index: Int,
    val cells: Map<String, String>,
    val wrappedNameLines: List<String>,
    val itemImageUri: String?,
    val rowHeightPt: Float
)

data class HsnTaxSlabRow(
    val hsnCode: String,
    val gstRatePct: Double,
    val taxableAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val igstAmount: Double,
    val cessAmount: Double,
    val totalTax: Double
)

data class FinancialSummary(
    val grossSubTotal: Double,
    val totalMrp: Double,
    val totalDiscount: Double,
    val netTaxableValue: Double,
    val totalCgst: Double,
    val totalSgst: Double,
    val totalIgst: Double,
    val totalCess: Double,
    val totalTax: Double,
    val roundOff: Double,
    val grandTotal: Double,
    val paidAmount: Double,
    val balanceDue: Double,
    val youSavedAmount: Double,
    val amountInWords: String,
    val isInterState: Boolean,
    val hsnSlabs: List<HsnTaxSlabRow>,
    val uomTotals: Map<String, Double>
)

data class PaymentReceiptSummary(
    val receiptNumber: String,
    val dateLabel: String,
    val timeLabel: String,
    val partyName: String,
    val partyGstin: String,
    val partyAddress: String,
    val partyPhone: String,
    val partyState: String,
    val paymentMode: String,
    val referenceNumber: String,
    val settledAmount: Double,
    val discountAmount: Double,
    val totalSettled: Double,
    val remarks: String,
    val amountInWords: String,
    val isPaymentOut: Boolean
)

data class PageSlice(
    val pageNumber: Int,
    val rows: List<ResolvedTableRow>,
    val blankFillerRows: Int,
    val includesTableFooterTotal: Boolean,
    val includesBottomSections: Boolean,
    val stretchExtraHeightPt: Float
)

data class InvoiceDocumentPlan(
    val architecture: TemplateArchitecture,
    val geometry: PageGeometry,
    val spec: DocumentPrintSpec,
    val displayTitle: String,
    val legalHeaderTitle: String,
    val copyStampLabel: String,
    val companyName: String,
    val companyGstin: String,
    val companyStateCode: String,
    val companyStateDisplay: String,
    val showSupplierGstin: Boolean,
    val showCompanyName: Boolean,
    val showContactEmail: Boolean,
    val placeOfSupplyDisplay: String,
    val partyHeading: String,
    val partyName: String,
    val partyGstin: String,
    val partyStateDisplay: String,
    val voucher: VoucherEntity,
    val meta: InvoicePdfPrinter.InvoicePartyMeta,
    val primaryBank: BankAccountEntity?,
    val termsLines: List<String>,
    val settings: WindowsPrintSettings,
    val decimalPlaces: Int,
    val columns: List<ResolvedTableColumn>,
    val rows: List<ResolvedTableRow>,
    val totalRowCells: Map<String, String>,
    val financials: FinancialSummary,
    val paymentReceipt: PaymentReceiptSummary?,
    val pageSlices: List<PageSlice>,
    val displayDocNumber: String = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
)

/**
 * Pure-Kotlin authoritative document planner & pagination calculator.
 * Decouples layout geometry, 25-column resolution, HSN tax aggregation, financial reconciliation,
 * and multi-page slicing from Android Canvas drawing so every single rule can be deterministically
 * verified on JVM as well as rendered to PDF.
 */
object InvoiceDocumentPlanner {

    fun extractStateCode(gstin: String, stateName: String): String {
        val cleanGstin = gstin.trim()
        if (cleanGstin.length >= 2 && cleanGstin[0].isDigit() && cleanGstin[1].isDigit()) {
            return cleanGstin.substring(0, 2)
        }
        val parenDigits = Regex("\\((\\d{2})\\)").find(stateName)?.groupValues?.getOrNull(1)
        if (!parenDigits.isNullOrBlank()) return parenDigits
        val bracketDigits = Regex("\\[(\\d{2})\\]").find(stateName)?.groupValues?.getOrNull(1)
        if (!bracketDigits.isNullOrBlank()) return bracketDigits
        return ""
    }

    fun formatStateBracketed(stateRaw: String, fallbackGstin: String = ""): String {
        val trimmed = stateRaw.trim()
        val code = extractStateCode(fallbackGstin, trimmed)
        val cleanName = trimmed
            .replace(Regex("\\s*\\(\\d{2}\\)"), "")
            .replace(Regex("\\s*\\[\\d{2}\\]\\s*"), "")
            .trim()
        return when {
            code.isNotBlank() && cleanName.isNotBlank() -> "[$code] $cleanName"
            cleanName.isNotBlank() -> cleanName
            code.isNotBlank() -> "[$code]"
            else -> "Same State"
        }
    }

    fun formatMoney(amount: Double, decimalPlaces: Int): String {
        val safeDp = decimalPlaces.coerceIn(0, 4)
        if (!amount.isFinite()) return if (safeDp > 0) "0.${"0".repeat(safeDp)}" else "0"
        val negative = amount < 0.0
        val absVal = abs(amount)
        var factor = 1L
        repeat(safeDp) { factor *= 10L }
        val scaled = (absVal * factor.toDouble()).roundToLong()
        val intPart = scaled / factor
        val fracPart = scaled % factor
        val intFormatted = DecimalPlacesUtils.formatIndianLong(intPart)
        return buildString {
            if (negative && scaled > 0L) append('-')
            append(intFormatted)
            if (safeDp > 0) {
                append('.')
                append(fracPart.toString().padStart(safeDp, '0'))
            }
        }
    }

    fun formatQty(qty: Double, decimalPlaces: Int): String {
        val safeDp = decimalPlaces.coerceIn(0, 4)
        if (!qty.isFinite()) return "0"
        if (safeDp == 0) return qty.roundToLong().toString()
        return DecimalPlacesUtils.formatNumberRaw(qty, safeDp)
    }

    fun buildGeometry(settings: WindowsPrintSettings, estimatedThermalHeight: Int = 320): PageGeometry {
        val arch = TemplateArchitecture.resolve(settings)
        if (arch.isThermal) {
            val is58 = arch == TemplateArchitecture.THERMAL_58MM
            val widthPt = if (is58) 164 else 226
            val topPt = (settings.topMarginMm.coerceIn(0, 50) * 2.8346f).coerceAtMost(80f)
            return PageGeometry(
                pageWidthPt = widthPt,
                pageHeightPt = estimatedThermalHeight.coerceAtLeast(280),
                marginPt = 6f,
                topOffsetPt = topPt,
                isLandscape = false,
                isA5 = false,
                isThermal = true,
                thermalWidthMm = if (is58) 58 else 80,
                scale = if (is58) 0.85f else 0.95f
            )
        }
        val opt = settings.effectiveMasterOption
        val (w, h) = when (opt) {
            "A4_LANDSCAPE" -> 842 to 595
            "A5_PORTRAIT" -> 420 to 595
            "A5_LANDSCAPE" -> 595 to 420
            else -> 595 to 842
        }
        val isA5 = opt.startsWith("A5")
        val isLandscape = opt.endsWith("LANDSCAPE")
        val scale = when {
            isA5 && isLandscape -> 0.74f
            isA5 -> 0.72f
            isLandscape -> 0.92f
            else -> 0.94f
        }
        val margin = if (isA5) 11f else 16f
        val topPt = (settings.topMarginMm.coerceIn(0, 50) * 2.8346f).coerceAtMost(h * 0.24f)
        return PageGeometry(
            pageWidthPt = w,
            pageHeightPt = h,
            marginPt = margin,
            topOffsetPt = topPt,
            isLandscape = isLandscape,
            isA5 = isA5,
            isThermal = false,
            thermalWidthMm = 0,
            scale = scale
        )
    }

    fun buildPrintAttributes(settings: WindowsPrintSettings): PrintAttributes {
        val mediaSize = when {
            settings.isThermal && settings.effectiveThermalWidth == "58mm" ->
                PrintAttributes.MediaSize("THERMAL_58MM", "58mm Thermal Roll", 2283, 8000)
            settings.isThermal ->
                PrintAttributes.MediaSize("THERMAL_80MM", "80mm Thermal Roll", 3150, 8000)
            settings.effectiveMasterOption == "A4_LANDSCAPE" ->
                PrintAttributes.MediaSize.ISO_A4.asLandscape()
            settings.effectiveMasterOption == "A5_PORTRAIT" ->
                PrintAttributes.MediaSize.ISO_A5.asPortrait()
            settings.effectiveMasterOption == "A5_LANDSCAPE" ->
                PrintAttributes.MediaSize.ISO_A5.asLandscape()
            else ->
                PrintAttributes.MediaSize.ISO_A4.asPortrait()
        }
        return PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
    }

    fun resolveColumns(
        settings: WindowsPrintSettings,
        contentWidth: Float,
        isInterState: Boolean,
        masterLocks: PrintColumnMasterLocks
    ): List<ResolvedTableColumn> {
        val normalized = WindowsPrintSettings.normalizeColumns(settings.columns)
        val visibleConfigs = normalized.filter { col ->
            when {
                col.key == "col_name" -> true // Always required
                masterLocks.isMasterOff(col.key) -> false
                else -> col.show
            }
        }
        val effectiveConfigs = if (visibleConfigs.isEmpty()) {
            listOf(PrintColumnConfig("col_name", "Item Name", true, 340, "Item Information"))
        } else {
            visibleConfigs
        }

        val totalWeight = effectiveConfigs.sumOf { it.width.coerceIn(20, 500) }.coerceAtLeast(1)
        val minWidthFloor = when {
            effectiveConfigs.size >= 16 -> (contentWidth / effectiveConfigs.size.coerceAtLeast(1) * 0.55f).coerceAtMost(14f)
            effectiveConfigs.size >= 12 -> (contentWidth / effectiveConfigs.size.coerceAtLeast(1) * 0.65f).coerceAtMost(16f)
            else -> (contentWidth / effectiveConfigs.size.coerceAtLeast(1)).coerceAtMost(18f)
        }

        // First compute proportional widths from user's exact px weights, then clamp floor & renormalize to exact contentWidth
        val rawWidths = effectiveConfigs.map { col ->
            max(minWidthFloor, (col.width.coerceIn(20, 500).toFloat() / totalWeight.toFloat()) * contentWidth)
        }
        val rawSum = rawWidths.sum().coerceAtLeast(1f)
        val scaledWidths = rawWidths.map { (it / rawSum) * contentWidth }

        val out = ArrayList<ResolvedTableColumn>(effectiveConfigs.size)
        var cursorX = 0f
        effectiveConfigs.forEachIndexed { idx, col ->
            val w = scaledWidths[idx]
            val left = cursorX
            cursorX += w
            val right = if (idx == effectiveConfigs.lastIndex) contentWidth else cursorX
            val header = shortHeaderForColumn(col.key, col.title, isInterState)
            val alignRight = col.key in RIGHT_ALIGNED_COLUMNS
            val alignCenter = col.key in CENTER_ALIGNED_COLUMNS
            out.add(
                ResolvedTableColumn(
                    key = col.key,
                    headerLabel = header,
                    weightPx = col.width.coerceIn(20, 500),
                    widthPt = right - left,
                    leftPt = left,
                    rightPt = right,
                    alignRight = alignRight,
                    alignCenter = alignCenter
                )
            )
        }
        return out
    }

    private val RIGHT_ALIGNED_COLUMNS = setOf(
        "col_qty", "col_mrp", "col_rate", "col_disc_pct", "col_disc_amt",
        "col_taxable", "col_gst_rate", "col_cgst_pct", "col_cgst_amt",
        "col_sgst_pct", "col_sgst_amt", "col_igst_pct", "col_tax_total", "col_total"
    )
    private val CENTER_ALIGNED_COLUMNS = setOf("col_sl", "col_hsn", "col_unit")

    private fun shortHeaderForColumn(key: String, customTitle: String, isInterState: Boolean): String {
        return when (key) {
            "col_sl" -> "SL."
            "col_name" -> customTitle.ifBlank { "ITEM NAME" }.uppercase(Locale.US)
            "col_code" -> "CODE"
            "col_hsn" -> "HSN / SAC"
            "col_batch" -> "BATCH"
            "col_exp" -> "EXP DATE"
            "col_mfg" -> "MFG DATE"
            "col_model" -> "MODEL"
            "col_size" -> "SIZE/CLR"
            "col_qty" -> "QTY"
            "col_unit" -> "UNIT"
            "col_mrp" -> "MRP"
            "col_rate" -> "PRICE"
            "col_disc_pct" -> "DISC %"
            "col_disc_amt" -> "DISC (₹)"
            "col_taxable" -> "TAX PRICE"
            "col_gst_rate" -> if (isInterState) "IGST %" else "GST %"
            "col_cgst_pct" -> "CGST %"
            "col_cgst_amt" -> "CGST (₹)"
            "col_sgst_pct" -> "SGST %"
            "col_sgst_amt" -> "SGST (₹)"
            "col_igst_pct" -> "IGST %"
            "col_tax_total" -> "TAX (₹)"
            "col_total" -> "TOTAL (₹)"
            "col_barcode" -> "BARCODE"
            else -> customTitle.uppercase(Locale.US)
        }
    }

    /** Wraps text cleanly by estimated character width per line without requiring Android Skia Paint. */
    fun wrapTextByChars(text: String, maxCharsPerLine: Int, maxLines: Int = 4): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return listOf("")
        val limit = maxCharsPerLine.coerceAtLeast(8)
        if (clean.length <= limit) return listOf(clean)
        val words = clean.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                if (word.length <= limit) {
                    current.append(word)
                } else {
                    var idx = 0
                    while (idx < word.length && lines.size < maxLines) {
                        val end = (idx + limit).coerceAtMost(word.length)
                        lines.add(word.substring(idx, end))
                        idx = end
                    }
                }
            } else if (current.length + 1 + word.length <= limit) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word.take(limit))
                if (lines.size >= maxLines) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines.take(maxLines)
    }

    fun buildPlan(
        companyName: String,
        companyGstin: String,
        explicitDocTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePdfPrinter.InvoicePartyMeta = InvoicePdfPrinter.InvoicePartyMeta(),
        settings: WindowsPrintSettings = WindowsPrintSettings(),
        masterLocks: PrintColumnMasterLocks = PrintColumnMasterLocks(),
        stockItemsById: Map<Long, StockItemEntity> = emptyMap(),
        stockItemsByName: Map<String, StockItemEntity> = emptyMap()
    ): InvoiceDocumentPlan {
        val arch = TemplateArchitecture.resolve(settings)
        val spec = WindowsPrintCatalog.resolveDocSpec(voucher.voucherType, voucher.isBillOfSupply)
        val displayTitle = settings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply)
            .ifBlank { explicitDocTitle.ifBlank { spec.defaultTitle }.uppercase(Locale.US) }
        val legalHeaderTitle = if (arch == TemplateArchitecture.TALLY_CLASSICAL && spec.isTaxStatutoryDoc) {
            "$displayTitle (RULE 46 CGST)"
        } else {
            displayTitle
        }

        val decimalPlaces = settings.effectiveDecimalPlaces
        val isInterState = voucher.isInterState || voucher.igst > 0.004 || lineItems.any { it.igst > 0.004 }

        // Authoritative financial reconciliation
        val computedTaxable = if (voucher.taxableValue > 0.004) {
            voucher.taxableValue
        } else if (lineItems.isNotEmpty()) {
            lineItems.sumOf { it.taxableAmount }
        } else {
            (voucher.amount - voucher.cgst - voucher.sgst - voucher.igst - voucher.cessAmount).coerceAtLeast(0.0)
        }
        val computedCgst = if (voucher.cgst > 0.004) voucher.cgst else lineItems.sumOf { it.cgst }
        val computedSgst = if (voucher.sgst > 0.004) voucher.sgst else lineItems.sumOf { it.sgst }
        val computedIgst = if (voucher.igst > 0.004) voucher.igst else lineItems.sumOf { it.igst }
        val computedCess = if (voucher.cessAmount > 0.004) voucher.cessAmount else lineItems.sumOf { it.cessAmount }
        val totalTax = computedCgst + computedSgst + computedIgst + computedCess

        val totalMrp = lineItems.sumOf { item ->
            val unitMrp = if (item.mrp > 0.0) item.mrp else item.rate
            unitMrp * item.qty
        }
        val lineDiscountSum = lineItems.sumOf { it.discountAmount }
        val mrpDeltaDiscount = if (totalMrp > voucher.amount + 0.005) (totalMrp - voucher.amount) else 0.0
        val totalDiscount = max(lineDiscountSum, if (voucher.discountAmount > 0.004) voucher.discountAmount else mrpDeltaDiscount)
        val grossSubTotal = if (lineItems.isNotEmpty()) lineItems.sumOf { it.totalAmount } else voucher.amount

        val effectiveBalanceDue = when {
            voucher.remainingBalance > 0.004 -> voucher.remainingBalance
            voucher.status.equals("UNPAID", ignoreCase = true) ||
                voucher.status.equals("OVERDUE", ignoreCase = true) ->
                (voucher.amount - voucher.paidAmount).coerceAtLeast(0.0)
            else -> 0.0
        }
        val effectivePaid = if (voucher.paidAmount > 0.004) {
            voucher.paidAmount
        } else {
            (voucher.amount - effectiveBalanceDue).coerceAtLeast(0.0)
        }

        // Strict real savings calculation — never fabricated
        val youSaved = when {
            mrpDeltaDiscount > 0.005 -> mrpDeltaDiscount
            lineDiscountSum > 0.005 -> lineDiscountSum
            voucher.discountAmount > 0.005 -> voucher.discountAmount
            else -> 0.0
        }

        val uomTotals = linkedMapOf<String, Double>()
        lineItems.forEach { item ->
            val u = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
            uomTotals[u] = (uomTotals[u] ?: 0.0) + item.qty
        }

        // Group HSN slabs cleanly (exact reconciliation)
        val hsnSlabs: List<HsnTaxSlabRow> = if (lineItems.isNotEmpty()) {
            lineItems
                .groupBy { it.hsnCode.ifBlank { "NA" } to it.gstRate }
                .entries
                .sortedWith(compareBy({ it.key.first }, { it.key.second }))
                .map { (key, grp) ->
                    val grpTaxable = grp.sumOf { it.taxableAmount }
                    val grpCgst = grp.sumOf { it.cgst }
                    val grpSgst = grp.sumOf { it.sgst }
                    val grpIgst = grp.sumOf { it.igst }
                    val grpCess = grp.sumOf { it.cessAmount }
                    HsnTaxSlabRow(
                        hsnCode = key.first,
                        gstRatePct = key.second,
                        taxableAmount = grpTaxable,
                        cgstAmount = grpCgst,
                        sgstAmount = grpSgst,
                        igstAmount = grpIgst,
                        cessAmount = grpCess,
                        totalTax = grpCgst + grpSgst + grpIgst + grpCess
                    )
                }
        } else if (totalTax > 0.004) {
            listOf(
                HsnTaxSlabRow(
                    hsnCode = "NA",
                    gstRatePct = voucher.gstPercent.toDouble(),
                    taxableAmount = computedTaxable,
                    cgstAmount = computedCgst,
                    sgstAmount = computedSgst,
                    igstAmount = computedIgst,
                    cessAmount = computedCess,
                    totalTax = totalTax
                )
            )
        } else {
            emptyList()
        }

        val financials = FinancialSummary(
            grossSubTotal = grossSubTotal,
            totalMrp = totalMrp,
            totalDiscount = totalDiscount,
            netTaxableValue = computedTaxable,
            totalCgst = computedCgst,
            totalSgst = computedSgst,
            totalIgst = computedIgst,
            totalCess = computedCess,
            totalTax = totalTax,
            roundOff = voucher.roundOff,
            grandTotal = voucher.amount,
            paidAmount = effectivePaid,
            balanceDue = effectiveBalanceDue,
            youSavedAmount = youSaved,
            amountInWords = InvoicePdfPrinter.amountToIndianWords(voucher.amount),
            isInterState = isInterState,
            hsnSlabs = hsnSlabs,
            uomTotals = uomTotals
        )

        val effectiveTerms = settings.defaultTermsText.ifBlank { termsText }
        val termsLines = effectiveTerms.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Thermal receipt height estimate
        val thermalHeight = if (arch.isThermal) {
            val is58 = arch == TemplateArchitecture.THERMAL_58MM
            val itemH = if (spec.isPaymentDoc) 85 else (lineItems.size.coerceAtLeast(1) * (if (is58) 26 else 22))
            val qrH = if (settings.showBankQr && primaryBank?.upiId?.isNotBlank() == true) 92 else 0
            val termsH = if (settings.printTerms) (termsLines.size.coerceAtMost(4) * 10 + 18) else 0
            val wordsH = if (settings.printAmountInWords) 24 else 0
            val savedH = if (settings.includeYouSavedBanner && youSaved > 0.005) 16 else 0
            (250 + itemH + qrH + termsH + wordsH + savedH + (settings.topMarginMm * 2.8346f).toInt()).coerceAtLeast(300)
        } else {
            0
        }

        val geometry = buildGeometry(settings, thermalHeight)
        val columns = resolveColumns(settings, geometry.contentWidth, isInterState, masterLocks)

        val colDensityScale = when {
            columns.size >= 17 -> 0.72f
            columns.size >= 14 -> 0.80f
            columns.size >= 12 -> 0.88f
            else -> 1.0f
        }
        val bodyPt = settings.invoiceBodyPt * geometry.scale
        val nameColWidth = columns.firstOrNull { it.key == "col_name" }?.widthPt ?: 140f
        val avgCharW = ((bodyPt - 0.8f) * colDensityScale).coerceAtLeast(4.3f) * 0.54f
        val cellPadDouble = if (columns.size >= 16) 3.2f else if (columns.size >= 12) 4.4f else 7.0f
        val maxNameChars = ((nameColWidth - (if (settings.showProductImage) 20f else cellPadDouble)) / avgCharW).toInt().coerceIn(8, 68)
        val baseRowH = (bodyPt * 1.85f).coerceAtLeast(14.5f)
        val lineStepH = (bodyPt * 1.22f * colDensityScale).coerceAtLeast(7.2f)

        val hasSeparateUnitCol = columns.any { it.key == "col_unit" }
        val hasHsnCol = columns.any { it.key == "col_hsn" }

        val resolvedRows: List<ResolvedTableRow> = if (spec.isPaymentDoc) {
            emptyList()
        } else if (lineItems.isEmpty()) {
            val fallbackName = voucher.note.ifBlank { displayTitle }
            val wrapped = wrapTextByChars(fallbackName, maxNameChars, maxLines = 3)
            val rowH = max(baseRowH, wrapped.size * lineStepH + 6f)
            val cellMap = linkedMapOf<String, String>()
            columns.forEach { col ->
                cellMap[col.key] = when (col.key) {
                    "col_sl" -> "1"
                    "col_name" -> fallbackName
                    "col_qty" -> formatQty(1.0, decimalPlaces)
                    "col_rate" -> formatMoney(computedTaxable, decimalPlaces)
                    "col_taxable" -> formatMoney(computedTaxable, decimalPlaces)
                    "col_gst_rate" -> "${voucher.gstPercent}%"
                    "col_total" -> formatMoney(voucher.amount, decimalPlaces)
                    else -> "-"
                }
            }
            listOf(ResolvedTableRow(0, cellMap, wrapped, null, rowH))
        } else {
            lineItems.mapIndexed { idx, item ->
                val stock = stockItemsById[item.itemId]
                    ?: stockItemsByName[item.itemName.trim().lowercase(Locale.US)]
                val displayName = buildString {
                    append(item.itemName)
                    if (!hasHsnCol && item.hsnCode.isNotBlank()) {
                        append(" [${item.hsnCode}]")
                    }
                }
                val wrapped = wrapTextByChars(displayName, maxNameChars, maxLines = 3)
                val rowH = max(baseRowH, wrapped.size * lineStepH + 4.5f)
                val halfRate = item.gstRate / 2.0
                val lineTaxTotal = item.cgst + item.sgst + item.igst + item.cessAmount
                // Match Windows: item rows show crisp numeric Qty (unit appears in TOTAL row or dedicated UNIT col)
                val qtyText = formatQty(item.qty, decimalPlaces)
                val cells = linkedMapOf<String, String>()
                columns.forEach { col ->
                    cells[col.key] = when (col.key) {
                        "col_sl" -> "${idx + 1}"
                        "col_name" -> displayName
                        "col_code" -> (
                            ItemDisplaySanitizer.sanitizeDisplaySku(item.itemCode, stock?.serverId)
                                ?: ItemDisplaySanitizer.sanitizeDisplaySku(stock?.itemCode, stock?.serverId)
                            ) ?: "-"
                        "col_hsn" -> item.hsnCode.ifBlank { stock?.hsnCode.orEmpty() }.ifBlank { "-" }
                        "col_batch" -> item.batchNo.ifBlank { "-" }
                        "col_exp" -> item.expDate.ifBlank { "-" }
                        "col_mfg" -> "-"
                        "col_model" -> stock?.brand.orEmpty().ifBlank { "-" }
                        "col_size" -> stock?.category.orEmpty().ifBlank { "-" }
                        "col_qty" -> qtyText
                        "col_unit" -> item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                        "col_mrp" -> if (item.mrp > 0.0) formatMoney(item.mrp, decimalPlaces) else "-"
                        "col_rate" -> formatMoney(item.rate, decimalPlaces)
                        "col_disc_pct" -> InvoicePdfPrinter.formatDiscPct(item.discountPercent)
                        "col_disc_amt" -> formatMoney(item.discountAmount, decimalPlaces)
                        "col_taxable" -> formatMoney(item.taxableAmount, decimalPlaces)
                        "col_gst_rate" -> formatRatePct(item.gstRate)
                        "col_cgst_pct" -> if (item.cgst > 0.004) formatRatePct(halfRate) else "0%"
                        "col_cgst_amt" -> formatMoney(item.cgst, decimalPlaces)
                        "col_sgst_pct" -> if (item.sgst > 0.004) formatRatePct(halfRate) else "0%"
                        "col_sgst_amt" -> formatMoney(item.sgst, decimalPlaces)
                        "col_igst_pct" -> if (item.igst > 0.004) formatRatePct(item.gstRate) else "0%"
                        "col_tax_total" -> formatMoney(lineTaxTotal, decimalPlaces)
                        "col_total" -> formatMoney(item.totalAmount, decimalPlaces)
                        "col_barcode" -> stock?.barcode.orEmpty().ifBlank { item.itemCode.ifBlank { "-" } }
                        else -> ""
                    }
                }
                ResolvedTableRow(
                    index = idx,
                    cells = cells,
                    wrappedNameLines = wrapped,
                    itemImageUri = null, // StockItemEntity has no image URI field; never render fake placeholder images
                    rowHeightPt = rowH
                )
            }
        }

        // Bold table TOTAL row cells matching all 5 reference screenshots
        val totalRowCells = linkedMapOf<String, String>()
        val qtySummaryShort = if (settings.showQuantitySummation && uomTotals.isNotEmpty()) {
            uomTotals.entries.joinToString("\n") { (u, q) -> "${formatQty(q, decimalPlaces)} $u" }
        } else if (uomTotals.isNotEmpty()) {
            formatQty(uomTotals.values.sum(), decimalPlaces)
        } else ""

        columns.forEach { col ->
            totalRowCells[col.key] = when (col.key) {
                "col_name" -> "TOTAL"
                "col_qty" -> if (settings.showQuantitySummation) qtySummaryShort else ""
                "col_mrp" -> if (totalMrp > 0.004) "₹${formatMoney(totalMrp, decimalPlaces)}" else ""
                "col_disc_amt" -> if (lineDiscountSum > 0.004) "₹${formatMoney(lineDiscountSum, decimalPlaces)}" else ""
                "col_taxable" -> "₹${formatMoney(computedTaxable, decimalPlaces)}"
                "col_cgst_amt" -> if (computedCgst > 0.004) "₹${formatMoney(computedCgst, decimalPlaces)}" else ""
                "col_sgst_amt" -> if (computedSgst > 0.004) "₹${formatMoney(computedSgst, decimalPlaces)}" else ""
                "col_tax_total" -> if (totalTax > 0.004) "₹${formatMoney(totalTax, decimalPlaces)}" else ""
                "col_total" -> "₹${formatMoney(grossSubTotal, decimalPlaces)}"
                else -> ""
            }
        }

        val companyStateCode = extractStateCode(companyGstin, meta.companyState)
        val companyStateDisplay = meta.companyState.ifBlank {
            if (companyStateCode.isNotBlank()) "State ($companyStateCode)" else ""
        }
        val placeOfSupplyDisplay = formatStateBracketed(
            voucher.placeOfSupply.ifBlank { meta.partyState.ifBlank { meta.companyState } },
            voucher.partyGstin.ifBlank { companyGstin }
        )
        val partyStateDisplay = formatStateBracketed(
            meta.partyState.ifBlank { voucher.placeOfSupply.ifBlank { meta.companyState } },
            voucher.partyGstin
        )

        val resolvedDisplayDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)

        val paymentReceipt = if (spec.isPaymentDoc) {
            PaymentReceiptSummary(
                receiptNumber = resolvedDisplayDocNo,
                dateLabel = voucher.dateLabel,
                timeLabel = voucher.timeLabel,
                partyName = voucher.partyName.ifBlank { "Party" },
                partyGstin = voucher.partyGstin,
                partyAddress = meta.partyAddress,
                partyPhone = meta.partyPhone,
                partyState = partyStateDisplay,
                paymentMode = voucher.paymentMode.ifBlank { "Cash / Bank" },
                referenceNumber = voucher.referenceNumber,
                settledAmount = voucher.amount,
                discountAmount = voucher.discountAmount,
                totalSettled = voucher.amount + voucher.discountAmount,
                remarks = voucher.note,
                amountInWords = financials.amountInWords,
                isPaymentOut = spec.isPurchase
            )
        } else null

        val pageSlices = computePageSlices(
            arch = arch,
            geometry = geometry,
            settings = settings,
            rows = resolvedRows,
            isPaymentDoc = spec.isPaymentDoc,
            hsnCount = hsnSlabs.size,
            termsLineCount = termsLines.size,
            hasBankQr = settings.showBankQr && primaryBank != null,
            hasYouSaved = settings.includeYouSavedBanner && spec.showsSavingsBanner && !spec.isPurchase && youSaved > 0.005,
            baseRowH = baseRowH
        )

        return InvoiceDocumentPlan(
            architecture = arch,
            geometry = geometry,
            spec = spec,
            displayTitle = displayTitle,
            legalHeaderTitle = legalHeaderTitle,
            copyStampLabel = settings.copyStampLabel,
            companyName = companyName.ifBlank { "BUILDxGST Enterprise" },
            companyGstin = companyGstin.trim(),
            companyStateCode = companyStateCode,
            companyStateDisplay = companyStateDisplay,
            showSupplierGstin = settings.includeGstin || (spec.isTaxStatutoryDoc && companyGstin.isNotBlank()),
            showCompanyName = settings.printLegalName,
            showContactEmail = settings.includeContactEmail,
            placeOfSupplyDisplay = placeOfSupplyDisplay,
            partyHeading = if (spec.isPurchase) "DETAILS OF SUPPLIER | VENDOR:" else "DETAILS OF RECEIVER | BILLED TO:",
            partyName = voucher.partyName.ifBlank { "Cash / Walk-in" },
            partyGstin = voucher.partyGstin.trim().takeUnless { it.equals("URP", ignoreCase = true) || it.equals("UNREGISTERED", ignoreCase = true) }.orEmpty(),
            partyStateDisplay = partyStateDisplay,
            voucher = voucher,
            meta = meta,
            primaryBank = primaryBank,
            termsLines = termsLines,
            settings = settings,
            decimalPlaces = decimalPlaces,
            columns = columns,
            rows = resolvedRows,
            totalRowCells = totalRowCells,
            financials = financials,
            paymentReceipt = paymentReceipt,
            pageSlices = pageSlices,
            displayDocNumber = resolvedDisplayDocNo
        )
    }

    private fun formatRatePct(rate: Double): String {
        val rounded = (rate * 100.0).roundToLong() / 100.0
        return when {
            rounded % 1.0 == 0.0 -> "${rounded.toInt()}%"
            (rounded * 10.0) % 1.0 == 0.0 -> String.format(Locale.US, "%.1f%%", rounded)
            else -> String.format(Locale.US, "%.2f%%", rounded)
        }
    }

    private fun computePageSlices(
        arch: TemplateArchitecture,
        geometry: PageGeometry,
        settings: WindowsPrintSettings,
        rows: List<ResolvedTableRow>,
        isPaymentDoc: Boolean,
        hsnCount: Int,
        termsLineCount: Int,
        hasBankQr: Boolean,
        hasYouSaved: Boolean,
        baseRowH: Float
    ): List<PageSlice> {
        if (arch.isThermal || isPaymentDoc) {
            return listOf(
                PageSlice(
                    pageNumber = 1,
                    rows = rows,
                    blankFillerRows = 0,
                    includesTableFooterTotal = !isPaymentDoc,
                    includesBottomSections = true,
                    stretchExtraHeightPt = 0f
                )
            )
        }

        val scale = geometry.scale
        val is3ColHeader = arch == TemplateArchitecture.LANDSCAPE_LEDGER ||
            (geometry.isLandscape && (arch == TemplateArchitecture.TALLY_CLASSICAL || arch == TemplateArchitecture.MODERN_B2B_GST))
        val page1HeaderReserve = when {
            is3ColHeader -> 94f * scale
            arch == TemplateArchitecture.EXECUTIVE_THEME -> (if (geometry.isLandscape) 118f else 130f) * scale
            arch == TemplateArchitecture.MINIMAL_TAX -> (if (geometry.isLandscape) 112f else 122f) * scale
            arch == TemplateArchitecture.TALLY_CLASSICAL -> 128f * scale
            else -> 128f * scale
        }
        val continuationHeaderReserve = 30f * scale
        val tableHeaderH = (if (geometry.isLandscape) 19.5f else 21f) * scale
        val totalFooterRowH = 21f * scale
        val declarationH = if (settings.showDeclaration) 16.5f * scale else 0f

        val hsnH = if (settings.displayTaxSummary && hsnCount > 0) (31f + hsnCount.coerceAtMost(8) * 14.5f) * scale else 0f
        val financialRightH = (92f + (if (settings.showTotalMrpDiscount) 24f else 0f) + (if (hasYouSaved) 20f else 0f) + (if (settings.printAmountInWords) 16f else 0f)) * scale
        val splitSummaryH = max(hsnH, financialRightH)

        val bankQrH = if (hasBankQr) 60f * scale else 0f
        val termsH = if (settings.printTerms && termsLineCount > 0) (12f + termsLineCount.coerceAtMost(5) * 9.5f) * scale else 0f
        val sigH = if (settings.showSignatoryBox || settings.printDispatchVerification) 78f * scale else 0f
        val footerH = max(bankQrH + termsH + 10f * scale, sigH)
        val bottomTotalReserve = splitSummaryH + footerH + declarationH + 8f * scale

        val usableTotalH = (geometry.contentBottom - geometry.contentTop).coerceAtLeast(180f)
        val firstPageMaxRowsH = (usableTotalH - page1HeaderReserve - tableHeaderH - 12f).coerceAtLeast(60f)
        val contPageMaxRowsH = (usableTotalH - continuationHeaderReserve - tableHeaderH - 12f).coerceAtLeast(80f)

        val slices = mutableListOf<PageSlice>()
        var idx = 0
        var pageNum = 1

        while (idx < rows.size || slices.isEmpty()) {
            val isFirst = pageNum == 1
            val maxTableBodyH = if (isFirst) firstPageMaxRowsH else contPageMaxRowsH
            val pageRows = mutableListOf<ResolvedTableRow>()
            var usedH = 0f

            while (idx < rows.size) {
                val r = rows[idx]
                if (pageRows.isNotEmpty() && usedH + r.rowHeightPt > maxTableBodyH) {
                    break
                }
                pageRows.add(r)
                usedH += r.rowHeightPt
                idx++
            }

            val isLastDataSlice = idx >= rows.size
            if (!isLastDataSlice) {
                slices.add(
                    PageSlice(
                        pageNumber = pageNum,
                        rows = pageRows,
                        blankFillerRows = 0,
                        includesTableFooterTotal = false,
                        includesBottomSections = false,
                        stretchExtraHeightPt = 0f
                    )
                )
                pageNum++
            } else {
                // Compute how much height remains after table rows + TOTAL row for filler rows & bottom sections
                val remainingForFooter = maxTableBodyH - usedH - totalFooterRowH
                // Match Windows: keep invoice compact with zero blank rows unless Stretch Item Table is explicitly enabled
                val desiredBlankRows = if (settings.stretchItemTable) (settings.minLineRows - rows.size).coerceIn(0, 50) else 0
                if (remainingForFooter >= bottomTotalReserve) {
                    val spareAboveFooter = (remainingForFooter - bottomTotalReserve).coerceAtLeast(0f)
                    val fittingBlanks = minOf(desiredBlankRows, (spareAboveFooter / baseRowH).toInt().coerceAtLeast(0))
                    val afterBlanksSpare = (spareAboveFooter - fittingBlanks * baseRowH).coerceAtLeast(0f)
                    val stretchH = if (settings.stretchItemTable) afterBlanksSpare else 0f
                    slices.add(
                        PageSlice(
                            pageNumber = pageNum,
                            rows = pageRows,
                            blankFillerRows = fittingBlanks,
                            includesTableFooterTotal = true,
                            includesBottomSections = true,
                            stretchExtraHeightPt = stretchH
                        )
                    )
                } else {
                    // Put TOTAL row on current page if it fits, then move bottom totals/footer cleanly to next page
                    val totalFitsHere = (maxTableBodyH - usedH) >= totalFooterRowH
                    slices.add(
                        PageSlice(
                            pageNumber = pageNum,
                            rows = pageRows,
                            blankFillerRows = 0,
                            includesTableFooterTotal = totalFitsHere,
                            includesBottomSections = false,
                            stretchExtraHeightPt = 0f
                        )
                    )
                    pageNum++
                    val nextSpare = (contPageMaxRowsH - (if (totalFitsHere) 0f else totalFooterRowH) - bottomTotalReserve).coerceAtLeast(0f)
                    val fittingBlanks = minOf(desiredBlankRows, (nextSpare / baseRowH).toInt().coerceAtLeast(0))
                    slices.add(
                        PageSlice(
                            pageNumber = pageNum,
                            rows = emptyList(),
                            blankFillerRows = fittingBlanks,
                            includesTableFooterTotal = !totalFitsHere,
                            includesBottomSections = true,
                            stretchExtraHeightPt = if (settings.stretchItemTable) (nextSpare - fittingBlanks * baseRowH).coerceAtLeast(0f) else 0f
                        )
                    )
                }
                break
            }
        }

        // Safety invariant: every single input row must appear across slices with zero drops/duplicates
        return slices
    }
}
