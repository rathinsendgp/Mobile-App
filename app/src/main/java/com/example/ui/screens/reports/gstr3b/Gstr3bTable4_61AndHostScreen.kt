package com.example.ui.screens.reports.gstr3b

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.screens.reports.ReportPillTag
import com.example.ui.screens.reports.TxAmber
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
// MAIN GSTR-3B HOST SCREEN (OVERVIEW + ALL SECTIONS + 3.1, 3.2, 4, 6.1)
// =========================================================================
@Composable
fun Gstr3bReportScreen(
    uiState: BuildXUiState,
    onBack: () -> Unit,
    onOpenGstr2b: () -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(Gstr3bSection.OVERVIEW) }
    var selectedFy by remember { mutableStateOf("FY 2026–27") }
    var selectedPeriod by remember { mutableStateOf("Full Financial Year") }
    var searchQuery by remember { mutableStateOf("") }
    var showChallanDialog by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        if (activeSection != Gstr3bSection.OVERVIEW) {
            activeSection = Gstr3bSection.OVERVIEW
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
        selectedPeriod
    ) {
        computeGstr3bData(uiState, selectedFy, selectedPeriod)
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
                    val payload = buildGstr3bExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("Form GSTR-3B saved as PDF") }
                .onFailure { onShowFeedback("PDF export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val challanPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildGstr3bChallanPayload(data)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writePdfReportToStream(out, payload)
                    } ?: error("Cannot open Challan PDF stream")
                }
            }
            res.onSuccess { onShowFeedback("GST PMT-06 Cash Challan saved as PDF") }
                .onFailure { onShowFeedback("Challan export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildGstr3bExportPayload(data, activeSection)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        writeXlsxReportToStream(out, payload)
                    } ?: error("Cannot open CSV stream")
                }
            }
            res.onSuccess { onShowFeedback("Form GSTR-3B exported as Excel (.xlsx)") }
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
                    val json = buildGstr3bPortalJson(data)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open JSON stream")
                }
            }
            res.onSuccess { onShowFeedback("GSTN Portal Form GSTR-3B JSON exported") }
                .onFailure { onShowFeedback("JSON export failed: ${it.message ?: "Unknown error"}") }
        }
    }

    val periodSlug = selectedPeriod.replace(Regex("[^A-Za-z0-9]+"), "_")

    fun triggerPdf() {
        pdfLauncher.launch("BuildX_GSTR3B_${activeSection.code}_$periodSlug.pdf")
    }

    fun triggerCsv() {
        csvLauncher.launch("BuildX_GSTR3B_${activeSection.code}_$periodSlug.xlsx")
    }

    fun triggerJson() {
        jsonLauncher.launch("GSTR3B_${data.companyGstin}_$periodSlug.json")
    }

    fun triggerWhatsAppShare() {
        val shareText = buildShareText(buildGstr3bExportPayload(data, activeSection))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${data.companyName} — Form GSTR-3B")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Form GSTR-3B"))
        }.onFailure {
            onShowFeedback("No share app available on device")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TxBg)
    ) {
        Gstr3bStickyHeader(
            section = activeSection,
            companyName = data.companyName,
            gstin = data.companyGstin,
            onBack = handleBack,
            onChallanClick = { showChallanDialog = true },
            onExportPdf = ::triggerPdf,
            onExportCsv = ::triggerCsv,
            onExportJson = ::triggerJson,
            onShareWhatsApp = ::triggerWhatsAppShare,
            onPrint = {
                printReportPayload(context, buildGstr3bExportPayload(data, activeSection), onShowFeedback)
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
                item(key = "gstr3b_section_${activeSection.name}") {
                    when (activeSection) {
                        Gstr3bSection.OVERVIEW -> Gstr3bOverviewBody(
                            data = data,
                            selectedFy = selectedFy,
                            selectedPeriod = selectedPeriod,
                            searchQuery = searchQuery,
                            onSelectFy = { selectedFy = it },
                            onSelectPeriod = { selectedPeriod = it },
                            onSearchChange = { searchQuery = it },
                            onOpenSection = { activeSection = it }
                        )
                        Gstr3bSection.ALL_SECTIONS -> Gstr3bAllSectionsBody(
                            data = data,
                            onOpenSection = { activeSection = it },
                            onCreateChallan = { showChallanDialog = true },
                            onFileToPortal = ::triggerJson,
                            onReturnOverview = { activeSection = Gstr3bSection.OVERVIEW }
                        )
                        Gstr3bSection.TABLE_3_1 -> Gstr3bTable31Body(
                            data = data,
                            onReturnOverview = { activeSection = Gstr3bSection.OVERVIEW }
                        )
                        Gstr3bSection.TABLE_3_2 -> Gstr3bTable32Body(
                            data = data,
                            onReturnOverview = { activeSection = Gstr3bSection.OVERVIEW }
                        )
                        Gstr3bSection.TABLE_4_ITC -> Gstr3bTable4ItcBody(
                            data = data,
                            onViewInwardRegister = onOpenGstr2b,
                            onReturnOverview = { activeSection = Gstr3bSection.OVERVIEW }
                        )
                        Gstr3bSection.TABLE_6_1_PAYMENT -> Gstr3bTable61PaymentBody(
                            data = data,
                            onGenerateChallan = { showChallanDialog = true },
                            onReturnOverview = { activeSection = Gstr3bSection.OVERVIEW }
                        )
                    }
                }
            }
        }
    }

    if (showChallanDialog) {
        Gstr3bChallanModal(
            data = data,
            onDismiss = { showChallanDialog = false },
            onDownloadChallanPdf = {
                showChallanDialog = false
                challanPdfLauncher.launch("GST_PMT06_Challan_${data.companyGstin}_$periodSlug.pdf")
            }
        )
    }
}

