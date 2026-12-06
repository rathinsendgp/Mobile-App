package com.example.ui.screens.reports.gstr9

import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.formatDecimalQty
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.formatIsoRangeWithDays
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchPartyForVoucher
import com.example.ui.screens.reports.matchesGstReturnPeriod
import com.example.ui.screens.reports.resolveGstPeriodIsoRange
import com.example.viewmodel.BuildXUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

enum class Gstr9Section(
    val code: String,
    val shortTitle: String,
    val fullTitle: String,
    val badge: String
) {
    OVERVIEW("OVERVIEW", "Overview", "GSTR-9 Annual Return", "STATUTORY RETURN"),
    TABLE_4_OUTWARD("T4", "Table 4 – Outward", "Table 4 – Outward Supplies", "TABLE 4 FILING"),
    TABLE_6_ITC_AVAILED("T6", "Table 6 – ITC Availed", "Table 6 – ITC Availed", "TABLE 6 FILING"),
    TABLE_8_RECONCILIATION("T8", "Table 8 – 2B Match", "Table 8 – 2B Reconciliation", "TABLE 8 FILING"),
    TABLE_9_TAX_PAID("T9", "Table 9 – Tax Paid", "Table 9 – Tax Paid", "TABLE 9 FILING"),
    TABLE_17_HSN_OUTWARD("T17", "Table 17 – HSN Out", "Table 17 – HSN Outward", "TABLE 17"),
    TABLE_18_HSN_INWARD("T18", "Table 18 – HSN In", "Table 18 – HSN Inward", "TABLE 18")
}

data class Gstr9InvoiceLine(
    val voucherId: Long,
    val invoiceNo: String,
    val dateLabel: String,
    val partyName: String,
    val gstin: String,
    val isRegistered: Boolean,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grossTotal: Double
) {
    val totalTax: Double get() = cgst + sgst + igst
}

data class Gstr9HsnOutwardRow(
    val hsnCode: String,
    val formattedHsn: String,
    val description: String,
    val category: String,
    val uqc: String,
    val gstRate: Int,
    val quantity: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grossTotal: Double
) {
    val totalTax: Double get() = cgst + sgst + igst
}

data class Gstr9HsnInwardRow(
    val voucherId: Long,
    val billNo: String,
    val billDate: String,
    val supplierName: String,
    val tradeName: String,
    val gstin: String,
    val isRegistered: Boolean,
    val hsnCode: String,
    val formattedHsn: String,
    val description: String,
    val uqc: String,
    val quantity: Double,
    val gstRate: Int,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val isEligible: Boolean
) {
    val totalItc: Double get() = cgst + sgst + igst
}

