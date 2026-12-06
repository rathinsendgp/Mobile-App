package com.example.ui.screens.reports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// 1. TRIAL BALANCE REPORT
// ============================================================================

internal data class TrialBalanceAccount(
    val name: String,
    val subtitle: String,
    val groupKey: String, // REVENUE, EXPENSE, LIABILITY, ASSET
    val groupBadge: String, // REVENUE (CR), EXPENSE (DR), LIABILITY (CR), ASSET (DR)
    val debitAmount: Double,
    val creditAmount: Double
)

internal fun computeUnfilteredTrialBalanceAccounts(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<TrialBalanceAccount> {
    // Aggregate strictly from Room's double-entry journal_lines (non-voided, on/before period end) + opening balances
    data class AccSum(val group: String, var dr: Double = 0.0, var cr: Double = 0.0)
    val ledgerMap = linkedMapOf<String, AccSum>()

    fun post(name: String, group: String, dr: Double = 0.0, cr: Double = 0.0) {
        if (dr <= 0.004 && cr <= 0.004) return
        val entry = ledgerMap.getOrPut(name) { AccSum(group) }
        entry.dr += dr
        entry.cr += cr
    }

    // 1. Active party opening balances
    var openingCapitalNetCr = 0.0
    for (p in uiState.parties.filter { !it.isDeleted }) {
        if (p.openingBalance > 0.004) {
            if (p.openingBalanceType.equals("TO_PAY", ignoreCase = true)) {
                post("Sundry Creditors - ${p.name}", "LIABILITY", cr = p.openingBalance)
                openingCapitalNetCr -= p.openingBalance
            } else {
                post("Sundry Debtors - ${p.name}", "ASSET", dr = p.openingBalance)
                openingCapitalNetCr += p.openingBalance
            }
        }
    }

    // 2. Bank account opening balances (prefer synced Room BankAccountEntity, fallback to local company profile)
    if (uiState.bankAccounts.isNotEmpty()) {
        for (b in uiState.bankAccounts.filter { !it.isDeleted && it.isActive }) {
            if (b.openingBalance > 0.004) {
                post("Bank Account", "ASSET", dr = b.openingBalance)
                openingCapitalNetCr += b.openingBalance
            }
        }
    } else {
        for (b in uiState.activeCompany.bankAccounts) {
            if (b.openingBalance > 0.004) {
                post("Bank Account", "ASSET", dr = b.openingBalance)
                openingCapitalNetCr += b.openingBalance
            }
        }
    }

    // 3. Active opening inventory
    val openingInventoryVal = uiState.stockItems
        .filter { !it.isDeleted && it.trackInventory && !it.isService }
        .sumOf { it.openingStock.coerceAtLeast(0.0) * (if (it.purchasePrice > 0.0) it.purchasePrice else it.salePrice) }
    if (openingInventoryVal > 0.004) {
        post("Opening Inventory", "ASSET", dr = openingInventoryVal)
        openingCapitalNetCr += openingInventoryVal
    }

    if (abs(openingCapitalNetCr) > 0.004) {
        if (openingCapitalNetCr > 0.0) {
            post("Owner's Capital / Opening Equity", "LIABILITY", cr = openingCapitalNetCr)
        } else {
            post("Owner's Capital / Opening Equity", "LIABILITY", dr = abs(openingCapitalNetCr))
        }
    }

    // 4. Double-entry Journal Lines from Room (exclude voided journals and journals after period end)
    val jvById = uiState.journalVouchers.associateBy { it.id }
    for (jl in uiState.journalLines) {
        val jv = jvById[jl.journalVoucherId]
        if (jv != null) {
            if (jv.isVoided) continue
            if (!isOnOrBeforePeriodEnd(jv.isoDate, filter.periodPreset, filter.customStartIso, filter.customEndIso)) {
                continue
            }
        }
        val mappedGroup = when (jl.accountGroup.uppercase(Locale.US)) {
            "INCOME", "REVENUE" -> "REVENUE"
            "EXPENSE" -> "EXPENSE"
            "LIABILITY", "EQUITY" -> "LIABILITY"
            else -> "ASSET"
        }
        post(jl.accountName, mappedGroup, dr = jl.debit, cr = jl.credit)
    }

    // Roll up Sundry Debtors & Sundry Creditors into clean statutory control heads while preserving exact Dr/Cr balance
    val consolidated = linkedMapOf<String, AccSum>()
    for ((rawName, sum) in ledgerMap) {
        val targetName = when {
            rawName.startsWith("Sundry Debtors -") -> "Sundry Debtors (Receivables)"
            rawName.startsWith("Sundry Creditors -") -> "Sundry Creditors (Payables)"
            else -> rawName
        }
        val bucket = consolidated.getOrPut(targetName) { AccSum(sum.group) }
        bucket.dr += sum.dr
        bucket.cr += sum.cr
    }

    return consolidated.mapNotNull { (name, sum) ->
        val net = roundReportMoney(sum.dr - sum.cr)
        if (abs(net) <= 0.004) return@mapNotNull null
        val drBal = if (net > 0.0) net else 0.0
        val crBal = if (net < 0.0) abs(net) else 0.0
        val badge = when (sum.group) {
            "REVENUE" -> "REVENUE (CR)"
            "EXPENSE" -> "EXPENSE (DR)"
            "LIABILITY" -> "LIABILITY (CR)"
            else -> "ASSET (DR)"
        }
        TrialBalanceAccount(
            name = name,
            subtitle = "Double-Entry General Ledger Control Account",
            groupKey = sum.group,
            groupBadge = badge,
            debitAmount = drBal,
            creditAmount = crBal
        )
    }
}

internal fun computeTrialBalanceAccounts(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<TrialBalanceAccount> {
    val allAccounts = computeUnfilteredTrialBalanceAccounts(uiState, filter)
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    return allAccounts.filter { acc ->
        (filter.txType == "All Types" || acc.groupKey.equals(filter.txType, true)) &&
            (q.isEmpty() ||
                acc.name.lowercase(Locale.getDefault()).contains(q) ||
                acc.groupBadge.lowercase(Locale.getDefault()).contains(q) ||
                acc.subtitle.lowercase(Locale.getDefault()).contains(q))
    }
}

internal fun buildTrialBalanceExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val accounts = computeTrialBalanceAccounts(uiState, filter)
    val allAccounts = computeUnfilteredTrialBalanceAccounts(uiState, filter)
    val totalDr = roundReportMoney(accounts.sumOf { it.debitAmount })
    val totalCr = roundReportMoney(accounts.sumOf { it.creditAmount })
    val fullDiff = roundReportMoney(abs(allAccounts.sumOf { it.debitAmount } - allAccounts.sumOf { it.creditAmount }))
    return ReportExportPayload(
        title = "Trial Balance Report",
        subtitle = "Double-Entry General Ledger Verification",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Total Accounts" to "${accounts.size}",
            "Total Debit (Dr)" to formatInrExact(totalDr),
            "Total Credit (Cr)" to formatInrExact(totalCr),
            "Book Difference" to formatInrExact(fullDiff)
        ),
        headers = listOf("Account Head", "Classification", "Debit (Dr)", "Credit (Cr)"),
        rows = accounts.map {
            listOf(
                it.name,
                it.groupBadge,
                if (it.debitAmount > 0.0) formatInrExact(it.debitAmount) else "—",
                if (it.creditAmount > 0.0) formatInrExact(it.creditAmount) else "—"
            )
        },
        footerNote = "Prepared under Indian Accounting Standards (AS) & GST Rules • BuildX GST"
    )
}

