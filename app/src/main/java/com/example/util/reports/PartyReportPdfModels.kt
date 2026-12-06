package com.example.util.reports

import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.ui.screens.reports.ReportFilterState
import com.example.ui.screens.reports.computePartyReportByItemRows
import com.example.ui.screens.reports.computePartyStatementData
import com.example.ui.screens.reports.computePartyWisePnlRows
import com.example.ui.screens.reports.computeSalePurchaseByGroupRows
import com.example.ui.screens.reports.computeSalePurchaseByPartyRows
import com.example.ui.screens.reports.isValidReportVoucher
import com.example.ui.screens.reports.matchesPeriod
import com.example.ui.screens.reports.roundReportMoney
import com.example.util.ItemDisplaySanitizer
import com.example.viewmodel.BuildXUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// =============================================================================
// 1. PARTY STATEMENT (LEDGER) — A4 PORTRAIT
// =============================================================================

data class PartyStatementPdfRow(
    val dateIso: String,
    val typeBadge: String,
    val voucherNo: String,
    val creditNoteRef: String,
    val mode: String,
    val debit: Double,
    val credit: Double,
    val runningNet: Double
)

data class PartyStatementReportDoc(
    override val company: ReportCompanyHeader,
    val statusBadgeText: String,
    val statusTone: ReportKpiTone,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val generatedAt: String,
    val partyName: String,
    val partyAddress: String,
    val partyMobile: String,
    val partyGstin: String,
    val partyGroup: String,
    val openingNet: Double,
    val totalDebit: Double,
    val totalCredit: Double,
    val closingNet: Double,
    val rows: List<PartyStatementPdfRow>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Party Statement"
    override val fileBaseName: String =
        "Party_Statement_${sanitizeFilePart(partyName)}_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 2. PARTY WISE PROFIT & LOSS — A4 PORTRAIT
// =============================================================================

data class PartyPnlPdfRow(
    val partyName: String,
    val gstin: String,
    val phone: String,
    val partyGroup: String,
    val totalSales: Double,
    val cogs: Double,
    val grossProfit: Double,
    val marginPct: Double,
    val statusLabel: String,
    val statusTone: ReportKpiTone
)

data class PartyWisePnlReportDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val scopeFilePart: String,
    val generatedAt: String,
    val totalSalesTurnover: Double,
    val totalCogs: Double,
    val grossProfit: Double,
    val grossMarginPct: Double,
    val netProfit: Double,
    val rows: List<PartyPnlPdfRow>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Party wise Profit & Loss"
    override val fileBaseName: String =
        "Party_Profit_Loss_${sanitizeFilePart(scopeFilePart)}_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 3. PARTY REPORT BY ITEM — A4 LANDSCAPE
// =============================================================================

data class PartyItemPdfRow(
    val sl: Int,
    val partyName: String,
    val partyGroup: String,
    val itemName: String,
    val category: String,
    val unit: String,
    val itemCode: String,
    val hsnCode: String,
    val grossQty: Double,
    val returnQty: Double,
    val netQty: Double,
    val discount: Double,
    val grossSales: Double,
    val returnAmt: Double,
    val netSales: Double,
    val avgNetRate: Double
)

data class PartyReportByItemDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val partyFilterLabel: String,
    val generatedAt: String,
    val uniqueItemsCount: Int,
    val distinctPartiesCount: Int,
    val grossQty: Double,
    val returnQty: Double,
    val netQty: Double,
    val grossSales: Double,
    val totalDiscount: Double,
    val returnValue: Double,
    val netSales: Double,
    val avgNetRate: Double,
    val rows: List<PartyItemPdfRow>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = true
    override val documentTitle: String = "Party Report By Item"
    override val fileBaseName: String =
        "Party_Report_By_Item_${sanitizeFilePart(partyFilterLabel)}_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 4. SALE PURCHASE BY PARTY — A4 PORTRAIT
// =============================================================================

data class SalePurchasePartyPdfRow(
    val partyName: String,
    val gstin: String,
    val phone: String,
    val partyGroup: String,
    val totalSales: Double,
    val creditNote: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val debitNote: Double,
    val netPurchase: Double
)

data class SalePurchaseByPartyDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val partyScopeLabel: String,
    val groupScopeLabel: String,
    val generatedAt: String,
    val totalSales: Double,
    val totalCreditNotes: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val totalDebitNotes: Double,
    val netPurchase: Double,
    val rows: List<SalePurchasePartyPdfRow>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Sale Purchase By Party"
    override val fileBaseName: String =
        "Sale_Purchase_By_Party_${sanitizeFilePart(partyScopeLabel)}_${periodStartIso}_to_${periodEndIso}"
}

// =============================================================================
// 5. SALE PURCHASE BY PARTY GROUP — A4 PORTRAIT
// =============================================================================