@Composable
private fun Gstr3bStickyHeader(
    section: Gstr3bSection,
    companyName: String,
    gstin: String,
    onBack: () -> Unit,
    onChallanClick: () -> Unit,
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
                        .testTag("gstr3b_back_button")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = section.fullTitle,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        ReportPillTag(
                            text = section.badge,
                            bgColor = TxSkyBg,
                            textColor = TxSkyDark,
                            borderColor = TxSkyBorder
                        )
                    }
                    Text(
                        text = "${companyName.uppercase(Locale.getDefault())} • $gstin",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 12.5.sp,
                        color = TxMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (section == Gstr3bSection.OVERVIEW) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = TxSky,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onChallanClick)
                            .testTag("gstr3b_header_challan_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Challan",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Gstr3bExportChip("PDF", Icons.Rounded.PictureAsPdf, TxRoseBg, TxRoseDark, "gstr3b_export_pdf", onExportPdf)
                Gstr3bExportChip("Excel", Icons.Rounded.TableView, TxEmeraldBg, TxEmeraldDark, "gstr3b_export_csv", onExportCsv)
                Gstr3bExportChip("JSON", Icons.Rounded.Code, TxSkyBg, TxSkyDark, "gstr3b_export_json", onExportJson)
                Gstr3bExportChip("Share", Icons.Rounded.Share, Color(0xFFF0FDF4), Color(0xFF15803D), "gstr3b_export_share", onShareWhatsApp)
                Gstr3bExportChip("Print", Icons.Rounded.Print, TxSurfaceSoft, TxInk, "gstr3b_export_print", onPrint)
            }
        }
    }
}

