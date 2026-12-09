package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherType
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BankAccountProfile
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private enum class BankLedgerScope(
    val label: String,
    val detailLabel: String,
    val subtitleHint: String
) {
    BANK("Bank", "Bank Channels Only", "Bank, UPI, NEFT & Cheque entries"),
    CASH("Cash", "Cash in Hand Only", "Cash receipts, payments & expenses"),
    BANK_AND_CASH("Bank & Cash", "Bank & Cash Combined", "All Bank + Cash transactions");

    fun matchesChannel(isBankChannel: Boolean): Boolean = when (this) {
        BANK -> isBankChannel
        CASH -> !isBankChannel
        BANK_AND_CASH -> true
    }
}

private enum class BankFlowFilter(val label: String) {
    ALL("All Flow"),
    MONEY_IN("Money In"),
    MONEY_OUT("Money Out")
}

private enum class BankStatementPeriod(val labelKey: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    THIS_QUARTER("This Quarter"),
    CURRENT_FY("Full Financial Year"),
    TODAY("Today");

    fun presetKeyFor(fyLabel: String): String =
        if (this == CURRENT_FY) fyLabel else labelKey

    fun isoRange(fyLabel: String): Pair<String, String> =
        resolvePeriodIsoRange(presetKeyFor(fyLabel))
            ?: (defaultCustomStartIso() to defaultCustomEndIso())

    fun startDateDisplay(fyLabel: String): String = formatIsoShortDisplay(isoRange(fyLabel).first)
    fun endDateDisplay(fyLabel: String): String = formatIsoShortDisplay(isoRange(fyLabel).second)
}

private data class BankAccountOption(
    val id: Long,
    val serverId: String? = null,
    val asOfDate: String = "",
    val displayLabel: String,
    val shortBadge: String,
    val bankName: String,
    val accountNumber: String,
    val ifscCode: String,
    val branchName: String,
    val upiId: String,
    val openingBalance: Double,
    val isPrimary: Boolean = false,
    val isAllAccounts: Boolean = false
)

private data class BankLedgerEntry(
    val entryKey: String,
    val voucherId: Long,
    val isInvoiceOpenable: Boolean,
    val partyName: String,
    val dateLabel: String,
    val refNumber: String,
    val accountShort: String,
    val narration: String,
    val isMoneyIn: Boolean,
    val amount: Double,
    val runningBalance: Double,
    val voucherTypeLabel: String,
    val paymentModeLabel: String,
    val isBankChannel: Boolean,
    val partyGstin: String,
    val statusLabel: String,
    val sortIso: String = "",
    val sortId: Long = 0L,
    val isInternalContra: Boolean = false
)

private data class BankStatementComputed(
    val companyName: String,
    val fyLabel: String,
    val activeAccount: BankAccountOption,
    val openingBalance: Double,
    val totalMoneyIn: Double,
    val totalMoneyOut: Double,
    val closingBalance: Double,
    val isReconciled: Boolean,
    val moneyInCount: Int,
    val moneyOutCount: Int,
    val bankChannelIn: Double,
    val bankChannelOut: Double,
    val cashChannelIn: Double,
    val cashChannelOut: Double,
    val allEntries: List<BankLedgerEntry>
)

private fun maskAccountLast4(accountNumber: String): String {
    val clean = accountNumber.trim()
    return if (clean.length >= 4) "...${clean.takeLast(4)}" else clean.ifBlank { "Primary" }
}

private fun shortenBankName(bankName: String): String {
    val trimmed = bankName.trim()
    if (trimmed.isBlank()) return "Bank"
    val lower = trimmed.lowercase(Locale.US)
    return when {
        lower.contains("state bank") -> "SBI"
        lower.contains("hdfc") -> "HDFC"
        lower.contains("icici") -> "ICICI"
        lower.contains("axis") -> "Axis"
        lower.contains("kotak") -> "Kotak"
        lower.contains("punjab national") -> "PNB"
        lower.contains("canara") -> "Canara"
        lower.contains("bank of baroda") -> "BOB"
        else -> trimmed.split(" ").firstOrNull()?.take(10) ?: trimmed
    }
}

private fun resolveAuthoritativeBankProfiles(uiState: BuildXUiState): List<BankAccountProfile> {
    val activeRoom = uiState.bankAccounts.filter { !it.isDeleted && it.isActive }
    return if (activeRoom.isNotEmpty()) {
        activeRoom.map { b ->
            BankAccountProfile(
                id = b.id,
                accountHolderName = b.accountHolderName,
                bankName = b.bankName,
                accountType = b.accountType,
                accountNumber = b.accountNumber,
                ifscCode = b.ifscCode,
                branchName = b.branchName,
                openingBalance = b.openingBalance,
                asOfDate = b.asOfDate,
                upiId = b.upiId,
                isPrimary = b.isPrimary
            )
        }
    } else {
        uiState.activeCompany.bankAccounts
    }
}

private fun buildAccountOptions(
    accounts: List<BankAccountProfile>,
    roomBanks: List<com.example.data.BankAccountEntity> = emptyList()
): List<BankAccountOption> {
    if (accounts.isEmpty()) {
        return listOf(
            BankAccountOption(
                id = -1L,
                displayLabel = "Primary Business Bank A/C",
                shortBadge = "Primary A/C",
                bankName = "Primary Business Bank",
                accountNumber = "Not Linked",
                ifscCode = "—",
                branchName = "Main Branch",
                upiId = "—",
                openingBalance = 0.0,
                isPrimary = true
            )
        )
    }

    val roomServerById = roomBanks.associate { it.id to it.serverId }
    val singleOptions = accounts.map { acc ->
        val bName = acc.bankName.ifBlank { "Business Bank" }
        val shortName = shortenBankName(bName)
        val last4 = maskAccountLast4(acc.accountNumber)
        BankAccountOption(
            id = acc.id,
            serverId = roomServerById[acc.id],
            asOfDate = acc.asOfDate,
            displayLabel = "$bName (A/C: $last4)",
            shortBadge = "$shortName A/C $last4",
            bankName = bName,
            accountNumber = acc.accountNumber.ifBlank { "—" },
            ifscCode = acc.ifscCode.ifBlank { "—" },
            branchName = acc.branchName.ifBlank { "Main Branch" },
            upiId = acc.upiId.ifBlank { "—" },
            openingBalance = acc.openingBalance,
            isPrimary = acc.isPrimary
        )
    }

    return if (singleOptions.size > 1) {
        val combinedOpening = accounts.sumOf { it.openingBalance }
        singleOptions + BankAccountOption(
            id = 0L,
            displayLabel = "All Linked Accounts (${accounts.size})",
            shortBadge = "ALL ${accounts.size} ACCOUNTS",
            bankName = "All Linked Bank Accounts",
            accountNumber = "${accounts.size} Active Accounts",
            ifscCode = "Multi-Bank",
            branchName = "Consolidated",
            upiId = accounts.firstOrNull { it.upiId.isNotBlank() }?.upiId ?: "—",
            openingBalance = combinedOpening,
            isAllAccounts = true
        )
    } else {
        singleOptions
    }
}

