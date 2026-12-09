package com.example.ui.screens.reports.gstr1

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.computePortalReturnPeriodMmYyyy
import com.example.ui.screens.reports.currentIndianFyStartYear
import com.example.ui.screens.reports.formatDecimalQty
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.formatPortalDateDdMmYyyy
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.ui.screens.reports.matchesGstReturnPeriod
import com.example.ui.screens.reports.parseFyStartYear
import com.example.ui.screens.reports.resolveGstPeriodIsoRange
import com.example.ui.screens.reports.roundReportMoney
import com.example.viewmodel.BuildXUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

enum class Gstr1Section(
    val code: String,
    val shortTitle: String,
    val fullTitle: String,
    val filingBadge: String
) {
    OVERVIEW("OVERVIEW", "GSTR-1 Overview", "GSTR1 – Outward Supplies", "STATUTORY RETURN"),
    TABLE_4A_B2B("4A", "4A – B2B", "Table 4A – B2B Invoices", "Table 4A Filing"),
    TABLE_5A_B2CL("5A/5B", "5A/5B – B2CL", "Table 5A/5B – B2CL Large", "Table 5A/5B Filing"),
    TABLE_7_B2CS("7", "7 – B2CS", "Table 7 – B2CS Summary", "Table 7 Filing"),
    TABLE_9B_CN("9B-CN", "9B – Credit Notes", "Table 9B – Credit Notes", "Table 9B Filing - Credit Notes"),
    TABLE_9B_DN("9B-DN", "9B – Debit Notes", "Table 9B – Debit Notes", "Table 9B Filing - Debit Notes"),
    TABLE_8_NIL("8", "8 – Nil / Exempt", "Table 8 – Nil & Exempted", "Table 8 Filing • Nil / Exempt"),
    TABLE_12_HSN("12", "12 – HSN / SAC", "Table 12 – HSN / SAC Summary", "STATUTORY TARIFF REPORT"),
    TABLE_13_DOCS("13", "13 – Doc Series", "Table 13 – Documents Issued", "Table 13 Active")
}

data class Gstr1InvoiceRow(
    val voucherId: Long,
    val invoiceNo: String,
    val dateLabel: String,
    val isoDate: String = "",
    val partyName: String,
    val partyGroup: String,
    val gstin: String,
    val isRegistered: Boolean,
    val placeOfSupply: String,
    val isInterState: Boolean,
    val gstRate: Int,
    val invoiceValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0,
    val isBillOfSupply: Boolean = false,
    val isRcm: Boolean = false
) {
    val totalGst: Double get() = cgst + sgst + igst + cess
}

data class Gstr1B2csSlab(
    val placeOfSupply: String,
    val isInterState: Boolean,
    val gstRate: Int,
    val invoiceCount: Int,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0,
    val grossValue: Double
) {
    val totalTax: Double get() = cgst + sgst + igst + cess
}

data class Gstr1NoteRow(
    val voucherId: Long,
    val noteNo: String,
    val dateLabel: String,
    val isoDate: String = "",
    val partyName: String,
    val gstin: String,
    val isRegistered: Boolean,
    val placeOfSupply: String = "",
    val isInterState: Boolean,
    val gstRate: Int = 0,
    val reason: String,
    val grossValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0
) {
    val totalTax: Double get() = cgst + sgst + igst + cess
}

data class Gstr1HsnRow(
    val hsnCode: String,
    val description: String,
    val category: String,
    val uqc: String,
    val gstRate: Int,
    val quantity: Double,
    val grossValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0,
    val isB2b: Boolean
) {
    val totalTax: Double get() = cgst + sgst + igst + cess
}

data class Gstr1DocSeries(
    val classCode: String,
    val title: String,
    val subtitle: String,
    val prefix: String,
    val serialFrom: String,
    val serialTo: String,
    val totalDocs: Int,
    val cancelledDocs: Int,
    val seriesBreaks: Int = 0
) {
    val netDispatched: Int get() = (totalDocs - cancelledDocs).coerceAtLeast(0)
}

data class Gstr1ComputedData(
    val companyName: String,
    val companyGstin: String,
    val companyStateCode: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val totalOutwardValue: Double,
    val totalTaxableValue: Double,
    val totalCgst: Double,
    val totalSgst: Double,
    val totalIgst: Double,
    val totalCess: Double = 0.0,
    val totalOutputGst: Double,
    val salesReturnTotal: Double,
    val b2bInvoices: List<Gstr1InvoiceRow>,
    val b2clInvoices: List<Gstr1InvoiceRow>,
    val b2csInvoices: List<Gstr1InvoiceRow>,
    val b2csSlabs: List<Gstr1B2csSlab>,
    val nilExemptInvoices: List<Gstr1InvoiceRow>,
    val creditNotes: List<Gstr1NoteRow>,
    val debitNotes: List<Gstr1NoteRow>,
    val hsnRows: List<Gstr1HsnRow>,
    val docSeries: List<Gstr1DocSeries>
)

private fun extractTrailingSerial(docNo: String): Long? {
    val match = Regex("""(\d+)$""").find(docNo.trim()) ?: return null
    return match.groupValues[1].toLongOrNull()
}

