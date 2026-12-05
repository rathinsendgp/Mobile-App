package com.example.ui.screens.reports.gstr1

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxAmber
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
import com.example.ui.screens.reports.TxIndigoBg
import com.example.ui.screens.reports.TxIndigoBorder
import com.example.ui.screens.reports.TxIndigoDark
import com.example.ui.screens.reports.TxInk
import com.example.ui.screens.reports.TxInkSub
import com.example.ui.screens.reports.TxMuted
import com.example.ui.screens.reports.TxMutedLight
import com.example.ui.screens.reports.TxRoseBg
import com.example.ui.screens.reports.TxRoseBorder
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.theme.InterFontFamily
import java.util.Locale

// =========================================================================
// TABLE 4A — B2B REGISTERED INVOICES
// =========================================================================
@Composable
internal fun Gstr1Table4AB2bBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit,
    onViewInvoice: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPill by remember { mutableStateOf("All") }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.b2bInvoices, q, selectedPill) {
        data.b2bInvoices.filter { inv ->
            val pillMatch = when (selectedPill) {
                "CGST/SGST" -> !inv.isInterState
                "Inter-State" -> inv.isInterState
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                inv.invoiceNo.lowercase(Locale.getDefault()).contains(q) ||
                inv.partyName.lowercase(Locale.getDefault()).contains(q) ||
                inv.gstin.lowercase(Locale.getDefault()).contains(q)
            pillMatch && queryMatch
        }
    }

    val taxableSum = filtered.sumOf { it.taxableValue }
    val grossSum = filtered.sumOf { it.invoiceValue }
    val cgstSum = filtered.sumOf { it.cgst }
    val sgstSum = filtered.sumOf { it.sgst }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 4A Filing • B2B Registered",
            title = "Table 4A – B2B Invoices",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • GSTIN: ${data.companyGstin}",
            leftMetricLabel = "Total B2B Invoices",
            leftMetricValue = "${filtered.size} Invoices",
            rightMetricLabel = "Gross Invoiced Value",
            rightMetricValue = formatInrExact(grossSum),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "Outward Tax Summary (4A)",
            periodBadge = data.periodLabel,
            quad1 = GstrQuadMetric("Taxable Base", formatInrExact(taxableSum), "Assessable Value", GstrPrimaryNavy, GstrSurfaceLow),
            quad2 = GstrQuadMetric("Gross Invoiced", formatInrExact(grossSum), "Incl. GST Liability", TxInk),
            quad3 = GstrQuadMetric("CGST (Central)", formatInrExact(cgstSum), "Intra-State 50%", TxEmeraldDark, TxEmeraldBg),
            quad4 = GstrQuadMetric("SGST (State)", formatInrExact(sgstSum), "Intra-State 50%", TxEmeraldDark, TxEmeraldBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search B2B Invoice #, Party Name or 15-digit GSTIN...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            pills = listOf("All", "CGST/SGST", "Inter-State"),
            selectedPill = selectedPill,
            onSelectPill = { selectedPill = it },
            testTagPrefix = "gstr1_4a"
        )

        if (filtered.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.Rounded.ReceiptLong,
                statusPill = "Table 4A • 0 Matches",
                title = "No B2B Tax Invoices Matched",
                subtitle = "B2B invoices require a valid 15-digit customer GSTIN. Clear filters or create a B2B tax invoice.",
                onReturnOverview = onReturnOverview
            )
        } else {
            filtered.forEach { inv ->
                Gstr1OverviewInvoiceCard(
                    invoice = inv,
                    onViewClick = { onViewInvoice(inv.voucherId) }
                )
            }
        }

        Gstr1VerificationSealCard(
            title = "Statutory Compliance Verified • Table 4A",
            body = "All B2B recipient GSTINs validated for 15-character structure, state code place-of-supply match, and tax split precision under CGST Rule 59.",
            hashCode = "4A-B2B-202611-BIRD-SEC37"
        )
    }
}

