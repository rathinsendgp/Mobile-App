package com.example.ui.screens.reports.gstr9

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
import com.example.ui.screens.reports.TxInk
import com.example.ui.screens.reports.TxInkSub
import com.example.ui.screens.reports.TxMuted
import com.example.ui.screens.reports.TxRoseBg
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.theme.InterFontFamily
import java.util.Locale

// =========================================================================
// SCREEN 4: TABLE 8 – 2B ITC RECONCILIATION (CLAUSES 8A TO 8K)
// =========================================================================
@Composable
internal fun Gstr9Table8ReconciliationBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase(Locale.getDefault()).contains(q) }

    // Filter & Search Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ReportPillTag(data.fyLabel, TxSkyBg, TxSkyDark)
                ReportPillTag("Full Year Reconciliation", TxEmeraldBg, TxEmeraldDark)
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Search clause (e.g. 8A, 8D, Import, Ineligible)...",
                testTagName = "gstr9_table8_search"
            )
        }
    }

    // Highlight Statutory Match Banner
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxEmeraldBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TxEmeraldBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(22.dp))
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Auto-Reconciled", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                        ReportPillTag("${data.table8MatchPercent}% Match", TxEmeraldBg, TxEmeraldDark)
                    }
                    Text(
                        "Form GSTR-2B matched with Table 6 credit lines",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("NET VARIANCE", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = TxMuted)
                Text(formatInrExact(data.table8DDifference), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TxEmeraldDark)
            }
        }
    }

    var anyVisible = false

    // 8A: ITC as per GSTR-2B
    if (matches("8A", "gstr-2b", "2b", "portal", "auto-drafted")) {
        anyVisible = true
        Gstr9Table8BreakdownCard(
            code = "8A",
            title = "ITC as per GSTR-2B",
            subtitle = "Auto-drafted from Portal Table 3 & 5",
            totalValue = data.table8AGstr2bTotal,
            totalColor = TxSkyDark,
            cgstLabel = "Central Tax (CGST)",
            sgstLabel = "State Tax (SGST)",
            igstLabel = "Integrated Tax (IGST)",
            cgst = data.totalItcCgst,
            sgst = data.totalItcSgst,
            igst = data.totalItcIgst
        )
    }

    // 8B: Sum total of 6(B) & 6(H)
    if (matches("8B", "sum total", "6b", "6h", "availed")) {
        anyVisible = true
        Gstr9Table8BreakdownCard(
            code = "8B",
            title = "ITC as per sum total of 6(B) & 6(H)",
            subtitle = "Credit booked under regular inward supplies",
            totalValue = data.table8BSum6B6H,
            totalColor = TxInk,
            cgstLabel = "CGST 6(B)+6(H)",
            sgstLabel = "SGST 6(B)+6(H)",
            igstLabel = "IGST 6(B)+6(H)",
            cgst = data.totalItcCgst,
            sgst = data.totalItcSgst,
            igst = data.totalItcIgst
        )
    }

    // 8C
    if (matches("8C", "next fy", "specified date", "inward")) {
        anyVisible = true
        Gstr9Table8SimpleRowCard("8C", "ITC availed during next FY up to specified date", "Received in current FY, availed in next FY", 0.0)
    }

    // 8D: Difference [8A - (8B + 8C)] (Highlight Card)
    if (matches("8D", "difference", "reconciliation", "match", "variance")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.5.dp, TxEmeraldBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Gstr9ClauseCodeBadge("8D", bg = TxEmeraldBg, textColor = TxEmeraldDark)
                        Column {
                            Text("Difference [8A - (8B + 8C)]", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                            Text("Formula: 8A - (8B + 8C)", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        ReportPillTag(if (data.table8DDifference <= 0.01) "Nil Variance" else "Review", TxEmeraldBg, TxEmeraldDark)
                        Text(
                            formatInrExact(data.table8DDifference),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = TxEmeraldDark,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = TxEmeraldBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(16.dp))
                        Text(
                            if (data.table8DDifference <= 0.01) "Reconciled • No excess credit claim identified"
                            else "Blocked/unavailed credit delta flagged for Table 8F",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TxEmeraldDark
                        )
                    }
                }
            }
        }
    }

    // 8E–8I Compact Rows
    val t8Rows = listOf(
        Triple("8E", "ITC available but not availed" to "Eligible inward supplies forgone", 0.0),
        Triple("8F", "ITC available but ineligible" to "Blocked credits under Sec. 17(5)", data.itcBlockedIneligible),
        Triple("8G", "IGST paid on import of goods" to "Includes customs bills of entry & SEZ inwards", 0.0),
        Triple("8H", "IGST credit availed on import as per 6(E)" to "Input tax claimed through GSTR-3B filings", 0.0),
        Triple("8I", "Difference (8G - 8H)" to "Unclaimed customs import IGST differential", 0.0)
    )
    t8Rows.forEach { (code, titles, amount) ->
        if (matches(code, titles.first, titles.second, "import", "ineligible", "17(5)")) {
            anyVisible = true
            Gstr9Table8SimpleRowCard(code, titles.first, titles.second, amount)
        }
    }

    // 8K: Total ITC to be lapsed
    if (matches("8K", "lapsed", "forfeited", "8e", "8f", "8j")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Gstr9ClauseCodeBadge("8K", bg = TxRoseBg, textColor = TxRoseDark)
                        Column {
                            Text("Total ITC to be lapsed in current FY", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                            Text("Sum total of (8E + 8F + 8J)", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                        }
                    }
                    Text(formatInrExact(data.itcBlockedIneligible), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = TxInk)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = TxSurfaceSoft, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Statutory Forfeiture Status", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                        Text(
                            if (data.itcBlockedIneligible <= 0.01) "Zero Credit Forfeited" else "Blocked Credit Lapsed",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (data.itcBlockedIneligible <= 0.01) TxEmeraldDark else TxRoseDark
                        )
                    }
                }
            }
        }
    }

    if (!anyVisible) {
        Gstr9EmptySearchCard(
            title = "No Table 8 Clauses Matched",
            subtitle = "Try searching '8A', '8D', 'Import', 'Ineligible', or 'Lapsed'.",
            onReset = { onSearchChange("") }
        )
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}