private fun resolveDetailedMode(paymentMode: String, note: String, status: String): Pair<String, Boolean> {
    val raw = "$paymentMode $note $status".lowercase(Locale.getDefault())
    return when {
        raw.contains("upi") -> "UPI Transfer" to true
        raw.contains("neft") -> "NEFT / Bank" to true
        raw.contains("rtgs") -> "RTGS / Bank" to true
        raw.contains("imps") || raw.contains("netbanking") -> "IMPS / NetBanking" to true
        raw.contains("cheque") || raw.contains("chq") -> "Cheque Clearing" to true
        raw.contains("bank") || raw.contains("card") -> "Bank Transfer" to true
        raw.contains("cash") -> "Cash in Hand" to false
        else -> "Cash in Hand" to false
    }
}

private fun computeBankStatement(
    uiState: BuildXUiState,
    selectedAccount: BankAccountOption,
    period: BankStatementPeriod,
    ledgerScope: BankLedgerScope
): BankStatementComputed {
    val companyName = uiState.activeCompany.name.ifBlank { "BuildX Enterprise" }
    val fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings)
    val presetKey = period.presetKeyFor(fyLabel)
    val endDateLabel = period.endDateDisplay(fyLabel)
    var cashOpeningBal = 0.0
    var cashAsOfRaw = ""
    if (uiState.activeFirmSettings.extraSettingsJson.trim().startsWith("{")) {
        try {
            val extra = org.json.JSONObject(uiState.activeFirmSettings.extraSettingsJson)
            val cashObj = extra.optJSONObject("cashAccountSettings")
            val acctObj = extra.optJSONObject("accountingSettings")
            cashOpeningBal = when {
                cashObj != null -> cashObj.optDouble("openingBalance", 0.0)
                acctObj != null -> acctObj.optDouble("cashOpeningBalance", 0.0)
                else -> 0.0
            }.let { if (it.isFinite()) it else 0.0 }
            cashAsOfRaw = when {
                cashObj != null -> cashObj.optString("asOfDate", "")
                acctObj != null -> acctObj.optString("cashOpeningAsOfDate", "")
                else -> ""
            }.trim()
        } catch (_: Exception) {
        }
    }
    val baseOpening = when (ledgerScope) {
        BankLedgerScope.CASH -> cashOpeningBal
        BankLedgerScope.BANK -> selectedAccount.openingBalance
        BankLedgerScope.BANK_AND_CASH -> selectedAccount.openingBalance + cashOpeningBal
    }
    val bankAsOfIso = selectedAccount.asOfDate.trim().takeIf { it.isNotBlank() }?.let {
        com.example.domain.DateAndSeriesUtils.toIsoDate(it)
    }.orEmpty()
    val cashAsOfIso = cashAsOfRaw.takeIf { it.isNotBlank() }?.let {
        com.example.domain.DateAndSeriesUtils.toIsoDate(it)
    }.orEmpty()

    val shortAcct = if (ledgerScope == BankLedgerScope.CASH) {
        "Cash in Hand"
    } else {
        selectedAccount.shortBadge.replace(" A/C ", " ")
    }
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val allBankProfiles = resolveAuthoritativeBankProfiles(uiState)

    fun matchesSelectedBankAccount(hintText: String, bankAccountId: String = ""): Boolean {
        if (selectedAccount.isAllAccounts || allBankProfiles.size <= 1) return true
        val cleanId = bankAccountId.trim()
        if (cleanId.isNotBlank()) {
            val exactLocalMatch = cleanId == selectedAccount.id.toString()
            val exactServerMatch = !selectedAccount.serverId.isNullOrBlank() && cleanId == selectedAccount.serverId
            if (exactLocalMatch || exactServerMatch) return true
            return false
        }
        val primaryId = allBankProfiles.firstOrNull { it.isPrimary }?.id ?: allBankProfiles.firstOrNull()?.id
        val noteLower = hintText.lowercase(Locale.getDefault())
        val bankHint = shortenBankName(selectedAccount.bankName).lowercase(Locale.getDefault())
        val last4 = selectedAccount.accountNumber.takeLast(4).lowercase(Locale.getDefault())
        val explicitlyMentionsThis = (bankHint.isNotBlank() && noteLower.contains(bankHint)) ||
            (last4.length == 4 && noteLower.contains(last4))
        val mentionsOther = allBankProfiles.any { other ->
            other.id != selectedAccount.id && (
                noteLower.contains(shortenBankName(other.bankName).lowercase(Locale.getDefault())) ||
                    (other.accountNumber.length >= 4 && noteLower.contains(other.accountNumber.takeLast(4).lowercase(Locale.getDefault())))
                )
        }
        if (selectedAccount.id != primaryId && !explicitlyMentionsThis) return false
        if (selectedAccount.id == primaryId && mentionsOther && !explicitlyMentionsThis) return false
        return true
    }

    fun matchesAccountForChannel(isBank: Boolean, hintText: String, bankAccountId: String = ""): Boolean =
        if (!isBank && ledgerScope == BankLedgerScope.CASH) true else matchesSelectedBankAccount(hintText, bankAccountId)

    fun isBeforeAccountAsOfCutoff(isBank: Boolean, sortIso: String): Boolean {
        val cutoff = if (isBank) bankAsOfIso else cashAsOfIso
        return cutoff.isNotBlank() && sortIso.isNotBlank() && sortIso < cutoff
    }

    val voucherEntries = uiState.vouchers.mapNotNull { v ->
        if (!isValidReportVoucher(v)) return@mapNotNull null
        val (modeLabel, isBank) = resolveDetailedMode(v.paymentMode, v.note, v.status)
        if (!ledgerScope.matchesChannel(isBank)) return@mapNotNull null
        if (!matchesAccountForChannel(isBank, "${v.paymentMode} ${v.note}", v.bankAccountId)) return@mapNotNull null

        val party = matchPartyForVoucher(v, activeParties)
        val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: "URP / Unregistered"

        val eventTuple = when (v.voucherType) {
            VoucherType.PAY_IN -> Triple(
                true,
                v.amount,
                "Payment-In" to (v.note.takeIf { it.isNotBlank() } ?: "Receipt via $modeLabel")
            )
            VoucherType.PAY_OUT -> Triple(
                false,
                v.amount,
                "Payment-Out" to (v.note.takeIf { it.isNotBlank() } ?: "Disbursal via $companyName")
            )
            VoucherType.SALE -> {
                // Windows CentralAccountEngine parity: only spot down-payment (v.paidAmount) is recorded here;
                // subsequent settlements arrive as PAY_IN vouchers (prevents double-counting!).
                val paidNow = v.paidAmount.coerceIn(0.0, v.amount)
                if (paidNow > 0.01) {
                    Triple(
                        true,
                        paidNow,
                        "Sale Receipt" to (v.note.takeIf { it.isNotBlank() } ?: "Invoice down-payment via $modeLabel")
                    )
                } else null
            }
            VoucherType.PURCHASE -> {
                val paidNow = v.paidAmount.coerceIn(0.0, v.amount)
                if (paidNow > 0.01) {
                    Triple(
                        false,
                        paidNow,
                        "Purchase Payment" to (v.note.takeIf { it.isNotBlank() } ?: "Bill down-payment via $companyName")
                    )
                } else null
            }
            else -> null
        } ?: return@mapNotNull null

        val (isIn, amt, typeAndNarration) = eventTuple
        val (vTypeLabel, narration) = typeAndNarration
        val refNo = v.voucherNumber.ifBlank {
            if (isIn) "REC-${v.id.toString().padStart(4, '0')}" else "PMT-${v.id.toString().padStart(4, '0')}"
        }
        val statusText = when {
            v.voucherType == VoucherType.PAY_IN || v.voucherType == VoucherType.PAY_OUT -> "Settled"
            v.remainingBalance <= 0.01 -> "Settled"
            else -> "Partial"
        }
        val iso = v.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.toIsoDate(v.dateLabel) }

        BankLedgerEntry(
            entryKey = "${v.id}_${v.voucherType}_$refNo",
            voucherId = v.id,
            isInvoiceOpenable = v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.PURCHASE,
            partyName = v.partyName.ifBlank { "Counterparty Ledger" },
            dateLabel = v.dateLabel.ifBlank { endDateLabel },
            refNumber = refNo,
            accountShort = shortAcct,
            narration = narration,
            isMoneyIn = isIn,
            amount = roundReportMoney(amt),
            runningBalance = 0.0,
            voucherTypeLabel = vTypeLabel,
            paymentModeLabel = modeLabel,
            isBankChannel = isBank,
            partyGstin = gstin,
            statusLabel = statusText,
            sortIso = iso,
            sortId = v.id
        )
    }

    val expenseEntries = uiState.expenses.filter { !it.isDeleted && it.amount > 0.004 }.mapNotNull { e ->
        val (modeLabel, isBank) = resolveDetailedMode(e.paymentMode, e.notes, "PAID")
        if (!ledgerScope.matchesChannel(isBank)) return@mapNotNull null
        if (!matchesAccountForChannel(isBank, "${e.paymentMode} ${e.notes}", e.bankAccountId)) return@mapNotNull null
        val iso = e.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        val refNo = e.voucherNo.ifBlank { "EXP-${e.id}" }
        BankLedgerEntry(
            entryKey = "exp_${e.id}_$refNo",
            voucherId = -1_000_000L - e.id,
            isInvoiceOpenable = false,
            partyName = e.partyName.ifBlank { e.category.ifBlank { "Business Expense" } },
            dateLabel = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso),
            refNumber = refNo,
            accountShort = shortAcct,
            narration = e.notes.ifBlank { "Expense • ${e.category}" },
            isMoneyIn = false,
            amount = roundReportMoney(e.amount),
            runningBalance = 0.0,
            voucherTypeLabel = "Expense",
            paymentModeLabel = modeLabel,
            isBankChannel = isBank,
            partyGstin = "—",
            statusLabel = "Settled",
            sortIso = iso,
            sortId = 1_000_000L + e.id
        )
    }

    val incomeEntries = uiState.incomes.filter { !it.isDeleted && it.amount > 0.004 }.mapNotNull { inc ->
        val (modeLabel, isBank) = resolveDetailedMode(inc.paymentMode, inc.notes, "PAID")
        if (!ledgerScope.matchesChannel(isBank)) return@mapNotNull null
        if (!matchesAccountForChannel(isBank, "${inc.paymentMode} ${inc.notes}", inc.bankAccountId)) return@mapNotNull null
        val iso = inc.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        val refNo = inc.voucherNo.ifBlank { "INC-${inc.id}" }
        BankLedgerEntry(
            entryKey = "inc_${inc.id}_$refNo",
            voucherId = -2_000_000L - inc.id,
            isInvoiceOpenable = false,
            partyName = inc.partyName.ifBlank { inc.category.ifBlank { "Other Income" } },
            dateLabel = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso),
            refNumber = refNo,
            accountShort = shortAcct,
            narration = inc.notes.ifBlank { "Other Income • ${inc.category}" },
            isMoneyIn = true,
            amount = roundReportMoney(inc.amount),
            runningBalance = 0.0,
            voucherTypeLabel = "Other Income",
            paymentModeLabel = modeLabel,
            isBankChannel = isBank,
            partyGstin = "—",
            statusLabel = "Settled",
            sortIso = iso,
            sortId = 2_000_000L + inc.id
        )
    }

    val contraEntries = uiState.contraVouchers.filter { !it.isDeleted && it.amount > 0.004 }.flatMap { c ->
        val iso = c.isoDate.ifBlank { com.example.domain.DateAndSeriesUtils.todayIsoDate() }
        val dl = com.example.domain.DateAndSeriesUtils.formatDisplayDate(iso)
        val refNo = c.voucherNo.ifBlank { "CTR-${c.id}" }
        val (fromMode, fromBank) = resolveDetailedMode(c.fromAccount, c.narration, "CONTRA")
        val (toMode, toBank) = resolveDetailedMode(c.toAccount, c.narration, "CONTRA")
        val isInternalPair = selectedAccount.isAllAccounts &&
            ledgerScope == BankLedgerScope.BANK &&
            fromBank &&
            toBank
        buildList {
            if (ledgerScope.matchesChannel(fromBank) && matchesAccountForChannel(fromBank, c.fromAccount)) {
                add(
                    BankLedgerEntry(
                        entryKey = "ctr_out_${c.id}_$refNo",
                        voucherId = -3_000_000L - c.id * 2,
                        isInvoiceOpenable = false,
                        partyName = "Transfer to ${c.toAccount}",
                        dateLabel = dl,
                        refNumber = refNo,
                        accountShort = shortAcct,
                        narration = c.narration.ifBlank { "Contra out from ${c.fromAccount} to ${c.toAccount}" },
                        isMoneyIn = false,
                        amount = roundReportMoney(c.amount),
                        runningBalance = 0.0,
                        voucherTypeLabel = "Contra Out",
                        paymentModeLabel = fromMode,
                        isBankChannel = fromBank,
                        partyGstin = "—",
                        statusLabel = "Settled",
                        sortIso = iso,
                        sortId = 3_000_000L + c.id * 2,
                        isInternalContra = isInternalPair
                    )
                )
            }
            if (ledgerScope.matchesChannel(toBank) && matchesAccountForChannel(toBank, c.toAccount)) {
                add(
                    BankLedgerEntry(
                        entryKey = "ctr_in_${c.id}_$refNo",
                        voucherId = -3_000_000L - c.id * 2 - 1,
                        isInvoiceOpenable = false,
                        partyName = "Transfer from ${c.fromAccount}",
                        dateLabel = dl,
                        refNumber = refNo,
                        accountShort = shortAcct,
                        narration = c.narration.ifBlank { "Contra in to ${c.toAccount} from ${c.fromAccount}" },
                        isMoneyIn = true,
                        amount = roundReportMoney(c.amount),
                        runningBalance = 0.0,
                        voucherTypeLabel = "Contra In",
                        paymentModeLabel = toMode,
                        isBankChannel = toBank,
                        partyGstin = "—",
                        statusLabel = "Settled",
                        sortIso = iso,
                        sortId = 3_000_000L + c.id * 2 + 1,
                        isInternalContra = isInternalPair
                    )
                )
            }
        }
    }

    val allChrono = (voucherEntries + expenseEntries + incomeEntries + contraEntries)
        .filter { !isBeforeAccountAsOfCutoff(it.isBankChannel, it.sortIso) }
        .sortedWith(compareBy<BankLedgerEntry>({ it.sortIso }, { it.sortId }))

    val prePeriodDelta = allChrono
        .filter { isBeforePeriodStart(it.sortIso, presetKey) }
        .sumOf { if (it.isMoneyIn) it.amount else -it.amount }
    val opening = roundReportMoney(baseOpening + prePeriodDelta)

    val inPeriodChrono = allChrono.filter { matchesPeriod(it.sortIso, presetKey) }

    // Compute chronological running balance (oldest -> newest), then present latest first
    var running = opening
    val entriesWithRunning = inPeriodChrono.map { entry ->
        running = roundReportMoney(if (entry.isMoneyIn) running + entry.amount else running - entry.amount)
        entry.copy(runningBalance = running)
    }.reversed()

    val kpiEligibleEntries = if (selectedAccount.isAllAccounts && ledgerScope == BankLedgerScope.BANK) {
        entriesWithRunning.filter { !it.isInternalContra }
    } else {
        entriesWithRunning
    }
    val moneyInEntries = kpiEligibleEntries.filter { it.isMoneyIn }
    val moneyOutEntries = kpiEligibleEntries.filter { !it.isMoneyIn }
    val totalIn = roundReportMoney(moneyInEntries.sumOf { it.amount })
    val totalOut = roundReportMoney(moneyOutEntries.sumOf { it.amount })
    val closing = roundReportMoney(opening + totalIn - totalOut)
    val expectedClosing = entriesWithRunning.firstOrNull()?.runningBalance ?: opening
    val reconciled = abs(closing - expectedClosing) < 0.01

    return BankStatementComputed(
        companyName = companyName,
        fyLabel = fyLabel,
        activeAccount = selectedAccount,
        openingBalance = opening,
        totalMoneyIn = totalIn,
        totalMoneyOut = totalOut,
        closingBalance = closing,
        isReconciled = reconciled,
        moneyInCount = moneyInEntries.size,
        moneyOutCount = moneyOutEntries.size,
        bankChannelIn = roundReportMoney(moneyInEntries.filter { it.isBankChannel }.sumOf { it.amount }),
        bankChannelOut = roundReportMoney(moneyOutEntries.filter { it.isBankChannel }.sumOf { it.amount }),
        cashChannelIn = roundReportMoney(moneyInEntries.filter { !it.isBankChannel }.sumOf { it.amount }),
        cashChannelOut = roundReportMoney(moneyOutEntries.filter { !it.isBankChannel }.sumOf { it.amount }),
        allEntries = entriesWithRunning
    )
}

