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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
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
// 1. PARTY STATEMENT (LEDGER)
// ============================================================================

internal data class PartyLedgerEntry(
    val docNumber: String,
    val typeBadge: String,
    val dateLabel: String,
    val modeLabel: String,
    val particulars: String,
    val debitAmount: Double,
    val creditAmount: Double,
    val runningNet: Double // +ve = Dr (Receivable), -ve = Cr (Payable)
)

internal data class PartyStatementData(
    val party: PartyEntity?,
    val openingNet: Double,
    val totalDebit: Double,
    val totalCredit: Double,
    val closingNet: Double,
    val entries: List<PartyLedgerEntry>
)

internal fun computePartyStatementData(
    uiState: BuildXUiState,
    filter: ReportFilterState
): PartyStatementData {
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val groupFiltered = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup)) {
        activeParties
    } else {
        activeParties.filter { it.partyGroup.equals(filter.partyGroup, ignoreCase = true) }
    }

    val selectedParty = when {
        filter.partyName != "All Parties" -> activeParties.firstOrNull {
            it.name.equals(filter.partyName, ignoreCase = true)
        }
        else -> {
            // Prefer the first party that actually has vouchers so the ledger looks rich immediately
            val voucherPartyNames = uiState.vouchers
                .filter { isValidReportVoucher(it) }
                .map { it.partyName.lowercase(Locale.getDefault()) }
                .toSet()
            groupFiltered.firstOrNull { it.name.lowercase(Locale.getDefault()) in voucherPartyNames }
                ?: groupFiltered.firstOrNull()
                ?: activeParties.firstOrNull()
        }
    }

    if (selectedParty == null) {
        return PartyStatementData(null, 0.0, 0.0, 0.0, 0.0, emptyList())
    }

    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val allPartyVouchers = uiState.vouchers
        .filter { v ->
            isValidReportVoucher(v) &&
                com.example.domain.PartyOutstandingEngine.isActiveFinancialVoucher(v) &&
                ((v.partyId > 0L && v.partyId == selectedParty.id) ||
                    v.partyName.equals(selectedParty.name, ignoreCase = true))
        }
        .sortedWith(
            compareBy<com.example.data.VoucherEntity> {
                com.example.domain.DateAndSeriesUtils.toIsoDate(it.isoDate.ifBlank { it.dateLabel })
            }.thenBy { it.id }
        )

    // Real signed Opening Balance from PartyEntity (TO_RECEIVE = +Dr, TO_PAY = -Cr)
    val baseOpeningSigned = if (selectedParty.openingBalance > 0.004) {
        if (selectedParty.openingBalanceType.equals("TO_PAY", ignoreCase = true)) -abs(selectedParty.openingBalance)
        else abs(selectedParty.openingBalance)
    } else if (allPartyVouchers.isEmpty()) {
        when (selectedParty.type) {
            PartyType.RECEIVABLE -> abs(selectedParty.balance)
            PartyType.PAYABLE -> -abs(selectedParty.balance)
            else -> 0.0
        }
    } else {
        0.0
    }

    // Track separate PAY_IN / PAY_OUT gross totals across all periods so payments already
    // represented as standalone vouchers are never double-counted via bill.paidAmount.
    var remainingSeparatePayIn = allPartyVouchers
        .filter { it.voucherType == VoucherType.PAY_IN }
        .sumOf { com.example.domain.PartyOutstandingEngine.effectivePaymentGross(it) }
    var remainingSeparatePayOut = allPartyVouchers
        .filter { it.voucherType == VoucherType.PAY_OUT }
        .sumOf { com.example.domain.PartyOutstandingEngine.effectivePaymentGross(it) }

    // Walk chronologically from base opening so pre-period vouchers roll into brought-forward Opening Balance
    var running = baseOpeningSigned
    var broughtForwardOpening = baseOpeningSigned
    val periodEntries = mutableListOf<PartyLedgerEntry>()

    allPartyVouchers.forEach { v ->
        val vIso = com.example.domain.DateAndSeriesUtils.toIsoDate(v.isoDate.ifBlank { v.dateLabel })
        val beforeStart = isBeforePeriodStart(vIso, filter.periodPreset, filter.customStartIso, filter.customEndIso)
        val inPeriod = !beforeStart && matchesPeriod(vIso, filter)
        if (!beforeStart && !inPeriod) return@forEach

        val mode = extractPaymentMode(v.paymentMode.ifBlank { v.note }, v.status)
        val docRef = (v.officialDocNo ?: v.voucherNumber).ifBlank { "VCH-${v.id}" }
        val settledGross = com.example.domain.PartyOutstandingEngine.effectivePaymentGross(v)
        val (badge, dr, cr, desc) = when (v.voucherType) {
            VoucherType.SALE -> Quad("SALE", v.amount, 0.0, "Tax Invoice $docRef • ${v.note.ifBlank { "Outward Supply" }}")
            VoucherType.PURCHASE -> Quad("PURCHASE", 0.0, v.amount, "Purchase Bill $docRef • ${v.note.ifBlank { "Inward Supply" }}")
            VoucherType.PAY_IN -> Quad("PAYMENT-IN", 0.0, settledGross, "Payment In • ${v.note.ifBlank { "Receipt Allocation" }}")
            VoucherType.PAY_OUT -> Quad("PAYMENT-OUT", settledGross, 0.0, "Payment Out • ${v.note.ifBlank { "Supplier Settlement" }}")
            VoucherType.CREDIT_NOTE -> Quad("CREDIT NOTE", 0.0, v.amount, "Sales Return / Credit Note $docRef")
            VoucherType.DEBIT_NOTE -> Quad("DEBIT NOTE", v.amount, 0.0, "Purchase Return / Debit Note $docRef")
            else -> return@forEach
        }
        running = roundReportMoney(running + dr - cr)
        if (beforeStart) {
            broughtForwardOpening = running
        } else if (inPeriod) {
            periodEntries.add(
                PartyLedgerEntry(
                    docNumber = docRef,
                    typeBadge = badge,
                    dateLabel = v.dateLabel,
                    modeLabel = mode,
                    particulars = desc,
                    debitAmount = dr,
                    creditAmount = cr,
                    runningNet = running
                )
            )
        }

        // Post only truly immediate cash/bank settlement on Sale & Purchase bills (excluding separate PAY_IN/PAY_OUT)
        val billPaid = (abs(v.amount) - com.example.domain.PartyOutstandingEngine.effectiveBillRemaining(v)).coerceAtLeast(0.0)
        if (v.voucherType == VoucherType.SALE && billPaid > 0.009) {
            val coveredByPayIn = minOf(billPaid, remainingSeparatePayIn)
            remainingSeparatePayIn = (remainingSeparatePayIn - coveredByPayIn).coerceAtLeast(0.0)
            val immediateReceipt = roundReportMoney((billPaid - coveredByPayIn).coerceAtLeast(0.0))
            if (immediateReceipt > 0.009) {
                running = roundReportMoney(running - immediateReceipt)
                if (beforeStart) {
                    broughtForwardOpening = running
                } else if (inPeriod) {
                    periodEntries.add(
                        PartyLedgerEntry(
                            docNumber = docRef,
                            typeBadge = "RECEIPT",
                            dateLabel = v.dateLabel,
                            modeLabel = mode,
                            particulars = "Immediate $mode receipt against $docRef",
                            debitAmount = 0.0,
                            creditAmount = immediateReceipt,
                            runningNet = running
                        )
                    )
                }
            }
        } else if (v.voucherType == VoucherType.PURCHASE && billPaid > 0.009) {
            val coveredByPayOut = minOf(billPaid, remainingSeparatePayOut)
            remainingSeparatePayOut = (remainingSeparatePayOut - coveredByPayOut).coerceAtLeast(0.0)
            val immediatePayment = roundReportMoney((billPaid - coveredByPayOut).coerceAtLeast(0.0))
            if (immediatePayment > 0.009) {
                running = roundReportMoney(running + immediatePayment)
                if (beforeStart) {
                    broughtForwardOpening = running
                } else if (inPeriod) {
                    periodEntries.add(
                        PartyLedgerEntry(
                            docNumber = docRef,
                            typeBadge = "PAYMENT",
                            dateLabel = v.dateLabel,
                            modeLabel = mode,
                            particulars = "Immediate $mode payment against $docRef",
                            debitAmount = immediatePayment,
                            creditAmount = 0.0,
                            runningNet = running
                        )
                    )
                }
            }
        }
    }

    // Keep Opening, Total Debit/Credit, and Closing Balance invariant across search filter
    val totalDr = roundReportMoney(periodEntries.sumOf { it.debitAmount })
    val totalCr = roundReportMoney(periodEntries.sumOf { it.creditAmount })
    val closingNet = roundReportMoney(broughtForwardOpening + totalDr - totalCr)

    val visibleEntries = periodEntries.filter { e ->
        q.isEmpty() ||
            e.docNumber.lowercase(Locale.getDefault()).contains(q) ||
            e.particulars.lowercase(Locale.getDefault()).contains(q) ||
            e.typeBadge.lowercase(Locale.getDefault()).contains(q)
    }

    return PartyStatementData(
        party = selectedParty,
        openingNet = broughtForwardOpening,
        totalDebit = totalDr,
        totalCredit = totalCr,
        closingNet = closingNet,
        entries = visibleEntries
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

internal fun formatDrCr(amount: Double): String {
    val suffix = if (amount >= -0.004) "Dr" else "Cr"
    return "${formatInrExact(abs(amount))} $suffix"
}

internal fun buildPartyStatementExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val data = computePartyStatementData(uiState, filter)
    val pName = data.party?.name ?: "No Party Selected"
    return ReportExportPayload(
        title = "Party Statement — $pName",
        subtitle = "Double-Entry Account Ledger Statement",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Party Name" to pName,
            "Opening Balance" to formatDrCr(data.openingNet),
            "Total Debit (Dr)" to formatInrExact(data.totalDebit),
            "Total Credit (Cr)" to formatInrExact(data.totalCredit),
            "Closing Balance" to formatDrCr(data.closingNet)
        ),
        headers = listOf("Voucher #", "Type", "Date", "Mode", "Debit (Dr)", "Credit (Cr)", "Running Bal"),
        rows = data.entries.map {
            listOf(
                it.docNumber,
                it.typeBadge,
                it.dateLabel,
                it.modeLabel,
                formatInrExact(it.debitAmount),
                formatInrExact(it.creditAmount),
                formatDrCr(it.runningNet)
            )
        },
        footerNote = "Account statement for $pName • ${data.entries.size} ledger entries • BuildX GST"
    )
}

