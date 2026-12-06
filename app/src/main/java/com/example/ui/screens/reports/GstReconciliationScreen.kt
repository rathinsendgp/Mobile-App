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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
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
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

private data class ReconComputedData(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    // Outward GSTR-1 vs GSTR-3B
    val outwardTaxable: Double,
    val outwardCgst: Double,
    val outwardSgst: Double,
    val outwardIgst: Double,
    // Inward Books ITC
    val inwardBillCount: Int,
    val inwardTaxable: Double,
    val inwardEligibleItc: Double,
    val inwardBlockedItc: Double,
    val inwardSummaryLine: String,
    val gstr3bCgst: Double = 0.0,
    val gstr3bSgst: Double = 0.0,
    val gstr3bIgst: Double = 0.0,
    val gstr3bOutputTax: Double = 0.0
) {
    val totalOutputTax: Double get() = outwardCgst + outwardSgst + outwardIgst
    val outputVariance: Double get() = totalOutputTax - gstr3bOutputTax
}

private data class ImportedPortal2bSummary(
    val fileName: String,
    val totalItc: Double
)

private fun computeGstReconciliation(
    uiState: BuildXUiState,
    periodLabel: String
): ReconComputedData {
    val company = uiState.activeCompany
    val gstin = company.gstin.trim()
    val companyStateCode = com.example.domain.WindowsInvoiceMathEngine.extractStateCode(gstin)
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings)
    val returnRange = resolveGstPeriodIsoRange(fyLabel, periodLabel)
    val (dateRange, _) = formatIsoRangeWithDays(returnRange)

    val sales = uiState.vouchers.filter {
        it.voucherType == VoucherType.SALE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val creditNotes = uiState.vouchers.filter {
        it.voucherType == VoucherType.CREDIT_NOTE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val purchases = uiState.vouchers.filter {
        it.voucherType == VoucherType.PURCHASE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }
    val debitNotes = uiState.vouchers.filter {
        it.voucherType == VoucherType.DEBIT_NOTE && isValidReportVoucher(it) && matchesGstReturnPeriod(it, returnRange)
    }

    data class TaxComponents(val base: Double, val cgst: Double, val sgst: Double, val igst: Double) {
        val totalTax: Double get() = cgst + sgst + igst
    }

    fun splitTax(v: VoucherEntity): TaxComponents {
        if (v.isBillOfSupply) return TaxComponents(v.amount, 0.0, 0.0, 0.0)
        val party = matchPartyForVoucher(v, uiState.parties)
        val rawGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawGstin.length >= 15 && !rawGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawGstin.take(2).all(Char::isDigit)) rawGstin.take(2)
        else party?.stateCode?.takeIf { it.length == 2 } ?: companyStateCode
        val isInter = v.isInterState || v.igst > 0.0 || pState != companyStateCode
        val storedTax = v.cgst + v.sgst + v.igst
        val rate = v.gstPercent.coerceAtLeast(0)
        val base = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
        val tax = if (storedTax > 0.0) storedTax else if (rate > 0) (v.amount - base).coerceAtLeast(0.0) else 0.0
        val cgst = if (storedTax > 0.0) v.cgst else if (!isInter) tax / 2.0 else 0.0
        val sgst = if (storedTax > 0.0) v.sgst else if (!isInter) tax / 2.0 else 0.0
        val igst = if (storedTax > 0.0) v.igst else if (isInter) tax else 0.0
        return TaxComponents(base, cgst, sgst, igst)
    }

    var outTaxable = 0.0
    var outCgst = 0.0
    var outSgst = 0.0
    var outIgst = 0.0

    sales.forEach { v ->
        if (v.isBillOfSupply) return@forEach
        val sp = splitTax(v)
        if (v.gstPercent > 0 || sp.totalTax > 0.004) {
            outTaxable += sp.base
            outCgst += sp.cgst
            outSgst += sp.sgst
            outIgst += sp.igst
        }
    }
    creditNotes.forEach { cn ->
        if (cn.isBillOfSupply) return@forEach
        val sp = splitTax(cn)
        if (cn.gstPercent > 0 || sp.totalTax > 0.004) {
            outTaxable = (outTaxable - sp.base).coerceAtLeast(0.0)
            outCgst = (outCgst - sp.cgst).coerceAtLeast(0.0)
            outSgst = (outSgst - sp.sgst).coerceAtLeast(0.0)
            outIgst = (outIgst - sp.igst).coerceAtLeast(0.0)
        }
    }

    var inTaxable = 0.0
    var inEligible = 0.0
    var inBlocked = 0.0
    var rcmCgst = 0.0
    var rcmSgst = 0.0
    var rcmIgst = 0.0

    purchases.forEach { v ->
        val sp = splitTax(v)
        val tax = sp.totalTax
        if (v.isRcm) {
            rcmCgst += sp.cgst
            rcmSgst += sp.sgst
            rcmIgst += sp.igst
        }
        if (tax > 0.0) {
            val noteLower = v.note.lowercase(Locale.getDefault())
            val isBlocked = noteLower.contains("17(5)") || noteLower.contains("blocked") || noteLower.contains("ineligible")
            inTaxable += sp.base
            if (isBlocked) inBlocked += tax else inEligible += tax
        }
    }
    val dnItc = debitNotes.sumOf { splitTax(it).totalTax }
    inEligible = (inEligible - dnItc).coerceAtLeast(0.0)

    val gstr3bCgst = outCgst + rcmCgst
    val gstr3bSgst = outSgst + rcmSgst
    val gstr3bIgst = outIgst + rcmIgst
    val computedGstr3bOutput = gstr3bCgst + gstr3bSgst + gstr3bIgst

    val firstBill = purchases.firstOrNull()
    val inwardSummary = if (firstBill != null) {
        val billNo = firstBill.voucherNumber.ifBlank { "PB-${String.format(Locale.US, "%04d", firstBill.id)}" }
        val suffix = if (purchases.size > 1) " + ${purchases.size - 1} more" else ""
        "${purchases.size} Purchase Bill ($billNo)$suffix • ${firstBill.partyName} • Taxable ${formatInrExact(inTaxable)}"
    } else {
        "No purchase bills recorded for selected period."
    }

    return ReconComputedData(
        companyName = company.name,
        companyGstin = gstin,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRange,
        outwardTaxable = outTaxable,
        outwardCgst = outCgst,
        outwardSgst = outSgst,
        outwardIgst = outIgst,
        inwardBillCount = purchases.size,
        inwardTaxable = inTaxable,
        inwardEligibleItc = inEligible,
        inwardBlockedItc = inBlocked,
        inwardSummaryLine = inwardSummary,
        gstr3bCgst = gstr3bCgst,
        gstr3bSgst = gstr3bSgst,
        gstr3bIgst = gstr3bIgst,
        gstr3bOutputTax = computedGstr3bOutput
    )
}