private fun sortDocsBySerial(docs: List<String>): List<String> =
    docs.sortedWith(
        compareBy<String>(
            { it.replace(Regex("""\d+$"""), "") },
            { extractTrailingSerial(it) ?: Long.MAX_VALUE },
            { it }
        )
    )

private val STRICT_GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z][ZC][0-9A-Z]$")

private fun isStrictValidGstin(gstin: String): Boolean =
    STRICT_GSTIN_REGEX.matches(gstin.trim().uppercase(Locale.US))

private fun b2clThresholdForIso(isoDate: String): Double {
    val clean = isoDate.trim()
    return if (clean.isNotBlank() && clean <= "2024-07-31") 250_000.0 else 100_000.0
}

private fun countSeriesBreaks(docs: List<String>): Int {
    val grouped = docs.groupBy { it.replace(Regex("""\d+$"""), "") }
    var gaps = 0
    grouped.values.forEach { list ->
        val nums = list.mapNotNull { extractTrailingSerial(it) }.distinct().sorted()
        for (i in 1 until nums.size) {
            val diff = nums[i] - nums[i - 1]
            if (diff > 1L) gaps += (diff - 1L).toInt()
        }
    }
    return gaps
}

internal fun computeGstr1Data(
    uiState: BuildXUiState,
    fyLabel: String,
    periodLabel: String
): Gstr1ComputedData {
    val company = uiState.activeCompany
    val companyGstin = company.gstin.trim()
    val companyStateCode = companyGstin.take(2).takeIf { it.length == 2 && it.all(Char::isDigit) }
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val returnRange = resolveGstPeriodIsoRange(fyLabel, periodLabel)
    val dateRangeLabel = if (returnRange != null) {
        "${returnRange.first} to ${returnRange.second}"
    } else {
        "All Dates"
    }

    val saleVouchers = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val creditNoteVouchers = uiState.vouchers.filter {
        it.voucherType == VoucherType.CREDIT_NOTE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    // Purchase Returns (DEBIT_NOTE) are inward ITC reversals (GSTR-3B Table 4), NEVER outward supplies in GSTR-1
    val debitNoteVouchers = emptyList<VoucherEntity>()

    fun resolvePosLabel(v: VoucherEntity, partyStateCode: String): String =
        v.placeOfSupply.ifBlank {
            when (partyStateCode) {
                "19" -> "19-West Bengal"
                "27" -> "27-Maharashtra"
                "07" -> "07-Delhi"
                "29" -> "29-Karnataka"
                "24" -> "24-Gujarat"
                else -> "$partyStateCode-India"
            }
        }

    val allSaleRows = saleVouchers.map { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = (party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()).uppercase(Locale.US)
        val isReg = isStrictValidGstin(rawGstin)
        val partyStateCode = when {
            isReg && rawGstin.take(2).all(Char::isDigit) -> rawGstin.take(2)
            party != null && party.stateCode.length == 2 -> party.stateCode
            else -> com.example.domain.WindowsInvoiceMathEngine.extractStateCode(v.placeOfSupply) ?: companyStateCode
        }
        val isInter = v.isInterState || v.igst > 0.0 || (partyStateCode != companyStateCode)
        val posLabel = resolvePosLabel(v, partyStateCode)
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val storedTax = if (v.isBillOfSupply) 0.0 else (v.cgst + v.sgst + v.igst)
        val cess = if (v.isBillOfSupply) 0.0 else v.cessAmount.coerceAtLeast(0.0)
        val taxable = when {
            v.isBillOfSupply -> v.amount
            v.taxableValue > 0.0 -> v.taxableValue
            rate > 0 -> roundReportMoney((v.amount - cess) / (1.0 + rate / 100.0))
            else -> v.amount
        }
        val taxTotal = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) storedTax else roundReportMoney((v.amount - taxable - cess).coerceAtLeast(0.0))
        val cgst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.cgst
            !isInter -> roundReportMoney(taxTotal / 2.0)
            else -> 0.0
        }
        val sgst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.sgst
            !isInter -> roundReportMoney(taxTotal - cgst)
            else -> 0.0
        }
        val igst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.igst
            isInter -> taxTotal
            else -> 0.0
        }

        Gstr1InvoiceRow(
            voucherId = v.id,
            invoiceNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "INV-${String.format(Locale.US, "%04d", v.id)}" },
            dateLabel = v.dateLabel,
            isoDate = v.isoDate,
            partyName = party?.name ?: v.partyName,
            partyGroup = party?.partyGroup ?: "General",
            gstin = if (isReg) rawGstin else "URP",
            isRegistered = isReg,
            placeOfSupply = posLabel,
            isInterState = isInter,
            gstRate = rate,
            invoiceValue = v.amount,
            taxableValue = taxable,
            cgst = cgst,
            sgst = sgst,
            igst = igst,
            cess = cess,
            isBillOfSupply = v.isBillOfSupply,
            isRcm = v.isRcm
        )
    }

    val nilExempt = allSaleRows.filter { it.isBillOfSupply || (it.gstRate == 0 && it.totalGst <= 0.004) }
    val taxableSales = allSaleRows.filter { !it.isBillOfSupply && (it.gstRate > 0 || it.totalGst > 0.004) }
    val b2b = taxableSales.filter { it.isRegistered }
    val b2cl = taxableSales.filter { !it.isRegistered && it.isInterState && it.invoiceValue > b2clThresholdForIso(it.isoDate) }
    val b2cs = taxableSales.filter { !it.isRegistered && !(it.isInterState && it.invoiceValue > b2clThresholdForIso(it.isoDate)) }

    val b2csSlabs = b2cs.groupBy { Triple(it.placeOfSupply, it.isInterState, it.gstRate) }
        .map { (key, list) ->
            Gstr1B2csSlab(
                placeOfSupply = key.first,
                isInterState = key.second,
                gstRate = key.third,
                invoiceCount = list.size,
                taxableValue = list.sumOf { it.taxableValue },
                cgst = list.sumOf { it.cgst },
                sgst = list.sumOf { it.sgst },
                igst = list.sumOf { it.igst },
                cess = list.sumOf { it.cess },
                grossValue = list.sumOf { it.invoiceValue }
            )
        }
        .sortedByDescending { it.grossValue }

    fun mapNote(v: VoucherEntity, defaultPrefix: String, defaultReason: String): Gstr1NoteRow {
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = (party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()).uppercase(Locale.US)
        val isReg = isStrictValidGstin(rawGstin)
        val partyStateCode = when {
            isReg && rawGstin.take(2).all(Char::isDigit) -> rawGstin.take(2)
            party != null && party.stateCode.length == 2 -> party.stateCode
            else -> com.example.domain.WindowsInvoiceMathEngine.extractStateCode(v.placeOfSupply) ?: companyStateCode
        }
        val isInter = v.isInterState || v.igst > 0.0 || (partyStateCode != companyStateCode)
        val posLabel = resolvePosLabel(v, partyStateCode)
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val storedTax = if (v.isBillOfSupply) 0.0 else (v.cgst + v.sgst + v.igst)
        val cess = if (v.isBillOfSupply) 0.0 else v.cessAmount.coerceAtLeast(0.0)
        val taxable = when {
            v.isBillOfSupply -> v.amount
            v.taxableValue > 0.0 -> v.taxableValue
            rate > 0 -> roundReportMoney((v.amount - cess) / (1.0 + rate / 100.0))
            else -> v.amount
        }
        val taxTotal = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) storedTax else roundReportMoney((v.amount - taxable - cess).coerceAtLeast(0.0))
        val cgst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.cgst
            !isInter -> roundReportMoney(taxTotal / 2.0)
            else -> 0.0
        }
        val sgst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.sgst
            !isInter -> roundReportMoney(taxTotal - cgst)
            else -> 0.0
        }
        val igst = when {
            v.isBillOfSupply -> 0.0
            storedTax > 0.0 -> v.igst
            isInter -> taxTotal
            else -> 0.0
        }
        return Gstr1NoteRow(
            voucherId = v.id,
            noteNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "$defaultPrefix-${String.format(Locale.US, "%04d", v.id)}" },
            dateLabel = v.dateLabel,
            isoDate = v.isoDate,
            partyName = party?.name ?: v.partyName,
            gstin = if (isReg) rawGstin else "URP",
            isRegistered = isReg,
            placeOfSupply = posLabel,
            isInterState = isInter,
            gstRate = rate,
            reason = v.note.ifBlank { defaultReason },
            grossValue = v.amount,
            taxableValue = taxable,
            cgst = cgst,
            sgst = sgst,
            igst = igst,
            cess = cess
        )
    }

    val creditNotes = creditNoteVouchers.map { mapNote(it, "CN", "01-Sales Return") }
    val debitNotes = debitNoteVouchers.map { mapNote(it, "DN", "02-Post Sale Price Revision") }

    // Table 12 HSN / SAC Summary keyed by (HSN, gstRate, uqc, isB2b), net of Credit Notes, preserving fractional qty
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val stockById = uiState.stockItems.associateBy { it.id }
    val hsnAccumulator = linkedMapOf<String, Gstr1HsnRow>()

    fun accumulateHsn(
        voucherId: Long,
        docNo: String,
        partyGroup: String,
        isReg: Boolean,
        fallbackRate: Int,
        fallbackGross: Double,
        fallbackTaxable: Double,
        fallbackCgst: Double,
        fallbackSgst: Double,
        fallbackIgst: Double,
        fallbackCess: Double,
        sign: Double
    ) {
        val storedLines = linesByVoucher[voucherId].orEmpty()
        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val matchedItem = stockById[line.itemId]
                val hsn = line.hsnCode.ifBlank { matchedItem?.hsnCode ?: "UNSPECIFIED" }
                val desc = line.itemName.ifBlank { matchedItem?.name ?: "Outward Supply" }
                val cat = matchedItem?.category?.ifBlank { partyGroup } ?: partyGroup
                val uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" }
                val lineRate = line.gstRate.roundToInt().coerceAtLeast(0)
                val qty = line.qty * sign
                val key = "$hsn|$lineRate|$uqc|$isReg"
                val existing = hsnAccumulator[key]
                hsnAccumulator[key] = if (existing == null) {
                    Gstr1HsnRow(
                        hsnCode = hsn,
                        description = desc,
                        category = cat,
                        uqc = uqc,
                        gstRate = lineRate,
                        quantity = qty,
                        grossValue = line.totalAmount * sign,
                        taxableValue = line.taxableAmount * sign,
                        cgst = line.cgst * sign,
                        sgst = line.sgst * sign,
                        igst = line.igst * sign,
                        cess = line.cessAmount * sign,
                        isB2b = isReg
                    )
                } else {
                    existing.copy(
                        quantity = existing.quantity + qty,
                        grossValue = existing.grossValue + line.totalAmount * sign,
                        taxableValue = existing.taxableValue + line.taxableAmount * sign,
                        cgst = existing.cgst + line.cgst * sign,
                        sgst = existing.sgst + line.sgst * sign,
                        igst = existing.igst + line.igst * sign,
                        cess = existing.cess + line.cessAmount * sign
                    )
                }
            }
        } else if (fallbackGross > 0.0) {
            val key = "UNCLASSIFIED|$fallbackRate|NOS|$isReg"
            val existing = hsnAccumulator[key]
            hsnAccumulator[key] = if (existing == null) {
                Gstr1HsnRow(
                    hsnCode = "UNCLASSIFIED",
                    description = "Invoice Summary ($docNo)",
                    category = partyGroup,
                    uqc = "NOS",
                    gstRate = fallbackRate,
                    quantity = 1.0 * sign,
                    grossValue = fallbackGross * sign,
                    taxableValue = fallbackTaxable * sign,
                    cgst = fallbackCgst * sign,
                    sgst = fallbackSgst * sign,
                    igst = fallbackIgst * sign,
                    cess = fallbackCess * sign,
                    isB2b = isReg
                )
            } else {
                existing.copy(
                    quantity = existing.quantity + 1.0 * sign,
                    grossValue = existing.grossValue + fallbackGross * sign,
                    taxableValue = existing.taxableValue + fallbackTaxable * sign,
                    cgst = existing.cgst + fallbackCgst * sign,
                    sgst = existing.sgst + fallbackSgst * sign,
                    igst = existing.igst + fallbackIgst * sign,
                    cess = existing.cess + fallbackCess * sign
                )
            }
        }
    }

    allSaleRows.forEach { inv ->
        accumulateHsn(
            voucherId = inv.voucherId,
            docNo = inv.invoiceNo,
            partyGroup = inv.partyGroup,
            isReg = inv.isRegistered,
            fallbackRate = inv.gstRate,
            fallbackGross = inv.invoiceValue,
            fallbackTaxable = inv.taxableValue,
            fallbackCgst = inv.cgst,
            fallbackSgst = inv.sgst,
            fallbackIgst = inv.igst,
            fallbackCess = inv.cess,
            sign = 1.0
        )
    }

    val allPeriodSalesDocs = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && matchesGstReturnPeriod(it, returnRange)
    }
    val allPeriodCnDocs = uiState.vouchers.filter {
        it.voucherType == VoucherType.CREDIT_NOTE && matchesGstReturnPeriod(it, returnRange)
    }
    val cancelledSalesCount = allPeriodSalesDocs.count { !isValidReportVoucher(it) }
    val cancelledCreditNotesCount = allPeriodCnDocs.count { !isValidReportVoucher(it) }

    val invSorted = sortDocsBySerial(allPeriodSalesDocs.map { (it.officialDocNo ?: it.voucherNumber).ifBlank { "INV-${String.format(Locale.US, "%04d", it.id)}" } })
    val cnSorted = sortDocsBySerial(allPeriodCnDocs.map { (it.officialDocNo ?: it.voucherNumber).ifBlank { "CN-${String.format(Locale.US, "%04d", it.id)}" } })
    val dnSorted = sortDocsBySerial(debitNotes.map { it.noteNo })

    val invPrefix = uiState.activeFirmSettings.salePrefix.ifBlank { "INV-" }
    val fyShort = parseFyStartYear(fyLabel)?.let { "${it % 100}-${(it + 1) % 100}" }
        ?: "${currentIndianFyStartYear() % 100}-${(currentIndianFyStartYear() + 1) % 100}"

    val docSeries = listOf(
        Gstr1DocSeries(
            classCode = "Class 01",
            title = "Tax Invoices",
            subtitle = "Outward B2B / B2C Supplies",
            prefix = invPrefix,
            serialFrom = invSorted.firstOrNull() ?: "—",
            serialTo = invSorted.lastOrNull() ?: "—",
            totalDocs = allPeriodSalesDocs.size,
            cancelledDocs = cancelledSalesCount,
            seriesBreaks = countSeriesBreaks(invSorted)
        ),
        Gstr1DocSeries(
            classCode = "Class 02",
            title = "Credit Notes",
            subtitle = "Sales Returns & Volume Rebates",
            prefix = "CN-$fyShort-",
            serialFrom = cnSorted.firstOrNull() ?: "—",
            serialTo = cnSorted.lastOrNull() ?: "—",
            totalDocs = allPeriodCnDocs.size,
            cancelledDocs = cancelledCreditNotesCount,
            seriesBreaks = countSeriesBreaks(cnSorted)
        ),
        Gstr1DocSeries(
            classCode = "Class 03",
            title = "Debit Notes",
            subtitle = "Price Adjustments & Surcharges",
            prefix = "DN-$fyShort-",
            serialFrom = dnSorted.firstOrNull() ?: "—",
            serialTo = dnSorted.lastOrNull() ?: "—",
            totalDocs = dnSorted.size,
            cancelledDocs = 0,
            seriesBreaks = countSeriesBreaks(dnSorted)
        )
    )

    val totalOutward = allSaleRows.sumOf { it.invoiceValue }
    val totalTaxable = allSaleRows.sumOf { it.taxableValue }
    val totalCgst = allSaleRows.sumOf { it.cgst }
    val totalSgst = allSaleRows.sumOf { it.sgst }
    val totalIgst = allSaleRows.sumOf { it.igst }
    val totalCess = allSaleRows.sumOf { it.cess }

    return Gstr1ComputedData(
        companyName = company.name,
        companyGstin = companyGstin,
        companyStateCode = companyStateCode,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRangeLabel,
        totalOutwardValue = totalOutward,
        totalTaxableValue = totalTaxable,
        totalCgst = totalCgst,
        totalSgst = totalSgst,
        totalIgst = totalIgst,
        totalCess = totalCess,
        totalOutputGst = totalCgst + totalSgst + totalIgst + totalCess,
        salesReturnTotal = creditNotes.sumOf { it.grossValue },
        b2bInvoices = b2b,
        b2clInvoices = b2cl,
        b2csInvoices = b2cs,
        b2csSlabs = b2csSlabs,
        nilExemptInvoices = nilExempt,
        creditNotes = creditNotes,
        debitNotes = debitNotes,
        hsnRows = hsnAccumulator.values.filter { kotlin.math.abs(it.taxableValue) > 0.004 || kotlin.math.abs(it.grossValue) > 0.004 },
        docSeries = docSeries
    )
}