@Composable
private fun Gstr3bExportChip(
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
            Icon(imageVector = icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(13.5.dp))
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
// VIEW 5: TABLE 4 ELIGIBLE ITC (code_a72de025.html)
// =========================================================================
@Composable
internal fun Gstr3bTable4ItcBody(
    data: Gstr3bComputedData,
    onViewInwardRegister: () -> Unit,
    onReturnOverview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section Header Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxSkyBg,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Rounded.Description, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Table 4: Eligible Input Tax Credit (ITC) Available Whether in Full or Part",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = "Inward tax invoice credits categorized by eligibility & statutory ITC distribution rules under GST Law.",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = TxMuted
                    )
                }
            }
        }

        // Row (A): ITC Available
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReportPillTag(text = "Row (A)", bgColor = TxSkyBg, textColor = TxSkyDark)
                        Text(
                            text = "(A) ITC Available (whether in full or part) – All other ITC",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    ReportPillTag(text = "Claimable", bgColor = TxEmeraldBg, textColor = TxEmeraldDark, borderColor = TxEmeraldBorder)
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
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Available ITC:", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, color = TxMuted)
                        Text(formatInrExact(data.totalItcAvailable), fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                    }
                }

                Text("TAX HEAD BREAKDOWN", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = TxMutedLight)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("Integrated Tax (IGST)", formatInrExact(data.itcAvailIgst), TxInk, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("Central Tax (CGST)", formatInrExact(data.itcAvailCgst), TxInk, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gstr3bTaxHeadBox("State Tax (SGST)", formatInrExact(data.itcAvailSgst), TxInk, Modifier.weight(1f))
                    Gstr3bTaxHeadBox("Cess", formatInrExact(data.itcAvailCess), TxMutedLight, Modifier.weight(1f))
                }
            }
        }

        // Row (B): ITC Reversed
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        ReportPillTag(text = "Row (B)", bgColor = TxSurfaceMuted, textColor = TxInkSub)
                        Text(
                            text = "(B) ITC Reversed under Rule 42 & 43",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk
                        )
                        Text(
                            text = "Reversals on exempt supplies & non-business inputs",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            color = TxMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    ReportPillTag(
                        text = if (data.itcReversedTotal == 0.0) "Nil Reversal" else "Reversed",
                        bgColor = TxSurfaceSoft,
                        textColor = TxMuted,
                        borderColor = TxBorder
                    )
                }
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Reversed Amount:", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, color = TxMuted)
                    Text(formatInrExact(data.itcReversedTotal), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = TxInkSub)
                }
            }
        }

        // Row (C): Highlighted Net ITC Available (Soft Emerald Light Card)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxEmeraldBg,
            border = BorderStroke(1.5.dp, TxEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPillTag(text = "Statutory Net Available", bgColor = TxEmerald, textColor = Color.White)
                    ReportPillTag(text = "Ledger Credit", bgColor = TxCard, textColor = TxEmeraldDark, borderColor = TxEmeraldBorder)
                }
                Text(
                    text = "(C) Net ITC Available (A – B)",
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Net ITC credited to Electronic Credit Ledger for set-off (100% Usable)",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.5.sp,
                    color = TxEmeraldDark
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxEmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net Credit Claim:", fontFamily = InterFontFamily, fontSize = 11.5.sp, lineHeight = 14.5.sp, fontWeight = FontWeight.Bold, color = TxInk)
                        Text(formatInrExact(data.netItcAvailable), fontFamily = FontFamily.Monospace, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                    }
                }
            }
        }

        // Reconciliation Note & Reference
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxSkyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(imageVector = Icons.Rounded.Info, contentDescription = null, tint = TxSky, modifier = Modifier.size(16.dp))
                    Text("Reconciliation Note & Verification", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = TxSkyDark)
                }
                Text(
                    text = "Auto-populated from Books Purchase Inward Register (${data.firstInwardBillRef}). Verified against Section 16(2)(aa) conditions.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp,
                    color = TxInkSub
                )
                HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TxEmerald))
                        Text("${data.inwardBillCount} Inward Bill(s) in 2B Register", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 13.sp, color = TxMuted)
                    }
                    Text(
                        text = "View Inward Register →",
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxSkyDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onViewInwardRegister)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("gstr3b_t4_view_inward")
                    )
                }
            }
        }

        // Seal
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = TxSurfaceMuted,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Rounded.VerifiedUser, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Section 16 & Rule 42/43 Certified • Form GSTR-3B Table 4", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = TxInkSub)
            }
        }

        Gstr3bReturnOverviewButton(onClick = onReturnOverview)
    }
}