@Composable
internal fun TrialBalanceReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val allAccounts = remember(
        uiState.journalLines,
        uiState.journalVouchers,
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        uiState.bankAccounts,
        uiState.activeCompany,
        filter
    ) {
        computeUnfilteredTrialBalanceAccounts(uiState, filter)
    }
    val accounts = remember(allAccounts, filter.txType, filter.searchQuery) {
        val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
        allAccounts.filter { acc ->
            (filter.txType == "All Types" || acc.groupKey.equals(filter.txType, true)) &&
                (q.isEmpty() ||
                    acc.name.lowercase(Locale.getDefault()).contains(q) ||
                    acc.groupBadge.lowercase(Locale.getDefault()).contains(q) ||
                    acc.subtitle.lowercase(Locale.getDefault()).contains(q))
        }
    }
    val totalDr = roundReportMoney(accounts.sumOf { it.debitAmount })
    val totalCr = roundReportMoney(accounts.sumOf { it.creditAmount })
    val fullDiff = roundReportMoney(abs(allAccounts.sumOf { it.debitAmount } - allAccounts.sumOf { it.creditAmount }))
    val diff = fullDiff
    val isBalanced = fullDiff < 1.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4-col Trial Balance Summary
        ReportSummarySectionCard(
            title = "Trial Balance Summary",
            trailingBadge = if (isBalanced) "Balanced" else "Variance Detected",
            trailingBadgeBg = if (isBalanced) TxEmeraldSoft else TxAmberSoft,
            trailingBadgeText = if (isBalanced) TxEmeraldDark else TxAmberDark
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportKpiCell("Total Accounts", "${accounts.size}", Modifier.weight(1f))
                ReportKpiCell(
                    "Total Debit (Dr)",
                    formatInrCompactMetric(totalDr),
                    Modifier.weight(1f),
                    bgColor = TxSkyBg,
                    borderColor = TxSkyBorder,
                    labelColor = TxSkyDark,
                    valueColor = TxSkyDark
                )
                ReportKpiCell(
                    "Total Credit (Cr)",
                    formatInrCompactMetric(totalCr),
                    Modifier.weight(1f),
                    bgColor = TxEmeraldBg,
                    borderColor = TxEmeraldBorder,
                    labelColor = TxEmeraldDark,
                    valueColor = TxEmeraldDark
                )
                ReportKpiCell(
                    "Difference",
                    formatInrCompactMetric(diff),
                    Modifier.weight(1f),
                    bgColor = if (isBalanced) TxEmeraldBg else TxAmberBg,
                    borderColor = if (isBalanced) TxEmeraldBorder else TxAmberBorder,
                    labelColor = if (isBalanced) TxEmeraldDark else TxAmberDark,
                    valueColor = if (isBalanced) TxEmeraldDark else TxAmberDark
                )
            }
        }

        ReportRegisterSectionTitle(
            title = "Detailed Account Register",
            rightCaption = "${accounts.size} Ledger Heads"
        )

        if (accounts.isEmpty()) {
            ReportEmptyCard(
                title = "No account heads match filters",
                subtitle = "Reset account group filter or search term."
            )
        } else {
            accounts.forEach { acc ->
                val (badgeBg, badgeFg, badgeBorder) = when (acc.groupKey) {
                    "REVENUE" -> Triple(TxEmeraldSoft, TxEmeraldDark, TxEmeraldBorder)
                    "EXPENSE" -> Triple(TxRoseSoft, TxRoseDark, TxRoseBorder)
                    "LIABILITY" -> Triple(TxAmberSoft, TxAmberDark, TxAmberBorder)
                    else -> Triple(TxSkySoft, TxSkyDark, TxSkyBorder)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = acc.name,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = acc.subtitle,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            ReportPillTag(
                                text = acc.groupBadge,
                                bgColor = badgeBg,
                                textColor = badgeFg,
                                borderColor = badgeBorder
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReportMetricBox(
                                label = "Debit (Dr)",
                                value = if (acc.debitAmount > 0.0) formatInrExact(acc.debitAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (acc.debitAmount > 0.0) TxSkyDark else TxMutedLight,
                                bgColor = if (acc.debitAmount > 0.0) TxSkyBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Credit (Cr)",
                                value = if (acc.creditAmount > 0.0) formatInrExact(acc.creditAmount) else "—",
                                modifier = Modifier.weight(1f),
                                valueColor = if (acc.creditAmount > 0.0) TxEmeraldDark else TxMutedLight,
                                bgColor = if (acc.creditAmount > 0.0) TxEmeraldBg else TxSurfaceSoft
                            )
                        }
                    }
                }
            }

            // TOTAL (FILTERED PERIOD) Dual-Tile Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxInk,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TOTAL (FILTERED PERIOD)",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMutedLight
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "TOTAL DEBIT (DR)",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMutedLight
                            )
                            Text(
                                text = formatInrExact(totalDr),
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF38BDF8)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "TOTAL CREDIT (CR)",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxMutedLight
                            )
                            Text(
                                text = formatInrExact(totalCr),
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TxEmeraldAccent
                            )
                        }
                    }
                }
            }

            // Double-Entry Variance / Balanced Alert Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isBalanced) TxEmeraldBg else TxAmberBg,
                border = BorderStroke(1.dp, if (isBalanced) TxEmeraldBorder else TxAmberBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (isBalanced) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (isBalanced) TxEmeraldDark else TxAmberDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBalanced) "Double-Entry Trial Balance Tallied" else "Double-Entry Variance (${formatInrExact(diff)})",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBalanced) TxEmeraldDark else TxAmberDark
                        )
                        Text(
                            text = if (isBalanced) {
                                "Total Debits equal Total Credits across all posted ledger heads."
                            } else {
                                "Opening Capital, Sundry Creditors, or Inventory carry-forward accounts carry the remaining ${formatInrExact(diff)} balancing adjustment."
                            },
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxInkSub
                        )
                    }
                }
            }

            ReportEndFooter("Prepared per Indian Accounting Standards (AS) & GST Compliance • BuildX GST")
        }
    }
}

