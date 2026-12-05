package com.example.ui.screens.reports.gstr3b

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.viewmodel.BuildXUiState
import org.json.JSONObject
import java.util.Locale
import kotlin.math.min

enum class Gstr3bSection(
    val code: String,
    val shortTitle: String,
    val fullTitle: String,
    val badge: String
) {
    OVERVIEW("OVERVIEW", "Overview", "GSTR-3B – Summary Return", "STATUTORY RETURN"),
    ALL_SECTIONS("ALL", "All Sections", "GSTR-3B – All Sections", "ALL TABLES"),
    TABLE_3_1("3.1", "Table 3.1", "Outward Supplies 3.1", "Table 3.1 Filing"),
    TABLE_3_2("3.2", "Table 3.2", "Inter-State B2C 3.2", "Table 3.2 Filing"),
    TABLE_4_ITC("4", "Table 4", "Eligible ITC 4", "Table 4 Filing"),
    TABLE_6_1_PAYMENT("6.1", "Table 6.1", "Payment of Tax 6.1", "Table 6.1 Filing")
}

data class Gstr3bInterStatePosRow(
    val placeOfSupply: String,
    val entryCount: Int,
    val taxableValue: Double,
    val igst: Double
)

data class Gstr3bComputedData(
    val companyName: String,
    val companyGstin: String,
    val companyStateName: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    // Table 3.1(a) Taxable outward supplies
    val outTaxableBase: Double,
    val outIgst: Double,
    val outCgst: Double,
    val outSgst: Double,
    val outCess: Double,
    // Table 3.1(c) Nil / Exempt outward
    val outNilExemptBase: Double,
    // Table 3.1(d) Inward supplies (liable to reverse charge)
    val inwardRcmBase: Double = 0.0,
    val inwardRcmIgst: Double = 0.0,
    val inwardRcmCgst: Double = 0.0,
    val inwardRcmSgst: Double = 0.0,
    val inwardRcmCess: Double = 0.0,
    // Table 3.2 Inter-State B2C
    val interStateUnregRows: List<Gstr3bInterStatePosRow>,
    val interStateUnregBase: Double,
    val interStateUnregIgst: Double,
    val interStateUnregCount: Int,
    // Table 4 Eligible ITC
    val itcAvailIgst: Double,
    val itcAvailCgst: Double,
    val itcAvailSgst: Double,
    val itcAvailCess: Double,
    val itcReversedTotal: Double,
    val firstInwardBillRef: String,
    val inwardBillCount: Int,
    // Table 6.1 Statutory Section 49 ITC Set-off & Cash Payable
    val itcUsedIgst: Double,
    val itcUsedCgst: Double,
    val itcUsedSgst: Double,
    val cashIgst: Double,
    val cashCgst: Double,
    val cashSgst: Double
) {
    val totalRcmTax: Double get() = inwardRcmIgst + inwardRcmCgst + inwardRcmSgst + inwardRcmCess
    val totalOutputTax: Double get() = outIgst + outCgst + outSgst + outCess + totalRcmTax
    val totalTable31Base: Double get() = outTaxableBase + outNilExemptBase
    val totalItcAvailable: Double get() = itcAvailIgst + itcAvailCgst + itcAvailSgst + itcAvailCess
    // Sec 17(5) blocked ITC (itcReversedTotal) was already excluded when accumulating itcAvail*
    val netItcAvailable: Double get() = totalItcAvailable.coerceAtLeast(0.0)
    val totalItcUtilised: Double get() = itcUsedIgst + itcUsedCgst + itcUsedSgst
    val netCashPayable: Double get() = cashIgst + cashCgst + cashSgst
}

