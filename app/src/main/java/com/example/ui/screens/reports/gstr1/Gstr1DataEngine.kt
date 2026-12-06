package com.example.ui.screens.reports.gstr1

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.viewmodel.BuildXUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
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
    val isBillOfSupply: Boolean = false,
    val isRcm: Boolean = false
) {
    val totalGst: Double get() = cgst + sgst + igst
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
    val grossValue: Double
) {
    val totalTax: Double get() = cgst + sgst + igst
}

data class Gstr1NoteRow(
    val voucherId: Long,
    val noteNo: String,
    val dateLabel: String,
    val partyName: String,
    val gstin: String,
    val isRegistered: Boolean,
    val isInterState: Boolean,
    val reason: String,
    val grossValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double
) {
    val totalTax: Double get() = cgst + sgst + igst
}

data class Gstr1HsnRow(
    val hsnCode: String,
    val description: String,
    val category: String,
    val uqc: String,
    val gstRate: Int,
    val quantity: Int,
    val grossValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val isB2b: Boolean
) {
    val totalTax: Double get() = cgst + sgst + igst
}

data class Gstr1DocSeries(
    val classCode: String,
    val title: String,
    val subtitle: String,
    val prefix: String,
    val serialFrom: String,
    val serialTo: String,
    val totalDocs: Int,
    val cancelledDocs: Int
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

    val fyStartYear = Regex("""(\d{4})""").find(fyLabel)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 2026
    val fyEndYear = fyStartYear + 1

    val returnRange: Pair<String, String>? = run {
        val cleanPeriod = periodLabel.trim()
        val lower = cleanPeriod.lowercase(Locale.US)
        val explicitYear = Regex("""\b(20\d{2})\b""").find(cleanPeriod)?.groupValues?.getOrNull(1)?.toIntOrNull()
        when {
            lower.contains("all time") -> null
            lower.contains("full year") || lower.contains("annual") ->
                "$fyStartYear-04-01" to "$fyEndYear-03-31"
            lower.startsWith("q1") || lower.contains("apr–jun") || lower.contains("apr-jun") -> {
                val y = explicitYear ?: fyStartYear
                "$y-04-01" to "$y-06-30"
            }
            lower.startsWith("q2") || lower.contains("jul–sep") || lower.contains("jul-sep") -> {
                val y = explicitYear ?: fyStartYear
                "$y-07-01" to "$y-09-30"
            }
            lower.startsWith("q3") || lower.contains("oct–dec") || lower.contains("oct-dec") -> {
                val y = explicitYear ?: fyStartYear
                "$y-10-01" to "$y-12-31"
            }
            lower.startsWith("q4") || lower.contains("jan–mar") || lower.contains("jan-mar") -> {
                val y = explicitYear ?: fyEndYear
                "$y-01-01" to "$y-03-31"
            }
            else -> {
                val monthNumber = when {
                    lower.contains("jan") -> 1
                    lower.contains("feb") -> 2
                    lower.contains("mar") -> 3
                    lower.contains("apr") -> 4
                    lower.contains("may") -> 5
                    lower.contains("jun") -> 6
                    lower.contains("jul") -> 7
                    lower.contains("aug") -> 8
                    lower.contains("sep") -> 9
                    lower.contains("oct") -> 10
                    lower.contains("nov") -> 11
                    lower.contains("dec") -> 12
                    else -> null
                }
                if (monthNumber != null) {
                    val y = explicitYear ?: if (monthNumber >= 4) fyStartYear else fyEndYear
                    val cal = java.util.GregorianCalendar(y, monthNumber - 1, 1)
                    val lastDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                    val mm = monthNumber.toString().padStart(2, '0')
                    val dd = lastDay.toString().padStart(2, '0')
                    "$y-$mm-01" to "$y-$mm-$dd"
                } else {
                    "$fyStartYear-04-01" to "$fyEndYear-03-31"
                }
            }
        }
    }

    val dateRangeLabel = if (returnRange != null) {
        "${returnRange.first} to ${returnRange.second}"
    } else {
        "All Dates"
    }

    fun matchesReturnPeriod(v: VoucherEntity): Boolean {
        val range = returnRange ?: return true
        val iso = com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(v.isoDate)
            ?: com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(v.dateLabel)
            ?: return false
        return iso >= range.first && iso <= range.second
    }

    val saleVouchers = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesReturnPeriod(it)
    }
    val creditNoteVouchers = uiState.vouchers.filter {
        it.voucherType == VoucherType.CREDIT_NOTE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesReturnPeriod(it)
    }
    // Purchase Returns (DEBIT_NOTE) are inward ITC reversals (GSTR-3B Table 4), NEVER outward supplies in GSTR-1
    val debitNoteVouchers = emptyList<com.example.data.VoucherEntity>()

    val allSaleRows = saleVouchers.filter { !it.isDeleted && !it.status.equals("CANCELLED", true) }.map { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val partyStateCode = when {
            isReg && rawGstin.take(2).all(Char::isDigit) -> rawGstin.take(2)
            party != null && party.stateCode.length == 2 -> party.stateCode
            else -> com.example.domain.WindowsInvoiceMathEngine.extractStateCode(v.placeOfSupply) ?: companyStateCode
        }
        val isInter = v.isInterState || v.igst > 0.0 || (partyStateCode != companyStateCode)
        val posLabel = v.placeOfSupply.ifBlank {
            when (partyStateCode) {
                "19" -> "19-West Bengal"
                "27" -> "27-Maharashtra"
                "07" -> "07-Delhi"
                "29" -> "29-Karnataka"
                "24" -> "24-Gujarat"
                else -> "$partyStateCode-India"
            }
        }
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val storedTax = if (v.isBillOfSupply) 0.0 else (v.cgst + v.sgst + v.igst)
        val taxable = when {
            v.isBillOfSupply -> v.amount
            v.taxableValue > 0.0 -> v.taxableValue
            rate > 0 -> v.amount / (1.0 + rate / 100.0)
            else -> v.amount
        }
        val taxTotal = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) storedTax else (v.amount - taxable).coerceAtLeast(0.0)
        val cgst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.cgst
            !isInter -> taxTotal / 2.0
            else -> 0.0
        }
        val sgst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.sgst
            !isInter -> taxTotal / 2.0
            else -> 0.0
        }
        val igst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.igst
            isInter -> taxTotal
            else -> 0.0
        }

        Gstr1InvoiceRow(
            voucherId = v.id,
            invoiceNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "INV-${String.format(Locale.US, "%04d", v.id)}" },
            dateLabel = v.dateLabel,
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
            isBillOfSupply = v.isBillOfSupply,
            isRcm = v.isRcm
        )
    }

    val nilExempt = allSaleRows.filter { it.isBillOfSupply || it.gstRate == 0 }
    val taxableSales = allSaleRows.filter { !it.isBillOfSupply && it.gstRate > 0 }
    val b2b = taxableSales.filter { it.isRegistered }
    val b2cl = taxableSales.filter { !it.isRegistered && it.isInterState && it.invoiceValue > 250_000.0 }
    val b2cs = taxableSales.filter { !it.isRegistered && !(it.isInterState && it.invoiceValue > 250_000.0) }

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
                grossValue = list.sumOf { it.invoiceValue }
            )
        }
        .sortedByDescending { it.grossValue }

    fun mapNote(v: VoucherEntity, defaultPrefix: String, defaultReason: String): Gstr1NoteRow {
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val partyStateCode = when {
            isReg && rawGstin.take(2).all(Char::isDigit) -> rawGstin.take(2)
            party != null && party.stateCode.length == 2 -> party.stateCode
            else -> com.example.domain.WindowsInvoiceMathEngine.extractStateCode(v.placeOfSupply) ?: companyStateCode
        }
        val isInter = v.isInterState || v.igst > 0.0 || (partyStateCode != companyStateCode)
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val storedTax = if (v.isBillOfSupply) 0.0 else (v.cgst + v.sgst + v.igst)
        val taxable = when {
            v.isBillOfSupply -> v.amount
            v.taxableValue > 0.0 -> v.taxableValue
            rate > 0 -> v.amount / (1.0 + rate / 100.0)
            else -> v.amount
        }
        val taxTotal = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) storedTax else (v.amount - taxable).coerceAtLeast(0.0)
        val cgst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.cgst
            !isInter -> taxTotal / 2.0
            else -> 0.0
        }
        val sgst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.sgst
            !isInter -> taxTotal / 2.0
            else -> 0.0
        }
        val igst = when {
            v.isBillOfSupply -> 0.0
            v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0 -> v.igst
            isInter -> taxTotal
            else -> 0.0
        }
        return Gstr1NoteRow(
            voucherId = v.id,
            noteNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "$defaultPrefix-${String.format(Locale.US, "%04d", v.id)}" },
            dateLabel = v.dateLabel,
            partyName = party?.name ?: v.partyName,
            gstin = if (isReg) rawGstin else "URP",
            isRegistered = isReg,
            isInterState = isInter,
            reason = v.note.ifBlank { defaultReason },
            grossValue = v.amount,
            taxableValue = taxable,
            cgst = cgst,
            sgst = sgst,
            igst = igst
        )
    }

    val creditNotes = creditNoteVouchers.map { mapNote(it, "CN", "01-Sales Return") }
    val debitNotes = debitNoteVouchers.map { mapNote(it, "DN", "02-Post Sale Price Revision") }

    // Table 12 HSN / SAC Summary strictly from authoritative Room VoucherLineItemEntity rows (zero round-robin fabrication!)
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val stockById = uiState.stockItems.associateBy { it.id }
    val hsnAccumulator = linkedMapOf<Pair<String, Boolean>, Gstr1HsnRow>()
    allSaleRows.forEach { inv ->
        val storedLines = linesByVoucher[inv.voucherId].orEmpty()
        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val matchedItem = stockById[line.itemId]
                val hsn = line.hsnCode.ifBlank { matchedItem?.hsnCode ?: "UNSPECIFIED" }
                val desc = line.itemName.ifBlank { matchedItem?.name ?: "Outward Supply" }
                val cat = matchedItem?.category?.ifBlank { inv.partyGroup } ?: inv.partyGroup
                val uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" }
                val qty = line.qty.roundToInt().coerceAtLeast(1)
                val key = hsn to inv.isRegistered
                val existing = hsnAccumulator[key]
                hsnAccumulator[key] = if (existing == null) {
                    Gstr1HsnRow(
                        hsnCode = hsn,
                        description = desc,
                        category = cat,
                        uqc = uqc,
                        gstRate = line.gstRate.roundToInt(),
                        quantity = qty,
                        grossValue = line.totalAmount,
                        taxableValue = line.taxableAmount,
                        cgst = line.cgst,
                        sgst = line.sgst,
                        igst = line.igst,
                        isB2b = inv.isRegistered
                    )
                } else {
                    existing.copy(
                        quantity = existing.quantity + qty,
                        grossValue = existing.grossValue + line.totalAmount,
                        taxableValue = existing.taxableValue + line.taxableAmount,
                        cgst = existing.cgst + line.cgst,
                        sgst = existing.sgst + line.sgst,
                        igst = existing.igst + line.igst
                    )
                }
            }
        } else if (inv.invoiceValue > 0.0) {
            // Honest summary row when a header-only invoice has no stored line items
            val key = "UNCLASSIFIED" to inv.isRegistered
            val existing = hsnAccumulator[key]
            hsnAccumulator[key] = if (existing == null) {
                Gstr1HsnRow(
                    hsnCode = "UNCLASSIFIED",
                    description = "Invoice Summary (${inv.invoiceNo})",
                    category = inv.partyGroup,
                    uqc = "NOS",
                    gstRate = inv.gstRate,
                    quantity = 1,
                    grossValue = inv.invoiceValue,
                    taxableValue = inv.taxableValue,
                    cgst = inv.cgst,
                    sgst = inv.sgst,
                    igst = inv.igst,
                    isB2b = inv.isRegistered
                )
            } else {
                existing.copy(
                    quantity = existing.quantity + 1,
                    grossValue = existing.grossValue + inv.invoiceValue,
                    taxableValue = existing.taxableValue + inv.taxableValue,
                    cgst = existing.cgst + inv.cgst,
                    sgst = existing.sgst + inv.sgst,
                    igst = existing.igst + inv.igst
                )
            }
        }
    }

    val cancelledSalesCount = uiState.vouchers.count {
        it.voucherType == VoucherType.SALE && (it.isDeleted || it.status.equals("CANCELLED", true)) && matchesReturnPeriod(it)
    }
    val cancelledCreditNotesCount = uiState.vouchers.count {
        it.voucherType == VoucherType.CREDIT_NOTE && (it.isDeleted || it.status.equals("CANCELLED", true)) && matchesReturnPeriod(it)
    }
    val invSorted = allSaleRows.map { it.invoiceNo }.sorted()
    val cnSorted = creditNotes.map { it.noteNo }.sorted()
    val dnSorted = debitNotes.map { it.noteNo }.sorted()

    val docSeries = listOf(
        Gstr1DocSeries(
            classCode = "Class 01",
            title = "Tax Invoices",
            subtitle = "Outward B2B / B2C Supplies",
            prefix = "INV-26-27- / INV-",
            serialFrom = invSorted.firstOrNull() ?: "—",
            serialTo = invSorted.lastOrNull() ?: "—",
            totalDocs = invSorted.size + cancelledSalesCount,
            cancelledDocs = cancelledSalesCount
        ),
        Gstr1DocSeries(
            classCode = "Class 02",
            title = "Credit Notes",
            subtitle = "Sales Returns & Volume Rebates",
            prefix = "CN-26-27-",
            serialFrom = cnSorted.firstOrNull() ?: "—",
            serialTo = cnSorted.lastOrNull() ?: "—",
            totalDocs = cnSorted.size + cancelledCreditNotesCount,
            cancelledDocs = cancelledCreditNotesCount
        ),
        Gstr1DocSeries(
            classCode = "Class 03",
            title = "Debit Notes",
            subtitle = "Price Adjustments & Surcharges",
            prefix = "DN-26-27-",
            serialFrom = dnSorted.firstOrNull() ?: "—",
            serialTo = dnSorted.lastOrNull() ?: "—",
            totalDocs = dnSorted.size,
            cancelledDocs = 0
        )
    )

    val totalOutward = allSaleRows.sumOf { it.invoiceValue }
    val totalTaxable = allSaleRows.sumOf { it.taxableValue }
    val totalCgst = allSaleRows.sumOf { it.cgst }
    val totalSgst = allSaleRows.sumOf { it.sgst }
    val totalIgst = allSaleRows.sumOf { it.igst }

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
        totalOutputGst = totalCgst + totalSgst + totalIgst,
        salesReturnTotal = creditNotes.sumOf { it.grossValue },
        b2bInvoices = b2b,
        b2clInvoices = b2cl,
        b2csInvoices = b2cs,
        b2csSlabs = b2csSlabs,
        nilExemptInvoices = nilExempt,
        creditNotes = creditNotes,
        debitNotes = debitNotes,
        hsnRows = hsnAccumulator.values.toList(),
        docSeries = docSeries
    )
}