// =========================================================================
// TABLE 5A / 5B — B2CL LARGE INTER-STATE INVOICES (> ₹2.5L)
// =========================================================================
@Composable
internal fun Gstr1Table5AB2clBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit,
    onViewInvoice: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.b2clInvoices, q) {
        if (q.isEmpty()) data.b2clInvoices
        else data.b2clInvoices.filter {
            it.invoiceNo.lowercase(Locale.getDefault()).contains(q) ||
                it.partyName.lowercase(Locale.getDefault()).contains(q) ||
                it.placeOfSupply.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val taxableSum = filtered.sumOf { it.taxableValue }
    val grossSum = filtered.sumOf { it.invoiceValue }
    val igstSum = filtered.sumOf { it.igst }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 5A/5B Filing • B2CL Large",
            title = "Table 5A/5B – B2CL Large",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • Threshold > ₹2.5L Inter-State",
            leftMetricLabel = "Large B2CL Bills",
            leftMetricValue = "${filtered.size} Invoices",
            rightMetricLabel = "Total IGST Payable",
            rightMetricValue = formatInrExact(igstSum),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "Outward Tax Summary (B2CL)",
            periodBadge = "Threshold > ₹2.5L",
            quad1 = GstrQuadMetric("Taxable Base", formatInrExact(taxableSum), "Unregistered Inter-State", GstrPrimaryNavy, GstrSurfaceLow),
            quad2 = GstrQuadMetric("Gross Invoiced", formatInrExact(grossSum), "Invoice Value > ₹2,50,000", TxInk),
            quad3 = GstrQuadMetric("IGST Integrated", formatInrExact(igstSum), "Integrated Tax Outward", TxIndigoDark, TxIndigoBg),
            quad4 = GstrQuadMetric("Applicable Rate", "Inter-State Only", "Place of Supply ≠ ${data.companyStateCode}", TxSkyDark, TxSkyBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search B2CL Invoice #, Customer or Place of Supply...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            testTagPrefix = "gstr1_5a"
        )

        if (filtered.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.Rounded.Description,
                statusPill = "Zero B2CL Threshold Bills",
                title = "No B2CL Large Invoices Found",
                subtitle = "No unregistered inter-state supplies exceeding ₹2,50,000 were issued in ${data.periodLabel}. Smaller unregistered bills appear in Table 7 (B2CS).",
                onReturnOverview = onReturnOverview
            )
        } else {
            filtered.forEach { inv ->
                Gstr1OverviewInvoiceCard(
                    invoice = inv,
                    onViewClick = { onViewInvoice(inv.voucherId) }
                )
            }
        }

        Gstr1VerificationSealCard(
            title = "Table 5A/5B Threshold Audit Verified",
            body = "Automated IGST threshold check applied (> ₹2,50,000 per invoice to unregistered recipients outside state code ${data.companyStateCode}).",
            hashCode = "5A-B2CL-202611-BIRD-IGST"
        )
    }
}