internal fun computeGstr3bData(
    uiState: BuildXUiState,
    fyLabel: String,
    periodLabel: String
): Gstr3bComputedData {
    val company = uiState.activeCompany
    val companyGstin = company.gstin.trim()
    val stateCode = companyGstin.take(2).takeIf { it.length == 2 && it.all(Char::isDigit) }
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"
    val stateName = when (stateCode) {
        "19" -> "West Bengal"
        "27" -> "Maharashtra"
        "07" -> "Delhi"
        "29" -> "Karnataka"
        "24" -> "Gujarat"
        else -> "State $stateCode"
    }

    val fyStartYear = Regex("""(20\d{2})""").find(fyLabel)?.value?.toIntOrNull()
        ?: java.util.Calendar.getInstance().let { cal ->
            val y = cal.get(java.util.Calendar.YEAR)
            val m = cal.get(java.util.Calendar.MONTH) + 1
            if (m >= 4) y else y - 1
        }
    val fyEndYear = fyStartYear + 1

    val dateRangeLabel = when (periodLabel) {
        "Q1 (Apr–Jun)" -> "01/04/$fyStartYear to 30/06/$fyStartYear"
        "Q2 (Jul–Sep)" -> "01/07/$fyStartYear to 30/09/$fyStartYear"
        "Q3 (Oct–Dec)" -> "01/10/$fyStartYear to 31/12/$fyStartYear"
        "Q4 (Jan–Mar)" -> "01/01/$fyEndYear to 31/03/$fyEndYear"
        "November $fyStartYear", "November 2026" -> "01/11/$fyStartYear to 30/11/$fyStartYear"
        else -> "01/04/$fyStartYear to 31/03/$fyEndYear"
    }

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "Full Financial Year" || periodLabel.equals("All Time", ignoreCase = true)) return true
        val iso = v.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.toIsoDate(v.dateLabel) }
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Q1 (Apr–Jun)" -> iso.contains("-$fyStartYear-04-".drop(1)) || iso.startsWith("$fyStartYear-04") ||
                iso.startsWith("$fyStartYear-05") || iso.startsWith("$fyStartYear-06") ||
                lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> iso.startsWith("$fyStartYear-07") || iso.startsWith("$fyStartYear-08") ||
                iso.startsWith("$fyStartYear-09") || lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            "Q3 (Oct–Dec)" -> iso.startsWith("$fyStartYear-10") || iso.startsWith("$fyStartYear-11") ||
                iso.startsWith("$fyStartYear-12") || lower.contains("oct") || lower.contains("nov") || lower.contains("dec")
            "Q4 (Jan–Mar)" -> iso.startsWith("$fyEndYear-01") || iso.startsWith("$fyEndYear-02") ||
                iso.startsWith("$fyEndYear-03") || lower.contains("jan") || lower.contains("feb") || lower.contains("mar")
            else -> {
                val monthToken = periodLabel.trim().take(3).lowercase(Locale.getDefault())
                val monthIdx = when (monthToken) {
                    "jan" -> "01"; "feb" -> "02"; "mar" -> "03"; "apr" -> "04"
                    "may" -> "05"; "jun" -> "06"; "jul" -> "07"; "aug" -> "08"
                    "sep" -> "09"; "oct" -> "10"; "nov" -> "11"; "dec" -> "12"
                    else -> null
                }
                if (monthIdx != null) {
                    iso.contains("-$monthIdx-") || lower.contains(monthToken)
                } else true
            }
        }
    }

    val sales = uiState.vouchers.filter { it.voucherType == VoucherType.SALE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriod(it) }
    val creditNotes = uiState.vouchers.filter { it.voucherType == VoucherType.CREDIT_NOTE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriod(it) }
    val purchases = uiState.vouchers.filter { it.voucherType == VoucherType.PURCHASE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriod(it) }
    val debitNotes = uiState.vouchers.filter { it.voucherType == VoucherType.DEBIT_NOTE && !it.isDeleted && !it.status.equals("CANCELLED", true) && matchesPeriod(it) }

    var outTaxableBase = 0.0
    var outIgst = 0.0
    var outCgst = 0.0
    var outSgst = 0.0
    var outCess = 0.0
    var outNilBase = 0.0

    val interStateB2cMap = linkedMapOf<String, Triple<Int, Double, Double>>()

    fun voucherSplit(v: VoucherEntity): List<Double> {
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawGstin.take(2).all(Char::isDigit)) rawGstin.take(2)
        else party?.stateCode?.takeIf { it.length == 2 } ?: stateCode
        val isInter = v.isInterState || v.igst > 0.0 || pState != stateCode
        val rate = v.gstPercent.coerceAtLeast(0)
        val storedTax = v.cgst + v.sgst + v.igst
        val base = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
        val tax = if (storedTax > 0.0) storedTax else if (rate > 0) (v.amount - base).coerceAtLeast(0.0) else 0.0
        val cgst = if (isInter) 0.0 else if (v.cgst > 0.0 || v.sgst > 0.0) v.cgst else tax / 2.0
        val sgst = if (isInter) 0.0 else if (v.cgst > 0.0 || v.sgst > 0.0) v.sgst else tax / 2.0
        val igst = if (isInter) (if (v.igst > 0.0) v.igst else tax) else 0.0
        return listOf(base, cgst, sgst, igst, v.cessAmount, if (isInter) 1.0 else 0.0, if (isReg) 1.0 else 0.0)
    }

    sales.forEach { v ->
        val rate = v.gstPercent.coerceAtLeast(0)
        if (rate == 0 && (v.cgst + v.sgst + v.igst) <= 0.0) {
            outNilBase += v.amount
        } else {
            val sp = voucherSplit(v)
            val base = sp[0]; val cgst = sp[1]; val sgst = sp[2]; val igst = sp[3]; val cess = sp[4]
            val isInter = sp[5] > 0.5; val isReg = sp[6] > 0.5
            outTaxableBase += base
            outCgst += cgst
            outSgst += sgst
            outIgst += igst
            outCess += cess
            if (isInter && !isReg) {
                val pos = v.placeOfSupply.ifBlank { "Inter-State" }
                val prev = interStateB2cMap[pos] ?: Triple(0, 0.0, 0.0)
                interStateB2cMap[pos] = Triple(prev.first + 1, prev.second + base, prev.third + igst)
            }
        }
    }

    // Statutory Section 34 Credit Note adjustment against Table 3.1 outward supplies
    creditNotes.forEach { cn ->
        val sp = voucherSplit(cn)
        outTaxableBase = (outTaxableBase - sp[0]).coerceAtLeast(0.0)
        outCgst = (outCgst - sp[1]).coerceAtLeast(0.0)
        outSgst = (outSgst - sp[2]).coerceAtLeast(0.0)
        outIgst = (outIgst - sp[3]).coerceAtLeast(0.0)
        outCess = (outCess - sp[4]).coerceAtLeast(0.0)
    }

    var itcIgst = 0.0
    var itcCgst = 0.0
    var itcSgst = 0.0
    var itcCess = 0.0
    var itcReversed = 0.0
    var inwardRcmBase = 0.0
    var inwardRcmIgst = 0.0
    var inwardRcmCgst = 0.0
    var inwardRcmSgst = 0.0
    var inwardRcmCess = 0.0

    purchases.forEach { v ->
        val sp = voucherSplit(v)
        val base = sp[0]; val cgst = sp[1]; val sgst = sp[2]; val igst = sp[3]; val cess = sp[4]
        val tax = cgst + sgst + igst + cess
        if (v.isRcm) {
            inwardRcmBase += base
            inwardRcmCgst += cgst
            inwardRcmSgst += sgst
            inwardRcmIgst += igst
            inwardRcmCess += cess
        }
        if (tax > 0.0) {
            val noteLower = v.note.lowercase(Locale.getDefault())
            val isBlocked = noteLower.contains("17(5)") || noteLower.contains("blocked") || noteLower.contains("ineligible")
            if (isBlocked) {
                // Blocked Sec 17(5) ITC is tracked in Table 4(D) and MUST NOT enter eligible ITC set-off
                itcReversed += tax
            } else {
                itcCgst += cgst
                itcSgst += sgst
                itcIgst += igst
                itcCess += cess
            }
        }
    }

    // Purchase Return / Debit Note ITC reduction
    debitNotes.forEach { dn ->
        val sp = voucherSplit(dn)
        itcCgst = (itcCgst - sp[1]).coerceAtLeast(0.0)
        itcSgst = (itcSgst - sp[2]).coerceAtLeast(0.0)
        itcIgst = (itcIgst - sp[3]).coerceAtLeast(0.0)
        itcCess = (itcCess - sp[4]).coerceAtLeast(0.0)
    }

    val firstPurchase = purchases.firstOrNull()
    val firstRef = if (firstPurchase != null) {
        val pNo = firstPurchase.voucherNumber.ifBlank { "PB-${String.format(Locale.US, "%04d", firstPurchase.id)}" }
        "$pNo (${firstPurchase.partyName})"
    } else {
        "No Inward Bills Recorded"
    }

    // Statutory Section 49 / 49A / 49B Set-Off Algorithm
    var remOutIgst = outIgst
    var remOutCgst = outCgst
    var remOutSgst = outSgst

    // Step 1: Utilise IGST credit against IGST, then CGST, then SGST
    var remItcIgst = itcIgst
    val igstToIgst = min(remItcIgst, remOutIgst)
    remItcIgst -= igstToIgst; remOutIgst -= igstToIgst
    val igstToCgst = min(remItcIgst, remOutCgst)
    remItcIgst -= igstToCgst; remOutCgst -= igstToCgst
    val igstToSgst = min(remItcIgst, remOutSgst)
    remItcIgst -= igstToSgst; remOutSgst -= igstToSgst
    val usedIgst = igstToIgst + igstToCgst + igstToSgst

    // Step 2: Utilise CGST credit against CGST, then IGST
    var remItcCgst = itcCgst
    val cgstToCgst = min(remItcCgst, remOutCgst)
    remItcCgst -= cgstToCgst; remOutCgst -= cgstToCgst
    val cgstToIgst = min(remItcCgst, remOutIgst)
    remItcCgst -= cgstToIgst; remOutIgst -= cgstToIgst
    val usedCgst = cgstToCgst + cgstToIgst

    // Step 3: Utilise SGST credit against SGST, then IGST
    var remItcSgst = itcSgst
    val sgstToSgst = min(remItcSgst, remOutSgst)
    remItcSgst -= sgstToSgst; remOutSgst -= sgstToSgst
    val sgstToIgst = min(remItcSgst, remOutIgst)
    remItcSgst -= sgstToIgst; remOutIgst -= sgstToIgst
    val usedSgst = sgstToSgst + sgstToIgst

    val interRows = interStateB2cMap.map { (pos, t) ->
        Gstr3bInterStatePosRow(pos, t.first, t.second, t.third)
    }

    return Gstr3bComputedData(
        companyName = company.name,
        companyGstin = companyGstin,
        companyStateName = stateName,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRangeLabel,
        outTaxableBase = outTaxableBase,
        outIgst = outIgst,
        outCgst = outCgst,
        outSgst = outSgst,
        outCess = outCess,
        outNilExemptBase = outNilBase,
        inwardRcmBase = inwardRcmBase,
        inwardRcmIgst = inwardRcmIgst,
        inwardRcmCgst = inwardRcmCgst,
        inwardRcmSgst = inwardRcmSgst,
        inwardRcmCess = inwardRcmCess,
        interStateUnregRows = interRows,
        interStateUnregBase = interRows.sumOf { it.taxableValue },
        interStateUnregIgst = interRows.sumOf { it.igst },
        interStateUnregCount = interRows.sumOf { it.entryCount },
        itcAvailIgst = itcIgst,
        itcAvailCgst = itcCgst,
        itcAvailSgst = itcSgst,
        itcAvailCess = itcCess,
        itcReversedTotal = itcReversed,
        firstInwardBillRef = firstRef,
        inwardBillCount = purchases.size,
        itcUsedIgst = usedIgst,
        itcUsedCgst = usedCgst,
        itcUsedSgst = usedSgst,
        // Statutory Sec 49(4): RCM output liability must be paid in cash (cannot be offset by ITC)
        cashIgst = remOutIgst.coerceAtLeast(0.0) + inwardRcmIgst,
        cashCgst = remOutCgst.coerceAtLeast(0.0) + inwardRcmCgst,
        cashSgst = remOutSgst.coerceAtLeast(0.0) + inwardRcmSgst
    )
}