@Composable
internal fun PartyStatementReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    onChangePartyClick: () -> Unit
) {
    val data = remember(uiState.parties, uiState.vouchers, filter) {
        computePartyStatementData(uiState, filter)
    }
    val party = data.party
    val isReceivable = data.closingNet >= -0.004

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Party Profile Header Card
        if (party != null) {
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
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = party.name.uppercase(Locale.getDefault()),
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                ReportPillTag(
                                    text = party.partyGroup.uppercase(Locale.getDefault()),
                                    bgColor = TxSkyBg,
                                    textColor = TxSkyDark,
                                    borderColor = TxSkyBorder
                                )
                            }
                            Text(
                                text = "Ph: ${party.phone.ifBlank { "N/A" }}  •  GSTIN: ${party.gstin.ifBlank { "URP" }}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onChangePartyClick)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("party_statement_change_party"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Change",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxSky
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Change Party",
                                tint = TxSky,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = TxMutedLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = party.area.ifBlank { "Registered Business Area, West Bengal" },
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
        }

        // Party Ledger Summary Card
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
                verticalArrangement = Arrangement.spacedBy(9.dp)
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
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmerald)
                        )
                        Text(
                            text = "PARTY LEDGER SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (isReceivable) TxEmeraldBg else TxRoseBg,
                        border = BorderStroke(1.dp, if (isReceivable) TxEmeraldBorder else TxRoseBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isReceivable) TxEmeraldDark else TxRoseDark,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (isReceivable) "Net Receivable (Dr)" else "Net Payable (Cr)",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isReceivable) TxEmeraldDark else TxRoseDark
                            )
                        }
                    }
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell(
                        label = if (data.openingNet >= -0.004) "Opening (Dr)" else "Opening (Cr)",
                        value = formatInrCompactMetric(abs(data.openingNet)),
                        sublabel = "Brought Fwd",
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCell(
                        label = "Total Debit",
                        value = formatInrCompactMetric(data.totalDebit),
                        sublabel = "Sales & Vch",
                        modifier = Modifier.weight(1f),
                        bgColor = TxSkyBg,
                        borderColor = TxSkyBorder,
                        labelColor = TxSkyDark,
                        valueColor = TxSkyDark,
                        sublabelColor = TxSky
                    )
                    ReportKpiCell(
                        label = "Total Credit",
                        value = formatInrCompactMetric(data.totalCredit),
                        sublabel = "Receipts",
                        modifier = Modifier.weight(1f),
                        bgColor = TxRoseBg,
                        borderColor = TxRoseBorder,
                        labelColor = TxRoseDark,
                        valueColor = TxRoseDark,
                        sublabelColor = TxRose
                    )
                    ReportKpiCell(
                        label = "Closing Net",
                        value = "${formatInrCompactMetric(abs(data.closingNet))} ${if (isReceivable) "Dr" else "Cr"}",
                        sublabel = if (isReceivable) "Receivable" else "Payable",
                        modifier = Modifier.weight(1f),
                        bgColor = if (isReceivable) TxEmeraldBg else TxRoseBg,
                        borderColor = if (isReceivable) TxEmeraldBorder else TxRoseBorder,
                        labelColor = if (isReceivable) TxEmeraldDark else TxRoseDark,
                        valueColor = if (isReceivable) TxEmeraldDark else TxRoseDark,
                        sublabelColor = if (isReceivable) TxEmerald else TxRose
                    )
                }
            }
        }

        // Section Header
        ReportRegisterSectionTitle(
            title = "Account Ledger Statement",
            rightCaption = "${data.entries.size} Entries Found"
        )

        if (data.entries.isEmpty()) {
            ReportEmptyCard(
                title = "No vouchers posted in this period",
                subtitle = "Tap Change above to switch parties or record a transaction for ${party?.name ?: "this party"}."
            )
        } else {
            data.entries.forEach { entry ->
                val (badgeBg, badgeFg, badgeBorder) = when (entry.typeBadge) {
                    "SALE" -> Triple(TxEmeraldSoft, TxEmeraldDark, TxEmeraldBorder)
                    "PURCHASE" -> Triple(TxSkySoft, TxSkyDark, TxSkyBorder)
                    "PAYMENT-OUT" -> Triple(TxIndigoBg, TxIndigoDark, TxIndigoBorder)
                    "PAYMENT-IN" -> Triple(TxTealSoft, TxTealDark, TxTealBorder)
                    else -> Triple(TxAmberSoft, TxAmberDark, TxAmberBorder)
                }
                val balDr = entry.runningNet >= -0.004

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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.docNumber,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk
                                )
                                ReportPillTag(
                                    text = entry.typeBadge,
                                    bgColor = badgeBg,
                                    textColor = badgeFg,
                                    borderColor = badgeBorder
                                )
                            }
                            Text(
                                text = "${entry.dateLabel} • ${entry.modeLabel}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted
                            )
                        }

                        HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = entry.particulars,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TxInkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Payment Mode: ${entry.modeLabel}",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = TxMuted
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricBox(
                                label = "Debit (Dr) ₹",
                                value = formatInrExact(entry.debitAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = if (entry.debitAmount > 0.0) TxSkyDark else TxMutedLight,
                                bgColor = if (entry.debitAmount > 0.0) TxSkyBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Credit (Cr) ₹",
                                value = formatInrExact(entry.creditAmount),
                                modifier = Modifier.weight(1f),
                                valueColor = if (entry.creditAmount > 0.0) TxRoseDark else TxMutedLight,
                                bgColor = if (entry.creditAmount > 0.0) TxRoseBg else TxSurfaceSoft
                            )
                            ReportMetricBox(
                                label = "Running Bal ₹",
                                value = "${formatInrWhole(abs(entry.runningNet))} ${if (balDr) "Dr" else "Cr"}",
                                modifier = Modifier.weight(1f),
                                valueColor = if (balDr) TxEmeraldDark else TxInk,
                                bgColor = if (balDr) TxEmeraldBg else TxSurfaceSoft
                            )
                        }
                    }
                }
            }
        }

        // TOTAL IN-PERIOD ACTIVITY & CLOSING BALANCE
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TOTAL IN-PERIOD ACTIVITY & CLOSING BALANCE",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInkSub,
                        modifier = Modifier.weight(1f)
                    )
                    ReportPillTag(
                        text = if (isReceivable) "Receivable (Dr)" else "Payable (Cr)",
                        bgColor = if (isReceivable) TxEmeraldBg else TxRoseBg,
                        textColor = if (isReceivable) TxEmeraldDark else TxRoseDark,
                        borderColor = if (isReceivable) TxEmeraldBorder else TxRoseBorder
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportMetricBox(
                        label = "TOTAL DEBIT",
                        value = formatInrExact(data.totalDebit),
                        modifier = Modifier.weight(1f),
                        valueColor = TxSkyDark,
                        bgColor = TxSurfaceSoft
                    )
                    ReportMetricBox(
                        label = "TOTAL CREDIT",
                        value = formatInrExact(data.totalCredit),
                        modifier = Modifier.weight(1f),
                        valueColor = TxRoseDark,
                        bgColor = TxSurfaceSoft
                    )
                    ReportMetricBox(
                        label = "CLOSING BALANCE",
                        value = formatDrCr(data.closingNet),
                        modifier = Modifier.weight(1f),
                        valueColor = if (isReceivable) TxEmeraldDark else TxRoseDark,
                        bgColor = if (isReceivable) TxEmeraldBg else TxRoseBg
                    )
                }
            }
        }

        ReportEndFooter("Double-entry party ledger • BuildX GST Statement Engine")
    }
}

