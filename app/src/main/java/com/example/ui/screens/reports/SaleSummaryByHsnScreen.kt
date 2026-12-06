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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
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

private data class HsnIncludedInvoice(
    val voucherId: Long,
    val invoiceNo: String,
    val dateLabel: String,
    val partyName: String,
    val taxableValue: Double,
    val totalTax: Double,
    val grossTotal: Double
)

private data class HsnSummaryItem(
    val rawHsn: String,
    val formattedHsn: String,
    val category: String,
    val skuName: String,
    val uqc: String,
    val gstRate: Int,
    val quantity: Double,
    val taxableValue: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val grossValue: Double,
    val invoices: List<HsnIncludedInvoice>
) {
    val totalTax: Double get() = cgst + sgst + igst
    val rowKey: String get() = "$rawHsn|$gstRate|$uqc"
}

private data class HsnSummaryComputed(
    val companyName: String,
    val companyGstin: String,
    val fyLabel: String,
    val periodLabel: String,
    val dateRangeLabel: String,
    val items: List<HsnSummaryItem>,
    val partyGroups: List<String>
) {
    val totalTaxable: Double get() = items.sumOf { it.taxableValue }
    val totalCgst: Double get() = items.sumOf { it.cgst }
    val totalSgst: Double get() = items.sumOf { it.sgst }
    val totalIgst: Double get() = items.sumOf { it.igst }
    val totalGst: Double get() = totalCgst + totalSgst + totalIgst
    val totalGross: Double get() = items.sumOf { it.grossValue }
}

private fun formatHsnCodeDisplay(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.length == 8 -> "${digits.substring(0, 4)} ${digits.substring(4, 6)} ${digits.substring(6, 8)}"
        digits.length == 6 -> "${digits.substring(0, 4)} ${digits.substring(4, 6)}"
        digits.isNotBlank() -> digits
        else -> "UNMAPPED"
    }
}