// ============================================================================
// 2. BALANCE SHEET REPORT
// ============================================================================

internal data class BalanceSheetData(
    val capitalAndReserves: Double,
    val sundryCreditors: Double,
    val outputGstPayable: Double,
    val bankOverdraft: Double,
    val totalLiabilitiesAndEquity: Double,
    val cashInHand: Double,
    val bankBalance: Double,
    val cashAndBankTotal: Double,
    val sundryDebtors: Double,
    val debtorParties: List<PartyEntity>,
    val inputGstItc: Double,
    val closingStock: Double,
    val supplierAdvances: Double,
    val totalAssets: Double,
    val currentAssets: Double,
    val currentLiabilities: Double,
    val workingCapital: Double,
    val difference: Double,
    val creditorPartiesCount: Int = 0,
    val creditorParties: List<PartyEntity> = emptyList(),
    val valuationMethodUsed: String = "FIFO"
)

internal fun computeBalanceSheetData(
    uiState: BuildXUiState,
    filter: ReportFilterState
): BalanceSheetData {
    // Balance Sheet is cumulative "as of" the selected period end date (ignoring search/flow view filters)
    val asOfRange = resolvePeriodIsoRange(filter.periodPreset, filter.customStartIso, filter.customEndIso)
    val asOfFilter = if (asOfRange != null) {
        ReportFilterState(
            periodPreset = "Custom Range",
            customStartIso = "1900-01-01",
            customEndIso = asOfRange.second,
            valuationMethod = filter.valuationMethod
        )
    } else {
        ReportFilterState(
            periodPreset = "All Time",
            valuationMethod = filter.valuationMethod
        )
    }
    val pnl = computePnlMetrics(uiState, asOfFilter)
    val cf = computeCashFlowSummary(uiState, asOfFilter)

    // Real Cash & Bank from cumulative cash-flow movements up to as-of date
    val rawCash = cf.cashIn - cf.cashOut
    val cashInHand = roundReportMoney(rawCash.coerceAtLeast(0.0))
    val rawBank = cf.openingBalance + cf.bankIn - cf.bankOut + (if (rawCash < 0.0) rawCash else 0.0)
    val bankBalance = roundReportMoney(rawBank.coerceAtLeast(0.0))
    val bankOverdraft = roundReportMoney(if (rawBank < 0.0) abs(rawBank) else 0.0)
    val cashAndBank = roundReportMoney(cashInHand + bankBalance)

    val activeParties = uiState.parties.filter { !it.isDeleted }
    val vouchersUpToAsOf = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            (asOfRange == null || isOnOrBeforePeriodEnd(v.isoDate.ifBlank { v.dateLabel }, "Custom Range", "1900-01-01", asOfRange.second))
    }
    val reconciledParties = com.example.domain.PartyOutstandingEngine.reconcileParties(
        parties = activeParties,
        vouchers = vouchersUpToAsOf
    )
    val debtorParties = reconciledParties.parties
        .filter { it.type == PartyType.RECEIVABLE && it.balance > 0.004 }
        .sortedByDescending { it.balance }
    val sundryDebtors = roundReportMoney(debtorParties.sumOf { it.balance })

    val creditorParties = reconciledParties.parties
        .filter { it.type == PartyType.PAYABLE && it.balance > 0.004 }
        .sortedByDescending { it.balance }
    val sundryCreditors = roundReportMoney(creditorParties.sumOf { it.balance })

    val inputGstItc = pnl.inputGst
    val outputGstPayable = pnl.outputGst
    val closingStock = pnl.closingStock
    val supplierAdvances = 0.0

    // Real Opening Capital + Cumulative Net Profit up to as-of date
    val openingDebtors = activeParties.filter { !it.openingBalanceType.equals("TO_PAY", true) }.sumOf { it.openingBalance }
    val openingCreditors = activeParties.filter { it.openingBalanceType.equals("TO_PAY", true) }.sumOf { it.openingBalance }
    val openingCapital = roundReportMoney(openingDebtors - openingCreditors + cf.openingBalance + pnl.openingStock)
    val totalAssets = roundReportMoney(cashAndBank + sundryDebtors + inputGstItc + closingStock + supplierAdvances)
    val currentAssets = totalAssets
    val currentLiabilities = roundReportMoney(sundryCreditors + outputGstPayable + bankOverdraft)
    val capitalAndReserves = roundReportMoney(openingCapital + pnl.netProfit)
    val totalLiabEq = roundReportMoney(capitalAndReserves + currentLiabilities)
    val workingCapital = roundReportMoney(currentAssets - currentLiabilities)
    val diff = roundReportMoney(totalAssets - totalLiabEq)

    return BalanceSheetData(
        capitalAndReserves = capitalAndReserves,
        sundryCreditors = sundryCreditors,
        outputGstPayable = outputGstPayable,
        bankOverdraft = bankOverdraft,
        totalLiabilitiesAndEquity = totalLiabEq,
        cashInHand = cashInHand,
        bankBalance = bankBalance,
        cashAndBankTotal = cashAndBank,
        sundryDebtors = sundryDebtors,
        debtorParties = debtorParties,
        inputGstItc = inputGstItc,
        closingStock = closingStock,
        supplierAdvances = supplierAdvances,
        totalAssets = totalAssets,
        currentAssets = currentAssets,
        currentLiabilities = currentLiabilities,
        workingCapital = workingCapital,
        difference = diff,
        creditorPartiesCount = creditorParties.size,
        creditorParties = creditorParties,
        valuationMethodUsed = pnl.valuationMethodUsed
    )
}

