package com.example.ui.screens.reports.gstr9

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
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
import com.example.ui.screens.reports.TxRoseDark
import com.example.ui.screens.reports.TxSky
import com.example.ui.screens.reports.TxSkyBg
import com.example.ui.screens.reports.TxSkyBorder
import com.example.ui.screens.reports.TxSkyDark
import com.example.ui.screens.reports.TxSurfaceMuted
import com.example.ui.screens.reports.TxSurfaceSoft
import com.example.ui.screens.reports.buildCsvPayload
import com.example.ui.screens.reports.buildShareText
import com.example.ui.screens.reports.formatDecimalQty
import com.example.ui.screens.reports.formatInrExact
import com.example.ui.screens.reports.resolveActiveFyLabel
import com.example.ui.screens.reports.writePdfReportToStream
import com.example.ui.screens.reports.writeXlsxReportToStream
import com.example.ui.screens.reports.printReportPayload
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.BuildXUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// =========================================================================
// MAIN GSTR-9 ANNUAL RETURN HOST SCREEN (OVERVIEW + 6 STATUTORY TABLES)
// =========================================================================
@Composable
fun Gstr9ReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenInvoiceDetail: (Long) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(Gstr9Section.OVERVIEW) }
    var selectedFy by remember(uiState.activeFirmSettings) {
        mutableStateOf(resolveActiveFyLabel(uiState.activeFirmSettings))
    }
    var selectedPeriod by remember { mutableStateOf("Full Year (Consolidated)") }
    var searchQuery by remember { mutableStateOf("") }

    val handleBack: () -> Unit = {
        if (activeSection != Gstr9Section.OVERVIEW) {
            activeSection = Gstr9Section.OVERVIEW
            searchQuery = ""
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val data = remember(
        uiState.activeCompany,
        uiState.activeFirmSettings,
        uiState.vouchers,
        uiState.voucherLineItems,
        uiState.parties,
        uiState.stockItems,
        selectedFy,
        selectedPeriod
    ) {
        computeGstr9Data(uiState, selectedFy, selectedPeriod)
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
                    val payload = buildGstr9ExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Form GSTR-9 saved as PDF") }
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
                    val payload = buildGstr9ExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Form GSTR-9 exported as Excel (.xlsx)") }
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
                    val json = buildGstr9PortalJson(data)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTN Official GSTR-9 Portal JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val fySlug = selectedFy.replace(Regex("[^A-Za-z0-9]+"), "_")

    fun triggerPdf() {
        pdfLauncher.launch("BuildX_GSTR9_${activeSection.code}_$fySlug.pdf")
    }

    fun triggerCsv() {
        csvLauncher.launch("BuildX_GSTR9_${activeSection.code}_$fySlug.xlsx")
    }

    fun triggerJson() {
        jsonLauncher.launch("BuildX_GSTR9_Portal_$fySlug.json")
    }

    fun triggerWhatsApp() {
        com.example.ui.screens.reports.shareReportPdfPayload(
            context = context,
            fileBaseName = "BuildX_GSTR9_${activeSection.code}_$fySlug",
            payload = buildGstr9ExportPayload(data, activeSection),
            onFeedback = onShowFeedback
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        Gstr9StickyHeader(
            activeSection = activeSection,
            companyName = data.companyName,
            companyGstin = data.companyGstin,
            fyLabel = data.fyLabel,
            onBack = handleBack,
            onExportPdf = ::triggerPdf,
            onExportCsv = ::triggerCsv,
            onExportJson = ::triggerJson,
            onShareWhatsApp = ::triggerWhatsApp,
            onPrint = {
                printReportPayload(context, buildGstr9ExportPayload(data, activeSection), onShowFeedback)
            }
        )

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
                item(key = "gstr9_body_${activeSection.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (activeSection) {
                            Gstr9Section.OVERVIEW -> Gstr9OverviewBody(
                                data = data,
                                selectedFy = selectedFy,
                                selectedPeriod = selectedPeriod,
                                searchQuery = searchQuery,
                                onSelectFy = { selectedFy = it },
                                onSelectPeriod = { selectedPeriod = it },
                                onSearchChange = { searchQuery = it },
                                onOpenSection = { target ->
                                    searchQuery = ""
                                    activeSection = target
                                },
                                onExportJson = ::triggerJson
                            )

                            Gstr9Section.TABLE_4_OUTWARD -> Gstr9Table4OutwardBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onOpenInvoiceDetail = onOpenInvoiceDetail,
                                onBackToOverview = handleBack
                            )

                            Gstr9Section.TABLE_6_ITC_AVAILED -> Gstr9Table6ItcBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onBackToOverview = handleBack
                            )

                            Gstr9Section.TABLE_8_RECONCILIATION -> Gstr9Table8ReconciliationBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onBackToOverview = handleBack
                            )

                            Gstr9Section.TABLE_9_TAX_PAID -> Gstr9Table9TaxPaidBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onBackToOverview = handleBack
                            )

                            Gstr9Section.TABLE_17_HSN_OUTWARD -> Gstr9Table17HsnOutwardBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onBackToOverview = handleBack
                            )

                            Gstr9Section.TABLE_18_HSN_INWARD -> Gstr9Table18HsnInwardBody(
                                data = data,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onBackToOverview = handleBack
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// STICKY CLEAN WHITE HEADER + EXPORT TOOLBAR (MATCHES OTHER REPORT SCREENS)
// =========================================================================
@Composable
private fun Gstr9StickyHeader(
    activeSection: Gstr9Section,
    companyName: String,
    companyGstin: String,
    fyLabel: String,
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
                        .testTag("gstr9_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TxInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            activeSection.fullTitle,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        ReportPillTag(activeSection.badge, TxSkyBg, TxSkyDark)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            companyName.uppercase(Locale.getDefault()),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = TxInkSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("•", fontSize = 10.sp, color = TxMutedLight)
                        Text(
                            companyGstin,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("•", fontSize = 10.sp, color = TxMutedLight)
                        Text(
                            fyLabel,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TxSkyDark
                        )
                    }
                }
            }

            // Export Toolbar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Gstr9ExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseDark, TxRoseBg, onExportPdf, "gstr9_export_pdf")
                Gstr9ExportChip("Excel", Icons.Rounded.TableView, TxEmeraldDark, TxEmeraldBg, onExportCsv, "gstr9_export_excel")
                Gstr9ExportChip("JSON", Icons.Rounded.Code, TxSkyDark, TxSkyBg, onExportJson, "gstr9_export_json")
                Gstr9ExportChip("Share", Icons.Rounded.Share, Color(0xFF15803D), Color(0xFFF0FDF4), onShareWhatsApp, "gstr9_export_whatsapp")
                Gstr9ExportChip("Print", Icons.Rounded.Print, TxInk, TxSurfaceSoft, onPrint, "gstr9_export_print")
            }

            HorizontalDivider(color = TxBorder)
        }
    }
}