data class SalePurchasePartyGroupPdfRow(
    val groupName: String,
    val totalSales: Double,
    val creditNote: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val debitNote: Double,
    val netPurchase: Double
)

data class SalePurchaseByPartyGroupDoc(
    override val company: ReportCompanyHeader,
    val periodPreset: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val groupScopeLabel: String,
    val groupFilePart: String,
    val generatedAt: String,
    val totalSales: Double,
    val creditNote: Double,
    val netSales: Double,
    val totalPurchase: Double,
    val debitNote: Double,
    val netPurchase: Double,
    val rows: List<SalePurchasePartyGroupPdfRow>,
    val footerLeft: String,
    val footerRight: String
) : WindowsTransactionReportDocument {
    override val isLandscape: Boolean = false
    override val documentTitle: String = "Sale Purchase By Party Group"
    override val fileBaseName: String =
        "Sale_Purchase_By_Party_Group_${sanitizeFilePart(groupFilePart)}_${periodStartIso}_to_${periodEndIso}"
}

private fun sanitizeFilePart(raw: String): String {
    return raw.trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .ifBlank { "All" }
        .take(48)
}

// =============================================================================
// BUILDERS FOR ALL 5 WINDOWS-PARITY PARTY REPORT PDFs
// =============================================================================

object PartyReportPdfBuilder {

    fun desktopTimestamp(now: Date = Date()): String =
        SimpleDateFormat("d/M/yyyy, h:mm:ss a", Locale.US).format(now)
            .replace("AM", "am")
            .replace("PM", "pm")

