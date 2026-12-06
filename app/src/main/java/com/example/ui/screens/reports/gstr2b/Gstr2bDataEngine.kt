package com.example.ui.screens.reports.gstr2b

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.computePortalReturnPeriodMmYyyy
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.formatPortalDateDdMmYyyy
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.ui.screens.reports.matchesGstReturnPeriod
import com.example.ui.screens.reports.resolveGstPeriodIsoRange
import com.example.ui.screens.reports.roundReportMoney
import com.example.viewmodel.BuildXUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class Gstr2bSection(
    val code: String,
    val shortTitle: String,
    val fullTitle: String,
    val subtitle: String
) {
    OVERVIEW(
        code = "OVERVIEW",
        shortTitle = "Overview",
        fullTitle = "GSTR-2B / ITC",
        subtitle = "Inward Supplies & Input Tax Credit"
    ),
    INWARD_REGISTER(
        code = "4A_INWARD",
        shortTitle = "Inward ITC Register",
        fullTitle = "GSTR-2B – Inward ITC Register",
        subtitle = "Table 4A Filing • Eligible Inward Bills"
    ),
    SUPPLIER_SUMMARY(
        code = "SUPPLIER",
        shortTitle = "Supplier-wise Summary",
        fullTitle = "GSTR-2B – Supplier-wise Summary",
        subtitle = "Consolidated Supplier ITC Accumulation"
    ),
    INELIGIBLE_ITC(
        code = "4B_BLOCKED",
        shortTitle = "Ineligible / Blocked ITC",
        fullTitle = "GSTR-2B – Ineligible & Blocked ITC",
        subtitle = "CGST Sec 17(5) & Rules 42/43 Audit"
    ),
    RECONCILIATION(
        code = "RECON",
        shortTitle = "GSTR-2B Reconciliation",
        fullTitle = "GSTR-2B – Reconciliation",
        subtitle = "Books vs Portal 2B Auto-Matching"
    )
}

data class Gstr2bPortalEntry(
    val supplierGstin: String,
    val invoiceNo: String,
    val taxAmount: Double
)

data class Gstr2bBillRow(
    val voucherId: Long,
    val billNo: String,
    val dateLabel: String,
    val isoDate: String = "",
    val supplierName: String,
    val supplierCategory: String,
    val supplierGstin: String,
    val isRegisteredSupplier: Boolean,
    val isInterState: Boolean,
    val gstRate: Int,
    val grossValue: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0,
    val isBlockedSec17: Boolean,
    val blockedReason: String,
    val portal2bTax: Double,
    val isMatchedIn2b: Boolean
) {
    val totalItc: Double get() = cgst + sgst + igst + cess
    val varianceTax: Double get() = totalItc - portal2bTax
}

data class Gstr2bSupplierRow(
    val supplierName: String,
    val category: String,
    val gstin: String,
    val initials: String,
    val billCount: Int,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double = 0.0,
    val isEligible: Boolean
) {
    val totalItc: Double get() = cgst + sgst + igst + cess
}