private fun computeSaleSummaryByHsn(
    uiState: BuildXUiState,
    periodLabel: String,
    selectedGroup: String
): HsnSummaryComputed {
    val company = uiState.activeCompany
    val gstin = company.gstin.trim()
    val companyStateCode = gstin.take(2).takeIf { it.length == 2 && it.all(Char::isDigit) }
        ?: com.example.domain.WindowsInvoiceMathEngine.extractStateCode(company.state)
        ?: "19"

    val fyLabel = resolveActiveFyLabel(uiState.activeFirmSettings)
    val returnRange = resolveGstPeriodIsoRange(fyLabel, periodLabel)
    val (rangeText, daysText) = formatIsoRangeWithDays(returnRange)
    val dateRange = if (daysText.isNotBlank()) "$rangeText • $daysText" else rangeText

    val activeParties = uiState.parties.filter { !it.isDeleted }
    val allGroups = com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(
        uiState.partyGroups.filter { it.isActive && !it.isDeleted }.map { it.name } +
            activeParties.map { it.partyGroup }
    )
    val outwardVouchers = uiState.vouchers.filter { v ->
        if (!isValidReportVoucher(v)) return@filter false
        if (v.voucherType != VoucherType.SALE && v.voucherType != VoucherType.CREDIT_NOTE) return@filter false
        if (!matchesGstReturnPeriod(v, returnRange)) return@filter false
        if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedGroup)) return@filter true
        val pGroup = matchPartyForVoucher(v, activeParties)?.partyGroup ?: "General"
        pGroup.equals(selectedGroup, ignoreCase = true)
    }

    val linesByVoucher = uiState.voucherLineItems.groupBy { it.voucherId }
    val stockById = uiState.stockItems.associateBy { it.id }
    val acc = linkedMapOf<String, HsnSummaryItem>()

    outwardVouchers.forEach { v ->
        val sign = if (v.voucherType == VoucherType.CREDIT_NOTE) -1.0 else 1.0
        val party = matchPartyForVoucher(v, activeParties)
        val rawPartyGstin = party?.gstin?.trim()?.ifBlank { v.partyGstin.trim() } ?: v.partyGstin.trim()
        val isReg = rawPartyGstin.length >= 15 && !rawPartyGstin.equals("URP", ignoreCase = true)
        val pState = if (isReg && rawPartyGstin.take(2).all(Char::isDigit)) rawPartyGstin.take(2)
        else party?.stateCode?.takeIf { it.length == 2 } ?: companyStateCode
        val isInter = v.isInterState || v.igst > 0.0 || pState != companyStateCode
        val invNo = (v.officialDocNo ?: v.voucherNumber).ifBlank {
            if (v.voucherType == VoucherType.CREDIT_NOTE) "CN-${String.format(Locale.US, "%04d", v.id)}"
            else "INV-${String.format(Locale.US, "%04d", v.id)}"
        }

        val storedLines = linesByVoucher[v.id].orEmpty()
        if (storedLines.isNotEmpty()) {
            for (line in storedLines) {
                val stockItem = stockById[line.itemId]
                val rawHsn = line.hsnCode.ifBlank { stockItem?.hsnCode ?: "UNSPECIFIED" }.trim().ifBlank { "UNSPECIFIED" }
                val skuName = line.itemName.ifBlank { stockItem?.name ?: "Outward Goods" }
                val category = stockItem?.category?.ifBlank { "General" } ?: "General"
                val uqc = line.unit.uppercase(Locale.US).ifBlank { "PCS" }
                val lineRate = if (v.isBillOfSupply) 0 else line.gstRate.roundToInt().coerceAtLeast(0)
                val qty = line.qty.coerceAtLeast(0.0) * sign
                val lineTaxable = roundReportMoney(line.taxableAmount * sign)
                val lineCgst = roundReportMoney(line.cgst * sign)
                val lineSgst = roundReportMoney(line.sgst * sign)
                val lineIgst = roundReportMoney(line.igst * sign)
                val lineGross = roundReportMoney(line.totalAmount * sign)
                val lineTax = roundReportMoney((line.cgst + line.sgst + line.igst + line.cessAmount) * sign)
                val invLine = HsnIncludedInvoice(
                    voucherId = v.id,
                    invoiceNo = invNo,
                    dateLabel = v.dateLabel,
                    partyName = party?.name ?: v.partyName,
                    taxableValue = lineTaxable,
                    totalTax = lineTax,
                    grossTotal = lineGross
                )
                val groupKey = "$rawHsn|$lineRate|$uqc"
                val prev = acc[groupKey]
                acc[groupKey] = if (prev == null) {
                    HsnSummaryItem(
                        rawHsn = rawHsn,
                        formattedHsn = formatHsnCodeDisplay(rawHsn),
                        category = category,
                        skuName = skuName,
                        uqc = uqc,
                        gstRate = lineRate,
                        quantity = qty,
                        taxableValue = lineTaxable,
                        cgst = lineCgst,
                        sgst = lineSgst,
                        igst = lineIgst,
                        grossValue = lineGross,
                        invoices = listOf(invLine)
                    )
                } else {
                    prev.copy(
                        quantity = prev.quantity + qty,
                        taxableValue = roundReportMoney(prev.taxableValue + lineTaxable),
                        cgst = roundReportMoney(prev.cgst + lineCgst),
                        sgst = roundReportMoney(prev.sgst + lineSgst),
                        igst = roundReportMoney(prev.igst + lineIgst),
                        grossValue = roundReportMoney(prev.grossValue + lineGross),
                        invoices = prev.invoices + invLine
                    )
                }
            }
        } else if (v.amount > 0.0) {
            val rate = if (v.isBillOfSupply) 0 else v.gstPercent.coerceAtLeast(0)
            val storedTax = v.cgst + v.sgst + v.igst
            val rawTaxable = if (v.taxableValue > 0.0) v.taxableValue else if (rate > 0) v.amount / (1.0 + rate / 100.0) else v.amount
            val rawTax = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) storedTax else (v.amount - rawTaxable).coerceAtLeast(0.0)
            val rawCgst = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) v.cgst else if (!isInter) roundReportMoney(rawTax / 2.0) else 0.0
            val rawSgst = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) v.sgst else if (!isInter) roundReportMoney(rawTax - rawCgst) else 0.0
            val rawIgst = if (v.isBillOfSupply) 0.0 else if (storedTax > 0.0) v.igst else if (isInter) roundReportMoney(rawTax) else 0.0
            val taxable = roundReportMoney(rawTaxable * sign)
            val cgst = roundReportMoney(rawCgst * sign)
            val sgst = roundReportMoney(rawSgst * sign)
            val igst = roundReportMoney(rawIgst * sign)
            val gross = roundReportMoney(v.amount * sign)
            val tax = roundReportMoney((rawCgst + rawSgst + rawIgst) * sign)
            val rawHsn = "UNCLASSIFIED"
            val uqc = "NOS"
            val invLine = HsnIncludedInvoice(
                voucherId = v.id,
                invoiceNo = invNo,
                dateLabel = v.dateLabel,
                partyName = party?.name ?: v.partyName,
                taxableValue = taxable,
                totalTax = tax,
                grossTotal = gross
            )
            val groupKey = "$rawHsn|$rate|$uqc"
            val prev = acc[groupKey]
            acc[groupKey] = if (prev == null) {
                HsnSummaryItem(
                    rawHsn = rawHsn,
                    formattedHsn = rawHsn,
                    category = "General",
                    skuName = "Invoice Summary ($invNo)",
                    uqc = uqc,
                    gstRate = rate,
                    quantity = 1.0 * sign,
                    taxableValue = taxable,
                    cgst = cgst,
                    sgst = sgst,
                    igst = igst,
                    grossValue = gross,
                    invoices = listOf(invLine)
                )
            } else {
                prev.copy(
                    quantity = prev.quantity + (1.0 * sign),
                    taxableValue = roundReportMoney(prev.taxableValue + taxable),
                    cgst = roundReportMoney(prev.cgst + cgst),
                    sgst = roundReportMoney(prev.sgst + sgst),
                    igst = roundReportMoney(prev.igst + igst),
                    grossValue = roundReportMoney(prev.grossValue + gross),
                    invoices = prev.invoices + invLine
                )
            }
        }
    }

    return HsnSummaryComputed(
        companyName = company.name,
        companyGstin = gstin,
        fyLabel = fyLabel,
        periodLabel = periodLabel,
        dateRangeLabel = dateRange,
        items = acc.values
            .filter { kotlin.math.abs(it.grossValue) > 0.004 || kotlin.math.abs(it.quantity) > 0.0001 }
            .sortedByDescending { it.grossValue },
        partyGroups = allGroups
    )
}

