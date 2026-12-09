package com.example.util

import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class BillItemMatchSource {
    NONE,
    SPEC_CONFLICT,
    INVENTORY_AUTO,
    LEARNED_FUZZY,
    LEARNED_EXACT,
    SUPPLIER_LEARNED
}

data class ScannedBillItem(
    val id: Long,
    val detectedName: String,
    val hsnCode: String = "",
    val quantity: Double = 1.0,
    val unit: String = "PCS",
    val rate: Double = 0.0,
    val scannedUnitPrice: Double = rate,
    val mrp: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Int = 18,
    val hasExplicitGst: Boolean = false,
    val lineTotalHint: Double = 0.0,
    val matchedStockItem: StockItemEntity? = null,
    val conflictCandidateItem: StockItemEntity? = null,
    val specConflicts: List<SpecConflict> = emptyList(),
    val matchScore: Double = 0.0,
    val matchSource: BillItemMatchSource = BillItemMatchSource.NONE,
    val isSelected: Boolean = true,
    val createAsNewProduct: Boolean = false
) {
    val unitPrice: Double get() = rate
    val hasSpecConflict: Boolean get() = specConflicts.isNotEmpty()
}

data class ParsedBillDocument(
    val items: List<ScannedBillItem>,
    val detectedInvoiceNumber: String = "",
    val detectedBillSubtotal: Double? = null,
    val detectedBillGst: Double? = null,
    val detectedBillGrandTotal: Double? = null
)

data class RowMathDiscrepancy(
    val calculatedTotal: Double,
    val billHintTotal: Double,
    val difference: Double
)

/**
 * 100% Offline Invoice Line Parser & Fuzzy Inventory Matcher.
 * Parses tabular A4 GST invoices, wholesale bills, and thermal receipts into structured product rows
 * (Product Name, HSN, Quantity, Unit, Unit Price/Rate, MRP, Discount %, GST %) and matches them to local inventory.
 */
object OfflineBillParser {

    private val VALID_GST_SLABS = setOf(0, 3, 5, 12, 18, 28)

    private val KNOWN_UNITS = setOf(
        "PCS", "PC", "NOS", "NO", "BOX", "BX", "KG", "KGS", "GM", "GMS", "G",
        "LTR", "LTRS", "L", "ML", "PKT", "PACK", "PKTS", "SET", "SETS",
        "PAIR", "PRS", "BTL", "BTLS", "BAG", "BAGS", "MTR", "MTRS", "DOZ",
        "STRIP", "STRIPS", "TAB", "TABS", "ROLL", "ROLLS", "CASE", "CTN",
        "UNIT", "UNITS", "TIN", "JAR", "CAN", "BOTTLE", "POUCH", "TUBE"
    )

    private val NOISE_LINE_KEYWORDS = listOf(
        "tax invoice", "bill of supply", "cash memo", "retail invoice", "estimate",
        "proforma", "gstin", "gst no", "gstin/uin", "pan no", "cin:", "fssai",
        "invoice no", "inv no", "bill no", "voucher no", "order no", "eway bill", "e-way",
        "dated", "due date", "place of supply", "reverse charge", "state code",
        "bill to", "ship to", "buyer", "consignee", "customer name", "party name",
        "sub total", "subtotal", "taxable value", "taxable amt", "total taxable",
        "grand total", "net payable", "net amount", "total amount", "total payable",
        "invoice total", "bill total", "amount payable", "balance due", "previous balance",
        "round off", "rounding", "received amount", "paid amount", "cash received",
        "amount in words", "rupees ", "inr ", "only.", "bank details", "bank name",
        "a/c no", "account no", "ifsc", "branch:", "upi id", "scan to pay",
        "terms & conditions", "terms and conditions", "subject to", "e.& o.e", "e & o.e",
        "authorized signatory", "authorised signatory", "thank you", "visit again",
        "hsn summary", "tax summary", "hsn/sac summary", "total tax", "output cgst",
        "output sgst", "output igst", "cgst @", "sgst @", "igst @", "add: cgst", "add: sgst",
        "add: igst", "less: discount", "overall discount", "shipping charge", "freight",
        "phone:", "mob:", "mobile:", "tel:", "email:", "www.", "http"
    )

    private val HEADER_KEYWORDS = listOf(
        "description", "particulars", "item name", "item", "product", "goods", "material",
        "hsn", "sac", "qty", "qnty", "quantity", "uom", "unit", "rate", "price", "mrp",
        "disc", "gst", "tax", "cgst", "sgst", "igst", "amt", "amount", "total", "val",
        "value", "net", "sl", "s.no", "sr."
    )