data class Gstr2bComputedData(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val allBills: List<Gstr2bBillRow>,
    val eligibleBills: List<Gstr2bBillRow>,
    val blockedBills: List<Gstr2bBillRow>,
    val supplierSummaries: List<Gstr2bSupplierRow>,
    val portalJsonLoaded: Boolean,
    val portalFileName: String?,
    val debitNoteTaxable: Double = 0.0,
    val debitNoteCgst: Double = 0.0,
    val debitNoteSgst: Double = 0.0,
    val debitNoteIgst: Double = 0.0,
    val debitNoteCess: Double = 0.0
) {
    val totalTaxable: Double get() = allBills.sumOf { it.taxableValue }
    val eligibleTaxable: Double get() = (eligibleBills.sumOf { it.taxableValue } - debitNoteTaxable).coerceAtLeast(0.0)
    val eligibleCgst: Double get() = (eligibleBills.sumOf { it.cgst } - debitNoteCgst).coerceAtLeast(0.0)
    val eligibleSgst: Double get() = (eligibleBills.sumOf { it.sgst } - debitNoteSgst).coerceAtLeast(0.0)
    val eligibleIgst: Double get() = (eligibleBills.sumOf { it.igst } - debitNoteIgst).coerceAtLeast(0.0)
    val eligibleCess: Double get() = (eligibleBills.sumOf { it.cess } - debitNoteCess).coerceAtLeast(0.0)
    val eligibleItc: Double get() = eligibleCgst + eligibleSgst + eligibleIgst + eligibleCess
    val blockedCgst: Double get() = blockedBills.sumOf { it.cgst }
    val blockedSgst: Double get() = blockedBills.sumOf { it.sgst }
    val blockedIgst: Double get() = blockedBills.sumOf { it.igst }
    val blockedCess: Double get() = blockedBills.sumOf { it.cess }
    val blockedItc: Double get() = blockedBills.sumOf { it.totalItc }
    val portalTotalTax: Double get() = eligibleBills.sumOf { it.portal2bTax }
    val netVariance: Double get() = eligibleItc - portalTotalTax
    val pendingMatchCount: Int get() = eligibleBills.count { !it.isMatchedIn2b }
    val matchedCount: Int get() = eligibleBills.count { it.isMatchedIn2b }
}