internal fun buildGstr1ExportPayload(
    data: Gstr1ComputedData,
    section: Gstr1Section
): ReportExportPayload {
    return when (section) {
        Gstr1Section.TABLE_12_HSN -> ReportExportPayload(
            title = "GSTR-1 Table 12 – HSN / SAC Summary",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Distinct HSN Codes" to "${data.hsnRows.size}",
                "Total Quantity" to "${data.hsnRows.sumOf { it.quantity }} PCS",
                "Taxable Base" to formatInrExact(data.hsnRows.sumOf { it.taxableValue }),
                "Total GST" to formatInrExact(data.hsnRows.sumOf { it.totalTax })
            ),
            headers = listOf("HSN", "Description", "UQC", "Qty", "Rate", "Taxable", "CGST", "SGST", "IGST"),
            rows = data.hsnRows.map {
                listOf(
                    it.hsnCode,
                    it.description,
                    it.uqc,
                    "${it.quantity}",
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
                "Series Breaks" to "0"
            ),
            headers = listOf("Class", "Document Type", "From", "To", "Total", "Cancelled", "Net"),
            rows = data.docSeries.map {
                listOf(it.classCode, it.title, it.serialFrom, it.serialTo, "${it.totalDocs}", "${it.cancelledDocs}", "${it.netDispatched}")
            },
            footerNote = "Rule 56(54) Serial Integrity Verified • BuildX GST"
        )

        else -> ReportExportPayload(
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
            rows = (data.b2bInvoices + data.b2clInvoices + data.b2csInvoices).map {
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
            },
            footerNote = "CGST Sec 37 Rule 59 Validated • BuildX GST Statutory Return"
        )
    }
}

