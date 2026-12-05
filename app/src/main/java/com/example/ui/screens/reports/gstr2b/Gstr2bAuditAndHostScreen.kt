package com.example.ui.screens.reports.gstr2b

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.screens.reports.ReportEmptyCard
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxBg
import com.example.ui.screens.reports.TxBorder
import com.example.ui.screens.reports.TxCard
import com.example.ui.screens.reports.TxEmerald
import com.example.ui.screens.reports.TxEmeraldBg
import com.example.ui.screens.reports.TxEmeraldBorder
import com.example.ui.screens.reports.TxEmeraldDark
import com.example.ui.screens.reports.TxInk
import com.example.ui.screens.reports.TxInkSub
import com.example.ui.screens.reports.TxMuted
import com.example.ui.screens.reports.TxMutedLight
import com.example.ui.screens.reports.TxRoseBg
import com.example.ui.screens.reports.TxRoseBorder
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.buildCsvPayload
import com.example.ui.screens.reports.printReportPayload
import com.example.ui.screens.reports.writeXlsxReportToStream
import com.example.ui.screens.reports.buildShareText
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.writePdfReportToStream
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// =========================================================================
// MAIN GSTR-2B HOST SCREEN (OVERVIEW + 4 STATUTORY ITC MODULES)
// =========================================================================
@Composable
fun Gstr2bReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(Gstr2bSection.OVERVIEW) }
    var selectedFy by remember { mutableStateOf("FY 2026-27") }
    var selectedPeriod by remember { mutableStateOf("Nov 2026") }
    var overviewSearch by remember { mutableStateOf("") }
    var portalEntries by remember { mutableStateOf<List<Gstr2bPortalEntry>>(emptyList()) }
    var portalFileName by remember { mutableStateOf<String?>(null) }

    val handleBack: () -> Unit = {
        if (activeSection != Gstr2bSection.OVERVIEW) {
            activeSection = Gstr2bSection.OVERVIEW
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val data = remember(
        uiState.activeCompany,
        uiState.vouchers,
        uiState.parties,
        uiState.stockItems,
        selectedFy,
        selectedPeriod,
        portalEntries,
        portalFileName
    ) {
        computeGstr2bData(uiState, selectedFy, selectedPeriod, portalEntries, portalFileName)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(activeSection) {
        listState.scrollToItem(0)
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildGstr2bExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTR-2B (${activeSection.shortTitle}) saved as PDF") }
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
                    val payload = buildGstr2bExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTR-2B exported as Excel (.xlsx)") }
                .onFailure { onShowFeedback("CSV export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = buildGstr2bPortalJson(data)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTR-2B ITC JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read JSON file")
                    parseGstr2bPortalJson(raw)
                }
            }
            res.onSuccess { parsed ->
                portalEntries = parsed
                portalFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "GSTR2B_Portal.json"
                onShowFeedback("Imported ${parsed.size} GSTR-2B portal invoice(s) for reconciliation")
            }.onFailure { err ->
                onShowFeedback("Invalid GSTR-2B JSON: ${err.message ?: "Parse error"}")
            }
        }
    }

    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")

    fun triggerPdf() {
        pdfLauncher.launch("BuildX_GSTR2B_${activeSection.code}_$periodSlug.pdf")
    }

    fun triggerCsv() {
        csvLauncher.launch("BuildX_GSTR2B_${activeSection.code}_$periodSlug.xlsx")
    }

    fun triggerJsonExport() {
        jsonExportLauncher.launch("GSTR2B_${data.companyGstin}_$periodSlug.json")
    }

    fun triggerWhatsAppShare() {
        val shareText = buildShareText(buildGstr2bExportPayload(data, activeSection))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${data.companyName} — ${activeSection.fullTitle}")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share GSTR-2B Report"))
        }.onFailure {
            onShowFeedback("No share app available on device")
        }
    }

    fun sendSupplierReminder(bill: Gstr2bBillRow) {
        val msg = "Dear ${bill.supplierName},\n\n" +
            "Your tax invoice ${bill.billNo} dated ${bill.dateLabel} (Taxable: ${formatInrExact(bill.taxableValue)}, GST: ${formatInrExact(bill.totalItc)}) " +
            "is currently pending reflection in our GSTR-2B statement for ${data.companyName} (GSTIN: ${data.companyGstin}).\n\n" +
            "Kindly file/amend your Form GSTR-1 at the earliest so ITC can be reconciled under Rule 36(4)."
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GSTR-1 Filing Reminder — Bill ${bill.billNo}")
            putExtra(Intent.EXTRA_TEXT, msg)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Send GSTR-1 Reminder"))
        }.onFailure {
            onShowFeedback("Unable to open share chooser")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        Gstr2bStickyHeader(
            section = activeSection,
            companyName = data.companyName,
            fyLabel = selectedFy,
            portalSynced = data.portalJsonLoaded,
            onBack = handleBack,
            onExportPdf = ::triggerPdf,
            onExportCsv = ::triggerCsv,
            onExportJson = ::triggerJsonExport,
            onShareWhatsApp = ::triggerWhatsAppShare,
            onPrint = {
                printReportPayload(context, buildGstr2bExportPayload(data, activeSection), onShowFeedback)
            }
        )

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
                    .widthIn(max = 640.dp)
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = 28.dp + bottomNavInset
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "gstr2b_section_${activeSection.name}") {
                    when (activeSection) {
                        Gstr2bSection.OVERVIEW -> Gstr2bOverviewBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            searchQuery = overviewSearch,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onSearchChange = { overviewSearch = it },
                            onOpenSection = { activeSection = it }
                        )
                        Gstr2bSection.INWARD_REGISTER -> Gstr2bInwardRegisterBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onReturnOverview = { activeSection = Gstr2bSection.OVERVIEW }
                        )
                        Gstr2bSection.SUPPLIER_SUMMARY -> Gstr2bSupplierSummaryBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onReturnOverview = { activeSection = Gstr2bSection.OVERVIEW }
                        )
                        Gstr2bSection.INELIGIBLE_ITC -> Gstr2bIneligibleItcBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onReturnOverview = { activeSection = Gstr2bSection.OVERVIEW }
                        )
                        Gstr2bSection.RECONCILIATION -> Gstr2bReconciliationBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onImportPortalJson = {
                                jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onSendReminder = ::sendSupplierReminder,
                            onReturnOverview = { activeSection = Gstr2bSection.OVERVIEW }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Gstr2bStickyHeader(
    section: Gstr2bSection,
    companyName: String,
    fyLabel: String,
    portalSynced: Boolean,
    onBack: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onPrint: () -> Unit
) {
    Surface(
        color = TxCard,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                        .testTag("gstr2b_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TxInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = section.fullTitle,
                        fontFamily = InterFontFamily,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${companyName.uppercase(Locale.getDefault())} • $fyLabel",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 12.5.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ReportPillTag(
                    text = if (portalSynced) "2B SYNCED" else "PORTAL SYNC",
                    bgColor = TxEmeraldBg,
                    textColor = TxEmeraldDark,
                    borderColor = TxEmeraldBorder
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Gstr2bExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseBg, TxRoseDark, "gstr2b_export_pdf", onExportPdf)
                Gstr2bExportChip("Excel", Icons.Rounded.TableView, TxEmeraldBg, TxEmeraldDark, "gstr2b_export_csv", onExportCsv)
                Gstr2bExportChip("JSON", Icons.Rounded.Code, TxSkyBg, TxSkyDark, "gstr2b_export_json", onExportJson)
                Gstr2bExportChip("Share", Icons.Rounded.Share, Color(0xFFF0FDF4), Color(0xFF15803D), "gstr2b_export_share", onShareWhatsApp)
                Gstr2bExportChip("Print", Icons.Rounded.Print, TxSurfaceSoft, TxInk, "gstr2b_export_print", onPrint)
            }
        }
    }
}