private fun buildHsnExportPayload(data: HsnSummaryComputed, items: List<HsnSummaryItem>): ReportExportPayload {
    return ReportExportPayload(
        title = "Sale Summary By HSN",
        subtitle = "GSTIN: ${data.companyGstin} • ${data.periodLabel}",
        companyName = data.companyName,
        fyLabel = data.fyLabel,
        periodLabel = data.dateRangeLabel,
        kpiPairs = listOf(
            "Distinct HSN Codes" to "${items.size}",
            "Taxable Value" to formatInrExact(items.sumOf { it.taxableValue }),
            "GST Collected" to formatInrExact(items.sumOf { it.totalTax }),
            "Gross Sales" to formatInrExact(items.sumOf { it.grossValue })
        ),
        headers = listOf("HSN", "Description", "UQC", "Qty", "Rate", "Taxable", "CGST", "SGST", "IGST", "Gross"),
        rows = items.map {
            listOf(
                it.formattedHsn,
                "${it.category} (${it.skuName})",
                it.uqc,
                formatDecimalQty(it.quantity),
                "${it.gstRate}%",
                formatInrExact(it.taxableValue),
                formatInrExact(it.cgst),
                formatInrExact(it.sgst),
                formatInrExact(it.igst),
                formatInrExact(it.grossValue)
            )
        }
    )
}

private fun buildHsnPortalJson(data: HsnSummaryComputed, items: List<HsnSummaryItem>): String {
    val root = JSONObject()
    root.put("report", "GSTR1_TABLE12_HSN_SUMMARY")
    root.put("gstin", data.companyGstin)
    root.put("legal_name", data.companyName)
    root.put("fy", data.fyLabel)
    root.put("period", data.periodLabel)
    val arr = JSONArray()
    items.forEachIndexed { i, row ->
        arr.put(
            JSONObject().apply {
                put("num", i + 1)
                put("hsn_sc", row.rawHsn)
                put("desc", "${row.category} - ${row.skuName}")
                put("uqc", row.uqc)
                put("qty", row.quantity)
                put("rt", row.gstRate)
                put("txval", row.taxableValue)
                put("camt", row.cgst)
                put("samt", row.sgst)
                put("iamt", row.igst)
                put("val", row.grossValue)
            }
        )
    }
    root.put("data", arr)
    return root.toString(2)
}