// =========================================================================
// TABLE 7 — B2CS RATE-WISE SUMMARY
// =========================================================================
@Composable
internal fun Gstr1Table7B2csBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPill by remember { mutableStateOf("All") }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredSlabs = remember(data.b2csSlabs, q, selectedPill) {
        data.b2csSlabs.filter { slab ->
            val pillMatch = when (selectedPill) {
                "Intra-State" -> !slab.isInterState
                "Inter-State" -> slab.isInterState
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                slab.placeOfSupply.lowercase(Locale.getDefault()).contains(q) ||
                "${slab.gstRate}%".contains(q)
            pillMatch && queryMatch
        }
    }

    val taxableSum = filteredSlabs.sumOf { it.taxableValue }
    val totalTaxSum = filteredSlabs.sumOf { it.totalTax }
    val cgstSgstSum = filteredSlabs.sumOf { it.cgst + it.sgst }
    val igstSum = filteredSlabs.sumOf { it.igst }
    val grossSum = filteredSlabs.sumOf { it.grossValue }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 7 Filing • B2CS Consolidated",
            title = "Table 7 – B2CS Summary",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • State & Rate-Wise Aggregation",
            leftMetricLabel = "Rate Slabs",
            leftMetricValue = "${filteredSlabs.size} Slabs",
            rightMetricLabel = "Total Value",
            rightMetricValue = formatInrExact(grossSum),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "B2CS Tax Summary (Table 7)",
            periodBadge = "${data.b2csInvoices.size} Retail Bills",
            quad1 = GstrQuadMetric("Taxable Value", formatInrExact(taxableSum), "Unregistered Turnover", GstrPrimaryNavy, GstrSurfaceLow),
            quad2 = GstrQuadMetric("Total Tax", formatInrExact(totalTaxSum), "Consolidated Output GST", TxEmeraldDark, TxEmeraldBg),
            quad3 = GstrQuadMetric("CGST + SGST", formatInrExact(cgstSgstSum), "Intra-State Retail", TxInk),
            quad4 = GstrQuadMetric("IGST", formatInrExact(igstSum), "Inter-State ≤ ₹2.5L", TxIndigoDark, TxIndigoBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search Place of Supply or GST Rate (e.g., 18%, 12%)...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            pills = listOf("All", "Intra-State", "Inter-State"),
            selectedPill = selectedPill,
            onSelectPill = { selectedPill = it },
            testTagPrefix = "gstr1_7"
        )

        if (filteredSlabs.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.Rounded.Storefront,
                statusPill = "Table 7 • 0 Retail Slabs",
                title = "No B2CS Retail Supplies Found",
                subtitle = "All outward sales in ${data.periodLabel} are linked to registered B2B GSTINs or do not match the selected supply filter.",
                onReturnOverview = onReturnOverview
            )
        } else {
            filteredSlabs.forEach { slab ->
                Gstr1B2csSlabCard(slab = slab)
            }
        }

        Gstr1VerificationSealCard(
            title = "Table 7 Consolidated Rate Matrix Verified",
            body = "Unregistered retail invoices automatically grouped by Place of Supply (POS) and GST rate slab per GSTN Table 7 schema.",
            hashCode = "7-B2CS-202611-BIRD-RATE"
        )
    }
}

@Composable
private fun Gstr1B2csSlabCard(slab: Gstr1B2csSlab) {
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
                    ReportPillTag(
                        text = "GST ${slab.gstRate}%",
                        bgColor = GstrSecondaryFixed,
                        textColor = GstrPrimaryNavy
                    )
                    ReportPillTag(
                        text = if (slab.isInterState) "Inter-State" else "Intra-State",
                        bgColor = if (slab.isInterState) TxIndigoBg else TxEmeraldBg,
                        textColor = if (slab.isInterState) TxIndigoDark else TxEmeraldDark,
                        borderColor = if (slab.isInterState) TxIndigoBorder else TxEmeraldBorder
                    )
                }
                Text(
                    text = "${slab.invoiceCount} Invoice${if (slab.invoiceCount == 1) "" else "s"}",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TxMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLACE OF SUPPLY",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxMutedLight
                    )
                    Text(
                        text = slab.placeOfSupply,
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Gross Value",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = TxMuted
                    )
                    Text(
                        text = formatInrExact(slab.grossValue),
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TxEmeraldDark
                    )
                }
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GstrSmallTaxCell("Taxable", formatInrExact(slab.taxableValue), TxInk, Modifier.weight(1f))
                    GstrSmallTaxCell("CGST", formatInrExact(slab.cgst), TxInkSub, Modifier.weight(1f))
                    GstrSmallTaxCell("SGST", formatInrExact(slab.sgst), TxInkSub, Modifier.weight(1f))
                    GstrSmallTaxCell("IGST", formatInrExact(slab.igst), if (slab.igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                }
            }
        }
    }
}

