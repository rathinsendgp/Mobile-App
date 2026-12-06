package com.example.util.reports

import com.example.data.PartyType
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.domain.WindowsStockValuationEngine
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.TransactionReportType
import com.example.ui.screens.reports.computeBalanceSheetData
import com.example.ui.screens.reports.computeBillWiseProfitRows
import com.example.ui.screens.reports.computeDayBookRows
import com.example.ui.screens.reports.computePnlMetrics
import com.example.ui.screens.reports.computeSalesOrPurchaseRows
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchesPeriod
import com.example.ui.screens.reports.resolveActiveFyLabel
import com.example.ui.screens.reports.roundReportMoney
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import com.example.viewmodel.formatIndianLong
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class ReportCompanyHeader(
    val name: String,
    val address: String,
    val gstin: String,
    val phone: String,
    val email: String,
    val monogram: String
) {
    companion object {
        fun from(company: CompanyProfile): ReportCompanyHeader {
            val cleanName = company.name.trim().ifBlank { "MY BUSINESS" }
            val addressParts = listOf(company.fullAddress, company.city, company.pincode)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val address = if (company.fullAddress.isNotBlank()) {
                company.fullAddress.trim()
            } else {
                addressParts.joinToString(", ")
            }
            val words = cleanName.split(Regex("\\s+")).filter { it.isNotBlank() }
            val initials = when {
                words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.US)
                cleanName.length >= 2 -> cleanName.take(2).uppercase(Locale.US)
                else -> "BX"
            }
            return ReportCompanyHeader(
                name = cleanName.uppercase(Locale.US),
                address = address,
                gstin = company.gstin.trim(),
                phone = company.phone.trim(),
                email = company.email.trim(),
                monogram = initials
            )
        }
    }
}

enum class ReportKpiTone {
    NEUTRAL,
    EMERALD,
    ROSE,
    SKY,
    AMBER,
    PURPLE,
    NAVY
}

data class ReportKpiCard(
    val label: String,
    val value: String,
    val tone: ReportKpiTone = ReportKpiTone.NEUTRAL
)

sealed interface WindowsTransactionReportDocument {
    val company: ReportCompanyHeader
    val isLandscape: Boolean
    val documentTitle: String
    val fileBaseName: String
}

data class SalesPurchaseLedgerRow(
    val dateIso: String,
    val docNo: String,
    val partyName: String,
    val txLabel: String,
    val isReturn: Boolean,
    val primaryAmount: Double,
    val noteAmount: Double,
    val paidAmount: Double,
    val runningBalance: Double
)

data class SalesPurchaseReportDoc(
    override val company: ReportCompanyHeader,
    val isPurchase: Boolean,
    val badgeTitle: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedAt: String,
    val filterSummaryPairs: List<Pair<String, String>>,
    val totalTransactionsLabel: String,
    val rows: List<SalesPurchaseLedgerRow>,
    val primaryDocCount: Int,
    val distinctPartyCount: Int,
    val grandTotalPrimary: Double,
    val grandTotalNote: Double,
    val grandTotalPaid: Double,
    val grandTotalBalance: Double,
    val balanceRuleText: String,
    val kpiRow1: List<ReportKpiCard>,
    val kpiRow2: List<ReportKpiCard>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = true
    override val documentTitle: String = badgeTitle
    override val fileBaseName: String =
        "${if (isPurchase) "Purchase_Report" else "Sales_Report"}_${periodStartIso}_to_${periodEndIso}"
}

data class DayBookLedgerRow(
    val dateIso: String,
    val typeBadge: String,
    val refNo: String,
    val partyName: String,
    val debit: Double,
    val credit: Double
)

data class DayBookReportDoc(
    override val company: ReportCompanyHeader,
    val periodDisplay: String,
    val generatedAt: String,
    val filterSummaryPairs: List<Pair<String, String>>,
    val kpiCards: List<ReportKpiCard>,
    val rows: List<DayBookLedgerRow>,
    val totalEntries: Int,
    val distinctParties: Int,
    val totalDebit: Double,
    val totalCredit: Double,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = true
    override val documentTitle: String = "DAY BOOK / ALL TRANSACTIONS"
    override val fileBaseName: String = "Day_Book_Report_${periodDisplay.replace(Regex("[^0-9A-Za-z_-]"), "_")}"
}

enum class PnlRowStyle {
    NORMAL,
    MUTED_ZERO_RED,
    BOLD_TOTAL,
    BOLD_GREEN,
    GREEN_TEXT,
    RED_TEXT,
    GOLD_HIGHLIGHT,
    MINT_HIGHLIGHT,
    PURPLE_HIGHLIGHT
}

data class PnlStatementRow(
    val particulars: String,
    val col2Text: String,
    val col3Text: String,
    val style: PnlRowStyle = PnlRowStyle.NORMAL
)

data class PnlStatementSection(
    val title: String,
    val col2Header: String = "AMOUNT (₹)",
    val col3Header: String = "%",
    val headerTone: ReportKpiTone,
    val rows: List<PnlStatementRow>
)

data class ProfitAndLossReportDoc(
    override val company: ReportCompanyHeader,
    val fyLabel: String,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedAt: String,
    val kpiRow1: List<ReportKpiCard>,
    val kpiRow2: List<ReportKpiCard>,
    val sections: List<PnlStatementSection>,
    val grossProfit: Double,
    val netProfit: Double,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "PROFIT & LOSS STATEMENT"
    override val fileBaseName: String = "Profit_And_Loss_Statement_${periodStartIso}_to_${periodEndIso}"
}

data class BillWiseProfitPdfRow(
    val index: Int,
    val dateIso: String,
    val invoiceNo: String,
    val customerName: String,
    val gstinLabel: String,
    val paymentType: String,
    val taxableSales: Double,
    val costOfGoods: Double,
    val profit: Double,
    val marginPct: Double,
    val status: String
)