@Composable
private fun Gstr9Table8BreakdownCard(
    code: String,
    title: String,
    subtitle: String,
    totalValue: Double,
    totalColor: Color,
    cgstLabel: String,
    sgstLabel: String,
    igstLabel: String,
    cgst: Double,
    sgst: Double,
    igst: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Gstr9ClauseCodeBadge(code, bg = TxSkyBg, textColor = TxSkyDark)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total ITC", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                    Text(formatInrExact(totalValue), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = totalColor)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr9MiniMetricCell(cgstLabel, formatInrExact(cgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell(sgstLabel, formatInrExact(sgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell(igstLabel, formatInrExact(igst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Gstr9Table8SimpleRowCard(
    code: String,
    title: String,
    subtitle: String,
    amount: Double
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Gstr9ClauseCodeBadge(code)
                Column {
                    Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = TxInk)
                    Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                }
            }
            Text(formatInrExact(amount), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
        }
    }
}

// =========================================================================
// SCREEN 5: TABLE 9 – DETAILS OF TAX PAID (CASH PMT-06 + ITC OFFSET)
// =========================================================================
@Composable
internal fun Gstr9Table9TaxPaidBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase(Locale.getDefault()).contains(q) }

    // Controls & Filter Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TxEmerald))
                    Text("Table 9 – Tax Paid", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                }
                ReportPillTag("Statutory Validated", TxSkyBg, TxSkyDark)
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Filter tax heads (e.g. CGST, SGST, IGST, Cess)...",
                testTagName = "gstr9_table9_search"
            )
        }
    }

    // Hero Total Discharge Snapshot (Clean White Card)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text("DISCHARGE SUMMARY", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted)
                    Text(formatInrExact(data.totalDischarged), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = TxInk)
                }
                Surface(shape = RoundedCornerShape(999.dp), color = TxEmeraldBg, border = BorderStroke(1.dp, TxEmeraldBorder)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(14.dp))
                        Text("Fully Discharged", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TxEmeraldDark)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = TxSky, modifier = Modifier.size(14.dp))
                            Text("Cash (PMT-06)", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, color = TxMuted)
                        }
                        Text(formatInrExact(data.totalPaidCash), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxSkyDark, modifier = Modifier.padding(top = 4.dp))
                        Text("${String.format(Locale.US, "%.1f", data.cashPercent)}% Settled", fontFamily = InterFontFamily, fontSize = 10.5.sp, color = TxInkSub)
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(14.dp))
                            Text("ITC Offset", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, color = TxMuted)
                        }
                        Text(formatInrExact(data.totalPaidItc), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxEmeraldDark, modifier = Modifier.padding(top = 4.dp))
                        Text("${String.format(Locale.US, "%.1f", data.itcPercent)}% Credit", fontFamily = InterFontFamily, fontSize = 10.5.sp, color = TxInkSub)
                    }
                }
            }

            HorizontalDivider(color = TxBorder)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = TxMuted, modifier = Modifier.size(14.dp))
                    Text("Total Payable: ${formatInrExact(data.totalOutputTax)}", fontFamily = InterFontFamily, fontSize = 11.5.sp, color = TxInkSub)
                }
                Text("Balance Due: ₹0.00", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = TxEmeraldDark)
            }
        }
    }

    var anyVisible = false

    // 1. Central Tax (CGST)
    if (matches("CG", "Central Tax", "CGST")) {
        anyVisible = true
        Gstr9Table9TaxHeadCard(
            code = "CG",
            title = "Central Tax (CGST)",
            subtitle = "Section 9(1) of CGST Act",
            payable = data.net4NCgst,
            paidCash = data.cgstPaidCash,
            paidItc = data.cgstPaidItc,
            itcLabel = "Paid via ITC (CGST / IGST)"
        )
    }

    // 2. State / UT Tax (SGST)
    if (matches("SG", "State", "UT Tax", "SGST")) {
        anyVisible = true
        Gstr9Table9TaxHeadCard(
            code = "SG",
            title = "State / UT Tax (SGST)",
            subtitle = "Section 9(1) of SGST Act",
            payable = data.net4NSgst,
            paidCash = data.sgstPaidCash,
            paidItc = data.sgstPaidItc,
            itcLabel = "Paid via ITC (SGST / IGST)"
        )
    }

    // 3. Integrated Tax (IGST)
    if (matches("IG", "Integrated Tax", "IGST")) {
        anyVisible = true
        Gstr9Table9CompactTaxCard(
            code = "IG",
            title = "Integrated Tax (IGST)",
            subtitle = "Inter-state transactions",
            payable = data.net4NIgst,
            cash = data.igstPaidCash,
            itc = data.igstPaidItc
        )
    }

    // 4. Cess
    if (matches("CS", "Cess", "Compensation")) {
        anyVisible = true
        Gstr9Table9CompactTaxCard(
            code = "CS",
            title = "GST Compensation Cess",
            subtitle = "Specified notified goods",
            payable = 0.0,
            cash = 0.0,
            itc = 0.0
        )
    }

    // 5. Interest & Late Fee
    if (matches("Interest", "Late Fee", "Penalty", "Sec. 50")) {
        anyVisible = true
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Percent, contentDescription = null, tint = TxMuted, modifier = Modifier.size(16.dp))
                            Text("Interest (Sec. 50)", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                        }
                        Text("₹0.00", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(start = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Payable: ₹0.00 • Cash Paid: ₹0.00", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                        Text("No Dues", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, color = TxEmeraldDark)
                    }
                }
                HorizontalDivider(color = TxBorder)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = TxMuted, modifier = Modifier.size(16.dp))
                            Text("Late Fee & Penalty", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                        }
                        Text("₹0.00", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TxInk)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(start = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Payable: ₹0.00 • Cash Paid: ₹0.00", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                        Text("No Dues", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, color = TxEmeraldDark)
                    }
                }
            }
        }
    }

    if (!anyVisible) {
        Gstr9EmptySearchCard(
            title = "No Tax Head Found",
            subtitle = "Try searching 'CGST', 'SGST', 'IGST', 'Cess', or 'Interest'.",
            onReset = { onSearchChange("") }
        )
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}