data class Gstr9ComputedData(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val daysCountLabel: String,
    // Summary & Table 4 (Outward)
    val grossTurnover: Double,
    val exemptTurnover: Double,
    val b2cTaxable: Double,
    val b2cCgst: Double,
    val b2cSgst: Double,
    val b2cIgst: Double,
    val b2cCount: Int,
    val b2bTaxable: Double,
    val b2bCgst: Double,
    val b2bSgst: Double,
    val b2bIgst: Double,
    val b2bInvoices: List<Gstr9InvoiceLine>,
    val creditNotesTaxable: Double,
    val creditNotesCgst: Double,
    val creditNotesSgst: Double,
    val creditNotesIgst: Double,
    val debitNotesTaxable: Double,
    val debitNotesCgst: Double,
    val debitNotesSgst: Double,
    val debitNotesIgst: Double,
    // Table 6 (ITC Availed)
    val itcInputsTaxable: Double,
    val itcInputsCgst: Double,
    val itcInputsSgst: Double,
    val itcInputsIgst: Double,
    val itcCapitalTaxable: Double,
    val itcCapitalTax: Double,
    val itcServicesTaxable: Double,
    val itcServicesTax: Double,
    val itcServicesCgst: Double = 0.0,
    val itcServicesSgst: Double = 0.0,
    val itcServicesIgst: Double = 0.0,
    val itcBlockedIneligible: Double,
    // Table 9 (Tax Paid via Section 49/49A/49B)
    val cgstPaidItc: Double,
    val cgstPaidCash: Double,
    val sgstPaidItc: Double,
    val sgstPaidCash: Double,
    val igstPaidItc: Double,
    val igstPaidCash: Double,
    // Table 17 & 18 (HSN Summaries)
    val hsnOutwardRows: List<Gstr9HsnOutwardRow>,
    val hsnInwardRows: List<Gstr9HsnInwardRow>
) {
    // Table 4 Sub-total 4H (4A to 4G)
    val subTotal4HTaxable: Double get() = b2cTaxable + b2bTaxable
    val subTotal4HCgst: Double get() = b2cCgst + b2bCgst
    val subTotal4HSgst: Double get() = b2cSgst + b2bSgst
    val subTotal4HIgst: Double get() = b2cIgst + b2bIgst

    // Table 4 Final Net 4N (4H - 4I; Debit Notes are purchase returns and reduce Table 6 ITC, not Table 4 sales)
    val net4NTaxable: Double get() = (subTotal4HTaxable - creditNotesTaxable).coerceAtLeast(0.0)
    val net4NCgst: Double get() = (subTotal4HCgst - creditNotesCgst).coerceAtLeast(0.0)
    val net4NSgst: Double get() = (subTotal4HSgst - creditNotesSgst).coerceAtLeast(0.0)
    val net4NIgst: Double get() = (subTotal4HIgst - creditNotesIgst).coerceAtLeast(0.0)
    val totalOutputTax: Double get() = net4NCgst + net4NSgst + net4NIgst

    // Table 6 Totals (6A & 6O)
    val totalItcCgst: Double get() = itcInputsCgst + itcServicesCgst
    val totalItcSgst: Double get() = itcInputsSgst + itcServicesSgst
    val totalItcIgst: Double get() = itcInputsIgst + itcServicesIgst
    val totalItcAvailed: Double get() = totalItcCgst + totalItcSgst + totalItcIgst
    val table6Variance: Double get() = 0.0

    // Table 8 Reconciliation
    val table8AGstr2bTotal: Double get() = totalItcAvailed + itcBlockedIneligible
    val table8BSum6B6H: Double get() = totalItcAvailed
    val table8DDifference: Double get() = (table8AGstr2bTotal - table8BSum6B6H).coerceAtLeast(0.0)
    val table8MatchPercent: Int
        get() = if (table8AGstr2bTotal <= 0.0) 100 else ((table8BSum6B6H / table8AGstr2bTotal) * 100.0).roundToInt().coerceIn(0, 100)

    // Table 9 Totals
    val totalPaidItc: Double get() = cgstPaidItc + sgstPaidItc + igstPaidItc
    val totalPaidCash: Double get() = cgstPaidCash + sgstPaidCash + igstPaidCash
    val totalDischarged: Double get() = totalPaidItc + totalPaidCash
    val cashPercent: Double get() = if (totalDischarged > 0.0) (totalPaidCash / totalDischarged) * 100.0 else 0.0
    val itcPercent: Double get() = if (totalDischarged > 0.0) (totalPaidItc / totalDischarged) * 100.0 else 0.0

    // Table 17 & 18 Aggregates
    val hsnOutwardQty: Double get() = hsnOutwardRows.sumOf { it.quantity }
    val hsnOutwardTaxable: Double get() = hsnOutwardRows.sumOf { it.taxableValue }
    val hsnOutwardCgst: Double get() = hsnOutwardRows.sumOf { it.cgst }
    val hsnOutwardSgst: Double get() = hsnOutwardRows.sumOf { it.sgst }
    val hsnOutwardIgst: Double get() = hsnOutwardRows.sumOf { it.igst }
    val hsnOutwardTax: Double get() = hsnOutwardCgst + hsnOutwardSgst + hsnOutwardIgst

    val hsnInwardDistinctCount: Int get() = hsnInwardRows.map { it.hsnCode }.distinct().size
    val hsnInwardTaxable: Double get() = hsnInwardRows.sumOf { it.taxableValue }
    val hsnInwardCgst: Double get() = hsnInwardRows.sumOf { it.cgst }
    val hsnInwardSgst: Double get() = hsnInwardRows.sumOf { it.sgst }
    val hsnInwardIgst: Double get() = hsnInwardRows.sumOf { it.igst }
    val hsnInwardTotalItc: Double get() = hsnInwardCgst + hsnInwardSgst + hsnInwardIgst
}

private fun formatHsn8Digit(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.length == 8 -> "${digits.substring(0, 4)} ${digits.substring(4, 6)} ${digits.substring(6, 8)}"
        digits.length == 6 -> "${digits.substring(0, 4)} ${digits.substring(4, 6)}"
        digits.isNotBlank() -> digits
        else -> "—"
    }
}