data class BillWiseProfitReportDoc(
    override val company: ReportCompanyHeader,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedAt: String,
    val filterPeriodLabel: String,
    val kpiRow1: List<ReportKpiCard>,
    val kpiRow2: List<ReportKpiCard>,
    val rows: List<BillWiseProfitPdfRow>,
    val totalTaxableSales: Double,
    val totalCostOfGoods: Double,
    val totalProfit: Double,
    val avgMarginPct: Double,
    val footerLeft: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = true
    override val documentTitle: String = "BILL WISE PROFIT REPORT"
    override val fileBaseName: String = "Bill_Wise_Profit_${periodStartIso}_to_${periodEndIso}"
}

data class BalanceSheetLineItem(
    val title: String,
    val subtitle: String,
    val amount: Double,
    val subItems: List<Pair<String, Double>> = emptyList()
)

data class BalanceSheetReportDoc(
    override val company: ReportCompanyHeader,
    val asOfDateIso: String,
    val generatedAt: String,
    val kpiCards: List<ReportKpiCard>,
    val varianceAmount: Double,
    val liabilitiesItems: List<BalanceSheetLineItem>,
    val totalLiabilitiesAndEquity: Double,
    val assetItems: List<BalanceSheetLineItem>,
    val totalAssets: Double,
    val scheduleACreditors: List<Pair<String, Double>>,
    val scheduleBDebtors: List<Pair<String, Double>>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "BALANCE SHEET STATEMENT"
    override val fileBaseName: String = "Balance_Sheet_As_Of_$asOfDateIso"
}

data class GenericWindowsReportDoc(
    override val company: ReportCompanyHeader,
    val badgeTitle: String,
    val subtitle: String,
    val periodLabel: String,
    val generatedAt: String,
    val kpiCards: List<ReportKpiCard>,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerLeft: String,
    val footerRight: String,
    override val isLandscape: Boolean = headers.size >= 6,
    override val fileBaseName: String = badgeTitle.replace(Regex("[^A-Za-z0-9_-]"), "_")
) : WindowsTransactionReportDocument {
    override val documentTitle: String = badgeTitle
}

object TransactionReportPdfBuilder {

    internal fun formatNumberPlain(amount: Double): String {
        if (!amount.isFinite()) return "0.00"
        val paiseTotal = (abs(amount) * 100.0).roundToLong()
        val rupees = paiseTotal / 100L
        val paise = (paiseTotal % 100L).toInt()
        val intPart = formatIndianLong(rupees)
        val sign = if (amount < -0.004) "-" else ""
        return "$sign$intPart.${paise.toString().padStart(2, '0')}"
    }

    internal fun formatRsTight(amount: Double): String {
        if (!amount.isFinite()) return "₹0.00"
        val paiseTotal = (abs(amount) * 100.0).roundToLong()
        val rupees = paiseTotal / 100L
        val paise = (paiseTotal % 100L).toInt()
        val intPart = formatIndianLong(rupees)
        val sign = if (amount < -0.004) "₹-" else "₹"
        return "$sign$intPart.${paise.toString().padStart(2, '0')}"
    }

    internal fun formatRsNegBefore(amount: Double): String {
        if (!amount.isFinite()) return "₹0.00"
        val paiseTotal = (abs(amount) * 100.0).roundToLong()
        val rupees = paiseTotal / 100L
        val paise = (paiseTotal % 100L).toInt()
        val intPart = formatIndianLong(rupees)
        val sign = if (amount < -0.004) "-₹" else "₹"
        return "$sign$intPart.${paise.toString().padStart(2, '0')}"
    }

    internal fun formatRsSpaced(amount: Double): String {
        if (!amount.isFinite()) return "₹ 0.00"
        val paiseTotal = (abs(amount) * 100.0).roundToLong()
        val rupees = paiseTotal / 100L
        val paise = (paiseTotal % 100L).toInt()
        val intPart = formatIndianLong(rupees)
        val sign = if (amount < -0.004) "-₹ " else "₹ "
        return "$sign$intPart.${paise.toString().padStart(2, '0')}"
    }

    internal fun currentGeneratedTimestamp(now: Date = Date()): String {
        val sdf = SimpleDateFormat("dd MMM yyyy hh:mm a", Locale.US)
        return sdf.format(now).replace("AM", "am").replace("PM", "pm")
    }

    internal fun resolvePeriodIsoBounds(
        filter: ReportFilterState,
        nowCal: Calendar = Calendar.getInstance()
    ): Pair<String, String> = resolvePeriodIsoBounds(
        periodPreset = filter.periodPreset,
        nowCal = nowCal,
        customStartIso = filter.customStartIso,
        customEndIso = filter.customEndIso
    )

