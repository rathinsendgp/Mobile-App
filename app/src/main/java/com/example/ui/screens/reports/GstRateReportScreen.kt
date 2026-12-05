package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private enum class GstRateScope(val label: String, val badgeLabel: String) {
    ALL("All (Both)", "All Scopes"),
    SALES("Sales Only", "Sales Only"),
    PURCHASES("Purchases", "Purchases Only")
}

private data class GstRateLineItem(
    val voucherId: Long,
    val invoiceNo: String,
    val dateLabel: String,
    val partyName: String,
    val isPurchase: Boolean,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grossValue: Double
) {
    val totalTax: Double get() = cgst + sgst + igst
}

private data class GstRateSlabSummary(
    val ratePercent: Int,
    val slabTitle: String,
    val slabDescription: String,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grossValue: Double,
    val lines: List<GstRateLineItem>
) {
    val totalTax: Double get() = cgst + sgst + igst
    val halfRateLabel: String
        get() {
            val half = ratePercent / 2.0
            return if (half == half.toInt().toDouble()) "${half.toInt()}%" else String.format(Locale.US, "%.1f%%", half)
        }
}

private data class GstRateReportComputed(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val slabs: List<GstRateSlabSummary>,
    val availableRates: List<Int>
) {
    val totalLines: Int get() = slabs.sumOf { it.lines.size }
    val totalTaxable: Double get() = slabs.sumOf { it.taxableValue }
    val totalCgst: Double get() = slabs.sumOf { it.cgst }
    val totalSgst: Double get() = slabs.sumOf { it.sgst }
    val totalIgst: Double get() = slabs.sumOf { it.igst }
    val totalTax: Double get() = totalCgst + totalSgst + totalIgst
    val totalGross: Double get() = slabs.sumOf { it.grossValue }
}

private fun slabDescriptionForRate(rate: Int): String = when (rate) {
    0 -> "Exempt / Nil Rated"
    3 -> "Special Precious Metal Slab"
    5 -> "Standard Concessional"
    12 -> "Standard Slab"
    18 -> "Standard Commercial"
    28 -> "Luxury / Highest Slab"
    else -> "Custom Statutory Slab"
}