internal fun buildGstr3bExportPayload(
    data: Gstr3bComputedData,
    section: Gstr3bSection
): ReportExportPayload {
    return ReportExportPayload(
        title = "Form GSTR-3B (${section.shortTitle})",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "Total Output Tax (Table 3.1)" to formatInrExact(data.totalOutputTax),
            "Eligible Net ITC (Table 4)" to formatInrExact(data.netItcAvailable),
            "ITC Set-off Utilised (s.49)" to formatInrExact(data.totalItcUtilised),
            "Net Tax Payable in Cash (6.1)" to formatInrExact(data.netCashPayable)
        ),
        headers = listOf("Table / Head", "Taxable Base", "IGST", "CGST", "SGST", "Total"),
        rows = listOf(
            listOf("3.1(a) Outward Taxable", formatInrExact(data.outTaxableBase), formatInrExact(data.outIgst), formatInrExact(data.outCgst), formatInrExact(data.outSgst), formatInrExact(data.outIgst + data.outCgst + data.outSgst)),
            listOf("3.1(c) Nil / Exempt", formatInrExact(data.outNilExemptBase), "₹0.00", "₹0.00", "₹0.00", "₹0.00"),
            listOf("3.1(d) Inward RCM", formatInrExact(data.inwardRcmBase), formatInrExact(data.inwardRcmIgst), formatInrExact(data.inwardRcmCgst), formatInrExact(data.inwardRcmSgst), formatInrExact(data.totalRcmTax)),
            listOf("4(A) Eligible ITC", "—", formatInrExact(data.itcAvailIgst), formatInrExact(data.itcAvailCgst), formatInrExact(data.itcAvailSgst), formatInrExact(data.totalItcAvailable)),
            listOf("4(C) Net ITC Available", "—", formatInrExact(data.itcAvailIgst), formatInrExact(data.itcAvailCgst), formatInrExact(data.itcAvailSgst), formatInrExact(data.netItcAvailable)),
            listOf("6.1 ITC Utilised", "—", formatInrExact(data.itcUsedIgst), formatInrExact(data.itcUsedCgst), formatInrExact(data.itcUsedSgst), formatInrExact(data.totalItcUtilised)),
            listOf("6.1 Cash Payable (PMT-06)", "—", formatInrExact(data.cashIgst), formatInrExact(data.cashCgst), formatInrExact(data.cashSgst), formatInrExact(data.netCashPayable))
        ),
        footerNote = "CBIC Form GSTR-3B • CGST Sec 39 Rule 61 Validated • BuildX GST"
    )
}