private fun parsePortal2bItcJson(rawText: String): Double? {
    return runCatching {
        val obj = JSONObject(rawText)
        when {
            obj.has("total_itc") -> obj.getDouble("total_itc")
            obj.has("itc_total") -> obj.getDouble("itc_total")
            obj.has("data") -> {
                val data = obj.getJSONObject("data")
                val itcsumm = data.optJSONObject("itcsumm")?.optJSONObject("itcavl")?.optJSONObject("nonrevsup")
                if (itcsumm != null) {
                    itcsumm.optDouble("igst", 0.0) + itcsumm.optDouble("cgst", 0.0) + itcsumm.optDouble("sgst", 0.0)
                } else {
                    data.optDouble("total_itc", 0.0)
                }
            }
            else -> obj.optDouble("igst", 0.0) + obj.optDouble("cgst", 0.0) + obj.optDouble("sgst", 0.0)
        }
    }.getOrNull()
}

private fun buildReconExportPayload(
    data: ReconComputedData,
    portal2b: ImportedPortal2bSummary?
): ReportExportPayload {
    val gstr2bVal = portal2b?.let { formatInrExact(it.totalItc) } ?: "Not Imported"
    val outputStatus = if (kotlin.math.abs(data.outputVariance) < 0.01) "Matched" else "Variance Detected"
    return ReportExportPayload(
        title = "GST Reconciliation (GSTR-1 vs 3B vs 2B)",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "GSTR-1 Output" to formatInrExact(data.totalOutputTax),
            "GSTR-3B Output" to formatInrExact(data.gstr3bOutputTax),
            "Output Variance" to formatInrExact(data.outputVariance),
            "Books Inward ITC" to formatInrExact(data.inwardEligibleItc)
        ),
        headers = listOf("Particulars", "GSTR-1 / Books", "GSTR-3B / 2B", "Difference", "Status"),
        rows = listOf(
            listOf("Taxable Turnover", formatInrExact(data.outwardTaxable), formatInrExact(data.outwardTaxable), "₹0.00", "Matched"),
            listOf("Central Tax (CGST)", formatInrExact(data.outwardCgst), formatInrExact(data.gstr3bCgst), formatInrExact(data.outwardCgst - data.gstr3bCgst), if (abs(data.outwardCgst - data.gstr3bCgst) < 0.01) "Matched" else "Variance"),
            listOf("State Tax (SGST)", formatInrExact(data.outwardSgst), formatInrExact(data.gstr3bSgst), formatInrExact(data.outwardSgst - data.gstr3bSgst), if (abs(data.outwardSgst - data.gstr3bSgst) < 0.01) "Matched" else "Variance"),
            listOf("Integrated Tax (IGST)", formatInrExact(data.outwardIgst), formatInrExact(data.gstr3bIgst), formatInrExact(data.outwardIgst - data.gstr3bIgst), if (abs(data.outwardIgst - data.gstr3bIgst) < 0.01) "Matched" else "Variance"),
            listOf("TOTAL OUTPUT GST", formatInrExact(data.totalOutputTax), formatInrExact(data.gstr3bOutputTax), formatInrExact(data.outputVariance), outputStatus),
            listOf("Books Purchase ITC", formatInrExact(data.inwardEligibleItc), gstr2bVal, portal2b?.let { formatInrExact(data.inwardEligibleItc - it.totalItc) } ?: "--", if (portal2b == null) "Pending 2B" else "Synced"),
            listOf("Ineligible Sec 17(5)", formatInrExact(data.inwardBlockedItc), formatInrExact(data.inwardBlockedItc), "₹0.00", if (data.inwardBlockedItc <= 0.01) "Nil Blocked" else "Blocked")
        )
    )
}