    private val PERCENT_REGEX = Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*%""")
    // Supports standard (1,250.50) and Indian lakh commas (1,25,000.50) as well as plain decimals
    private val NUMBER_REGEX = Regex("""\d+(?:,\d{2,3})*(?:\.\d{1,3})?""")
    private val OCR_DECIMAL_SPACE_REGEX = Regex("""(\d)\s*\.\s*(\d)""")
    private val OCR_COMMA_SPACE_REGEX = Regex("""(\d)\s*,\s*(\d{2,3})""")
    private val CURRENCY_PREFIX_REGEX = Regex("""(?i)(?:\b(?:rs\.?|inr)|₹)\s*(?=\d)""")
    private val AT_RATE_PREFIX_REGEX = Regex("""(?<=^|\s)@(?=\s*\d)""")
    private val ATTACHED_COL_UNIT_REGEX = Regex(
        """(?i)\b(\d+(?:\.\d{1,2})?)\s*(PCS|PC|NOS|NO|BOX|BX|PKT|PKTS|PACK|BTL|BTLS|BAG|BAGS|SET|SETS|PAIR|PRS|DOZ|STRIP|STRIPS|TAB|TABS|ROLL|ROLLS|CASE|CTN|UNIT|UNITS|TIN|JAR|CAN|POUCH|TUBE)\b"""
    )
    private val CURRENCY_SUFFIX_REGEX = Regex("""(\d)\s*/-""")
    private val SERIAL_PREFIX_REGEX = Regex("""^\s*(?:\d{1,3}[.)\]]|\#?\d{1,2}\s+)\s*""")
    private val MULTIPLY_QTY_RATE_REGEX = Regex(
        """(\d+(?:\.\d{1,2})?)\s*(?:[a-zA-Z]{1,6})?\s*[xX×*]\s*(?:₹|Rs\.?|INR|@)?\s*(\d+(?:,\d{2,3})*(?:\.\d{1,2})?)"""
    )

    private data class ColumnHints(
        val hasHsn: Boolean = false,
        val hasMrp: Boolean = false,
        val hasRate: Boolean = false,
        val hasDiscount: Boolean = false,
        val hasTaxable: Boolean = false,
        val hasGst: Boolean = false,
        val qtyBeforeRate: Boolean = true,
        val mrpBeforeRate: Boolean = true,
        val headerLineIndex: Int = -1
    )

    /**
     * Normalizes common OCR artifacts in numeric bill rows:
     * - Fixes spaces around decimal points ("120. 00" or "120 .00" -> "120.00")
     * - Fixes spaces around thousand/lakh commas ("1, 250.50" -> "1,250.50", "1, 25, 000" -> "1,25,000")
     * - Cleans currency prefixes/suffixes ("₹1,250.50", "Rs. 450/-" -> "1,250.50", "450")
     */
    internal fun normalizeOcrNumbers(raw: String): String {
        var s = raw
            .replace('|', ' ')
            .replace('₹', ' ')
            .replace('\u20B9', ' ')
        s = AT_RATE_PREFIX_REGEX.replace(s, " ")
        s = CURRENCY_PREFIX_REGEX.replace(s, " ")
        s = CURRENCY_SUFFIX_REGEX.replace(s, "$1")
        // Run twice to catch chained Indian commas like "1 , 25 , 000 . 50"
        s = OCR_COMMA_SPACE_REGEX.replace(s, "$1,$2")
        s = OCR_COMMA_SPACE_REGEX.replace(s, "$1,$2")
        s = OCR_DECIMAL_SPACE_REGEX.replace(s, "$1.$2")
        return normalizeWhitespace(s)
    }

    /**
     * Parses a numeric string that may contain currency symbols, commas, or OCR spaces.
     */
    fun parseFlexibleDouble(raw: String): Double? {
        val cleaned = normalizeOcrNumbers(raw)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        return cleaned.toDoubleOrNull()
    }

    private val INVOICE_NO_EXTRACT_REGEX = Regex(
        """(?i)(?:tax\s*invoice|invoice|inv|bill|voucher|memo)\s*(?:no\.?|number|#|:)\s*[:#\-]?\s*([A-Za-z0-9][A-Za-z0-9/\-_]{1,24})"""
    )

    fun parseAndMatchBill(
        lines: List<String>,
        stockItems: List<StockItemEntity>,
        isPurchase: Boolean,
        learnedAliases: Map<String, LearnedAliasEntry> = emptyMap(),
        supplierKey: String = "",
        supplierHint: SupplierParsingHint? = null
    ): List<ScannedBillItem> {
        val parsed = parseExtractedLines(lines)
        return parsed.map { item ->
            matchItemToInventory(
                scanned = item,
                stockItems = stockItems,
                isPurchase = isPurchase,
                learnedAliases = learnedAliases,
                supplierKey = supplierKey,
                supplierHint = supplierHint
            )
        }
    }

    /**
     * Full document parser: extracts item rows (matched with strict Spec Guard + per-firm/supplier aliases),
     * detected invoice number, and bill-level Subtotal / GST / Grand Total for cross-validation.
     */
    fun parseBillDocumentAndMatch(
        lines: List<String>,
        stockItems: List<StockItemEntity>,
        isPurchase: Boolean,
        learnedAliases: Map<String, LearnedAliasEntry> = emptyMap(),
        supplierKey: String = "",
        supplierHint: SupplierParsingHint? = null
    ): ParsedBillDocument {
        val items = parseAndMatchBill(
            lines = lines,
            stockItems = stockItems,
            isPurchase = isPurchase,
            learnedAliases = learnedAliases,
            supplierKey = supplierKey,
            supplierHint = supplierHint
        )
        val cleaned = lines.map { normalizeWhitespace(it) }.filter { it.isNotBlank() }
        val invNo = extractInvoiceNumber(cleaned)
        val (subtotal, gst, grandTotal) = extractBillSummaryTotals(cleaned)
        return ParsedBillDocument(
            items = items,
            detectedInvoiceNumber = invNo,
            detectedBillSubtotal = subtotal,
            detectedBillGst = gst,
            detectedBillGrandTotal = grandTotal
        )
    }

    internal fun extractInvoiceNumber(lines: List<String>): String {
        for (line in lines.take(25)) {
            val match = INVOICE_NO_EXTRACT_REGEX.find(line) ?: continue
            val candidate = match.groupValues[1].trim().trimEnd('.', ',', ';', ':')
            // Must contain at least one digit and not be a generic header word
            if (candidate.length >= 2 && candidate.any { it.isDigit() } &&
                !candidate.equals("date", ignoreCase = true)
            ) {
                return candidate
            }
        }
        return ""
    }

    internal fun extractBillSummaryTotals(lines: List<String>): Triple<Double?, Double?, Double?> {
        var subtotal: Double? = null
        var explicitTotalGst: Double? = null
        var cgstSum = 0.0
        var sgstSum = 0.0
        var igstSum = 0.0
        var grandTotal: Double? = null

        fun lastAmountOnLine(raw: String): Double? {
            val normalized = normalizeOcrNumbers(raw)
            val withoutPct = PERCENT_REGEX.replace(normalized, " ")
            return NUMBER_REGEX.findAll(withoutPct)
                .mapNotNull { it.value.replace(",", "").toDoubleOrNull() }
                .filter { it > 0.0 && it < 100_000_000.0 }
                .lastOrNull()
        }

        for (line in lines) {
            val lower = line.lowercase(Locale.US)
            when {
                lower.contains("grand total") ||
                    lower.contains("net payable") ||
                    lower.contains("total payable") ||
                    lower.contains("invoice total") ||
                    lower.contains("bill total") ||
                    lower.contains("amount payable") ||
                    lower.contains("net amount") -> {
                    lastAmountOnLine(line)?.let { grandTotal = it }
                }
                lower.contains("sub total") ||
                    lower.contains("subtotal") ||
                    lower.contains("total taxable") ||
                    lower.contains("taxable value") ||
                    lower.contains("taxable amount") -> {
                    lastAmountOnLine(line)?.let { subtotal = it }
                }
                lower.contains("total gst") || lower.contains("total tax") -> {
                    lastAmountOnLine(line)?.let { explicitTotalGst = it }
                }
                lower.contains("cgst") && !lower.contains("sgst") -> {
                    lastAmountOnLine(line)?.let { cgstSum = it }
                }
                lower.contains("sgst") && !lower.contains("cgst") -> {
                    lastAmountOnLine(line)?.let { sgstSum = it }
                }
                lower.contains("igst") -> {
                    lastAmountOnLine(line)?.let { igstSum = it }
                }
            }
        }

        val combinedTax = explicitTotalGst ?: run {
            val sum = cgstSum + sgstSum + igstSum
            if (sum > 0.0) round2(sum) else null
        }
        return Triple(subtotal, combinedTax, grandTotal)
    }

    /**
     * Checks whether a scanned invoice number already exists in the firm's saved vouchers
     * (prevents accidental double entry of the same Sale or Purchase bill).
     */
    fun findDuplicateVoucher(
        detectedInvoiceNo: String,
        existingVouchers: List<VoucherEntity>,
        isPurchase: Boolean,
        excludeVoucherId: Long? = null
    ): VoucherEntity? {
        val normTarget = normalizeInvoiceToken(detectedInvoiceNo)
        if (normTarget.length < 2) return null

        val supInvRegex = Regex("""(?i)sup\s*inv\s*:\s*([A-Za-z0-9/\-_]+)""")
        return existingVouchers.firstOrNull { v ->
            if (v.isDeleted) return@firstOrNull false
            if (excludeVoucherId != null && v.id == excludeVoucherId) return@firstOrNull false
            val matchesDirection = if (isPurchase) {
                v.voucherType == VoucherType.PURCHASE
            } else {
                v.voucherType == VoucherType.SALE
            }
            if (!matchesDirection) return@firstOrNull false

            val candidates = buildList {
                if (v.voucherNumber.isNotBlank()) add(v.voucherNumber)
                if (!v.officialDocNo.isNullOrBlank()) add(v.officialDocNo)
                supInvRegex.find(v.note)?.groupValues?.getOrNull(1)?.let { add(it) }
            }
            candidates.any { normalizeInvoiceToken(it) == normTarget }
        }
    }

    private fun normalizeInvoiceToken(raw: String): String {
        return raw.trim()
            .removePrefix("#")
            .replace(Regex("""\s+"""), "")
            .uppercase(Locale.US)
    }

    /**
     * Checks whether a row's calculated line total matches the bill's extracted line total hint.
     * Returns null when consistent (within ₹1 or 2%), or [RowMathDiscrepancy] when mismatched.
     */
    fun checkRowMathDiscrepancy(
        taxableAmount: Double,
        lineTotal: Double,
        lineTotalHint: Double
    ): RowMathDiscrepancy? {
        if (lineTotalHint <= 0.0) return null
        val diffPostTax = abs(lineTotal - lineTotalHint)
        val diffPreTax = abs(taxableAmount - lineTotalHint)
        val bestDiff = min(diffPostTax, diffPreTax)
        val tolerance = max(1.0, lineTotalHint * 0.02)
        return if (bestDiff > tolerance) {
            RowMathDiscrepancy(
                calculatedTotal = round2(lineTotal),
                billHintTotal = round2(lineTotalHint),
                difference = round2(lineTotal - lineTotalHint)
            )
        } else {
            null
        }
    }

    fun parseExtractedLines(rawLines: List<String>): List<ScannedBillItem> {
        val cleaned = rawLines
            .map { normalizeWhitespace(it) }
            .filter { it.length >= 2 }

        if (cleaned.isEmpty()) return emptyList()

        val hints = detectTableHeader(cleaned)
        val startIndex = if (hints.headerLineIndex >= 0) hints.headerLineIndex + 1 else 0
        val effectiveLines = if (startIndex < cleaned.size) cleaned.subList(startIndex, cleaned.size) else cleaned

        // Collect item lines, pausing on page-level Sub Total until a subsequent page table header/items resume,
        // and stopping permanently once we reach end-of-invoice totals / HSN summary / bank / terms blocks.
        val itemZoneLines = mutableListOf<String>()
        var hitItems = false
        var pausedAtSubtotal = false
        for (line in effectiveLines) {
            val lower = line.lowercase(Locale.US)
            if (isTableHeaderLine(lower)) {
                pausedAtSubtotal = false
                continue
            }
            if (isHardSummaryStopLine(lower)) {
                if (hitItems) break else continue
            }
            if (isPageSubtotalLine(lower)) {
                if (hitItems) pausedAtSubtotal = true
                continue
            }
            if (isNoiseLine(lower)) continue
            if (pausedAtSubtotal) {
                if (hasItemNumericSignature(line)) {
                    pausedAtSubtotal = false
                } else {
                    continue
                }
            }
            itemZoneLines.add(line)
            if (hasItemNumericSignature(line)) hitItems = true
        }

        val results = mutableListOf<ScannedBillItem>()
        var pendingNamePrefix: String? = null
        var nextId = System.currentTimeMillis()

        for (line in itemZoneLines) {
            val lower = line.lowercase(Locale.US)
            if (isNoiseLine(lower) || isTableHeaderLine(lower)) {
                pendingNamePrefix = null
                continue
            }

            val parsedDirect = parseSingleRow(line, hints, nextId)
            if (parsedDirect != null) {
                val combinedName = if (!pendingNamePrefix.isNullOrBlank() && parsedDirect.detectedName.length < 4) {
                    "$pendingNamePrefix ${parsedDirect.detectedName}".trim()
                } else if (!pendingNamePrefix.isNullOrBlank() && parsedDirect.detectedName.isBlank()) {
                    pendingNamePrefix
                } else {
                    parsedDirect.detectedName
                }
                pendingNamePrefix = null
                val finalName = cleanProductName(combinedName)
                if (finalName.length >= 2) {
                    results.add(parsedDirect.copy(detectedName = finalName))
                    nextId++
                }
            } else if (!pendingNamePrefix.isNullOrBlank() && hasNumericDetailsOnly(line)) {
                // Multi-line product: line 1 = product name, line 2 = qty/rate/gst/amount
                val mergedLine = "$pendingNamePrefix  $line"
                val parsedMerged = parseSingleRow(mergedLine, hints, nextId)
                if (parsedMerged != null) {
                    val finalName = cleanProductName(parsedMerged.detectedName)
                    if (finalName.length >= 2) {
                        results.add(parsedMerged.copy(detectedName = finalName))
                        nextId++
                    }
                }
                pendingNamePrefix = null
            } else if (looksLikeStandaloneProductName(line)) {
                pendingNamePrefix = cleanProductName(line)
            } else {
                pendingNamePrefix = null
            }
        }

        return results
    }

    private fun detectTableHeader(lines: List<String>): ColumnHints {
        for (i in lines.indices) {
            val lower = lines[i].lowercase(Locale.US)
            if (isTableHeaderLine(lower)) {
                val qtyIdx = listOf(lower.indexOf("qty"), lower.indexOf("quantity"))
                    .filter { it >= 0 }.minOrNull() ?: -1
                val rateIdx = listOf(lower.indexOf("rate"), lower.indexOf("unit price"), lower.indexOf("price"))
                    .filter { it >= 0 }.minOrNull() ?: -1
                val mrpIdx = lower.indexOf("mrp")
                return ColumnHints(
                    hasHsn = lower.contains("hsn") || lower.contains("sac"),
                    hasMrp = mrpIdx >= 0,
                    hasRate = rateIdx >= 0,
                    hasDiscount = lower.contains("disc"),
                    hasTaxable = lower.contains("taxable"),
                    hasGst = lower.contains("gst") || lower.contains("tax") || lower.contains("cgst") || lower.contains("igst"),
                    qtyBeforeRate = if (qtyIdx >= 0 && rateIdx >= 0) qtyIdx < rateIdx else true,
                    mrpBeforeRate = if (mrpIdx >= 0 && rateIdx >= 0) mrpIdx < rateIdx else true,
                    headerLineIndex = i
                )
            }
        }
        return ColumnHints()
    }

    private fun isTableHeaderLine(lower: String): Boolean {
        val matches = HEADER_KEYWORDS.count { kw -> lower.contains(kw) }
        return matches >= 3 || (matches >= 2 && (lower.contains("particular") || lower.contains("description") || lower.contains("item") || lower.contains("product")))
    }

    private fun isPageSubtotalLine(lower: String): Boolean {
        return lower.startsWith("sub total") ||
            lower.startsWith("subtotal") ||
            lower.startsWith("carried forward") ||
            lower.startsWith("brought forward") ||
            lower.startsWith("c/f") ||
            lower.startsWith("b/f")
    }

    private fun isHardSummaryStopLine(lower: String): Boolean {
        return lower.startsWith("grand total") ||
            lower.startsWith("total payable") ||
            lower.startsWith("net payable") ||
            lower.startsWith("net amount") ||
            lower.startsWith("total taxable") ||
            lower.startsWith("hsn summary") ||
            lower.startsWith("hsn/sac summary") ||
            lower.startsWith("tax summary") ||
            lower.startsWith("amount in words") ||
            lower.startsWith("bank details") ||
            lower.startsWith("terms & conditions") ||
            lower.startsWith("terms and conditions") ||
            Regex("""^\s*total\s*[:\-]?\s*(?:\d|₹|rs)""").containsMatchIn(lower)
    }

    private fun isSummaryStopLine(lower: String): Boolean {
        return isPageSubtotalLine(lower) || isHardSummaryStopLine(lower)
    }

    private fun isNoiseLine(lower: String): Boolean {
        if (lower.length < 2) return true
        if (Regex("""^[=\-_*#.:\s|]+$""").matches(lower)) return true
        // Skip pure date or phone lines
        if (Regex("""^\s*\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}\s*$""").matches(lower)) return true
        if (Regex("""^(?:\+91[\s\-]?)?[6-9]\d{9}$""").matches(lower.replace(" ", ""))) return true
        // Skip GSTIN pattern
        if (Regex("""\b\d{2}[a-z]{5}\d{4}[a-z]\d[a-z\d][a-z]\b""").containsMatchIn(lower)) return true
        // Reject "For <Company>" signatory lines without falsely dropping products like "Charger for iPhone"
        if ((lower.startsWith("for ") || lower.contains("for m/s")) && !hasItemNumericSignature(lower)) return true
        // Reject page number footers like "Page 1 of 2" or "Page 2" unconditionally
        if (Regex("""^\s*page\s*#?\s*\d+(?:\s*(?:/|of)\s*\d+)?\s*$""").matches(lower)) return true
        return NOISE_LINE_KEYWORDS.any { kw -> lower.contains(kw) }
    }

    private fun hasItemNumericSignature(line: String): Boolean {
        val normalized = ATTACHED_COL_UNIT_REGEX.replace(normalizeOcrNumbers(line), "$1 $2")
        val nums = NUMBER_REGEX.findAll(normalized).count()
        return nums >= 2 && normalized.any { it.isLetter() }
    }

    private fun hasNumericDetailsOnly(line: String): Boolean {
        val normalized = normalizeOcrNumbers(line)
        val nums = NUMBER_REGEX.findAll(normalized).count()
        val letters = normalized.count { it.isLetter() }
        return nums >= 2 && (letters <= 14 || MULTIPLY_QTY_RATE_REGEX.containsMatchIn(normalized))
    }

    private fun looksLikeStandaloneProductName(line: String): Boolean {
        val cleaned = cleanProductName(line)
        if (cleaned.length < 3) return false
        val letterCount = cleaned.count { it.isLetter() }
        val digitCount = cleaned.count { it.isDigit() }
        return letterCount >= 3 && letterCount > digitCount
    }

    private fun parseSingleRow(
        rawLine: String,
        hints: ColumnHints,
        id: Long
    ): ScannedBillItem? {
        // Normalize OCR spaces around decimals/commas and strip currency symbols first
        val normalizedRaw = normalizeOcrNumbers(rawLine)
        // Strip leading serial number like "1." or "02 "
        val lineNoSerial = normalizedRaw.replaceFirst(SERIAL_PREFIX_REGEX, "").trim()
        if (lineNoSerial.isBlank()) return null

        // Check for explicit "Qty x Rate" pattern (common in thermal / retail bills)
        val mulMatch = MULTIPLY_QTY_RATE_REGEX.find(lineNoSerial)

        // Extract explicit percentage tokens (e.g., 18%, 5%, 10%)
        val percentValues = PERCENT_REGEX.findAll(lineNoSerial)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .toList()

        // Determine GST % and Discount % from explicit % tokens
        var detectedGst: Int? = null
        var detectedDiscount = 0.0

        if (percentValues.isNotEmpty()) {
            // Handle split CGST + SGST (e.g., "9% 9%" -> 18%, "2.5% 2.5%" -> 5%)
            if (percentValues.size >= 2) {
                val lastTwo = percentValues.takeLast(2)
                if (abs(lastTwo[0] - lastTwo[1]) < 0.01) {
                    val combined = (lastTwo[0] + lastTwo[1]).roundToInt()
                    if (combined in VALID_GST_SLABS) {
                        detectedGst = combined
                        if (percentValues.size >= 3) {
                            detectedDiscount = percentValues.first().coerceIn(0.0, 95.0)
                        }
                    }
                }
            }
            if (detectedGst == null) {
                // Check from right-to-left: GST column usually comes after Discount column
                val gstCandidateIdx = percentValues.indexOfLast { v ->
                    abs(v - v.roundToInt()) < 0.01 && v.roundToInt() in VALID_GST_SLABS
                }
                if (gstCandidateIdx >= 0) {
                    detectedGst = percentValues[gstCandidateIdx].roundToInt()
                    val discCandidate = percentValues.filterIndexed { idx, _ -> idx != gstCandidateIdx }.firstOrNull()
                    if (discCandidate != null) {
                        detectedDiscount = discCandidate.coerceIn(0.0, 95.0)
                    }
                } else {
                    // Single non-GST percentage is likely discount
                    detectedDiscount = percentValues.first().coerceIn(0.0, 95.0)
                }
            }
        }

        // Remove explicit % tokens and separate unambiguously attached quantity units (e.g. "5PCS" -> "5 PCS")
        // while keeping pack specs like "500ml", "50g", "9W", "1L" intact inside product names
        val withoutPercents = ATTACHED_COL_UNIT_REGEX.replace(
            PERCENT_REGEX.replace(lineNoSerial, " "),
            "$1 $2"
        )

        // Detect standalone Unit token (e.g. "4 BTL", "10 PCS") — never mistake pack specs like "500ml", "50g", "1L" in product names!
        val rawTokens = withoutPercents.split(Regex("""\s+""")).filter { it.isNotBlank() }
        var detectedUnit = "PCS"
        var unitTokenIdx = -1
        for (idx in rawTokens.indices) {
            val token = rawTokens[idx]
            if (token.any { it.isDigit() }) continue // Pack size / spec token (e.g. 500ml, 50g, 20L) belongs to product name
            val cleanedToken = token.replace(Regex("""[^A-Za-z]"""), "").uppercase(Locale.US)
            val prevHasDigit = idx > 0 && rawTokens[idx - 1].any { it.isDigit() }
            if (cleanedToken in KNOWN_UNITS && prevHasDigit) {
                detectedUnit = normalizeUnit(cleanedToken)
                unitTokenIdx = idx
                break
            }
        }

        // Locate where the product name ends and the numeric columns begin
        val numericMatches = NUMBER_REGEX.findAll(withoutPercents).toList()
        if (numericMatches.isEmpty()) return null

        // Gather candidate numeric tokens that belong to the right-side columns (not part of product name like "100ml" or "500g")
        data class NumToken(
            val raw: String,
            val value: Double,
            val start: Int,
            val end: Int,
            val isInteger: Boolean,
            val digitsOnlyLen: Int,
            val hasAttachedUnitLetter: Boolean
        )

        val candidates = numericMatches.mapNotNull { m ->
            val raw = m.value
            val normalizedNum = raw.replace(",", "")
            val value = normalizedNum.toDoubleOrNull() ?: return@mapNotNull null
            val beforeChar = withoutPercents.getOrNull(m.range.first - 1)
            val afterChar = withoutPercents.getOrNull(m.range.last + 1)
            val attachedToWord = (beforeChar != null && beforeChar.isLetter() && beforeChar != 'x' && beforeChar != 'X') ||
                (afterChar != null && afterChar.isLetter() && afterChar !in setOf('x', 'X'))
            NumToken(
                raw = raw,
                value = value,
                start = m.range.first,
                end = m.range.last + 1,
                isInteger = !raw.contains('.'),
                digitsOnlyLen = normalizedNum.count { it.isDigit() },
                hasAttachedUnitLetter = attachedToWord
            )
        }

        // Split out trailing numeric column tokens (starting from the first non-word-attached number near middle/right)
        val columnTokens = candidates.filter { !it.hasAttachedUnitLetter }
        val allowSinglePriceRow = hints.headerLineIndex >= 0 &&
            columnTokens.size == 1 &&
            columnTokens[0].value >= 1.0 &&
            columnTokens[0].value < 100_000.0 &&
            (!columnTokens[0].isInteger || columnTokens[0].digitsOnlyLen <= 5) &&
            withoutPercents.substring(0, columnTokens[0].start).count { it.isLetter() } >= 3
        if (columnTokens.size < 2 && mulMatch == null && !allowSinglePriceRow) return null

        // Identify HSN code (4/6/8-digit integer, typically first numeric column after item name)
        var detectedHsn = ""
        val remainingNumbers = columnTokens.toMutableList()
        if (remainingNumbers.size >= 3) {
            val firstNum = remainingNumbers.first()
            val looksLikeHsn = firstNum.isInteger &&
                (firstNum.digitsOnlyLen == 4 || firstNum.digitsOnlyLen == 6 || firstNum.digitsOnlyLen == 8) &&
                firstNum.value >= 1000.0 &&
                !firstNum.raw.contains(",") &&
                (hints.hasHsn || firstNum.digitsOnlyLen >= 4) &&
                firstNum.value.toInt() !in 2020..2030
            if (looksLikeHsn) {
                detectedHsn = firstNum.raw
                remainingNumbers.removeAt(0)
            }
        }

        if (remainingNumbers.isEmpty()) return null

        // Determine product name substring (everything before the first numeric column or HSN)
        val firstColStart = if (detectedHsn.isNotEmpty()) {
            columnTokens.first().start
        } else {
            remainingNumbers.first().start
        }
        val namePart = withoutPercents.substring(0, firstColStart.coerceIn(0, withoutPercents.length))
            .replace(Regex("""[₹$|:/\-]+$"""), "")
            .trim()
        if (namePart.count { it.isLetter() } < 2) return null

        var qty = 1.0
        var rate = 0.0
        var detectedMrp = 0.0
        var lineTotal = 0.0

        if (mulMatch != null) {
            qty = mulMatch.groupValues[1].toDoubleOrNull()?.coerceAtLeast(0.01) ?: 1.0
            rate = mulMatch.groupValues[2].replace(",", "").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            lineTotal = remainingNumbers.lastOrNull()?.value ?: (qty * rate)
            rate = validateAndCorrectUnitPrice(
                qty = qty,
                candidateRate = rate,
                lineTotal = lineTotal,
                discountPct = detectedDiscount,
                gstPct = detectedGst
            )
        } else {
            val nums = remainingNumbers.map { it.value }
            val resolved = resolveQtyRateTotal(
                nums = nums,
                discountPct = detectedDiscount,
                gstPct = detectedGst,
                hints = hints,
                hasUnitToken = unitTokenIdx >= 0
            )
            qty = resolved.qty
            rate = resolved.rate
            detectedMrp = resolved.detectedMrp
            lineTotal = resolved.lineTotal
            if (detectedGst == null && resolved.inferredGst != null) {
                detectedGst = resolved.inferredGst
            }
            if (detectedDiscount == 0.0 && resolved.inferredDiscount > 0.0) {
                detectedDiscount = resolved.inferredDiscount
            }
            // Final cross-check guard to guarantee Unit Price is never accidentally Line Total / Taxable Total
            rate = validateAndCorrectUnitPrice(
                qty = qty,
                candidateRate = rate,
                lineTotal = lineTotal,
                discountPct = detectedDiscount,
                gstPct = detectedGst
            )
        }

        // Sanity bounds to reject garbage rows (like phone numbers or invoice numbers)
        if (qty <= 0.0 || qty > 100_000.0) return null
        if (rate < 0.0 || rate > 10_000_000.0) return null
        if (rate == 0.0 && lineTotal > 0.0 && qty > 0.0) {
            val discFactor = (1.0 - detectedDiscount / 100.0).coerceAtLeast(0.05)
            val taxFactor = 1.0 + (detectedGst ?: 0) / 100.0
            rate = lineTotal / (qty * discFactor * taxFactor)
        }
        if (rate <= 0.0 && lineTotal <= 0.0) return null

        // Clean product name (only strip standalone trailing unit word, never strip pack-size specs containing digits)
        val trailingUnitToken = if (unitTokenIdx > 0) rawTokens[unitTokenIdx] else ""
        val finalName = cleanProductName(
            if (trailingUnitToken.isNotBlank() &&
                !trailingUnitToken.any { it.isDigit() } &&
                namePart.endsWith(" $trailingUnitToken", ignoreCase = true)
            ) {
                namePart.dropLast(trailingUnitToken.length).trim()
            } else {
                namePart
            }
        )

        val cleanRate = round2(rate)
        return ScannedBillItem(
            id = id,
            detectedName = finalName,
            hsnCode = detectedHsn,
            quantity = roundQty(qty),
            unit = detectedUnit,
            rate = cleanRate,
            scannedUnitPrice = cleanRate,
            mrp = round2(detectedMrp),
            discountPercent = round2(detectedDiscount),
            gstPercent = detectedGst ?: 18,
            hasExplicitGst = detectedGst != null,
            lineTotalHint = round2(lineTotal)
        )
    }

    private data class ResolvedMath(
        val qty: Double,
        val rate: Double,
        val lineTotal: Double,
        val detectedMrp: Double = 0.0,
        val inferredGst: Int? = null,
        val inferredDiscount: Double = 0.0
    )

    /**
     * Post-parse math validation guard:
     * If Qty > 1 and the extracted rate accidentally equals the Line Total or Pre-Tax Line Total
     * (or `qty * rate` wildly exceeds `lineTotal`), derive the true pre-tax Unit Price from `lineTotal / qty`.
     */
    private fun validateAndCorrectUnitPrice(
        qty: Double,
        candidateRate: Double,
        lineTotal: Double,
        discountPct: Double,
        gstPct: Int?
    ): Double {
        if (qty <= 1.001 || lineTotal <= 0.0 || candidateRate <= 0.0) return candidateRate
        val discFactor = (1.0 - discountPct / 100.0).coerceAtLeast(0.05)
        val taxFactor = 1.0 + (gstPct ?: 0) / 100.0

        // Check if candidateRate ALREADY satisfies Qty * Rate ≈ Line Total (pre-tax or post-tax)
        val expectedPreTax = qty * candidateRate * discFactor
        val expectedPostTax = expectedPreTax * taxFactor
        if (relativeError(expectedPreTax, lineTotal) <= 0.04 ||
            relativeError(expectedPostTax, lineTotal) <= 0.04
        ) {
            return candidateRate
        }

        // Case 1: Accidentally grabbed Line Total (post-tax or net) as Unit Price
        if (relativeError(candidateRate, lineTotal) <= 0.03) {
            return round2(lineTotal / (qty * discFactor * taxFactor))
        }

        // Case 2: Accidentally grabbed Pre-Tax Taxable Total (= LineTotal / (1 + gst)) as Unit Price
        if ((gstPct ?: 0) > 0) {
            val taxableFromTotal = lineTotal / taxFactor
            if (relativeError(candidateRate, taxableFromTotal) <= 0.03) {
                return round2(taxableFromTotal / (qty * discFactor))
            }
        }

        // Case 3: Qty * Rate wildly exceeds Line Total (> 15% over even after discount)
        if (expectedPreTax > lineTotal * 1.15) {
            val derivedPost = lineTotal / (qty * discFactor * taxFactor)
            val derivedPre = lineTotal / (qty * discFactor)
            return round2(if ((gstPct ?: 0) > 0) derivedPost else derivedPre)
        }

        return candidateRate
    }

    /**
     * Uses invoice arithmetic consistency (`qty * rate * (1 - disc) * (1 + gst) ≈ amount`)
     * plus Taxable/Tax/MRP column verification to accurately separate Qty, Unit Price (Rate),
     * MRP, Discount %, GST %, and Line Total.
     */
    private fun resolveQtyRateTotal(
        nums: List<Double>,
        discountPct: Double,
        gstPct: Int?,
        hints: ColumnHints,
        hasUnitToken: Boolean
    ): ResolvedMath {
        if (nums.size == 1) {
            val total = nums[0]
            val unitRate = if (gstPct != null && gstPct > 0) {
                round2(total / (1.0 + gstPct / 100.0))
            } else total
            return ResolvedMath(qty = 1.0, rate = unitRate, lineTotal = total, inferredGst = gstPct)
        }

        if (nums.size == 2) {
            val a = nums[0]
            val b = nums[1]
            val discFactor = (1.0 - discountPct / 100.0).coerceAtLeast(0.05)
            val taxFactor = 1.0 + (gstPct ?: 0) / 100.0

            // If a ≈ b (or a * (1+gst) ≈ b), then Qty = 1 and a is Unit Price!
            if (a > 0.0 && b > 0.0) {
                if (relativeError(a * discFactor, b) <= 0.02 ||
                    (gstPct != null && gstPct > 0 && relativeError(a * discFactor * taxFactor, b) <= 0.025)
                ) {
                    return ResolvedMath(qty = 1.0, rate = round2(a), lineTotal = b, inferredGst = gstPct)
                }
            }

            // If first number looks like a small integer qty (or unit token was present) and second is Line Total
            val aIsInteger = abs(a - a.roundToInt()) < 0.001
            if (a in 1.0..999.0 && (aIsInteger || hasUnitToken) && b > 0.0) {
                val derivedRate = round2(b / (a * discFactor * taxFactor))
                return ResolvedMath(qty = a, rate = derivedRate, lineTotal = b, inferredGst = gstPct)
            }

            // Check if b / a is a clean small integer quantity (Rate before Total, Qty omitted)
            if (a > 0.0 && b > a) {
                val ratio = b / (a * discFactor * taxFactor)
                val roundedRatio = ratio.roundToInt().toDouble()
                if (roundedRatio in 2.0..500.0 && relativeError(ratio, roundedRatio) <= 0.015) {
                    return ResolvedMath(qty = roundedRatio, rate = round2(a), lineTotal = b, inferredGst = gstPct)
                }
            }

            return ResolvedMath(qty = 1.0, rate = round2(a), lineTotal = b, inferredGst = gstPct)
        }

        // 3+ numbers: last number is almost always the Line Total / Amount
        val total = nums.last()
        val body = nums.dropLast(1)

        var best: ResolvedMath? = null
        var bestScore = Double.MAX_VALUE

        val candidateGsts = if (gstPct != null) listOf(gstPct) else listOf(0, 5, 12, 18, 28, 3)

        // Try all ordered pairs (i = qty, j = unit price/rate) in body
        for (i in body.indices) {
            val q = body[i]
            if (q <= 0.0 || q > 50_000.0) continue
            val qIsInteger = abs(q - q.roundToInt()) < 0.001

            for (j in body.indices) {
                if (i == j) continue
                val r = body[j]
                if (r <= 0.0) continue

                val others = body.filterIndexed { idx, _ -> idx != i && idx != j }

                // Prefer expected column order (Qty before Rate on standard invoices)
                val orderPenalty = if (hints.qtyBeforeRate) {
                    if (i < j) 0.0 else 0.018
                } else {
                    if (j < i) 0.0 else 0.018
                }
                // Slight preference for integer Qty when comparing symmetric pairs like (5, 200) vs (200, 5)
                val qtyShapeBonus = if (qIsInteger && q <= 1000.0) -0.004 else 0.0

                // Identify inline GST slab & Discount % or Discount Rupee Amount from remaining columns
                val extraGst = if (gstPct == null && hints.hasGst) {
                    others.lastOrNull { v ->
                        abs(v - v.roundToInt()) < 0.01 && v.roundToInt() in VALID_GST_SLABS
                    }?.roundToInt()
                } else null

                val extraDiscPct = if (discountPct == 0.0 && hints.hasDiscount) {
                    others.firstOrNull { v ->
                        v in 0.1..60.0 && (extraGst == null || abs(v - extraGst.toDouble()) > 0.01)
                    } ?: 0.0
                } else 0.0

                // Identify potential MRP column (typically >= rate and <= 3x rate, and not equal to taxable/total)
                val candidateMrp = if (hints.hasMrp || others.isNotEmpty()) {
                    others.firstOrNull { v ->
                        v >= r * 0.999 &&
                            v <= r * 3.5 &&
                            relativeError(v, q * r) > 0.05 &&
                            relativeError(v, total) > 0.05 &&
                            (extraGst == null || abs(v - extraGst.toDouble()) > 0.01)
                    } ?: 0.0
                } else 0.0

                // Test discount scenarios: (a) detected % / inline %, (b) 0% if extraDiscPct was actually something else, (c) rupee discount amount in `others`
                val discountCandidates = mutableListOf<Pair<Double, Double>>() // Pair(discPct, taxable)
                val gross = q * r
                val primaryDisc = if (discountPct > 0.0) discountPct else extraDiscPct
                discountCandidates.add(primaryDisc to (gross * (1.0 - primaryDisc / 100.0)))
                if (discountPct == 0.0 && extraDiscPct > 0.0) {
                    discountCandidates.add(0.0 to gross)
                }
                if (discountPct == 0.0) {
                    // Check if one of the remaining columns is a flat Rupee discount (e.g., Disc ₹50 on gross ₹1000 -> 5%)
                    for (otherVal in others) {
                        if (otherVal > 0.0 && otherVal < gross * 0.65 && abs(otherVal - gross) > 0.01) {
                            val pct = (otherVal / gross) * 100.0
                            if (pct in 0.1..65.0) {
                                discountCandidates.add(pct to (gross - otherVal))
                            }
                        }
                    }
                }

                for ((effDisc, taxable) in discountCandidates) {
                    if (taxable <= 0.0) continue

                    // Check if another column in `body` explicitly matches `taxable` (common in Indian GST tables!)
                    val hasTaxableColumnMatch = others.any { v ->
                        relativeError(v, taxable) <= 0.015
                    }
                    val taxableBonus = if (hasTaxableColumnMatch) -0.016 else 0.0

                    // 1) Pre-tax match: Line Total == Taxable Amount
                    val errPreTax = relativeError(taxable, total)
                    val scorePreTax = (errPreTax + orderPenalty + qtyShapeBonus + taxableBonus).coerceAtLeast(0.0)
                    if (errPreTax <= 0.06 && scorePreTax < bestScore) {
                        bestScore = scorePreTax
                        best = ResolvedMath(
                            qty = q,
                            rate = r,
                            lineTotal = total,
                            detectedMrp = if (relativeError(candidateMrp, taxable) > 0.02) candidateMrp else 0.0,
                            inferredGst = gstPct ?: extraGst,
                            inferredDiscount = effDisc
                        )
                    }

                    // 2) Post-tax match: Line Total == Taxable * (1 + GST/100)
                    val testGsts = if (extraGst != null) listOf(extraGst) else candidateGsts
                    for (g in testGsts) {
                        val taxAmount = taxable * (g / 100.0)
                        val withTax = taxable + taxAmount
                        val errPostTax = relativeError(withTax, total)
                        if (errPostTax > 0.06) continue

                        // Bonus if `others` explicitly contains the exact GST amount or split CGST/SGST (= taxAmount / 2)
                        val hasTaxAmtColumnMatch = g > 0 && others.any { v ->
                            relativeError(v, taxAmount) <= 0.02 || relativeError(v, taxAmount / 2.0) <= 0.02
                        }
                        val taxAmtBonus = if (hasTaxAmtColumnMatch) -0.012 else 0.0
                        val unverifiedGstPenalty = if (gstPct == null && extraGst == null) 0.006 else 0.0

                        val scorePostTax = (
                            errPostTax + orderPenalty + qtyShapeBonus +
                                taxableBonus + taxAmtBonus + unverifiedGstPenalty
                            ).coerceAtLeast(0.0)

                        if (scorePostTax < bestScore) {
                            bestScore = scorePostTax
                            best = ResolvedMath(
                                qty = q,
                                rate = r,
                                lineTotal = total,
                                detectedMrp = if (
                                    relativeError(candidateMrp, taxable) > 0.02 &&
                                    relativeError(candidateMrp, taxAmount) > 0.02
                                ) candidateMrp else 0.0,
                                inferredGst = gstPct ?: extraGst ?: g,
                                inferredDiscount = effDisc
                            )
                        }
                    }
                }
            }
        }

        // If math verified cleanly, trust the mathematically proven Unit Price!
        if (best != null && bestScore <= 0.065) {
            return best
        }

        // Secondary math recovery: Rate column may have been dropped by OCR, leaving [Qty, Taxable, (TaxAmt), Total]
        val discFactor = (1.0 - discountPct / 100.0).coerceAtLeast(0.05)
        val recoveryQty = body.firstOrNull { it in 1.0..10_000.0 && abs(it - it.roundToInt()) < 0.001 }
            ?: body.firstOrNull { it in 0.01..10_000.0 }
            ?: 1.0
        val remainingBody = body.drop(1)

        // Check if one of the remaining columns is Taxable Amount (`taxable * (1 + gst) ≈ total`)
        for (candidateTaxable in remainingBody) {
            if (candidateTaxable <= 0.0 || candidateTaxable > total * 1.02) continue
            val gstsToTest = if (gstPct != null) listOf(gstPct) else listOf(0, 5, 12, 18, 28, 3)
            for (g in gstsToTest) {
                if (relativeError(candidateTaxable * (1.0 + g / 100.0), total) <= 0.025) {
                    val derivedUnitRate = round2(candidateTaxable / (recoveryQty * discFactor))
                    return ResolvedMath(
                        qty = recoveryQty,
                        rate = derivedUnitRate,
                        lineTotal = total,
                        inferredGst = gstPct ?: g,
                        inferredDiscount = discountPct
                    )
                }
            }
        }

        // Safe fallback: derive Unit Price from Line Total / Qty rather than blindly taking Taxable/Tax column!
        val taxFactor = 1.0 + (gstPct ?: 0) / 100.0
        val derivedFallbackRate = round2(total / (recoveryQty * discFactor * taxFactor))
        return ResolvedMath(
            qty = recoveryQty,
            rate = derivedFallbackRate,
            lineTotal = total,
            inferredGst = gstPct,
            inferredDiscount = discountPct
        )
    }

    fun matchItemToInventory(
        scanned: ScannedBillItem,
        stockItems: List<StockItemEntity>,
        isPurchase: Boolean,
        learnedAliases: Map<String, LearnedAliasEntry> = emptyMap(),
        supplierKey: String = "",
        supplierHint: SupplierParsingHint? = null
    ): ScannedBillItem {
        if (stockItems.isEmpty() || scanned.detectedName.isBlank()) {
            return scanned.copy(
                matchedStockItem = null,
                conflictCandidateItem = null,
                specConflicts = emptyList(),
                matchScore = 0.0,
                matchSource = BillItemMatchSource.NONE,
                gstPercent = if (scanned.hasExplicitGst) scanned.gstPercent else (supplierHint?.defaultGstPercent ?: scanned.gstPercent),
                createAsNewProduct = true
            )
        }

        // Strict Purchase Rate vs Sale Rate separation (never cross-contaminate rates!)
        fun separateInventoryRate(stock: StockItemEntity): Double {
            return if (isPurchase) stock.purchasePrice else stock.salePrice
        }

        // 1. Check Per-Firm & Per-Supplier Self-Learning Alias Memory FIRST
        val learnedHit = BillScanAliasStore.findLearnedMatch(
            detectedBillText = scanned.detectedName,
            aliases = learnedAliases,
            stockItems = stockItems,
            supplierKey = supplierKey
        )
        if (learnedHit != null) {
            val stock = learnedHit.stockItem
            val conflicts = ProductSpecGuard.detectConflicts(scanned.detectedName, stock)
            if (conflicts.isEmpty()) {
                val inventoryPrice = separateInventoryRate(stock)
                val effectiveRate = if (scanned.scannedUnitPrice > 0.0) scanned.scannedUnitPrice else inventoryPrice
                val learnedGst = if (scanned.hasExplicitGst) {
                    scanned.gstPercent
                } else {
                    learnedHit.entry.preferredGstPercent ?: stock.gstRate
                }
                val learnedDisc = if (scanned.discountPercent > 0.0) {
                    scanned.discountPercent
                } else {
                    learnedHit.entry.preferredDiscountPercent ?: 0.0
                }
                val learnedUnit = learnedHit.entry.preferredUnit.ifBlank {
                    scanned.unit.ifBlank { stock.unit.ifBlank { "PCS" } }
                }
                return scanned.copy(
                    matchedStockItem = stock,
                    conflictCandidateItem = null,
                    specConflicts = emptyList(),
                    matchScore = learnedHit.confidence,
                    matchSource = when {
                        learnedHit.isSupplierSpecific -> BillItemMatchSource.SUPPLIER_LEARNED
                        learnedHit.isExactAlias -> BillItemMatchSource.LEARNED_EXACT
                        else -> BillItemMatchSource.LEARNED_FUZZY
                    },
                    hsnCode = scanned.hsnCode.ifBlank { stock.hsnCode },
                    unit = learnedUnit,
                    rate = effectiveRate,
                    mrp = if (scanned.mrp > 0.0) scanned.mrp else stock.mrp,
                    discountPercent = learnedDisc,
                    gstPercent = learnedGst,
                    createAsNewProduct = false
                )
            }
            // If even a stored alias now conflicts with stock specs, fall through to find a safe match or flag SPEC_CONFLICT
        }

        // 2. Direct fuzzy similarity match against Inventory Master with Strict Attribute & Spec Mismatch Guard
        var bestSafeItem: StockItemEntity? = null
        var bestSafeScore = 0.0
        var bestConflictItem: StockItemEntity? = null
        var bestConflictScore = 0.0
        var bestConflicts: List<SpecConflict> = emptyList()

        for (stock in stockItems) {
            if (stock.isDeleted) continue
            val baseScore = computeSimilarityScore(scanned.detectedName, scanned.hsnCode, stock)
            if (baseScore < 0.35) continue
            val conflicts = ProductSpecGuard.detectConflicts(scanned.detectedName, stock)
            if (conflicts.isEmpty()) {
                val boosted = (baseScore + ProductSpecGuard.specAgreementBonus(scanned.detectedName, stock)).coerceAtMost(0.99)
                if (boosted > bestSafeScore) {
                    bestSafeScore = boosted
                    bestSafeItem = stock
                }
            } else if (baseScore > bestConflictScore) {
                bestConflictScore = baseScore
                bestConflictItem = stock
                bestConflicts = conflicts
            }
        }

        return when {
            bestSafeItem != null && bestSafeScore >= 0.42 -> {
                val inventoryPrice = separateInventoryRate(bestSafeItem)
                val effectiveRate = if (scanned.scannedUnitPrice > 0.0) scanned.scannedUnitPrice else inventoryPrice
                scanned.copy(
                    matchedStockItem = bestSafeItem,
                    conflictCandidateItem = null,
                    specConflicts = emptyList(),
                    matchScore = bestSafeScore,
                    matchSource = BillItemMatchSource.INVENTORY_AUTO,
                    hsnCode = scanned.hsnCode.ifBlank { bestSafeItem.hsnCode },
                    unit = scanned.unit.ifBlank { bestSafeItem.unit.ifBlank { "PCS" } },
                    rate = effectiveRate,
                    mrp = if (scanned.mrp > 0.0) scanned.mrp else bestSafeItem.mrp,
                    gstPercent = if (scanned.hasExplicitGst) scanned.gstPercent else bestSafeItem.gstRate,
                    createAsNewProduct = false
                )
            }
            bestConflictItem != null && bestConflictScore >= 0.48 -> {
                // BLOCK blind auto-match when specs conflict (e.g., 9W vs 12W or 500ml vs 1L)!
                scanned.copy(
                    matchedStockItem = null,
                    conflictCandidateItem = bestConflictItem,
                    specConflicts = bestConflicts,
                    matchScore = bestConflictScore,
                    matchSource = BillItemMatchSource.SPEC_CONFLICT,
                    gstPercent = if (scanned.hasExplicitGst) scanned.gstPercent else (supplierHint?.defaultGstPercent ?: scanned.gstPercent),
                    createAsNewProduct = false
                )
            }
            else -> {
                scanned.copy(
                    matchedStockItem = null,
                    conflictCandidateItem = null,
                    specConflicts = emptyList(),
                    matchScore = bestSafeScore,
                    matchSource = BillItemMatchSource.NONE,
                    gstPercent = if (scanned.hasExplicitGst) scanned.gstPercent else (supplierHint?.defaultGstPercent ?: scanned.gstPercent),
                    createAsNewProduct = false
                )
            }
        }
    }

    fun computeSimilarityScore(queryName: String, queryHsn: String, stock: StockItemEntity): Double {
        val normQuery = normalizeForMatch(queryName)
        val normStock = normalizeForMatch(stock.name)
        if (normQuery.isBlank() || normStock.isBlank()) return 0.0

        if (normQuery == normStock) return 1.0

        // Exact SKU or barcode match inside query
        if (stock.itemCode.isNotBlank() && normQuery.contains(normalizeForMatch(stock.itemCode))) {
            return 0.94
        }
        if (stock.barcode.isNotBlank() && normQuery.contains(normalizeForMatch(stock.barcode))) {
            return 0.96
        }

        val queryTokens = normQuery.split(" ").filter { it.length >= 2 }.toSet()
        val stockTokens = normStock.split(" ").filter { it.length >= 2 }.toSet()

        val tokenJaccard = if (queryTokens.isNotEmpty() && stockTokens.isNotEmpty()) {
            val inter = queryTokens.intersect(stockTokens).size.toDouble()
            val union = queryTokens.union(stockTokens).size.toDouble()
            inter / union
        } else 0.0

        val tokenCoverage = if (queryTokens.isNotEmpty() && stockTokens.isNotEmpty()) {
            val inter = queryTokens.intersect(stockTokens).size.toDouble()
            inter / min(queryTokens.size, stockTokens.size).toDouble()
        } else 0.0

        val substringBonus = when {
            normStock.contains(normQuery) || normQuery.contains(normStock) -> 0.85
            else -> 0.0
        }

        val dice = bigramDice(normQuery, normStock)
        val hsnBoost = if (queryHsn.isNotBlank() && stock.hsnCode.isNotBlank() &&
            queryHsn.trim() == stock.hsnCode.trim()
        ) 0.08 else 0.0

        val combined = max(
            substringBonus,
            (tokenJaccard * 0.45) + (tokenCoverage * 0.25) + (dice * 0.30)
        ) + hsnBoost

        return combined.coerceIn(0.0, 0.99)
    }

    private fun bigramDice(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return if (a == b) 1.0 else 0.0
        val aBigrams = (0 until a.length - 1).map { a.substring(it, it + 2) }.toSet()
        val bBigrams = (0 until b.length - 1).map { b.substring(it, it + 2) }.toSet()
        val intersection = aBigrams.intersect(bBigrams).size
        return (2.0 * intersection) / (aBigrams.size + bBigrams.size).toDouble()
    }

    private fun normalizeForMatch(s: String): String {
        return s.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun normalizeWhitespace(s: String): String {
        return s.replace('\t', ' ')
            .replace('\u00A0', ' ')
            .replace(Regex("""\s{2,}"""), "  ")
            .trim()
    }

    private fun cleanProductName(raw: String): String {
        return raw
            .replaceFirst(SERIAL_PREFIX_REGEX, "")
            .replace(Regex("""^[|•\-–—*.,:;\s]+"""), "")
            .replace(Regex("""[|•\-–—*.,:;\s]+$"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    private fun normalizeUnit(raw: String): String {
        return when (raw.uppercase(Locale.US)) {
            "PC", "PCS" -> "PCS"
            "NO", "NOS" -> "NOS"
            "BX", "BOX" -> "BOX"
            "KG", "KGS" -> "KG"
            "G", "GM", "GMS" -> "GM"
            "L", "LTR", "LTRS" -> "LTR"
            "ML" -> "ML"
            "PKT", "PKTS", "PACK" -> "PKT"
            "BTL", "BTLS", "BOTTLE" -> "BTL"
            "MTR", "MTRS" -> "MTR"
            "SET", "SETS" -> "SET"
            "PAIR", "PRS" -> "PAIR"
            "BAG", "BAGS" -> "BAG"
            "STRIP", "STRIPS" -> "STRIP"
            "TAB", "TABS" -> "TAB"
            "ROLL", "ROLLS" -> "ROLL"
            "UNIT", "UNITS" -> "PCS"
            else -> raw.uppercase(Locale.US)
        }
    }

    private fun relativeError(expected: Double, actual: Double): Double {
        if (actual <= 0.0) return Double.MAX_VALUE
        return abs(expected - actual) / max(actual, 1.0)
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

    private fun roundQty(v: Double): Double {
        return if (abs(v - v.roundToInt()) < 0.01) v.roundToInt().toDouble() else round2(v)
    }
}