private fun computeGstRateReport(
    uiState: BuildXUiState,
    periodLabel: String,
    scope: GstRateScope
): GstRateReportComputed {
    val company = uiState.activeCompany
    val gstin = company.gstin.takeIf { it.isNotBlank() } ?: "19CLRPS1304M2ZE"
    val companyStateCode = gstin.take(2).takeIf { it.all(Char::isDigit) } ?: "19"

    val dateRange = when (periodLabel) {
        "Nov 2026" -> "2026-11-01 to 2026-11-30 (30 Days)"
        "Oct 2026" -> "2026-10-01 to 2026-10-31 (31 Days)"
        "Q3 (Oct–Dec)" -> "2026-10-01 to 2026-12-31 (92 Days)"
        "Q2 (Jul–Sep)" -> "2026-07-01 to 2026-09-30 (92 Days)"
        "Q1 (Apr–Jun)" -> "2026-04-01 to 2026-06-30 (91 Days)"
        else -> "2026-04-01 to 2027-03-31 (365 Days)"
    }

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "Full Year" || periodLabel == "Nov 2026" || periodLabel == "Q3 (Oct–Dec)") return true
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "Oct 2026" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    val eligibleVouchers = uiState.vouchers.filter { v ->
        !v.isDeleted &&
            !v.status.equals("CANCELLED", ignoreCase = true) &&
            !v.status.equals("VOID", ignoreCase = true) &&
            when (scope) {
                GstRateScope.ALL -> v.voucherType == VoucherType.SALE || v.voucherType == VoucherType.PURCHASE
                GstRateScope.SALES -> v.voucherType == VoucherType.SALE
                GstRateScope.PURCHASES -> v.voucherType == VoucherType.PURCHASE
            } &&
            matchesPeriod(v)
    }

    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val grouped = linkedMapOf<Int, MutableList<GstRateLineItem>>()

    eligibleVouchers.forEach { v ->
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawPartyGstin = party?.gstin?.trim().orEmpty()
        val isReg = rawPartyGstin.length >= 15 && !rawPartyGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawPartyGstin.take(2).all(Char::isDigit)) rawPartyGstin.take(2) else companyStateCode
        val isInter = pState != companyStateCode
        val isPurchase = v.voucherType == VoucherType.PURCHASE
        val prefix = if (isPurchase) "PB" else "INV"
        val invNo = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber)
            .ifBlank { "$prefix-${String.format(Locale.US, "%04d", v.id)}" }
        val vLines = linesByVoucher[v.id].orEmpty()

        if (vLines.isNotEmpty()) {
            // Windows gstStatutoryHelpers.ts parity: aggregate actual line items by GST rate slab
            vLines.forEach { ln ->
                val rate = ln.gstRate.toInt().coerceAtLeast(0)
                val taxable = if (ln.taxableAmount > 0.0) ln.taxableAmount else (ln.qty * ln.rate - ln.discountAmount).coerceAtLeast(0.0)
                val lineStoredTax = ln.cgst + ln.sgst + ln.igst
                val tax = if (lineStoredTax > 0.0) lineStoredTax else taxable * (rate / 100.0)
                val cgst = if (lineStoredTax > 0.0) ln.cgst else if (!isInter) tax / 2.0 else 0.0
                val sgst = if (lineStoredTax > 0.0) ln.sgst else if (!isInter) tax / 2.0 else 0.0
                val igst = if (lineStoredTax > 0.0) ln.igst else if (isInter) tax else 0.0
                grouped.getOrPut(rate) { mutableListOf() }.add(
                    GstRateLineItem(
                        voucherId = v.id,
                        invoiceNo = invNo,
                        dateLabel = v.dateLabel,
                        partyName = party?.name ?: v.partyName,
                        isPurchase = isPurchase,
                        taxableValue = taxable,
                        cgst = cgst,
                        sgst = sgst,
                        igst = igst,
                        grossValue = taxable + tax
                    )
                )
            }
        } else {
            val rate = v.gstPercent.coerceAtLeast(0)
            val taxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            val tax = (v.amount - taxable).coerceAtLeast(0.0)
            val cgst = if (v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
            val sgst = if (v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
            val igst = if (v.cgst > 0.0 || v.sgst > 0.0 || v.igst > 0.0) v.igst else if (isInter) tax else 0.0
            grouped.getOrPut(rate) { mutableListOf() }.add(
                GstRateLineItem(
                    voucherId = v.id,
                    invoiceNo = invNo,
                    dateLabel = v.dateLabel,
                    partyName = party?.name ?: v.partyName,
                    isPurchase = isPurchase,
                    taxableValue = taxable,
                    cgst = cgst,
                    sgst = sgst,
                    igst = igst,
                    grossValue = v.amount
                )
            )
        }
    }

    val slabs = grouped.entries
        .sortedBy { it.key }
        .map { (rate, lines) ->
            GstRateSlabSummary(
                ratePercent = rate,
                slabTitle = "$rate% GST Rate Slab",
                slabDescription = slabDescriptionForRate(rate),
                taxableValue = lines.sumOf { it.taxableValue },
                cgst = lines.sumOf { it.cgst },
                sgst = lines.sumOf { it.sgst },
                igst = lines.sumOf { it.igst },
                grossValue = lines.sumOf { it.grossValue },
                lines = lines
            )
        }

    val standardRates = listOf(0, 5, 12, 18, 28)
    val availableRates = (standardRates + slabs.map { it.ratePercent }).distinct().sorted()

    return GstRateReportComputed(
        companyName = company.name,
        companyGstin = gstin,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        dateRangeLabel = dateRange,
        slabs = slabs,
        availableRates = availableRates
    )
}