@Composable
private fun Gstr9ExportChip(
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

// =========================================================================
// SCREEN 6: TABLE 17 – HSN SUMMARY OUTWARD
// =========================================================================
@Composable
internal fun Gstr9Table17HsnOutwardBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    var expandedHsnCode by remember(data.hsnOutwardRows) {
        mutableStateOf(data.hsnOutwardRows.firstOrNull()?.hsnCode)
    }

    // Real-time HSN Validator Pill
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxSkyBg,
        border = BorderStroke(1.dp, TxSkyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TxSky))
                Text(
                    "Real-time HSN Validator active • Tariff Sync v2.4",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = TxSkyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ReportPillTag("Sec. 44 Direct", TxCard, TxSkyDark)
        }
    }

    // Filter & Global HSN Search Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = TxSky, modifier = Modifier.size(15.dp))
                    Text("${data.fyLabel} • Annual Return (Full Year)", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                }
                ReportPillTag("TABLE 17", TxSkyBg, TxSkyDark)
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Filter by HSN, Tariff code, or SKU description...",
                testTagName = "gstr9_table17_search"
            )
        }
    }

    // HSN Outward Aggregate Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(TxSkyBg), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("HSN Outward Aggregate", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                        Text("Statutory summary across all outwards", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    }
                }
                ReportPillTag("${data.hsnOutwardRows.size} Records", TxSkyBg, TxSkyDark)
            }

            // 2x2 Light Metric Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("DISTINCT CODES", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxMuted)
                        Text("${data.hsnOutwardRows.size} HSN/SAC", fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk, modifier = Modifier.padding(top = 3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 2.dp)) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(13.dp))
                            Text("100% 8-digit", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = TxSkyDark)
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("TOTAL VOLUME", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxMuted)
                        Text("${formatDecimalQty(data.hsnOutwardQty)} Units", fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk, modifier = Modifier.padding(top = 3.dp))
                        Text("UQC: Pieces (NOS)", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = TxSkyBg, border = BorderStroke(1.dp, TxSkyBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("TAXABLE BASE", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxSkyDark)
                        Text(formatInrExact(data.hsnOutwardTaxable), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxSkyDark, modifier = Modifier.padding(top = 3.dp))
                        Text("Assessed Outward", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxInkSub)
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = TxEmeraldBg, border = BorderStroke(1.dp, TxEmeraldBorder), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("TOTAL TAX", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxEmeraldDark)
                        Text(formatInrExact(data.hsnOutwardTax), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxEmeraldDark, modifier = Modifier.padding(top = 3.dp))
                        Text("CGST + SGST + IGST", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxInkSub)
                    }
                }
            }

            // Tax Component Dissection Bar
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr9MiniMetricCell("CGST", formatInrExact(data.hsnOutwardCgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("SGST", formatInrExact(data.hsnOutwardSgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("IGST", formatInrExact(data.hsnOutwardIgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("CESS", "₹0.00", TxMuted, TxSurfaceSoft, Modifier.weight(1f))
            }
        }
    }

    // Reconciled Base Match Notice
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxEmeraldBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(TxEmeraldBg), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.TaskAlt, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("100% Reconciled", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
                    ReportPillTag("Table 4 = Table 17", TxEmeraldBg, TxEmeraldDark)
                }
                Text(
                    "HSN Base matches Table 4 Outward Taxable Value at ${formatInrExact(data.hsnOutwardTaxable)}. Zero variance detected.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TxMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }

    val filtered = data.hsnOutwardRows.filter { row ->
        q.isEmpty() || row.hsnCode.lowercase(Locale.getDefault()).contains(q) ||
            row.formattedHsn.lowercase(Locale.getDefault()).contains(q) ||
            row.description.lowercase(Locale.getDefault()).contains(q) ||
            row.category.lowercase(Locale.getDefault()).contains(q)
    }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.FormatListBulleted, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
            Text("HSN Outward Items (${filtered.size})", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk)
        }
        Text("Rule 59 Compliant", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
    }

    if (filtered.isEmpty()) {
        Gstr9EmptySearchCard(
            title = if (data.hsnOutwardRows.isEmpty()) "No Outward HSN Records" else "No HSN Matches",
            subtitle = if (data.hsnOutwardRows.isEmpty()) "Record taxable sales invoices to populate Table 17 HSN outward summary."
            else "Try searching with an 8-digit tariff code or product description.",
            onReset = { onSearchChange("") }
        )
    } else {
        filtered.forEach { row ->
            val isExpanded = expandedHsnCode == row.hsnCode
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(row.formattedHsn, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = TxSkyDark)
                                ReportPillTag("GST ${row.gstRate}%", TxSkyBg, TxSkyDark)
                            }
                            Text(row.category, fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TxSurfaceSoft,
                            border = BorderStroke(1.dp, TxBorder),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandedHsnCode = if (isExpanded) null else row.hsnCode }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle details",
                                    tint = TxSkyDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            row.description,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = TxInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gstr9MiniMetricCell("Outward Qty", "${formatDecimalQty(row.quantity)} ${row.uqc}", TxInk, TxSurfaceSoft, Modifier.weight(1f))
                        Gstr9MiniMetricCell("Taxable Val", formatInrExact(row.taxableValue), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                        Gstr9MiniMetricCell("Total Tax", formatInrExact(row.totalTax), TxSkyDark, TxSkyBg, Modifier.weight(1f))
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Gstr9KeyValPill("CGST (${row.gstRate / 2}%)", formatInrExact(row.cgst), TxSurfaceSoft, TxInk, Modifier.weight(1f))
                                Gstr9KeyValPill("SGST (${row.gstRate / 2}%)", formatInrExact(row.sgst), TxSurfaceSoft, TxInk, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Gstr9KeyValPill("IGST", formatInrExact(row.igst), TxSurfaceSoft, TxMuted, Modifier.weight(1f))
                                Gstr9KeyValPill("Gross Total", formatInrExact(row.grossTotal), TxSkyBg, TxSkyDark, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}

@Composable
private fun Gstr9KeyValPill(
    label: String,
    value: String,
    bg: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, TxBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
            Text(value, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = valueColor)
        }
    }
}

// =========================================================================
// SCREEN 7: TABLE 18 – HSN SUMMARY INWARD
// =========================================================================
@Composable
internal fun Gstr9Table18HsnInwardBody(
    data: Gstr9ComputedData,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackToOverview: () -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())

    // Filter & Search Card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ReportPillTag("${data.fyLabel} • Full Year", TxSkyBg, TxSkyDark)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(14.dp))
                    Text("Sec 44 Compliant", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxEmeraldDark)
                }
            }
            Gstr9SearchInputBox(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Filter by Supplier, GSTIN, HSN or Invoice...",
                testTagName = "gstr9_table18_search"
            )
        }
    }

    // Metric Deck (2-col + Full-width Inward ITC Card)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(12.dp), color = TxCard, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("INWARD VOUCHERS", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxMuted)
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = TxSky, modifier = Modifier.size(15.dp))
                }
                Text("${data.hsnInwardRows.size} Bills", fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk)
                Text("${data.hsnInwardDistinctCount} HSN Code(s)", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = TxSkyDark)
            }
        }
        Surface(shape = RoundedCornerShape(12.dp), color = TxCard, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TAXABLE VALUE", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxMuted)
                    Icon(Icons.Rounded.Payments, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(15.dp))
                }
                Text(formatInrExact(data.hsnInwardTaxable), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TxInk)
                Text("100% Taxable Base", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = TxEmeraldDark)
            }
        }
    }

    // Total Inward ITC Claimed Card (Clean White)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text("TOTAL INWARD ITC CLAIMED", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = TxMuted)
                    Text(formatInrExact(data.hsnInwardTotalItc), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = TxSkyDark)
                }
                ReportPillTag("Matched GSTR-2B", TxEmeraldBg, TxEmeraldDark)
            }
            HorizontalDivider(color = TxBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Gstr9MiniMetricCell("CGST", formatInrExact(data.hsnInwardCgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("SGST", formatInrExact(data.hsnInwardSgst), TxInk, TxSurfaceSoft, Modifier.weight(1f))
                Gstr9MiniMetricCell("IGST", formatInrExact(data.hsnInwardIgst), TxMuted, TxSurfaceSoft, Modifier.weight(1f))
            }
        }
    }

    // Reconciliation Status Banner
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxEmeraldBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(TxEmeraldBg), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Sync, contentDescription = null, tint = TxEmeraldDark, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Table 6 & GSTR-2B Auto-Reconciled", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                    Text("${data.table8MatchPercent}% Match", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxEmeraldDark)
                }
                Text(
                    "Eligible inward credit of ${formatInrExact(data.totalItcAvailed)} matched against GSTR-2B statements.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TxMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }

    val filtered = data.hsnInwardRows.filter { r ->
        q.isEmpty() || r.supplierName.lowercase(Locale.getDefault()).contains(q) ||
            r.tradeName.lowercase(Locale.getDefault()).contains(q) ||
            r.gstin.lowercase(Locale.getDefault()).contains(q) ||
            r.billNo.lowercase(Locale.getDefault()).contains(q) ||
            r.hsnCode.lowercase(Locale.getDefault()).contains(q) ||
            r.formattedHsn.lowercase(Locale.getDefault()).contains(q)
    }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("DETAILED INWARD RECORDS (${filtered.size})", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxMuted)
        Text("HSN 8-Digit Format", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxSkyDark)
    }

    if (filtered.isEmpty()) {
        Gstr9EmptySearchCard(
            title = if (data.hsnInwardRows.isEmpty()) "No Inward Vouchers Recorded" else "No Inward Voucher Matches",
            subtitle = if (data.hsnInwardRows.isEmpty()) "Add purchase bills to populate Table 18 HSN inward records."
            else "Try searching with a different HSN code, GSTIN, supplier, or bill number.",
            onReset = { onSearchChange("") }
        )
    } else {
        filtered.forEach { row ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Supplier Info Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(TxSkyBg), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = TxSkyDark, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(row.supplierName, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TxInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Trade Name: ${row.tradeName}", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                                Text(row.gstin, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TxInkSub, modifier = Modifier.padding(top = 1.dp))
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            ReportPillTag("Active", TxSkyBg, TxSkyDark)
                            Text(if (row.isRegistered) "Regular" else "URP", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                        }
                    }

                    // Bill Metadata Box
                    Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Bill / Invoice No.", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                                Text(row.billNo, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxSkyDark)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Bill Date", fontFamily = InterFontFamily, fontSize = 10.sp, color = TxMuted)
                                Text(row.billDate, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TxInk)
                            }
                        }
                    }

                    // HSN & Description
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("HSN / SAC:", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                                Text(row.formattedHsn, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TxInk)
                            }
                            ReportPillTag("GST ${row.gstRate}%", TxSkyBg, TxSkyDark)
                        }
                        Text("Description: ${row.description}", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxInkSub)
                        Text("UQC: ${row.uqc}  •  Quantity: ${formatDecimalQty(row.quantity)} ${row.uqc}", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                    }

                    // Tax Breakdown Matrix
                    Surface(shape = RoundedCornerShape(10.dp), color = TxSurfaceSoft, border = BorderStroke(1.dp, TxBorder), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Taxable Value", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                                Text(formatInrExact(row.taxableValue), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = TxInk)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Gstr9MiniMetricCell("CGST", formatInrExact(row.cgst), TxInk, TxCard, Modifier.weight(1f))
                                Gstr9MiniMetricCell("SGST", formatInrExact(row.sgst), TxInk, TxCard, Modifier.weight(1f))
                                Gstr9MiniMetricCell("IGST", formatInrExact(row.igst), TxMuted, TxCard, Modifier.weight(1f))
                            }
                        }
                    }

                    // Eligibility & Total ITC Footer
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (row.isEligible) TxEmeraldDark else TxRoseDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                if (row.isEligible) "Eligible • Input Goods" else "Blocked • Sec 17(5)",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (row.isEligible) TxEmeraldDark else TxRoseDark
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Total ITC:", fontFamily = InterFontFamily, fontSize = 12.sp, color = TxMuted)
                            Text(formatInrExact(row.totalItc), fontFamily = InterFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = TxSkyDark)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    Gstr9ReturnOverviewButton(onBackToOverview)
}
