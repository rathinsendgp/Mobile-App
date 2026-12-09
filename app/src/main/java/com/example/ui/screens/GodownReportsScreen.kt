package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.GodownReportFilterState
import com.example.data.GodownReportOutput
import com.example.ui.screens.reports.ReportExportPayload
import com.example.ui.screens.reports.writeXlsxReportToStream
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.BuildXViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val RepGdBg = Color(0xFFF1F5F9)
private val RepGdNavy = Color(0xFF123A63)
private val RepGdBorder = Color(0xFFC9D6E5)

@Composable
fun GodownReportsScreen(
    reportId: String,
    uiState: BuildXUiState,
    viewModel: BuildXViewModel,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedReportId by remember(reportId) { mutableStateOf(reportId.ifBlank { "godown_stock_summary" }) }
    var godownFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var reportOutput by remember { mutableStateOf<GodownReportOutput?>(null) }

    LaunchedEffect(selectedReportId, godownFilter, statusFilter, searchQuery, uiState.godownStock, uiState.stockTransfers) {
        reportOutput = viewModel.generateGodownReportSuspend(
            selectedReportId,
            GodownReportFilterState(
                godownId = godownFilter,
                stockStatus = statusFilter,
                searchQuery = searchQuery
            )
        )
    }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val out = reportOutput ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val headers = out.columns.map { it.label }
                    val rows = out.rows.map { r -> out.columns.map { c -> r[c.key].orEmpty() } }
                    val kpis = out.totals.entries.map { it.key to "%.2f".format(it.value) }
                    val payload = ReportExportPayload(
                        title = out.title,
                        subtitle = "${uiState.activeCompany.name} • ${out.rows.size} rows",
                        companyName = uiState.activeCompany.name,
                        periodLabel = "Live",
                        kpiPairs = kpis,
                        headers = headers,
                        rows = rows
                    )
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        writeXlsxReportToStream(os, payload)
                    } ?: error("Unable to open Excel output stream")
                }
            }.onSuccess { onShowFeedback("${out.title} Excel exported.") }
                .onFailure { onShowFeedback("Excel export failed: ${it.message}") }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val out = reportOutput ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val doc = buildGodownPdfDocument(uiState.activeCompany.name, out)
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { os -> doc.writeTo(os) }
                            ?: error("Unable to write PDF")
                    } finally {
                        doc.close()
                    }
                }
            }.onSuccess { onShowFeedback("${out.title} PDF saved.") }
                .onFailure { onShowFeedback("PDF save failed: ${it.message}") }
        }
    }

    Scaffold(
        containerColor = RepGdBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                            }
                            Column {
                                Text(reportOutput?.title ?: "Godown Report", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("${uiState.activeCompany.name} • ${reportOutput?.rows?.size ?: 0} rows", fontSize = 10.sp, color = Color(0xFF64748B))
                            }
                        }
                        Row {
                            IconButton(onClick = { excelLauncher.launch("${selectedReportId}.xlsx") }) {
                                Icon(Icons.Rounded.TableChart, "Export Excel", tint = Color(0xFF047857))
                            }
                            IconButton(onClick = { pdfLauncher.launch("${selectedReportId}.pdf") }) {
                                Icon(Icons.Rounded.Download, "Save PDF", tint = RepGdNavy)
                            }
                            IconButton(onClick = {
                                val out = reportOutput ?: return@IconButton
                                scope.launch {
                                    shareGodownPdf(context, uiState.activeCompany.name, out, onShowFeedback)
                                }
                            }) {
                                Icon(Icons.Rounded.Print, "Share / Print PDF", tint = RepGdNavy)
                            }
                        }
                    }

                    // Godown & Status filter bar
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            FilterChip(selected = godownFilter == "ALL", onClick = { godownFilter = "ALL" }, label = { Text("All Godowns", fontSize = 10.sp) })
                        }
                        items(uiState.godowns, key = { it.id }) { g ->
                            FilterChip(selected = godownFilter == g.id, onClick = { godownFilter = g.id }, label = { Text(g.name, fontSize = 10.sp) })
                        }
                        listOf("POSITIVE" to "In Stock", "LOW" to "Low", "ZERO" to "Zero", "NEGATIVE" to "Negative", "DAMAGED" to "Damaged").forEach { (s, lbl) ->
                            item {
                                FilterChip(selected = statusFilter == s, onClick = { statusFilter = if (statusFilter == s) "ALL" else s }, label = { Text(lbl, fontSize = 10.sp) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search product, godown, voucher...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    ) { padding ->
        val out = reportOutput
        if (out == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RepGdNavy)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (out.totals.isNotEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, RepGdBorder)) {
                            LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(out.totals.entries.toList()) { (k, v) ->
                                    Column {
                                        Text(k.uppercase(), fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                                        Text("%.2f".format(v), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RepGdNavy, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                }
                if (out.rows.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, RepGdBorder)) {
                            Text("No records matching selected filters.", fontSize = 12.sp, color = Color(0xFF64748B), modifier = Modifier.fillMaxWidth().padding(20.dp))
                        }
                    }
                } else {
                    items(out.rows) { row ->
                        Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, RepGdBorder)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val firstCol = out.columns.firstOrNull()
                                if (firstCol != null) {
                                    Text(row[firstCol.key].orEmpty(), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF0F172A))
                                }
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    out.columns.drop(1).forEach { col ->
                                        Column {
                                            Text(col.label, fontSize = 9.sp, color = Color(0xFF64748B))
                                            Text(row[col.key] ?: "—", fontSize = 11.sp, fontWeight = FontWeight.Medium, fontFamily = if (col.alignRight) FontFamily.Monospace else FontFamily.Default)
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

private fun buildGodownPdfDocument(companyName: String, report: GodownReportOutput): PdfDocument {
    val doc = PdfDocument()
    val pageWidth = 842
    val pageHeight = 595
    val titlePaint = Paint().apply { textSize = 14f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
    val subPaint = Paint().apply { textSize = 10f; color = android.graphics.Color.DKGRAY }
    val textPaint = Paint().apply { textSize = 9f; color = android.graphics.Color.BLACK }

    var pageNum = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
    var canvas = page.canvas
    var y = 36f
    canvas.drawText("$companyName — ${report.title}", 24f, y, titlePaint)
    y += 18f
    canvas.drawText(report.columns.joinToString(" | ") { it.label }.take(135), 24f, y, subPaint)
    y += 14f

    for (row in report.rows) {
        if (y > pageHeight - 30f) {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = 32f
        }
        val line = report.columns.joinToString(" | ") { row[it.key] ?: "-" }.take(140)
        canvas.drawText(line, 24f, y, textPaint)
        y += 13f
    }
    doc.finishPage(page)
    return doc
}

private suspend fun shareGodownPdf(
    context: Context,
    companyName: String,
    report: GodownReportOutput,
    onShowFeedback: (String) -> Unit
) {
    runCatching {
        withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "${report.reportId}.pdf")
            val doc = buildGodownPdfDocument(companyName, report)
            try {
                FileOutputStream(file).use { os -> doc.writeTo(os) }
            } finally {
                doc.close()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, report.title))
            }
        }
    }.onFailure {
        onShowFeedback("Share PDF failed: ${it.message}")
    }
}
