package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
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
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.BankAccountEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.util.DecimalPlacesUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Complete Windows-parity Android GST PDF, Thermal Receipt, PrintManager,
 * Real PdfRenderer Preview, and WhatsApp PDF Attachment Engine.
 *
 * Supports all 7 active Windows layouts (`modern`, `tally`, `landscape`, `minimal`,
 * `executive`, `thermal_3inch`, `thermal_2inch`), all 6 paper/orientation modes,
 * and all 9 Sale + Purchase document types.
 */
object InvoicePdfPrinter {

    private val ONES = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val TENS = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun twoDigitWords(n: Int): String {
        if (n <= 0) return ""
        if (n < 20) return ONES[n]
        val t = n / 10
        val o = n % 10
        return if (o == 0) TENS[t] else "${TENS[t]} ${ONES[o]}"
    }

    private fun threeDigitWords(n: Int): String {
        val h = n / 100
        val rem = n % 100
        return when {
            h > 0 && rem > 0 -> "${ONES[h]} Hundred ${twoDigitWords(rem)}"
            h > 0 -> "${ONES[h]} Hundred"
            else -> twoDigitWords(rem)
        }
    }

    fun formatDiscPct(pct: Double): String {
        if (!pct.isFinite() || pct <= 0.004) return "0%"
        val rounded = (pct * 100.0).roundToLong() / 100.0
        return when {
            rounded % 1.0 == 0.0 -> "${rounded.toInt()}%"
            (rounded * 10.0) % 1.0 == 0.0 -> String.format(Locale.US, "%.1f%%", rounded)
            else -> String.format(Locale.US, "%.2f%%", rounded)
        }
    }

    /** Exact Indian Rupee numbering system (Crore / Lakh / Thousand / Hundred / Paise). */
    fun amountToIndianWords(amount: Double): String {
        val safe = abs(amount)
        val totalPaise = (safe * 100.0).roundToLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()

        if (rupees == 0L && paise == 0) return "Rupees Zero Only"

        val parts = mutableListOf<String>()
        var rem = rupees
        val crore = (rem / 10_000_000L).toInt()
        rem %= 10_000_000L
        val lakh = (rem / 100_000L).toInt()
        rem %= 100_000L
        val thousand = (rem / 1_000L).toInt()
        rem %= 1_000L
        val hundredPart = rem.toInt()

        if (crore > 0) parts.add("${threeDigitWords(crore)} Crore")
        if (lakh > 0) parts.add("${twoDigitWords(lakh)} Lakh")
        if (thousand > 0) parts.add("${twoDigitWords(thousand)} Thousand")
        if (hundredPart > 0) parts.add(threeDigitWords(hundredPart))

        val rupeeStr = if (parts.isEmpty()) "Zero" else parts.joinToString(" ")
        return if (paise > 0) {
            "Rupees $rupeeStr and ${twoDigitWords(paise)} Paise Only"
        } else {
            "Rupees $rupeeStr Only"
        }
    }

    data class InvoicePartyMeta(
        val companyAddress: String = "",
        val companyPhone: String = "",
        val companyEmail: String = "",
        val companyPan: String = "",
        val companyState: String = "",
        val partyAddress: String = "",
        val partyPhone: String = "",
        val partyState: String = "",
        val logoUri: String = "",
        val signatureUri: String = "",
        val partyPrevBalance: Double? = null,
        val supplierInvoiceNo: String = ""
    )

    private data class ThemePalette(
        val borderColor: Int,
        val headerBg: Int,
        val headerText: Int,
        val theadBg: Int,
        val theadText: Int,
        val accentText: Int,
        val mutedText: Int,
        val doubleOuterBorder: Boolean = false,
        val useSerif: Boolean = false,
        val darkBannerHeader: Boolean = false,
        val showSealCircle: Boolean = false
    )

    private fun paletteFor(templateId: String): ThemePalette = when (templateId) {
        "tally" -> ThemePalette(
            borderColor = Color.rgb(15, 23, 42),
            headerBg = Color.rgb(255, 251, 235),
            headerText = Color.rgb(30, 58, 138),
            theadBg = Color.rgb(254, 243, 199),
            theadText = Color.rgb(15, 23, 42),
            accentText = Color.rgb(30, 58, 138),
            mutedText = Color.rgb(71, 85, 105),
            doubleOuterBorder = true,
            useSerif = true
        )
        "landscape" -> ThemePalette(
            borderColor = Color.rgb(8, 145, 178),
            headerBg = Color.rgb(236, 254, 255),
            headerText = Color.rgb(14, 116, 144),
            theadBg = Color.rgb(207, 250, 254),
            theadText = Color.rgb(15, 23, 42),
            accentText = Color.rgb(8, 145, 178),
            mutedText = Color.rgb(71, 85, 105)
        )
        "minimal" -> ThemePalette(
            borderColor = Color.rgb(203, 213, 225),
            headerBg = Color.WHITE,
            headerText = Color.rgb(30, 41, 59),
            theadBg = Color.rgb(248, 250, 252),
            theadText = Color.rgb(51, 65, 85),
            accentText = Color.rgb(71, 85, 105),
            mutedText = Color.rgb(100, 116, 139)
        )
        "executive" -> ThemePalette(
            borderColor = Color.rgb(15, 23, 42),
            headerBg = Color.rgb(11, 31, 59),
            headerText = Color.WHITE,
            theadBg = Color.rgb(11, 31, 59),
            theadText = Color.WHITE,
            accentText = Color.rgb(11, 31, 59),
            mutedText = Color.rgb(71, 85, 105),
            darkBannerHeader = true,
            showSealCircle = true
        )
        else -> ThemePalette( // "modern" default
            borderColor = Color.rgb(15, 23, 42),
            headerBg = Color.rgb(248, 250, 252),
            headerText = Color.rgb(15, 23, 42),
            theadBg = Color.rgb(241, 245, 249),
            theadText = Color.rgb(15, 23, 42),
            accentText = Color.rgb(15, 23, 42),
            mutedText = Color.rgb(71, 85, 105)
        )
    }