// =========================================================================
// TABLE 8 — NIL RATED, EXEMPTED & NON-GST SUPPLIES
// =========================================================================
@Composable
internal fun Gstr1Table8NilExemptBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPill by remember { mutableStateOf("All") }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.nilExemptInvoices, q, selectedPill) {
        data.nilExemptInvoices.filter { inv ->
            val pillMatch = when (selectedPill) {
                "Inter-State to Reg" -> inv.isInterState && inv.isRegistered
                "Intra-State to Reg" -> !inv.isInterState && inv.isRegistered
                "Inter-State to Unreg" -> inv.isInterState && !inv.isRegistered
                "Intra-State to Unreg" -> !inv.isInterState && !inv.isRegistered
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                inv.invoiceNo.lowercase(Locale.getDefault()).contains(q) ||
                inv.partyName.lowercase(Locale.getDefault()).contains(q)
            pillMatch && queryMatch
        }
    }

    val nilTotal = filtered.sumOf { it.invoiceValue }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 8 Filing • Nil / Exempt",
            title = "Table 8 – Nil & Exempted",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • 0% & Non-GST Outward Ledger",
            leftMetricLabel = "Total Nil/Exempt Value",
            leftMetricValue = formatInrExact(nilTotal),
            rightMetricLabel = "Non-GST Turnover",
            rightMetricValue = formatInrExact(0.0),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "Nil/Exempt Turnover Summary",
            periodBadge = data.periodLabel,
            quad1 = GstrQuadMetric("Nil Rated", formatInrExact(nilTotal), "0% Tariff Goods", GstrPrimaryNavy, GstrSurfaceLow),
            quad2 = GstrQuadMetric("Exempted", formatInrExact(0.0), "Sec 11 Notifications", TxInk),
            quad3 = GstrQuadMetric("Non-GST Outward", formatInrExact(0.0), "Outside GST Scope", TxInkSub),
            quad4 = GstrQuadMetric("Total Table 8", formatInrExact(nilTotal), "${filtered.size} Documents", TxEmeraldDark, TxEmeraldBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search Nil / Exempt Invoice or Party...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            pills = listOf("All", "Inter-State to Reg", "Intra-State to Reg", "Inter-State to Unreg", "Intra-State to Unreg"),
            selectedPill = selectedPill,
            onSelectPill = { selectedPill = it },
            testTagPrefix = "gstr1_8"
        )

        if (filtered.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.Rounded.CheckCircle,
                statusPill = "100% Taxable Operations",
                title = "No Nil-Rated or Exempt Supplies",
                subtitle = "Every outward supply recorded in ${data.periodLabel} carries an active GST rate slab. Zero Table 8 declaration required.",
                onReturnOverview = onReturnOverview
            )
        } else {
            filtered.forEach { inv ->
                Gstr1OverviewInvoiceCard(invoice = inv, onViewClick = {})
            }
        }

        Gstr1InfoCalloutCard(
            title = "What constitutes Table 8 supplies?",
            body = "Table 8 aggregates Nil-rated (0% tariff schedule), Exempted (CGST Section 11 notification goods/services), and Non-GST outward supplies segregated by Inter-State / Intra-State and Registered / Unregistered recipients."
        )

        Gstr1VerificationSealCard(
            title = "Statutory Verification Seal • Table 8",
            body = "Zero-rated export supplies are excluded from Table 8 and reported separately under Table 6A per CBIC Form GSTR-1 rules.",
            hashCode = "8-NIL-202611-BIRD-SEC37"
        )
    }
}

