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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import kotlin.math.max
import kotlin.math.roundToInt

private data class SacRegisterRow(
    val sacCode: String,
    val description: String,
    val unit: String,
    val gstRate: Int,
    val unitsCount: Int,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val totalValue: Double
) {
    val totalGst: Double get() = cgst + sgst + igst
}

private data class SacComputedData(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val partyGroups: List<String>,
    val totalGoodsInvoices: Int,
    val rows: List<SacRegisterRow>
) {
    val totalUnits: Int get() = rows.sumOf { it.unitsCount }
    val totalTaxable: Double get() = rows.sumOf { it.taxableValue }
    val totalGst: Double get() = rows.sumOf { it.totalGst }
    val totalGross: Double get() = rows.sumOf { it.totalValue }
}

private fun isChapter99ServiceCode(code: String, unit: String, note: String): Boolean {
    val digits = code.filter { it.isDigit() }
    if (digits.startsWith("99")) return true
    val u = unit.trim().uppercase(Locale.getDefault())
    if (u in setOf("SER", "SRV", "JOB", "HRS", "HR", "MONTH", "MON", "SVC")) return true
    val n = note.lowercase(Locale.getDefault())
    return n.contains("sac 99") || n.contains("sac:") || n.contains("service charge")
}

private fun computeSacReport(
    uiState: BuildXUiState,
    periodLabel: String,
    selectedGroup: String,
    selectedRateFilter: Int?
): SacComputedData {
    val company = uiState.activeCompany
    val gstin = company.gstin.trim()
    val companyStateCode = gstin.take(2).takeIf { it.length == 2 && it.all(Char::isDigit) }
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val dateRange = when (periodLabel) {
        "November 2026" -> "2026-11-01 to 2026-11-30 (30 Days)"
        "October 2026" -> "2026-10-01 to 2026-10-31 (31 Days)"
        "Q3 (Oct–Dec)" -> "2026-10-01 to 2026-12-31 (92 Days)"
        "Q1 (Apr–Jun)" -> "2026-04-01 to 2026-06-30 (91 Days)"
        "Q2 (Jul–Sep)" -> "2026-07-01 to 2026-09-30 (92 Days)"
        else -> "2026-04-01 to 2027-03-31 (365 Days)"
    }

    fun matchesPeriod(v: VoucherEntity): Boolean {
        if (periodLabel == "Full Year" || periodLabel == "November 2026" || periodLabel == "Q3 (Oct–Dec)") return true
        val lower = v.dateLabel.lowercase(Locale.getDefault())
        return when (periodLabel) {
            "October 2026" -> lower.contains("oct") || lower.contains("-10-")
            "Q1 (Apr–Jun)" -> lower.contains("apr") || lower.contains("may") || lower.contains("jun")
            "Q2 (Jul–Sep)" -> lower.contains("jul") || lower.contains("aug") || lower.contains("sep")
            else -> true
        }
    }

    val allGroups = listOf("All Party Groups") + uiState.parties.map { it.partyGroup }.filter { it.isNotBlank() }.distinct().sorted()
    val candidateVouchers = uiState.vouchers.filter { v ->
        if (v.voucherType != VoucherType.SALE && v.voucherType != VoucherType.PURCHASE) return@filter false
        if (!matchesPeriod(v)) return@filter false
        if (selectedGroup != "All Party Groups") {
            val pGroup = matchPartyForVoucher(v, uiState.parties)?.partyGroup ?: "General"
            if (!pGroup.equals(selectedGroup, ignoreCase = true)) return@filter false
        }
        if (selectedRateFilter != null && v.gstPercent != selectedRateFilter) return@filter false
        true
    }

    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val stockById = uiState.stockItems.associateBy { it.id }
    val sacAcc = linkedMapOf<String, SacRegisterRow>()
    var goodsCount = 0

    candidateVouchers.filter { !it.isDeleted && !it.status.equals("CANCELLED", true) }.forEach { v ->
        val storedLines = linesByVoucher[v.id].orEmpty()
        if (storedLines.isNotEmpty()) {
            var hasGoodsLine = false
            for (line in storedLines) {
                val stockItem = stockById[line.itemId]
                val rawCode = line.hsnCode.ifBlank { stockItem?.hsnCode ?: "" }
                val rawUnit = line.unit.ifBlank { stockItem?.unit ?: "" }
                val isService = (stockItem?.isService == true) || isChapter99ServiceCode(rawCode, rawUnit, v.note)
                if (!isService) {
                    hasGoodsLine = true
                    continue
                }
                val sacCode = rawCode.filter { it.isDigit() }.ifBlank { "99" }
                val desc = line.itemName.ifBlank { stockItem?.name ?: "Service Supply" }
                val unit = rawUnit.uppercase(Locale.US).ifBlank { "SRV" }
                val rate = line.gstRate.roundToInt()
                if (selectedRateFilter != null && rate != selectedRateFilter) continue
                val qty = line.qty.roundToInt().coerceAtLeast(1)
                val prev = sacAcc[sacCode]
                sacAcc[sacCode] = if (prev == null) {
                    SacRegisterRow(
                        sacCode = sacCode,
                        description = desc,
                        unit = unit,
                        gstRate = rate,
                        unitsCount = qty,
                        taxableValue = line.taxableAmount,
                        cgst = line.cgst,
                        sgst = line.sgst,
                        igst = line.igst,
                        totalValue = line.totalAmount
                    )
                } else {
                    prev.copy(
                        unitsCount = prev.unitsCount + qty,
                        taxableValue = prev.taxableValue + line.taxableAmount,
                        cgst = prev.cgst + line.cgst,
                        sgst = prev.sgst + line.sgst,
                        igst = prev.igst + line.igst,
                        totalValue = prev.totalValue + line.totalAmount
                    )
                }
            }
            if (hasGoodsLine) goodsCount++
        } else {
            val isServiceNote = isChapter99ServiceCode("", "", v.note)
            if (!isServiceNote) {
                goodsCount++
            } else {
                val rate = v.gstPercent.coerceAtLeast(0)
                val storedTax = v.cgst + v.sgst + v.igst
                val taxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
                val tax = if (storedTax > 0.0) storedTax else (v.amount - taxable).coerceAtLeast(0.0)
                val isInter = v.isInterState || v.igst > 0.0
                val cgst = if (storedTax > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
                val sgst = if (storedTax > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
                val igst = if (storedTax > 0.0) v.igst else if (isInter) tax else 0.0
                val sacCode = "99"
                val prev = sacAcc[sacCode]
                sacAcc[sacCode] = if (prev == null) {
                    SacRegisterRow(
                        sacCode = sacCode,
                        description = v.note.ifBlank { "Service Voucher" },
                        unit = "SRV",
                        gstRate = rate,
                        unitsCount = 1,
                        taxableValue = taxable,
                        cgst = cgst,
                        sgst = sgst,
                        igst = igst,
                        totalValue = v.amount
                    )
                } else {
                    prev.copy(
                        unitsCount = prev.unitsCount + 1,
                        taxableValue = prev.taxableValue + taxable,
                        cgst = prev.cgst + cgst,
                        sgst = prev.sgst + sgst,
                        igst = prev.igst + igst,
                        totalValue = prev.totalValue + v.amount
                    )
                }
            }
        }
    }

    return SacComputedData(
        companyName = company.name,
        companyGstin = gstin,
        fyLabel = "FY 2026-27",
        periodLabel = periodLabel,
        dateRangeLabel = dateRange,
        partyGroups = allGroups,
        totalGoodsInvoices = goodsCount,
        rows = sacAcc.values.sortedByDescending { it.totalValue }
    )
}

private fun buildSacExportPayload(data: SacComputedData, rows: List<SacRegisterRow>): ReportExportPayload {
    return ReportExportPayload(
        title = "SAC Report – Chapter 99 Services",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "Service Categories" to "${rows.size}",
            "Service Turnover" to formatInrExact(rows.sumOf { it.taxableValue }),
            "GST On Services" to formatInrExact(rows.sumOf { it.totalGst }),
            "Gross Invoiced" to formatInrExact(rows.sumOf { it.totalValue })
        ),
        headers = listOf("SAC Code", "Description", "Unit", "Taxable", "CGST", "SGST", "IGST", "Total Val"),
        rows = if (rows.isEmpty()) {
            listOf(listOf("—", "No Chapter 99 service transactions recorded", "—", "₹0.00", "₹0.00", "₹0.00", "₹0.00", "₹0.00"))
        } else {
            rows.map {
                listOf(
                    it.sacCode,
                    it.description,
                    "${it.unitsCount} ${it.unit}",
                    formatInrExact(it.taxableValue),
                    formatInrExact(it.cgst),
                    formatInrExact(it.sgst),
                    formatInrExact(it.igst),
                    formatInrExact(it.totalValue)
                )
            }
        }
    )
}

private fun buildSacPortalJson(data: SacComputedData, rows: List<SacRegisterRow>): String {
    val root = JSONObject()
    root.put("report", "SAC_CHAPTER_99_SUMMARY")
    root.put("gstin", data.companyGstin)
    root.put("legal_name", data.companyName)
    root.put("fy", data.fyLabel)
    root.put("period", data.periodLabel)
    val arr = JSONArray()
    rows.forEach {
        arr.put(
            JSONObject().apply {
                put("sac", it.sacCode)
                put("desc", it.description)
                put("unit", it.unit)
                put("qty", it.unitsCount)
                put("rt", it.gstRate)
                put("txval", it.taxableValue)
                put("camt", it.cgst)
                put("samt", it.sgst)
                put("iamt", it.igst)
                put("val", it.totalValue)
            }
        )
    }
    root.put("services", arr)
    return root.toString(2)
}

@Composable
fun SacReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("November 2026") }
    var selectedGroup by remember { mutableStateOf("All Party Groups") }
    var selectedRate by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var rateMenuOpen by remember { mutableStateOf(false) }

    val computed = remember(
        uiState.activeCompany,
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        selectedPeriod,
        selectedGroup,
        selectedRate
    ) {
        computeSacReport(uiState, selectedPeriod, selectedGroup, selectedRate)
    }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredRows = remember(computed.rows, q) {
        if (q.isEmpty()) computed.rows
        else computed.rows.filter {
            it.sacCode.lowercase(Locale.getDefault()).contains(q) ||
                it.description.lowercase(Locale.getDefault()).contains(q)
        }
    }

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
                    val payload = buildSacExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("SAC Report saved as PDF") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildSacExportPayload(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("SAC Report exported as Excel (.xlsx)") }
                .onFailure { onShowFeedback("CSV export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = buildSacPortalJson(computed, filteredRows)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("SAC Report JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")
    fun triggerPdf() = pdfLauncher.launch("BuildX_SAC_Report_$periodSlug.pdf")
    fun triggerCsv() = csvLauncher.launch("BuildX_SAC_Report_$periodSlug.xlsx")
    fun triggerJson() = jsonLauncher.launch("BuildX_SAC_Report_$periodSlug.json")
    fun triggerWhatsApp() {
        val text = buildShareText(buildSacExportPayload(computed, filteredRows))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${computed.companyName} — SAC Report")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share SAC Report")) }
            .onFailure { onShowFeedback("No share app available on device") }
    }

    val periodOptions = listOf("November 2026", "October 2026", "Full Year", "Q3 (Oct–Dec)", "Q1 (Apr–Jun)", "Q2 (Jul–Sep)")
    val rateOptions: List<Pair<String, Int?>> = listOf(
        "All GST Rates" to null,
        "GST 5%" to 5,
        "GST 12%" to 12,
        "GST 18%" to 18,
        "GST 28%" to 28
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        // Sticky Clean White Header + Export Bar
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("sac_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TxInk, modifier = Modifier.size(20.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "SAC Report",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ReportPillTag("${filteredRows.size} Service Lines", TxSkyBg, TxSkyDark)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                computed.companyName.uppercase(Locale.getDefault()),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TxInkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("•", fontSize = 10.sp, color = TxMutedLight)
                            Text(
                                computed.companyGstin,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Export Action Pills Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SacExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseDark, TxRoseBg, ::triggerPdf, "sac_export_pdf")
                    SacExportChip("Excel", Icons.Rounded.TableView, TxEmeraldDark, TxEmeraldBg, ::triggerCsv, "sac_export_excel")
                    SacExportChip("JSON", Icons.Rounded.Code, TxSkyDark, TxSkyBg, ::triggerJson, "sac_export_json")
                    SacExportChip("Share", Icons.Rounded.Share, Color(0xFF15803D), Color(0xFFF0FDF4), ::triggerWhatsApp, "sac_export_whatsapp")
                    SacExportChip("Print", Icons.Rounded.Print, TxInk, TxSurfaceSoft, {
                        printReportPayload(context, buildSacExportPayload(computed, filteredRows), onShowFeedback)
                    }, "sac_export_print")
                }

                HorizontalDivider(color = TxBorder)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = bottomNavInset + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Entity & Compliance Context Card (Clean White)
                item(key = "sac_context_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TxSkyBg,
                                    border = BorderStroke(1.dp, TxSkyBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(13.dp))
                                        Text(
                                            "GST STATUTORY REPORT",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = TxSkyDark
                                        )
                                    }
                                }
                                ReportPillTag("CBIC Format", TxSurfaceMuted, TxInkSub)
                            }
                            Text(
                                "Services billing analysis: SAC code-wise volume, turnover, applicable GST rates, and tax collected.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TxInkSub,
                                lineHeight = 16.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(14.dp))
                                    Text(
                                        "${computed.fyLabel} • ${computed.periodLabel}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TxSkyDark
                                    )
                                }
                                Text(
                                    "Chapter 99 SAC",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = TxMuted
                                )
                            }
                        }
                    }
                }

                // 2. 4 Compact Summary Metrics (2x2 Clean White Cards)
                item(key = "sac_metrics") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SacMetricCard(
                                label = "SERVICE CATEGORIES",
                                icon = Icons.Rounded.Tag,
                                iconTint = TxSkyDark,
                                value = "${filteredRows.size}",
                                subtitle = "${filteredRows.sumOf { it.unitsCount }} Service Units / Jobs",
                                modifier = Modifier.weight(1f)
                            )
                            SacMetricCard(
                                label = "SERVICE TURNOVER",
                                icon = Icons.Rounded.Payments,
                                iconTint = TxSky,
                                value = formatInrExact(filteredRows.sumOf { it.taxableValue }),
                                subtitle = "Net Base for Services",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SacMetricCard(
                                label = "GST ON SERVICES",
                                icon = Icons.Rounded.AccountBalance,
                                iconTint = TxEmeraldDark,
                                value = formatInrExact(filteredRows.sumOf { it.totalGst }),
                                subtitle = "CGST + SGST + IGST",
                                modifier = Modifier.weight(1f)
                            )
                            SacMetricCard(
                                label = "GROSS INVOICED",
                                icon = Icons.Rounded.ReceiptLong,
                                iconTint = TxSkyDark,
                                value = formatInrExact(filteredRows.sumOf { it.totalValue }),
                                subtitle = "Taxable + Taxes",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Filter & Period Selection Toolbar Card
                item(key = "sac_filters") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Period Active Pill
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
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${computed.fyLabel} • ${computed.periodLabel}",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = TxInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                computed.dateRangeLabel,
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
                                                .testTag("sac_period_change_btn")
                                        ) {
                                            Text(
                                                "Change",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = TxSkyDark,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        DropdownMenu(expanded = periodMenuOpen, onDismissRequest = { periodMenuOpen = false }) {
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

                            // Party Group Dropdown Pill
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { groupMenuOpen = true }
                                        .testTag("sac_party_group_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.Group, contentDescription = null, tint = TxMuted, modifier = Modifier.size(17.dp))
                                            val groupLabel = if (selectedGroup == "All Party Groups") {
                                                "All Party Groups (${(computed.partyGroups.size - 1).coerceAtLeast(0)})"
                                            } else {
                                                selectedGroup
                                            }
                                            Text(groupLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = TxInk)
                                        }
                                        Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = TxMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                                DropdownMenu(expanded = groupMenuOpen, onDismissRequest = { groupMenuOpen = false }) {
                                    computed.partyGroups.forEach { grp ->
                                        DropdownMenuItem(
                                            text = { Text(grp, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                            onClick = {
                                                selectedGroup = grp
                                                groupMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Search Input & Rate Filter Button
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
                                        .testTag("sac_search_input")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = TxMutedLight, modifier = Modifier.size(18.dp))
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    "Search by SAC code or service description...",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    color = TxMutedLight,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                singleLine = true,
                                                cursorBrush = SolidColor(TxSky),
                                                textStyle = TextStyle(
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = TxInk
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = TxMuted,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable { searchQuery = "" }
                                            )
                                        }
                                    }
                                }

                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selectedRate != null) TxSkyBg else TxSurfaceSoft,
                                        border = BorderStroke(1.dp, if (selectedRate != null) TxSkyBorder else TxBorder),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { rateMenuOpen = true }
                                            .testTag("sac_rate_filter_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Tune,
                                                contentDescription = "Filter GST rate",
                                                tint = if (selectedRate != null) TxSkyDark else TxInkSub,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(expanded = rateMenuOpen, onDismissRequest = { rateMenuOpen = false }) {
                                        rateOptions.forEach { (label, rate) ->
                                            DropdownMenuItem(
                                                text = { Text(label, fontFamily = InterFontFamily, fontSize = 12.sp) },
                                                onClick = {
                                                    selectedRate = rate
                                                    rateMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. SAC Register Table & Empty State Container
                item(key = "sac_register_container") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("SAC Register Table", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                                    Text("Reporting Period: ${computed.periodLabel}", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxMuted)
                                }
                                ReportPillTag("${filteredRows.size} Records", TxSkyBg, TxSkyDark)
                            }

                            // Horizontal Scrollable Column Spec Header + Live Rows
                            val tableScroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(tableScroll),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("SAC CODE", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, modifier = Modifier.width(72.dp))
                                        Text("DESCRIPTION", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, modifier = Modifier.width(136.dp))
                                        Text("UNIT", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, modifier = Modifier.width(52.dp))
                                        Text("TAXABLE", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                                        Text("CGST", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                        Text("SGST", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                        Text("IGST", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                        Text("TOTAL VAL", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted, textAlign = TextAlign.End, modifier = Modifier.width(72.dp))
                                    }
                                }

                                filteredRows.forEach { row ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TxCard,
                                        border = BorderStroke(1.dp, TxBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(row.sacCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TxSkyDark, modifier = Modifier.width(72.dp))
                                            Text(row.description, fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = TxInk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(136.dp))
                                            Text("${row.unitsCount} ${row.unit}", fontFamily = InterFontFamily, fontSize = 11.sp, color = TxInkSub, modifier = Modifier.width(52.dp))
                                            Text(formatInrExact(row.taxableValue), fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = TxInk, textAlign = TextAlign.End, modifier = Modifier.width(68.dp))
                                            Text(formatInrExact(row.cgst), fontFamily = InterFontFamily, fontSize = 11.sp, color = TxInkSub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                            Text(formatInrExact(row.sgst), fontFamily = InterFontFamily, fontSize = 11.sp, color = TxInkSub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                            Text(formatInrExact(row.igst), fontFamily = InterFontFamily, fontSize = 11.sp, color = TxInkSub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                                            Text(formatInrExact(row.totalValue), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TxSkyDark, textAlign = TextAlign.End, modifier = Modifier.width(72.dp))
                                        }
                                    }
                                }
                            }

                            // Empty State Presentation when no Chapter 99 SAC items exist
                            if (filteredRows.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxSurfaceSoft,
                                    border = BorderStroke(1.dp, TxBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(TxSkyBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.FindInPage, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(28.dp))
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "No Service Transactions Found",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = TxInk,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                "No outward sales or purchase entries contain Chapter 99 SAC items for the selected billing period.",
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.5.sp,
                                                color = TxMuted,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 16.sp
                                            )
                                        }
                                        // Diagnostic Status Pill
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = TxCard,
                                            border = BorderStroke(1.dp, TxBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TxSky))
                                                Text(
                                                    if (computed.totalGoodsInvoices > 0) "100% Goods Invoices • Zero Services Billed"
                                                    else "Zero Service Invoices Recorded",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp,
                                                    color = TxInk
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = TxSky, contentColor = Color.White),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp)
                                                .heightIn(min = 46.dp)
                                                .testTag("sac_return_overview_btn")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "Return to Reports Overview",
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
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
    }
}

@Composable
private fun SacExportChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = tint)
        }
    }
}

@Composable
private fun SacMetricCard(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Column {
                Text(
                    value,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