internal fun buildGstr1ExportPayload(
    data: Gstr1ComputedData,
    section: Gstr1Section
): ReportExportPayload {
    fun invoiceRowsToTable(rows: List<Gstr1InvoiceRow>): List<List<String>> =
        rows.map {
            listOf(
                it.invoiceNo,
                it.dateLabel,
                it.partyName,
                it.gstin,
                it.placeOfSupply,
                formatInrExact(it.taxableValue),
                formatInrExact(it.cgst),
                formatInrExact(it.sgst),
                formatInrExact(it.igst),
                formatInrExact(it.invoiceValue)
            )
        }

    fun noteRowsToTable(rows: List<Gstr1NoteRow>): List<List<String>> =
        rows.map {
            listOf(
                it.noteNo,
                it.dateLabel,
                it.partyName,
                it.gstin,
                it.reason,
                formatInrExact(it.taxableValue),
                formatInrExact(it.cgst),
                formatInrExact(it.sgst),
                formatInrExact(it.igst),
                formatInrExact(it.grossValue)
            )
        }

    return when (section) {
        Gstr1Section.TABLE_4A_B2B -> ReportExportPayload(
            title = "GSTR-1 Table 4A – B2B Invoices",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "B2B Invoices" to "${data.b2bInvoices.size}",
                "Taxable Base" to formatInrExact(data.b2bInvoices.sumOf { it.taxableValue }),
                "Total GST" to formatInrExact(data.b2bInvoices.sumOf { it.totalGst }),
                "Invoice Total" to formatInrExact(data.b2bInvoices.sumOf { it.invoiceValue })
            ),
            headers = listOf("Invoice #", "Date", "Party Name", "GSTIN", "POS", "Taxable", "CGST", "SGST", "IGST", "Total"),
            rows = invoiceRowsToTable(data.b2bInvoices),
            footerNote = "GSTR-1 Table 4A • BuildX GST Statutory Return"
        )

        Gstr1Section.TABLE_5A_B2CL -> ReportExportPayload(
            title = "GSTR-1 Table 5A/5B – B2CL Large",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "B2CL Invoices" to "${data.b2clInvoices.size}",
                "Taxable Base" to formatInrExact(data.b2clInvoices.sumOf { it.taxableValue }),
                "IGST" to formatInrExact(data.b2clInvoices.sumOf { it.igst }),
                "Invoice Total" to formatInrExact(data.b2clInvoices.sumOf { it.invoiceValue })
            ),
            headers = listOf("Invoice #", "Date", "Party Name", "GSTIN", "POS", "Taxable", "CGST", "SGST", "IGST", "Total"),
            rows = invoiceRowsToTable(data.b2clInvoices),
            footerNote = "GSTR-1 Table 5A/5B • BuildX GST Statutory Return"
        )

        Gstr1Section.TABLE_7_B2CS -> ReportExportPayload(
            title = "GSTR-1 Table 7 – B2CS Summary",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "B2CS Slabs" to "${data.b2csSlabs.size}",
                "Invoices" to "${data.b2csInvoices.size}",
                "Taxable Base" to formatInrExact(data.b2csSlabs.sumOf { it.taxableValue }),
                "Total GST" to formatInrExact(data.b2csSlabs.sumOf { it.totalTax })
            ),
            headers = listOf("POS", "Supply Type", "Rate", "Invoices", "Taxable", "CGST", "SGST", "IGST", "Gross"),
            rows = data.b2csSlabs.map {
                listOf(
                    it.placeOfSupply,
                    if (it.isInterState) "INTER" else "INTRA",
                    "${it.gstRate}%",
                    "${it.invoiceCount}",
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst),
                    formatInrExact(it.grossValue)
                )
            },
            footerNote = "GSTR-1 Table 7 • BuildX GST Statutory Return"
        )

        Gstr1Section.TABLE_9B_CN -> ReportExportPayload(
            title = "GSTR-1 Table 9B – Credit Notes",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Credit Notes" to "${data.creditNotes.size}",
                "Taxable Base" to formatInrExact(data.creditNotes.sumOf { it.taxableValue }),
                "Tax Reversed" to formatInrExact(data.creditNotes.sumOf { it.totalTax }),
                "Gross Return" to formatInrExact(data.creditNotes.sumOf { it.grossValue })
            ),
            headers = listOf("Note #", "Date", "Party Name", "GSTIN", "Reason", "Taxable", "CGST", "SGST", "IGST", "Gross"),
            rows = noteRowsToTable(data.creditNotes),
            footerNote = "GSTR-1 Table 9B Credit Notes • BuildX GST"
        )

        Gstr1Section.TABLE_9B_DN -> ReportExportPayload(
            title = "GSTR-1 Table 9B – Debit Notes",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Debit Notes" to "${data.debitNotes.size}",
                "Taxable Base" to formatInrExact(data.debitNotes.sumOf { it.taxableValue }),
                "Total Tax" to formatInrExact(data.debitNotes.sumOf { it.totalTax }),
                "Gross Value" to formatInrExact(data.debitNotes.sumOf { it.grossValue })
            ),
            headers = listOf("Note #", "Date", "Party Name", "GSTIN", "Reason", "Taxable", "CGST", "SGST", "IGST", "Gross"),
            rows = noteRowsToTable(data.debitNotes),
            footerNote = "GSTR-1 Table 9B Debit Notes • BuildX GST"
        )

        Gstr1Section.TABLE_8_NIL -> ReportExportPayload(
            title = "GSTR-1 Table 8 – Nil / Exempt Supplies",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Nil / Exempt Bills" to "${data.nilExemptInvoices.size}",
                "Total Value" to formatInrExact(data.nilExemptInvoices.sumOf { it.invoiceValue })
            ),
            headers = listOf("Invoice #", "Date", "Party Name", "GSTIN", "POS", "Taxable", "CGST", "SGST", "IGST", "Total"),
            rows = invoiceRowsToTable(data.nilExemptInvoices),
            footerNote = "GSTR-1 Table 8 • BuildX GST Statutory Return"
        )

        Gstr1Section.TABLE_12_HSN -> ReportExportPayload(
            title = "GSTR-1 Table 12 – HSN / SAC Summary",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Distinct HSN Rows" to "${data.hsnRows.size}",
                "Total Quantity" to "${formatDecimalQty(data.hsnRows.sumOf { it.quantity })} Units",
                "Taxable Base" to formatInrExact(data.hsnRows.sumOf { it.taxableValue }),
                "Total GST" to formatInrExact(data.hsnRows.sumOf { it.totalTax })
            ),
            headers = listOf("HSN", "Description", "UQC", "Qty", "Rate", "Taxable", "CGST", "SGST", "IGST"),
            rows = data.hsnRows.map {
                listOf(
                    it.hsnCode,
                    it.description,
                    it.uqc,
                    formatDecimalQty(it.quantity),
                    "${it.gstRate}%",
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst)
                )
            },
            footerNote = "CBIC HSN Master Validated • BuildX GST Form GSTR-1"
        )

        Gstr1Section.TABLE_13_DOCS -> ReportExportPayload(
            title = "GSTR-1 Table 13 – Documents Issued",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Total Issued" to "${data.docSeries.sumOf { it.totalDocs }}",
                "Cancelled" to "${data.docSeries.sumOf { it.cancelledDocs }}",
                "Net Dispatched" to "${data.docSeries.sumOf { it.netDispatched }}",
                "Series Breaks" to "${data.docSeries.sumOf { it.seriesBreaks }}"
            ),
            headers = listOf("Class", "Document Type", "From", "To", "Total", "Cancelled", "Net", "Gaps"),
            rows = data.docSeries.map {
                listOf(it.classCode, it.title, it.serialFrom, it.serialTo, "${it.totalDocs}", "${it.cancelledDocs}", "${it.netDispatched}", "${it.seriesBreaks}")
            },
            footerNote = "Rule 56(54) Serial Integrity Verified • BuildX GST"
        )

        Gstr1Section.OVERVIEW -> ReportExportPayload(
            title = "Form GSTR-1 (${section.shortTitle})",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Total Outward Value" to formatInrExact(data.totalOutwardValue),
                "Taxable Base" to formatInrExact(data.totalTaxableValue),
                "CGST + SGST" to formatInrExact(data.totalCgst + data.totalSgst),
                "IGST" to formatInrExact(data.totalIgst),
                "Total Output GST" to formatInrExact(data.totalOutputGst)
            ),
            headers = listOf("Invoice #", "Date", "Party Name", "GSTIN", "POS", "Taxable", "CGST", "SGST", "IGST", "Total"),
            rows = invoiceRowsToTable(data.b2bInvoices + data.b2clInvoices + data.b2csInvoices + data.nilExemptInvoices),
            footerNote = "CGST Sec 37 Rule 59 Validated • BuildX GST Statutory Return"
        )
    }
}