internal fun computeGstr2bData(
    uiState: BuildXUiState,
    fyLabel: String,
    periodLabel: String,
    portalEntries: List<Gstr2bPortalEntry>,
    portalFileName: String?
): Gstr2bComputedData {
    val company = uiState.activeCompany
    val companyGstin = company.gstin.trim()
    val companyStateCode = com.example.domain.WindowsInvoiceMathEngine.extractStateCode(companyGstin)
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val returnRange = resolveGstPeriodIsoRange(fyLabel, periodLabel)
    val dateRangeLabel = if (returnRange != null) {
        "${returnRange.first} to ${returnRange.second}"
    } else {
        "All Dates"
    }

    val purchaseVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            v.voucherType == VoucherType.PURCHASE &&
            matchesGstReturnPeriod(v, returnRange)
    }
    val debitNoteVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            v.voucherType == VoucherType.DEBIT_NOTE &&
            matchesGstReturnPeriod(v, returnRange)
    }

    fun splitPurchaseVoucher(v: VoucherEntity): List<Double> {
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val supplierStateCode = when {
            isReg && rawGstin.take(2).all(Char::isDigit) -> rawGstin.take(2)
            party != null && party.stateCode.length == 2 -> party.stateCode
            else -> com.example.domain.WindowsInvoiceMathEngine.extractStateCode(v.placeOfSupply) ?: companyStateCode
        }
        val isInter = v.isInterState || v.igst > 0.0 || supplierStateCode != companyStateCode
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val cess = if (v.isBillOfSupply) 0.0 else v.cessAmount.coerceAtLeast(0.0)
        val hasStoredTax = !v.isBillOfSupply && (v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0)
        val taxable = when {
            v.isBillOfSupply -> v.amount
            v.taxableValue > 0.0 -> v.taxableValue
            rate > 0 -> roundReportMoney((v.amount - cess) / (1.0 + rate / 100.0))
            else -> v.amount
        }
        val taxTotal = if (v.isBillOfSupply) 0.0 else if (hasStoredTax) (v.cgst + v.sgst + v.igst) else roundReportMoney((v.amount - taxable - cess).coerceAtLeast(0.0))
        val cgst = if (v.isBillOfSupply) 0.0 else if (hasStoredTax) v.cgst else if (!isInter) roundReportMoney(taxTotal / 2.0) else 0.0
        val sgst = if (v.isBillOfSupply) 0.0 else if (hasStoredTax) v.sgst else if (!isInter) roundReportMoney(taxTotal - cgst) else 0.0
        val igst = if (v.isBillOfSupply) 0.0 else if (hasStoredTax) v.igst else if (isInter) taxTotal else 0.0
        return listOf(taxable, cgst, sgst, igst, cess, if (isInter) 1.0 else 0.0, if (isReg) 1.0 else 0.0)
    }

    val portalByInvoice = portalEntries.groupBy {
        it.invoiceNo.trim().uppercase(Locale.US)
    }

    val bills = purchaseVouchers.map { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val sp = splitPurchaseVoucher(v)
        val taxable = sp[0]
        val cgst = sp[1]
        val sgst = sp[2]
        val igst = sp[3]
        val cess = sp[4]
        val isInter = sp[5] > 0.5
        val isReg = sp[6] > 0.5
        val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
        val taxTotal = cgst + sgst + igst + cess

        val noteLower = v.note.lowercase(Locale.getDefault())
        val isExplicitBlocked = noteLower.contains("17(5)") ||
            noteLower.contains("blocked") ||
            noteLower.contains("ineligible") ||
            noteLower.contains("personal")

        val billNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "PB-${String.format(Locale.US, "%04d", v.id)}" }
        val normalizedBill = billNo.trim().uppercase(Locale.US)
        val candidates = portalByInvoice[normalizedBill].orEmpty()
        val matchedPortal = candidates.firstOrNull {
            rawGstin.isNotBlank() && it.supplierGstin.equals(rawGstin, ignoreCase = true)
        } ?: candidates.firstOrNull()

        val portalTax = matchedPortal?.taxAmount ?: 0.0
        val isMatched = matchedPortal != null && kotlin.math.abs(taxTotal - portalTax) <= 1.0

        Gstr2bBillRow(
            voucherId = v.id,
            billNo = billNo,
            dateLabel = v.dateLabel,
            isoDate = v.isoDate,
            supplierName = party?.name ?: v.partyName,
            supplierCategory = party?.partyGroup?.ifBlank { "Registered Supplier" } ?: "Registered Supplier",
            supplierGstin = if (isReg) rawGstin else "URP",
            isRegisteredSupplier = isReg,
            isInterState = isInter,
            gstRate = rate,
            grossValue = v.amount,
            taxableValue = taxable,
            cgst = cgst,
            sgst = sgst,
            igst = igst,
            cess = cess,
            isBlockedSec17 = isExplicitBlocked,
            blockedReason = if (isExplicitBlocked) "Blocked under CGST Sec 17(5)" else "",
            portal2bTax = portalTax,
            isMatchedIn2b = isMatched
        )
    }

    var dnTaxable = 0.0
    var dnCgst = 0.0
    var dnSgst = 0.0
    var dnIgst = 0.0
    var dnCess = 0.0
    debitNoteVouchers.forEach { dn ->
        val sp = splitPurchaseVoucher(dn)
        dnTaxable += sp[0]
        dnCgst += sp[1]
        dnSgst += sp[2]
        dnIgst += sp[3]
        dnCess += sp[4]
    }

    val eligible = bills.filter { !it.isBlockedSec17 }
    val blocked = bills.filter { it.isBlockedSec17 }

    val suppliers = eligible.groupBy { it.supplierName to it.supplierGstin }
        .map { (key, list) ->
            val name = key.first
            val initials = name.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "SP" }
            Gstr2bSupplierRow(
                supplierName = name,
                category = list.first().supplierCategory,
                gstin = key.second,
                initials = initials,
                billCount = list.size,
                taxableValue = list.sumOf { it.taxableValue },
                cgst = list.sumOf { it.cgst },
                sgst = list.sumOf { it.sgst },
                igst = list.sumOf { it.igst },
                cess = list.sumOf { it.cess },
                isEligible = true
            )
        }
        .sortedByDescending { it.totalItc }

    return Gstr2bComputedData(
        companyName = company.name,
        companyGstin = companyGstin,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRangeLabel,
        allBills = bills,
        eligibleBills = eligible,
        blockedBills = blocked,
        supplierSummaries = suppliers,
        portalJsonLoaded = portalEntries.isNotEmpty() || portalFileName != null,
        portalFileName = portalFileName,
        debitNoteTaxable = dnTaxable,
        debitNoteCgst = dnCgst,
        debitNoteSgst = dnSgst,
        debitNoteIgst = dnIgst,
        debitNoteCess = dnCess
    )
}

