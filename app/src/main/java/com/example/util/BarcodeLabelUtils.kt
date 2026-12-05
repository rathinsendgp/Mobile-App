package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.example.data.StockItemEntity
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.random.Random

enum class LabelPaperPreset(val label: String, val cols: Int, val rows: Int) {
    THERMAL_50X25("50 × 25 mm Thermal Roll", 2, 6),
    THERMAL_38X25("38 × 25 mm Compact", 3, 8),
    A4_SHEET("A4 Label Sheet (24-up)", 3, 8)
}

data class BarcodePrintConfig(
    val preset: LabelPaperPreset = LabelPaperPreset.THERMAL_50X25,
    val showCompanyName: Boolean = true,
    val showPrice: Boolean = true,
    val showSku: Boolean = true,
    val copiesPerItem: Int = 1
)

data class BarcodeLabelPrintItem(
    val item: StockItemEntity,
    val sku: String,
    val barcode: String
)

object BarcodeLabelUtils {

    private val eanL = arrayOf(
        "0001101", "0011001", "0010011", "0111101", "0100011",
        "0110001", "0101111", "0111011", "0110111", "0001011"
    )
    private val eanG = arrayOf(
        "0100111", "0110011", "0011011", "0100001", "0011101",
        "0111001", "0000101", "0010001", "0001001", "0010111"
    )
    private val eanR = arrayOf(
        "1110010", "1100110", "1101100", "1000010", "1011100",
        "1001110", "1010000", "1000100", "1001000", "1110100"
    )
    private val eanParity = arrayOf(
        "LLLLLL", "LLGLGG", "LLGGLG", "LLGGGL", "LGLLGG",
        "LGGLLG", "LGGGLL", "LGLGLG", "LGLGGL", "LGGLGL"
    )

    fun generateIndianEan13(existingBarcodes: Set<String> = emptySet()): String {
        repeat(300) {
            val sb = StringBuilder("890")
            repeat(9) { sb.append(Random.nextInt(0, 10)) }
            val base12 = sb.toString()
            val candidate = base12 + computeEan13Checksum(base12)
            if (candidate !in existingBarcodes) return candidate
        }
        val fallback12 = "890" + System.currentTimeMillis().toString().takeLast(9).padStart(9, '0')
        return fallback12 + computeEan13Checksum(fallback12)
    }

    fun computeEan13Checksum(base12: String): Int {
        var sum = 0
        for (i in 0 until minOf(12, base12.length)) {
            val digit = (base12[i] - '0').coerceIn(0, 9)
            sum += if (i % 2 == 0) digit else digit * 3
        }
        return (10 - (sum % 10)) % 10
    }

    /**
     * Encodes either a valid 13-digit EAN-13 (exact GS1 95-module bit pattern)
     * or falls back to a clean deterministic Code-128 style bar pattern for arbitrary strings.
     */
    fun encodeBarcodeModules(rawCode: String): List<Boolean> {
        val code = rawCode.trim()
        if (code.length == 13 && code.all { it.isDigit() }) {
            val firstDigit = code[0] - '0'
            val parity = eanParity[firstDigit]
            val bits = StringBuilder("101") // Left guard
            for (i in 1..6) {
                val d = code[i] - '0'
                bits.append(if (parity[i - 1] == 'L') eanL[d] else eanG[d])
            }
            bits.append("01010") // Center guard
            for (i in 7..12) {
                val d = code[i] - '0'
                bits.append(eanR[d])
            }
            bits.append("101") // Right guard
            return bits.map { it == '1' }
        }

        // Deterministic bar pattern for CODE-128 / UPC / custom strings
        val source = code.ifBlank { "8900000000000" }
        val bits = StringBuilder("11010010000") // Start B
        source.forEachIndexed { idx, ch ->
            val v = (ch.code * 31 + idx * 7) and 0xFF
            val pattern = listOf(
                "101100110",
                "110010110",
                "100110110",
                "101001110",
                "110100110",
                "100101110",
                "110011010",
                "101110010"
            )[v % 8]
            bits.append(pattern)
        }
        bits.append("1100011101011") // Stop
        return bits.map { it == '1' }
    }

    fun isGuardModule(index: Int, totalModules: Int): Boolean {
        if (totalModules != 95) return false
        return index in 0..2 || index in 45..49 || index in 92..94
    }

    fun writeBarcodeLabelsPdf(
        outputStream: OutputStream,
        companyName: String,
        items: List<BarcodeLabelPrintItem>,
        config: BarcodePrintConfig
    ) {
        val pdf = createLabelsPdfDocument(companyName, items, config)
        try {
            pdf.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdf.close()
        }
    }