internal fun computeGstr9Data(
    uiState: BuildXUiState,
    fyLabel: String,
    periodLabel: String
): Gstr9ComputedData {
    val company = uiState.activeCompany
    val companyGstin = company.gstin.trim()
    val companyStateCode = companyGstin.take(2).takeIf { it.length == 2 && it.all(Char::isDigit) }
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val returnRange = resolveGstPeriodIsoRange(fyLabel, periodLabel)
    val (dateRangeLabel, daysCountLabel) = formatIsoRangeWithDays(returnRange)

    val sales = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val purchases = uiState.vouchers.filter {
        it.voucherType == VoucherType.PURCHASE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val creditNotes = uiState.vouchers.filter {
        it.voucherType == VoucherType.CREDIT_NOTE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val debitNotes = uiState.vouchers.filter {
        it.voucherType == VoucherType.DEBIT_NOTE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }

    var grossTurnover = 0.0
    var exemptTurnover = 0.0
    var b2cTaxable = 0.0
    var b2cCgst = 0.0
    var b2cSgst = 0.0
    var b2cIgst = 0.0
    var b2cCount = 0

    var b2bTaxable = 0.0
    var b2bCgst = 0.0
    var b2bSgst = 0.0
    var b2bIgst = 0.0
    val b2bInvoices = mutableListOf<Gstr9InvoiceLine>()

    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val stockById = uiState.stockItems.associateBy { it.id }
    val outHsnAcc = linkedMapOf<String, Gstr9HsnOutwardRow>()

    sales.forEach { v ->
        grossTurnover += v.amount
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawGstin.take(2).all(Char::isDigit)) rawGstin.take(2)
        else party?.stateCode?.takeIf { it.length == 2 } ?: companyStateCode
        val isInter = v.isInterState || v.igst > 0.0 || pState != companyStateCode
        val rate = v.gstPercent.coerceAtLeast(0)
        val invNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "INV-${String.format(Locale.US, "%04d", v.id)}" }

        if (v.isBillOfSupply || (rate == 0 && (v.cgst + v.sgst + v.igst) <= 0.004)) {
            exemptTurnover += v.amount
        } else {
            val storedTax = v.cgst + v.sgst + v.igst
            val base = if (v.taxableValue > 0.0) v.taxableValue else v.amount / (1.0 + rate / 100.0)
            val tax = if (storedTax > 0.0) storedTax else (v.amount - base).coerceAtLeast(0.0)
            val cgst = if (storedTax > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
            val sgst = if (storedTax > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
            val igst = if (storedTax > 0.0) v.igst else if (isInter) tax else 0.0

            if (isReg) {
                b2bTaxable += base
                b2bCgst += cgst
                b2bSgst += sgst
                b2bIgst += igst
                b2bInvoices += Gstr9InvoiceLine(
                    voucherId = v.id,
                    invoiceNo = invNo,
                    dateLabel = v.dateLabel,
                    partyName = party?.name ?: v.partyName,
                    gstin = rawGstin,
                    isRegistered = true,
                    taxableValue = base,
                    cgst = cgst,
                    sgst = sgst,
                    igst = igst,
                    grossTotal = v.amount
                )
            } else {
                b2cCount++
                b2cTaxable += base
                b2cCgst += cgst
                b2cSgst += sgst
                b2cIgst += igst
            }

            val storedLines = linesByVoucher[v.id].orEmpty()
            if (storedLines.isNotEmpty()) {
                for (line in storedLines) {
                    val matched = stockById[line.itemId]
                    val rawHsn = line.hsnCode.ifBlank { matched?.hsnCode ?: "UNSPECIFIED" }
                    val desc = line.itemName.ifBlank { matched?.name ?: "Outward Supply" }
                    val cat = matched?.category?.ifBlank { "Taxable Goods" } ?: "Taxable Goods"
                    val uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" }
                    val qty = line.qty.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                    val lineRate = line.gstRate.roundToInt()
                    val accKey = "$rawHsn|$lineRate|$uqc"
                    val prev = outHsnAcc[accKey]
                    outHsnAcc[accKey] = if (prev == null) {
                        Gstr9HsnOutwardRow(
                            hsnCode = rawHsn,
                            formattedHsn = formatHsn8Digit(rawHsn),
                            description = desc,
                            category = cat,
                            uqc = uqc,
                            gstRate = lineRate,
                            quantity = qty,
                            taxableValue = line.taxableAmount,
                            cgst = line.cgst,
                            sgst = line.sgst,
                            igst = line.igst,
                            grossTotal = line.totalAmount
                        )
                    } else {
                        prev.copy(
                            quantity = prev.quantity + qty,
                            taxableValue = prev.taxableValue + line.taxableAmount,
                            cgst = prev.cgst + line.cgst,
                            sgst = prev.sgst + line.sgst,
                            igst = prev.igst + line.igst,
                            grossTotal = prev.grossTotal + line.totalAmount
                        )
                    }
                }
            } else {
                val rawHsn = "UNCLASSIFIED"
                val accKey = "$rawHsn|$rate|NOS"
                val prev = outHsnAcc[accKey]
                outHsnAcc[accKey] = if (prev == null) {
                    Gstr9HsnOutwardRow(
                        hsnCode = rawHsn,
                        formattedHsn = rawHsn,
                        description = "Invoice Summary ($invNo)",
                        category = "Taxable Goods",
                        uqc = "NOS",
                        gstRate = rate,
                        quantity = 1.0,
                        taxableValue = base,
                        cgst = cgst,
                        sgst = sgst,
                        igst = igst,
                        grossTotal = v.amount
                    )
                } else {
                    prev.copy(
                        quantity = prev.quantity + 1.0,
                        taxableValue = prev.taxableValue + base,
                        cgst = prev.cgst + cgst,
                        sgst = prev.sgst + sgst,
                        igst = prev.igst + igst,
                        grossTotal = prev.grossTotal + v.amount
                    )
                }
            }
        }
    }

    // Deduct Credit Notes from Table 17 HSN summary so Table 17 reconciles with Table 4N
    creditNotes.forEach { cn ->
        if (cn.isBillOfSupply || (cn.gstPercent <= 0 && (cn.cgst + cn.sgst + cn.igst) <= 0.004)) {
            exemptTurnover = (exemptTurnover - cn.amount).coerceAtLeast(0.0)
            grossTurnover = (grossTurnover - cn.amount).coerceAtLeast(0.0)
            return@forEach
        }
        grossTurnover = (grossTurnover - cn.amount).coerceAtLeast(0.0)
        val storedLines = linesByVoucher[cn.id].orEmpty()
        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val matched = stockById[line.itemId]
                val rawHsn = line.hsnCode.ifBlank { matched?.hsnCode ?: "UNSPECIFIED" }
                val uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" }
                val lineRate = line.gstRate.roundToInt()
                val accKey = "$rawHsn|$lineRate|$uqc"
                val prev = outHsnAcc[accKey] ?: continue
                val qty = line.qty.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                outHsnAcc[accKey] = prev.copy(
                    quantity = (prev.quantity - qty).coerceAtLeast(0.0),
                    taxableValue = (prev.taxableValue - line.taxableAmount).coerceAtLeast(0.0),
                    cgst = (prev.cgst - line.cgst).coerceAtLeast(0.0),
                    sgst = (prev.sgst - line.sgst).coerceAtLeast(0.0),
                    igst = (prev.igst - line.igst).coerceAtLeast(0.0),
                    grossTotal = (prev.grossTotal - line.totalAmount).coerceAtLeast(0.0)
                )
            }
        } else {
            val rate = cn.gstPercent.coerceAtLeast(0)
            val accKey = "UNCLASSIFIED|$rate|NOS"
            val prev = outHsnAcc[accKey]
            if (prev != null) {
                val storedTax = cn.cgst + cn.sgst + cn.igst
                val base = if (cn.taxableValue > 0.0) cn.taxableValue else if (rate > 0) cn.amount / (1.0 + rate / 100.0) else cn.amount
                val tax = if (storedTax > 0.0) storedTax else (cn.amount - base).coerceAtLeast(0.0)
                val cgst = if (storedTax > 0.0) cn.cgst else if (!cn.isInterState) tax / 2.0 else 0.0
                val sgst = if (storedTax > 0.0) cn.sgst else if (!cn.isInterState) tax / 2.0 else 0.0
                val igst = if (storedTax > 0.0) cn.igst else if (cn.isInterState) tax else 0.0
                outHsnAcc[accKey] = prev.copy(
                    quantity = (prev.quantity - 1.0).coerceAtLeast(0.0),
                    taxableValue = (prev.taxableValue - base).coerceAtLeast(0.0),
                    cgst = (prev.cgst - cgst).coerceAtLeast(0.0),
                    sgst = (prev.sgst - sgst).coerceAtLeast(0.0),
                    igst = (prev.igst - igst).coerceAtLeast(0.0),
                    grossTotal = (prev.grossTotal - cn.amount).coerceAtLeast(0.0)
                )
            }
        }
    }

    fun sumNotes(list: List<VoucherEntity>): List<Double> {
        var taxable = 0.0; var cgst = 0.0; var sgst = 0.0; var igst = 0.0
        list.forEach { v ->
            val party = matchPartyForVoucher(v, uiState.parties)
            val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
            val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
            val pState = if (isReg && rawGstin.take(2).all(Char::isDigit)) rawGstin.take(2)
            else party?.stateCode?.takeIf { it.length == 2 } ?: companyStateCode
            val isInter = v.isInterState || v.igst > 0.0 || pState != companyStateCode
            val rate = v.gstPercent.coerceAtLeast(0)
            val storedTax = v.cgst + v.sgst + v.igst
            val base = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            val tax = if (storedTax > 0.0) storedTax else (v.amount - base).coerceAtLeast(0.0)
            taxable += base
            cgst += if (storedTax > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
            sgst += if (storedTax > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
            igst += if (storedTax > 0.0) v.igst else if (isInter) tax else 0.0
        }
        return listOf(taxable, cgst, sgst, igst)
    }

    val cnSums = sumNotes(creditNotes.filter { !it.isBillOfSupply && (it.gstPercent > 0 || (it.cgst + it.sgst + it.igst) > 0.004) })
    val dnSums = sumNotes(debitNotes)

    var itcInputsTaxable = 0.0
    var itcInputsCgst = 0.0
    var itcInputsSgst = 0.0
    var itcInputsIgst = 0.0
    var itcServicesTaxable = 0.0
    var itcServicesCgst = 0.0
    var itcServicesSgst = 0.0
    var itcServicesIgst = 0.0
    var itcBlockedIneligible = 0.0
    val inwardRows = mutableListOf<Gstr9HsnInwardRow>()

    purchases.forEach { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawGstin.take(2).all(Char::isDigit)) rawGstin.take(2)
        else party?.stateCode?.takeIf { it.length == 2 } ?: companyStateCode
        val isInter = v.isInterState || v.igst > 0.0 || pState != companyStateCode
        val rate = v.gstPercent.coerceAtLeast(0)
        val storedTax = v.cgst + v.sgst + v.igst
        val base = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
        val tax = if (storedTax > 0.0) storedTax else (v.amount - base).coerceAtLeast(0.0)
        val cgst = if (storedTax > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
        val sgst = if (storedTax > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
        val igst = if (storedTax > 0.0) v.igst else if (isInter) tax else 0.0

        val noteLower = v.note.lowercase(Locale.getDefault())
        val isBlocked = noteLower.contains("17(5)") || noteLower.contains("blocked") || noteLower.contains("ineligible")

        val billNo = (v.officialDocNo ?: v.voucherNumber).ifBlank { "PB-${String.format(Locale.US, "%04d", v.id)}" }
        val storedLines = linesByVoucher[v.id].orEmpty()

        if (isBlocked) {
            itcBlockedIneligible += tax
        } else if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val matched = stockById[line.itemId]
                val rawHsn = line.hsnCode.ifBlank { matched?.hsnCode ?: "" }.filter { it.isDigit() }
                val isSvc = matched?.isService == true || rawHsn.startsWith("99")
                if (isSvc) {
                    itcServicesTaxable += line.taxableAmount
                    itcServicesCgst += line.cgst
                    itcServicesSgst += line.sgst
                    itcServicesIgst += line.igst
                } else {
                    itcInputsTaxable += line.taxableAmount
                    itcInputsCgst += line.cgst
                    itcInputsSgst += line.sgst
                    itcInputsIgst += line.igst
                }
            }
        } else {
            itcInputsTaxable += base
            itcInputsCgst += cgst
            itcInputsSgst += sgst
            itcInputsIgst += igst
        }

        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val matched = stockById[line.itemId]
                val rawHsn = line.hsnCode.ifBlank { matched?.hsnCode ?: "UNSPECIFIED" }
                inwardRows += Gstr9HsnInwardRow(
                    voucherId = v.id,
                    billNo = billNo,
                    billDate = v.dateLabel,
                    supplierName = party?.name ?: v.partyName,
                    tradeName = party?.partyGroup?.takeIf { it.isNotBlank() && !it.equals("General", true) } ?: "Supplier",
                    gstin = if (isReg) rawGstin else "URP",
                    isRegistered = isReg,
                    hsnCode = rawHsn,
                    formattedHsn = formatHsn8Digit(rawHsn),
                    description = line.itemName,
                    uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" },
                    quantity = line.qty.takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
                    gstRate = line.gstRate.roundToInt(),
                    taxableValue = line.taxableAmount,
                    cgst = line.cgst,
                    sgst = line.sgst,
                    igst = line.igst,
                    isEligible = !isBlocked
                )
            }
        } else {
            inwardRows += Gstr9HsnInwardRow(
                voucherId = v.id,
                billNo = billNo,
                billDate = v.dateLabel,
                supplierName = party?.name ?: v.partyName,
                tradeName = party?.partyGroup ?: "Supplier",
                gstin = if (isReg) rawGstin else "URP",
                isRegistered = isReg,
                hsnCode = "UNCLASSIFIED",
                formattedHsn = "UNCLASSIFIED",
                description = "Purchase Bill Summary ($billNo)",
                uqc = "NOS",
                quantity = 1.0,
                gstRate = rate,
                taxableValue = base,
                cgst = cgst,
                sgst = sgst,
                igst = igst,
                isEligible = !isBlocked
            )
        }
    }

    // Debit Notes (Purchase Returns) reduce Net Input Tax Credit in Table 6/4(B), not outward liability
    itcInputsTaxable = (itcInputsTaxable - dnSums[0]).coerceAtLeast(0.0)
    itcInputsCgst = (itcInputsCgst - dnSums[1]).coerceAtLeast(0.0)
    itcInputsSgst = (itcInputsSgst - dnSums[2]).coerceAtLeast(0.0)
    itcInputsIgst = (itcInputsIgst - dnSums[3]).coerceAtLeast(0.0)

    // Net Output Liability (Table 4N = 4H - 4I)
    val netOutCgst = (b2cCgst + b2bCgst - cnSums[1]).coerceAtLeast(0.0)
    val netOutSgst = (b2cSgst + b2bSgst - cnSums[2]).coerceAtLeast(0.0)
    val netOutIgst = (b2cIgst + b2bIgst - cnSums[3]).coerceAtLeast(0.0)

    // Statutory Section 49 / 49A / 49B Set-Off Algorithm for Table 9
    var remOutIgst = netOutIgst
    var remOutCgst = netOutCgst
    var remOutSgst = netOutSgst

    var remItcIgst = itcInputsIgst + itcServicesIgst
    val igstOnIgst = min(remItcIgst, remOutIgst); remItcIgst -= igstOnIgst; remOutIgst -= igstOnIgst
    val igstOnCgst = min(remItcIgst, remOutCgst); remItcIgst -= igstOnCgst; remOutCgst -= igstOnCgst
    val igstOnSgst = min(remItcIgst, remOutSgst); remItcIgst -= igstOnSgst; remOutSgst -= igstOnSgst

    var remItcCgst = itcInputsCgst + itcServicesCgst
    val cgstOnCgst = min(remItcCgst, remOutCgst); remItcCgst -= cgstOnCgst; remOutCgst -= cgstOnCgst
    val cgstOnIgst = min(remItcCgst, remOutIgst); remItcCgst -= cgstOnIgst; remOutIgst -= cgstOnIgst

    var remItcSgst = itcInputsSgst + itcServicesSgst
    val sgstOnSgst = min(remItcSgst, remOutSgst); remItcSgst -= sgstOnSgst; remOutSgst -= sgstOnSgst
    val sgstOnIgst = min(remItcSgst, remOutIgst); remItcSgst -= sgstOnIgst; remOutIgst -= sgstOnIgst

    val cgstPaidItc = cgstOnCgst + igstOnCgst
    val sgstPaidItc = sgstOnSgst + igstOnSgst
    val igstPaidItc = igstOnIgst + cgstOnIgst + sgstOnIgst

    return Gstr9ComputedData(
        companyName = company.name,
        companyGstin = companyGstin,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRangeLabel,
        daysCountLabel = daysCountLabel,
        grossTurnover = grossTurnover,
        exemptTurnover = exemptTurnover,
        b2cTaxable = b2cTaxable,
        b2cCgst = b2cCgst,
        b2cSgst = b2cSgst,
        b2cIgst = b2cIgst,
        b2cCount = b2cCount,
        b2bTaxable = b2bTaxable,
        b2bCgst = b2bCgst,
        b2bSgst = b2bSgst,
        b2bIgst = b2bIgst,
        b2bInvoices = b2bInvoices,
        creditNotesTaxable = cnSums[0],
        creditNotesCgst = cnSums[1],
        creditNotesSgst = cnSums[2],
        creditNotesIgst = cnSums[3],
        debitNotesTaxable = dnSums[0],
        debitNotesCgst = dnSums[1],
        debitNotesSgst = dnSums[2],
        debitNotesIgst = dnSums[3],
        itcInputsTaxable = itcInputsTaxable,
        itcInputsCgst = itcInputsCgst,
        itcInputsSgst = itcInputsSgst,
        itcInputsIgst = itcInputsIgst,
        itcCapitalTaxable = 0.0,
        itcCapitalTax = 0.0,
        itcServicesTaxable = itcServicesTaxable,
        itcServicesTax = itcServicesCgst + itcServicesSgst + itcServicesIgst,
        itcServicesCgst = itcServicesCgst,
        itcServicesSgst = itcServicesSgst,
        itcServicesIgst = itcServicesIgst,
        itcBlockedIneligible = itcBlockedIneligible,
        cgstPaidItc = cgstPaidItc,
        cgstPaidCash = remOutCgst.coerceAtLeast(0.0),
        sgstPaidItc = sgstPaidItc,
        sgstPaidCash = remOutSgst.coerceAtLeast(0.0),
        igstPaidItc = igstPaidItc,
        igstPaidCash = remOutIgst.coerceAtLeast(0.0),
        hsnOutwardRows = outHsnAcc.values.filter { it.taxableValue > 0.004 || it.quantity > 0.0 },
        hsnInwardRows = inwardRows
    )
}