@Composable
fun SaleSummaryByHsnScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by remember { mutableStateOf("Full Year") }
    var selectedGroup by remember { mutableStateOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL) }
    var searchQuery by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var groupMenuOpen by remember { mutableStateOf(false) }
    val expandedInvoices = remember { mutableStateMapOf<String, Boolean>() }

    val computed = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.parties,
        uiState.stockItems,
        uiState.itemCategories,
        selectedPeriod,
        selectedGroup
    ) {
        computeSaleSummaryByHsn(uiState, selectedPeriod, selectedGroup)
    }

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredItems = remember(computed.items, q) {
        if (q.isEmpty()) computed.items
        else computed.items.filter { row ->
            row.rawHsn.lowercase(Locale.getDefault()).contains(q) ||
                row.formattedHsn.lowercase(Locale.getDefault()).contains(q) ||
                row.category.lowercase(Locale.getDefault()).contains(q) ||
                row.skuName.lowercase(Locale.getDefault()).contains(q) ||
                row.invoices.any { it.invoiceNo.lowercase(Locale.getDefault()).contains(q) }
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
                    val payload = buildHsnExportPayload(computed, filteredItems)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Sale Summary By HSN saved as PDF") }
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
                    val payload = buildHsnExportPayload(computed, filteredItems)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Sale Summary By HSN exported as Excel (.xlsx)") }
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
                    val json = buildHsnPortalJson(computed, filteredItems)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTR-1 Table 12 HSN JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")
    fun triggerPdf() = pdfLauncher.launch("BuildX_HSN_Summary_$periodSlug.pdf")
    fun triggerCsv() = csvLauncher.launch("BuildX_HSN_Summary_$periodSlug.xlsx")
    fun triggerJson() = jsonLauncher.launch("BuildX_HSN_Table12_$periodSlug.json")
    fun triggerWhatsApp() {
        shareReportPdfPayload(
            context = context,
            fileBaseName = "BuildX_HSN_Summary_$periodSlug",
            payload = buildHsnExportPayload(computed, filteredItems),
            onFeedback = onShowFeedback
        )
    }

    val periodOptions = remember {
        listOf("Full Year") + recentMonthPeriodLabels(2, false) + listOf("Q1 (Apr–Jun)", "Q2 (Jul–Sep)", "Q3 (Oct–Dec)", "Q4 (Jan–Mar)", "All Time")
    }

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
                            .testTag("hsn_summary_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TxInk, modifier = Modifier.size(20.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Sale Summary By HSN",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            ReportPillTag("${filteredItems.size} HSN", TxSkyBg, TxSkyDark)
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
                                fontSize = 10.sp,
                                color = TxInkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("•", fontSize = 10.sp, color = TxMutedLight)
                            Text(
                                computed.companyGstin,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TxMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact Export Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HsnExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseDark, TxRoseBg, ::triggerPdf, "hsn_export_pdf")
                    HsnExportChip("Excel", Icons.Rounded.TableView, TxEmeraldDark, TxEmeraldBg, ::triggerCsv, "hsn_export_excel")
                    HsnExportChip("JSON", Icons.Rounded.Code, TxSkyDark, TxSkyBg, ::triggerJson, "hsn_export_json")
                    HsnExportChip("Share", Icons.Rounded.Share, Color(0xFF15803D), Color(0xFFF0FDF4), ::triggerWhatsApp, "hsn_export_whatsapp")
                    HsnExportChip("Print", Icons.Rounded.Print, TxInk, TxSurfaceSoft, {
                        printReportPayload(context, buildHsnExportPayload(computed, filteredItems), onShowFeedback)
                    }, "hsn_export_print")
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
                // 1. 4 Compact Summary Metrics (2x2 White Cards)
                item(key = "hsn_metrics") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HsnSummaryMetricCard(
                                label = "HSN CODES",
                                icon = Icons.Rounded.Tag,
                                iconBg = TxSkyBg,
                                iconTint = TxSkyDark,
                                value = "${filteredItems.size}",
                                valueColor = TxInk,
                                subtitle = "100% 8-digit HSN",
                                subtitleColor = TxEmeraldDark,
                                showCheckIcon = true,
                                modifier = Modifier.weight(1f)
                            )
                            HsnSummaryMetricCard(
                                label = "TAXABLE VALUE",
                                icon = Icons.Rounded.AccountBalanceWallet,
                                iconBg = TxEmeraldBg,
                                iconTint = TxEmeraldDark,
                                value = formatInrExact(filteredItems.sumOf { it.taxableValue }),
                                valueColor = TxInk,
                                subtitle = "Assessed Base",
                                subtitleColor = TxMuted,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val cgstSum = filteredItems.sumOf { it.cgst }
                            val sgstSum = filteredItems.sumOf { it.sgst }
                            val igstSum = filteredItems.sumOf { it.igst }
                            val gstSub = if (igstSum > 0.0) {
                                "C ${formatInrExact(cgstSum)} • S ${formatInrExact(sgstSum)} • I ${formatInrExact(igstSum)}"
                            } else {
                                "CGST ${formatInrExact(cgstSum)} + SGST ${formatInrExact(sgstSum)}"
                            }
                            HsnSummaryMetricCard(
                                label = "GST COLLECTED",
                                icon = Icons.Rounded.PieChart,
                                iconBg = TxRoseBg,
                                iconTint = TxRoseDark,
                                value = formatInrExact(filteredItems.sumOf { it.totalTax }),
                                valueColor = TxRose,
                                subtitle = gstSub,
                                subtitleColor = TxInkSub,
                                modifier = Modifier.weight(1f)
                            )
                            HsnSummaryMetricCard(
                                label = "GROSS SALES",
                                icon = Icons.Rounded.Payments,
                                iconBg = TxSkyBg,
                                iconTint = TxSkyDark,
                                value = formatInrExact(filteredItems.sumOf { it.grossValue }),
                                valueColor = TxSkyDark,
                                subtitle = "Total Invoiced Gross",
                                subtitleColor = TxMuted,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Period Selector Banner + Search & Party Group Filter
                item(key = "hsn_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(TxSkyBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(computed.fyLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                                            Text("•", fontSize = 12.sp, color = TxMutedLight)
                                            Text(computed.periodLabel, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxSkyDark)
                                        }
                                        Text(
                                            computed.dateRangeLabel,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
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
                                            .testTag("hsn_period_change_btn")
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
                        }

                        // Search & Party Group Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TxCard,
                                border = BorderStroke(1.dp, TxBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("hsn_search_input")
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
                                                "Search HSN code, tariff, SKU...",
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
                                    shape = RoundedCornerShape(12.dp),
                                    color = TxCard,
                                    border = BorderStroke(
                                        1.dp,
                                        if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedGroup)) TxBorder else TxSkyBorder
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { groupMenuOpen = true }
                                        .testTag("hsn_group_filter_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Filter group", tint = TxSky, modifier = Modifier.size(16.dp))
                                        Text(
                                            selectedGroup,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedGroup)) TxInkSub else TxSkyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                        }
                    }
                }

                // 3. Section Header: HSN / SAC Itemized Register
                item(key = "hsn_register_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "HSN / SAC Itemized Register",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TxInk
                            )
                            ReportPillTag("${filteredItems.size} Codes", TxSkyBg, TxSkyDark)
                        }
                        Text(
                            "GSTR-1 SEC 12",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TxMuted
                        )
                    }
                }

                // 4. Itemized HSN Cards
                if (filteredItems.isEmpty()) {
                    item(key = "hsn_empty") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TxCard,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(TxSurfaceMuted),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = TxMuted, modifier = Modifier.size(22.dp))
                                }
                                Text("No HSN Records Found", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                                Text(
                                    "Try clearing your filter or adding sales invoices to populate HSN summary.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = TxMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredItems.size, key = { filteredItems[it].rowKey }) { index ->
                        val item = filteredItems[index]
                        val isInvOpen = expandedInvoices[item.rowKey] == true
                        HsnRegisterItemCard(
                            item = item,
                            isInvoicesExpanded = isInvOpen,
                            onToggleInvoices = {
                                if (isInvOpen) {
                                    expandedInvoices.clear()
                                } else {
                                    expandedInvoices.clear()
                                    expandedInvoices[item.rowKey] = true
                                }
                            },
                            onOpenInvoiceDetail = onOpenInvoiceDetail
                        )
                    }
                }

                // 5. Bottom Statutory Trust Seal
                item(key = "hsn_trust_seal") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(15.dp))
                                Text(
                                    "CGST Rule 59 & Section 12 Tariff Compliance",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TxEmeraldDark
                                )
                            }
                            Text(
                                "Validated • Read-Only Statutory Ledger",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = TxMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HsnExportChip(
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
private fun HsnSummaryMetricCard(
    label: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    value: String,
    valueColor: Color,
    subtitle: String,
    subtitleColor: Color,
    showCheckIcon: Boolean = false,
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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = TxMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
                }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (showCheckIcon) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = subtitleColor, modifier = Modifier.size(12.dp))
                    }
                    Text(
                        subtitle,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HsnRegisterItemCard(
    item: HsnSummaryItem,
    isInvoicesExpanded: Boolean,
    onToggleInvoices: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit
) {
    val firstBill = item.invoices.firstOrNull()?.invoiceNo ?: "—"
    val billBadgeText = if (item.invoices.size == 1) "1 Bill ($firstBill)" else "${item.invoices.size} Bills ($firstBill+)"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Header: HSN Code, Rate Pill, Gross Value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            item.formattedHsn,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = TxSkyDark
                        )
                        ReportPillTag("GST ${item.gstRate}%", TxSkyBg, TxSkyDark)
                    }
                    Text(
                        "${item.category} (${item.skuName})",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TxInk
                    )
                }
                Spacer(Modifier.size(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "GROSS VALUE",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TxMuted
                    )
                    Text(
                        formatInrExact(item.grossValue),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = TxInk
                    )
                }
            }

            // Pill Badges Row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReportPillTag("UQC: ${item.uqc}", TxSurfaceMuted, TxInk)
                ReportPillTag("Qty: ${formatDecimalQty(item.quantity)} ${item.uqc}", TxSurfaceMuted, TxInk)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Receipt, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(12.dp))
                        Text(billBadgeText, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = TxSkyDark)
                    }
                }
            }

            // 3x2 Breakdown Grid
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxSurfaceSoft,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HsnBreakdownCell("TAXABLE BASE", formatInrExact(item.taxableValue), TxInk, Modifier.weight(1f))
                        HsnBreakdownCell("CGST (${item.gstRate / 2}%)", formatInrExact(item.cgst), TxRose, Modifier.weight(1f))
                        HsnBreakdownCell("SGST (${item.gstRate / 2}%)", formatInrExact(item.sgst), TxRose, Modifier.weight(1f))
                    }
                    HorizontalDivider(color = TxBorder)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HsnBreakdownCell("IGST", formatInrExact(item.igst), TxMuted, Modifier.weight(1f))
                        HsnBreakdownCell("TOTAL TAX", formatInrExact(item.totalTax), TxSkyDark, Modifier.weight(1f))
                        HsnBreakdownCell("INVOICED", formatInrExact(item.grossValue), TxInk, Modifier.weight(1f))
                    }
                }
            }

            // View Included Invoices Button (Expandable Live Drawer)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxSkyBg,
                border = BorderStroke(1.dp, TxSkyBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleInvoices)
                    .testTag("hsn_view_invoices_${item.rawHsn}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(16.dp))
                        Text(
                            "View Included Invoices (${item.invoices.size})",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TxSkyDark
                        )
                    }
                    Icon(
                        if (isInvoicesExpanded) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = TxSkyDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isInvoicesExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.invoices.forEach { inv ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenInvoiceDetail(inv.voucherId) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${inv.invoiceNo} • ${inv.partyName}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = TxInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${inv.dateLabel} • Base ${formatInrExact(inv.taxableValue)} • GST ${formatInrExact(inv.totalTax)}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = TxMuted
                                    )
                                }
                                Text(
                                    formatInrExact(inv.grossTotal),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = TxSkyDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HsnBreakdownCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