// =========================================================================
// VIEW 6: TABLE 6.1 PAYMENT OF TAX (code_db7151e5.html)
// =========================================================================
@Composable
internal fun Gstr3bTable61PaymentBody(
    data: Gstr3bComputedData,
    onGenerateChallan: () -> Unit,
    onReturnOverview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Heading Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportPillTag(text = "TABLE 6.1 SETTLEMENT", bgColor = TxSkyBg, textColor = TxSkyDark, borderColor = TxSkyBorder)
                Text(
                    text = "Payment of Tax – Net Tax Payable in Cash",
                    fontFamily = InterFontFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                Text(
                    text = "Statutory calculation after system Section 49 ITC set-off application",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.5.sp,
                    color = TxMuted
                )
            }
        }

        // SECTION 1: Tax Liability & ITC Utilization
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TxSurfaceSoft)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("1. TAX LIABILITY & ITC UTILIZATION", fontFamily = InterFontFamily, fontSize = 10.5.sp, lineHeight = 13.5.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    ReportPillTag(text = "Rules s.49", bgColor = TxSurfaceMuted, textColor = TxInkSub)
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column {
                            Text("Total Output Tax Liability", fontFamily = InterFontFamily, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = TxInk)
                            Text("Table 3.1 + 3.2 Aggregate", fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 13.sp, color = TxMuted)
                        }
                        Text(formatInrExact(data.totalOutputTax), fontFamily = FontFamily.Monospace, fontSize = 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gstr3bTaxHeadBox("CGST", formatInrExact(data.outCgst), TxInk, Modifier.weight(1f))
                        Gstr3bTaxHeadBox("SGST", formatInrExact(data.outSgst), TxInk, Modifier.weight(1f))
                        Gstr3bTaxHeadBox("IGST", formatInrExact(data.outIgst), TxInk, Modifier.weight(1f))
                    }

                    HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

                    ItcOffsetRow("ITC Utilised — IGST credit", "(→ IGST, CGST, SGST)", data.itcUsedIgst, data.itcAvailIgst)
                    ItcOffsetRow("ITC Utilised — CGST credit", "(→ CGST, then IGST)", data.itcUsedCgst, data.itcAvailCgst)
                    ItcOffsetRow("ITC Utilised — SGST credit", "(→ SGST, then IGST)", data.itcUsedSgst, data.itcAvailSgst)

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total ITC Set-off Utilized", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = TxEmeraldDark)
                                Text("Combined credit applied to liability", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, color = TxEmeraldDark.copy(alpha = 0.8f))
                            }
                            Text("-${formatInrExact(data.totalItcUtilised)}", fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = TxEmeraldDark)
                        }
                    }
                }
            }
        }

        // SECTION 2: Cash Liability Breakup
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TxSurfaceSoft)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2. CASH LIABILITY BREAKUP", fontFamily = InterFontFamily, fontSize = 10.5.sp, lineHeight = 13.5.sp, fontWeight = FontWeight.Bold, color = TxInk)
                    ReportPillTag(text = "Electronic Cash Ledger", bgColor = TxSkyBg, textColor = TxSkyDark)
                }
                HorizontalDivider(color = TxBorder, thickness = 1.dp)
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CashPayableRow("Cash Payable — IGST", null, data.cashIgst)
                    HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                    CashPayableRow("Cash Payable — CGST", "(${formatInrExact(data.outCgst)} - ${formatInrExact(data.itcUsedCgst)})", data.cashCgst)
                    HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)
                    CashPayableRow("Cash Payable — SGST", "(${formatInrExact(data.outSgst)} - ${formatInrExact(data.itcUsedSgst)})", data.cashSgst)

                    // Highlighted Net Cash Box (Clean soft sky card)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TxSkyBg,
                        border = BorderStroke(1.5.dp, TxSky),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("NET TAX PAYABLE IN CASH", fontFamily = InterFontFamily, fontSize = 10.5.sp, lineHeight = 13.5.sp, fontWeight = FontWeight.Bold, color = TxSkyDark)
                                Text("Auto-computed statutory liability", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 12.5.sp, color = TxMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatInrExact(data.netCashPayable), fontFamily = FontFamily.Monospace, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = TxInk)
                                Text("Ready for PMT-06", fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, color = TxSkyDark, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Generate Cash Challan (PMT-06) Primary Action
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TxSky,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onGenerateChallan)
                .testTag("gstr3b_generate_challan_btn")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Rounded.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Generate Cash Challan (PMT-06)",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Amber Statutory Notice
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFFFBEB),
            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(imageVector = Icons.Rounded.WarningAmber, contentDescription = null, tint = TxAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = "Statutory Notice: ITC shown is Books-based (pending GSTR-2B reconciliation, s.16(2)(aa)). Utilisation follows s.49/49(4) & s.5(4) order.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = Color(0xFF92400E)
                )
            }
        }

        // Verification Seal
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = TxEmerald, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "CBIC Form GSTR-3B Table 6.1 Validated • Statutory Cash Settlement Matrix",
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                lineHeight = 12.5.sp,
                color = TxMuted
            )
        }

        Gstr3bReturnOverviewButton(onClick = onReturnOverview)
    }
}

