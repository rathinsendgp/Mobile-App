package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.VoucherEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Windows-Parity Native Excel (.xlsx OOXML) + Report PDF & Print Engine for Android.
 * Covers ALL Sale (8), Purchase (4), Payment, E-Way Bill & Accounting/GST Reports
 * with zero third-party dependencies.
 */
object WindowsExcelExporter {

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colLetter(index0: Int): String {
        var n = index0
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    /** Builds a valid, Excel/LibreOffice/Google Sheets compatible `.xlsx` byte array. */
    fun buildXlsxBytes(
        sheetTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): ByteArray = buildWindowsReportXlsxBytes(
        companyName = "",
        title = sheetTitle,
        subtitle = "",
        periodLabel = "",
        fyLabel = "",
        kpiPairs = emptyList(),
        headers = headers,
        rows = rows,
        footerNote = ""
    )

    /**
     * Windows EXE SheetJS (`aoa_to_sheet`) Parity `.xlsx` Generator:
     * Firm Header -> Report Title & Period -> KPI Summary -> Styled Navy Header -> Numeric/Text Data -> Footer.
     * Includes formula-injection guard matching Windows `sanitizeExcelCell`.
     */
    fun buildWindowsReportXlsxBytes(
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String
    ): ByteArray {
        val safeSheet = title.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(28).ifBlank { "Report" }
        fun sanitizeFormula(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return trimmed
            val first = trimmed[0]
            val numericCandidate = trimmed.replace("₹", "").replace("INR", "").replace(",", "").trim()
            val isNumeric = numericCandidate.toDoubleOrNull()?.isFinite() == true
            return if (!isNumeric && (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r')) {
                "'$trimmed"
            } else {
                trimmed
            }
        }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            putEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            putEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEscape(safeSheet)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            putEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            putEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="10"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF153B63"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF153B63"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )

            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")

            var rowNum = 1
            fun appendTextRow(cells: List<String>, styleIdx: Int = 0) {
                sheetXml.append("""<row r="$rowNum">""")
                cells.forEachIndexed { cIdx, raw ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    val clean = sanitizeFormula(raw)
                    val styleAttr = if (styleIdx > 0) """ s="$styleIdx"""" else ""
                    sheetXml.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${xmlEscape(clean)}</t></is></c>""")
                }
                sheetXml.append("</row>")
                rowNum++
            }

            if (companyName.isNotBlank()) {
                appendTextRow(listOf(companyName.uppercase(Locale.US), title, periodLabel, fyLabel).filter { it.isNotBlank() }, styleIdx = 2)
                if (subtitle.isNotBlank()) {
                    appendTextRow(listOf(subtitle), styleIdx = 0)
                }
                if (kpiPairs.isNotEmpty()) {
                    kpiPairs.forEach { (k, v) ->
                        appendTextRow(listOf(k, v), styleIdx = 3)
                    }
                }
                rowNum++ // blank separator row
            }

            // Styled Navy Header Row
            if (headers.isNotEmpty()) {
                appendTextRow(headers, styleIdx = 1)
            }

            // Data rows (numeric detection with currency/comma strip matching Windows SheetJS)
            rows.forEach { row ->
                val isTotalRow = row.firstOrNull()?.uppercase(Locale.US)?.let {
                    it.contains("TOTAL") || it.contains("NET PROFIT") || it.contains("CLOSING")
                } == true
                sheetXml.append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cell ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    val clean = sanitizeFormula(cell)
                    val stripped = clean.replace("₹", "").replace("INR", "").replace(",", "").replace("+", "").trim()
                    val unsignedStripped = stripped.removePrefix("-")
                    val isLeadingZeroCode = unsignedStripped.length > 1 && unsignedStripped.startsWith("0") && !unsignedStripped.startsWith("0.")
                    val numVal = stripped.toDoubleOrNull()
                    if (numVal != null && numVal.isFinite() && !isLeadingZeroCode && stripped.length <= 15 && !clean.contains("%")) {
                        val styleAttr = if (isTotalRow) """ s="3"""" else ""
                        sheetXml.append("""<c r="$ref"$styleAttr><v>$numVal</v></c>""")
                    } else {
                        val styleAttr = if (isTotalRow) """ s="3"""" else ""
                        sheetXml.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${xmlEscape(clean)}</t></is></c>""")
                    }
                }
                sheetXml.append("</row>")
                rowNum++
            }