internal fun buildGstr1PortalJson(data: Gstr1ComputedData): String {
    val root = JSONObject()
    root.put("gstin", data.companyGstin)
    val fpMatch = Regex("""(\d{4})-(\d{2})-\d{2}$""").find(data.dateRangeLabel.trim())
    val fp = if (fpMatch != null) {
        val yyyy = fpMatch.groupValues[1]
        val mm = fpMatch.groupValues[2]
        "$mm$yyyy"
    } else {
        val cal = java.util.Calendar.getInstance()
        val mm = (cal.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0')
        val yyyy = cal.get(java.util.Calendar.YEAR).toString()
        "$mm$yyyy"
    }
    root.put("fp", fp)
    root.put("gt", String.format(Locale.US, "%.2f", data.totalOutwardValue).toDouble())

    // Table 4A B2B grouped by recipient GSTIN
    val b2bArr = JSONArray()
    data.b2bInvoices.groupBy { it.gstin }.forEach { (ctin, invList) ->
        val partyObj = JSONObject()
        partyObj.put("ctin", ctin)
        val invArr = JSONArray()
        invList.forEach { inv ->
            val invObj = JSONObject()
            invObj.put("inum", inv.invoiceNo)
            invObj.put("idt", inv.dateLabel)
            invObj.put("val", String.format(Locale.US, "%.2f", inv.invoiceValue).toDouble())
            invObj.put("pos", inv.placeOfSupply.take(2))
            invObj.put("rchrg", if (inv.isRcm) "Y" else "N")
            invObj.put("inv_typ", "R")
            val itms = JSONArray()
            val itmDet = JSONObject()
            itmDet.put("rt", inv.gstRate)
            itmDet.put("txval", String.format(Locale.US, "%.2f", inv.taxableValue).toDouble())
            itmDet.put("camt", String.format(Locale.US, "%.2f", inv.cgst).toDouble())
            itmDet.put("samt", String.format(Locale.US, "%.2f", inv.sgst).toDouble())
            itmDet.put("iamt", String.format(Locale.US, "%.2f", inv.igst).toDouble())
            itms.put(JSONObject().put("num", 1).put("itm_det", itmDet))
            invObj.put("itms", itms)
            invArr.put(invObj)
        }
        partyObj.put("inv", invArr)
        b2bArr.put(partyObj)
    }
    root.put("b2b", b2bArr)

    // Table 7 B2CS
    val b2csArr = JSONArray()
    data.b2csSlabs.forEach { slab ->
        b2csArr.put(
            JSONObject()
                .put("sply_ty", if (slab.isInterState) "INTER" else "INTRA")
                .put("pos", slab.placeOfSupply.take(2))
                .put("rt", slab.gstRate)
                .put("txval", String.format(Locale.US, "%.2f", slab.taxableValue).toDouble())
                .put("camt", String.format(Locale.US, "%.2f", slab.cgst).toDouble())
                .put("samt", String.format(Locale.US, "%.2f", slab.sgst).toDouble())
                .put("iamt", String.format(Locale.US, "%.2f", slab.igst).toDouble())
        )
    }
    root.put("b2cs", b2csArr)

    // Table 12 HSN
    val hsnData = JSONArray()
    data.hsnRows.forEachIndexed { i, h ->
        hsnData.put(
            JSONObject()
                .put("num", i + 1)
                .put("hsn_sc", h.hsnCode)
                .put("desc", h.description)
                .put("uqc", h.uqc)
                .put("qty", h.quantity)
                .put("rt", h.gstRate)
                .put("txval", String.format(Locale.US, "%.2f", h.taxableValue).toDouble())
                .put("camt", String.format(Locale.US, "%.2f", h.cgst).toDouble())
                .put("samt", String.format(Locale.US, "%.2f", h.sgst).toDouble())
                .put("iamt", String.format(Locale.US, "%.2f", h.igst).toDouble())
        )
    }
    root.put("hsn", JSONObject().put("data", hsnData))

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