    fun printBarcodeLabels(
        context: Context,
        companyName: String,
        items: List<BarcodeLabelPrintItem>,
        config: BarcodePrintConfig
    ): Boolean {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = "BuildX_Barcode_Labels_${items.size}"
        val adapter = object : PrintDocumentAdapter() {
            private var pdfDoc: PdfDocument? = null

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
                pdfDoc?.close()
                pdfDoc = createLabelsPdfDocument(companyName, items, config)
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pdfDoc?.pages?.size ?: 1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDoc?.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }

            override fun onFinish() {
                pdfDoc?.close()
                pdfDoc = null
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        return true
    }

    private fun createLabelsPdfDocument(
        companyName: String,
        items: List<BarcodeLabelPrintItem>,
        config: BarcodePrintConfig
    ): PdfDocument {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 24f
        val cols = config.preset.cols
        val rows = config.preset.rows
        val perPage = cols * rows
        val gapX = 10f
        val gapY = 10f
        val cellW = (pageWidth - margin * 2 - gapX * (cols - 1)) / cols
        val cellH = (pageHeight - margin * 2 - gapY * (rows - 1)) / rows

        val expanded = mutableListOf<BarcodeLabelPrintItem>()
        items.forEach { entry ->
            repeat(config.copiesPerItem.coerceIn(1, 20)) {
                expanded.add(entry)
            }
        }
        if (expanded.isEmpty()) return pdf

        val borderPaint = Paint().apply {
            color = AndroidColor.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val companyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#1E40AF")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.02f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.02f
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.02f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#334155")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.02f
        }
        val barPaint = Paint().apply {
            color = AndroidColor.BLACK
            style = Paint.Style.FILL
        }

        val pageCount = ((expanded.size - 1) / perPage) + 1
        for (p in 0 until pageCount) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, p + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            canvas.drawColor(AndroidColor.WHITE)

            val startIdx = p * perPage
            val endIdx = minOf(expanded.size, startIdx + perPage)
            for (i in startIdx until endIdx) {
                val local = i - startIdx
                val r = local / cols
                val c = local % cols
                val left = margin + c * (cellW + gapX)
                val top = margin + r * (cellH + gapY)
                val centerX = left + cellW / 2f

                canvas.drawRoundRect(left, top, left + cellW, top + cellH, 6f, 6f, borderPaint)

                val entry = expanded[i]
                var cursorY = top + 12f
                if (config.showCompanyName) {
                    canvas.drawText(companyName.uppercase(Locale.getDefault()).take(26), centerX, cursorY, companyPaint)
                    cursorY += 10f
                }
                val shortName = if (entry.item.name.length > 26) entry.item.name.take(25) + "…" else entry.item.name
                canvas.drawText(shortName, centerX, cursorY, titlePaint)
                cursorY += 6f

                val modules = encodeBarcodeModules(entry.barcode)
                val barAreaW = cellW - 20f
                val barAreaH = (cellH - (cursorY - top) - 24f).coerceIn(22f, 44f)
                val barLeft = left + 10f
                val modW = barAreaW / modules.size.coerceAtLeast(1)
                modules.forEachIndexed { mIdx, isBlack ->
                    if (isBlack) {
                        val h = if (isGuardModule(mIdx, modules.size)) barAreaH else barAreaH * 0.88f
                        canvas.drawRect(
                            barLeft + mIdx * modW,
                            cursorY,
                            barLeft + (mIdx + 1) * modW,
                            cursorY + h,
                            barPaint
                        )
                    }
                }
                cursorY += barAreaH + 9f
                canvas.drawText(entry.barcode, centerX, cursorY, codePaint)

                val footerParts = buildList {
                    if (config.showPrice) add(String.format(Locale.ENGLISH, "MRP ₹%.2f", entry.item.salePrice))
                    if (config.showSku) add(entry.sku)
                }
                if (footerParts.isNotEmpty()) {
                    cursorY += 10f
                    canvas.drawText(footerParts.joinToString(" • "), centerX, cursorY, metaPaint)
                }
            }
            pdf.finishPage(page)
        }
        return pdf
    }
}

@Composable
fun BarcodeCanvas(
    code: String,
    modifier: Modifier = Modifier,
    barColor: Color = Color(0xFF0F172A)
) {
    val modules = remember(code) { BarcodeLabelUtils.encodeBarcodeModules(code) }
    ComposeCanvas(modifier = modifier) {
        if (modules.isEmpty()) return@ComposeCanvas
        val total = modules.size
        val moduleWidth = size.width / total.toFloat()
        modules.forEachIndexed { idx, isBar ->
            if (isBar) {
                val barHeight = if (BarcodeLabelUtils.isGuardModule(idx, total)) {
                    size.height
                } else {
                    size.height * 0.87f
                }
                drawRect(
                    color = barColor,
                    topLeft = Offset(x = idx * moduleWidth, y = 0f),
                    size = Size(width = moduleWidth + 0.35f, height = barHeight)
                )
            }
        }
    }
}