internal fun buildGstr9ExportPayload(
    data: Gstr9ComputedData,
    section: Gstr9Section
): ReportExportPayload {
    return when (section) {
        Gstr9Section.TABLE_4_OUTWARD -> ReportExportPayload(
            title = "GSTR-9 Table 4 – Outward Supplies",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Net Taxable (4N)" to formatInrExact(data.net4NTaxable),
                "CGST" to formatInrExact(data.net4NCgst),
                "SGST" to formatInrExact(data.net4NSgst),
                "Total Output Tax" to formatInrExact(data.totalOutputTax)
            ),
            headers = listOf("Clause", "Description", "Taxable", "IGST", "CGST", "SGST"),
            rows = listOf(
                listOf("4A", "Supplies to Un-registered Persons (B2C)", formatInrExact(data.b2cTaxable), formatInrExact(data.b2cIgst), formatInrExact(data.b2cCgst), formatInrExact(data.b2cSgst)),
                listOf("4B", "Supplies to Registered Persons (B2B)", formatInrExact(data.b2bTaxable), formatInrExact(data.b2bIgst), formatInrExact(data.b2bCgst), formatInrExact(data.b2bSgst)),
                listOf("4H", "Sub-total (A to G)", formatInrExact(data.subTotal4HTaxable), formatInrExact(data.subTotal4HIgst), formatInrExact(data.subTotal4HCgst), formatInrExact(data.subTotal4HSgst)),
                listOf("4I", "Credit Notes Issued", formatInrExact(data.creditNotesTaxable), formatInrExact(data.creditNotesIgst), formatInrExact(data.creditNotesCgst), formatInrExact(data.creditNotesSgst)),
                listOf("4J", "Debit Notes (Purchase Return - See Table 6)", formatInrExact(data.debitNotesTaxable), formatInrExact(data.debitNotesIgst), formatInrExact(data.debitNotesCgst), formatInrExact(data.debitNotesSgst)),
                listOf("4N", "Net Taxable Supplies (H - I)", formatInrExact(data.net4NTaxable), formatInrExact(data.net4NIgst), formatInrExact(data.net4NCgst), formatInrExact(data.net4NSgst))
            )
        )

        Gstr9Section.TABLE_6_ITC_AVAILED -> ReportExportPayload(
            title = "GSTR-9 Table 6 – ITC Availed",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Table 6A (3B)" to formatInrExact(data.totalItcAvailed),
                "Table 6O (Total)" to formatInrExact(data.totalItcAvailed),
                "Variance (6A-6O)" to formatInrExact(data.table6Variance)
            ),
            headers = listOf("Clause", "Category", "CGST", "SGST", "IGST", "Total"),
            rows = listOf(
                listOf("6A", "Total ITC availed via GSTR-3B", formatInrExact(data.totalItcCgst), formatInrExact(data.totalItcSgst), formatInrExact(data.totalItcIgst), formatInrExact(data.totalItcAvailed)),
                listOf("6B", "Inward Supplies – Inputs", formatInrExact(data.itcInputsCgst), formatInrExact(data.itcInputsSgst), formatInrExact(data.itcInputsIgst), formatInrExact(data.itcInputsCgst + data.itcInputsSgst + data.itcInputsIgst)),
                listOf("6B", "Inward Supplies – Input Services", formatInrExact(data.itcServicesCgst), formatInrExact(data.itcServicesSgst), formatInrExact(data.itcServicesIgst), formatInrExact(data.itcServicesTax)),
                listOf("6O", "Total ITC Availed (6B to 6H)", formatInrExact(data.totalItcCgst), formatInrExact(data.totalItcSgst), formatInrExact(data.totalItcIgst), formatInrExact(data.totalItcAvailed))
            )
        )

        Gstr9Section.TABLE_8_RECONCILIATION -> ReportExportPayload(
            title = "GSTR-9 Table 8 – 2B ITC Reconciliation",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "8A GSTR-2B" to formatInrExact(data.table8AGstr2bTotal),
                "8B Sum 6B+6H" to formatInrExact(data.table8BSum6B6H),
                "8D Variance" to formatInrExact(data.table8DDifference)
            ),
            headers = listOf("Clause", "Description", "Amount"),
            rows = listOf(
                listOf("8A", "ITC as per GSTR-2B", formatInrExact(data.table8AGstr2bTotal)),
                listOf("8B", "ITC as per sum total of 6(B) & 6(H)", formatInrExact(data.table8BSum6B6H)),
                listOf("8C", "ITC availed in next FY", formatInrExact(0.0)),
                listOf("8D", "Difference [8A - (8B + 8C)]", formatInrExact(data.table8DDifference)),
                listOf("8F", "ITC available but ineligible Sec 17(5)", formatInrExact(data.itcBlockedIneligible)),
                listOf("8K", "Total ITC to be lapsed", formatInrExact(data.itcBlockedIneligible))
            )
        )

        Gstr9Section.TABLE_9_TAX_PAID -> ReportExportPayload(
            title = "GSTR-9 Table 9 – Tax Paid Details",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Total Payable" to formatInrExact(data.totalOutputTax),
                "Paid via ITC" to formatInrExact(data.totalPaidItc),
                "Paid in Cash" to formatInrExact(data.totalPaidCash)
            ),
            headers = listOf("Tax Head", "Payable", "Paid via Cash", "Paid via ITC", "Total Paid"),
            rows = listOf(
                listOf("Central Tax (CGST)", formatInrExact(data.net4NCgst), formatInrExact(data.cgstPaidCash), formatInrExact(data.cgstPaidItc), formatInrExact(data.cgstPaidCash + data.cgstPaidItc)),
                listOf("State/UT Tax (SGST)", formatInrExact(data.net4NSgst), formatInrExact(data.sgstPaidCash), formatInrExact(data.sgstPaidItc), formatInrExact(data.sgstPaidCash + data.sgstPaidItc)),
                listOf("Integrated Tax (IGST)", formatInrExact(data.net4NIgst), formatInrExact(data.igstPaidCash), formatInrExact(data.igstPaidItc), formatInrExact(data.igstPaidCash + data.igstPaidItc)),
                listOf("Cess / Interest / Late Fee", formatInrExact(0.0), formatInrExact(0.0), formatInrExact(0.0), formatInrExact(0.0))
            )
        )

        Gstr9Section.TABLE_17_HSN_OUTWARD -> ReportExportPayload(
            title = "GSTR-9 Table 17 – HSN Summary Outward",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Distinct HSN" to "${data.hsnOutwardRows.size}",
                "Total Qty" to "${formatDecimalQty(data.hsnOutwardQty)} Units",
                "Taxable Base" to formatInrExact(data.hsnOutwardTaxable),
                "Total Tax" to formatInrExact(data.hsnOutwardTax)
            ),
            headers = listOf("HSN", "Description", "UQC", "Qty", "Rate", "Taxable", "CGST", "SGST", "IGST"),
            rows = data.hsnOutwardRows.map {
                listOf(it.formattedHsn, it.description, it.uqc, formatDecimalQty(it.quantity), "${it.gstRate}%", formatInrExact(it.taxableValue), formatInrExact(it.cgst), formatInrExact(it.sgst), formatInrExact(it.igst))
            }
        )

        Gstr9Section.TABLE_18_HSN_INWARD -> ReportExportPayload(
            title = "GSTR-9 Table 18 – HSN Summary Inward",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Inward Bills" to "${data.hsnInwardRows.size}",
                "Taxable Base" to formatInrExact(data.hsnInwardTaxable),
                "Total Inward ITC" to formatInrExact(data.hsnInwardTotalItc)
            ),
            headers = listOf("Bill No", "Supplier", "HSN", "Qty", "Taxable", "CGST", "SGST", "IGST"),
            rows = data.hsnInwardRows.map {
                listOf(it.billNo, it.supplierName, it.formattedHsn, "${formatDecimalQty(it.quantity)} ${it.uqc}", formatInrExact(it.taxableValue), formatInrExact(it.cgst), formatInrExact(it.sgst), formatInrExact(it.igst))
            }
        )

        Gstr9Section.OVERVIEW -> ReportExportPayload(
            title = "Form GSTR-9 – Annual Return Summary",
            subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
            companyName = data.companyName,
            fyLabel = data.fyLabel,
            periodLabel = data.dateRangeLabel,
            kpiPairs = listOf(
                "Gross Turnover" to formatInrExact(data.grossTurnover),
                "Assessable Base" to formatInrExact(data.net4NTaxable),
                "Total Output Tax" to formatInrExact(data.totalOutputTax),
                "Total ITC Availed" to formatInrExact(data.totalItcAvailed),
                "Net Cash Liability" to formatInrExact(data.totalPaidCash)
            ),
            headers = listOf("Table", "Section", "Taxable / Base", "Tax / ITC / Cash"),
            rows = listOf(
                listOf("Table 4", "Outward Supplies (4N)", formatInrExact(data.net4NTaxable), formatInrExact(data.totalOutputTax)),
                listOf("Table 6", "ITC Availed (6O)", formatInrExact(data.itcInputsTaxable), formatInrExact(data.totalItcAvailed)),
                listOf("Table 8", "2B Reconciliation (8D Variance)", formatInrExact(data.table8AGstr2bTotal), formatInrExact(data.table8DDifference)),
                listOf("Table 9", "Tax Paid (Cash + ITC)", formatInrExact(data.totalPaidCash), formatInrExact(data.totalPaidItc)),
                listOf("Table 17", "HSN Outward (${data.hsnOutwardRows.size} Codes)", formatInrExact(data.hsnOutwardTaxable), formatInrExact(data.hsnOutwardTax)),
                listOf("Table 18", "HSN Inward (${data.hsnInwardDistinctCount} Codes)", formatInrExact(data.hsnInwardTaxable), formatInrExact(data.hsnInwardTotalItc))
            )
        )
    }
}