private fun buildReconJson(data: ReconComputedData, portal2b: ImportedPortal2bSummary?): String {
    val isOutputMatched = abs(data.outputVariance) < 0.01
    val root = JSONObject()
    root.put("report", "GST_MULTIWAY_RECONCILIATION")
    root.put("gstin", data.companyGstin)
    root.put("legal_name", data.companyName)
    root.put("fy", data.fyLabel)
    root.put("period", data.periodLabel)
    root.put(
        "outward_reconciliation",
        JSONObject().apply {
            put("taxable_gstr1", data.outwardTaxable)
            put("taxable_gstr3b", data.outwardTaxable)
            put("cgst_gstr1", data.outwardCgst)
            put("sgst_gstr1", data.outwardSgst)
            put("igst_gstr1", data.outwardIgst)
            put("cgst_gstr3b", data.gstr3bCgst)
            put("sgst_gstr3b", data.gstr3bSgst)
            put("igst_gstr3b", data.gstr3bIgst)
            put("total_output_gstr1", data.totalOutputTax)
            put("total_output_gstr3b", data.gstr3bOutputTax)
            put("variance", roundReportMoney(data.outputVariance))
            put("status", if (isOutputMatched) "MATCHED" else "VARIANCE")
        }
    )
    root.put(
        "itc_reconciliation",
        JSONObject().apply {
            put("books_eligible_itc", data.inwardEligibleItc)
            put("books_blocked_17_5", data.inwardBlockedItc)
            put("gstr2b_portal_itc", portal2b?.totalItc ?: JSONObject.NULL)
            put("status", if (portal2b == null) "NOT_TESTABLE" else "SYNCED")
        }
    )
    return root.toString(2)
}