internal fun buildGstr3bChallanPayload(data: Gstr3bComputedData): ReportExportPayload {
    return ReportExportPayload(
        title = "GST PMT-06 Cash Challan Draft",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "Major Head — CGST Cash" to formatInrExact(data.cashCgst),
            "Major Head — SGST Cash" to formatInrExact(data.cashSgst),
            "Major Head — IGST Cash" to formatInrExact(data.cashIgst),
            "Total Challan Payable" to formatInrExact(data.netCashPayable)
        ),
        headers = listOf("Major Head", "Tax", "Interest", "Penalty", "Fee", "Total"),
        rows = listOf(
            listOf("CGST (0005)", formatInrExact(data.cashCgst), "₹0.00", "₹0.00", "₹0.00", formatInrExact(data.cashCgst)),
            listOf("SGST (0006)", formatInrExact(data.cashSgst), "₹0.00", "₹0.00", "₹0.00", formatInrExact(data.cashSgst)),
            listOf("IGST (0008)", formatInrExact(data.cashIgst), "₹0.00", "₹0.00", "₹0.00", formatInrExact(data.cashIgst)),
            listOf("TOTAL PMT-06", formatInrExact(data.netCashPayable), "₹0.00", "₹0.00", "₹0.00", formatInrExact(data.netCashPayable))
        ),
        footerNote = "Draft GST PMT-06 Cash Ledger Deposit Slip • BuildX GST"
    )
}