// ============================================================================
// 2. PARTY WISE PROFIT & LOSS
// ============================================================================

internal data class PartyPnlRow(
    val partyName: String,
    val partyGroup: String,
    val gstin: String,
    val invoiceCount: Int,
    val turnover: Double,
    val cogs: Double,
    val grossProfit: Double,
    val marginPct: Double
)

internal fun computePartyWisePnlRows(
    uiState: BuildXUiState,
    filter: ReportFilterState
): List<PartyPnlRow> {
    val q = filter.searchQuery.trim().lowercase(Locale.getDefault())
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val outwardVouchers = uiState.vouchers.filter { v ->
        isValidReportVoucher(v) &&
            (v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.CREDIT_NOTE) &&
            matchesPeriod(v.isoDate.ifBlank { v.dateLabel }, filter)
    }
    val stockById = uiState.stockItems.associateBy { it.id }
    val stockByName = uiState.stockItems.associateBy { it.name.trim().lowercase(Locale.US) }
    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }

    val valuationMethod = filter.valuationMethod.ifBlank { "FIFO" }
    val valuedCostById = if (uiState.stockMovements.isNotEmpty()) {
        com.example.domain.WindowsStockValuationEngine
            .evaluateClosingStock(uiState.stockItems, uiState.stockMovements, valuationMethod)
            .items
            .associate { it.itemId to it.unitCost }
    } else {
        emptyMap()
    }

    val grouped = outwardVouchers.groupBy { it.partyName.lowercase(Locale.getDefault()) }

    return grouped.entries.map { (_, list) ->
        val sample = list.first()
        val party = matchPartyForVoucher(sample, activeParties)
        val group = party?.partyGroup ?: "General"
        val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: sample.partyGstin.ifBlank { "URP" }
        val turnover = roundReportMoney(
            list.sumOf { v ->
                val sign = if (v.voucherType == VoucherType.CREDIT_NOTE) -1.0 else 1.0
                val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
                val taxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
                taxable * sign
            }
        )
        val cogs = roundReportMoney(
            list.sumOf { v ->
                val sign = if (v.voucherType == VoucherType.CREDIT_NOTE) -1.0 else 1.0
                linesByVoucher[v.id].orEmpty().sumOf { line ->
                    val item = stockById[line.itemId] ?: stockByName[line.itemName.trim().lowercase(Locale.US)]
                    val unitCost = (if (item != null) valuedCostById[item.id] else null) ?: item?.purchasePrice ?: 0.0
                    line.qty * unitCost * sign
                }
            }
        )
        val profit = roundReportMoney(turnover - cogs)
        val margin = if (turnover > 0.01) (profit / turnover) * 100.0 else 0.0
        PartyPnlRow(
            partyName = party?.name ?: sample.partyName,
            partyGroup = group,
            gstin = gstin,
            invoiceCount = list.count { it.voucherType == VoucherType.SALE },
            turnover = turnover,
            cogs = cogs,
            grossProfit = profit,
            marginPct = margin
        )
    }.filter { row ->
        (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(filter.partyGroup) || row.partyGroup.equals(filter.partyGroup, true)) &&
            (filter.partyName == "All Parties" || row.partyName.equals(filter.partyName, true)) &&
            (q.isEmpty() ||
                row.partyName.lowercase(Locale.getDefault()).contains(q) ||
                row.gstin.lowercase(Locale.getDefault()).contains(q) ||
                row.partyGroup.lowercase(Locale.getDefault()).contains(q))
    }.sortedByDescending { it.grossProfit }
}