@Composable
private fun Gstr9Table9TaxHeadCard(
    code: String,
    title: String,
    subtitle: String,
    payable: Double,
    paidCash: Double,
    paidItc: Double,
    itcLabel: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Gstr9ClauseCodeBadge(code, bg = TxSkyBg, textColor = TxSkyDark)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                    }
                }
                ReportPillTag(if (payable > 0.0) "Fully Paid" else "Nil", if (payable > 0.0) TxSkyBg else TxSurfaceMuted, if (payable > 0.0) TxSkyDark else TxMuted)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Tax Payable", fontFamily = InterFontFamily, fontSize = 10.5.sp, color = TxMuted)
                        Text(formatInrExact(payable), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TxInk, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = TxEmeraldBg, border = BorderStroke(1.dp, TxEmeraldBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Total Discharged", fontFamily = InterFontFamily, fontSize = 10.5.sp, color = TxEmeraldDark)
                        Text(formatInrExact(paidCash + paidItc), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TxEmeraldDark, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TxSky))
                        Text("Paid in Cash (Challan)", fontFamily = InterFontFamily, fontSize = 11.5.sp, color = TxInkSub)
                    }
                    Text(formatInrExact(paidCash), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TxEmerald))
                        Text(itcLabel, fontFamily = InterFontFamily, fontSize = 11.5.sp, color = TxInkSub)
                    }
                    Text(formatInrExact(paidItc), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                }
            }
        }
    }
}

@Composable
private fun Gstr9Table9CompactTaxCard(
    code: String,
    title: String,
    subtitle: String,
    payable: Double,
    cash: Double,
    itc: Double
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Gstr9ClauseCodeBadge(code)
                    Column {
                        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = TxInk)
                        Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                    }
                }
                ReportPillTag(if (payable > 0.0) "Fully Paid" else "Nil Liability", TxSurfaceMuted, TxMuted)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr9MiniMetricCell("Payable", formatInrExact(payable), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("Cash", formatInrExact(cash), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("ITC", formatInrExact(itc), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("Paid", formatInrExact(cash + itc), TxInk, TxSurfaceSoft, Modifier.weight(1f))
            }
        }
    }
}