    private fun fmtMoney(amount: Double, decimalPlaces: Int): String =
        DecimalPlacesUtils.formatAmountRaw(amount, decimalPlaces)

    private fun fmtQty(qty: Double, decimalPlaces: Int): String =
        if (decimalPlaces == 0 && abs(qty - qty.roundToLong()) < 0.001) qty.roundToLong().toString()
        else DecimalPlacesUtils.formatAmountRaw(qty, decimalPlaces)

    private fun buildUpiQrBitmap(upiId: String, payeeName: String, amount: Double, sizePx: Int): Bitmap? {
        if (upiId.isBlank()) return null
        return runCatching {
            val encodedName = URLEncoder.encode(payeeName.ifBlank { "Merchant" }, "UTF-8")
            val amtPart = if (amount > 0.0) "&am=${String.format(Locale.US, "%.2f", amount)}" else ""
            val uri = "upi://pay?pa=${upiId.trim()}&pn=$encodedName$amtPart&cu=INR"
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val bitMatrix = QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private fun loadBitmapFromUriOrBase64(context: Context?, uriOrData: String?): Bitmap? {
        if (uriOrData.isNullOrBlank()) return null
        return runCatching {
            when {
                uriOrData.startsWith("data:image", ignoreCase = true) -> {
                    val b64 = uriOrData.substringAfter(",", "")
                    if (b64.isBlank()) return null
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                uriOrData.startsWith("content://") || uriOrData.startsWith("file://") -> {
                    context?.contentResolver?.openInputStream(Uri.parse(uriOrData))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                File(uriOrData).exists() -> BitmapFactory.decodeFile(uriOrData)
                else -> null
            }
        }.getOrNull()
    }

    fun generateVoucherPdf(
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        output: OutputStream,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings = WindowsPrintSettings(),
        context: Context? = null
    ) {
        if (printSettings.isThermal) {
            renderThermalPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                explicitDocTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = output,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                settings = printSettings
            )
        } else {
            renderLaserPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                explicitDocTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = output,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                settings = printSettings,
                context = context
            )
        }
    }

    private fun pageDimensionsPts(settings: WindowsPrintSettings): Pair<Int, Int> {
        return when (settings.effectiveMasterOption) {
            "A4_LANDSCAPE" -> 842 to 595
            "A5_PORTRAIT" -> 420 to 595
            "A5_LANDSCAPE" -> 595 to 420
            else -> 595 to 842 // A4_PORTRAIT
        }
    }

    private fun renderLaserPdf(
        companyName: String,
        companyGstin: String,
        explicitDocTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        output: OutputStream,
        primaryBank: BankAccountEntity?,
        termsText: String,
        meta: InvoicePartyMeta,
        settings: WindowsPrintSettings,
        context: Context?
    ) {
        val doc = PdfDocument()
        val (pageWidth, pageHeight) = pageDimensionsPts(settings)
        val palette = paletteFor(settings.templateId)
        val spec = WindowsPrintCatalog.resolveDocSpec(voucher.voucherType, voucher.isBillOfSupply)
        val displayTitle = settings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply)
            .ifBlank { explicitDocTitle.uppercase(Locale.US) }

        val isA5 = settings.effectiveMasterOption.startsWith("A5")
        val scale = if (isA5) 0.82f else 1.0f
        val bodyPt = settings.invoiceBodyPt * scale
        val companyPt = settings.companyNamePt * scale
        val margin = if (isA5) 18f else 24f
        val topOffset = (settings.topMarginMm.coerceIn(0, 50) * 2.8346f).coerceAtMost(pageHeight * 0.25f)
        val contentRight = pageWidth - margin
        val contentWidth = contentRight - margin

        val baseFamily = if (palette.useSerif) Typeface.SERIF else Typeface.SANS_SERIF
        val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerText
            textSize = companyPt
            typeface = Typeface.create(baseFamily, Typeface.BOLD)
        }
        val paintDocBanner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerText
            textSize = (bodyPt + 2.5f).coerceAtLeast(10f)
            typeface = Typeface.create(baseFamily, Typeface.BOLD)
        }
        val paintSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.darkBannerHeader) Color.rgb(226, 232, 240) else palette.mutedText
            textSize = (bodyPt - 0.8f).coerceAtLeast(6.8f)
            typeface = Typeface.create(baseFamily, Typeface.NORMAL)
        }
        val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = bodyPt
            typeface = Typeface.create(baseFamily, Typeface.NORMAL)
        }
        val paintBodyMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.mutedText
            textSize = (bodyPt - 1.0f).coerceAtLeast(6.5f)
            typeface = Typeface.create(baseFamily, Typeface.NORMAL)
        }
        val paintBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = bodyPt
            typeface = Typeface.create(baseFamily, Typeface.BOLD)
        }
        val paintThead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.theadText
            textSize = (bodyPt - 1.0f).coerceAtLeast(6.5f)
            typeface = Typeface.create(baseFamily, Typeface.BOLD)
        }
        val paintTable = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = (bodyPt - 0.9f).coerceAtLeast(6.5f)
            typeface = Typeface.create(baseFamily, Typeface.NORMAL)
        }
        val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderColor
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }
        val paintBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderColor
            strokeWidth = if (palette.doubleOuterBorder) 1.8f else 1.0f
            style = Paint.Style.STROKE
        }
        val paintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        // Dynamic column layout matching Windows `buildColumnSegments()`
        val isInterState = voucher.isInterState || voucher.igst > 0.001
        val colConfigMap = settings.columns.associateBy { it.key }
        fun isColShown(key: String, defaultShow: Boolean = true): Boolean = colConfigMap[key]?.show ?: defaultShow
        fun colWeight(key: String, defaultW: Int): Int = colConfigMap[key]?.width ?: defaultW

        data class ActiveCol(val key: String, val label: String, val weight: Int, val alignRight: Boolean)
        val activeCols = mutableListOf<ActiveCol>()
        if (isColShown("col_sl", true)) activeCols.add(ActiveCol("col_sl", "#", colWeight("col_sl", 40), false))
        activeCols.add(ActiveCol("col_name", colConfigMap["col_name"]?.title ?: "Item / HSN", colWeight("col_name", 260), false))
        if (isColShown("col_hsn", true) && !isA5) activeCols.add(ActiveCol("col_hsn", "HSN", colWeight("col_hsn", 78), false))
        if (isColShown("col_qty", true)) activeCols.add(ActiveCol("col_qty", "Qty", colWeight("col_qty", 65), true))
        if (isColShown("col_mrp", true) && !isA5) activeCols.add(ActiveCol("col_mrp", "MRP", colWeight("col_mrp", 75), true))
        if (isColShown("col_rate", true)) activeCols.add(ActiveCol("col_rate", "Rate", colWeight("col_rate", 82), true))
        if (isColShown("col_disc_pct", true)) activeCols.add(ActiveCol("col_disc_pct", "Disc%", colWeight("col_disc_pct", 62), true))
        if (isColShown("col_taxable", true)) activeCols.add(ActiveCol("col_taxable", "Taxable", colWeight("col_taxable", 88), true))
        if (isColShown("col_gst_rate", true)) activeCols.add(ActiveCol("col_gst_rate", if (isInterState) "IGST%" else "GST%", colWeight("col_gst_rate", 62), true))
        if (isColShown("col_total", true)) activeCols.add(ActiveCol("col_total", "Total", colWeight("col_total", 96), true))

        val totalWeight = activeCols.sumOf { it.weight }.coerceAtLeast(1)
        val colLefts = FloatArray(activeCols.size)
        val colRights = FloatArray(activeCols.size)
        var cx = margin
        activeCols.forEachIndexed { idx, col ->
            colLefts[idx] = cx
            val w = (col.weight.toFloat() / totalWeight.toFloat()) * contentWidth
            cx += w
            colRights[idx] = if (idx == activeCols.lastIndex) contentRight else cx
        }

        val showSupplierGstin = settings.includeGstin || (spec.isTaxStatutoryDoc && companyGstin.isNotBlank())
        val logoBmp = if (settings.printLogo) loadBitmapFromUriOrBase64(context, meta.logoUri) else null
        val sigBmp = loadBitmapFromUriOrBase64(context, settings.signatureImage ?: meta.signatureUri)

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        fun drawPageFrame(c: Canvas) {
            c.drawRect(margin, margin + topOffset, contentRight, pageHeight - margin, paintBorder)
            if (palette.doubleOuterBorder) {
                val inner = Paint(paintLine).apply { strokeWidth = 0.7f }
                c.drawRect(margin + 3f, margin + topOffset + 3f, contentRight - 3f, pageHeight - margin - 3f, inner)
            }
        }

        fun drawTableHeader(c: Canvas, yStart: Float): Float {
            val headerH = 18f * scale
            paintFill.color = palette.theadBg
            c.drawRect(margin + 1f, yStart, contentRight - 1f, yStart + headerH, paintFill)
            c.drawLine(margin, yStart, contentRight, yStart, paintLine)
            c.drawLine(margin, yStart + headerH, contentRight, yStart + headerH, paintLine)
            val textY = yStart + headerH - 5f * scale
            activeCols.forEachIndexed { idx, col ->
                if (col.alignRight) {
                    val tw = paintThead.measureText(col.label)
                    c.drawText(col.label, (colRights[idx] - tw - 4f).coerceAtLeast(colLefts[idx] + 2f), textY, paintThead)
                } else {
                    c.drawText(col.label, colLefts[idx] + 4f, textY, paintThead)
                }
            }
            return yStart + headerH
        }

        fun startContinuationPage(): Float {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            drawPageFrame(canvas)
            var cy = margin + topOffset + 14f
            canvas.drawText(
                "$displayTitle — ${voucher.voucherNumber} (Contd. Page $pageNum)",
                margin + 8f,
                cy,
                paintBold
            )
            cy += 8f
            return drawTableHeader(canvas, cy)
        }

        drawPageFrame(canvas)
        var y = margin + topOffset

        // --- 1. TOP HEADER BANNER ---
        val headerHeight = if (isA5) 62f else 74f
        paintFill.color = palette.headerBg
        canvas.drawRect(margin + 1f, y + 1f, contentRight - 1f, y + headerHeight, paintFill)

        var titleLeft = margin + 10f
        if (logoBmp != null) {
            val logoBox = if (isA5) 36f else 44f
            val dst = RectF(margin + 8f, y + 8f, margin + 8f + logoBox, y + 8f + logoBox)
            canvas.drawBitmap(logoBmp, null, dst, null)
            titleLeft = margin + 14f + logoBox
        }

        // Document title + Copy Stamp on right
        val legalTitle = if (settings.templateId == "tally" && spec.isTaxStatutoryDoc) {
            "$displayTitle (Rule 46 CGST)"
        } else displayTitle
        val titleW = paintDocBanner.measureText(legalTitle)
        canvas.drawText(legalTitle, contentRight - titleW - 10f, y + 19f, paintDocBanner)
        if (settings.copyStampLabel.isNotBlank()) {
            val stampW = paintSub.measureText(settings.copyStampLabel)
            canvas.drawText(settings.copyStampLabel, contentRight - stampW - 10f, y + 31f, paintSub)
        }
        val docNoLine = "${spec.docNumberLabel} ${voucher.voucherNumber}"
        val docNoW = paintSub.measureText(docNoLine)
        canvas.drawText(docNoLine, contentRight - docNoW - 10f, y + 43f, paintSub)
        val dateText = if (spec.usesValidUntil && voucher.dueDate.isNotBlank()) {
            "Date: ${voucher.dateLabel}  •  Valid: ${voucher.dueDate}"
        } else {
            "Date: ${voucher.dateLabel}"
        }
        val dateW = paintSub.measureText(dateText)
        canvas.drawText(dateText, contentRight - dateW - 10f, y + 54f, paintSub)

        // Company Name & Details on left
        var hy = y + 20f
        if (settings.printLegalName) {
            val cleanCompany = companyName.ifBlank { "BUILDxGST Enterprise" }
            canvas.drawText(cleanCompany.take(38), titleLeft, hy, paintTitle)
            hy += (companyPt + 3f)
        }
        if (showSupplierGstin && companyGstin.isNotBlank()) {
            val gstLine = buildString {
                append("GSTIN: $companyGstin")
                if (meta.companyPan.isNotBlank()) append("  |  PAN: ${meta.companyPan}")
            }
            canvas.drawText(gstLine.take(55), titleLeft, hy, paintSub)
            hy += 10.5f
        }
        if (meta.companyAddress.isNotBlank()) {
            canvas.drawText(meta.companyAddress.take(58), titleLeft, hy, paintSub)
            hy += 10.5f
        }
        if (settings.includeContactEmail) {
            val contactLine = listOfNotNull(
                meta.companyPhone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                meta.companyEmail.takeIf { it.isNotBlank() }?.let { "Email: $it" }
            ).joinToString("  |  ")
            if (contactLine.isNotBlank()) {
                canvas.drawText(contactLine.take(58), titleLeft, hy, paintSub)
            }
        }
        y += headerHeight
        canvas.drawLine(margin, y, contentRight, y, paintLine)

        // --- 2. PARTY & DOCUMENT METADATA BOX (Inward vs Outward direction) ---
        val midX = margin + contentWidth * 0.56f
        val metaStartY = y
        var ly = y + 12f
        val partyHeading = if (spec.isPurchase) "SUPPLIER / VENDOR:" else "BILL TO:"
        canvas.drawText(partyHeading, margin + 8f, ly, paintBold)
        ly += 11f
        canvas.drawText(voucher.partyName.ifBlank { "Cash / Walk-in" }.take(44), margin + 8f, ly, paintBold)
        ly += 10.5f
        if (voucher.partyGstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${voucher.partyGstin}", margin + 8f, ly, paintBodyMuted)
            ly += 10f
        }
        if (meta.partyAddress.isNotBlank()) {
            canvas.drawText(meta.partyAddress.take(48), margin + 8f, ly, paintBodyMuted)
            ly += 10f
        }
        if (meta.partyPhone.isNotBlank()) {
            canvas.drawText("Ph: ${meta.partyPhone}", margin + 8f, ly, paintBodyMuted)
            ly += 10f
        }

        var ry = y + 12f
        canvas.drawText("Place of Supply: ${voucher.placeOfSupply.ifBlank { meta.companyState.ifBlank { "Same State" } }}", midX + 8f, ry, paintBody)
        ry += 10.5f
        canvas.drawText("Payment Mode: ${voucher.paymentMode.ifBlank { "Cash / Credit" }}", midX + 8f, ry, paintBody)
        ry += 10.5f
        if (spec.isPurchase && meta.supplierInvoiceNo.isNotBlank() && meta.supplierInvoiceNo != voucher.voucherNumber) {
            canvas.drawText("Supplier Inv No: ${meta.supplierInvoiceNo}", midX + 8f, ry, paintBold)
            ry += 10.5f
        }
        if (voucher.dueDate.isNotBlank() && !spec.usesValidUntil) {
            canvas.drawText("Due Date: ${voucher.dueDate}", midX + 8f, ry, paintBodyMuted)
            ry += 10f
        }
        if (settings.showPrevClosingBal && meta.partyPrevBalance != null) {
            canvas.drawText("Party Bal: ₹${fmtMoney(abs(meta.partyPrevBalance), settings.displayDecimalPlaces)}", midX + 8f, ry, paintBodyMuted)
            ry += 10f
        }

        y = max(ly, ry) + 4f
        canvas.drawLine(midX, metaStartY, midX, y, paintLine)
        canvas.drawLine(margin, y, contentRight, y, paintLine)

        // --- 3. ITEM TABLE ---
        y = drawTableHeader(canvas, y)
        val rowHeight = 16.5f * scale
        val bottomReserve = if (isA5) 140f else 175f

        var totalMrpValue = 0.0
        var totalLineDiscount = 0.0
        val uomTotals = linkedMapOf<String, Double>()

        if (lineItems.isEmpty()) {
            canvas.drawText("1", colLefts[0] + 4f, y + 12f, paintTable)
            val nameIdx = activeCols.indexOfFirst { it.key == "col_name" }.coerceAtLeast(0)
            canvas.drawText(voucher.note.ifBlank { displayTitle }.take(40), colLefts[nameIdx] + 4f, y + 12f, paintTable)
            val totIdx = activeCols.lastIndex
            val amtStr = fmtMoney(voucher.amount, settings.displayDecimalPlaces)
            canvas.drawText(amtStr, colRights[totIdx] - paintTable.measureText(amtStr) - 4f, y + 12f, paintTable)
            y += rowHeight
        } else {
            lineItems.forEachIndexed { idx, item ->
                if (y + rowHeight > pageHeight - margin - 24f) {
                    y = startContinuationPage()
                }
                val mrpUnit = if (item.mrp > 0.0) item.mrp else item.rate
                totalMrpValue += mrpUnit * item.qty
                totalLineDiscount += item.discountAmount
                val uom = item.unit.ifBlank { "PCS" }.uppercase(Locale.US)
                uomTotals[uom] = (uomTotals[uom] ?: 0.0) + item.qty

                val textY = y + rowHeight - 4.5f * scale
                activeCols.forEachIndexed { cIdx, col ->
                    val cellText = when (col.key) {
                        "col_sl" -> "${idx + 1}"
                        "col_name" -> {
                            val hsnSuffix = if (!activeCols.any { it.key == "col_hsn" } && item.hsnCode.isNotBlank()) " [${item.hsnCode}]" else ""
                            (item.itemName + hsnSuffix).take(if (isA5) 26 else 36)
                        }
                        "col_hsn" -> item.hsnCode.ifBlank { "-" }.take(8)
                        "col_qty" -> "${fmtQty(item.qty, settings.displayDecimalPlaces)} ${item.unit.ifBlank { "" }}".trim()
                        "col_mrp" -> if (item.mrp > 0.0) fmtMoney(item.mrp, settings.displayDecimalPlaces) else "-"
                        "col_rate" -> fmtMoney(item.rate, settings.displayDecimalPlaces)
                        "col_disc_pct" -> formatDiscPct(item.discountPercent)
                        "col_taxable" -> fmtMoney(item.taxableAmount, settings.displayDecimalPlaces)
                        "col_gst_rate" -> "${item.gstRate.toInt()}%"
                        "col_total" -> fmtMoney(item.totalAmount, settings.displayDecimalPlaces)
                        else -> ""
                    }
                    if (col.alignRight) {
                        val tw = paintTable.measureText(cellText)
                        canvas.drawText(cellText, (colRights[cIdx] - tw - 4f).coerceAtLeast(colLefts[cIdx] + 2f), textY, paintTable)
                    } else {
                        canvas.drawText(cellText, colLefts[cIdx] + 4f, textY, paintTable)
                    }
                }
                y += rowHeight
                val rowDivider = Paint(paintLine).apply { color = Color.rgb(226, 232, 240); strokeWidth = 0.4f }
                canvas.drawLine(margin + 1f, y, contentRight - 1f, y, rowDivider)
            }
        }

        // Optional blank filler rows (`minLineRows`)
        val extraBlankRows = (settings.minLineRows - lineItems.size).coerceIn(0, 12)
        repeat(extraBlankRows) {
            if (y + rowHeight < pageHeight - margin - bottomReserve) {
                y += rowHeight
                val rowDivider = Paint(paintLine).apply { color = Color.rgb(241, 245, 249); strokeWidth = 0.35f }
                canvas.drawLine(margin + 1f, y, contentRight - 1f, y, rowDivider)
            }
        }

        // Quantity Summation bar
        if (settings.showQuantitySummation && uomTotals.isNotEmpty()) {
            val qtyStr = "Total Qty: " + uomTotals.entries.joinToString(" + ") { (u, q) -> "${fmtQty(q, settings.displayDecimalPlaces)} $u" }
            canvas.drawText(qtyStr, margin + 8f, y + 11f, paintBold)
            y += 15f
        }
        canvas.drawLine(margin, y, contentRight, y, paintLine)

        // Ensure room for Totals + HSN + Footer
        if (y + bottomReserve > pageHeight - margin) {
            y = startContinuationPage()
        }

        // --- 4. TOTALS + TAX BREAKDOWN + AMOUNT IN WORDS ---
        val totalsTopY = y
        val rightColX = margin + contentWidth * 0.57f
        var ty = y + 12f
        val taxableVal = if (voucher.taxableValue > 0.0) voucher.taxableValue else lineItems.sumOf { it.taxableAmount }.takeIf { it > 0.0 } ?: voucher.amount
        val cgst = voucher.cgst
        val sgst = voucher.sgst
        val igst = voucher.igst

        fun drawTotalRow(label: String, value: String, bold: Boolean = false) {
            val p = if (bold) paintBold else paintBody
            canvas.drawText(label, rightColX + 8f, ty, p)
            val vw = p.measureText(value)
            canvas.drawText(value, contentRight - vw - 8f, ty, p)
            ty += (bodyPt + 3.2f)
        }

        drawTotalRow("Taxable Value", "₹${fmtMoney(taxableVal, settings.displayDecimalPlaces)}")
        if (settings.showTotalMrpDiscount && totalLineDiscount > 0.005) {
            drawTotalRow("Total Discount", "-₹${fmtMoney(totalLineDiscount, settings.displayDecimalPlaces)}")
        }
        if (igst > 0.004) {
            drawTotalRow("IGST", "₹${fmtMoney(igst, settings.displayDecimalPlaces)}")
        } else {
            if (cgst > 0.004) drawTotalRow("CGST", "₹${fmtMoney(cgst, settings.displayDecimalPlaces)}")
            if (sgst > 0.004) drawTotalRow("SGST", "₹${fmtMoney(sgst, settings.displayDecimalPlaces)}")
        }
        if (voucher.cessAmount > 0.004) {
            drawTotalRow("Cess", "₹${fmtMoney(voucher.cessAmount, settings.displayDecimalPlaces)}")
        }
        if (settings.showRoundOffLine && abs(voucher.roundOff) > 0.001) {
            val sign = if (voucher.roundOff >= 0) "+" else "-"
            drawTotalRow("Round Off", "${sign}₹${fmtMoney(abs(voucher.roundOff), settings.displayDecimalPlaces)}")
        }
        canvas.drawLine(rightColX, ty - 6f, contentRight, ty - 6f, paintLine)
        ty += 4f
        drawTotalRow("GRAND TOTAL", "₹${fmtMoney(voucher.amount, settings.displayDecimalPlaces)}", bold = true)
        if (voucher.paidAmount > 0.004) {
            drawTotalRow("Received", "₹${fmtMoney(voucher.paidAmount, settings.displayDecimalPlaces)}")
        }
        if (voucher.remainingBalance > 0.004) {
            drawTotalRow("Balance Due", "₹${fmtMoney(voucher.remainingBalance, settings.displayDecimalPlaces)}", bold = true)
        }

        // Left side of totals: Amount in Words + You Saved Banner + HSN Summary
        var leftY = totalsTopY + 12f
        if (settings.printAmountInWords) {
            canvas.drawText("Amount in Words:", margin + 8f, leftY, paintBold)
            leftY += 10.5f
            val words = amountToIndianWords(voucher.amount)
            val chunkLen = if (isA5) 42 else 54
            words.chunked(chunkLen).take(2).forEach { chunk ->
                canvas.drawText(chunk.trim(), margin + 8f, leftY, paintBodyMuted)
                leftY += 10f
            }
        }
        val mrpSavings = (totalMrpValue - voucher.amount).coerceAtLeast(0.0)
        if (settings.includeYouSavedBanner && spec.showsSavingsBanner && !spec.isPurchase && mrpSavings > 0.5) {
            leftY += 2f
            val savedPaint = Paint(paintBold).apply { color = Color.rgb(22, 163, 74) }
            canvas.drawText("You Saved ₹${fmtMoney(mrpSavings, settings.displayDecimalPlaces)} on MRP!", margin + 8f, leftY, savedPaint)
            leftY += 11f
        }
        if (settings.displayTaxSummary && lineItems.isNotEmpty()) {
            val hsnGroups = lineItems.groupBy { it.hsnCode.ifBlank { "NA" } to it.gstRate.toInt() }
            leftY += 2f
            canvas.drawText("HSN/SAC Tax Summary:", margin + 8f, leftY, paintBold)
            leftY += 10f
            hsnGroups.entries.take(4).forEach { (key, grp) ->
                val grpTaxable = grp.sumOf { it.taxableAmount }
                val grpTax = grp.sumOf { it.cgst + it.sgst + it.igst }
                canvas.drawText(
                    "HSN ${key.first} @ ${key.second}%: Taxbl ₹${fmtMoney(grpTaxable, settings.displayDecimalPlaces)} | Tax ₹${fmtMoney(grpTax, settings.displayDecimalPlaces)}",
                    margin + 8f,
                    leftY,
                    paintBodyMuted
                )
                leftY += 9.5f
            }
        }

        y = max(ty, leftY) + 4f
        canvas.drawLine(rightColX, totalsTopY, rightColX, y, paintLine)
        canvas.drawLine(margin, y, contentRight, y, paintLine)

        // --- 5. FOOTER: BANK + OFFLINE UPI QR + TERMS + SIGNATORY ---
        val footerTop = y
        var fy = y + 12f
        val effectiveTerms = settings.defaultTermsText.ifBlank { termsText }

        if (settings.showBankQr && primaryBank != null) {
            canvas.drawText("Bank Details:", margin + 8f, fy, paintBold)
            fy += 10f
            canvas.drawText("${primaryBank.bankName}  |  A/c: ${primaryBank.accountNumber}", margin + 8f, fy, paintBodyMuted)
            fy += 9.5f
            val ifscUpi = listOfNotNull(
                primaryBank.ifscCode.takeIf { it.isNotBlank() }?.let { "IFSC: $it" },
                primaryBank.upiId.takeIf { it.isNotBlank() }?.let { "UPI: $it" }
            ).joinToString("  |  ")
            if (ifscUpi.isNotBlank()) {
                canvas.drawText(ifscUpi, margin + 8f, fy, paintBodyMuted)
                fy += 9.5f
            }
            val qrBmp = buildUpiQrBitmap(primaryBank.upiId, companyName, voucher.remainingBalance.takeIf { it > 0.0 } ?: voucher.amount, 120)
            if (qrBmp != null) {
                val qrSize = if (isA5) 44f else 54f
                val qrLeft = rightColX - qrSize - 8f
                if (qrLeft > margin + 120f) {
                    canvas.drawBitmap(qrBmp, null, RectF(qrLeft, footerTop + 6f, qrLeft + qrSize, footerTop + 6f + qrSize), null)
                    canvas.drawText("Scan UPI", qrLeft + 8f, footerTop + qrSize + 14f, paintBodyMuted)
                }
            }
        }

        if (settings.printTerms && effectiveTerms.isNotBlank()) {
            fy += 2f
            canvas.drawText("Terms & Conditions:", margin + 8f, fy, paintBold)
            fy += 10f
            effectiveTerms.lines().take(3).forEach { line ->
                canvas.drawText(line.take(if (isA5) 45 else 62), margin + 8f, fy, paintBodyMuted)
                fy += 9.5f
            }
        }

        if (settings.printDispatchVerification) {
            val sigX = rightColX + 8f
            var sy = footerTop + 12f
            canvas.drawText("For ${companyName.ifBlank { "BUILDxGST" }.take(28)}", sigX, sy, paintBold)
            sy += 6f
            if (sigBmp != null) {
                canvas.drawBitmap(sigBmp, null, RectF(sigX, sy, sigX + 72f, sy + 28f), null)
                sy += 32f
            } else {
                if (palette.showSealCircle) {
                    canvas.drawCircle(contentRight - 28f, sy + 18f, 16f, paintLine)
                }
                sy += 30f
            }
            canvas.drawText(settings.authSignatoryName.ifBlank { "Authorized Signatory" }, sigX, sy, paintBodyMuted)
            if (settings.preparedByName.isNotBlank() || settings.checkedByName.isNotBlank()) {
                sy += 10f
                val prep = listOfNotNull(
                    settings.preparedByName.takeIf { it.isNotBlank() }?.let { "Prepared: $it" },
                    settings.checkedByName.takeIf { it.isNotBlank() }?.let { "Checked: $it" }
                ).joinToString("  |  ")
                canvas.drawText(prep, sigX, sy, paintBodyMuted)
            }
        }

        doc.finishPage(page)
        doc.writeTo(output)
        doc.close()
    }

    /**
     * Exact Windows `ThermalInvoiceReceipt.tsx` parity for 80mm (3-inch = 226pt)
     * and 58mm (2-inch = 164pt) continuous thermal roll receipts.
     */
    private fun renderThermalPdf(
        companyName: String,
        companyGstin: String,
        explicitDocTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        output: OutputStream,
        primaryBank: BankAccountEntity?,
        termsText: String,
        meta: InvoicePartyMeta,
        settings: WindowsPrintSettings
    ) {
        val is58 = settings.effectiveThermalWidth == "58mm"
        val pageWidth = if (is58) 164 else 226
        val margin = 6f
        val contentRight = pageWidth - margin
        val centerX = pageWidth / 2f

        val spec = WindowsPrintCatalog.resolveDocSpec(voucher.voucherType, voucher.isBillOfSupply)
        val displayTitle = settings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply)
            .ifBlank { explicitDocTitle.uppercase(Locale.US) }

        val qrBmp = if (settings.showBankQr && primaryBank != null && primaryBank.upiId.isNotBlank()) {
            buildUpiQrBitmap(primaryBank.upiId, companyName, voucher.remainingBalance.takeIf { it > 0.0 } ?: voucher.amount, 120)
        } else null

        val estimatedHeight = (230 + lineItems.size * (if (is58) 22 else 18) + (if (qrBmp != null) 88 else 0) + (if (settings.printTerms) 42 else 0)).coerceAtLeast(280)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create())
        val canvas = page.canvas

        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = if (is58) 9.5f else 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = if (is58) 6.5f else 7.5f
            typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
        }
        val pLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = if (is58) 6.8f else 7.8f
            typeface = Typeface.MONOSPACE; textAlign = Paint.Align.LEFT
        }
        val pLeftBold = Paint(pLeft).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
        val pRight = Paint(pLeft).apply { textAlign = Paint.Align.RIGHT }
        val pRightBold = Paint(pLeftBold).apply { textAlign = Paint.Align.RIGHT }
        val pDash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; strokeWidth = 0.6f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }

        var y = 14f
        if (settings.printLegalName) {
            canvas.drawText(companyName.ifBlank { "BUILDxGST" }.take(if (is58) 22 else 28), centerX, y, pTitle)
            y += 11f
        }
        if ((settings.includeGstin || spec.isTaxStatutoryDoc) && companyGstin.isNotBlank()) {
            canvas.drawText("GSTIN: $companyGstin", centerX, y, pSub)
            y += 9f
        }
        if (meta.companyPhone.isNotBlank()) {
            canvas.drawText("Ph: ${meta.companyPhone}", centerX, y, pSub)
            y += 9f
        }
        canvas.drawText(displayTitle, centerX, y + 2f, pTitle)
        y += 10f
        canvas.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        canvas.drawText("${spec.docNumberLabel} ${voucher.voucherNumber}", margin, y, pLeftBold)
        canvas.drawText(voucher.dateLabel, contentRight, y, pRight)
        y += 10f
        canvas.drawText("${if (spec.isPurchase) "Vendor" else "Party"}: ${voucher.partyName.take(if (is58) 20 else 28)}", margin, y, pLeft)
        y += 9f
        if (spec.isPurchase && meta.supplierInvoiceNo.isNotBlank()) {
            canvas.drawText("Sup Inv: ${meta.supplierInvoiceNo}", margin, y, pLeft)
            y += 9f
        }
        canvas.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        // Thermal column headers: 80mm = 4-col (ITEM/QTY/RATE/AMT), 58mm = 3-col (ITEM/QTY/AMT)
        if (is58) {
            canvas.drawText("ITEM", margin, y, pLeftBold)
            canvas.drawText("QTY", contentRight - 42f, y, pRightBold)
            canvas.drawText("AMT", contentRight, y, pRightBold)
        } else {
            canvas.drawText("ITEM", margin, y, pLeftBold)
            canvas.drawText("QTY", contentRight - 82f, y, pRightBold)
            canvas.drawText("RATE", contentRight - 44f, y, pRightBold)
            canvas.drawText("AMT", contentRight, y, pRightBold)
        }
        y += 5f
        canvas.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        lineItems.forEach { item ->
            canvas.drawText(item.itemName.take(if (is58) 24 else 32), margin, y, pLeft)
            y += 9f
            if (is58) {
                canvas.drawText("@${fmtMoney(item.rate, settings.displayDecimalPlaces)} GST ${item.gstRate.toInt()}%", margin + 2f, y, pLeft)
                canvas.drawText(fmtQty(item.qty, settings.displayDecimalPlaces), contentRight - 42f, y, pRight)
                canvas.drawText(fmtMoney(item.totalAmount, settings.displayDecimalPlaces), contentRight, y, pRight)
            } else {
                canvas.drawText("HSN:${item.hsnCode.ifBlank { "-" }} ${item.gstRate.toInt()}%", margin + 2f, y, pLeft)
                canvas.drawText(fmtQty(item.qty, settings.displayDecimalPlaces), contentRight - 82f, y, pRight)
                canvas.drawText(fmtMoney(item.rate, settings.displayDecimalPlaces), contentRight - 44f, y, pRight)
                canvas.drawText(fmtMoney(item.totalAmount, settings.displayDecimalPlaces), contentRight, y, pRight)
            }
            y += 10f
        }

        canvas.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        if (voucher.igst > 0.004) {
            canvas.drawText("IGST", margin, y, pLeft)
            canvas.drawText(fmtMoney(voucher.igst, settings.displayDecimalPlaces), contentRight, y, pRight)
            y += 9f
        } else if (voucher.cgst + voucher.sgst > 0.004) {
            canvas.drawText("CGST+SGST", margin, y, pLeft)
            canvas.drawText(fmtMoney(voucher.cgst + voucher.sgst, settings.displayDecimalPlaces), contentRight, y, pRight)
            y += 9f
        }
        if (settings.showRoundOffLine && abs(voucher.roundOff) > 0.001) {
            canvas.drawText("Round Off", margin, y, pLeft)
            canvas.drawText(fmtMoney(voucher.roundOff, settings.displayDecimalPlaces), contentRight, y, pRight)
            y += 9f
        }
        canvas.drawText("GRAND TOTAL", margin, y + 2f, pLeftBold)
        canvas.drawText("₹${fmtMoney(voucher.amount, settings.displayDecimalPlaces)}", contentRight, y + 2f, pRightBold)
        y += 12f
        canvas.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        if (qrBmp != null) {
            val qrSize = if (is58) 60f else 74f
            canvas.drawBitmap(qrBmp, null, RectF(centerX - qrSize / 2f, y, centerX + qrSize / 2f, y + qrSize), null)
            y += qrSize + 10f
            canvas.drawText("Scan UPI to Pay", centerX, y, pSub)
            y += 10f
        }
        canvas.drawText("Thank you for your business!", centerX, y, pSub)

        doc.finishPage(page)
        doc.writeTo(output)
        doc.close()
    }

    /**
     * Renders actual PDF pages to Bitmaps using Android's native PdfRenderer
     * so users get a true WYSIWYG Preview of the generated PDF.
     */
    fun renderPdfPagesToBitmaps(pdfFile: File, maxPages: Int = 5): List<Bitmap> {
        if (!pdfFile.exists() || pdfFile.length() < 100) return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = min(renderer.pageCount, maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        }
        return bitmaps
    }

    fun generatePreviewPdfFile(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null
    ): File {
        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context)
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeDoc = voucher.voucherNumber.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Preview" }
        val outFile = File(dir, "preview_${safeDoc}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { fos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = fos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context
            )
            fos.flush()
        }
        return outFile
    }

    fun savePdfToDownloads(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null
    ): Result<String> = runCatching {
        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context)
        val safeDoc = voucher.voucherNumber.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val fileName = "$safeDoc.pdf"

        val pdfBytes = ByteArrayOutputStream().use { baos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = baos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context
            )
            baos.toByteArray()
        }
        require(pdfBytes.size > 100 && pdfBytes[0] == '%'.code.toByte() && pdfBytes[1] == 'P'.code.toByte()) {
            "Generated PDF buffer is invalid (${pdfBytes.size} bytes)"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore failed to create Downloads entry for $fileName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                } ?: throw IllegalStateException("Unable to open output stream for $fileName")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, doneValues, null, null)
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

    fun shareVoucherPdf(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null
    ): Result<Unit> = runCatching {
        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context)
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeDoc = voucher.voucherNumber.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val pdfFile = File(cacheDir, "$safeDoc.pdf")
        FileOutputStream(pdfFile).use { fos ->
            generateVoucherPdf(companyName, companyGstin, docTitle, voucher, lineItems, fos, primaryBank, termsText, meta, resolvedSettings, context)
            fos.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$docTitle ${voucher.voucherNumber} — $companyName")
            putExtra(Intent.EXTRA_TEXT, "$docTitle ${voucher.voucherNumber} for ${voucher.partyName} — Total ₹${DecimalPlacesUtils.formatAmountRaw(voucher.amount, resolvedSettings.displayDecimalPlaces)}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share $docTitle PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Direct WhatsApp / WhatsApp Business PDF Attachment Sharing.
     * Targets `com.whatsapp` (or `com.whatsapp.w4b`) with the actual PDF URI via FileProvider
     * and optional recipient `jid` (`91XXXXXXXXXX@s.whatsapp.net`), falling back cleanly to
     * Android's share chooser if neither WhatsApp app is installed.
     */
    fun shareVoucherOnWhatsApp(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        recipientPhone: String = "",
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null
    ): Result<Unit> = runCatching {
        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context)
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeDoc = voucher.voucherNumber.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val pdfFile = File(cacheDir, "$safeDoc.pdf")
        FileOutputStream(pdfFile).use { fos ->
            generateVoucherPdf(companyName, companyGstin, docTitle, voucher, lineItems, fos, primaryBank, termsText, meta, resolvedSettings, context)
            fos.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val caption = "$docTitle ${voucher.voucherNumber}\nParty: ${voucher.partyName}\nTotal: ₹${DecimalPlacesUtils.formatAmountRaw(voucher.amount, resolvedSettings.displayDecimalPlaces)}\n— $companyName"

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
                    Intent.createChooser(sendIntent, "Share $docTitle PDF via WhatsApp")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } catch (_: Exception) {
            sendIntent.setPackage(null)
            context.startActivity(
                Intent.createChooser(sendIntent, "Share $docTitle PDF")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun printVoucher(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null
    ): Result<Unit> = runCatching {
        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Android PrintManager unavailable")
        val jobName = "BUILDxGST_${voucher.voucherNumber}"
        val mediaSize = when {
            resolvedSettings.isThermal && resolvedSettings.effectiveThermalWidth == "58mm" ->
                PrintAttributes.MediaSize("THERMAL_58MM", "58mm Thermal", 2283, 8000)
            resolvedSettings.isThermal ->
                PrintAttributes.MediaSize("THERMAL_80MM", "80mm Thermal", 3150, 8000)
            resolvedSettings.effectiveMasterOption == "A4_LANDSCAPE" -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
            resolvedSettings.effectiveMasterOption == "A5_PORTRAIT" -> PrintAttributes.MediaSize.ISO_A5
            resolvedSettings.effectiveMasterOption == "A5_LANDSCAPE" -> PrintAttributes.MediaSize.ISO_A5.asLandscape()
            else -> PrintAttributes.MediaSize.ISO_A4
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${voucher.voucherNumber}.pdf")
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
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        generateVoucherPdf(
                            companyName = companyName,
                            companyGstin = companyGstin,
                            docTitle = docTitle,
                            voucher = voucher,
                            lineItems = lineItems,
                            output = out,
                            primaryBank = primaryBank,
                            termsText = termsText,
                            meta = meta,
                            printSettings = resolvedSettings,
                            context = context
                        )
                        out.flush()
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, attrs)
    }
}