internal fun buildPartyWisePnlExport(
    uiState: BuildXUiState,
    filter: ReportFilterState
): ReportExportPayload {
    val rows = computePartyWisePnlRows(uiState, filter)
    val turnover = rows.sumOf { it.turnover }
    val cogs = rows.sumOf { it.cogs }
    val gross = rows.sumOf { it.grossProfit }
    val avgMargin = if (turnover > 0.01) (gross / turnover) * 100.0 else 0.0
    return ReportExportPayload(
        title = "Party Wise Profit & Loss",
        subtitle = "${filter.valuationMethod} Valuation (Tax Exclusive)",
        companyName = uiState.activeCompany.name,
        fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings),
        periodLabel = "${filter.periodPreset} (${filter.dateRangeSubtitle(false)})",
        kpiPairs = listOf(
            "Evaluated Parties" to "${rows.size}",
            "Turnover" to formatInrExact(turnover),
            "Total COGS" to formatInrExact(cogs),
            "Gross Profit" to formatInrExact(gross),
            "Avg Margin" to String.format(Locale.US, "%.2f%%", avgMargin)
        ),
        headers = listOf("Party Name", "Group", "GSTIN", "Invoices", "Turnover", "COGS", "Gross Profit", "Margin %"),
        rows = rows.map {
            listOf(
                it.partyName,
                it.partyGroup,
                it.gstin,
                "${it.invoiceCount}",
                formatInrExact(it.turnover),
                formatInrExact(it.cogs),
                formatInrExact(it.grossProfit, showSign = true),
                String.format(Locale.US, "%.1f%%", it.marginPct)
            )
        },
        footerNote = "${filter.valuationMethod} Valuation (Tax Exclusive) • Margin = (Sale - COGS) / Sale × 100 • BuildX GST"
    )
}