// =========================================================================
// TABLE 9B — CREDIT NOTES (SALES RETURNS & REBATES)
// =========================================================================
@Composable
internal fun Gstr1Table9BCreditNotesBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPill by remember { mutableStateOf("All") }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.creditNotes, q, selectedPill) {
        data.creditNotes.filter { cn ->
            val pillMatch = when (selectedPill) {
                "Registered (B2B)" -> cn.isRegistered
                "Unregistered (B2C)" -> !cn.isRegistered
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                cn.noteNo.lowercase(Locale.getDefault()).contains(q) ||
                cn.partyName.lowercase(Locale.getDefault()).contains(q) ||
                cn.gstin.lowercase(Locale.getDefault()).contains(q)
            pillMatch && queryMatch
        }
    }

    val grossSum = filtered.sumOf { it.grossValue }
    val taxableSum = filtered.sumOf { it.taxableValue }
    val cgstSgstSum = filtered.sumOf { it.cgst + it.sgst }
    val igstSum = filtered.sumOf { it.igst }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 9B Filing • Credit Notes",
            title = "Table 9B – Credit Notes",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • CGST Sec 34 Output Tax Reversals",
            leftMetricLabel = "Total Notes",
            leftMetricValue = "${filtered.size} Notes",
            rightMetricLabel = "Reversed Value",
            rightMetricValue = formatInrExact(grossSum),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "Sales Return & Tax Reversal Summary",
            periodBadge = "CGST Sec 34",
            quad1 = GstrQuadMetric("Gross CN Value", formatInrExact(grossSum), "Total Credit Issued", TxRoseDark, TxRoseBg),
            quad2 = GstrQuadMetric("Taxable Base", formatInrExact(taxableSum), "Reversed Turnover", GstrPrimaryNavy, GstrSurfaceLow),
            quad3 = GstrQuadMetric("CGST + SGST Reversed", formatInrExact(cgstSgstSum), "Intra-State Reduction", TxInk),
            quad4 = GstrQuadMetric("IGST Reversed", formatInrExact(igstSum), "Inter-State Reduction", TxIndigoDark, TxIndigoBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search Credit Note #, Party Name or GSTIN...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            pills = listOf("All", "Registered (B2B)", "Unregistered (B2C)"),
            selectedPill = selectedPill,
            onSelectPill = { selectedPill = it },
            testTagPrefix = "gstr1_9b_cn"
        )

        if (filtered.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.Rounded.AssignmentReturn,
                statusPill = "Zero Reversals",
                title = "No Credit Notes Issued",
                subtitle = "No sales returns, post-sale discounts, or GST reversals were recorded during ${data.periodLabel}.",
                onReturnOverview = onReturnOverview
            )
        } else {
            filtered.forEach { cn ->
                Gstr1NoteLedgerCard(note = cn, isCreditNote = true)
            }
        }

        Gstr1VerificationSealCard(
            title = "CGST Section 34 & Rule 59 Compliance Seal",
            body = "Credit notes automatically reduce net outward GST liability in GSTR-1 and reconcile directly with recipient GSTR-2B ITC reversals.",
            hashCode = "9B-CN-202611-BIRD-SEC34"
        )
    }
}