internal fun buildBalanceSheetExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val bs = computeBalanceSheetData(uiState, filter)
    return ReportExportPayload(
        title = "Balance Sheet",
        subtitle = "Schedule III Statement of Financial Position (${bs.valuationMethodUsed})",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "As of ${filter.dateRangeSubtitle(true)}",
        kpiPairs = listOf(
            "Total Assets" to formatInrExact(bs.totalAssets),
            "Liabilities & Equity" to formatInrExact(bs.totalLiabilitiesAndEquity),
            "Working Capital" to formatInrExact(bs.workingCapital),
            "Closing Stock" to formatInrExact(bs.closingStock)
        ),
        headers = listOf("Section", "Account Head", "Amount (INR)"),
        rows = listOf(
            listOf("LIABILITIES & EQUITY", "Capital Account & Reserves", formatInrExact(bs.capitalAndReserves)),
            listOf("LIABILITIES & EQUITY", "Sundry Creditors", formatInrExact(bs.sundryCreditors)),
            listOf("LIABILITIES & EQUITY", "Duties & Taxes (Output GST)", formatInrExact(bs.outputGstPayable)),
            listOf("LIABILITIES & EQUITY", "Bank Overdraft (OD Facility)", formatInrExact(bs.bankOverdraft)),
            listOf("TOTAL LIAB. & EQ.", "Total Liabilities & Equity", formatInrExact(bs.totalLiabilitiesAndEquity)),
            listOf("ASSETS", "Cash & Bank Balances", formatInrExact(bs.cashAndBankTotal)),
            listOf("ASSETS", "Sundry Debtors (Trade Receivables)", formatInrExact(bs.sundryDebtors)),
            listOf("ASSETS", "Input GST (Eligible ITC)", formatInrExact(bs.inputGstItc)),
            listOf("ASSETS", "Closing Stock (Inventory)", formatInrExact(bs.closingStock)),
            listOf("ASSETS", "Supplier Advances", formatInrExact(bs.supplierAdvances)),
            listOf("TOTAL ASSETS", "Total Assets", formatInrExact(bs.totalAssets))
        ),
        footerNote = "Schedule III & Indian AS Compliant Financial Statement • BuildX GST"
    )
}