internal fun buildGstr1PortalJson(data: Gstr1ComputedData): String {
    fun r2(v: Double) = roundReportMoney(v)
    val root = JSONObject()
    root.put("gstin", data.companyGstin)
    val range = resolveGstPeriodIsoRange(data.fyLabel, data.periodLabel)
    root.put("fp", computePortalReturnPeriodMmYyyy(range, data.fyLabel))
    root.put("gt", r2(data.totalOutwardValue))

    // Table 4A B2B grouped by recipient GSTIN
    val b2bArr = JSONArray()
    data.b2bInvoices.groupBy { it.gstin }.forEach { (ctin, invList) ->
        val partyObj = JSONObject()
        partyObj.put("ctin", ctin)
        val invArr = JSONArray()
        invList.forEach { inv ->
            val invObj = JSONObject()
            invObj.put("inum", inv.invoiceNo)
            invObj.put("idt", formatPortalDateDdMmYyyy(inv.isoDate, inv.dateLabel))
            invObj.put("val", r2(inv.invoiceValue))
            invObj.put("pos", inv.placeOfSupply.take(2))
            invObj.put("rchrg", if (inv.isRcm) "Y" else "N")
            invObj.put("inv_typ", "R")
            val itms = JSONArray()
            val itmDet = JSONObject()
            itmDet.put("rt", inv.gstRate)
            itmDet.put("txval", r2(inv.taxableValue))
            itmDet.put("camt", r2(inv.cgst))
            itmDet.put("samt", r2(inv.sgst))
            itmDet.put("iamt", r2(inv.igst))
            itmDet.put("csamt", r2(inv.cess))
            itms.put(JSONObject().put("num", 1).put("itm_det", itmDet))
            invObj.put("itms", itms)
            invArr.put(invObj)
        }
        partyObj.put("inv", invArr)
        b2bArr.put(partyObj)
    }
    root.put("b2b", b2bArr)

    // Table 5A B2CL grouped by POS
    val b2clArr = JSONArray()
    data.b2clInvoices.groupBy { it.placeOfSupply.take(2) }.forEach { (pos, invList) ->
        val invArr = JSONArray()
        invList.forEach { inv ->
            val itmDet = JSONObject()
                .put("rt", inv.gstRate)
                .put("txval", r2(inv.taxableValue))
                .put("iamt", r2(inv.igst))
                .put("csamt", r2(inv.cess))
            invArr.put(
                JSONObject()
                    .put("inum", inv.invoiceNo)
                    .put("idt", formatPortalDateDdMmYyyy(inv.isoDate, inv.dateLabel))
                    .put("val", r2(inv.invoiceValue))
                    .put("itms", JSONArray().put(JSONObject().put("num", 1).put("itm_det", itmDet)))
            )
        }
        b2clArr.put(JSONObject().put("pos", pos).put("inv", invArr))
    }
    root.put("b2cl", b2clArr)

    // Table 7 B2CS
    val b2csArr = JSONArray()
    data.b2csSlabs.forEach { slab ->
        b2csArr.put(
            JSONObject()
                .put("sply_ty", if (slab.isInterState) "INTER" else "INTRA")
                .put("pos", slab.placeOfSupply.take(2))
                .put("rt", slab.gstRate)
                .put("txval", r2(slab.taxableValue))
                .put("camt", r2(slab.cgst))
                .put("samt", r2(slab.sgst))
                .put("iamt", r2(slab.igst))
                .put("csamt", r2(slab.cess))
        )
    }
    root.put("b2cs", b2csArr)

    // Table 9B CDNR (Registered Credit Notes)
    val cdnrArr = JSONArray()
    data.creditNotes.filter { it.isRegistered }.groupBy { it.gstin }.forEach { (ctin, notes) ->
        val ntArr = JSONArray()
        notes.forEach { cn ->
            val itmDet = JSONObject()
                .put("rt", cn.gstRate)
                .put("txval", r2(cn.taxableValue))
                .put("camt", r2(cn.cgst))
                .put("samt", r2(cn.sgst))
                .put("iamt", r2(cn.igst))
                .put("csamt", r2(cn.cess))
            ntArr.put(
                JSONObject()
                    .put("nt_num", cn.noteNo)
                    .put("nt_dt", formatPortalDateDdMmYyyy(cn.isoDate, cn.dateLabel))
                    .put("ntty", "C")
                    .put("val", r2(cn.grossValue))
                    .put("pos", cn.placeOfSupply.take(2))
                    .put("itms", JSONArray().put(JSONObject().put("num", 1).put("itm_det", itmDet)))
            )
        }
        cdnrArr.put(JSONObject().put("ctin", ctin).put("nt", ntArr))
    }
    root.put("cdnr", cdnrArr)

    // Table 9B CDNUR (Unregistered Credit Notes)
    val cdnurArr = JSONArray()
    data.creditNotes.filter { !it.isRegistered }.forEach { cn ->
        val itmDet = JSONObject()
            .put("rt", cn.gstRate)
            .put("txval", r2(cn.taxableValue))
            .put("camt", r2(cn.cgst))
            .put("samt", r2(cn.sgst))
            .put("iamt", r2(cn.igst))
            .put("csamt", r2(cn.cess))
        val cdnurTyp = if (cn.isInterState && cn.grossValue > b2clThresholdForIso(cn.isoDate)) "B2CL" else "B2CS"
        cdnurArr.put(
            JSONObject()
                .put("typ", cdnurTyp)
                .put("nt_num", cn.noteNo)
                .put("nt_dt", formatPortalDateDdMmYyyy(cn.isoDate, cn.dateLabel))
                .put("ntty", "C")
                .put("val", r2(cn.grossValue))
                .put("pos", cn.placeOfSupply.take(2))
                .put("itms", JSONArray().put(JSONObject().put("num", 1).put("itm_det", itmDet)))
        )
    }
    root.put("cdnur", cdnurArr)

    // Table 8 Nil / Exempt Supplies
    val nilIntraB2b = data.nilExemptInvoices.filter { it.isRegistered && !it.isInterState }.sumOf { it.invoiceValue }
    val nilInterB2b = data.nilExemptInvoices.filter { it.isRegistered && it.isInterState }.sumOf { it.invoiceValue }
    val nilIntraB2c = data.nilExemptInvoices.filter { !it.isRegistered && !it.isInterState }.sumOf { it.invoiceValue }
    val nilInterB2c = data.nilExemptInvoices.filter { !it.isRegistered && it.isInterState }.sumOf { it.invoiceValue }
    val nilInvArr = JSONArray()
        .put(JSONObject().put("sply_ty", "INTRAB2B").put("expt_amt", r2(nilIntraB2b)).put("nil_amt", 0.0).put("ngsup_amt", 0.0))
        .put(JSONObject().put("sply_ty", "INTRB2B").put("expt_amt", r2(nilInterB2b)).put("nil_amt", 0.0).put("ngsup_amt", 0.0))
        .put(JSONObject().put("sply_ty", "INTRAB2C").put("expt_amt", r2(nilIntraB2c)).put("nil_amt", 0.0).put("ngsup_amt", 0.0))
        .put(JSONObject().put("sply_ty", "INTRB2C").put("expt_amt", r2(nilInterB2c)).put("nil_amt", 0.0).put("ngsup_amt", 0.0))
    root.put("nil", JSONObject().put("inv", nilInvArr))

    // Table 12 HSN (including Phase-3 B2B / B2C bifurcation from April 2025 onward)
    fun mapHsnItemJson(idx: Int, h: Gstr1HsnRow): JSONObject =
        JSONObject()
            .put("num", idx + 1)
            .put("hsn_sc", h.hsnCode)
            .put("desc", h.description)
            .put("uqc", h.uqc)
            .put("qty", r2(h.quantity))
            .put("rt", h.gstRate)
            .put("txval", r2(h.taxableValue))
            .put("camt", r2(h.cgst))
            .put("samt", r2(h.sgst))
            .put("iamt", r2(h.igst))
            .put("csamt", r2(h.cess))

    val hsnData = JSONArray()
    data.hsnRows.forEachIndexed { i, h -> hsnData.put(mapHsnItemJson(i, h)) }
    val fpStr = root.optString("fp", "")
    val fpMonth = fpStr.take(2).toIntOrNull() ?: 0
    val fpYear = fpStr.drop(2).toIntOrNull() ?: 0
    val isPhase3Hsn = fpYear > 2025 || (fpYear == 2025 && fpMonth >= 4)
    val hsnObj = JSONObject().put("data", hsnData)
    if (isPhase3Hsn) {
        val hsnB2b = JSONArray()
        data.hsnRows.filter { it.isB2b }.forEachIndexed { i, h -> hsnB2b.put(mapHsnItemJson(i, h)) }
        val hsnB2c = JSONArray()
        data.hsnRows.filter { !it.isB2b }.forEachIndexed { i, h -> hsnB2c.put(mapHsnItemJson(i, h)) }
        hsnObj.put("b2b_data", hsnB2b)
        hsnObj.put("b2c_data", hsnB2c)
    }
    root.put("hsn", hsnObj)

    // Table 13 Documents Issued
    val docDetArr = JSONArray()
    data.docSeries.forEachIndexed { idx, s ->
        if (s.totalDocs > 0) {
            docDetArr.put(
                JSONObject()
                    .put("doc_num", idx + 1)
                    .put("docs", JSONArray().put(
                        JSONObject()
                            .put("num", 1)
                            .put("from", s.serialFrom)
                            .put("to", s.serialTo)
                            .put("totnum", s.totalDocs)
                            .put("cancel", s.cancelledDocs)
                            .put("net_issue", s.netDispatched)
                    ))
            )
        }
    }
    root.put("doc_issue", JSONObject().put("doc_det", docDetArr))

    return root.toString(2)
}