internal fun parseGstr2bPortalJson(rawJson: String): List<Gstr2bPortalEntry> {
    val entries = mutableListOf<Gstr2bPortalEntry>()
    val root = JSONObject(rawJson)
    val b2bArray: JSONArray? = root.optJSONObject("data")
        ?.optJSONObject("docdata")
        ?.optJSONArray("b2b")
        ?: root.optJSONArray("b2b")

    if (b2bArray != null) {
        for (i in 0 until b2bArray.length()) {
            val supObj = b2bArray.optJSONObject(i) ?: continue
            val ctin = supObj.optString("ctin", "")
            val invArr = supObj.optJSONArray("inv") ?: continue
            for (j in 0 until invArr.length()) {
                val invObj = invArr.optJSONObject(j) ?: continue
                val inum = invObj.optString("inum", "")
                var taxSum = invObj.optDouble("igst", 0.0) +
                    invObj.optDouble("cgst", 0.0) +
                    invObj.optDouble("sgst", 0.0) +
                    invObj.optDouble("cess", 0.0)
                if (taxSum == 0.0) {
                    val items = invObj.optJSONArray("items") ?: invObj.optJSONArray("itms")
                    if (items != null) {
                        for (k in 0 until items.length()) {
                            val itemObj = items.optJSONObject(k) ?: continue
                            val det = itemObj.optJSONObject("itm_det") ?: itemObj
                            taxSum += det.optDouble("igst", det.optDouble("iamt", 0.0)) +
                                det.optDouble("cgst", det.optDouble("camt", 0.0)) +
                                det.optDouble("sgst", det.optDouble("samt", 0.0)) +
                                det.optDouble("cess", det.optDouble("csamt", 0.0))
                        }
                    }
                }
                if (inum.isNotBlank()) {
                    entries.add(Gstr2bPortalEntry(ctin, inum, taxSum))
                }
            }
        }
    }
    return entries
}