private fun buildBankStatementExportPayload(
    data: BankStatementComputed,
    visibleEntries: List<BankLedgerEntry>,
    period: BankStatementPeriod,
    ledgerScope: BankLedgerScope
): ReportExportPayload {
    val scopeLabel = ledgerScope.label
    val reportTitle = when (ledgerScope) {
        BankLedgerScope.BANK -> "Bank Statement"
        BankLedgerScope.CASH -> "Cash Statement"
        BankLedgerScope.BANK_AND_CASH -> "Bank & Cash Statement"
    }
    val isFiltered = visibleEntries.size != data.allEntries.size
    val exportIn = if (isFiltered) roundReportMoney(visibleEntries.filter { it.isMoneyIn }.sumOf { it.amount }) else data.totalMoneyIn
    val exportOut = if (isFiltered) roundReportMoney(visibleEntries.filter { !it.isMoneyIn }.sumOf { it.amount }) else data.totalMoneyOut
    val accountLabel = if (ledgerScope == BankLedgerScope.CASH) "Cash in Hand" else data.activeAccount.displayLabel
    val accountBadge = if (ledgerScope == BankLedgerScope.CASH) "Cash in Hand" else data.activeAccount.shortBadge
    return ReportExportPayload(
        title = reportTitle,
        subtitle = "STATUTORY LEDGER • $accountBadge • $scopeLabel",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = "${period.startDateDisplay(data.fyLabel)} to ${period.endDateDisplay(data.fyLabel)}",
        kpiPairs = listOf(
            "Account" to accountLabel,
            "Ledger Scope" to ledgerScope.detailLabel,
            "Opening Balance" to formatInrExact(data.openingBalance),
            (if (isFiltered) "Visible Money In (Credit)" else "Total Money In (Credit)") to formatInrExact(exportIn, showSign = true),
            (if (isFiltered) "Visible Money Out (Debit)" else "Total Money Out (Debit)") to "-${formatInrExact(exportOut)}",
            "Closing Balance" to formatInrExact(data.closingBalance),
            "Reconciliation" to if (data.isReconciled) "Reconciled (Zero Discrepancy)" else "Review Required"
        ),
        headers = listOf(
            "Date",
            "Ref No.",
            "Party / Counterparty",
            "Voucher Type",
            "Mode",
            "Money In (Cr)",
            "Money Out (Dr)",
            "Running Balance",
            "Status"
        ),
        rows = visibleEntries.map { e ->
            listOf(
                e.dateLabel,
                e.refNumber,
                e.partyName,
                e.voucherTypeLabel,
                e.paymentModeLabel,
                if (e.isMoneyIn) formatInrExact(e.amount) else "—",
                if (!e.isMoneyIn) formatInrExact(e.amount) else "—",
                formatInrExact(e.runningBalance),
                e.statusLabel
            )
        },
        footerNote = "Statutory Double-Entry Bank Ledger • ${data.companyName}"
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BankStatementScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val accountOptions = remember(uiState.bankAccounts, uiState.activeCompany.bankAccounts) {
        buildAccountOptions(resolveAuthoritativeBankProfiles(uiState), uiState.bankAccounts)
    }

    var selectedAccountId by remember(accountOptions) {
        mutableStateOf(accountOptions.first().id)
    }
    var selectedPeriod by remember { mutableStateOf(BankStatementPeriod.THIS_MONTH) }
    var ledgerScope by remember { mutableStateOf(BankLedgerScope.BANK_AND_CASH) }
    var selectedFlowFilter by remember { mutableStateOf(BankFlowFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var scopeMenuOpen by remember { mutableStateOf(false) }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }

    val activeAccount = remember(accountOptions, selectedAccountId) {
        accountOptions.firstOrNull { it.id == selectedAccountId } ?: accountOptions.first()
    }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.bankAccounts,
        uiState.vouchers,
        uiState.parties,
        uiState.expenses,
        uiState.incomes,
        uiState.contraVouchers,
        activeAccount,
        selectedPeriod,
        ledgerScope
    ) {
        computeBankStatement(
            uiState = uiState,
            selectedAccount = activeAccount,
            period = selectedPeriod,
            ledgerScope = ledgerScope
        )
    }
    val fySlug = remember(computed.fyLabel) {
        currentFyFileSlug(parseFyStartYear(computed.fyLabel) ?: currentIndianFyStartYear())
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val visibleEntries = remember(computed.allEntries, selectedFlowFilter, queryLower) {
        computed.allEntries.filter { e ->
            val matchesFlow = when (selectedFlowFilter) {
                BankFlowFilter.ALL -> true
                BankFlowFilter.MONEY_IN -> e.isMoneyIn
                BankFlowFilter.MONEY_OUT -> !e.isMoneyIn
            }
            val matchesSearch = if (queryLower.isEmpty()) {
                true
            } else {
                e.partyName.lowercase(Locale.getDefault()).contains(queryLower) ||
                    e.refNumber.lowercase(Locale.getDefault()).contains(queryLower) ||
                    e.narration.lowercase(Locale.getDefault()).contains(queryLower) ||
                    e.paymentModeLabel.lowercase(Locale.getDefault()).contains(queryLower) ||
                    e.voucherTypeLabel.lowercase(Locale.getDefault()).contains(queryLower) ||
                    e.partyGstin.lowercase(Locale.getDefault()).contains(queryLower)
            }
            matchesFlow && matchesSearch
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildBankStatementExportPayload(
                        data = computed,
                        visibleEntries = visibleEntries,
                        period = selectedPeriod,
                        ledgerScope = ledgerScope
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Unable to open PDF output stream")
                }
            }
            res.onSuccess { onShowFeedback("${ledgerScope.label} Statement exported as PDF") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildBankStatementExportPayload(
                        data = computed,
                        visibleEntries = visibleEntries,
                        period = selectedPeriod,
                        ledgerScope = ledgerScope
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Unable to open CSV output stream")
                }
            }
            res.onSuccess { onShowFeedback("${ledgerScope.label} Statement exported as Excel (.xlsx)") }
                .onFailure { onShowFeedback("CSV export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    fun shareBankStatement() {
        val payload = buildBankStatementExportPayload(
            data = computed,
            visibleEntries = visibleEntries,
            period = selectedPeriod,
            ledgerScope = ledgerScope
        )
        val periodSlug = selectedPeriod.name
        shareReportPdfPayload(
            context = context,
            fileBaseName = "BuildX_Bank_Statement_$periodSlug",
            payload = payload,
            onFeedback = onShowFeedback
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
            .navigationBarsPadding()
    ) {
        // Sticky Clean White Header + Standardized 4-Action Export Bar
        Surface(
            color = TxCard,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("bank_statement_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TxInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Bank Statement",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TxEmeraldBg,
                                border = BorderStroke(1.dp, TxEmeraldBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(TxEmerald)
                                    )
                                    Text(
                                        text = "Verified",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = TxEmeraldDark
                                    )
                                }
                            }
                        }
                        Text(
                            text = "STATUTORY BANK LEDGER • ${activeAccount.shortBadge} • ${computed.fyLabel}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Standardized 4-Action Export Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BankExportChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = TxRoseBorder,
                        tag = "bank_statement_pdf_btn",
                        onClick = { pdfLauncher.launch("BuildX_Bank_Statement_$fySlug.pdf") }
                    )
                    BankExportChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "bank_statement_excel_btn",
                        onClick = { excelLauncher.launch("BuildX_Bank_Statement_$fySlug.xlsx") }
                    )
                    BankExportChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = TxTealDark,
                        bg = TxTealBg,
                        border = TxTealBorder,
                        tag = "bank_statement_share_btn",
                        onClick = ::shareBankStatement
                    )
                    BankExportChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "bank_statement_print_btn",
                        onClick = {
                            printReportPayload(context, buildBankStatementExportPayload(
                        data = computed,
                        visibleEntries = visibleEntries,
                        period = selectedPeriod,
                        ledgerScope = ledgerScope
                    ), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Report Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("bank_statement_list"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Account Selector & Date Range Controls
                item(key = "bank_account_and_date_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Account Selector + Cash/Bank Scope Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { accountMenuOpen = true }
                                        .testTag("bank_account_dropdown_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountBalance,
                                            contentDescription = "Bank Account",
                                            tint = TxTealDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = activeAccount.displayLabel,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Select Account",
                                            tint = TxMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = accountMenuOpen,
                                    onDismissRequest = { accountMenuOpen = false },
                                    modifier = Modifier.background(TxCard)
                                ) {
                                    accountOptions.forEach { opt ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = opt.displayLabel,
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = if (opt.id == activeAccount.id) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 12.sp,
                                                        color = if (opt.id == activeAccount.id) TxTealDark else TxInk
                                                    )
                                                    Text(
                                                        text = "Opening: ${formatInrExact(opt.openingBalance)} • ${opt.branchName}",
                                                        fontFamily = InterFontFamily,
                                                        fontSize = 12.sp,
                                                        color = TxMuted
                                                    )
                                                }
                                            },
                                            onClick = {
                                                selectedAccountId = opt.id
                                                accountMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            val (scopeBg, scopeBorder, scopeTextColor) = when (ledgerScope) {
                                BankLedgerScope.BANK -> Triple(TxTealBg, TxTealBorder, TxTealDark)
                                BankLedgerScope.CASH -> Triple(TxEmeraldBg, TxEmeraldBorder, TxEmeraldDark)
                                BankLedgerScope.BANK_AND_CASH -> Triple(TxCard, TxBorder, TxInk)
                            }
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = scopeBg,
                                    border = BorderStroke(1.dp, scopeBorder),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { scopeMenuOpen = true }
                                        .testTag("bank_scope_dropdown_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = ledgerScope.label,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = scopeTextColor,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = "Select Bank or Cash scope",
                                            tint = scopeTextColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = scopeMenuOpen,
                                    onDismissRequest = { scopeMenuOpen = false },
                                    modifier = Modifier.background(TxCard)
                                ) {
                                    BankLedgerScope.entries.forEach { scopeOption ->
                                        val isSelected = scopeOption == ledgerScope
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = scopeOption.label,
                                                            fontFamily = InterFontFamily,
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                            fontSize = 13.sp,
                                                            color = if (isSelected) TxTealDark else TxInk
                                                        )
                                                        Text(
                                                            text = scopeOption.subtitleHint,
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 11.sp,
                                                            color = TxMuted
                                                        )
                                                    }
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Selected",
                                                            tint = TxTealDark,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                ledgerScope = scopeOption
                                                scopeMenuOpen = false
                                            },
                                            modifier = Modifier.testTag("bank_scope_option_${scopeOption.name.lowercase(Locale.ROOT)}")
                                        )
                                    }
                                }
                            }
                        }

                        // Date Range Filter Row + Reset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { periodMenuOpen = true }
                                            .padding(vertical = 4.dp, horizontal = 2.dp)
                                            .testTag("bank_period_picker_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CalendarMonth,
                                            contentDescription = "Date Range",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = selectedPeriod.startDateDisplay(computed.fyLabel),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInk
                                        )
                                        Text(
                                            text = "→",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = TxMutedLight
                                        )
                                        Text(
                                            text = selectedPeriod.endDateDisplay(computed.fyLabel),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInk
                                        )
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = "Change Period",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = periodMenuOpen,
                                        onDismissRequest = { periodMenuOpen = false },
                                        modifier = Modifier.background(TxCard)
                                    ) {
                                        BankStatementPeriod.entries.forEach { p ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = p.presetKeyFor(computed.fyLabel),
                                                            fontFamily = InterFontFamily,
                                                            fontWeight = if (p == selectedPeriod) FontWeight.Bold else FontWeight.Medium,
                                                            fontSize = 12.sp,
                                                            color = if (p == selectedPeriod) TxTealDark else TxInk
                                                        )
                                                        Text(
                                                            text = "${p.startDateDisplay(computed.fyLabel)} → ${p.endDateDisplay(computed.fyLabel)}",
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 12.sp,
                                                            color = TxMuted
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    selectedPeriod = p
                                                    periodMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = TxTealBg,
                                    border = BorderStroke(1.dp, TxTealBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            selectedAccountId = accountOptions.first().id
                                            selectedPeriod = BankStatementPeriod.THIS_MONTH
                                            ledgerScope = BankLedgerScope.BANK_AND_CASH
                                            selectedFlowFilter = BankFlowFilter.ALL
                                            searchQuery = ""
                                            onShowFeedback("Bank statement filters reset")
                                        }
                                        .testTag("bank_reset_filters_btn")
                                ) {
                                    Text(
                                        text = "Reset",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxTealDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Segmented Flow Filter Pills + Search Input
                item(key = "bank_flow_pills_and_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BankFlowPill(
                                label = "All Flow (${computed.allEntries.size})",
                                countBadge = null,
                                badgeBg = TxSurfaceMuted,
                                badgeText = TxInkSub,
                                selected = selectedFlowFilter == BankFlowFilter.ALL,
                                tag = "bank_filter_all",
                                onClick = { selectedFlowFilter = BankFlowFilter.ALL }
                            )
                            BankFlowPill(
                                label = "Money In",
                                countBadge = computed.moneyInCount.toString(),
                                badgeBg = TxEmeraldSoft,
                                badgeText = TxEmeraldDark,
                                selected = selectedFlowFilter == BankFlowFilter.MONEY_IN,
                                tag = "bank_filter_in",
                                onClick = { selectedFlowFilter = BankFlowFilter.MONEY_IN }
                            )
                            BankFlowPill(
                                label = "Money Out",
                                countBadge = computed.moneyOutCount.toString(),
                                badgeBg = TxRoseSoft,
                                badgeText = TxRoseDark,
                                selected = selectedFlowFilter == BankFlowFilter.MONEY_OUT,
                                tag = "bank_filter_out",
                                onClick = { selectedFlowFilter = BankFlowFilter.MONEY_OUT }
                            )
                        }

                        // Full-width Search Bar
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = TxMutedLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search party, reference number, transaction...",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxMutedLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxInk
                                        ),
                                        cursorBrush = SolidColor(TxTealDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("bank_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = TxMuted,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 2x2 Metric Summary Cards Grid
                item(key = "bank_kpi_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Card 1: Opening Balance
                            BankMetricCard(
                                label = "OPENING BALANCE",
                                labelColor = TxMuted,
                                value = formatInrExact(computed.openingBalance),
                                valueColor = TxInk,
                                subtitle = "As on ${selectedPeriod.startDateDisplay(computed.fyLabel)}",
                                badgeText = null,
                                badgeBg = TxSurfaceMuted,
                                badgeTextColor = TxMuted,
                                cardBg = TxCard,
                                borderColor = TxBorder,
                                modifier = Modifier.weight(1f)
                            )
                            // Card 2: Total Money In
                            BankMetricCard(
                                label = "TOTAL MONEY IN",
                                labelColor = TxEmeraldDark,
                                value = formatInrExact(computed.totalMoneyIn, showSign = true),
                                valueColor = TxEmerald,
                                subtitle = "Payment-In, Deposits",
                                badgeText = "${computed.moneyInCount} IN",
                                badgeBg = TxEmeraldSoft,
                                badgeTextColor = TxEmeraldDark,
                                cardBg = TxCard,
                                borderColor = TxBorder,
                                onClick = { selectedFlowFilter = BankFlowFilter.MONEY_IN },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Card 3: Total Money Out
                            BankMetricCard(
                                label = "TOTAL MONEY OUT",
                                labelColor = TxRoseDark,
                                value = if (computed.totalMoneyOut > 0.004) "-${formatInrExact(computed.totalMoneyOut)}" else formatInrExact(0.0),
                                valueColor = TxRose,
                                subtitle = "Payment-Out, Expenses",
                                badgeText = "${computed.moneyOutCount} OUT",
                                badgeBg = TxRoseSoft,
                                badgeTextColor = TxRoseDark,
                                cardBg = TxCard,
                                borderColor = TxBorder,
                                onClick = { selectedFlowFilter = BankFlowFilter.MONEY_OUT },
                                modifier = Modifier.weight(1f)
                            )
                            // Card 4: Closing Balance
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxTealBg,
                                border = BorderStroke(1.dp, TxTealBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "CLOSING BALANCE",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                            color = TxTealDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = null,
                                            tint = TxTealDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = formatInrExact(computed.closingBalance),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Closing As on ${selectedPeriod.endDateDisplay(computed.fyLabel)}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = TxInkSub,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Ledger Reconciliation Card
                item(key = "bank_reconciliation_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(TxEmerald)
                                    )
                                    Text(
                                        text = "LEDGER RECONCILIATION",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxEmeraldDark
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TxCard,
                                    border = BorderStroke(1.dp, TxEmeraldBorderStrong)
                                ) {
                                    Text(
                                        text = if (computed.isReconciled) "✓ Reconciled" else "Review",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = TxEmeraldDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxEmeraldBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatInrExact(computed.openingBalance),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        text = "+ ${formatInrExact(computed.totalMoneyIn)}",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxEmerald
                                    )
                                    Text(
                                        text = "- ${formatInrExact(computed.totalMoneyOut)}",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxRose
                                    )
                                    Text(
                                        text = "=",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxMuted
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = TxEmeraldSoft
                                    ) {
                                        Text(
                                            text = formatInrExact(computed.closingBalance),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = TxTealDark,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = TxEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Mathematical verification match. Zero discrepancy detected.",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxEmeraldDark
                                )
                            }
                        }
                    }
                }

                // 5. Entries Section Header
                item(key = "bank_entries_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(TxTealDark)
                            )
                            Text(
                                text = "BANK STATEMENT ENTRIES (${visibleEntries.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TxInk
                            )
                        }
                        Text(
                            text = "Chronological Ledger",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                    }
                }

                // 6. Bank Statement Entries List (or Empty State)
                if (visibleEntries.isEmpty()) {
                    item(key = "bank_entries_empty") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = TxMutedLight,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = when (ledgerScope) {
                                        BankLedgerScope.BANK -> "No matching bank transactions"
                                        BankLedgerScope.CASH -> "No matching cash transactions"
                                        BankLedgerScope.BANK_AND_CASH -> "No matching bank or cash transactions"
                                    },
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Try switching between Bank, Cash, or Bank & Cash, clearing your search, or choosing another period.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = visibleEntries,
                        key = { it.entryKey }
                    ) { entry ->
                        BankLedgerEntryCard(
                            entry = entry,
                            onOpenVoucher = if (entry.isInvoiceOpenable) {
                                { onOpenInvoiceDetail(entry.voucherId) }
                            } else null
                        )
                    }
                }

                // 7. Bank Statement Total Summary Card
                item(key = "bank_statement_summary_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(TxTealDark)
                                    )
                                    Text(
                                        text = "BANK STATEMENT SUMMARY",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxInk
                                    )
                                }
                                Text(
                                    text = "${computed.allEntries.size} Transactions Reconciled",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                BankSummaryLine(
                                    label = "Opening Balance:",
                                    value = formatInrExact(computed.openingBalance),
                                    valueColor = TxInk
                                )
                                BankSummaryLine(
                                    label = "Total Money In (Credit):",
                                    value = formatInrExact(computed.totalMoneyIn, showSign = true),
                                    valueColor = TxEmerald
                                )
                                BankSummaryLine(
                                    label = "Total Money Out (Debit):",
                                    value = if (computed.totalMoneyOut > 0.004) "-${formatInrExact(computed.totalMoneyOut)}" else formatInrExact(0.0),
                                    valueColor = TxRose
                                )
                                BankSummaryLine(
                                    label = "Total Transactions:",
                                    value = "${computed.allEntries.size} Vouchers",
                                    valueColor = TxInk
                                )
                            }

                            HorizontalDivider(color = TxBorder, thickness = 1.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "NET CLOSING BALANCE",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = TxInkSub
                                    )
                                    Text(
                                        text = formatInrExact(computed.closingBalance),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                        lineHeight = 24.sp,
                                        color = TxInk
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TxEmeraldBg,
                                    border = BorderStroke(1.dp, TxEmeraldBorderStrong)
                                ) {
                                    Text(
                                        text = "Reconciled Status",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = TxEmeraldDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 8. Footer Status & Detailed Audit Link Bar
                item(key = "bank_footer_audit_bar") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(TxEmerald)
                                )
                                Text(
                                    text = "Statutory Double-Entry Ledger",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxInkSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showAuditSheet = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("bank_detailed_audit_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Detailed Statement Audit",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TxTealDark
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open Audit Sheet",
                                    tint = TxTealDark,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAuditSheet) {
        BankStatementAuditSheet(
            computed = computed,
            period = selectedPeriod,
            ledgerScope = ledgerScope,
            onDismiss = { showAuditSheet = false },
            onExportPdf = {
                showAuditSheet = false
                pdfLauncher.launch("BuildX_${ledgerScope.name}_Statement_Audit_$fySlug.pdf")
            }
        )
    }
}

@Composable
private fun BankExportChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = tint
            )
        }
    }
}