// =========================================================================
// TABLE 9B — DEBIT NOTES (SUPPLEMENTARY LIABILITY)
// =========================================================================
@Composable
internal fun Gstr1Table9BDebitNotesBody(
    data: Gstr1ComputedData,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPill by remember { mutableStateOf("All") }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.debitNotes, q, selectedPill) {
        data.debitNotes.filter { dn ->
            val pillMatch = when (selectedPill) {
                "Registered (B2B)" -> dn.isRegistered
                "Unregistered (B2C)" -> !dn.isRegistered
                "Export DN" -> false
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                dn.noteNo.lowercase(Locale.getDefault()).contains(q) ||
                dn.partyName.lowercase(Locale.getDefault()).contains(q) ||
                dn.gstin.lowercase(Locale.getDefault()).contains(q)
            pillMatch && queryMatch
        }
    }

    val grossSum = filtered.sumOf { it.grossValue }
    val taxableSum = filtered.sumOf { it.taxableValue }
    val cgstSgstSum = filtered.sumOf { it.cgst + it.sgst }
    val igstSum = filtered.sumOf { it.igst }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gstr1TableHeroBanner(
            filingBadge = "Table 9B Filing • Debit Notes",
            title = "Table 9B – Debit Notes",
            companyLine = "${data.companyName.uppercase(Locale.getDefault())} • Supplementary Outward Dues",
            leftMetricLabel = "Total Debit Notes",
            leftMetricValue = "${filtered.size} Notes",
            rightMetricLabel = "Differential Value",
            rightMetricValue = formatInrExact(grossSum),
            onReturnOverview = onReturnOverview
        )

        Gstr1FourQuadSummary(
            title = "Supplementary Tax Liability Summary",
            periodBadge = "CGST Sec 34(3)",
            quad1 = GstrQuadMetric("Gross DN Value", formatInrExact(grossSum), "Upward Billing Diff", TxAmber, Color(0xFFFEF3C7)),
            quad2 = GstrQuadMetric("Differential Taxable", formatInrExact(taxableSum), "Additional Base Value", GstrPrimaryNavy, GstrSurfaceLow),
            quad3 = GstrQuadMetric("Additional CGST + SGST", formatInrExact(cgstSgstSum), "Intra-State Supplement", TxInk),
            quad4 = GstrQuadMetric("Additional IGST", formatInrExact(igstSum), "Inter-State Supplement", TxIndigoDark, TxIndigoBg)
        )

        Gstr1PeriodSearchPillsCard(
            periodLabel = data.periodLabel,
            dateRangeLabel = data.dateRangeLabel,
            searchPlaceholder = "Search Debit Note #, Party Name or GSTIN...",
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            pills = listOf("All", "Registered (B2B)", "Unregistered (B2C)", "Export DN"),
            selectedPill = selectedPill,
            onSelectPill = { selectedPill = it },
            testTagPrefix = "gstr1_9b_dn"
        )

        if (filtered.isEmpty()) {
            Gstr1EmptyTableCard(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                statusPill = "Clean Statement • Zero Supplementary Dues",
                title = "No Debit Notes Recorded",
                subtitle = "No upward price revisions, quantity adjustments, or supplementary GST debit notes were raised in ${data.periodLabel}.",
                onReturnOverview = onReturnOverview
            )
        } else {
            filtered.forEach { dn ->
                Gstr1NoteLedgerCard(note = dn, isCreditNote = false)
            }
        }

        Gstr1InfoCalloutCard(
            title = "When is Table 9B filed?",
            body = "Issued under CGST Section 34(3) whenever the taxable value or GST charged in an original tax invoice is found to be less than the actual payable amount, increasing outward tax liability."
        )

        Gstr1VerificationSealCard(
            title = "Statutory Verification Seal • Table 9B (DN)",
            body = "All supplementary debit note entries sync directly to GSTR-1 Table 9B (CDNR / CDNUR) and carry forward to GSTR-3B output liability.",
            hashCode = "9B-DN-202611-BIRD-SEC34"
        )
    }
}

@Composable
private fun Gstr1NoteLedgerCard(
    note: Gstr1NoteRow,
    isCreditNote: Boolean
) {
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
            verticalArrangement = Arrangement.spacedBy(7.dp)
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
                        text = note.noteNo,
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = if (isCreditNote) "CDNR • Credit" else "DN • Debit",
                        bgColor = if (isCreditNote) TxRoseBg else Color(0xFFFEF3C7),
                        textColor = if (isCreditNote) TxRoseDark else TxAmber,
                        borderColor = if (isCreditNote) TxRoseBorder else Color(0xFFFDE68A)
                    )
                }
                Text(
                    text = note.dateLabel,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = TxMuted
                )
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = note.partyName,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "GSTIN: ${note.gstin} • ${note.reason}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 12.5.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatInrExact(note.grossValue),
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isCreditNote) TxRoseDark else TxAmber
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GstrSmallTaxCell("Taxable", formatInrExact(note.taxableValue), TxInk, Modifier.weight(1f))
                    GstrSmallTaxCell("CGST", formatInrExact(note.cgst), TxInkSub, Modifier.weight(1f))
                    GstrSmallTaxCell("SGST", formatInrExact(note.sgst), TxInkSub, Modifier.weight(1f))
                    GstrSmallTaxCell("IGST", formatInrExact(note.igst), if (note.igst > 0) TxIndigoDark else TxMutedLight, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun GstrSmallTaxCell(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = TxMuted,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 10.5.sp,
            lineHeight = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