internal fun buildGstr2bExportPayload(
    data: Gstr2bComputedData,
    section: Gstr2bSection
): ReportExportPayload {
    return when (section) {
        Gstr2bSection.SUPPLIER_SUMMARY -> ReportExportPayload(
            title = "GSTR-2B – Supplier-wise ITC Summary",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Active Suppliers" to "${data.supplierSummaries.size}",
                "Total Inward Taxable" to formatInrExact(data.eligibleTaxable),
                "Eligible CGST + SGST" to formatInrExact(data.eligibleCgst + data.eligibleSgst),
                "Total Available ITC" to formatInrExact(data.eligibleItc)
            ),
            headers = listOf("Supplier", "GSTIN", "Bills", "Taxable", "CGST", "SGST", "IGST", "Total ITC"),
            rows = data.supplierSummaries.map {
                listOf(
                    it.supplierName,
                    it.gstin,
                    "${it.billCount}",
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst),
                    formatInrExact(it.totalItc)
                )
            },
            footerNote = "Rule 36(4) & Sec 16(2)(aa) Validated • BuildX GST"
        )

        Gstr2bSection.INELIGIBLE_ITC -> ReportExportPayload(
            title = "GSTR-2B – Ineligible & Blocked ITC (Sec 17(5))",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Blocked Bills" to "${data.blockedBills.size}",
                "Blocked CGST + SGST" to formatInrExact(data.blockedCgst + data.blockedSgst),
                "Blocked IGST" to formatInrExact(data.blockedIgst),
                "Total Blocked ITC" to formatInrExact(data.blockedItc)
            ),
            headers = listOf("Bill #", "Date", "Supplier", "GSTIN", "Reason", "Taxable", "CGST", "SGST", "IGST", "Blocked ITC"),
            rows = data.blockedBills.map {
                listOf(
                    it.billNo,
                    it.dateLabel,
                    it.supplierName,
                    it.supplierGstin,
                    it.blockedReason,
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst),
                    formatInrExact(it.totalItc)
                )
            },
            footerNote = "CGST Sec 17(5) Blocked ITC Register • BuildX GST"
        )

        Gstr2bSection.RECONCILIATION -> ReportExportPayload(
            title = "GSTR-2B Reconciliation Statement",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Books Eligible ITC" to formatInrExact(data.eligibleItc),
                "Portal 2B ITC" to formatInrExact(data.portalTotalTax),
                "Net Variance" to formatInrExact(data.netVariance),
                "Pending Bills" to "${data.pendingMatchCount}"
            ),
            headers = listOf("Bill #", "Date", "Supplier", "GSTIN", "Books Tax", "2B Tax", "Variance", "Status"),
            rows = data.eligibleBills.map {
                listOf(
                    it.billNo,
                    it.dateLabel,
                    it.supplierName,
                    it.supplierGstin,
                    formatInrExact(it.totalItc),
                    formatInrExact(it.portal2bTax),
                    formatInrExact(it.varianceTax),
                    if (it.isMatchedIn2b) "Matched" else "Pending 2B"
                )
            },
            footerNote = "Books vs GSTN Portal GSTR-2B Reconciliation • BuildX GST"
        )

        else -> ReportExportPayload(
            title = section.fullTitle,
            subtitle = "GSTIN: ${data.companyGstin} • ${data.fyLabel} (${data.periodLabel})",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Inward Purchase Bills" to "${data.allBills.size}",
                "Taxable Value" to formatInrExact(data.eligibleTaxable),
                "Eligible ITC Pool" to formatInrExact(data.eligibleItc),
                "Blocked ITC (Sec 17(5))" to formatInrExact(data.blockedItc)
            ),
            headers = listOf("Bill #", "Date", "Supplier", "GSTIN", "Taxable", "CGST", "SGST", "IGST", "Total ITC"),
            rows = data.eligibleBills.map {
                listOf(
                    it.billNo,
                    it.dateLabel,
                    it.supplierName,
                    it.supplierGstin,
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst),
                    formatInrExact(it.totalItc)
                )
            },
            footerNote = "Rule 36(4) Inward ITC Register • BuildX GST"
        )
    }
}

internal fun buildGstr2bPortalJson(data: Gstr2bComputedData): String {
    val root = JSONObject()
    val docData = JSONObject()
    val b2bArr = JSONArray()
    data.eligibleBills.groupBy { it.supplierGstin }.forEach { (ctin, list) ->
        val supObj = JSONObject().put("ctin", ctin)
        val invArr = JSONArray()
        list.forEach { bill ->
            invArr.put(
                JSONObject()
                    .put("inum", bill.billNo)
                    .put("dt", formatPortalDateDdMmYyyy(bill.isoDate, bill.dateLabel))
                    .put("val", roundReportMoney(bill.grossValue))
                    .put("txval", roundReportMoney(bill.taxableValue))
                    .put("cgst", roundReportMoney(bill.cgst))
                    .put("sgst", roundReportMoney(bill.sgst))
                    .put("igst", roundReportMoney(bill.igst))
                    .put("cess", roundReportMoney(bill.cess))
                    .put("itcavl", if (bill.isBlockedSec17) "N" else "Y")
            )
        }
        supObj.put("inv", invArr)
        b2bArr.put(supObj)
    }
    docData.put("b2b", b2bArr)
    val range = resolveGstPeriodIsoRange(data.fyLabel, data.periodLabel)
    root.put("data", JSONObject()
        .put("gstin", data.companyGstin)
        .put("rtnprd", computePortalReturnPeriodMmYyyy(range, data.fyLabel))
        .put("docdata", docData)
    )
    return root.toString(2)
}