internal fun buildGstr9PortalJson(data: Gstr9ComputedData): String {
    val root = JSONObject()
    root.put("form", "GSTR-9")
    root.put("gstin", data.companyGstin)
    root.put("legal_name", data.companyName)
    root.put("fy", data.fyLabel)
    root.put("period", data.periodLabel)

    val table4 = JSONObject().apply {
        put("b2c_4a", JSONObject().put("txval", data.b2cTaxable).put("cgst", data.b2cCgst).put("sgst", data.b2cSgst).put("igst", data.b2cIgst))
        put("b2b_4b", JSONObject().put("txval", data.b2bTaxable).put("cgst", data.b2bCgst).put("sgst", data.b2bSgst).put("igst", data.b2bIgst))
        put("net_4n", JSONObject().put("txval", data.net4NTaxable).put("cgst", data.net4NCgst).put("sgst", data.net4NSgst).put("igst", data.net4NIgst))
    }
    root.put("table4", table4)

    val table6 = JSONObject().apply {
        put("itc_3b_6a", data.totalItcAvailed)
        put("inputs_6b", JSONObject().put("cgst", data.itcInputsCgst).put("sgst", data.itcInputsSgst).put("igst", data.itcInputsIgst))
        put("total_6o", data.totalItcAvailed)
    }
    root.put("table6", table6)

    val table8 = JSONObject().apply {
        put("gstr2b_8a", data.table8AGstr2bTotal)
        put("sum_6b_6h_8b", data.table8BSum6B6H)
        put("diff_8d", data.table8DDifference)
        put("lapsed_8k", data.itcBlockedIneligible)
    }
    root.put("table8", table8)

    val table9 = JSONObject().apply {
        put("cgst", JSONObject().put("txpyble", data.net4NCgst).put("txpaid_cash", data.cgstPaidCash).put("txpaid_itc", data.cgstPaidItc))
        put("sgst", JSONObject().put("txpyble", data.net4NSgst).put("txpaid_cash", data.sgstPaidCash).put("txpaid_itc", data.sgstPaidItc))
        put("igst", JSONObject().put("txpyble", data.net4NIgst).put("txpaid_cash", data.igstPaidCash).put("txpaid_itc", data.igstPaidItc))
    }
    root.put("table9", table9)

    val hsnOut = JSONArray()
    data.hsnOutwardRows.forEach {
        hsnOut.put(
            JSONObject().apply {
                put("hsn_sc", it.hsnCode)
                put("desc", it.description)
                put("uqc", it.uqc)
                put("qty", it.quantity)
                put("rt", it.gstRate)
                put("txval", it.taxableValue)
                put("camt", it.cgst)
                put("samt", it.sgst)
                put("iamt", it.igst)
            }
        )
    }
    root.put("table17_hsn_out", hsnOut)

    val hsnIn = JSONArray()
    data.hsnInwardRows.forEach {
        hsnIn.put(
            JSONObject().apply {
                put("hsn_sc", it.hsnCode)
                put("bill_no", it.billNo)
                put("supplier", it.supplierName)
                put("gstin", it.gstin)
                put("uqc", it.uqc)
                put("qty", it.quantity)
                put("rt", it.gstRate)
                put("txval", it.taxableValue)
                put("camt", it.cgst)
                put("samt", it.sgst)
                put("iamt", it.igst)
            }
        )
    }
    root.put("table18_hsn_in", hsnIn)

    return root.toString(2)
}