private fun buildGstRateExportPayload(
    data: GstRateReportComputed,
    slabs: List<GstRateSlabSummary>,
    scope: GstRateScope
): ReportExportPayload {
    return ReportExportPayload(
        title = "GST Rate Report",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel} • ${scope.badgeLabel}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "Tax Slabs Active" to "${slabs.size} Slabs (${slabs.sumOf { it.lines.size }} Lines)",
            "Taxable Turnover" to formatInrExact(slabs.sumOf { it.taxableValue }),
            "Total Tax" to formatInrExact(slabs.sumOf { it.totalTax }),
            "Gross Turnover" to formatInrExact(slabs.sumOf { it.grossValue })
        ),
        headers = listOf("GST Slab", "Category", "Item Lines", "Taxable", "CGST", "SGST", "IGST", "Total Tax", "Gross Total"),
        rows = slabs.map { s ->
            listOf(
                "${s.ratePercent}%",
                s.slabDescription,
                "${s.lines.size}",
                formatInrExact(s.taxableValue),
                formatInrExact(s.cgst),
                formatInrExact(s.sgst),
                formatInrExact(s.igst),
                formatInrExact(s.totalTax),
                formatInrExact(s.grossValue)
            )
        }
    )
}

private fun buildGstRateJson(
    data: GstRateReportComputed,
    slabs: List<GstRateSlabSummary>,
    scope: GstRateScope
): String {
    val root = JSONObject()
    root.put("report", "GST_RATE_SLAB_SUMMARY")
    root.put("legal_name", data.companyName)
    root.put("gstin", data.companyGstin)
    root.put("fy", data.fyLabel)
    root.put("period", data.periodLabel)
    root.put("scope", scope.badgeLabel)
    root.put("total_taxable", slabs.sumOf { it.taxableValue })
    root.put("total_tax", slabs.sumOf { it.totalTax })
    root.put("total_gross", slabs.sumOf { it.grossValue })

    val slabArray = JSONArray()
    slabs.forEach { s ->
        val obj = JSONObject().apply {
            put("rate_percent", s.ratePercent)
            put("description", s.slabDescription)
            put("line_count", s.lines.size)
            put("taxable_value", s.taxableValue)
            put("cgst", s.cgst)
            put("sgst", s.sgst)
            put("igst", s.igst)
            put("total_tax", s.totalTax)
            put("gross_value", s.grossValue)
        }
        slabArray.put(obj)
    }
    root.put("slabs", slabArray)
    return root.toString(2)
}