@Composable
private fun Gstr2bExportChip(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    fgColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.22f)),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(13.5.dp)
            )
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontSize = 10.5.sp,
                lineHeight = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }
    }
}

// =========================================================================
// VIEW 4: INELIGIBLE & BLOCKED ITC (code_aa4f45f2.html)
// =========================================================================
@Composable
internal fun Gstr2bIneligibleItcBody(
    data: Gstr2bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.blockedBills, q) {
        if (q.isEmpty()) data.blockedBills
        else data.blockedBills.filter {
            it.supplierName.lowercase(Locale.getDefault()).contains(q) ||
                it.supplierGstin.lowercase(Locale.getDefault()).contains(q) ||
                it.billNo.lowercase(Locale.getDefault()).contains(q)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(
                        text = "Statutory Audit Check (Table 4B & 4D)",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                    ReportPillTag(
                        text = "${filtered.size} Blocked",
                        bgColor = if (filtered.isEmpty()) TxEmeraldBg else TxRoseBg,
                        textColor = if (filtered.isEmpty()) TxEmeraldDark else TxRoseDark
                    )
                }
                Text(
                    text = "GSTR-2B / ITC – Ineligible & Blocked ITC",
                    fontFamily = InterFontFamily,
                    fontSize = 14.5.sp,
                    lineHeight = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Ineligible and blocked Input Tax Credit register under CGST Section 17(5) and Rules 42 & 43.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = TxMuted
                )
            }
        }

        Gstr2bPeriodAndSearchCard(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            searchPlaceholder = "Filter by Supplier Name or GSTIN...",
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = { searchQuery = it },
            testTagPrefix = "gstr2b_blocked"
        )

        Gstr2bKpiRibbon(
            leftLabel = "Showing ${filtered.size} blocked bill${if (filtered.size == 1) "" else "s"}",
            rightMetric1Label = "Purchases",
            rightMetric1Value = formatInrExact(data.eligibleTaxable),
            rightMetric2Label = "Eligible ITC",
            rightMetric2Value = formatInrExact(data.eligibleItc),
            rightMetric2Color = TxEmeraldDark
        )

        if (filtered.isEmpty()) {
            // Verified Clean Empty State Card matching code_aa4f45f2.html
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = TxEmerald,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = "Zero Ineligible or Blocked ITC Detected",
                        fontFamily = InterFontFamily,
                        fontSize = 14.5.sp,
                        lineHeight = 18.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "No blocked inward purchase records found. All ${data.eligibleBills.size} inward bill(s) qualify as eligible under Section 16(1). Zero ITC blocked under Section 17(5).",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                        color = TxMuted,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = CircleShape,
                        color = TxSkyBg,
                        border = BorderStroke(1.dp, TxSkyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = TxSky,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "100% Tax Credit Available for GSTR-3B Table 4(A)(5)",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TxSkyDark
                            )
                        }
                    }

                    // Disallowance Metric Breakdown Strip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Total Blocked ITC: ${formatInrExact(0.0)}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TxInk
                                )
                                ReportPillTag(
                                    text = "NIL DISALLOWANCE",
                                    bgColor = TxEmeraldBg,
                                    textColor = TxEmeraldDark,
                                    borderColor = TxEmeraldBorder
                                )
                            }
                            Text(
                                text = "CGST: ₹0.00  •  SGST: ₹0.00  •  IGST: ₹0.00",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                color = TxMuted
                            )
                        }
                    }
                }
            }
        } else {
            filtered.forEach { bill ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxRoseBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${bill.billNo} • ${bill.supplierName}",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TxInk,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ReportPillTag(
                                text = "Sec 17(5) Blocked",
                                bgColor = TxRoseBg,
                                textColor = TxRoseDark,
                                borderColor = TxRoseBorder
                            )
                        }
                        Text(
                            text = "${bill.blockedReason} • GSTIN: ${bill.supplierGstin}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 12.5.sp,
                            color = TxMuted
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Gstr2bTaxQuadCell("Taxable", formatInrExact(bill.taxableValue), TxInk, Modifier.weight(1f))
                            Gstr2bTaxQuadCell("CGST", formatInrExact(bill.cgst), TxRoseDark, Modifier.weight(1f))
                            Gstr2bTaxQuadCell("SGST", formatInrExact(bill.sgst), TxRoseDark, Modifier.weight(1f))
                            Gstr2bTaxQuadCell("IGST", formatInrExact(bill.igst), TxRoseDark, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Gstr2bReturnOverviewButton(onClick = onReturnOverview)
    }
}