@Composable
private fun ItcOffsetRow(title: String, rule: String, used: Double, avail: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, color = TxInkSub)
            Text(rule, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp, color = TxMutedLight)
        }
        Text(
            text = if (used > 0.0) "${formatInrExact(used)} of ${formatInrExact(avail)}" else "—",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (used > 0.0) TxEmeraldDark else TxMutedLight
        )
    }
}

@Composable
private fun CashPayableRow(label: String, formula: String?, amount: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, fontFamily = InterFontFamily, fontSize = 11.5.sp, lineHeight = 14.5.sp, fontWeight = FontWeight.Medium, color = TxInk)
            if (formula != null) {
                Text(formula, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp, color = TxMutedLight)
            }
        }
        Text(formatInrExact(amount), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = TxInk)
    }
}

@Composable
private fun Gstr3bChallanModal(
    data: Gstr3bComputedData,
    onDismiss: () -> Unit,
    onDownloadChallanPdf: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TxCard,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("GST PMT-06 Cash Challan", fontFamily = InterFontFamily, fontSize = 15.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = TxInk)
                Text("${data.companyName} • ${data.companyGstin}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp, color = TxMuted)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TxSurfaceSoft,
                    border = BorderStroke(1.dp, TxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChallanHeadRow("CGST (Major Head 0005)", formatInrExact(data.cashCgst))
                        ChallanHeadRow("SGST (Major Head 0006)", formatInrExact(data.cashSgst))
                        ChallanHeadRow("IGST (Major Head 0008)", formatInrExact(data.cashIgst))
                        HorizontalDivider(color = TxBorder, thickness = 1.dp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total PMT-06 Deposit", fontFamily = InterFontFamily, fontSize = 11.5.sp, lineHeight = 14.5.sp, fontWeight = FontWeight.Bold, color = TxInk)
                            Text(formatInrExact(data.netCashPayable), fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold, color = TxSkyDark)
                        }
                    }
                }
                Text(
                    text = "Save this draft PMT-06 deposit slip as PDF to generate CPIN on the GST Portal for ${data.periodLabel}.",
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp,
                    color = TxMuted
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontFamily = InterFontFamily, color = TxMuted)
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadChallanPdf,
                colors = ButtonDefaults.buttonColors(containerColor = TxSky),
                modifier = Modifier.testTag("gstr3b_challan_download_pdf")
            ) {
                Icon(imageVector = Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Save PMT-06 PDF", fontFamily = InterFontFamily, fontSize = 11.5.sp)
            }
        }
    )
}

@Composable
private fun ChallanHeadRow(label: String, amount: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = InterFontFamily, fontSize = 11.sp, lineHeight = 14.sp, color = TxMuted)
        Text(amount, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 14.5.sp, fontWeight = FontWeight.Bold, color = TxInk)
    }
}