@Composable
internal fun BalanceSheetReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState
) {
    val bs = remember(
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.bankAccounts,
        uiState.expenses,
        uiState.incomes,
        uiState.contraVouchers,
        uiState.activeCompany,
        uiState.activeFirmSettings,
        filter
    ) {
        computeBalanceSheetData(uiState, filter)
    }
    var cashBankExpanded by remember { mutableStateOf(false) }
    var debtorsExpanded by remember { mutableStateOf(true) }
    val isTallied = abs(bs.difference) < 1.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4-col x 2-row Balance Sheet Summary
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BALANCE SHEET SUMMARY",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isTallied) TxEmeraldBg else TxAmberBg,
                        border = BorderStroke(1.dp, if (isTallied) TxEmeraldBorder else TxAmberBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isTallied) TxEmerald else TxAmber)
                            )
                            Text(
                                text = "Diff: ${formatInrWhole(abs(bs.difference))}",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isTallied) TxEmeraldDark else TxAmberDark
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportKpiCell(
                            "Total Assets",
                            formatInrCompactMetric(bs.totalAssets),
                            Modifier.weight(1f),
                            bgColor = TxSkyBg,
                            borderColor = TxSkyBorder,
                            labelColor = TxSkyDark,
                            valueColor = TxSkyDark
                        )
                        ReportKpiCell(
                            "Liab. & Eq.",
                            formatInrCompactMetric(bs.totalLiabilitiesAndEquity),
                            Modifier.weight(1f),
                            bgColor = TxIndigoBg,
                            borderColor = TxIndigoBorder,
                            labelColor = TxIndigoDark,
                            valueColor = TxIndigoDark
                        )
                        ReportKpiCell("Current Ast.", formatInrCompactMetric(bs.currentAssets), Modifier.weight(1f))
                        ReportKpiCell("Current Liab.", formatInrCompactMetric(bs.currentLiabilities), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportKpiCell(
                            "Working Cap",
                            formatInrCompactMetric(bs.workingCapital),
                            Modifier.weight(1f),
                            bgColor = TxEmeraldBg,
                            borderColor = TxEmeraldBorder,
                            labelColor = TxEmeraldDark,
                            valueColor = TxEmeraldDark
                        )
                        ReportKpiCell("Capital & Net", formatInrCompactMetric(bs.capitalAndReserves), Modifier.weight(1f))
                        ReportKpiCell("Cash & Bank", formatInrCompactMetric(bs.cashAndBankTotal), Modifier.weight(1f))
                        ReportKpiCell("Closing Stk", formatInrCompactMetric(bs.closingStock), Modifier.weight(1f))
                    }
                }
            }
        }

        // SECTION 1: LIABILITIES & EQUITY
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportPillTag("SECTION 1", TxIndigoBg, TxIndigoDark, TxIndigoBorder)
                        Text(
                            text = "LIABILITIES & EQUITY",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    Text(
                        text = "Sources of Funds",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                BalanceSheetStaticRow("Capital Account & Reserves", "Proprietor equity & retained surplus", bs.capitalAndReserves)
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow("Sundry Creditors", "${bs.creditorPartiesCount} supplier payables", bs.sundryCreditors)
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow("Duties & Taxes (Output GST)", "Statutory tax payable ledger", bs.outputGstPayable)
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow("Bank Overdraft (OD Facility)", "Short-term bank borrowings", bs.bankOverdraft)

                // Total Liabilities & Equity bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TxIndigoBg)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Liabilities & Equity",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxIndigoDark
                    )
                    Text(
                        text = formatInrExact(bs.totalLiabilitiesAndEquity),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TxIndigoDark
                    )
                }
            }
        }

        // SECTION 2: ASSETS
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportPillTag("SECTION 2", TxSkyBg, TxSkyDark, TxSkyBorder)
                        Text(
                            text = "ASSETS",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    Text(
                        text = "Application of Funds",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Accordion 1: Cash & Bank Balances
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { cashBankExpanded = !cashBankExpanded }
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (cashBankExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = "Cash & Bank Balances",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TxInk
                                )
                                Text(
                                    text = "Liquid cash counter & linked bank accounts",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }
                        }
                        Text(
                            text = formatInrExact(bs.cashAndBankTotal),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    AnimatedVisibility(visible = cashBankExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TxSurfaceSoft)
                                .padding(horizontal = 24.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SubLedgerBreakdownRow("Cash in Hand", bs.cashInHand)
                            SubLedgerBreakdownRow(
                                uiState.bankAccounts.firstOrNull { !it.isDeleted && it.isActive }?.bankName?.ifBlank { null }
                                    ?: uiState.activeCompany.bankAccounts.firstOrNull()?.bankName?.ifBlank { "Primary Current Bank A/c" }
                                    ?: "Primary Current Bank A/c",
                                bs.bankBalance
                            )
                        }
                    }
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                // Accordion 2: Sundry Debtors (Default Open)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { debtorsExpanded = !debtorsExpanded }
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (debtorsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = "Sundry Debtors (Trade Receivables)",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TxInk
                                )
                                Text(
                                    text = "${bs.debtorParties.size} customer account(s) receivable",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }
                        }
                        Text(
                            text = formatInrExact(bs.sundryDebtors),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    AnimatedVisibility(visible = debtorsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TxSurfaceSoft)
                                .padding(horizontal = 24.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (bs.debtorParties.isEmpty()) {
                                Text(
                                    text = "No outstanding receivable party balances",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = TxMuted
                                )
                            } else {
                                bs.debtorParties.take(6).forEach { party ->
                                    SubLedgerBreakdownRow(party.name, party.balance)
                                }
                                if (bs.debtorParties.size > 6) {
                                    Text(
                                        text = "+ ${bs.debtorParties.size - 6} more debtor ledger(s)",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxSkyDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow("Input GST (Eligible ITC)", "Available tax credit from purchases", bs.inputGstItc)
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow(
                    "Closing Stock (Inventory)",
                    "${uiState.stockItems.count { !it.isDeleted && it.trackInventory && !it.isService }} SKUs valued via ${bs.valuationMethodUsed}",
                    bs.closingStock
                )
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                BalanceSheetStaticRow("Supplier Advances", "Unadjusted vendor prepayments", bs.supplierAdvances)

                // Total Assets bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TxSkyBg)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Assets",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxSkyDark
                    )
                    Text(
                        text = formatInrExact(bs.totalAssets),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TxSkyDark
                    )
                }
            }
        }

        // Schedule III & AS Compliance Card (3-col equation)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, if (isTallied) TxEmeraldBorder else TxAmberBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SCHEDULE III & AS COMPLIANCE",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = if (isTallied) "EQUATION TALLIED" else "REVIEW VARIANCE",
                        bgColor = if (isTallied) TxEmeraldSoft else TxAmberSoft,
                        textColor = if (isTallied) TxEmeraldDark else TxAmberDark
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportMetricBox(
                        label = "Total Assets",
                        value = formatInrWhole(bs.totalAssets),
                        modifier = Modifier.weight(1f),
                        valueColor = TxSkyDark,
                        bgColor = TxSkyBg
                    )
                    ReportMetricBox(
                        label = "Liabilities + Eq.",
                        value = formatInrWhole(bs.totalLiabilitiesAndEquity),
                        modifier = Modifier.weight(1f),
                        valueColor = TxIndigoDark,
                        bgColor = TxIndigoBg
                    )
                    ReportMetricBox(
                        label = "Variance",
                        value = formatInrWhole(abs(bs.difference)),
                        modifier = Modifier.weight(1f),
                        valueColor = if (isTallied) TxEmeraldDark else TxAmberDark,
                        bgColor = if (isTallied) TxEmeraldBg else TxAmberBg
                    )
                }
            }
        }

        ReportEndFooter("Balance Sheet as of ${filter.dateRangeSubtitle(true)} • BuildX GST Financial Engine")
    }
}

@Composable
private fun BalanceSheetStaticRow(
    title: String,
    subtitle: String,
    amount: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TxInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatInrExact(amount),
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TxInk
        )
    }
}

@Composable
private fun SubLedgerBreakdownRow(name: String, amount: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "• $name",
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            color = TxInkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatInrExact(amount),
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TxInk
        )
    }
}