// =========================================================================
// VIEW 5: GSTR-2B RECONCILIATION (code_3aec4da9.html)
// =========================================================================
@Composable
internal fun Gstr2bReconciliationBody(
    data: Gstr2bComputedData,
    selectedFy: String,
    selectedPeriod: String,
    onSelectFy: (String) -> Unit,
    onSelectPeriod: (String) -> Unit,
    onImportPortalJson: () -> Unit,
    onSendReminder: (Gstr2bBillRow) -> Unit,
    onReturnOverview: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val filtered = remember(data.eligibleBills, q) {
        if (q.isEmpty()) data.eligibleBills
        else data.eligibleBills.filter {
            it.billNo.lowercase(Locale.getDefault()).contains(q) ||
                it.supplierName.lowercase(Locale.getDefault()).contains(q) ||
                it.supplierGstin.lowercase(Locale.getDefault()).contains(q)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(
                        text = "GST STATUTORY RETURN",
                        bgColor = TxSkyBg,
                        textColor = TxSkyDark,
                        borderColor = TxSkyBorder
                    )
                    ReportPillTag(
                        text = "${filtered.size} Bill${if (filtered.size == 1) "" else "s"} Reconciling",
                        bgColor = TxSurfaceSoft,
                        textColor = TxInkSub,
                        borderColor = TxBorder
                    )
                }
                Text(
                    text = "GSTR-2B / ITC – GSTR-2B Reconciliation",
                    fontFamily = InterFontFamily,
                    fontSize = 14.5.sp,
                    lineHeight = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Books vs GSTR-2B auto-drafted portal statement matching algorithm and discrepancy audit.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = TxMuted
                )
            }
        }

        Gstr2bPeriodAndSearchCard(
            selectedFy = selectedFy,
            selectedPeriod = selectedPeriod,
            dateRangeLabel = data.dateRangeLabel,
            searchQuery = searchQuery,
            searchPlaceholder = "Search supplier name, GSTIN, or bill number...",
            onSelectFy = onSelectFy,
            onSelectPeriod = onSelectPeriod,
            onSearchChange = { searchQuery = it },
            testTagPrefix = "gstr2b_recon"
        )

        // Reconciliation Engine Status Card + Real JSON Import Action
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, if (data.portalJsonLoaded) TxEmeraldBorder else TxRoseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (data.portalJsonLoaded) TxEmeraldBg else TxRoseBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (data.portalJsonLoaded) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (data.portalJsonLoaded) TxEmeraldDark else TxRoseDark,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (data.portalJsonLoaded) "Portal 2B JSON Loaded (${data.portalFileName})" else "Portal Sync Disconnected",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                        Text(
                            text = if (data.portalJsonLoaded) {
                                "${data.matchedCount} matched • ${data.pendingMatchCount} pending reconciliation under Section 16(2)(aa)."
                            } else {
                                "${data.pendingMatchCount} Books Voucher(s) awaiting GSTN Portal GSTR-2B JSON import. Run auto-matcher to verify Section 16(2)(aa) eligibility."
                            },
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TxMuted
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSky,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onImportPortalJson)
                        .testTag("gstr2b_import_portal_json")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+ Import GSTR-2B Portal JSON (.json)",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Gstr2bKpiRibbon(
            leftLabel = "Showing ${filtered.size} inward bill${if (filtered.size == 1) "" else "s"}",
            rightMetric1Label = "Books ITC",
            rightMetric1Value = formatInrExact(data.eligibleItc),
            rightMetric2Label = "Portal 2B",
            rightMetric2Value = if (data.portalJsonLoaded) formatInrExact(data.portalTotalTax) else "Pending",
            rightMetric2Color = if (data.pendingMatchCount == 0) TxEmeraldDark else TxRoseDark
        )

        if (filtered.isEmpty()) {
            ReportEmptyCard(
                title = "No purchase bills to reconcile",
                subtitle = "Record GST purchase vouchers or clear your search filter."
            )
        } else {
            filtered.forEach { bill ->
                Gstr2bReconBillCard(
                    bill = bill,
                    onSendReminder = { onSendReminder(bill) }
                )
            }
        }

        // Total Reconciliation Snapshot Card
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TOTAL RECONCILIATION SNAPSHOT",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    ReportPillTag(
                        text = if (data.pendingMatchCount > 0) "${data.pendingMatchCount} Pending" else "100% Matched",
                        bgColor = if (data.pendingMatchCount > 0) TxRoseBg else TxEmeraldBg,
                        textColor = if (data.pendingMatchCount > 0) TxRoseDark else TxEmeraldDark
                    )
                }

                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gstr2bTaxQuadCell("Taxable Base", formatInrExact(data.eligibleTaxable), TxInk, Modifier.weight(1f))
                    Gstr2bTaxQuadCell("Books Tax", formatInrExact(data.eligibleItc), TxSkyDark, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gstr2bTaxQuadCell("2B Tax Reported", formatInrExact(data.portalTotalTax), TxMuted, Modifier.weight(1f))
                    Gstr2bTaxQuadCell(
                        label = "Net Variance",
                        value = "${if (data.netVariance > 0) "+" else ""}${formatInrExact(data.netVariance)}",
                        valueColor = if (data.netVariance == 0.0) TxEmeraldDark else TxRoseDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Gstr2bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun Gstr2bReconBillCard(
    bill: Gstr2bBillRow,
    onSendReminder: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${bill.billNo}  •  ${bill.dateLabel}",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxSkyDark
                    )
                    Text(
                        text = bill.supplierName.uppercase(Locale.getDefault()),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "GSTIN: ${bill.supplierGstin}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 12.5.sp,
                        color = TxMuted
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                ReportPillTag(
                    text = if (bill.isMatchedIn2b) "Matched in 2B" else "Pending 2B Match",
                    bgColor = if (bill.isMatchedIn2b) TxEmeraldBg else TxRoseBg,
                    textColor = if (bill.isMatchedIn2b) TxEmeraldDark else TxRoseDark,
                    borderColor = if (bill.isMatchedIn2b) TxEmeraldBorder else TxRoseBorder
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr2bTaxQuadCell("Taxable Val", formatInrExact(bill.taxableValue), TxInk, Modifier.weight(1f))
                Gstr2bTaxQuadCell("Tax (Books)", formatInrExact(bill.totalItc), TxSkyDark, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr2bTaxQuadCell(
                    label = "2B Tax Amount",
                    value = if (bill.isMatchedIn2b) formatInrExact(bill.portal2bTax) else "Pending (${formatInrExact(bill.portal2bTax)})",
                    valueColor = if (bill.isMatchedIn2b) TxEmeraldDark else TxMutedLight,
                    modifier = Modifier.weight(1f)
                )
                Gstr2bTaxQuadCell(
                    label = "Difference",
                    value = if (bill.isMatchedIn2b) "₹0.00 (Matched)" else "+${formatInrExact(bill.varianceTax)} (Dr Var)",
                    valueColor = if (bill.isMatchedIn2b) TxEmeraldDark else TxRoseDark,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!bill.isMatchedIn2b) {
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSendReminder)
                        .padding(vertical = 4.dp)
                        .testTag("gstr2b_send_reminder_${bill.voucherId}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Send GSTR-1 Filing Reminder to Supplier",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxSkyDark
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Send reminder",
                        tint = TxSkyDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