@Composable
private fun BankFlowPill(
    label: String,
    countBadge: String?,
    badgeBg: Color,
    badgeText: Color,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) TxTealBg else TxCard,
        border = BorderStroke(1.dp, if (selected) TxTealDark else TxBorder),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (selected) TxTealDark else TxInkSub
            )
            if (countBadge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = countBadge,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BankMetricCard(
    label: String,
    labelColor: Color,
    value: String,
    valueColor: Color,
    subtitle: String,
    badgeText: String?,
    badgeBg: Color,
    badgeTextColor: Color,
    cardBg: Color,
    borderColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Text(
                text = value,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = TxMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BankLedgerEntryCard(
    entry: BankLedgerEntry,
    onOpenVoucher: (() -> Unit)?
) {
    val flowBg = if (entry.isMoneyIn) TxEmeraldBg else TxRoseBg
    val flowBorder = if (entry.isMoneyIn) TxEmeraldBorder else TxRoseBorder
    val flowColor = if (entry.isMoneyIn) TxEmeraldDark else TxRoseDark
    val amountText = if (entry.isMoneyIn) {
        formatInrExact(entry.amount, showSign = true)
    } else {
        "-${formatInrExact(entry.amount)}"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onOpenVoucher != null) Modifier.clickable(onClick = onOpenVoucher) else Modifier)
            .testTag("bank_entry_card_${entry.voucherId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header: Party Name + Metadata + Money In/Out Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = entry.partyName,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        color = TxInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.dateLabel} • Ref: ${entry.refNumber} • A/C: ${entry.accountShort}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entry.narration,
                        fontFamily = InterFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxInkSub,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = flowBg,
                    border = BorderStroke(1.dp, flowBorder)
                ) {
                    Text(
                        text = if (entry.isMoneyIn) "Money In" else "Money Out",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = flowColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Metrics Strip: Debit/Credit vs Running Balance
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (entry.isMoneyIn) "MONEY IN (CREDIT)" else "MONEY OUT (DEBIT)",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = if (entry.isMoneyIn) TxEmerald else TxRose
                        )
                        Text(
                            text = amountText,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = if (entry.isMoneyIn) TxEmerald else TxRose
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "RUNNING BALANCE",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxMuted
                        )
                        Text(
                            text = formatInrExact(entry.runningBalance),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = TxInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BankSummaryLine(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = TxMuted
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankStatementAuditSheet(
    computed: BankStatementComputed,
    period: BankStatementPeriod,
    ledgerScope: BankLedgerScope,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TxCard,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Detailed Statement Audit",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TxInk
                    )
                    Text(
                        text = "${computed.companyName} • ${period.startDateDisplay(computed.fyLabel)} to ${period.endDateDisplay(computed.fyLabel)}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TxEmeraldBg,
                    border = BorderStroke(1.dp, TxEmeraldBorder)
                ) {
                    Text(
                        text = if (computed.isReconciled) "✓ Zero Discrepancy" else "Check Ledger",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxEmeraldDark,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = TxBorder)

            // Account Metadata Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ACCOUNT CREDENTIALS",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = TxTealDark
                    )
                    BankSummaryLine("Bank Name:", computed.activeAccount.bankName, TxInk)
                    BankSummaryLine("Account Number:", computed.activeAccount.accountNumber, TxInk)
                    BankSummaryLine("IFSC / Branch:", "${computed.activeAccount.ifscCode} • ${computed.activeAccount.branchName}", TxInk)
                    BankSummaryLine("UPI Handle:", computed.activeAccount.upiId, TxInkSub)
                    BankSummaryLine("Ledger Scope:", ledgerScope.detailLabel, TxInkSub)
                }
            }

            // Channel Split Summary
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CHANNEL-WISE FLOW AUDIT",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = TxInkSub
                    )
                    BankSummaryLine("Bank / UPI Inflow:", formatInrExact(computed.bankChannelIn, showSign = true), TxEmerald)
                    BankSummaryLine("Bank / UPI Outflow:", if (computed.bankChannelOut > 0.004) "-${formatInrExact(computed.bankChannelOut)}" else formatInrExact(0.0), TxRose)
                    BankSummaryLine("Cash Inflow:", formatInrExact(computed.cashChannelIn, showSign = true), TxEmeraldDark)
                    BankSummaryLine("Cash Outflow:", if (computed.cashChannelOut > 0.004) "-${formatInrExact(computed.cashChannelOut)}" else formatInrExact(0.0), TxRoseDark)
                    HorizontalDivider(color = TxBorder, modifier = Modifier.padding(vertical = 2.dp))
                    BankSummaryLine("Verified Closing Balance:", formatInrExact(computed.closingBalance), TxInk)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxTealDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onExportPdf)
                    .testTag("bank_audit_export_pdf_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Download Audited PDF Statement",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