@Composable
internal fun PartyWisePnlReportBody(
    uiState: BuildXUiState,
    filter: ReportFilterState,
    onOpenPartyLedger: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val rows = remember(
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.stockItems,
        uiState.stockMovements,
        uiState.parties,
        uiState.activeFirmSettings,
        filter
    ) {
        computePartyWisePnlRows(uiState, filter)
    }
    val totalTurnover = rows.sumOf { it.turnover }
    val totalCogs = rows.sumOf { it.cogs }
    val grossProfit = rows.sumOf { it.grossProfit }
    val netProfit = grossProfit
    val avgMargin = if (totalTurnover > 0.01) (grossProfit / totalTurnover) * 100.0 else 0.0
    val profitablePct = if (rows.isNotEmpty()) {
        (rows.count { it.grossProfit > 0.0 } * 100) / rows.size
    } else {
        0
    }

    var expandedMenuParty by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Party Wise Profit Summary Card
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TxEmerald)
                        )
                        Text(
                            text = "PARTY WISE PROFIT SUMMARY",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    ReportPillTag(
                        text = "${rows.size} Evaluated Parties",
                        bgColor = TxSurfaceMuted,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportKpiCell("Turnover", formatInrCompactMetric(totalTurnover), Modifier.weight(1f))
                    ReportKpiCell("Total COGS", formatInrCompactMetric(totalCogs), Modifier.weight(1f))
                    ReportKpiCell(
                        "Gross Profit",
                        formatInrCompactMetric(grossProfit),
                        Modifier.weight(1f),
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder,
                        labelColor = TxEmeraldDark,
                        valueColor = TxEmeraldDark
                    )
                    ReportKpiCell(
                        "Net Profit",
                        formatInrCompactMetric(netProfit),
                        Modifier.weight(1f),
                        bgColor = TxEmeraldBg,
                        borderColor = TxEmeraldBorder,
                        labelColor = TxEmeraldDark,
                        valueColor = TxEmeraldDark
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avg Margin: ${String.format(Locale.US, "%.2f%%", avgMargin)}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxSkyDark
                    )
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (netProfit >= 0) TxEmeraldBg else TxRoseBg,
                        border = BorderStroke(1.dp, if (netProfit >= 0) TxEmeraldBorder else TxRoseBorder)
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
                                    .background(if (netProfit >= 0) TxEmerald else TxRose)
                            )
                            Text(
                                text = if (netProfit >= 0) "Net Profitable" else "Net Deficit",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (netProfit >= 0) TxEmeraldDark else TxRoseDark
                            )
                        }
                    }
                }
            }
        }

        // Profitability Info Strip
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = TxSurfaceSoft,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TxMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "FIFO Valuation (Tax Exclusive)",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxInkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder)
                ) {
                    Text(
                        text = "(Sale−COGS)/Sale×100",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        ReportRegisterSectionTitle(
            title = "Party Wise Profit & Loss Register",
            rightCaption = "${rows.size} Parties Found"
        )

        if (rows.isEmpty()) {
            ReportEmptyCard(
                title = "No evaluated sales parties found",
                subtitle = "Record sale invoices or adjust filters to analyze party profitability."
            )
        } else {
            rows.forEach { row ->
                val isProfit = row.grossProfit >= 0.0
                val isHighProfit = row.marginPct >= 10.0
                val menuOpen = expandedMenuParty == row.partyName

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
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = row.partyName.uppercase(Locale.getDefault()),
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ReportPillTag(
                                        text = row.partyGroup.uppercase(Locale.getDefault()),
                                        bgColor = TxSkyBg,
                                        textColor = TxSkyDark,
                                        borderColor = TxSkyBorder
                                    )
                                    Text(
                                        text = "• ${row.gstin}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = TxMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ReportPillTag(
                                    text = when {
                                        isHighProfit -> "High Profit"
                                        isProfit -> "Profitable"
                                        else -> "Loss"
                                    },
                                    bgColor = if (isProfit) TxEmeraldBg else TxRoseBg,
                                    textColor = if (isProfit) TxEmeraldDark else TxRoseDark,
                                    borderColor = if (isProfit) TxEmeraldBorder else TxRoseBorder
                                )
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = TxSurfaceSoft,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            expandedMenuParty = if (menuOpen) null else row.partyName
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Quick Actions",
                                            tint = TxMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Collapsible Quick Actions Drawer
                        AnimatedVisibility(visible = menuOpen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TxSurfaceSoft)
                                    .padding(5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuickActionMiniBtn(
                                    label = "Ledger",
                                    textColor = TxSkyDark,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenPartyLedger(row.partyName) }
                                )
                                QuickActionMiniBtn(
                                    label = "Invoices (${row.invoiceCount})",
                                    textColor = TxInkSub,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onShowFeedback("${row.partyName}: ${row.invoiceCount} taxable invoice(s), Turnover ${formatInrExact(row.turnover)}")
                                    }
                                )
                                QuickActionMiniBtn(
                                    label = "Margin Info",
                                    textColor = TxEmeraldDark,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onShowFeedback("${row.partyName} Gross Profit ${formatInrExact(row.grossProfit)} (${String.format(Locale.US, "%.1f%%", row.marginPct)})")
                                    }
                                )
                            }
                        }

                        // 4-Column Financial Quadrant
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ReportMetricBox("Turnover", formatInrWhole(row.turnover), Modifier.weight(1f))
                            ReportMetricBox("Cost of Goods", formatInrWhole(row.cogs), Modifier.weight(1f))
                            ReportMetricBox(
                                label = "Gross Profit",
                                value = formatInrWhole(row.grossProfit),
                                modifier = Modifier.weight(1f),
                                valueColor = if (isProfit) TxEmeraldDark else TxRoseDark,
                                bgColor = if (isProfit) TxEmeraldBg else TxRoseBg
                            )
                            ReportMetricBox(
                                label = "Margin",
                                value = String.format(Locale.US, "%.1f%%", row.marginPct),
                                modifier = Modifier.weight(1f),
                                valueColor = if (isProfit) TxEmeraldDark else TxRoseDark,
                                bgColor = if (isProfit) TxEmeraldBg else TxRoseBg
                            )
                        }
                    }
                }
            }

            // TOTAL PARTY SUMMARY Card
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "TOTAL PARTY SUMMARY",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk
                            )
                        }
                        ReportPillTag(
                            text = "$profitablePct% Profitable",
                            bgColor = TxEmeraldBg,
                            textColor = TxEmeraldDark,
                            borderColor = TxEmeraldBorder
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ReportMetricBox("Turnover", formatInrCompactMetric(totalTurnover), Modifier.weight(1f))
                        ReportMetricBox("COGS", formatInrCompactMetric(totalCogs), Modifier.weight(1f))
                        ReportMetricBox(
                            "Net Profit",
                            formatInrCompactMetric(grossProfit),
                            Modifier.weight(1f),
                            valueColor = TxEmeraldDark,
                            bgColor = TxEmeraldBg
                        )
                        ReportMetricBox(
                            "Overall",
                            String.format(Locale.US, "%.1f%%", avgMargin),
                            Modifier.weight(1f),
                            valueColor = TxSkyDark,
                            bgColor = TxSkyBg
                        )
                    }
                }
            }

            ReportEndFooter("Party profitability calculated on net taxable turnover • BuildX GST")
        }
    }
}

@Composable
private fun QuickActionMiniBtn(
    label: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