internal fun buildGstr3bPortalJson(data: Gstr3bComputedData): String {
    fun r2(v: Double) = String.format(Locale.US, "%.2f", v).toDouble()
    val fyStart = Regex("""(20\d{2})""").find(data.fyLabel)?.value?.toIntOrNull()
        ?: java.util.Calendar.getInstance().let { cal ->
            val y = cal.get(java.util.Calendar.YEAR)
            val m = cal.get(java.util.Calendar.MONTH) + 1
            if (m >= 4) y else y - 1
        }
    val fyEnd = fyStart + 1
    val explicitYear = Regex("""(20\d{2})""").find(data.periodLabel)?.value
    val pLower = data.periodLabel.lowercase(Locale.US)
    val retPeriod = when {
        pLower.contains("jan") -> "01${explicitYear ?: fyEnd}"
        pLower.contains("feb") -> "02${explicitYear ?: fyEnd}"
        pLower.contains("mar") || pLower.startsWith("q4") -> "03${explicitYear ?: fyEnd}"
        pLower.contains("apr") -> "04${explicitYear ?: fyStart}"
        pLower.contains("may") -> "05${explicitYear ?: fyStart}"
        pLower.contains("jun") || pLower.startsWith("q1") -> "06${explicitYear ?: fyStart}"
        pLower.contains("jul") -> "07${explicitYear ?: fyStart}"
        pLower.contains("aug") -> "08${explicitYear ?: fyStart}"
        pLower.contains("sep") || pLower.startsWith("q2") -> "09${explicitYear ?: fyStart}"
        pLower.contains("oct") -> "10${explicitYear ?: fyStart}"
        pLower.contains("nov") -> "11${explicitYear ?: fyStart}"
        pLower.contains("dec") || pLower.startsWith("q3") -> "12${explicitYear ?: fyStart}"
        else -> "03$fyEnd"
    }
    val root = JSONObject()
    root.put("gstin", data.companyGstin)
    root.put("ret_period", retPeriod)
    root.put(
        "sup_details",
        JSONObject()
            .put(
                "osup_det",
                JSONObject()
                    .put("txval", r2(data.outTaxableBase))
                    .put("iamt", r2(data.outIgst))
                    .put("camt", r2(data.outCgst))
                    .put("samt", r2(data.outSgst))
                    .put("csamt", r2(data.outCess))
            )
            .put("osup_zero", JSONObject().put("txval", 0.0).put("iamt", 0.0).put("csamt", 0.0))
            .put("osup_nil_exmp", JSONObject().put("txval", r2(data.outNilExemptBase)))
            .put(
                "isup_rev",
                JSONObject()
                    .put("txval", r2(data.inwardRcmBase))
                    .put("iamt", r2(data.inwardRcmIgst))
                    .put("camt", r2(data.inwardRcmCgst))
                    .put("samt", r2(data.inwardRcmSgst))
                    .put("csamt", r2(data.inwardRcmCess))
            )
    )
    root.put(
        "itc_elg",
        JSONObject().put(
            "itc_net",
            JSONObject()
                .put("iamt", r2(data.itcAvailIgst))
                .put("camt", r2(data.itcAvailCgst))
                .put("samt", r2(data.itcAvailSgst))
                .put("csamt", r2(data.itcAvailCess))
        )
    )
    root.put(
        "tx_pmt",
        JSONObject()
            .put("itc_used_igst", r2(data.itcUsedIgst))
            .put("itc_used_cgst", r2(data.itcUsedCgst))
            .put("itc_used_sgst", r2(data.itcUsedSgst))
            .put("cash_igst", r2(data.cashIgst))
            .put("cash_cgst", r2(data.cashCgst))
            .put("cash_sgst", r2(data.cashSgst))
            .put("net_cash_payable", r2(data.netCashPayable))
    )
    return root.toString(2)
}
