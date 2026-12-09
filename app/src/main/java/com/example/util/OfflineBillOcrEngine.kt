package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class OfflineBillExtractionResult(
    val rawText: String,
    val lines: List<String>,
    val sourceLabel: String,
    val pageCount: Int
)

/**
 * 100% Free, 100% Offline, On-Device Bill OCR & PDF Extraction Engine.
 * - Images (Camera / Gallery): Google ML Kit on-device Text Recognition with 2D tabular row reconstruction.
 * - PDFs: Offline PDFBox text extraction first; automatic Android PdfRenderer -> ML Kit OCR fallback for scanned PDFs.
 * Zero cloud APIs, zero network requests, zero recurring cost.
 */
object OfflineBillOcrEngine {

    @Volatile
    private var pdfBoxInitialized = false
    private const val MAX_OCR_IMAGE_DIM = 2200
    private const val MAX_OCR_LONG_DIM = 4400
    private const val MAX_OCR_PIXELS = 5_500_000f
    private const val MAX_PDF_PAGES = 8

    fun createTempBillPhotoUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "bill_scans").apply { mkdirs() }
        // Clean up old temp scan images older than 1 hour
        val cutoff = System.currentTimeMillis() - 3_600_000L
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val photoFile = File(dir, "bill_photo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        return uri to photoFile
    }

    suspend fun extractFromImageUri(
        context: Context,
        imageUri: Uri,
        onProgress: (String) -> Unit = {}
    ): OfflineBillExtractionResult = withContext(Dispatchers.IO) {
        onProgress("Preparing image locally...")
        val bitmap = decodeOrientedBitmap(context, imageUri)
            ?: throw IllegalStateException("Could not decode the selected image.")
        try {
            onProgress("Running offline on-device OCR...")
            val mlText = recognizeBitmapOffline(bitmap)
            val rows = reconstructTabularRows(mlText)
            val raw = rows.joinToString("\n")
            OfflineBillExtractionResult(
                rawText = raw,
                lines = rows,
                sourceLabel = "Offline OCR (Image)",
                pageCount = 1
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    suspend fun extractFromPdfUri(
        context: Context,
        pdfUri: Uri,
        onProgress: (String) -> Unit = {}
    ): OfflineBillExtractionResult = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "bill_scans").apply { mkdirs() }
        val tempPdf = File(tempDir, "bill_pdf_${System.currentTimeMillis()}.pdf")
        try {
            onProgress("Reading PDF file locally...")
            context.contentResolver.openInputStream(pdfUri)?.use { input ->
                FileOutputStream(tempPdf).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not open the selected PDF file.")

            if (tempPdf.length() <= 0L) {
                throw IllegalStateException("The selected PDF file is empty.")
            }

            // 1. Try 100% offline selectable text extraction via PDFBox
            onProgress("Extracting selectable PDF text...")
            val (pdfText, pdfPages) = extractSelectableTextWithPdfBox(context, tempPdf)
            val selectableLines = pdfText
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val meaningfulChars = selectableLines.sumOf { line -> line.count { it.isLetterOrDigit() } }
            val hasParsedItems = if (meaningfulChars >= 35) {
                OfflineBillParser.parseExtractedLines(selectableLines).isNotEmpty()
            } else {
                false
            }

            if (meaningfulChars >= 35 && hasParsedItems) {
                return@withContext OfflineBillExtractionResult(
                    rawText = selectableLines.joinToString("\n"),
                    lines = selectableLines,
                    sourceLabel = "Offline PDF Text (${pdfPages}p)",
                    pageCount = pdfPages
                )
            }

            // 2. Scanned / Image PDF fallback: render pages locally via Android PdfRenderer + ML Kit OCR
            onProgress("Scanned PDF detected — rendering pages for offline OCR...")
            val ocrRows = mutableListOf<String>()
            var renderedPages = 0
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val totalPages = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                    renderedPages = totalPages
                    for (pageIndex in 0 until totalPages) {
                        onProgress("Running offline OCR on PDF page ${pageIndex + 1} of $totalPages...")
                        renderer.openPage(pageIndex).use { page ->
                            val targetScale = (1900f / max(page.width, 1)).coerceIn(1.5f, 3.0f)
                            val maxUniformScale = min(
                                MAX_OCR_IMAGE_DIM.toFloat() / max(page.width, 1),
                                MAX_OCR_LONG_DIM.toFloat() / max(page.height, 1)
                            )
                            val safeScale = min(targetScale, maxUniformScale).coerceAtLeast(1.0f)
                            val bmpW = (page.width * safeScale).roundToInt().coerceAtLeast(1)
                            val bmpH = (page.height * safeScale).roundToInt().coerceAtLeast(1)
                            val pageBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(pageBitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val mlText = recognizeBitmapOffline(pageBitmap)
                                ocrRows.addAll(reconstructTabularRows(mlText))
                            } finally {
                                if (!pageBitmap.isRecycled) pageBitmap.recycle()
                            }
                        }
                    }
                }
            }

            // If OCR returned rows, use them; otherwise fall back to whatever selectable text we got
            val finalLines = if (ocrRows.isNotEmpty()) ocrRows else selectableLines
            val finalLabel = if (ocrRows.isNotEmpty()) {
                "Offline PDF OCR (${renderedPages}p)"
            } else {
                "Offline PDF Text (${pdfPages}p)"
            }
            OfflineBillExtractionResult(
                rawText = finalLines.joinToString("\n"),
                lines = finalLines,
                sourceLabel = finalLabel,
                pageCount = max(renderedPages, pdfPages)
            )
        } finally {
            tempPdf.delete()
        }
    }

    private fun extractSelectableTextWithPdfBox(context: Context, pdfFile: File): Pair<String, Int> {
        return runCatching {
            if (!pdfBoxInitialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                pdfBoxInitialized = true
            }
            PDDocument.load(pdfFile).use { doc ->
                val pageCount = doc.numberOfPages
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    wordSeparator = "  "
                    startPage = 1
                    endPage = pageCount.coerceAtMost(MAX_PDF_PAGES)
                }
                val text = stripper.getText(doc).orEmpty()
                text to pageCount
            }
        }.getOrElse { "" to 1 }
    }

    private suspend fun recognizeBitmapOffline(bitmap: Bitmap): Text {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
        } finally {
            runCatching { recognizer.close() }
        }
    }

    /**
     * Reconstructs true visual horizontal invoice table rows using ML Kit's 2D bounding boxes.
     * Elements on the same horizontal band (same product row across columns) are sorted left-to-right
     * and separated with double-spaces so tabular column alignment is preserved.
     */
    private fun reconstructTabularRows(mlText: Text): List<String> {
        data class RawLineBox(
            val text: String,
            val centerX: Float,
            val centerY: Float,
            val height: Float,
            val angleRad: Float?
        )

        data class LineBox(
            val text: String,
            val left: Float,
            val centerY: Float,
            val height: Float
        )

        val rawBoxes = mutableListOf<RawLineBox>()
        mlText.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val clean = line.text.trim()
                val rect = line.boundingBox
                if (clean.isNotEmpty() && rect != null) {
                    val pts = line.cornerPoints
                    val computedAngle = if (pts != null && pts.size >= 2 && clean.length >= 4) {
                        val dx = (pts[1].x - pts[0].x).toDouble()
                        val dy = (pts[1].y - pts[0].y).toDouble()
                        if (dx > 20.0) {
                            val theta = atan2(dy, dx).toFloat()
                            if (abs(theta) <= 0.22f) theta else null
                        } else null
                    } else null
                    rawBoxes.add(
                        RawLineBox(
                            text = clean,
                            centerX = (rect.left + rect.right) / 2f,
                            centerY = (rect.top + rect.bottom) / 2f,
                            height = (rect.bottom - rect.top).coerceAtLeast(8).toFloat(),
                            angleRad = computedAngle
                        )
                    )
                }
            }
        }
        if (rawBoxes.isEmpty()) {
            return mlText.text.lines().map { it.trim() }.filter { it.isNotBlank() }
        }

        // Deskew coordinates using median baseline tilt so slightly angled camera photos keep Name + Qty + Rate on the same row
        val validAngles = rawBoxes.mapNotNull { it.angleRad }.sorted()
        val medianAngle = if (validAngles.size >= 3) validAngles[validAngles.size / 2] else 0f
        val cosA = cos(medianAngle)
        val sinA = sin(medianAngle)

        val boxes = rawBoxes.map { b ->
            val rotX = b.centerX * cosA + b.centerY * sinA
            val rotY = -b.centerX * sinA + b.centerY * cosA
            LineBox(
                text = b.text,
                left = rotX,
                centerY = rotY,
                height = b.height
            )
        }

        val sortedHeights = boxes.map { it.height }.sorted()
        val medianHeight = sortedHeights[sortedHeights.size / 2]
        val yTolerance = max(medianHeight * 0.62f, 14f)

        val sortedByY = boxes.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<LineBox>>()
        val rowCenters = mutableListOf<Float>()

        for (box in sortedByY) {
            var matchedRowIdx = -1
            var bestDist = Float.MAX_VALUE
            for (i in rows.indices) {
                val dist = abs(box.centerY - rowCenters[i])
                val localTol = max(yTolerance, box.height * 0.58f)
                if (dist <= localTol && dist < bestDist) {
                    bestDist = dist
                    matchedRowIdx = i
                }
            }
            if (matchedRowIdx >= 0) {
                val target = rows[matchedRowIdx]
                target.add(box)
                rowCenters[matchedRowIdx] = target.map { it.centerY }.average().toFloat()
            } else {
                rows.add(mutableListOf(box))
                rowCenters.add(box.centerY)
            }
        }

        return rows
            .sortedBy { row -> row.map { it.centerY }.average() }
            .map { row ->
                row.sortedBy { it.left }
                    .joinToString("  ") { it.text }
                    .trim()
            }
            .filter { it.isNotBlank() }
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while ((bounds.outWidth / sampleSize > MAX_OCR_LONG_DIM * 2) ||
            (bounds.outHeight / sampleSize > MAX_OCR_LONG_DIM * 2) ||
            ((bounds.outWidth / sampleSize).toLong() * (bounds.outHeight / sampleSize).toLong() > 20_000_000L)
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = runCatching {
            context.contentResolver.openInputStream(uri)?.use { exifStream ->
                when (
                    ExifInterface(exifStream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val maxSide = max(rawBitmap.width, rawBitmap.height).toFloat()
        val totalPixels = rawBitmap.width.toFloat() * rawBitmap.height.toFloat()
        val dimScale = if (maxSide > MAX_OCR_LONG_DIM) MAX_OCR_LONG_DIM.toFloat() / maxSide else 1f
        val pixelScale = if (totalPixels > MAX_OCR_PIXELS) sqrt(MAX_OCR_PIXELS / totalPixels) else 1f
        val scale = min(dimScale, pixelScale)

        if (rotationDegrees == 0f && scale >= 0.99f) return rawBitmap

        val matrix = Matrix().apply {
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
            if (scale < 0.99f) postScale(scale, scale)
        }
        val transformed = Bitmap.createBitmap(
            rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
        )
        if (transformed !== rawBitmap && !rawBitmap.isRecycled) {
            rawBitmap.recycle()
        }
        return transformed
    }
}