            if (footerNote.isNotBlank()) {
                rowNum++
                appendTextRow(listOf(footerNote), styleIdx = 0)
            }

            sheetXml.append("</sheetData></worksheet>")
            putEntry("xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return baos.toByteArray()
    }

    /** Standard Windows EXE voucher register columns for all Sale / Purchase / Payment / E-Way docs. */
    fun buildVoucherRegisterXlsx(
        registerTitle: String,
        vouchers: List<VoucherEntity>
    ): ByteArray {
        val headers = listOf(
            "Date", "Doc No.", "Party Name", "Party GSTIN", "Type",
            "Taxable Value", "CGST", "SGST", "IGST", "Cess", "Round Off",
            "Grand Total", "Paid / Received", "Balance Due", "Payment Mode", "Ref / Txn No.", "Status"
        )
        val rows = vouchers.map { v ->
            listOf(
                v.isoDate.ifBlank { v.dateLabel },
                v.officialDocNo?.ifBlank { null } ?: v.voucherNumber,
                v.partyName,
                v.partyGstin,
                v.voucherType,
                String.format(Locale.US, "%.2f", v.taxableValue),
                String.format(Locale.US, "%.2f", v.cgst),
                String.format(Locale.US, "%.2f", v.sgst),
                String.format(Locale.US, "%.2f", v.igst),
                String.format(Locale.US, "%.2f", v.cessAmount),
                String.format(Locale.US, "%.2f", v.roundOff),
                String.format(Locale.US, "%.2f", v.amount),
                String.format(Locale.US, "%.2f", v.paidAmount),
                String.format(Locale.US, "%.2f", v.remainingBalance),
                v.paymentMode,
                v.referenceNumber,
                v.status
            )
        }
        return buildXlsxBytes(registerTitle, headers, rows)
    }

    fun saveXlsxToDownloads(
        context: Context,
        fileBaseName: String,
        bytes: ByteArray
    ): Result<String> = runCatching {
        require(bytes.size > 100 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            "Generated Excel workbook is empty or invalid"
        }
        val safeName = "${fileBaseName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "BUILDxGST_Export" }}.xlsx"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create Excel file in Downloads")
            try {
                resolver.openOutputStream(uri, "w")?.use { os ->
                    os.write(bytes)
                    os.flush()
                } ?: throw IllegalStateException("Unable to write Excel file")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, doneValues, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
            if (!dir.exists()) dir.mkdirs()
            FileOutputStream(File(dir, safeName)).use { os ->
                os.write(bytes)
                os.flush()
            }
        }
        safeName
    }