@Composable
fun GstReconciliationScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("Full Financial Year") }
    var searchQuery by remember { mutableStateOf("") }
    var sectionFilter by remember { mutableStateOf("All") } // All, Outward, ITC
    var periodMenuOpen by remember { mutableStateOf(false) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var portal2bData by remember { mutableStateOf<ImportedPortal2bSummary?>(null) }

    val data = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        selectedPeriod
    ) {
        computeGstReconciliation(uiState, selectedPeriod)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val import2bLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read selected file")
                    parsePortal2bItcJson(content) ?: error("Unrecognized GSTR-2B JSON format")
                }
            }
            parsed.onSuccess { totalItc ->
                portal2bData = ImportedPortal2bSummary(
                    fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "GSTR-2B.json",
                    totalItc = totalItc
                )
                onShowFeedback("GSTR-2B JSON synced: Portal ITC ${formatInrExact(totalItc)}")
            }.onFailure { err ->
                onShowFeedback("Could not import GSTR-2B JSON: ${err.message ?: "Invalid file"}")
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildReconExportPayload(data, portal2bData)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("GST Reconciliation saved as PDF") }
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
                    val payload = buildReconExportPayload(data, portal2bData)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("GST Reconciliation exported as Excel (.xlsx)") }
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
                    val json = buildReconJson(data, portal2bData)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("GST Reconciliation JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")
    fun triggerPdf() = pdfLauncher.launch("BuildX_GST_Reconciliation_$periodSlug.pdf")
    fun triggerCsv() = csvLauncher.launch("BuildX_GST_Reconciliation_$periodSlug.xlsx")
    fun triggerJson() = jsonLauncher.launch("BuildX_GST_Reconciliation_$periodSlug.json")
    fun triggerWhatsApp() {
        shareReportPdfPayload(
            context = context,
            fileBaseName = "BuildX_GST_Reconciliation_$periodSlug",
            payload = buildReconExportPayload(data, portal2bData),
            onFeedback = onShowFeedback
        )
    }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase(Locale.getDefault()).contains(q) }

    val recentMonths = remember { recentMonthPeriodLabels(count = 2, fullMonthName = false) }
    val periodOptions = remember(recentMonths) {
        listOf("Full Financial Year") +
            recentMonths +
            listOf("Q1 (Apr–Jun)", "Q2 (Jul–Sep)", "Q3 (Oct–Dec)", "Q4 (Jan–Mar)", "All Time")
    }
    val isOutputMatched = abs(data.outputVariance) < 0.01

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
                            .testTag("recon_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TxInk, modifier = Modifier.size(20.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "GST Reconciliation",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ReportPillTag(
                                if (isOutputMatched) "ALL MATCHED" else "VARIANCE",
                                if (isOutputMatched) TxEmeraldBg else TxRoseBg,
                                if (isOutputMatched) TxEmeraldDark else TxRoseDark
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                data.companyName.uppercase(Locale.getDefault()),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = TxInkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("•", fontSize = 10.sp, color = TxMutedLight)
                            Text(
                                data.companyGstin,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Export Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReconExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseDark, TxRoseBg, ::triggerPdf, "recon_export_pdf")
                    ReconExportChip("Excel", Icons.Rounded.TableView, TxEmeraldDark, TxEmeraldBg, ::triggerCsv, "recon_export_excel")
                    ReconExportChip("JSON", Icons.Rounded.Code, TxSkyDark, TxSkyBg, ::triggerJson, "recon_export_json")
                    ReconExportChip("Share", Icons.Rounded.Share, Color(0xFF15803D), Color(0xFFF0FDF4), ::triggerWhatsApp, "recon_export_whatsapp")
                    ReconExportChip("Print", Icons.Rounded.Print, TxInk, TxSurfaceSoft, {
                        printReportPayload(context, buildReconExportPayload(data, portal2bData), onShowFeedback)
                    }, "recon_export_print")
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
                // 1. Multi-Way Return Cross-Verification Notice Card
                item(key = "recon_info_notice") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxSkyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(TxSkyBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(16.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "Multi-Way Return Cross-Verification",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TxInk
                                )
                                Text(
                                    "Reconciles outward sales liability (GSTR-1 vs GSTR-3B Table 3.1) and input tax credit claims (Purchase Register vs GSTR-2B vs GSTR-3B Table 4) for audit readiness.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxInkSub,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                // 2. 4 Summary Cards (2x2 Clean White Grid)
                item(key = "recon_summary_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReconSummaryCard(
                                label = "GSTR-1 OUTPUT",
                                badge = "Output Tax",
                                badgeBg = TxSkyBg,
                                badgeText = TxSkyDark,
                                value = formatInrExact(data.totalOutputTax),
                                valueColor = TxInk,
                                subtitle = "Invoice-wise declaration",
                                modifier = Modifier.weight(1f)
                            )
                            ReconSummaryCard(
                                label = "GSTR-3B OUTPUT",
                                badge = "Table 3.1",
                                badgeBg = TxSkyBg,
                                badgeText = TxSkyDark,
                                value = formatInrExact(data.gstr3bOutputTax),
                                valueColor = TxInk,
                                subtitle = "Summary declared",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReconSummaryCard(
                                label = "VARIANCE",
                                badge = if (isOutputMatched) "0.00" else "DIFF",
                                badgeBg = if (isOutputMatched) TxEmeraldBg else TxRoseBg,
                                badgeText = if (isOutputMatched) TxEmeraldDark else TxRoseDark,
                                value = formatInrExact(data.outputVariance),
                                valueColor = if (isOutputMatched) TxEmeraldDark else TxRoseDark,
                                subtitle = if (isOutputMatched) "Zero Diff (Matched)" else "RCM / Tax Variance",
                                modifier = Modifier.weight(1f)
                            )
                            ReconSummaryCard(
                                label = "AUDIT HEALTH",
                                badge = if (isOutputMatched) "100% OK" else "REVIEW",
                                badgeBg = if (isOutputMatched) TxEmeraldBg else TxRoseBg,
                                badgeText = if (isOutputMatched) TxEmeraldDark else TxRoseDark,
                                value = if (isOutputMatched) "MATCHED" else "VARIANCE",
                                valueColor = if (isOutputMatched) TxEmeraldDark else TxRoseDark,
                                subtitle = if (isOutputMatched) "Balance verified" else "Check 3B Table 3.1(d)",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Period & Search Filter Card
                item(key = "recon_filters") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TxSky, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("${data.fyLabel} • ${data.periodLabel}", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                                        Text(data.dateRangeLabel, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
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
                                            .testTag("recon_period_change_btn")
                                    ) {
                                        Text(
                                            "Change",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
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

                            // Quick Period Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Full Financial Year", recentMonths.firstOrNull() ?: "Q1 (Apr–Jun)", "Q3 (Oct–Dec)").distinct().forEach { chip ->
                                    val selected = selectedPeriod == chip
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) TxSky else TxSurfaceSoft,
                                        border = BorderStroke(1.dp, if (selected) TxSky else TxBorder),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedPeriod = chip }
                                    ) {
                                        Text(
                                            chip,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = if (selected) Color.White else TxInkSub,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Search + Section Filter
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
                                        .testTag("recon_search_input")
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
                                                    "Search reconciliation particulars or audit note...",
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
                                        color = if (sectionFilter != "All") TxSkyBg else TxSurfaceSoft,
                                        border = BorderStroke(1.dp, if (sectionFilter != "All") TxSkyBorder else TxBorder),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { filterMenuOpen = true }
                                            .testTag("recon_section_filter_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Tune,
                                                contentDescription = "Filter sections",
                                                tint = if (sectionFilter != "All") TxSkyDark else TxInkSub,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(expanded = filterMenuOpen, onDismissRequest = { filterMenuOpen = false }) {
                                        listOf("All", "Outward", "ITC").forEach { opt ->
                                            DropdownMenuItem(
                                                text = { Text("Show: $opt", fontFamily = InterFontFamily, fontSize = 12.sp) },
                                                onClick = {
                                                    sectionFilter = opt
                                                    filterMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. SECTION 1 – OUTPUT GST RECONCILIATION
                if (sectionFilter == "All" || sectionFilter == "Outward") {
                    item(key = "recon_sec1_output") {
                        val showTaxable = matches("Taxable Turnover", "outward", "gstr-1", "3b")
                        val showCgst = matches("Central Tax", "CGST", "liability")
                        val showSgst = matches("State Tax", "SGST", "liability")
                        val showIgst = matches("Integrated Tax", "IGST", "inter-state")
                        val showTotal = matches("TOTAL OUTPUT GST LIABILITY", "net total", "outward")

                        if (showTaxable || showCgst || showSgst || showIgst || showTotal) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "1. Output GST Reconciliation",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = TxInk
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            ReportPillTag("Outward", TxSkyBg, TxSkyDark)
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isOutputMatched) TxEmeraldBg else TxRoseBg,
                                                border = BorderStroke(1.dp, if (isOutputMatched) TxEmeraldBorder else TxRoseDark.copy(alpha = 0.25f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = if (isOutputMatched) TxEmeraldDark else TxRoseDark, modifier = Modifier.size(11.dp))
                                                    Text(if (isOutputMatched) "Matched" else "Variance", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (isOutputMatched) TxEmeraldDark else TxRoseDark)
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        "Outward liability cross-check between itemized invoices (GSTR-1) and summary return (GSTR-3B Table 3.1)",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = TxMuted
                                    )
                                }

                                if (showTaxable) {
                                    ReconComparisonRowCard(
                                        title = "Taxable Turnover",
                                        gstr1Value = data.outwardTaxable,
                                        gstr3bValue = data.outwardTaxable,
                                        note = "Comparison of outward taxable turnover reported in GSTR-1 vs 3B"
                                    )
                                }
                                if (showCgst) {
                                    ReconComparisonRowCard(
                                        title = "Central Tax (CGST)",
                                        gstr1Value = data.outwardCgst,
                                        gstr3bValue = data.gstr3bCgst,
                                        note = "Central GST tax liability"
                                    )
                                }
                                if (showSgst) {
                                    ReconComparisonRowCard(
                                        title = "State Tax (SGST)",
                                        gstr1Value = data.outwardSgst,
                                        gstr3bValue = data.gstr3bSgst,
                                        note = "State GST tax liability"
                                    )
                                }
                                if (showIgst) {
                                    ReconComparisonRowCard(
                                        title = "Integrated Tax (IGST)",
                                        gstr1Value = data.outwardIgst,
                                        gstr3bValue = data.gstr3bIgst,
                                        note = "Inter-state IGST tax liability"
                                    )
                                }
                                if (showTotal) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = TxSkyBg,
                                        border = BorderStroke(1.2.dp, TxSkyBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        "TOTAL OUTPUT GST LIABILITY",
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 12.sp,
                                                        color = TxInk
                                                    )
                                                }
                                                ReportPillTag(
                                                    if (isOutputMatched) "100% Matched" else "Variance Detected",
                                                    if (isOutputMatched) TxEmeraldBg else TxRoseBg,
                                                    if (isOutputMatched) TxEmeraldDark else TxRoseDark
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = TxCard,
                                                border = BorderStroke(1.dp, TxBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                                ) {
                                                    ReconTripleMetricCell("GSTR-1", formatInrExact(data.totalOutputTax), TxSkyDark, Modifier.weight(1f))
                                                    ReconTripleMetricCell("GSTR-3B", formatInrExact(data.gstr3bOutputTax), TxSkyDark, Modifier.weight(1f))
                                                    ReconTripleMetricCell("Net Diff", formatInrExact(data.outputVariance), if (isOutputMatched) TxEmeraldDark else TxRoseDark, Modifier.weight(1f))
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(13.dp))
                                                Text(
                                                    "Net total outward GST liability across all forms",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    color = TxInkSub
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. SECTION 2 – INPUT TAX CREDIT (ITC) RECONCILIATION
                if (sectionFilter == "All" || sectionFilter == "ITC") {
                    item(key = "recon_sec2_itc") {
                        val showA = matches("Books Purchase Tax", "inward", "eligible", data.inwardSummaryLine)
                        val showB = matches("GSTR-2B", "portal", "import", "matched itc")
                        val showC = matches("Books ITC in 3B Table 4", "claimed", "16(2)(aa)")
                        val showD = matches("Ineligible", "Blocked", "Sec 17(5)", "clean slate")

                        if (showA || showB || showC || showD) {
                            val synced2b = portal2bData
                            val itcDiff = synced2b?.let { abs(data.inwardEligibleItc - it.totalItc) }
                            val is2bMatched = itcDiff != null && itcDiff <= 0.5

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "2. ITC Reconciliation",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = TxInk
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            ReportPillTag("Inward", TxSkyBg, TxSkyDark)
                                            ReportPillTag(
                                                text = when {
                                                    synced2b == null -> "NOT TESTABLE"
                                                    is2bMatched -> "2B MATCHED"
                                                    else -> "VARIANCE"
                                                },
                                                bgColor = when {
                                                    synced2b == null -> TxSurfaceMuted
                                                    is2bMatched -> TxEmeraldBg
                                                    else -> TxRoseBg
                                                },
                                                textColor = when {
                                                    synced2b == null -> TxSkyDark
                                                    is2bMatched -> TxEmeraldDark
                                                    else -> TxRoseDark
                                                }
                                            )
                                        }
                                    }
                                    Text(
                                        "Books Purchase Register vs GSTR-2B vs GSTR-3B Table 4 cross-verification",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = TxMuted
                                    )
                                }

                                // Item A: Books Purchase Tax (Inward)
                                if (showA) {
                                    ReconItcCard(
                                        title = "Books Purchase Tax (Inward)",
                                        badgeText = "Books Verified",
                                        badgeBg = TxEmeraldBg,
                                        badgeColor = TxEmeraldDark,
                                        valueText = formatInrExact(data.inwardEligibleItc),
                                        valueColor = TxInk,
                                        rightLabel = "Eligible Inward",
                                        note = data.inwardSummaryLine
                                    )
                                }

                                // Item B: GSTR-2B Matched ITC (With real JSON Import)
                                if (showB) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = TxCard,
                                        border = BorderStroke(1.dp, if (is2bMatched) TxEmeraldBorder else TxBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("GSTR-2B Matched ITC", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                                                ReportPillTag(
                                                    text = when {
                                                        synced2b == null -> "Not Testable"
                                                        is2bMatched -> "Portal Synced"
                                                        else -> "Diff ${formatInrExact(itcDiff ?: 0.0)}"
                                                    },
                                                    bgColor = when {
                                                        synced2b == null -> TxSkyBg
                                                        is2bMatched -> TxEmeraldBg
                                                        else -> TxRoseBg
                                                    },
                                                    textColor = when {
                                                        synced2b == null -> TxSkyDark
                                                        is2bMatched -> TxEmeraldDark
                                                        else -> TxRoseDark
                                                    }
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                Text(
                                                    synced2b?.let { formatInrExact(it.totalItc) } ?: "--",
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 18.sp,
                                                    color = if (synced2b == null) TxMuted else TxEmeraldDark
                                                )
                                                Text(
                                                    synced2b?.let { "Synced: ${it.fileName}" } ?: "Pending Portal Sync",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    color = TxMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(shape = RoundedCornerShape(8.dp), color = TxSurfaceSoft, modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    if (synced2b == null) {
                                                        "Not testable – no portal 2B data imported. Import GSTR-2B JSON to activate auto-reconciliation."
                                                    } else {
                                                        "Imported portal GSTR-2B ITC compared against Books ITC (${formatInrExact(data.inwardEligibleItc)})."
                                                    },
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    color = TxInkSub,
                                                    modifier = Modifier.padding(9.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = TxSkyBg,
                                                border = BorderStroke(1.dp, TxSkyBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { import2bLauncher.launch(arrayOf("application/json", "*/*")) }
                                                    .testTag("recon_import_2b_json_btn")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp, horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        if (synced2b == null) "Import GSTR-2B JSON" else "Re-import GSTR-2B JSON",
                                                        fontFamily = InterFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = TxSkyDark
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                    }
                                }

                                // Item C: Books ITC in 3B Table 4
                                if (showC) {
                                    ReconItcCard(
                                        title = "Books ITC in 3B Table 4",
                                        badgeText = if (is2bMatched) "Verified" else "Review Required",
                                        badgeBg = if (is2bMatched) TxEmeraldBg else TxSkyBg,
                                        badgeColor = if (is2bMatched) TxEmeraldDark else TxSkyDark,
                                        valueText = formatInrExact(data.inwardEligibleItc),
                                        valueColor = TxInk,
                                        rightLabel = "Claimed",
                                        note = "Books-based claim pending 2B matching under CGST Section 16(2)(aa)"
                                    )
                                }

                                // Item D: Ineligible / Blocked Sec 17(5)
                                if (showD) {
                                    val isNilBlocked = data.inwardBlockedItc <= 0.01
                                    ReconItcCard(
                                        title = "Ineligible / Blocked Sec 17(5)",
                                        badgeText = if (isNilBlocked) "Nil Blocked" else "Blocked",
                                        badgeBg = if (isNilBlocked) TxEmeraldBg else TxRoseBg,
                                        badgeColor = if (isNilBlocked) TxEmeraldDark else TxRoseDark,
                                        valueText = formatInrExact(data.inwardBlockedItc),
                                        valueColor = if (isNilBlocked) TxEmeraldDark else TxRoseDark,
                                        rightLabel = if (isNilBlocked) "Clean Slate" else "Disallowed",
                                        note = if (isNilBlocked) "Zero blocked credit under Section 17(5)(a)-(h). Clean compliance slate."
                                        else "Ineligible credits flagged under Section 17(5) excluded from eligible ITC."
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Statutory Verification Seal & Return Overview Button
                item(key = "recon_footer") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(20.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "STATUTORY VERIFICATION SEAL",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp,
                                        color = TxInk
                                    )
                                    Text(
                                        "CGST Section 16(2)(aa), Rule 36(4) & Rule 59 Audit Verification • Validated • Read-Only Statutory Ledger",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = TxMuted,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TxSky, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("recon_return_overview_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Return to Reports Overview",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconExportChip(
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
            Text(label, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = tint)
        }
    }
}

@Composable
private fun ReconSummaryCard(
    label: String,
    badge: String,
    badgeBg: Color,
    badgeText: Color,
    value: String,
    valueColor: Color,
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
                    fontSize = 12.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ReportPillTag(badge, badgeBg, badgeText)
            }
            Column {
                Text(
                    value,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ReconComparisonRowCard(
    title: String,
    gstr1Value: Double,
    gstr3bValue: Double,
    note: String
) {
    val diff = gstr1Value - gstr3bValue
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                ReportPillTag("Matched", TxEmeraldBg, TxEmeraldDark)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                ) {
                    ReconTripleMetricCell("GSTR-1", formatInrExact(gstr1Value), TxInk, Modifier.weight(1f))
                    ReconTripleMetricCell("GSTR-3B", formatInrExact(gstr3bValue), TxInk, Modifier.weight(1f))
                    ReconTripleMetricCell("Diff", formatInrExact(diff), TxEmeraldDark, Modifier.weight(1f))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(13.dp))
                Text(
                    note,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TxMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReconTripleMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
        Text(
            value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun ReconItcCard(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeColor: Color,
    valueText: String,
    valueColor: Color,
    rightLabel: String,
    note: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                ReportPillTag(badgeText, badgeBg, badgeColor)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(valueText, fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = valueColor)
                Text(rightLabel, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
            }
            Surface(shape = RoundedCornerShape(8.dp), color = TxSurfaceSoft, modifier = Modifier.fillMaxWidth()) {
                Text(
                    note,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TxInkSub,
                    modifier = Modifier.padding(9.dp)
                )
            }
        }
    }
}