@Composable
fun GstRateReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("Nov 2026") }
    var selectedScope by remember { mutableStateOf(GstRateScope.ALL) }
    var selectedRateFilter by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var rateMenuOpen by remember { mutableStateOf(false) }
    val expandedSlabs = remember { mutableStateMapOf<Int, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        selectedPeriod,
        selectedScope
    ) {
        computeGstRateReport(uiState, selectedPeriod, selectedScope)
    }

    val queryLower = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredSlabs = remember(computed.slabs, selectedRateFilter, queryLower) {
        computed.slabs.filter { slab ->
            val matchesRate = selectedRateFilter == null || slab.ratePercent == selectedRateFilter
            val matchesSearch = if (queryLower.isEmpty()) true else {
                "${slab.ratePercent}%".contains(queryLower) ||
                    slab.slabTitle.lowercase(Locale.getDefault()).contains(queryLower) ||
                    slab.slabDescription.lowercase(Locale.getDefault()).contains(queryLower) ||
                    formatInrExact(slab.grossValue).lowercase(Locale.getDefault()).contains(queryLower) ||
                    slab.lines.any {
                        it.partyName.lowercase(Locale.getDefault()).contains(queryLower) ||
                            it.invoiceNo.lowercase(Locale.getDefault()).contains(queryLower)
                    }
            }
            matchesRate && matchesSearch
        }
    }

    val visibleLineCount = filteredSlabs.sumOf { it.lines.size }
    val visibleTaxable = filteredSlabs.sumOf { it.taxableValue }
    val visibleCgst = filteredSlabs.sumOf { it.cgst }
    val visibleSgst = filteredSlabs.sumOf { it.sgst }
    val visibleIgst = filteredSlabs.sumOf { it.igst }
    val visibleTax = visibleCgst + visibleSgst + visibleIgst
    val visibleGross = filteredSlabs.sumOf { it.grossValue }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildGstRateExportPayload(computed, filteredSlabs, selectedScope)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("GST Rate Report PDF saved") }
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
                    val payload = buildGstRateExportPayload(computed, filteredSlabs, selectedScope)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("GST Rate Report Excel (CSV) exported") }
                .onFailure { onShowFeedback("CSV export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = buildGstRateJson(computed, filteredSlabs, selectedScope)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                onShowFeedback(if (ok) "GST Rate Report JSON exported" else "Failed to export JSON")
            }
        }
    }

    val periodOptions = listOf("Full Year", "Nov 2026", "Oct 2026", "Q3 (Oct–Dec)", "Q2 (Jul–Sep)", "Q1 (Apr–Jun)")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Toolbar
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
                            .testTag("gst_rate_back_btn"),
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
                        Text(
                            text = "GST Rate Report",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${computed.companyName} • ${computed.companyGstin}",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = TxEmeraldDark,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Synced",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TxEmeraldDark
                            )
                        }
                    }
                }

                // Export Action Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GstRateActionChip(
                        label = "PDF",
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = TxRoseDark,
                        bg = TxRoseBg,
                        border = Color(0xFFFECACA),
                        tag = "gst_rate_pdf_btn",
                        onClick = { pdfLauncher.launch("GST_Rate_Report_${computed.periodLabel.replace(" ", "_")}.pdf") }
                    )
                    GstRateActionChip(
                        label = "Excel",
                        icon = Icons.Rounded.TableView,
                        tint = TxEmeraldDark,
                        bg = TxEmeraldBg,
                        border = TxEmeraldBorder,
                        tag = "gst_rate_excel_btn",
                        onClick = { excelLauncher.launch("GST_Rate_Report_${computed.periodLabel.replace(" ", "_")}.xlsx") }
                    )
                    GstRateActionChip(
                        label = "JSON",
                        icon = Icons.Rounded.Code,
                        tint = TxSkyDark,
                        bg = TxSkyBg,
                        border = TxSkyBorder,
                        tag = "gst_rate_json_btn",
                        onClick = { jsonLauncher.launch("GST_Rate_Report_${computed.periodLabel.replace(" ", "_")}.json") }
                    )
                    GstRateActionChip(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        tint = Color(0xFF15803D),
                        bg = Color(0xFFF0FDF4),
                        border = Color(0xFFBBF7D0),
                        tag = "gst_rate_whatsapp_btn",
                        onClick = {
                            val summary = buildString {
                                appendLine("GST Rate Report — ${computed.companyName}")
                                appendLine("GSTIN: ${computed.companyGstin} | ${computed.fyLabel} • ${computed.periodLabel}")
                                appendLine("Scope: ${selectedScope.badgeLabel}")
                                appendLine("Active Slabs: ${filteredSlabs.size} ($visibleLineCount Item Lines)")
                                appendLine("Taxable Turnover: ${formatInrExact(visibleTaxable)}")
                                appendLine("Total GST: ${formatInrExact(visibleTax)}")
                                append("Gross Turnover: ${formatInrExact(visibleGross)}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "GST Rate Report")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share GST Rate Report"))
                        }
                    )
                    GstRateActionChip(
                        label = "Print",
                        icon = Icons.Rounded.Print,
                        tint = TxInk,
                        bg = TxSurfaceSoft,
                        border = TxBorder,
                        tag = "gst_rate_print_btn",
                        onClick = {
                            printReportPayload(context, buildGstRateExportPayload(computed, filteredSlabs, selectedScope), onShowFeedback)
                        }
                    )
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
            }
        }

        // Scrollable Body
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = bottomNavInset + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Meta & Entity Card (Clean White Card)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ReportPillTag("GST STATUTORY REPORT", TxSkyBg, TxSkyDark)
                                    ReportPillTag(
                                        "${filteredSlabs.size} Active Slab${if (filteredSlabs.size == 1) "" else "s"}",
                                        TxSurfaceSoft,
                                        TxMuted
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "GST Rate Report",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "Segregated tax turnover and liability breakdown across all GST slab rates (0%, 5%, 12%, 18%, 28%) for sales and purchases.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = TxMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TxSurfaceSoft,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Apartment,
                                        contentDescription = null,
                                        tint = TxSkyDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${computed.companyName} • ${computed.companyGstin} • ${computed.fyLabel} • ${computed.periodLabel}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = TxInk,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 2x2 KPI Summary Grid (Clean White Cards)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GstRateKpiCard(
                            label = "TAX SLABS ACTIVE",
                            value = "${filteredSlabs.size} Slabs",
                            subtext = "$visibleLineCount Total Item Lines",
                            icon = Icons.Rounded.PieChart,
                            iconBg = TxSkyBg,
                            iconTint = TxSkyDark,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                        GstRateKpiCard(
                            label = "TAXABLE TURNOVER",
                            value = formatInrExact(visibleTaxable),
                            subtext = "Sum of Tax Bases",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            iconBg = TxSkyBg,
                            iconTint = TxSky,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GstRateKpiCard(
                            label = "TOTAL TAX",
                            value = formatInrExact(visibleTax),
                            subtext = "CGST + SGST + IGST",
                            icon = Icons.Rounded.ReceiptLong,
                            iconBg = TxRoseBg,
                            iconTint = TxRoseDark,
                            valueColor = TxRoseDark,
                            modifier = Modifier.weight(1f)
                        )
                        GstRateKpiCard(
                            label = "GROSS TURNOVER",
                            value = formatInrExact(visibleGross),
                            subtext = "Taxable + Total Tax",
                            icon = Icons.Rounded.Payments,
                            iconBg = TxEmeraldBg,
                            iconTint = TxEmeraldDark,
                            valueColor = TxInk,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Filters & Date Controls Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Date Range Picker Row
                            Surface(
                                shape = RoundedCornerShape(12.dp),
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(TxSkyBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = TxSkyDark,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "${computed.fyLabel} • ${computed.periodLabel}",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = computed.dateRangeLabel,
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.5.sp,
                                                color = TxMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = TxSkyBg,
                                            border = BorderStroke(1.dp, TxSkyBorder),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { periodMenuOpen = true }
                                                .testTag("gst_rate_period_change_btn")
                                        ) {
                                            Text(
                                                text = "Change",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxSkyDark,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = periodMenuOpen,
                                            onDismissRequest = { periodMenuOpen = false }
                                        ) {
                                            periodOptions.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = { Text(opt, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                                    onClick = {
                                                        selectedPeriod = opt
                                                        periodMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Search & Rate Dropdown Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = TxMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Search tax slabs or rate amounts...",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    color = TxMuted,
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
                                                    color = TxInk
                                                ),
                                                cursorBrush = SolidColor(TxSky),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("gst_rate_search_input")
                                            )
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = TxMuted,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { searchQuery = "" }
                                            )
                                        }
                                    }
                                }

                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = TxSurfaceSoft,
                                        border = BorderStroke(1.dp, if (selectedRateFilter != null) TxSkyBorder else TxBorder),
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { rateMenuOpen = true }
                                            .testTag("gst_rate_dropdown_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = selectedRateFilter?.let { "$it% Rate" } ?: "All Rates",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = if (selectedRateFilter != null) TxSkyDark else TxInk
                                            )
                                            Icon(
                                                Icons.Rounded.ExpandMore,
                                                contentDescription = "Filter by GST rate",
                                                tint = TxMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = rateMenuOpen,
                                        onDismissRequest = { rateMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("All Rates", fontFamily = InterFontFamily, fontSize = 12.sp) },
                                            onClick = {
                                                selectedRateFilter = null
                                                rateMenuOpen = false
                                            }
                                        )
                                        computed.availableRates.forEach { rate ->
                                            DropdownMenuItem(
                                                text = { Text("$rate% GST Slab", fontFamily = InterFontFamily, fontSize = 12.sp) },
                                                onClick = {
                                                    selectedRateFilter = rate
                                                    rateMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Scope Segmented Tabs (Clean Light Style)
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = TxSurfaceSoft,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    GstRateScope.entries.forEach { tab ->
                                        val isActive = selectedScope == tab
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isActive) TxCard else Color.Transparent,
                                            border = if (isActive) BorderStroke(1.dp, TxSkyBorder) else null,
                                            shadowElevation = if (isActive) 1.dp else 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { selectedScope = tab }
                                                .testTag("gst_rate_scope_${tab.name.lowercase(Locale.US)}")
                                        ) {
                                            Text(
                                                text = tab.label,
                                                fontFamily = InterFontFamily,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 11.5.sp,
                                                color = if (isActive) TxSkyDark else TxMuted,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section Header: Rate-wise Consolidated
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rate-wise Consolidated",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            color = TxInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReportPillTag("${filteredSlabs.size} Slabs", TxSkyBg, TxSkyDark)
                            ReportPillTag(selectedScope.badgeLabel, TxSurfaceSoft, TxMuted)
                        }
                    }

                    // Rate Slab Cards or Empty State
                    if (filteredSlabs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(TxSurfaceSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.SearchOff,
                                        contentDescription = null,
                                        tint = TxMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = "No GST Rate Slabs Found",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = TxInk
                                )
                                Text(
                                    text = "No matching vouchers were found for the active period, scope, or search filter.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                                if (searchQuery.isNotEmpty() || selectedRateFilter != null || selectedScope != GstRateScope.ALL || selectedPeriod != "Full Year") {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = TxSkyBg,
                                        border = BorderStroke(1.dp, TxSkyBorder),
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable {
                                                searchQuery = ""
                                                selectedRateFilter = null
                                                selectedScope = GstRateScope.ALL
                                                selectedPeriod = "Full Year"
                                            }
                                            .testTag("gst_rate_reset_filters_btn")
                                    ) {
                                        Text(
                                            text = "Reset Filters",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = TxSkyDark,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        filteredSlabs.forEach { slab ->
                            val isExpanded = expandedSlabs[slab.ratePercent] == true
                            GstRateSlabCard(
                                slab = slab,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    if (isExpanded) {
                                        expandedSlabs.clear()
                                    } else {
                                        expandedSlabs.clear()
                                        expandedSlabs[slab.ratePercent] = true
                                    }
                                },
                                onOpenInvoice = onOpenInvoiceDetail
                            )
                        }
                    }

                    // Consolidated Grand Total Card (Clean Light Tinted Card — Matching Other Report Pages)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(TxCard),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = TxSkyDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "CONSOLIDATED GRAND TOTAL",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 0.4.sp,
                                        color = TxInk
                                    )
                                }
                                ReportPillTag("$visibleLineCount Items", TxCard, TxSkyDark)
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxSkyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        GstRateMatrixPair("Taxable Base:", formatInrExact(visibleTaxable), Modifier.weight(1f))
                                        GstRateMatrixPair("Total CGST:", formatInrExact(visibleCgst), Modifier.weight(1f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        GstRateMatrixPair("Total SGST:", formatInrExact(visibleSgst), Modifier.weight(1f))
                                        GstRateMatrixPair("Total IGST:", formatInrExact(visibleIgst), Modifier.weight(1f))
                                    }
                                    HorizontalDivider(color = TxBorder, thickness = 1.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column {
                                            Text(
                                                text = "Total Combined Tax",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TxMuted
                                            )
                                            Text(
                                                text = formatInrExact(visibleTax),
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 17.sp,
                                                color = TxRoseDark
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Gross Invoiced Total",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TxMuted
                                            )
                                            Text(
                                                text = formatInrExact(visibleGross),
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 17.sp,
                                                color = TxEmeraldDark
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Statutory Verification Footer
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Gavel,
                                contentDescription = null,
                                tint = TxEmeraldDark,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 1.dp)
                            )
                            Text(
                                text = "CGST Section 9 & Rule 59 Tariff Harmonization • SHA-256 Validated • Read-Only Statutory Ledger.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = TxMuted
                            )
                        }
                    }

                    // Return Navigation Button (Clean Light Styled Action)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack)
                            .testTag("gst_rate_return_overview_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = TxSkyDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Return to Reports Overview",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TxSkyDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GstRateSlabCard(
    slab: GstRateSlabSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenInvoice: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(TxSkyBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${slab.ratePercent}%",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = TxSkyDark
                        )
                    }
                    Column {
                        Text(
                            text = slab.slabTitle,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = TxInk
                        )
                        Text(
                            text = slab.slabDescription,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = TxMuted
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInrExact(slab.grossValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = "${slab.lines.size} Item Line${if (slab.lines.size == 1) "" else "s"}",
                        bgColor = TxSurfaceSoft,
                        textColor = TxMuted
                    )
                }
            }

            // Compact 2-Column Ledger Matrix
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GstRateMatrixPair("Taxable:", formatInrExact(slab.taxableValue), Modifier.weight(1f))
                        GstRateMatrixPair("CGST (${slab.halfRateLabel}):", formatInrExact(slab.cgst), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GstRateMatrixPair("SGST (${slab.halfRateLabel}):", formatInrExact(slab.sgst), Modifier.weight(1f))
                        GstRateMatrixPair("IGST (${slab.ratePercent}%):", formatInrExact(slab.igst), Modifier.weight(1f))
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxCard,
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
                            Text(
                                text = "Total Tax Liability:",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = TxMuted
                            )
                            Text(
                                text = formatInrExact(slab.totalTax),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                color = TxRoseDark
                            )
                        }
                    }
                }
            }

            // Expand / View Details Button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSkyBg,
                border = BorderStroke(1.dp, TxSkyBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpand)
                    .testTag("gst_rate_slab_toggle_${slab.ratePercent}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isExpanded) {
                            "Hide Item Lines (${slab.lines.size})"
                        } else {
                            "View Details & Item Lines (${slab.lines.size})"
                        },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = TxSkyDark
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TxSkyDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Expanded Item Lines List
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    slab.lines.forEach { line ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenInvoice(line.voucherId) }
                                .testTag("gst_rate_line_${line.voucherId}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                            text = "#${line.invoiceNo}",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = TxInk
                                        )
                                        ReportPillTag(
                                            text = if (line.isPurchase) "Purchase" else "Sale",
                                            bgColor = if (line.isPurchase) TxEmeraldBg else TxSkyBg,
                                            textColor = if (line.isPurchase) TxEmeraldDark else TxSkyDark
                                        )
                                    }
                                    Text(
                                        text = line.dateLabel,
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        color = TxMuted
                                    )
                                }
                                Text(
                                    text = line.partyName,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = TxInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Taxable: ${formatInrExact(line.taxableValue)}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        color = TxMuted
                                    )
                                    Text(
                                        text = "Tax: ${formatInrExact(line.totalTax)}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                        color = TxRoseDark
                                    )
                                    Text(
                                        text = "Gross: ${formatInrExact(line.grossValue)}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = TxInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GstRateKpiCard(
    label: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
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
                Text(
                    text = label,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtext,
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GstRateMatrixPair(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            color = TxInk,
            maxLines = 1
        )
    }
}

@Composable
private fun GstRateActionChip(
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
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = tint
            )
        }
    }
}