    fun shareXlsxFile(
        context: Context,
        fileBaseName: String,
        bytes: ByteArray
    ): Result<String> = runCatching {
        val safeName = "${fileBaseName.replace(Regex("[^A-Za-z0-9_-]"), "_")}.xlsx"
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(dir, safeName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Excel ($safeName)"))
        safeName
    }

    /** Generates a real A4 Landscape / Portrait Report PDF matching Windows EXE Report Print layout. */
    fun generateReportPdf(
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String,
        output: OutputStream
    ) {
        val doc = PdfDocument()
        val pageWidth = 842 // A4 Landscape for wide report tables
        val pageHeight = 595
        val titlePaint = Paint().apply {
            color = Color.parseColor("#153B63")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 8.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        val colCount = headers.size.coerceAtLeast(1)
        val usableW = (pageWidth - 56).toFloat()
        val colW = usableW / colCount
        val rowsPerPage = 26
        val chunks = if (rows.isEmpty()) listOf(emptyList()) else rows.chunked(rowsPerPage)

        chunks.forEachIndexed { pageIdx, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = 36f
            canvas.drawText(title, 28f, y, titlePaint)
            y += 14f
            canvas.drawText(subtitle, 28f, y, bodyPaint)
            y += 10f
            canvas.drawLine(28f, y, (pageWidth - 28).toFloat(), y, linePaint)
            y += 14f

            headers.forEachIndexed { cIdx, h ->
                canvas.drawText(h.take(18), 28f + cIdx * colW, y, boldPaint)
            }
            y += 6f
            canvas.drawLine(28f, y, (pageWidth - 28).toFloat(), y, linePaint)
            y += 13f

            pageRows.forEach { row ->
                row.take(colCount).forEachIndexed { cIdx, cell ->
                    canvas.drawText(cell.take(20), 28f + cIdx * colW, y, bodyPaint)
                }
                y += 16f
            }

            canvas.drawText("$footerNote  |  Page ${pageIdx + 1} of ${chunks.size}", 28f, (pageHeight - 20).toFloat(), bodyPaint)
            doc.finishPage(page)
        }
        doc.writeTo(output)
        doc.close()
    }

    fun printReport(
        context: Context,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String
    ): Result<Unit> = runCatching {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Print service unavailable")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${title.replace(" ", "_")}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { os ->
                        generateReportPdf(title, subtitle, headers, rows, footerNote, os)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        pm.print("BUILDxGST $title", adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape()).build())
    }

    /**
     * Windows EXE `build*ReportHtml` + Electron `printToPDF` Parity PDF Generator:
     * Auto-selects A4 Landscape for wide reports (>=7 cols) and A4 Portrait for narrow reports (<=6 cols),
     * draws Firm Header, Report Title, Period/FY badge, 2-col KPI summary box, styled Navy repeating headers,
     * alternating zebra rows, bold total rows, and Footer with page numbers.
     */
    fun writeWindowsReportPdfToStream(
        output: OutputStream,
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String
    ) {
        val doc = PdfDocument()
        val isLandscape = headers.size >= 7
        val pageWidth = if (isLandscape) 842 else 595
        val pageHeight = if (isLandscape) 595 else 842
        val margin = 28f

        val firmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#153B63")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.024f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.024f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
            letterSpacing = 0.018f
        }
        val navyBgPaint = Paint().apply { color = Color.parseColor("#153B63") }
        val zebraBgPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val kpiBgPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.024f
        }
        val boldCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.024f
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.8f
            letterSpacing = 0.018f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }

        fun fitCellTextToWidth(text: String, maxWidth: Float, paint: Paint): String {
            if (maxWidth <= 4f || text.isEmpty()) return ""
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            val ellW = paint.measureText(ellipsis)
            var lo = 0
            var hi = text.length
            while (lo < hi) {
                val mid = (lo + hi + 1) / 2
                if (paint.measureText(text, 0, mid) + ellW <= maxWidth) {
                    lo = mid
                } else {
                    hi = mid - 1
                }
            }
            return if (lo <= 0) ellipsis else text.substring(0, lo) + ellipsis
        }

        val colCount = headers.size.coerceAtLeast(1)
        val usableW = pageWidth - margin * 2f
        val colW = usableW / colCount
        val cellMaxW = (colW - 6f).coerceAtLeast(12f)

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 10f

        fun drawPageHeader() {
            canvas.drawText(companyName.uppercase(Locale.US), margin, y, firmPaint)
            if (fyLabel.isNotBlank()) {
                val fyW = subPaint.measureText(fyLabel)
                canvas.drawText(fyLabel, pageWidth - margin - fyW, y, subPaint)
            }
            y += 16f
            canvas.drawText(title, margin, y, titlePaint)
            y += 12f
            val subLine = listOf(subtitle, periodLabel).filter { it.isNotBlank() }.joinToString("  •  ")
            if (subLine.isNotBlank()) {
                canvas.drawText(subLine, margin, y, subPaint)
                y += 8f
            }
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 12f
        }

        fun drawTableHeader() {
            if (headers.isEmpty()) return
            canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 6f, navyBgPaint)
            headers.forEachIndexed { idx, h ->
                val txt = fitCellTextToWidth(h, cellMaxW, headerTextPaint)
                canvas.drawText(txt, margin + idx * colW + 3f, y + 1f, headerTextPaint)
            }
            y += 15f
        }

        drawPageHeader()

        if (kpiPairs.isNotEmpty()) {
            val kpiRows = kpiPairs.chunked(if (isLandscape) 3 else 2)
            val boxH = kpiRows.size * 15f + 10f
            canvas.drawRect(margin, y - 8f, pageWidth - margin, y - 8f + boxH, kpiBgPaint)
            val kpiColW = usableW / (if (isLandscape) 3f else 2f)
            kpiRows.forEach { chunk ->
                chunk.forEachIndexed { idx, (k, v) ->
                    val x = margin + idx * kpiColW + 6f
                    val keyLabel = fitCellTextToWidth("$k:", (kpiColW * 0.56f).coerceAtLeast(60f), subPaint)
                    canvas.drawText(keyLabel, x, y + 2f, subPaint)
                    val valX = x + maxOf(88f, subPaint.measureText(keyLabel) + 8f)
                    val valMaxW = (margin + (idx + 1) * kpiColW - 6f - valX).coerceAtLeast(24f)
                    canvas.drawText(fitCellTextToWidth(v, valMaxW, boldCellPaint), valX, y + 2f, boldCellPaint)
                }
                y += 15f
            }
            y += 8f
        }

        drawTableHeader()

        rows.forEachIndexed { rIdx, row ->
            if (y > pageHeight - 40f) {
                canvas.drawText("$footerNote  |  Page $pageNum", margin, pageHeight - 16f, subPaint)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 10f
                drawPageHeader()
                drawTableHeader()
            }
            val isTotalRow = row.firstOrNull()?.uppercase(Locale.US)?.let {
                it.contains("TOTAL") || it.contains("NET PROFIT") || it.contains("CLOSING")
            } == true
            if (isTotalRow) {
                canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 5f, kpiBgPaint)
            } else if (rIdx % 2 == 1) {
                canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 5f, zebraBgPaint)
            }
            val paintToUse = if (isTotalRow) boldCellPaint else cellPaint
            row.take(colCount).forEachIndexed { cIdx, cell ->
                val txt = fitCellTextToWidth(cell, cellMaxW, paintToUse)
                canvas.drawText(txt, margin + cIdx * colW + 3f, y, paintToUse)
            }
            y += 5f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 11f
        }

        canvas.drawText("$footerNote  |  Page $pageNum", margin, pageHeight - 16f, subPaint)
        doc.finishPage(page)
        try {
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    fun printWindowsReport(
        context: Context,
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String
    ): Result<Unit> = runCatching {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Print service unavailable")
        val isLandscape = headers.size >= 7
        val mediaSize = if (isLandscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${title.replace(" ", "_")}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { os ->
                        writeWindowsReportPdfToStream(
                            output = os,
                            companyName = companyName,
                            title = title,
                            subtitle = subtitle,
                            periodLabel = periodLabel,
                            fyLabel = fyLabel,
                            kpiPairs = kpiPairs,
                            headers = headers,
                            rows = rows,
                            footerNote = footerNote
                        )
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        pm.print("BUILDxGST $title", adapter, PrintAttributes.Builder().setMediaSize(mediaSize).build())
    }

    /**
     * Saves any report/ledger/statement PDF directly to Downloads (MediaStore on Android 10+).
     */
    fun saveWindowsReportPdfToDownloads(
        context: Context,
        fileBaseName: String,
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String
    ): Result<String> = runCatching {
        val baos = ByteArrayOutputStream()
        writeWindowsReportPdfToStream(
            output = baos,
            companyName = companyName,
            title = title,
            subtitle = subtitle,
            periodLabel = periodLabel,
            fyLabel = fyLabel,
            kpiPairs = kpiPairs,
            headers = headers,
            rows = rows,
            footerNote = footerNote
        )
        val pdfBytes = baos.toByteArray()
        val safeBase = fileBaseName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "BUILDxGST_Report" }
        val fileName = if (safeBase.endsWith(".pdf", true)) safeBase else "$safeBase.pdf"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create Downloads entry for $fileName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                } ?: throw IllegalStateException("Unable to open stream for $fileName")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                "Downloads/$fileName"
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                fos.write(pdfBytes)
                fos.flush()
            }
            outFile.absolutePath
        }
    }

    /**
     * Generates a real PDF file in cacheDir/shared_pdfs and opens Android Share Sheet with `application/pdf`.
     * Selecting WhatsApp, Gmail, Drive, etc. attaches the actual PDF document (never plain text).
     */
    fun shareWindowsReportPdf(
        context: Context,
        fileBaseName: String,
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String,
        extraCaption: String = ""
    ): Result<Unit> = runCatching {
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeBase = fileBaseName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "BUILDxGST_Report" }
        val pdfFile = File(cacheDir, if (safeBase.endsWith(".pdf", true)) safeBase else "$safeBase.pdf")
        FileOutputStream(pdfFile).use { fos ->
            writeWindowsReportPdfToStream(
                output = fos,
                companyName = companyName,
                title = title,
                subtitle = subtitle,
                periodLabel = periodLabel,
                fyLabel = fyLabel,
                kpiPairs = kpiPairs,
                headers = headers,
                rows = rows,
                footerNote = footerNote
            )
            fos.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val caption = extraCaption.ifBlank { "$title ($periodLabel) — $companyName" }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$title — $companyName")
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share $title PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Shares a generated report/ledger/statement PDF directly to WhatsApp / WhatsApp Business
     * (with optional recipient phone JID), falling back cleanly to Android PDF share chooser.
     */
    fun shareWindowsReportPdfOnWhatsApp(
        context: Context,
        fileBaseName: String,
        companyName: String,
        title: String,
        subtitle: String,
        periodLabel: String,
        fyLabel: String,
        kpiPairs: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        footerNote: String,
        recipientPhone: String = "",
        extraCaption: String = ""
    ): Result<Unit> = runCatching {
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeBase = fileBaseName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "BUILDxGST_Report" }
        val pdfFile = File(cacheDir, if (safeBase.endsWith(".pdf", true)) safeBase else "$safeBase.pdf")
        FileOutputStream(pdfFile).use { fos ->
            writeWindowsReportPdfToStream(
                output = fos,
                companyName = companyName,
                title = title,
                subtitle = subtitle,
                periodLabel = periodLabel,
                fyLabel = fyLabel,
                kpiPairs = kpiPairs,
                headers = headers,
                rows = rows,
                footerNote = footerNote
            )
            fos.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val caption = extraCaption.ifBlank { "$title ($periodLabel) — $companyName" }
        val pm = context.packageManager
        val targetPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (targetPkg != null) {
                setPackage(targetPkg)
                val digits = recipientPhone.filter { it.isDigit() }
                if (digits.length >= 10) {
                    val normalized = if (digits.length == 10) "91$digits" else digits
                    putExtra("jid", "$normalized@s.whatsapp.net")
                }
            }
        }
        try {
            if (targetPkg != null) {
                context.startActivity(sendIntent)
            } else {
                context.startActivity(
                    Intent.createChooser(sendIntent, "Share $title PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } catch (_: Exception) {
            sendIntent.setPackage(null)
            context.startActivity(
                Intent.createChooser(sendIntent, "Share $title PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