    fun buildPartyStatementDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = desktopTimestamp()
    ): PartyStatementReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(filter)
        val data = computePartyStatementData(uiState, filter)
        val party = data.party
        val partyName = party?.name?.trim()?.ifBlank { "No Party Selected" } ?: "No Party Selected"
        val partyAddress = party?.billingAddress?.trim().orEmpty()
            .ifBlank {
                listOfNotNull(
                    party?.area?.takeIf { it.isNotBlank() },
                    party?.state?.takeIf { it.isNotBlank() }
                ).joinToString(", ")
            }
            .ifBlank { "—" }
        val partyMobile = party?.phone?.trim().orEmpty().ifBlank { "—" }
        val partyGstin = party?.gstin?.trim().orEmpty().ifBlank { "URP" }
        val partyGroup = party?.partyGroup?.trim().orEmpty().ifBlank { "General" }

        val (statusText, statusTone) = when {
            data.closingNet > 0.004 -> "STATUS: NET RECEIVABLE" to ReportKpiTone.SKY
            data.closingNet < -0.004 -> "STATUS: NET PAYABLE" to ReportKpiTone.ROSE
            else -> "STATUS: SETTLED" to ReportKpiTone.EMERALD
        }

        val pdfRows = data.entries.map { entry ->
            val iso = DateAndSeriesUtils.toIsoDate(entry.dateLabel).ifBlank { entry.dateLabel }
            val isCn = entry.typeBadge.contains("CREDIT NOTE", ignoreCase = true)
            PartyStatementPdfRow(
                dateIso = iso,
                typeBadge = entry.typeBadge.uppercase(Locale.US),
                voucherNo = if (isCn) "-" else entry.docNumber,
                creditNoteRef = if (isCn) entry.docNumber else "-",
                mode = entry.modeLabel.uppercase(Locale.US).ifBlank { "CREDIT" },
                debit = entry.debitAmount,
                credit = entry.creditAmount,
                runningNet = entry.runningNet
            )
        }

        return PartyStatementReportDoc(
            company = company,
            statusBadgeText = statusText,
            statusTone = statusTone,
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            generatedAt = generatedAt,
            partyName = partyName,
            partyAddress = partyAddress,
            partyMobile = partyMobile,
            partyGstin = partyGstin,
            partyGroup = partyGroup,
            openingNet = data.openingNet,
            totalDebit = data.totalDebit,
            totalCredit = data.totalCredit,
            closingNet = data.closingNet,
            rows = pdfRows,
            footerLeft = "Generated via buildXGST Desktop Accounting System",
            footerRight = "Generated On: $generatedAt"
        )
    }

    fun buildPartyWisePnlDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = desktopTimestamp()
    ): PartyWisePnlReportDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(filter)
        val rawRows = computePartyWisePnlRows(uiState, filter)
        val partyByName = uiState.parties
            .filter { !it.isDeleted }
            .associateBy { it.name.trim().lowercase(Locale.US) }

        val totalSales = roundReportMoney(rawRows.sumOf { it.turnover })
        val totalCogs = roundReportMoney(rawRows.sumOf { it.cogs })
        val grossProfit = roundReportMoney(rawRows.sumOf { it.grossProfit })
        val grossMargin = if (abs(totalSales) > 0.01) (grossProfit / totalSales) * 100.0 else 0.0

        // Allocate period indirect expenses proportionally so Net Profit reflects overheads accurately
        val voucherExpenses = uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                v.voucherType == VoucherType.PAY_OUT &&
                v.note.trim().startsWith("[EXPENSE]", ignoreCase = true) &&
                matchesPeriod(v.isoDate.ifBlank { v.dateLabel }, filter)
        }.sumOf { it.amount }
        val dedicatedExpenses = uiState.expenses.filter { e ->
            !e.isDeleted && matchesPeriod(e.isoDate, filter)
        }.sumOf { (it.amount - it.gstAmount).coerceAtLeast(0.0) }
        val periodExpenses = roundReportMoney(voucherExpenses + dedicatedExpenses)
        val allPeriodSales = uiState.vouchers.filter { v ->
            isValidReportVoucher(v) &&
                (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
                matchesPeriod(v.isoDate.ifBlank { v.dateLabel }, filter)
        }.sumOf { v ->
            val rate = v.gstPercent.coerceAtLeast(0)
            val taxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            if (v.voucherType == VoucherType.CREDIT_NOTE) -taxable else taxable
        }
        val share = if (allPeriodSales > 0.01) (totalSales / allPeriodSales).coerceIn(0.0, 1.0) else 0.0
        val netProfit = roundReportMoney(grossProfit - (periodExpenses * share))

        val pdfRows = rawRows.map { r ->
            val p = partyByName[r.partyName.trim().lowercase(Locale.US)]
            val (statusLabel, tone) = when {
                r.grossProfit < -0.004 -> "Loss" to ReportKpiTone.ROSE
                r.marginPct >= 15.0 -> "High Profit" to ReportKpiTone.EMERALD
                r.grossProfit > 0.004 -> "Profitable" to ReportKpiTone.EMERALD
                else -> "Break-Even" to ReportKpiTone.NEUTRAL
            }
            PartyPnlPdfRow(
                partyName = r.partyName,
                gstin = r.gstin.ifBlank { "URP" },
                phone = p?.phone?.trim().orEmpty(),
                partyGroup = r.partyGroup.ifBlank { "General" },
                totalSales = r.turnover,
                cogs = r.cogs,
                grossProfit = r.grossProfit,
                marginPct = r.marginPct,
                statusLabel = statusLabel,
                statusTone = tone
            )
        }

        val scopeFile = when {
            filter.partyName != "All Parties" -> filter.partyName
            !ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) -> filter.partyGroup
            else -> "All_Parties"
        }

        return PartyWisePnlReportDoc(
            company = company,
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            scopeFilePart = scopeFile,
            generatedAt = generatedAt,
            totalSalesTurnover = totalSales,
            totalCogs = totalCogs,
            grossProfit = grossProfit,
            grossMarginPct = grossMargin,
            netProfit = netProfit,
            rows = pdfRows,
            footerLeft = "Generated via buildXGST Desktop Accounting System",
            footerRight = "Generated On: $generatedAt"
        )
    }

    fun buildPartyReportByItemDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = desktopTimestamp()
    ): PartyReportByItemDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(filter)
        val rawRows = computePartyReportByItemRows(uiState, filter)

        val pdfRows = rawRows.map { r ->
            val cleanCode = ItemDisplaySanitizer.sanitizeDisplaySku(r.sku)
                ?.takeUnless { it.startsWith("SKU-", ignoreCase = true) }
                ?: "-"
            PartyItemPdfRow(
                sl = r.index,
                partyName = r.partyName,
                partyGroup = r.partyGroup.ifBlank { "General" },
                itemName = r.itemName,
                category = r.category.ifBlank { "General" },
                unit = r.unit.ifBlank { "PCS" },
                itemCode = cleanCode,
                hsnCode = r.hsn.ifBlank { "-" },
                grossQty = r.grossQty,
                returnQty = r.returnQty,
                netQty = r.netQty,
                discount = r.discountAmount,
                grossSales = r.grossSales,
                returnAmt = r.returnAmount,
                netSales = r.netSales,
                avgNetRate = r.avgNetRate
            )
        }

        val uniqueItems = pdfRows.map { it.itemName.trim().lowercase(Locale.US) }.distinct().size
        val distinctParties = pdfRows.map { it.partyName.trim().lowercase(Locale.US) }.distinct().size
        val grossQty = pdfRows.sumOf { it.grossQty }
        val returnQty = pdfRows.sumOf { it.returnQty }
        val netQty = pdfRows.sumOf { it.netQty }
        val grossSales = roundReportMoney(pdfRows.sumOf { it.grossSales })
        val totalDiscount = roundReportMoney(pdfRows.sumOf { it.discount })
        val returnValue = roundReportMoney(pdfRows.sumOf { it.returnAmt })
        val netSales = roundReportMoney(pdfRows.sumOf { it.netSales })
        val avgNetRate = if (netQty > 0.0001) roundReportMoney(netSales / netQty) else 0.0

        return PartyReportByItemDoc(
            company = company,
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            partyFilterLabel = filter.partyName.ifBlank { "All Parties" },
            generatedAt = generatedAt,
            uniqueItemsCount = uniqueItems,
            distinctPartiesCount = distinctParties,
            grossQty = grossQty,
            returnQty = returnQty,
            netQty = netQty,
            grossSales = grossSales,
            totalDiscount = totalDiscount,
            returnValue = returnValue,
            netSales = netSales,
            avgNetRate = avgNetRate,
            rows = pdfRows,
            footerLeft = "Generated via buildXGST Desktop Accounting System",
            footerRight = "Generated On: $generatedAt"
        )
    }

    fun buildSalePurchaseByPartyDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = desktopTimestamp()
    ): SalePurchaseByPartyDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(filter)
        val rawRows = computeSalePurchaseByPartyRows(uiState, filter)

        val pdfRows = rawRows.map { r ->
            SalePurchasePartyPdfRow(
                partyName = r.partyName,
                gstin = r.gstin.ifBlank { "URP" },
                phone = r.phone.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                partyGroup = r.partyGroup.ifBlank { "General" },
                totalSales = r.totalSales,
                creditNote = r.creditNote,
                netSales = r.netSales,
                totalPurchase = r.totalPurchase,
                debitNote = r.debitNote,
                netPurchase = r.netPurchase
            )
        }

        val groupScope = if (ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)) {
            ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
        } else {
            filter.partyGroup
        }

        return SalePurchaseByPartyDoc(
            company = company,
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            partyScopeLabel = filter.partyName.ifBlank { "All Parties" },
            groupScopeLabel = groupScope,
            generatedAt = generatedAt,
            totalSales = pdfRows.sumOf { it.totalSales },
            totalCreditNotes = pdfRows.sumOf { it.creditNote },
            netSales = pdfRows.sumOf { it.netSales },
            totalPurchase = pdfRows.sumOf { it.totalPurchase },
            totalDebitNotes = pdfRows.sumOf { it.debitNote },
            netPurchase = pdfRows.sumOf { it.netPurchase },
            rows = pdfRows,
            footerLeft = "Generated via buildXGST Accounting Suite",
            footerRight = "Generated On: $generatedAt"
        )
    }

    fun buildSalePurchaseByPartyGroupDoc(
        uiState: BuildXUiState,
        filter: ReportFilterState,
        generatedAt: String = desktopTimestamp()
    ): SalePurchaseByPartyGroupDoc {
        val company = ReportCompanyHeader.from(uiState.activeCompany)
        val (startIso, endIso) = TransactionReportPdfBuilder.resolvePeriodIsoBounds(filter)
        val rawRows = computeSalePurchaseByGroupRows(uiState, filter)

        val pdfRows = rawRows.map { r ->
            SalePurchasePartyGroupPdfRow(
                groupName = r.groupName.ifBlank { "General" },
                totalSales = r.totalSales,
                creditNote = r.creditNote,
                netSales = r.netSales,
                totalPurchase = r.totalPurchase,
                debitNote = r.debitNote,
                netPurchase = r.netPurchase
            )
        }

        val isAll = ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)
        val groupScopeLabel = if (isAll) {
            "${ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL} (Consolidated)"
        } else {
            filter.partyGroup
        }

        return SalePurchaseByPartyGroupDoc(
            company = company,
            periodPreset = filter.periodPreset,
            periodStartIso = startIso,
            periodEndIso = endIso,
            groupScopeLabel = groupScopeLabel,
            groupFilePart = if (isAll) "All_Party_Groups" else filter.partyGroup,
            generatedAt = generatedAt,
            totalSales = pdfRows.sumOf { it.totalSales },
            creditNote = pdfRows.sumOf { it.creditNote },
            netSales = pdfRows.sumOf { it.netSales },
            totalPurchase = pdfRows.sumOf { it.totalPurchase },
            debitNote = pdfRows.sumOf { it.debitNote },
            netPurchase = pdfRows.sumOf { it.netPurchase },
            rows = pdfRows,
            footerLeft = "Generated via buildXGST Desktop Accounting System",
            footerRight = "Generated On: $generatedAt"
        )
    }

    fun formatDrCrSigned(amount: Double): String {
        val suffix = if (amount >= -0.004) "Dr" else "Cr"
        return "${TransactionReportPdfBuilder.formatRsTight(abs(amount))} $suffix"
    }
}