    internal fun resolvePeriodIsoBounds(
        periodPreset: String,
        nowCal: Calendar = Calendar.getInstance(),
        customStartIso: String = "",
        customEndIso: String = ""
    ): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val year = nowCal.get(Calendar.YEAR)
        val month = nowCal.get(Calendar.MONTH)
        val fyStart = if (month >= 3) year else year - 1
        val fyEnd = fyStart + 1
        return when (periodPreset) {
            "Custom Range", "Custom" -> {
                val fallbackStart = (nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                    .let { isoFmt.format(it.time) }
                val fallbackEnd = isoFmt.format(nowCal.time)
                val s = customStartIso.ifBlank { fallbackStart }
                val e = customEndIso.ifBlank { fallbackEnd }
                if (s <= e) s to e else e to s
            }
            "Today" -> {
                val d = isoFmt.format(nowCal.time)
                d to d
            }
            "Last Month", "Previous Month" -> {
                val start = (nowCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, -1)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val end = (start.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                isoFmt.format(start.time) to isoFmt.format(end.time)
            }
            "This Quarter", "Current Quarter" -> {
                val qStartMonth = (month / 3) * 3
                val start = (nowCal.clone() as Calendar).apply {
                    set(Calendar.MONTH, qStartMonth)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val end = (nowCal.clone() as Calendar).apply {
                    set(Calendar.MONTH, qStartMonth + 2)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                isoFmt.format(start.time) to isoFmt.format(end.time)
            }
            "Full Financial Year", "This Year", "All Time" -> {
                "$fyStart-04-01" to "$fyEnd-03-31"
            }
            else -> {
                val fyMatch = Regex("FY\\s*(\\d{4})").find(periodPreset)
                if (fyMatch != null) {
                    val parsedStart = fyMatch.groupValues[1].toIntOrNull() ?: fyStart
                    "$parsedStart-04-01" to "${parsedStart + 1}-03-31"
                } else {
                    val start = (nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                    val end = (nowCal.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    }
                    isoFmt.format(start.time) to isoFmt.format(end.time)
                }
            }
        }
    }

    private fun voucherGst(v: VoucherEntity): Double {
        val storedGst = v.cgst + v.sgst + v.igst + v.cessAmount
        if (storedGst > 0.004) return storedGst
        val rate = v.gstPercent.coerceAtLeast(0)
        return if (rate > 0) v.amount - (v.amount / (1.0 + rate / 100.0)) else 0.0
    }

    private fun voucherTaxable(v: VoucherEntity): Double {
        if (v.taxableValue > 0.004) return v.taxableValue
        return (v.amount - voucherGst(v)).coerceAtLeast(0.0)
    }

    private fun normalizeIso(voucher: VoucherEntity): String {
        val raw = voucher.isoDate.ifBlank { voucher.dateLabel }
        return DateAndSeriesUtils.toIsoDate(raw).ifBlank { raw }
    }

    fun buildSalesOrPurchaseDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        isPurchase: Boolean,
        generatedAt: String = currentGeneratedTimestamp()
    ): SalesPurchaseReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = resolvePeriodIsoBounds(filter)
        val rawRows = computeSalesOrPurchaseRows(uiState, filter, isPurchase)
            .sortedWith(compareBy<com.example.ui.screens.reports.SalesOrPurchaseRow>({ normalizeIso(it.voucher) }, { it.voucher.id }))

        val runningByParty = linkedMapOf<String, Double>()
        val ledgerRows = rawRows.map { r ->
            val key = r.partyName.trim().lowercase(Locale.US)
            val isReturn = r.noteAdjustment > 0.004 && r.billedAmount <= 0.004
            val prev = runningByParty[key] ?: 0.0
            val next = (prev + r.billedAmount - r.noteAdjustment - r.paidAmount).coerceAtLeast(0.0)
            runningByParty[key] = next
            val txLabel = when {
                isPurchase && isReturn -> "Debit Note"
                isPurchase -> "Purchase Bill"
                isReturn -> "Credit Note"
                else -> "Invoice"
            }
            SalesPurchaseLedgerRow(
                dateIso = normalizeIso(r.voucher),
                docNo = r.docNumber,
                partyName = r.partyName,
                txLabel = txLabel,
                isReturn = isReturn,
                primaryAmount = r.billedAmount,
                noteAmount = r.noteAdjustment,
                paidAmount = r.paidAmount,
                runningBalance = next
            )
        }

        val primaryRows = rawRows.filter { it.billedAmount > 0.004 }
        val returnRows = rawRows.filter { it.noteAdjustment > 0.004 }
        val grossAmount = roundReportMoney(primaryRows.sumOf { it.billedAmount })
        val returnAmount = roundReportMoney(returnRows.sumOf { it.noteAdjustment })
        val netAmount = roundReportMoney(grossAmount - returnAmount)
        val totalPaid = roundReportMoney(rawRows.sumOf { it.paidAmount })
        val grandTotalBalance = roundReportMoney(runningByParty.values.sum())
        val distinctParties = runningByParty.size

        val grossTaxable = roundReportMoney(primaryRows.sumOf { voucherTaxable(it.voucher) })
        val returnTaxable = roundReportMoney(returnRows.sumOf { voucherTaxable(it.voucher) })
        val netTaxable = roundReportMoney(grossTaxable - returnTaxable)
        val grossGst = roundReportMoney(primaryRows.sumOf { voucherGst(it.voucher) })
        val returnGst = roundReportMoney(returnRows.sumOf { voucherGst(it.voucher) })
        val netGst = roundReportMoney(grossGst - returnGst)

        val partyRoleSingular = if (isPurchase) "Supplier" else "Customer"
        val partyRolePlural = if (isPurchase) "Suppliers" else "Customers"
        val partyRoleLower = partyRoleSingular.lowercase(Locale.US)
        val docWord = if (isPurchase) "Bills" else "Invoices"
        val countSuffix = if (distinctParties == 1) partyRoleSingular else partyRolePlural
        val partySummaryWord = if (distinctParties == 1) (if (isPurchase) "Supplier" else "Party") else (if (isPurchase) "Suppliers" else "Parties")

        val balanceRule =
            "Running balance is calculated separately for each $partyRoleLower; one $partyRoleLower's balance never carries over to another. " +
                "Grand Total Balance = final $partyRoleLower balances added once ($distinctParties $partySummaryWord: ${formatRsTight(grandTotalBalance)})."

        val kpiRow1 = if (isPurchase) {
            listOf(
                ReportKpiCard("GROSS PURCHASE", formatRsSpaced(grossAmount), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: PURCHASE RETURN (DEBIT NOTES)", formatRsSpaced(returnAmount), ReportKpiTone.ROSE),
                ReportKpiCard("NET PURCHASE", formatRsSpaced(netAmount), ReportKpiTone.EMERALD),
                ReportKpiCard("TOTAL SUPPLIER PAYMENTS", formatRsSpaced(totalPaid), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL BILLS", "${primaryRows.size}", ReportKpiTone.NEUTRAL),
                ReportKpiCard("OUTSTANDING BALANCE", formatRsSpaced(grandTotalBalance), ReportKpiTone.ROSE)
            )
        } else {
            listOf(
                ReportKpiCard("GROSS SALES", formatRsSpaced(grossAmount), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: SALES RETURN (CREDIT NOTES)", formatRsSpaced(returnAmount), ReportKpiTone.ROSE),
                ReportKpiCard("NET SALES", formatRsSpaced(netAmount), ReportKpiTone.EMERALD),
                ReportKpiCard("TOTAL CUSTOMER RECEIPTS", formatRsSpaced(totalPaid), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL INVOICES", "${primaryRows.size}", ReportKpiTone.NEUTRAL),
                ReportKpiCard("OUTSTANDING BALANCE", formatRsSpaced(grandTotalBalance), ReportKpiTone.ROSE)
            )
        }

        val kpiRow2 = if (isPurchase) {
            listOf(
                ReportKpiCard("GROSS TAXABLE PURCHASE", formatRsSpaced(grossTaxable), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: RETURN TAXABLE VALUE", formatRsSpaced(returnTaxable), ReportKpiTone.ROSE),
                ReportKpiCard("NET TAXABLE PURCHASE", formatRsSpaced(netTaxable), ReportKpiTone.EMERALD),
                ReportKpiCard("GROSS ELIGIBLE ITC", formatRsSpaced(grossGst), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: ITC REVERSED", formatRsSpaced(returnGst), ReportKpiTone.ROSE),
                ReportKpiCard("NET ELIGIBLE ITC", formatRsSpaced(netGst), ReportKpiTone.EMERALD)
            )
        } else {
            listOf(
                ReportKpiCard("GROSS TAXABLE SALES", formatRsSpaced(grossTaxable), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: RETURN TAXABLE VALUE", formatRsSpaced(returnTaxable), ReportKpiTone.ROSE),
                ReportKpiCard("NET TAXABLE SALES", formatRsSpaced(netTaxable), ReportKpiTone.EMERALD),
                ReportKpiCard("GROSS OUTPUT GST", formatRsSpaced(grossGst), ReportKpiTone.NEUTRAL),
                ReportKpiCard("LESS: GST REVERSED", formatRsSpaced(returnGst), ReportKpiTone.ROSE),
                ReportKpiCard("NET OUTPUT GST", formatRsSpaced(netGst), ReportKpiTone.EMERALD)
            )
        }

        val filterPairs = listOf(
            "Period:" to filter.periodPreset,
            (if (isPurchase) "Supplier:" else "Party:") to (if (filter.partyName == "All Parties") "All $partyRolePlural" else filter.partyName),
            "Party Group:" to (if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)) com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL else filter.partyGroup),
            "Transaction:" to (if (isPurchase) "Purchase Bill + Debit Note" else "Invoice + Credit Note"),
            "Payment Mode:" to (if (filter.paymentMode == "All Modes") "All" else filter.paymentMode),
            "Status:" to (if (filter.paymentStatus == "All Status") "All" else filter.paymentStatus)
        )

        return SalesPurchaseReportDoc(
            company = company,
            isPurchase = isPurchase,
            badgeTitle = if (isPurchase) "PURCHASE REPORT (TRANSACTION-WISE)" else "SALES REPORT (TRANSACTION-WISE)",
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedAt = generatedAt,
            filterSummaryPairs = filterPairs,
            totalTransactionsLabel = "${ledgerRows.size} ($distinctParties $countSuffix)",
            rows = ledgerRows,
            primaryDocCount = primaryRows.size,
            distinctPartyCount = distinctParties,
            grandTotalPrimary = grossAmount,
            grandTotalNote = returnAmount,
            grandTotalPaid = totalPaid,
            grandTotalBalance = grandTotalBalance,
            balanceRuleText = balanceRule,
            kpiRow1 = kpiRow1,
            kpiRow2 = kpiRow2,
            footerLeft = "BUILDXGST GST Billing & Accounting ERP • Authoritative Transaction-Wise ${if (isPurchase) "Purchase" else "Sales"} Report",
            footerRight = "Generated On $generatedAt"
        )
    }

    fun buildDayBookDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = currentGeneratedTimestamp()
    ): DayBookReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = resolvePeriodIsoBounds(filter)
        val rawRows = computeDayBookRows(uiState, filter)
            .map { r ->
                DayBookLedgerRow(
                    dateIso = DateAndSeriesUtils.toIsoDate(r.dateLabel).ifBlank { r.dateLabel },
                    typeBadge = r.badgeType,
                    refNo = r.docNumber,
                    partyName = r.partyName,
                    debit = r.debitAmount,
                    credit = r.creditAmount
                )
            }
            .sortedWith(compareBy<DayBookLedgerRow>({ it.dateIso }, { it.refNo }))

        val totalDebit = rawRows.sumOf { it.debit }
        val totalCredit = rawRows.sumOf { it.credit }
        val distinctParties = rawRows.map { it.partyName.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.distinct().size
        val partySuffix = if (distinctParties == 1) "Party" else "Parties"

        return DayBookReportDoc(
            company = company,
            periodDisplay = "${filter.periodPreset} ($startIso to $endIso)",
            generatedAt = generatedAt,
            filterSummaryPairs = listOf(
                "Party Group:" to (if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)) com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL else filter.partyGroup),
                "Party:" to filter.partyName,
                "Transaction Type:" to (if (filter.txType == "All Types") "All Transactions" else filter.txType),
                "User:" to "All Users",
                "Total Records:" to "${rawRows.size}"
            ),
            kpiCards = listOf(
                ReportKpiCard("TOTAL ENTRIES", "${rawRows.size}", ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL DEBIT (₹)", formatRsTight(totalDebit), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL CREDIT (₹)", formatRsTight(totalCredit), ReportKpiTone.NEUTRAL),
                ReportKpiCard("DISTINCT PARTIES", "$distinctParties $partySuffix", ReportKpiTone.NEUTRAL)
            ),
            rows = rawRows,
            totalEntries = rawRows.size,
            distinctParties = distinctParties,
            totalDebit = totalDebit,
            totalCredit = totalCredit,
            footerLeft = "${company.name} — Authoritative Day Book Register",
            footerRight = "Total Entries: ${rawRows.size} | Total Debit: ${formatRsTight(totalDebit)} | Total Credit: ${formatRsTight(totalCredit)}"
        )
    }

    fun buildProfitAndLossDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = currentGeneratedTimestamp()
    ): ProfitAndLossReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = resolvePeriodIsoBounds(filter)
        val m = computePnlMetrics(uiState, filter)

        val scopedVouchers = uiState.vouchers.filter {
            isValidReportVoucher(it) && matchesPeriod(it.isoDate.ifBlank { it.dateLabel }, filter)
        }
        val saleVouchers = scopedVouchers.filter { it.voucherType == VoucherType.SALE }
        val creditNotes = scopedVouchers.filter { it.voucherType == VoucherType.CREDIT_NOTE }
        val purchaseVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PURCHASE }
        val debitNotes = scopedVouchers.filter { it.voucherType == VoucherType.DEBIT_NOTE }
        val payInVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PAY_IN }
        val payOutVouchers = scopedVouchers.filter { it.voucherType == VoucherType.PAY_OUT }

        val grossSalesInclGst = roundReportMoney(saleVouchers.sumOf { it.amount })
        val salesReturnInclGst = roundReportMoney(creditNotes.sumOf { it.amount })
        val netSalesInclGst = roundReportMoney(grossSalesInclGst - salesReturnInclGst)
        val grossSalesTaxable = m.grossSales
        val returnSalesTaxable = m.salesReturn
        val netSalesTaxable = m.netSales

        val grossPurchaseInclGst = roundReportMoney(purchaseVouchers.sumOf { it.amount })
        val purchaseReturnInclGst = roundReportMoney(debitNotes.sumOf { it.amount })
        val netPurchaseInclGst = roundReportMoney(grossPurchaseInclGst - purchaseReturnInclGst)
        val grossPurchaseTaxable = m.grossPurchases
        val returnPurchaseTaxable = m.purchaseReturn
        val netPurchaseTaxable = m.netPurchases

        val grossInputGst = roundReportMoney(purchaseVouchers.sumOf { voucherGst(it) })
        val reversedInputGst = roundReportMoney(debitNotes.sumOf { voucherGst(it) })
        val netEligibleItc = m.inputGst
        val grossOutputGst = roundReportMoney(saleVouchers.sumOf { voucherGst(it) })
        val reversedOutputGst = roundReportMoney(creditNotes.sumOf { voucherGst(it) })
        val netOutputGst = m.outputGst
        val netTaxEffect = roundReportMoney(netOutputGst - netEligibleItc)
        val eligibleItcBalance = roundReportMoney(netEligibleItc - netOutputGst)

        val paymentInDiscount = roundReportMoney((payInVouchers.sumOf { it.discountAmount } + saleVouchers.sumOf { it.loyaltyDiscount } - payOutVouchers.sumOf { it.discountAmount }).coerceAtLeast(0.0))
        val otherDirectExpenses = roundReportMoney((m.totalDirectExpenses - paymentInDiscount).coerceAtLeast(0.0))

        val cogs = roundReportMoney((m.openingStock + netPurchaseTaxable - m.closingStock).coerceAtLeast(0.0))
        val grossProfitPct = if (abs(netSalesTaxable) > 0.004) (m.grossProfit / netSalesTaxable) * 100.0 else 0.0
        val netProfitPct = if (abs(netSalesTaxable) > 0.004) (m.netProfit / netSalesTaxable) * 100.0 else 0.0
        val totalProfit = m.netProfit.coerceAtLeast(0.0)
        val totalLoss = abs(m.netProfit.coerceAtMost(0.0))

        val valuationTag = when {
            m.valuationMethodUsed.contains("Weighted", true) -> "Weighted Avg"
            m.valuationMethodUsed.contains("LIFO", true) -> "LIFO"
            else -> "FIFO"
        }

        val kpiRow1 = listOf(
            ReportKpiCard("GROSS PROFIT / LOSS", formatRsTight(m.grossProfit), if (m.grossProfit < 0.0) ReportKpiTone.ROSE else ReportKpiTone.EMERALD),
            ReportKpiCard("TOTAL PROFIT", formatRsTight(totalProfit), ReportKpiTone.EMERALD),
            ReportKpiCard("TOTAL LOSS", formatRsTight(totalLoss), ReportKpiTone.ROSE),
            ReportKpiCard("NET RESULT", formatRsTight(m.netProfit), if (m.netProfit < 0.0) ReportKpiTone.ROSE else ReportKpiTone.EMERALD)
        )
        val kpiRow2 = listOf(
            ReportKpiCard("NET PROFIT / LOSS", formatRsTight(m.netProfit), ReportKpiTone.PURPLE),
            ReportKpiCard("PROFIT MARGIN", String.format(Locale.US, "%.1f%%", netProfitPct), ReportKpiTone.NAVY),
            ReportKpiCard("PROFIT / LOSS RATIO", String.format(Locale.US, "%.1f%%", netProfitPct), ReportKpiTone.NEUTRAL),
            ReportKpiCard("CLOSING STOCK VALUE", formatRsTight(m.closingStock), ReportKpiTone.SKY)
        )

        val salesSection = PnlStatementSection(
            title = "1. SALES",
            headerTone = ReportKpiTone.EMERALD,
            rows = listOf(
                PnlStatementRow("Sale FA (+)", formatRsTight(0.0), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Sale (+)", formatRsTight(grossSalesTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Gross Sales (Including GST)", formatRsTight(grossSalesInclGst), "100.00%", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Sales Return", formatRsTight(salesReturnInclGst), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Credit Note / Sales Return (-)", formatRsTight(returnSalesTaxable), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Net Sales (Including GST)", formatRsTight(netSalesInclGst), "100.00%", PnlRowStyle.BOLD_GREEN),
                PnlStatementRow("Gross Taxable Sales", formatRsTight(grossSalesTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Return Taxable Value", formatRsTight(returnSalesTaxable), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Net Taxable Sales", formatRsTight(netSalesTaxable), "-", PnlRowStyle.BOLD_GREEN)
            )
        )

        val purchaseSection = PnlStatementSection(
            title = "2. PURCHASE",
            headerTone = ReportKpiTone.ROSE,
            rows = listOf(
                PnlStatementRow("Purchase (-)", formatRsTight(grossPurchaseTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Purchase FA (-)", formatRsTight(0.0), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Gross Purchase (Including GST)", formatRsTight(grossPurchaseInclGst), "100.00%", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Purchase Return", formatRsTight(purchaseReturnInclGst), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Net Purchase (Including GST)", formatRsTight(netPurchaseInclGst), "100.00%", PnlRowStyle.BOLD_GREEN),
                PnlStatementRow("Gross Taxable Purchase", formatRsTight(grossPurchaseTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Return Taxable Value", formatRsTight(returnPurchaseTaxable), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Debit Note / Purchase Return (+)", formatRsTight(returnPurchaseTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Net Taxable Purchase", formatRsTight(netPurchaseTaxable), "-", PnlRowStyle.BOLD_GREEN),
                PnlStatementRow("Net Purchases", formatRsTight(netPurchaseTaxable), "-", PnlRowStyle.GREEN_TEXT)
            )
        )

        val directExpSection = PnlStatementSection(
            title = "3. DIRECT EXPENSES",
            headerTone = ReportKpiTone.SKY,
            rows = listOf(
                PnlStatementRow("Other Direct Expenses (-)", formatRsTight(otherDirectExpenses), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Payment-In Discount (-)", formatRsTight(paymentInDiscount), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Total Direct Expenses", formatRsTight(m.totalDirectExpenses), "-", PnlRowStyle.BOLD_TOTAL)
            )
        )

        val taxSection = PnlStatementSection(
            title = "4. TAX",
            headerTone = ReportKpiTone.AMBER,
            rows = listOf(
                PnlStatementRow("Gross Input GST", formatRsTight(grossInputGst), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: GST Reversed on Purchase Returns", formatRsTight(reversedInputGst), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("Net Eligible ITC", formatRsTight(netEligibleItc), "-", PnlRowStyle.BOLD_GREEN),
                PnlStatementRow("Gross Output GST", formatRsTight(grossOutputGst), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: GST Reversed on Sales Returns", formatRsTight(reversedOutputGst), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow("GST Receivable (+)", formatRsTight(netEligibleItc), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("GST Payable (-)", formatRsTight(netOutputGst), "-", PnlRowStyle.RED_TEXT),
                PnlStatementRow("Net Output GST", formatRsTight(netOutputGst), "-", PnlRowStyle.BOLD_GREEN),
                PnlStatementRow("Net Tax Effect", formatRsTight(netTaxEffect), "-", PnlRowStyle.GOLD_HIGHLIGHT),
                PnlStatementRow("Eligible ITC Balance / Net GST Position", formatRsTight(eligibleItcBalance), "-", PnlRowStyle.GOLD_HIGHLIGHT)
            )
        )

        val stockSection = PnlStatementSection(
            title = "5. STOCK / STOCK MOVEMENT",
            col2Header = "QUANTITY",
            col3Header = "VALUE (₹)",
            headerTone = ReportKpiTone.SKY,
            rows = listOf(
                PnlStatementRow("Opening Stock (-)", "-", formatRsTight(m.openingStock), PnlRowStyle.NORMAL),
                PnlStatementRow("Opening Stock FA (-)", "-", formatRsTight(0.0), PnlRowStyle.NORMAL),
                PnlStatementRow("Add: Purchases", "-", formatRsTight(grossPurchaseTaxable), PnlRowStyle.GREEN_TEXT),
                PnlStatementRow("Less: Purchase Returns", "-", formatRsTight(returnPurchaseTaxable), PnlRowStyle.RED_TEXT),
                PnlStatementRow("Less: Sales", "-", formatRsTight(grossSalesTaxable), PnlRowStyle.RED_TEXT),
                PnlStatementRow("Add: Sales Returns", "-", formatRsTight(returnSalesTaxable), PnlRowStyle.GREEN_TEXT),
                PnlStatementRow("Closing Stock FA (+)", "-", formatRsTight(0.0), PnlRowStyle.NORMAL),
                PnlStatementRow("Net Stock Effect", "-", formatRsTight(m.netStockImpact), PnlRowStyle.NORMAL),
                PnlStatementRow("Closing Stock (+)", "-", formatRsTight(m.closingStock), PnlRowStyle.BOLD_TOTAL)
            )
        )

        val pnlCalcSection = PnlStatementSection(
            title = "5. PROFIT & LOSS CALCULATION",
            headerTone = ReportKpiTone.NEUTRAL,
            rows = listOf(
                PnlStatementRow("Net Taxable Sales", formatRsTight(netSalesTaxable), "100.00%", PnlRowStyle.NORMAL),
                PnlStatementRow("Opening Stock Cost", formatRsTight(m.openingStock), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Add: Net Purchase Cost", formatRsTight(netPurchaseTaxable), "-", PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Closing Stock ($valuationTag)", formatRsTight(m.closingStock), "-", PnlRowStyle.RED_TEXT),
                PnlStatementRow("Cost of Goods Sold (COGS)", formatRsTight(cogs), "-", PnlRowStyle.BOLD_TOTAL),
                PnlStatementRow(
                    "Gross Profit / Loss",
                    formatRsTight(m.grossProfit),
                    String.format(Locale.US, "%.2f%%", grossProfitPct),
                    PnlRowStyle.MINT_HIGHLIGHT
                ),
                PnlStatementRow("Add: Other / Indirect Income (+)", formatRsTight(m.otherIncome), "-", if (m.otherIncome > 0.004) PnlRowStyle.GREEN_TEXT else PnlRowStyle.NORMAL),
                PnlStatementRow("Less: Direct & Operating Expenses", formatRsTight(m.totalDirectExpenses), "-", PnlRowStyle.MUTED_ZERO_RED),
                PnlStatementRow(
                    "Net Profit / Loss",
                    formatRsTight(m.netProfit),
                    String.format(Locale.US, "%.2f%%", netProfitPct),
                    PnlRowStyle.PURPLE_HIGHLIGHT
                )
            )
        )

        return ProfitAndLossReportDoc(
            company = company,
            fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedAt = generatedAt,
            kpiRow1 = kpiRow1,
            kpiRow2 = kpiRow2,
            sections = listOf(salesSection, purchaseSection, directExpSection, taxSection, stockSection, pnlCalcSection),
            grossProfit = m.grossProfit,
            netProfit = m.netProfit,
            footerLeft = "${company.name} — Authoritative Profit & Loss Financial Statement",
            footerRight = "Gross Profit: ${formatRsTight(m.grossProfit)} | Net Profit: ${formatRsTight(m.netProfit)}"
        )
    }

    fun buildBillWiseProfitDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = currentGeneratedTimestamp()
    ): BillWiseProfitReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = resolvePeriodIsoBounds(filter)
        val computed = computeBillWiseProfitRows(uiState, filter)
            .sortedWith(compareBy<com.example.ui.screens.reports.BillWiseProfitRow>({ DateAndSeriesUtils.toIsoDate(it.dateLabel) }, { it.docNumber }))

        val rows = computed.mapIndexed { idx, r ->
            val shortGstin = if (r.partyGstin.startsWith("URP", true) || r.partyGstin.isBlank()) "URP" else r.partyGstin
            BillWiseProfitPdfRow(
                index = idx + 1,
                dateIso = DateAndSeriesUtils.toIsoDate(r.dateLabel).ifBlank { r.dateLabel },
                invoiceNo = r.docNumber,
                customerName = r.partyName,
                gstinLabel = "GSTIN: $shortGstin",
                paymentType = r.mode,
                taxableSales = r.taxableSales,
                costOfGoods = r.costOfGoods,
                profit = r.profitAmount,
                marginPct = r.marginPercent,
                status = r.status.uppercase(Locale.US)
            )
        }

        val totalBills = rows.size
        val profitableBills = rows.count { it.profit > 0.0 }
        val totalTaxable = rows.sumOf { it.taxableSales }
        val totalCogs = rows.sumOf { it.costOfGoods }
        val totalProfit = rows.sumOf { it.profit }
        val totalInvoiceValue = computed.sumOf { it.invoiceValue }
        val avgMargin = if (totalTaxable > 0.004) (totalProfit / totalTaxable) * 100.0 else 0.0
        val maxProfit = rows.maxOfOrNull { it.profit } ?: 0.0

        return BillWiseProfitReportDoc(
            company = company,
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedAt = generatedAt,
            filterPeriodLabel = filter.periodPreset,
            kpiRow1 = listOf(
                ReportKpiCard("TOTAL BILLS", "$totalBills", ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL TAXABLE SALES", formatRsTight(totalTaxable), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL COST OF GOODS", formatRsTight(totalCogs), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL BILL PROFIT", formatRsTight(totalProfit), if (totalProfit < 0.0) ReportKpiTone.ROSE else ReportKpiTone.SKY)
            ),
            kpiRow2 = listOf(
                ReportKpiCard("AVG PROFIT MARGIN", String.format(Locale.US, "%.2f%%", avgMargin), ReportKpiTone.NEUTRAL),
                ReportKpiCard("TOTAL INVOICE VALUE", formatRsTight(totalInvoiceValue), ReportKpiTone.NEUTRAL),
                ReportKpiCard("PROFITABLE BILLS", "$profitableBills / $totalBills", ReportKpiTone.NEUTRAL),
                ReportKpiCard("MAX BILL PROFIT", formatRsTight(maxProfit), if (maxProfit < 0.0) ReportKpiTone.ROSE else ReportKpiTone.SKY)
            ),
            rows = rows,
            totalTaxableSales = totalTaxable,
            totalCostOfGoods = totalCogs,
            totalProfit = totalProfit,
            avgMarginPct = avgMargin,
            footerLeft = "BUILDXGST Billing & Accounting ERP • Bill Wise Profit Analysis"
        )
    }

    fun buildBalanceSheetDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = currentGeneratedTimestamp()
    ): BalanceSheetReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val asOfIso = filter.dateRangeSubtitle(isAsOfDate = true)
        val bs = computeBalanceSheetData(uiState, filter)

        val creditorParties = bs.creditorParties
            .filter { it.balance > 0.004 }
            .sortedByDescending { it.balance }
            .map { it.name to it.balance }

        val debtorParties = bs.debtorParties
            .filter { it.balance > 0.004 }
            .sortedByDescending { it.balance }
            .map { it.name to it.balance }

        val liabilities = buildList {
            add(
                BalanceSheetLineItem(
                    title = "Capital Account & Reserves",
                    subtitle = "Accumulated Trading Surplus / Net Profit",
                    amount = bs.capitalAndReserves
                )
            )
            add(
                BalanceSheetLineItem(
                    title = "Current Liabilities",
                    subtitle = "Sundry Creditors (Trade Payables for Purchases)",
                    amount = bs.sundryCreditors,
                    subItems = creditorParties
                )
            )
            add(
                BalanceSheetLineItem(
                    title = "Duties & Taxes / Statutory GST",
                    subtitle = "Output GST & Statutory Tax Liabilities",
                    amount = bs.outputGstPayable
                )
            )
            if (bs.bankOverdraft > 0.004) {
                add(
                    BalanceSheetLineItem(
                        title = "Bank Overdraft (OD Facility)",
                        subtitle = "Short-Term Bank Borrowings",
                        amount = bs.bankOverdraft
                    )
                )
            }
        }

        val assets = buildList {
            add(
                BalanceSheetLineItem(
                    title = "Cash & Bank Balances",
                    subtitle = "Liquid Funds in Cash Register & Accounts",
                    amount = bs.cashAndBankTotal
                )
            )
            add(
                BalanceSheetLineItem(
                    title = "Sundry Debtors (Receivables)",
                    subtitle = "Trade Outstanding from Customers / Parties",
                    amount = bs.sundryDebtors,
                    subItems = debtorParties
                )
            )
            if (bs.inputGstItc > 0.004) {
                add(
                    BalanceSheetLineItem(
                        title = "Input GST (Eligible ITC)",
                        subtitle = "Available Tax Credit from Purchases",
                        amount = bs.inputGstItc
                    )
                )
            }
            add(
                BalanceSheetLineItem(
                    title = "Closing Stock (Inventories)",
                    subtitle = "Valuation of Goods & Merchandise in Stock",
                    amount = bs.closingStock
                )
            )
        }

        val kpiCards = listOf(
            ReportKpiCard("TOTAL ASSETS", formatRsTight(bs.totalAssets), ReportKpiTone.NEUTRAL),
            ReportKpiCard("TOTAL LIABILITIES & EQUITY", formatRsTight(bs.totalLiabilitiesAndEquity), ReportKpiTone.NEUTRAL),
            ReportKpiCard("WORKING CAPITAL (CA - CL)", formatRsTight(bs.workingCapital), if (bs.workingCapital < 0.0) ReportKpiTone.ROSE else ReportKpiTone.EMERALD),
            ReportKpiCard("NET TRADING PROFIT / EQUITY", formatRsTight(bs.capitalAndReserves), if (bs.capitalAndReserves < 0.0) ReportKpiTone.ROSE else ReportKpiTone.EMERALD)
        )

        return BalanceSheetReportDoc(
            company = company,
            asOfDateIso = asOfIso,
            generatedAt = generatedAt,
            kpiCards = kpiCards,
            varianceAmount = bs.difference,
            liabilitiesItems = liabilities,
            totalLiabilitiesAndEquity = bs.totalLiabilitiesAndEquity,
            assetItems = assets,
            totalAssets = bs.totalAssets,
            scheduleACreditors = creditorParties,
            scheduleBDebtors = debtorParties,
            footerLeft = "BuildX GST Financial Accounting Engine • Statutory Double-Entry Balance Sheet",
            footerRight = "Report As Of: $asOfIso"
        )
    }

    fun buildGenericDoc(
        uiState: BuildXUiState,
        payload: ReportExportPayload,
        generatedAt: String = currentGeneratedTimestamp()
    ): GenericWindowsReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        return GenericWindowsReportDoc(
            company = company,
            badgeTitle = payload.title.uppercase(Locale.US),
            subtitle = payload.subtitle,
            periodLabel = payload.periodLabel,
            generatedAt = generatedAt,
            kpiCards = payload.kpiPairs.map { (k, v) ->
                ReportKpiCard(k.uppercase(Locale.US), v, ReportKpiTone.NEUTRAL)
            },
            headers = payload.headers,
            rows = payload.rows,
            footerLeft = payload.footerNote,
            footerRight = "Generated On $generatedAt",
            isLandscape = payload.headers.size >= 6,
            fileBaseName = "BuildX_${payload.title.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
        )
    }

    fun buildForReportType(
        reportType: TransactionReportType,
        uiState: BuildXUiState,
        filter: ReportFilterState,
        fallbackPayload: ReportExportPayload
    ): WindowsTransactionReportDocument = when (reportType) {
        TransactionReportType.SALES -> buildSalesOrPurchaseDoc(uiState, filter, isPurchase = false)
        TransactionReportType.PURCHASE -> buildSalesOrPurchaseDoc(uiState, filter, isPurchase = true)
        TransactionReportType.DAY_BOOK -> buildDayBookDoc(uiState, filter)
        TransactionReportType.PROFIT_AND_LOSS -> buildProfitAndLossDoc(uiState, filter)
        TransactionReportType.BILL_WISE_PROFIT -> buildBillWiseProfitDoc(uiState, filter)
        TransactionReportType.BALANCE_SHEET -> buildBalanceSheetDoc(uiState, filter)
        TransactionReportType.PARTY_STATEMENT -> PartyReportPdfBuilder.buildPartyStatementDoc(uiState, filter)
        TransactionReportType.PARTY_WISE_PNL -> PartyReportPdfBuilder.buildPartyWisePnlDoc(uiState, filter)
        TransactionReportType.PARTY_REPORT_BY_ITEM -> PartyReportPdfBuilder.buildPartyReportByItemDoc(uiState, filter)
        TransactionReportType.SALE_PURCHASE_BY_PARTY -> PartyReportPdfBuilder.buildSalePurchaseByPartyDoc(uiState, filter)
        TransactionReportType.SALE_PURCHASE_BY_GROUP -> PartyReportPdfBuilder.buildSalePurchaseByPartyGroupDoc(uiState, filter)
        else -> buildGenericDoc(uiState, fallbackPayload)
    }
}
