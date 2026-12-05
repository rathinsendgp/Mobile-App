package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.OutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Multi-template Android PdfDocument Canvas renderer implementing 5 genuinely distinct
 * laser invoice architectures (Modern B2B GST, Landscape Ledger, Tally Classical,
 * Executive Theme, Minimal Tax), dedicated Payment Receipt/Voucher output, and
 * 80mm / 58mm Thermal POS Roll receipts.
 */
internal object InvoiceTemplateRenderer {

    private data class BundledFonts(
        val sans: Typeface,
        val serif: Typeface,
        val mono: Typeface
    )

    private data class StyleTokens(
        val family: Typeface,
        val serif: Typeface,
        val mono: Typeface,
        val outerBorderColor: Int,
        val innerGridColor: Int,
        val rowDividerColor: Int,
        val mutedTextColor: Int,
        val primaryTextColor: Int,
        val accentColor: Int,
        val theadBgColor: Int,
        val theadTextColor: Int,
        val totalRowBgColor: Int,
        val cornerRadius: Float,
        val doubleOuterBorder: Boolean,
        val outerStrokeWidth: Float
    )

    private val NUMERIC_COLUMN_KEYS = setOf(
        "col_hsn", "col_qty", "col_mrp", "col_rate", "col_disc_pct", "col_disc_amt",
        "col_taxable", "col_gst_rate", "col_cgst_rate", "col_cgst_amt",
        "col_sgst_rate", "col_sgst_amt", "col_igst_rate", "col_igst_amt",
        "col_cess", "col_tax_total", "col_total"
    )

    private val BOLD_ROW_COLUMN_KEYS = setOf(
        "col_sl", "col_qty", "col_taxable", "col_total"
    )

    private fun loadBundledFonts(context: Context?): BundledFonts {
        val sans = context?.let { runCatching { ResourcesCompat.getFont(it, R.font.inter) }.getOrNull() }
            ?: Typeface.SANS_SERIF
        val serif = context?.let { runCatching { ResourcesCompat.getFont(it, R.font.noto_serif) }.getOrNull() }
            ?: Typeface.SERIF
        val mono = context?.let { runCatching { ResourcesCompat.getFont(it, R.font.jetbrains_mono) }.getOrNull() }
            ?: Typeface.MONOSPACE
        return BundledFonts(sans = sans, serif = serif, mono = mono)
    }

    private fun makePaint(
        base: Typeface,
        style: Int,
        sizePt: Float,
        textColor: Int,
        isMono: Boolean = false
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = sizePt
        val styled = runCatching { Typeface.create(base, style) }.getOrDefault(base)
        typeface = styled
        val wantsBold = (style and Typeface.BOLD) != 0
        val fakeBold = wantsBold && !styled.isBold
        if (fakeBold) {
            isFakeBoldText = true
        }
        if ((style and Typeface.ITALIC) != 0 && !styled.isItalic) {
            textSkewX = -0.20f
        }
        // Balanced tracking so bundled TTF glyphs stay crisp without splitting words apart
        letterSpacing = when {
            fakeBold -> 0.03f
            isMono || wantsBold -> 0.022f
            else -> 0.018f
        }
    }

    private fun tokensFor(arch: TemplateArchitecture, fonts: BundledFonts): StyleTokens = when (arch) {
        TemplateArchitecture.TALLY_CLASSICAL -> StyleTokens(
            family = fonts.serif,
            serif = fonts.serif,
            mono = fonts.mono,
            outerBorderColor = Color.rgb(15, 23, 42),
            innerGridColor = Color.rgb(30, 41, 59),
            rowDividerColor = Color.rgb(30, 41, 59),
            mutedTextColor = Color.rgb(71, 85, 105),
            primaryTextColor = Color.rgb(15, 23, 42),
            accentColor = Color.rgb(15, 23, 42),
            theadBgColor = Color.WHITE,
            theadTextColor = Color.rgb(15, 23, 42),
            totalRowBgColor = Color.WHITE,
            cornerRadius = 0f,
            doubleOuterBorder = true,
            outerStrokeWidth = 1.25f
        )
        TemplateArchitecture.EXECUTIVE_THEME -> StyleTokens(
            family = fonts.sans,
            serif = fonts.serif,
            mono = fonts.mono,
            outerBorderColor = Color.rgb(15, 23, 42),
            innerGridColor = Color.rgb(51, 65, 85),
            rowDividerColor = Color.rgb(51, 65, 85),
            mutedTextColor = Color.rgb(71, 85, 105),
            primaryTextColor = Color.rgb(15, 23, 42),
            accentColor = Color.rgb(11, 31, 59),
            theadBgColor = Color.rgb(11, 31, 59),
            theadTextColor = Color.WHITE,
            totalRowBgColor = Color.rgb(248, 250, 252),
            cornerRadius = 0f,
            doubleOuterBorder = false,
            outerStrokeWidth = 1.0f
        )
        TemplateArchitecture.MINIMAL_TAX -> StyleTokens(
            family = fonts.sans,
            serif = fonts.serif,
            mono = fonts.mono,
            outerBorderColor = Color.rgb(203, 213, 225),
            innerGridColor = Color.rgb(203, 213, 225),
            rowDividerColor = Color.rgb(226, 232, 240),
            mutedTextColor = Color.rgb(100, 116, 139),
            primaryTextColor = Color.rgb(15, 23, 42),
            accentColor = Color.rgb(51, 65, 85),
            theadBgColor = Color.rgb(248, 250, 252),
            theadTextColor = Color.rgb(51, 65, 85),
            totalRowBgColor = Color.rgb(248, 250, 252),
            cornerRadius = 5f,
            doubleOuterBorder = false,
            outerStrokeWidth = 0.85f
        )
        TemplateArchitecture.LANDSCAPE_LEDGER -> StyleTokens(
            family = fonts.sans,
            serif = fonts.serif,
            mono = fonts.mono,
            outerBorderColor = Color.rgb(15, 23, 42),
            innerGridColor = Color.rgb(30, 41, 59),
            rowDividerColor = Color.rgb(30, 41, 59),
            mutedTextColor = Color.rgb(71, 85, 105),
            primaryTextColor = Color.rgb(15, 23, 42),
            accentColor = Color.rgb(15, 23, 42),
            theadBgColor = Color.rgb(241, 245, 249),
            theadTextColor = Color.rgb(15, 23, 42),
            totalRowBgColor = Color.rgb(248, 250, 252),
            cornerRadius = 0f,
            doubleOuterBorder = false,
            outerStrokeWidth = 1.0f
        )
        else -> StyleTokens( // MODERN_B2B_GST
            family = fonts.sans,
            serif = fonts.serif,
            mono = fonts.mono,
            outerBorderColor = Color.rgb(15, 23, 42),
            innerGridColor = Color.rgb(30, 41, 59),
            rowDividerColor = Color.rgb(30, 41, 59),
            mutedTextColor = Color.rgb(71, 85, 105),
            primaryTextColor = Color.rgb(15, 23, 42),
            accentColor = Color.rgb(15, 23, 42),
            theadBgColor = Color.rgb(241, 245, 249),
            theadTextColor = Color.rgb(15, 23, 42),
            totalRowBgColor = Color.rgb(248, 250, 252),
            cornerRadius = 0f,
            doubleOuterBorder = false,
            outerStrokeWidth = 1.0f
        )
    }

    fun render(
        plan: InvoiceDocumentPlan,
        output: OutputStream,
        context: Context?,
        logoBitmap: Bitmap?,
        signatureBitmap: Bitmap?,
        upiQrBitmap: Bitmap?
    ) {
        val fonts = loadBundledFonts(context)
        if (plan.architecture.isThermal) {
            renderThermal(plan, output, upiQrBitmap, fonts)
        } else {
            renderLaser(plan, output, logoBitmap, signatureBitmap, upiQrBitmap, fonts)
        }
    }

    private fun drawClippedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint,
        alignRight: Boolean = false,
        alignCenter: Boolean = false
    ) {
        if (text.isEmpty() || maxWidth <= 2f) return
        val fitted = fitText(text, maxWidth, paint)
        val tw = paint.measureText(fitted)
        val drawX = when {
            alignCenter -> x + ((maxWidth - tw) / 2f).coerceAtLeast(0f)
            alignRight -> x + (maxWidth - tw).coerceAtLeast(0f)
            else -> x
        }
        canvas.drawText(fitted, drawX, y, paint)
    }

    private fun fitText(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        if (ellW >= maxWidth) return ""
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(text, 0, mid) + ellW <= maxWidth) lo = mid else hi = mid - 1
        }
        return if (lo <= 0) "" else text.substring(0, lo) + ellipsis
    }

    private fun renderLaser(
        plan: InvoiceDocumentPlan,
        output: OutputStream,
        logoBitmap: Bitmap?,
        signatureBitmap: Bitmap?,
        upiQrBitmap: Bitmap?,
        fonts: BundledFonts
    ) {
        val g = plan.geometry
        val tokens = tokensFor(plan.architecture, fonts)
        val scale = g.scale
        val bodyPt = (plan.settings.invoiceBodyPt * scale).coerceIn(6.0f, 11.2f)
        val companyPt = (plan.settings.companyNamePt * scale).coerceIn(9.0f, 17.5f)
        val smallPt = (bodyPt - 1.3f).coerceAtLeast(5.4f)
        val microPt = (bodyPt - 2.1f).coerceAtLeast(4.9f)

        val colCount = plan.columns.size
        val colFontScale = when {
            colCount >= 17 -> 0.70f
            colCount >= 14 -> 0.78f
            colCount >= 12 -> 0.88f
            else -> 1.0f
        }
        val cellPad = when {
            colCount >= 16 -> 1.6f
            colCount >= 12 -> 2.2f
            else -> 3.5f
        }
        val cellPt = ((smallPt - 0.25f) * colFontScale).coerceAtLeast(4.3f)
        val theadPt = ((smallPt - 0.45f) * colFontScale).coerceAtLeast(4.2f)

        val pCompany = makePaint(tokens.family, Typeface.BOLD, companyPt, tokens.primaryTextColor)
        val pTitle = makePaint(tokens.family, Typeface.BOLD, (bodyPt + 1.4f).coerceAtLeast(8.6f), tokens.primaryTextColor)
        val pBody = makePaint(tokens.family, Typeface.NORMAL, (bodyPt - 0.7f).coerceAtLeast(5.6f), tokens.primaryTextColor)
        val pBold = makePaint(tokens.family, Typeface.BOLD, (bodyPt - 0.7f).coerceAtLeast(5.6f), tokens.primaryTextColor)
        val pSmall = makePaint(tokens.family, Typeface.NORMAL, smallPt, tokens.primaryTextColor)
        val pSmallBold = makePaint(tokens.family, Typeface.BOLD, smallPt, tokens.primaryTextColor)
        val pMuted = makePaint(tokens.family, Typeface.NORMAL, smallPt, tokens.mutedTextColor)
        val pMutedItalic = makePaint(tokens.family, Typeface.ITALIC, (microPt + 0.4f).coerceAtLeast(5.1f), tokens.mutedTextColor)
        val pMicroBold = makePaint(tokens.family, Typeface.BOLD, microPt, tokens.mutedTextColor)
        val pThead = makePaint(tokens.family, Typeface.BOLD, theadPt, tokens.theadTextColor)
        val pCell = makePaint(tokens.family, Typeface.NORMAL, cellPt, tokens.primaryTextColor)
        val pCellBold = makePaint(tokens.family, Typeface.BOLD, cellPt, tokens.primaryTextColor)
        val pMonoCell = makePaint(tokens.mono, Typeface.NORMAL, (cellPt * 0.96f).coerceAtLeast(4.2f), tokens.primaryTextColor, isMono = true)
        val pMonoCellBold = makePaint(tokens.mono, Typeface.BOLD, (cellPt * 0.96f).coerceAtLeast(4.2f), tokens.primaryTextColor, isMono = true)
        val pMonoFinBold = makePaint(tokens.mono, Typeface.BOLD, (smallPt * 0.96f).coerceAtLeast(5.2f), tokens.primaryTextColor, isMono = true)
        val pMonoCrimsonBold = makePaint(tokens.mono, Typeface.BOLD, (smallPt * 0.96f).coerceAtLeast(5.2f), Color.rgb(220, 38, 38), isMono = true)
        val pCrimsonBold = makePaint(tokens.family, Typeface.BOLD, smallPt, Color.rgb(220, 38, 38))
        val pBlueLink = makePaint(tokens.family, Typeface.BOLD, smallPt, Color.rgb(37, 99, 235))
        val pGreenBold = makePaint(tokens.family, Typeface.BOLD, smallPt, Color.rgb(21, 128, 61))

        val pBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tokens.outerBorderColor; strokeWidth = tokens.outerStrokeWidth; style = Paint.Style.STROKE
        }
        val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tokens.innerGridColor; strokeWidth = 0.65f; style = Paint.Style.STROKE
        }
        val pRowLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tokens.rowDividerColor; strokeWidth = if (plan.architecture == TemplateArchitecture.MINIMAL_TAX) 0.5f else 0.65f; style = Paint.Style.STROKE
        }
        val pSubtleLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225); strokeWidth = 0.5f; style = Paint.Style.STROKE
        }
        val pDashedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184); strokeWidth = 0.6f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(2.5f, 2f), 0f)
        }
        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val doc = PdfDocument()
        val totalPages = plan.pageSlices.size
        try {
            for (slice in plan.pageSlices) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(g.pageWidthPt, g.pageHeightPt, slice.pageNumber).create())
                val c = page.canvas

                // Background white
                pFill.color = Color.WHITE
                c.drawRect(0f, 0f, g.pageWidthPt.toFloat(), g.pageHeightPt.toFloat(), pFill)

                val left = g.contentLeft
                val right = g.contentRight
                val width = g.contentWidth
                var y = g.contentTop

                // Outer frame helper (drawn around actual content at end, or full page on multi-page)
                val frameTop = y

                if (slice.pageNumber == 1) {
                    y = drawFirstPageHeader(
                        c = c, plan = plan, left = left, right = right, width = width, startY = y,
                        scale = scale, tokens = tokens, logoBitmap = logoBitmap,
                        pCompany = pCompany, pTitle = pTitle, pBody = pBody, pBold = pBold,
                        pSmall = pSmall, pSmallBold = pSmallBold, pMuted = pMuted, pMicroBold = pMicroBold,
                        pCrimsonBold = pCrimsonBold, pLine = pLine, pSubtleLine = pSubtleLine,
                        pDashedLine = pDashedLine, pFill = pFill
                    )
                } else {
                    // Clean continuation page banner
                    val contH = 22f * scale
                    pFill.color = if (plan.architecture == TemplateArchitecture.EXECUTIVE_THEME) Color.rgb(11, 31, 59) else Color.rgb(248, 250, 252)
                    c.drawRect(left, y, right, y + contH, pFill)
                    val pCont = Paint(pSmallBold).apply {
                        color = if (plan.architecture == TemplateArchitecture.EXECUTIVE_THEME) Color.WHITE else tokens.primaryTextColor
                    }
                    drawClippedText(
                        c,
                        "${plan.displayTitle}  •  ${plan.voucher.voucherNumber}  •  ${plan.companyName}",
                        left + 8f, y + contH - 7f * scale, width * 0.72f, pCont
                    )
                    drawClippedText(
                        c,
                        "Page ${slice.pageNumber} of $totalPages (Contd.)",
                        left + width * 0.72f, y + contH - 7f * scale, width * 0.28f - 8f, pCont,
                        alignRight = true
                    )
                    y += contH
                    c.drawLine(left, y, right, y, pLine)
                }

                // Dedicated Payment Receipt / Payment Voucher Body OR Item Table Body
                if (plan.paymentReceipt != null) {
                    y = drawPaymentReceiptBody(
                        c = c, plan = plan, receipt = plan.paymentReceipt,
                        left = left, right = right, width = width, startY = y,
                        scale = scale, tokens = tokens,
                        pTitle = pTitle, pBody = pBody, pBold = pBold, pSmall = pSmall,
                        pSmallBold = pSmallBold, pMuted = pMuted, pMutedItalic = pMutedItalic,
                        pLine = pLine, pSubtleLine = pSubtleLine, pFill = pFill
                    )
                } else {
                    // --- ITEM TABLE ---
                    val hasRowsOrTotal = slice.rows.isNotEmpty() || slice.blankFillerRows > 0 || slice.includesTableFooterTotal
                    if (hasRowsOrTotal) {
                        y = drawItemTableHeader(c, plan, left, right, y, scale, cellPad, tokens, pThead, pLine, pFill)
                        val tableBodyStartY = y

                        slice.rows.forEach { row ->
                            val rh = row.rowHeightPt
                            drawItemTableRow(
                                c = c, plan = plan, row = row, left = left, rowTop = y,
                                rowHeight = rh, scale = scale, cellPad = cellPad,
                                pCell = pCell, pCellBold = pCellBold,
                                pMonoCell = pMonoCell, pMonoCellBold = pMonoCellBold
                            )
                            y += rh
                            c.drawLine(left, y, right, y, pRowLine)
                        }

                        // Blank filler rows (`minLineRows` only when stretchItemTable is enabled)
                        val blankRowH = (bodyPt * 1.85f).coerceAtLeast(14.5f)
                        repeat(slice.blankFillerRows) {
                            y += blankRowH
                            c.drawLine(left, y, right, y, pSubtleLine)
                        }

                        // Stretch Item Table Across Full Sheet (if enabled)
                        if (slice.stretchExtraHeightPt > 2f) {
                            y += slice.stretchExtraHeightPt
                        }

                        // Vertical column separators through table body
                        plan.columns.forEachIndexed { idx, col ->
                            if (idx > 0) {
                                val vx = left + col.leftPt
                                c.drawLine(vx, tableBodyStartY, vx, y, pLine)
                            }
                        }

                        // Bold TOTAL Row in Table Footer (matching all 5 reference designs)
                        if (slice.includesTableFooterTotal) {
                            val totalH = 20.5f * scale
                            pFill.color = tokens.totalRowBgColor
                            c.drawRect(left, y, right, y + totalH, pFill)
                            c.drawLine(left, y, right, y, pLine)
                            plan.columns.forEachIndexed { idx, col ->
                                if (idx > 0) {
                                    c.drawLine(left + col.leftPt, y, left + col.leftPt, y + totalH, pLine)
                                }
                                val valText = plan.totalRowCells[col.key].orEmpty()
                                if (valText.isNotBlank()) {
                                    val baseTotalPaint = if (col.key in NUMERIC_COLUMN_KEYS) pMonoCellBold else pCellBold
                                    val maxW = (col.widthPt - cellPad * 2f).coerceAtLeast(4f)
                                    val lines = valText.lines().take(2)
                                    if (lines.size == 1) {
                                        val fitPaint = fitPaintToWidth(lines[0], maxW, baseTotalPaint)
                                        drawClippedText(
                                            c, lines[0], left + col.leftPt + cellPad, y + totalH * 0.67f,
                                            maxW, fitPaint,
                                            alignRight = col.alignRight, alignCenter = col.alignCenter
                                        )
                                    } else {
                                        val fit0 = fitPaintToWidth(lines[0], maxW, baseTotalPaint)
                                        val fit1 = fitPaintToWidth(lines[1], maxW, baseTotalPaint)
                                        drawClippedText(
                                            c, lines[0], left + col.leftPt + cellPad, y + totalH * 0.43f,
                                            maxW, fit0,
                                            alignRight = col.alignRight, alignCenter = col.alignCenter
                                        )
                                        drawClippedText(
                                            c, lines[1], left + col.leftPt + cellPad, y + totalH * 0.85f,
                                            maxW, fit1,
                                            alignRight = col.alignRight, alignCenter = col.alignCenter
                                        )
                                    }
                                }
                            }
                            y += totalH
                            c.drawLine(left, y, right, y, pLine)
                        }
                    }
                }

                // --- BOTTOM SECTIONS (HSN Summary + Financial Totals + Bank/QR/Terms + Signatory + Declaration) ---
                if (slice.includesBottomSections) {
                    if (plan.paymentReceipt == null) {
                        y = drawSplitSummaryAndTotals(
                            c = c, plan = plan, left = left, right = right, width = width, startY = y,
                            scale = scale, tokens = tokens,
                            pBold = pBold, pSmall = pSmall, pSmallBold = pSmallBold,
                            pMuted = pMuted, pMutedItalic = pMutedItalic,
                            pCrimsonBold = pCrimsonBold, pGreenBold = pGreenBold,
                            pMonoFinBold = pMonoFinBold, pMonoCrimsonBold = pMonoCrimsonBold,
                            pLine = pLine, pSubtleLine = pSubtleLine, pFill = pFill
                        )
                    }

                    y = drawBankTermsAndSignatoryFooter(
                        c = c, plan = plan, left = left, right = right, width = width, startY = y,
                        scale = scale, tokens = tokens,
                        signatureBitmap = signatureBitmap, upiQrBitmap = upiQrBitmap,
                        pBold = pBold, pSmall = pSmall, pSmallBold = pSmallBold,
                        pMuted = pMuted, pMutedItalic = pMutedItalic, pBlueLink = pBlueLink,
                        pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
                    )

                    // Bottom Statutory Declaration Bar
                    if (plan.settings.showDeclaration) {
                        val declH = 16.5f * scale
                        val declTop = y
                        pFill.color = Color.rgb(248, 250, 252)
                        if (tokens.cornerRadius > 0f) {
                            c.drawRoundRect(RectF(left, declTop, right, declTop + declH), tokens.cornerRadius, tokens.cornerRadius, pFill)
                        } else {
                            c.drawRect(left, declTop, right, declTop + declH, pFill)
                        }
                        c.drawLine(left, declTop, right, declTop, pLine)
                        val declText = "We declare that this invoice shows the actual price of the goods described and that all particulars are true and correct."
                        drawClippedText(c, declText, left + 8f, declTop + declH * 0.68f, width - 16f, pMuted, alignCenter = true)
                        y += declH
                    }
                } else {
                    // Multi-page continuation indicator at bottom right
                    val contNoteY = min(y + 12f * scale, g.contentBottom - 6f)
                    drawClippedText(
                        c,
                        "Continued on Page ${slice.pageNumber + 1} of $totalPages →",
                        left, contNoteY, width - 8f, pMutedItalic, alignRight = true
                    )
                    y = contNoteY + 5f
                }

                // Draw Outer Page Frame around rendered document box
                val frameBottom = min(max(y, frameTop + 80f), g.contentBottom)
                if (tokens.cornerRadius > 0f) {
                    c.drawRoundRect(RectF(left, frameTop, right, frameBottom), tokens.cornerRadius, tokens.cornerRadius, pBorder)
                } else {
                    c.drawRect(left, frameTop, right, frameBottom, pBorder)
                    if (tokens.doubleOuterBorder) {
                        val innerBorder = Paint(pLine).apply { strokeWidth = 0.6f; color = tokens.outerBorderColor }
                        c.drawRect(left + 2.0f, frameTop + 2.0f, right - 2.0f, frameBottom - 2.0f, innerBorder)
                    }
                }

                doc.finishPage(page)
            }

            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    /**
     * Renders the genuinely distinct top masthead + supplier/receiver/metadata block
     * for each of the 5 templates (`modern`, `landscape`, `tally`, `executive`, `minimal`)
     * adapting cleanly across A4/A5 Portrait and Landscape sheets.
     */
    private fun drawFirstPageHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        tokens: StyleTokens,
        logoBitmap: Bitmap?,
        pCompany: Paint,
        pTitle: Paint,
        pBody: Paint,
        pBold: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pCrimsonBold: Paint,
        pLine: Paint,
        pSubtleLine: Paint,
        pDashedLine: Paint,
        pFill: Paint
    ): Float {
        return when (plan.architecture) {
            TemplateArchitecture.EXECUTIVE_THEME -> drawExecutiveHeader(
                c, plan, left, right, width, startY, scale, logoBitmap,
                pCompany, pTitle, pSmall, pSmallBold, pMuted, pMicroBold, pCrimsonBold, pLine, pSubtleLine, pFill
            )
            TemplateArchitecture.MINIMAL_TAX -> drawMinimalHeader(
                c, plan, left, right, width, startY, scale, logoBitmap,
                pCompany, pSmall, pSmallBold, pMuted, pMicroBold, pSubtleLine, pLine
            )
            TemplateArchitecture.LANDSCAPE_LEDGER -> drawLandscape3ColHeader(
                c, plan, left, right, width, startY, scale, isTally = false, logoBitmap = logoBitmap,
                pCompany = pCompany, pTitle = pTitle, pSmall = pSmall, pSmallBold = pSmallBold,
                pMuted = pMuted, pMicroBold = pMicroBold, pCrimsonBold = pCrimsonBold,
                pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
            )
            TemplateArchitecture.TALLY_CLASSICAL -> if (plan.geometry.isLandscape) {
                drawLandscape3ColHeader(
                    c, plan, left, right, width, startY, scale, isTally = true, logoBitmap = logoBitmap,
                    pCompany = pCompany, pTitle = pTitle, pSmall = pSmall, pSmallBold = pSmallBold,
                    pMuted = pMuted, pMicroBold = pMicroBold, pCrimsonBold = pCrimsonBold,
                    pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
                )
            } else {
                drawModernOrTallyHeader(
                    c, plan, left, right, width, startY, scale, isTally = true, logoBitmap = logoBitmap,
                    pCompany = pCompany, pTitle = pTitle, pSmall = pSmall, pSmallBold = pSmallBold,
                    pMuted = pMuted, pMicroBold = pMicroBold, pCrimsonBold = pCrimsonBold,
                    pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
                )
            }
            else -> if (plan.geometry.isLandscape) {
                drawLandscape3ColHeader(
                    c, plan, left, right, width, startY, scale, isTally = false, logoBitmap = logoBitmap,
                    pCompany = pCompany, pTitle = pTitle, pSmall = pSmall, pSmallBold = pSmallBold,
                    pMuted = pMuted, pMicroBold = pMicroBold, pCrimsonBold = pCrimsonBold,
                    pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
                )
            } else {
                drawModernOrTallyHeader(
                    c, plan, left, right, width, startY, scale, isTally = false, logoBitmap = logoBitmap,
                    pCompany = pCompany, pTitle = pTitle, pSmall = pSmall, pSmallBold = pSmallBold,
                    pMuted = pMuted, pMicroBold = pMicroBold, pCrimsonBold = pCrimsonBold,
                    pLine = pLine, pDashedLine = pDashedLine, pFill = pFill
                )
            }
        }
    }

    /** Modern B2B GST (boxed title) & Tally Classical Portrait (serif underlined Rule 46 CGST title). */
    private fun drawModernOrTallyHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        isTally: Boolean,
        logoBitmap: Bitmap?,
        pCompany: Paint,
        pTitle: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pCrimsonBold: Paint,
        pLine: Paint,
        pDashedLine: Paint,
        pFill: Paint
    ): Float {
        var y = startY
        // 1. Top Title Strip (balanced Windows height)
        val stripH = 23f * scale
        if (plan.companyStateCode.isNotBlank()) {
            val stateLbl = if (isTally) "State Code: ${plan.companyStateCode}" else "STATE CODE: ${plan.companyStateCode}"
            drawClippedText(c, stateLbl, left + 8f, y + stripH * 0.65f, width * 0.27f, pSmallBold)
        }
        val headerTitle = plan.legalHeaderTitle
        val titleW = pTitle.measureText(headerTitle).coerceAtMost(width * 0.52f)
        val cx = left + width / 2f
        if (isTally) {
            drawClippedText(c, headerTitle, cx - titleW / 2f, y + stripH * 0.60f, titleW + 4f, pTitle, alignCenter = true)
            val uY = y + stripH * 0.77f
            val pDouble = Paint(pLine).apply { strokeWidth = 1.25f }
            c.drawLine(cx - titleW / 2f - 4f, uY, cx + titleW / 2f + 4f, uY, pDouble)
        } else {
            val boxW = (titleW + 20f * scale).coerceAtMost(width * 0.48f)
            val boxRect = RectF(cx - boxW / 2f, y + 3.2f * scale, cx + boxW / 2f, y + stripH - 3.2f * scale)
            c.drawRect(boxRect, pLine)
            drawClippedText(c, headerTitle, boxRect.left + 4f, boxRect.bottom - 4.2f * scale, boxRect.width() - 8f, pTitle, alignCenter = true)
        }
        if (plan.copyStampLabel.isNotBlank()) {
            drawClippedText(c, plan.copyStampLabel.uppercase(Locale.US), right - width * 0.27f, y + stripH * 0.65f, width * 0.27f - 8f, pMicroBold, alignRight = true)
        }
        y += stripH
        c.drawLine(left, y, right, y, pLine)

        // 2. Two-Column Supplier (58.5%) + 2x4 Metadata Grid (41.5%)
        val splitX = left + width * 0.585f
        val blockTop = y
        val blockH = 70f * scale
        val blockBottom = blockTop + blockH

        // Left Supplier Column
        var sx = left + 8f
        if (logoBitmap != null) {
            val lSize = 30f * scale
            c.drawBitmap(logoBitmap, null, RectF(sx, blockTop + 7f * scale, sx + lSize, blockTop + 7f * scale + lSize), null)
            sx += lSize + 6f
        }
        val supW = (splitX - sx - 8f).coerceAtLeast(60f)
        var sy = blockTop + 10.5f * scale
        drawClippedText(c, "DETAILS OF SUPPLIER (BILLER):", sx, sy, supW, pMicroBold)
        sy += 13.5f * scale
        if (plan.showCompanyName) {
            drawClippedText(c, plan.companyName, sx, sy, supW, pCompany)
            sy += 11.2f * scale
        }
        if (plan.meta.companyAddress.isNotBlank()) {
            drawClippedText(c, plan.meta.companyAddress, sx, sy, supW, pSmall)
            sy += 9.2f * scale
        }
        c.drawLine(sx, sy - 2.8f, splitX - 8f, sy - 2.8f, pDashedLine)
        sy += 6.2f * scale

        val halfSup = supW * 0.52f
        val gstLine = if (plan.showSupplierGstin && plan.companyGstin.isNotBlank()) "GSTIN: ${plan.companyGstin}" else ""
        val phLine = if (plan.showContactEmail && plan.meta.companyPhone.isNotBlank()) "Phone: ${plan.meta.companyPhone}" else ""
        if (gstLine.isNotBlank() || phLine.isNotBlank()) {
            drawClippedText(c, gstLine, sx, sy, halfSup - 4f, pSmallBold)
            drawClippedText(c, phLine, sx + halfSup, sy, supW - halfSup, pSmall)
            sy += 10.0f * scale
        }
        val emailLine = if (plan.showContactEmail && plan.meta.companyEmail.isNotBlank()) "Email: ${plan.meta.companyEmail}" else ""
        val stateLine = if (plan.companyStateDisplay.isNotBlank()) "State: ${plan.companyStateDisplay}" else ""
        if (emailLine.isNotBlank() || stateLine.isNotBlank()) {
            drawClippedText(c, emailLine, sx, sy, halfSup - 4f, pSmall)
            drawClippedText(c, stateLine, sx + halfSup, sy, supW - halfSup, pSmall)
        }

        // Right 2x4 Bordered Metadata Grid
        draw2x4MetaGrid(c, plan, splitX, right, blockTop, blockBottom, scale, pSmall, pSmallBold, pCrimsonBold, pLine)

        y = blockBottom
        c.drawLine(left, y, right, y, pLine)

        // 3. Full-Width Receiver / Supplier Strip
        y = drawReceiverStrip(c, plan, left, right, width, y, scale, pSmall, pSmallBold, pMuted, pMicroBold, pLine)
        return y
    }

    /** Compact 3-Column Horizontal Header: Supplier (36%) | Receiver (34%) | 2x4 Metadata Grid (30%). Used by Landscape Ledger + Landscape Tally Classical + Landscape Modern B2B GST. */
    private fun drawLandscape3ColHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        isTally: Boolean,
        logoBitmap: Bitmap?,
        pCompany: Paint,
        pTitle: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pCrimsonBold: Paint,
        pLine: Paint,
        pDashedLine: Paint,
        pFill: Paint
    ): Float {
        var y = startY
        // 1. Compact Top Strip: STATE CODE (left) | [TAX INVOICE] boxed (center) | POS (right)
        val stripH = 22f * scale
        if (plan.companyStateCode.isNotBlank()) {
            val stateLbl = if (isTally) "State Code: ${plan.companyStateCode}" else "STATE CODE: ${plan.companyStateCode}"
            drawClippedText(c, stateLbl, left + 8f, y + stripH * 0.66f, width * 0.25f, pSmallBold)
        }
        val headerTitle = if (isTally) plan.legalHeaderTitle else plan.displayTitle
        val titleW = pTitle.measureText(headerTitle).coerceAtMost(width * 0.44f)
        val cx = left + width / 2f
        val boxW = (titleW + 20f * scale).coerceAtMost(width * 0.48f)
        val boxRect = RectF(cx - boxW / 2f, y + 3f * scale, cx + boxW / 2f, y + stripH - 3f * scale)
        c.drawRect(boxRect, pLine)
        drawClippedText(c, headerTitle, boxRect.left + 4f, boxRect.bottom - 3.8f * scale, boxRect.width() - 8f, pTitle, alignCenter = true)

        val rightTopText = buildString {
            append("POS: ${plan.placeOfSupplyDisplay}")
            if (plan.copyStampLabel.isNotBlank()) append("  •  ${plan.copyStampLabel}")
        }
        drawClippedText(c, rightTopText, right - width * 0.28f, y + stripH * 0.66f, width * 0.28f - 8f, pSmallBold, alignRight = true)
        y += stripH
        c.drawLine(left, y, right, y, pLine)

        // 2. Three-Column Side-by-Side Header: Supplier (36%) | Receiver (34%) | 2x4 Grid (30%)
        val col1Right = left + width * 0.36f
        val col2Right = left + width * 0.70f
        val blockTop = y
        val blockH = 68f * scale
        val blockBottom = blockTop + blockH

        // Col 1: Supplier
        var sx = left + 7f
        if (logoBitmap != null) {
            val ls = 26f * scale
            c.drawBitmap(logoBitmap, null, RectF(sx, blockTop + 6f * scale, sx + ls, blockTop + 6f * scale + ls), null)
            sx += ls + 5f
        }
        val c1W = (col1Right - sx - 6f).coerceAtLeast(52f)
        var sy = blockTop + 10.2f * scale
        drawClippedText(c, "DETAILS OF SUPPLIER (BILLER):", sx, sy, c1W, pMicroBold)
        sy += 13.0f * scale
        if (plan.showCompanyName) {
            drawClippedText(c, plan.companyName, sx, sy, c1W, pCompany)
            sy += 10.6f * scale
        }
        if (plan.meta.companyAddress.isNotBlank()) {
            drawClippedText(c, plan.meta.companyAddress, sx, sy, c1W, pSmall)
            sy += 8.8f * scale
        }
        c.drawLine(sx, sy - 2.4f, col1Right - 6f, sy - 2.4f, pDashedLine)
        sy += 5.8f * scale
        val halfC1 = c1W * 0.54f
        if (plan.showSupplierGstin && plan.companyGstin.isNotBlank()) {
            drawClippedText(c, "GSTIN: ${plan.companyGstin}", sx, sy, halfC1 - 3f, pSmallBold)
        }
        if (plan.showContactEmail && plan.meta.companyPhone.isNotBlank()) {
            drawClippedText(c, "Phone: ${plan.meta.companyPhone}", sx + halfC1, sy, c1W - halfC1, pSmall)
        }
        sy += 9.6f * scale
        if (plan.showContactEmail && plan.meta.companyEmail.isNotBlank()) {
            drawClippedText(c, "Email: ${plan.meta.companyEmail}", sx, sy, halfC1 - 3f, pSmall)
        }
        if (plan.companyStateDisplay.isNotBlank()) {
            drawClippedText(c, "State: ${plan.companyStateDisplay}", sx + halfC1, sy, c1W - halfC1, pSmall)
        }

        // Col 2: Receiver / Vendor
        c.drawLine(col1Right, blockTop, col1Right, blockBottom, pLine)
        val rx = col1Right + 7f
        val c2W = (col2Right - rx - 6f).coerceAtLeast(52f)
        var ry = blockTop + 10.2f * scale
        drawClippedText(c, plan.partyHeading, rx, ry, c2W, pMicroBold)
        ry += 12.2f * scale
        drawClippedText(c, plan.partyName, rx, ry, c2W, pSmallBold)
        ry += 10.4f * scale
        if (plan.meta.partyAddress.isNotBlank()) {
            val addrLines = InvoiceDocumentPlanner.wrapTextByChars(plan.meta.partyAddress, (c2W / 4.1f).toInt().coerceAtLeast(20), 2)
            addrLines.forEach { al ->
                drawClippedText(c, al, rx, ry, c2W, pMuted)
                ry += 9.4f * scale
            }
        }
        if (plan.partyGstin.isNotBlank()) {
            drawClippedText(c, "GSTIN: ${plan.partyGstin}", rx, ry, c2W, pSmallBold)
            ry += 9.4f * scale
        }
        drawClippedText(c, "State: ${plan.partyStateDisplay}", rx, ry, c2W, pSmall)

        // Col 3: 2x4 Metadata Grid
        draw2x4MetaGrid(c, plan, col2Right, right, blockTop, blockBottom, scale, pSmall, pSmallBold, pCrimsonBold, pLine)

        y = blockBottom
        c.drawLine(left, y, right, y, pLine)
        return y
    }

    /** Executive Theme: Full-bleed Deep Navy (#0B1F3B) top banner + compact 2-row light-slate metadata strip. */
    private fun drawExecutiveHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        logoBitmap: Bitmap?,
        pCompany: Paint,
        pTitle: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pCrimsonBold: Paint,
        pLine: Paint,
        pSubtleLine: Paint,
        pFill: Paint
    ): Float {
        var y = startY
        val navy = Color.rgb(11, 31, 59)
        val isLand = plan.geometry.isLandscape
        val bannerH = (if (isLand) 55f else 63f) * scale
        pFill.color = navy
        c.drawRect(left, y, right, y + bannerH, pFill)

        val pEyebrow = Paint(pMicroBold).apply { color = Color.rgb(148, 163, 184) }
        val pWhiteCo = Paint(pCompany).apply { color = Color.WHITE }
        val pWhiteSub = Paint(pSmall).apply { color = Color.rgb(226, 232, 240) }
        val pNavyPill = Paint(pTitle).apply { color = navy; textSize = (pSmallBold.textSize + 1.8f) }

        var bx = left + 10f
        if (logoBitmap != null) {
            val ls = (if (isLand) 28f else 32f) * scale
            c.drawBitmap(logoBitmap, null, RectF(bx, y + 11f * scale, bx + ls, y + 11f * scale + ls), null)
            bx += ls + 8f
        }
        val pillW = (pNavyPill.measureText(plan.displayTitle) + 20f * scale).coerceIn(72f * scale, width * 0.34f)
        val pillRect = RectF(right - pillW - 10f, y + 9f * scale, right - 10f, y + 27f * scale)
        pFill.color = Color.WHITE
        c.drawRoundRect(pillRect, 3.5f * scale, 3.5f * scale, pFill)
        drawClippedText(c, plan.displayTitle, pillRect.left + 4f, pillRect.bottom - 5.2f * scale, pillRect.width() - 8f, pNavyPill, alignCenter = true)

        if (plan.copyStampLabel.isNotBlank()) {
            drawClippedText(c, plan.copyStampLabel.uppercase(Locale.US), pillRect.left - 16f, pillRect.bottom + 10.5f * scale, pillRect.width() + 16f, pEyebrow, alignRight = true)
        }

        val leftTextW = (pillRect.left - bx - 8f).coerceAtLeast(80f)
        var by = y + 12.5f * scale
        drawClippedText(c, "EXECUTIVE STATUTORY RECORD", bx, by, leftTextW, pEyebrow)
        by += (if (isLand) 13.8f else 15.2f) * scale
        if (plan.showCompanyName) {
            drawClippedText(c, plan.companyName, bx, by, leftTextW, pWhiteCo)
            by += (if (isLand) 11.0f else 12.2f) * scale
        }
        if (plan.meta.companyAddress.isNotBlank()) {
            drawClippedText(c, plan.meta.companyAddress, bx, by, width - 20f, pWhiteSub)
        }
        val contactParts = buildList {
            if (plan.showSupplierGstin && plan.companyGstin.isNotBlank()) add("GSTIN: ${plan.companyGstin}")
            if (plan.companyStateCode.isNotBlank()) add("State Code: ${plan.companyStateCode}")
            if (plan.showContactEmail && plan.meta.companyPhone.isNotBlank()) add("Ph: ${plan.meta.companyPhone}")
            if (plan.showContactEmail && plan.meta.companyEmail.isNotBlank()) add("Email: ${plan.meta.companyEmail}")
        }
        if (contactParts.isNotEmpty()) {
            drawClippedText(c, contactParts.joinToString("   "), bx, y + bannerH - 7.5f * scale, width - 20f, pWhiteSub)
        }
        y += bannerH

        // Compact 2-Row Light-Slate Horizontal Metadata Strip
        val metaH = 29f * scale
        pFill.color = Color.rgb(248, 250, 252)
        c.drawRect(left, y, right, y + metaH, pFill)
        val colW = (width - 20f) / 4f
        val r1Y = y + 11.5f * scale
        val r2Y = y + 23.2f * scale
        val dateText = plan.voucher.isoDate.ifBlank { plan.voucher.dateLabel }
        val cleanTime = plan.voucher.timeLabel.replace('\u00A0', ' ').trim()
        val timeSuffix = cleanTime.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        drawClippedText(c, "${plan.spec.docNumberLabel.uppercase(Locale.US)} ${plan.voucher.voucherNumber}", left + 10f, r1Y, colW - 4f, pSmallBold)
        drawClippedText(c, "DATE: $dateText$timeSuffix", left + 10f + colW, r1Y, colW - 4f, pSmallBold)
        val dueLbl = if (plan.voucher.dueDate.isNotBlank()) "DUE: ${plan.voucher.dueDate}" else "STATUS: ${plan.voucher.status}"
        drawClippedText(c, dueLbl, left + 10f + colW * 2f, r1Y, colW - 4f, if (plan.voucher.dueDate.isNotBlank()) pCrimsonBold else pSmallBold)
        drawClippedText(c, "MODE: ${plan.voucher.paymentMode.ifBlank { "CREDIT" }.uppercase(Locale.US)}", left + 10f + colW * 3f, r1Y, colW, pSmallBold)

        drawClippedText(c, "POS: ${plan.placeOfSupplyDisplay}", left + 10f, r2Y, colW - 4f, pSmall)
        drawClippedText(c, "Rev. Charge: NO", left + 10f + colW, r2Y, colW - 4f, pSmall)
        drawClippedText(c, "Currency: INR (₹)", left + 10f + colW * 2f, r2Y, colW * 2f, pSmall)

        y += metaH
        c.drawLine(left, y, right, y, pLine)

        // Full-width Receiver strip
        y = drawReceiverStrip(c, plan, left, right, width, y, scale, pSmall, pSmallBold, pMuted, pMicroBold, pLine)
        return y
    }

    /** Minimal Tax: Unboxed airy header + hairline dividers + compact borderless 2-row 4-column metadata strip. */
    private fun drawMinimalHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        logoBitmap: Bitmap?,
        pCompany: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pSubtleLine: Paint,
        pLine: Paint
    ): Float {
        var y = startY
        val isLand = plan.geometry.isLandscape
        val topH = (if (isLand) 51f else 57f) * scale
        var lx = left + 11f
        if (logoBitmap != null) {
            val ls = (if (isLand) 26f else 30f) * scale
            c.drawBitmap(logoBitmap, null, RectF(lx, y + 9f * scale, lx + ls, y + 9f * scale + ls), null)
            lx += ls + 8f
        }
        val rightColW = width * 0.34f
        val leftW = (right - rightColW - lx - 8f).coerceAtLeast(80f)

        var ly = y + 12.5f * scale
        drawClippedText(c, plan.displayTitle, lx, ly, leftW, pMicroBold)
        ly += (if (isLand) 13.5f else 15.0f) * scale
        if (plan.showCompanyName) {
            drawClippedText(c, plan.companyName, lx, ly, leftW, pCompany)
            ly += (if (isLand) 10.6f else 11.6f) * scale
        }
        if (plan.meta.companyAddress.isNotBlank()) {
            drawClippedText(c, plan.meta.companyAddress, lx, ly, leftW, pMuted)
            ly += 9.8f * scale
        }
        if (plan.showContactEmail) {
            val contact = listOfNotNull(
                plan.meta.companyPhone.takeIf { it.isNotBlank() }?.let { "Phone: $it" },
                plan.meta.companyEmail.takeIf { it.isNotBlank() }?.let { "Email: $it" }
            ).joinToString("   ")
            if (contact.isNotBlank()) {
                drawClippedText(c, contact, lx, ly, leftW, pMuted)
            }
        }

        // Right aligned GSTIN + State Code + Copy Stamp
        var ry = y + 13.5f * scale
        if (plan.showSupplierGstin && plan.companyGstin.isNotBlank()) {
            drawClippedText(c, "GSTIN: ${plan.companyGstin}", right - rightColW, ry, rightColW - 11f, pSmallBold, alignRight = true)
            ry += 11.2f * scale
        }
        if (plan.companyStateCode.isNotBlank()) {
            drawClippedText(c, "State Code: ${plan.companyStateCode}", right - rightColW, ry, rightColW - 11f, pMuted, alignRight = true)
            ry += 10.6f * scale
        }
        if (plan.copyStampLabel.isNotBlank()) {
            drawClippedText(c, plan.copyStampLabel, right - rightColW, ry, rightColW - 11f, pMicroBold, alignRight = true)
        }

        y += topH
        c.drawLine(left + 9f, y, right - 9f, y, pSubtleLine)

        // Compact Borderless 2-Row 4-Column Metadata Strip
        val metaH = 27.5f * scale
        val colW = (width - 22f) / 4f
        val r1Y = y + 11.2f * scale
        val r2Y = y + 22.4f * scale
        val dateText = plan.voucher.isoDate.ifBlank { plan.voucher.dateLabel }
        val cleanTime = plan.voucher.timeLabel.replace('\u00A0', ' ').trim()
        val dt = buildString {
            append(dateText)
            if (cleanTime.isNotBlank()) append(" $cleanTime")
        }
        drawClippedText(c, "${plan.spec.docNumberLabel.uppercase(Locale.US)} ${plan.voucher.voucherNumber}", left + 11f, r1Y, colW - 4f, pSmallBold)
        drawClippedText(c, "Date: $dt", left + 11f + colW, r1Y, colW - 4f, pSmall)
        drawClippedText(c, if (plan.voucher.dueDate.isNotBlank()) "Due Date: ${plan.voucher.dueDate}" else "Status: ${plan.voucher.status}", left + 11f + colW * 2f, r1Y, colW - 4f, pSmall)
        drawClippedText(c, "Mode: ${plan.voucher.paymentMode.ifBlank { "CREDIT" }.uppercase(Locale.US)}", left + 11f + colW * 3f, r1Y, colW, pSmallBold)

        drawClippedText(c, "POS: ${plan.placeOfSupplyDisplay}", left + 11f, r2Y, colW - 4f, pSmall)
        drawClippedText(c, "Rev. Charge: NO", left + 11f + colW, r2Y, colW - 4f, pSmall)

        y += metaH
        c.drawLine(left + 9f, y, right - 9f, y, pSubtleLine)

        // Receiver strip
        y = drawReceiverStrip(c, plan, left, right, width, y, scale, pSmall, pSmallBold, pMuted, pMicroBold, pLine)
        return y
    }

    private fun draw2x4MetaGrid(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        gridLeft: Float,
        gridRight: Float,
        top: Float,
        bottom: Float,
        scale: Float,
        pSmall: Paint,
        pSmallBold: Paint,
        pCrimsonBold: Paint,
        pLine: Paint
    ) {
        val gridW = gridRight - gridLeft
        val midX = gridLeft + gridW * 0.50f
        val rowH = (bottom - top) / 4f
        c.drawLine(gridLeft, top, gridLeft, bottom, pLine)
        c.drawLine(midX, top, midX, bottom, pLine)
        for (i in 1..3) {
            val ry = top + rowH * i
            c.drawLine(gridLeft, ry, gridRight, ry, pLine)
        }

        val leftW = (midX - gridLeft - 8f).coerceAtLeast(22f)
        val rightW = (gridRight - midX - 8f).coerceAtLeast(22f)
        fun rowBaseline(rowIdx: Int) = top + rowH * rowIdx + rowH * 0.68f

        // Row 0: INVOICE | DATE (ISO format matching Windows)
        val dateText = plan.voucher.isoDate.ifBlank { plan.voucher.dateLabel }
        drawClippedText(c, "${plan.spec.docNumberLabel.uppercase(Locale.US)} ${plan.voucher.voucherNumber}", gridLeft + 4f, rowBaseline(0), leftW, pSmallBold)
        drawClippedText(c, "DATE: $dateText", midX + 4f, rowBaseline(0), rightW, pSmallBold)

        // Row 1: TIME | DUE (red)
        val cleanTime = plan.voucher.timeLabel.replace('\u00A0', ' ').trim()
        val timeText = if (cleanTime.isNotBlank()) "TIME: $cleanTime" else "STATUS: ${plan.voucher.status}"
        drawClippedText(c, timeText, gridLeft + 4f, rowBaseline(1), leftW, pSmall)
        val dueText = when {
            plan.spec.usesValidUntil && plan.voucher.dueDate.isNotBlank() -> "VALID: ${plan.voucher.dueDate}"
            plan.voucher.dueDate.isNotBlank() -> "DUE: ${plan.voucher.dueDate}"
            else -> "DUE: —"
        }
        drawClippedText(c, dueText, midX + 4f, rowBaseline(1), rightW, if (plan.voucher.dueDate.isNotBlank()) pCrimsonBold else pSmall)

        // Row 2: MODE | POS
        drawClippedText(c, "MODE: ${plan.voucher.paymentMode.ifBlank { "CREDIT" }.uppercase(Locale.US)}", gridLeft + 4f, rowBaseline(2), leftW, pSmallBold)
        drawClippedText(c, "POS: ${plan.placeOfSupplyDisplay}", midX + 4f, rowBaseline(2), rightW, pSmall)

        // Row 3: Ref / Supplier Inv / Party Bal | Rev. Charge: NO
        val cell4Left = when {
            plan.spec.isPurchase && plan.meta.supplierInvoiceNo.isNotBlank() && plan.meta.supplierInvoiceNo != plan.voucher.voucherNumber ->
                "SUP.INV: ${plan.meta.supplierInvoiceNo}"
            plan.voucher.referenceNumber.isNotBlank() -> "REF: ${plan.voucher.referenceNumber}"
            plan.settings.showPrevClosingBal && plan.meta.partyPrevBalance != null ->
                "BAL: ₹${InvoiceDocumentPlanner.formatMoney(abs(plan.meta.partyPrevBalance), plan.decimalPlaces)}"
            else -> "—"
        }
        drawClippedText(c, cell4Left, gridLeft + 4f, rowBaseline(3), leftW, pSmall)
        drawClippedText(c, "Rev. Charge: NO", midX + 4f, rowBaseline(3), rightW, pSmall)
    }

    private fun drawReceiverStrip(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMicroBold: Paint,
        pLine: Paint
    ): Float {
        var y = startY + 9.8f * scale
        drawClippedText(c, plan.partyHeading, left + 8f, y, width - 16f, pMicroBold)
        y += 11.8f * scale
        drawClippedText(c, plan.partyName, left + 8f, y, width * 0.68f, pSmallBold)
        drawClippedText(c, "State: ${plan.partyStateDisplay}", left + width * 0.68f, y, width * 0.32f - 8f, pSmall, alignRight = true)
        y += 10.0f * scale
        val addrAndContacts = buildList {
            if (plan.meta.partyAddress.isNotBlank()) add(plan.meta.partyAddress)
            if (plan.partyGstin.isNotBlank()) add("GSTIN: ${plan.partyGstin}")
            if (plan.meta.partyPhone.isNotBlank()) add("Ph: ${plan.meta.partyPhone}")
        }.joinToString("  |  ")
        if (addrAndContacts.isNotBlank()) {
            drawClippedText(c, addrAndContacts, left + 8f, y, width - 16f, pMuted)
            y += 5.5f * scale
        } else {
            y += 2.2f * scale
        }
        c.drawLine(left, y, right, y, pLine)
        return y
    }

    /** Shrinks paint slightly (down to 75%, min 3.8pt) when a cell value narrowly exceeds column width so values never awkwardly show "...". */
    private fun fitPaintToWidth(text: String, maxW: Float, basePaint: Paint): Paint {
        if (text.isEmpty() || maxW <= 4f) return basePaint
        val measured = basePaint.measureText(text)
        if (measured <= maxW) return basePaint
        val ratio = (maxW / measured).coerceIn(0.75f, 1.0f)
        val nextSize = (basePaint.textSize * ratio).coerceAtLeast(3.8f)
        return Paint(basePaint).apply {
            textSize = nextSize
            letterSpacing = (basePaint.letterSpacing * 0.8f).coerceAtLeast(0.015f)
        }
    }

    /** Wraps multi-word or slash-separated column headers onto 2 clean lines whenever a narrow column cannot fit 1 line. */
    private fun wrapTableHeaderLines(label: String, maxW: Float, paint: Paint): List<String> {
        val explicit = label.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (explicit.size >= 2) return explicit.take(2)
        val clean = explicit.firstOrNull().orEmpty()
        if (clean.isEmpty() || paint.measureText(clean) <= maxW) return listOf(clean)

        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size >= 2) {
            // Find the split index that minimizes the wider of the two lines
            var bestSplit = 1
            var bestMaxW = Float.MAX_VALUE
            for (i in 1 until words.size) {
                val l1 = words.subList(0, i).joinToString(" ")
                val l2 = words.subList(i, words.size).joinToString(" ")
                val mw = max(paint.measureText(l1), paint.measureText(l2))
                if (mw < bestMaxW) {
                    bestMaxW = mw
                    bestSplit = i
                }
            }
            return listOf(
                words.subList(0, bestSplit).joinToString(" "),
                words.subList(bestSplit, words.size).joinToString(" ")
            )
        }
        val slashIdx = clean.indexOf('/')
        if (slashIdx in 1 until clean.lastIndex) {
            return listOf(clean.substring(0, slashIdx + 1), clean.substring(slashIdx + 1))
        }
        return listOf(clean)
    }

    private fun drawItemTableHeader(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        startY: Float,
        scale: Float,
        cellPad: Float,
        tokens: StyleTokens,
        pThead: Paint,
        pLine: Paint,
        pFill: Paint
    ): Float {
        val headerH = (if (plan.geometry.isLandscape) 19.5f else 21f) * scale
        pFill.color = tokens.theadBgColor
        c.drawRect(left, startY, right, startY + headerH, pFill)
        c.drawLine(left, startY, right, startY, pLine)
        val bottomStroke = if (plan.architecture == TemplateArchitecture.TALLY_CLASSICAL) {
            Paint(pLine).apply { strokeWidth = 1.1f }
        } else pLine
        c.drawLine(left, startY + headerH, right, startY + headerH, bottomStroke)

        val vDividerPaint = if (plan.architecture == TemplateArchitecture.EXECUTIVE_THEME) {
            Paint(pLine).apply { color = Color.rgb(30, 58, 95); strokeWidth = 0.5f }
        } else pLine

        plan.columns.forEachIndexed { idx, col ->
            if (idx > 0) {
                c.drawLine(left + col.leftPt, startY, left + col.leftPt, startY + headerH, vDividerPaint)
            }
            val maxW = (col.widthPt - cellPad * 2f).coerceAtLeast(4f)
            val lines = wrapTableHeaderLines(col.headerLabel, maxW, pThead)
            if (lines.size == 1) {
                val fitPaint = fitPaintToWidth(lines[0], maxW, pThead)
                drawClippedText(
                    c, lines[0], left + col.leftPt + cellPad, startY + headerH * 0.65f,
                    maxW, fitPaint, alignRight = col.alignRight, alignCenter = col.alignCenter
                )
            } else {
                val fit0 = fitPaintToWidth(lines[0], maxW, pThead)
                val fit1 = fitPaintToWidth(lines[1], maxW, pThead)
                drawClippedText(
                    c, lines[0], left + col.leftPt + cellPad, startY + headerH * 0.43f,
                    maxW, fit0, alignRight = col.alignRight, alignCenter = col.alignCenter
                )
                drawClippedText(
                    c, lines[1], left + col.leftPt + cellPad, startY + headerH * 0.85f,
                    maxW, fit1, alignRight = col.alignRight, alignCenter = col.alignCenter
                )
            }
        }
        return startY + headerH
    }

    private fun drawItemTableRow(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        row: ResolvedTableRow,
        left: Float,
        rowTop: Float,
        rowHeight: Float,
        scale: Float,
        cellPad: Float,
        pCell: Paint,
        pCellBold: Paint,
        pMonoCell: Paint,
        pMonoCellBold: Paint
    ) {
        val lineStep = (pCell.textSize * 1.28f).coerceAtLeast(7.4f)
        plan.columns.forEach { col ->
            val cellLeft = left + col.leftPt + cellPad
            val maxW = (col.widthPt - cellPad * 2f).coerceAtLeast(4f)
            if (col.key == "col_name") {
                val lines = row.wrappedNameLines
                val totalTextH = lines.size * lineStep
                var ty = rowTop + ((rowHeight - totalTextH) / 2f).coerceAtLeast(2.0f) + pCellBold.textSize * 0.92f
                lines.forEach { line ->
                    val fitPaint = fitPaintToWidth(line, maxW, pCellBold)
                    drawClippedText(c, line, cellLeft, ty, maxW, fitPaint)
                    ty += lineStep
                }
            } else {
                val value = row.cells[col.key].orEmpty()
                val isNumeric = col.key in NUMERIC_COLUMN_KEYS
                val isBold = col.key in BOLD_ROW_COLUMN_KEYS
                val basePaint = when {
                    isNumeric && isBold -> pMonoCellBold
                    isNumeric -> pMonoCell
                    isBold -> pCellBold
                    else -> pCell
                }
                val fitPaint = fitPaintToWidth(value, maxW, basePaint)
                val baselineY = rowTop + (rowHeight + fitPaint.textSize) / 2f - 1.3f
                drawClippedText(
                    c, value, cellLeft, baselineY, maxW, fitPaint,
                    alignRight = col.alignRight, alignCenter = col.alignCenter
                )
            }
        }
    }

    /**
     * Split Summary & Totals Block matching all 5 reference screenshots:
     * Left: Bordered HSN / SAC TAX ASSESSMENT SUMMARY table (when enabled).
     * Right: Gross Sub Total, Total MRP, Total Discount, Net Taxable Value, GST split, Round Off,
     *        bold GRAND TOTAL, Paid/Received & Balance Due, italic Amount in Words, and green "You Saved" pill.
     */
    private fun drawSplitSummaryAndTotals(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        tokens: StyleTokens,
        pBold: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMutedItalic: Paint,
        pCrimsonBold: Paint,
        pGreenBold: Paint,
        pMonoFinBold: Paint,
        pMonoCrimsonBold: Paint,
        pLine: Paint,
        pSubtleLine: Paint,
        pFill: Paint
    ): Float {
        val fin = plan.financials
        val dp = plan.decimalPlaces
        val splitX = left + width * 0.56f
        val topY = startY

        // --- LEFT: HSN / SAC TAX ASSESSMENT SUMMARY ---
        var ly = topY + 11f * scale
        if (plan.settings.displayTaxSummary && fin.hsnSlabs.isNotEmpty()) {
            drawClippedText(c, "HSN / SAC TAX ASSESSMENT SUMMARY", left + 8f, ly, splitX - left - 16f, pSmallBold)
            ly += 5.5f * scale

            val tblLeft = left + 8f
            val tblRight = splitX - 8f
            val tblW = (tblRight - tblLeft).coerceAtLeast(100f)

            val headers = if (fin.isInterState) {
                listOf("HSN/SAC", "RATE", "TAXABLE (₹)", "IGST (₹)", "TOTAL TAX (₹)")
            } else {
                listOf("HSN/SAC", "RATE", "TAXABLE (₹)", "CGST (₹)", "SGST (₹)", "TOTAL TAX (₹)")
            }
            val weights = if (fin.isInterState) {
                floatArrayOf(0.22f, 0.14f, 0.24f, 0.20f, 0.20f)
            } else {
                floatArrayOf(0.18f, 0.11f, 0.20f, 0.16f, 0.16f, 0.19f)
            }
            val colX = FloatArray(headers.size + 1)
            colX[0] = tblLeft
            for (i in weights.indices) {
                colX[i + 1] = colX[i] + tblW * weights[i]
            }
            colX[headers.size] = tblRight

            val hRowH = 17f * scale
            val tblStartY = ly
            pFill.color = if (plan.architecture == TemplateArchitecture.TALLY_CLASSICAL) Color.WHITE else Color.rgb(248, 250, 252)
            c.drawRect(tblLeft, ly, tblRight, ly + hRowH, pFill)
            c.drawLine(tblLeft, ly, tblRight, ly, pLine)
            c.drawLine(tblLeft, ly + hRowH, tblRight, ly + hRowH, pLine)

            val hsnPt = (pSmall.textSize - 0.45f).coerceAtLeast(5.0f)
            val pHsnHdr = makePaint(tokens.family, Typeface.BOLD, hsnPt, tokens.primaryTextColor)
            val pHsnCell = makePaint(tokens.mono, Typeface.NORMAL, hsnPt, tokens.primaryTextColor, isMono = true)
            val pHsnBold = makePaint(tokens.mono, Typeface.BOLD, hsnPt, tokens.primaryTextColor, isMono = true)

            headers.forEachIndexed { i, h ->
                val cw = (colX[i + 1] - colX[i] - 5f).coerceAtLeast(8f)
                drawClippedText(c, h, colX[i] + 2.5f, ly + hRowH * 0.67f, cw, pHsnHdr, alignRight = i >= 2, alignCenter = i < 2)
            }
            ly += hRowH

            val rowH = 14f * scale
            fin.hsnSlabs.take(8).forEach { slab ->
                val vals = if (fin.isInterState) {
                    listOf(
                        slab.hsnCode,
                        "${slab.gstRatePct.toInt()}%",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.taxableAmount, dp)}",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.igstAmount, dp)}",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.totalTax, dp)}"
                    )
                } else {
                    listOf(
                        slab.hsnCode,
                        "${slab.gstRatePct.toInt()}%",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.taxableAmount, dp)}",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.cgstAmount, dp)}",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.sgstAmount, dp)}",
                        "₹${InvoiceDocumentPlanner.formatMoney(slab.totalTax, dp)}"
                    )
                }
                vals.forEachIndexed { i, v ->
                    val cw = (colX[i + 1] - colX[i] - 5f).coerceAtLeast(8f)
                    val p = if (i == vals.lastIndex) pHsnBold else pHsnCell
                    drawClippedText(c, v, colX[i] + 2.5f, ly + rowH * 0.70f, cw, p, alignRight = i >= 2, alignCenter = i < 2)
                }
                ly += rowH
                c.drawLine(tblLeft, ly, tblRight, ly, pLine)
            }
            // Outer & inner vertical lines of HSN table
            for (i in colX.indices) {
                c.drawLine(colX[i], tblStartY, colX[i], ly, pLine)
            }
            ly += 7f * scale
        }

        // --- RIGHT: FINANCIAL BREAKDOWN + WORDS + GREEN "YOU SAVED" PILL ---
        var ry = topY + 11f * scale
        val rLeft = splitX + 8f
        val rRight = right - 8f
        val rW = (rRight - rLeft).coerceAtLeast(80f)
        val rowStep = 11.2f * scale

        fun drawFinLine(label: String, value: String, labelPaint: Paint = pMuted, valPaint: Paint = pMonoFinBold) {
            drawClippedText(c, label, rLeft, ry, rW * 0.56f, labelPaint)
            drawClippedText(c, value, rLeft + rW * 0.56f, ry, rW * 0.44f, valPaint, alignRight = true)
            ry += rowStep
        }

        if (plan.settings.showTotalMrpDiscount) {
            drawFinLine("Gross Sub Total:", "₹${InvoiceDocumentPlanner.formatMoney(fin.grossSubTotal, dp)}")
            if (fin.totalMrp > 0.004) {
                drawFinLine("Total MRP:", "₹${InvoiceDocumentPlanner.formatMoney(fin.totalMrp, dp)}")
            }
            if (fin.totalDiscount > 0.004) {
                drawFinLine("Total Discount:", "- ₹${InvoiceDocumentPlanner.formatMoney(fin.totalDiscount, dp)}", pCrimsonBold, pMonoCrimsonBold)
            }
        }
        drawFinLine("Net Taxable Value:", "₹${InvoiceDocumentPlanner.formatMoney(fin.netTaxableValue, dp)}")
        if (fin.isInterState && fin.totalIgst > 0.004) {
            drawFinLine("Total GST (IGST):", "₹${InvoiceDocumentPlanner.formatMoney(fin.totalIgst, dp)}")
        } else if (fin.totalCgst + fin.totalSgst > 0.004) {
            drawFinLine("Total GST (CGST + SGST):", "₹${InvoiceDocumentPlanner.formatMoney(fin.totalCgst + fin.totalSgst, dp)}")
        }
        if (fin.totalCess > 0.004) {
            drawFinLine("GST Cess:", "₹${InvoiceDocumentPlanner.formatMoney(fin.totalCess, dp)}")
        }
        if (plan.settings.showRoundOffLine && abs(fin.roundOff) > 0.001) {
            val sign = if (fin.roundOff >= 0) "+" else "-"
            drawFinLine("Round Off:", "${sign}₹${InvoiceDocumentPlanner.formatMoney(abs(fin.roundOff), dp)}")
        }

        // Subtle divider before GRAND TOTAL
        c.drawLine(rLeft, ry - 4.8f * scale, rRight, ry - 4.8f * scale, pSubtleLine)
        ry += 4.0f * scale
        val grandPt = (pBold.textSize + 1.2f)
        val pGrandLabel = makePaint(tokens.family, Typeface.BOLD, grandPt, tokens.primaryTextColor)
        val pGrandVal = makePaint(tokens.mono, Typeface.BOLD, grandPt * 0.98f, tokens.primaryTextColor, isMono = true)
        drawClippedText(c, "GRAND TOTAL:", rLeft, ry, rW * 0.50f, pGrandLabel)
        drawClippedText(c, "₹${InvoiceDocumentPlanner.formatMoney(fin.grandTotal, dp)}", rLeft + rW * 0.50f, ry, rW * 0.50f, pGrandVal, alignRight = true)
        ry += 12.0f * scale

        // Paid / Received & Balance Due (if partially/unpaid)
        val settledLabel = if (plan.spec.isPurchase) "Paid:" else "Received:"
        if (fin.paidAmount > 0.004 && fin.balanceDue > 0.004) {
            drawFinLine(settledLabel, "₹${InvoiceDocumentPlanner.formatMoney(fin.paidAmount, dp)}")
            drawFinLine("Balance Due:", "₹${InvoiceDocumentPlanner.formatMoney(fin.balanceDue, dp)}", pCrimsonBold, pMonoCrimsonBold)
        } else if (fin.balanceDue > 0.004 && fin.balanceDue < fin.grandTotal - 0.004) {
            drawFinLine("Balance Due:", "₹${InvoiceDocumentPlanner.formatMoney(fin.balanceDue, dp)}", pCrimsonBold, pMonoCrimsonBold)
        }

        // Amount in Words (italic right-aligned under GRAND TOTAL, matching all 5 screenshots)
        if (plan.settings.printAmountInWords) {
            val wordLines = InvoiceDocumentPlanner.wrapTextByChars(fin.amountInWords, (rW / 4.2f).toInt().coerceAtLeast(28), 2)
            wordLines.forEach { wl ->
                drawClippedText(c, wl, rLeft, ry, rW, pMutedItalic, alignRight = true)
                ry += 8.8f * scale
            }
        }

        // Green "You Saved on this Invoice" Rebate Pill (strictly real MRP/discount savings > 0)
        if (plan.settings.includeYouSavedBanner && plan.spec.showsSavingsBanner && !plan.spec.isPurchase && fin.youSavedAmount > 0.005) {
            ry += 2.2f * scale
            val pillH = 16f * scale
            val pillRect = RectF(rLeft, ry, rRight, ry + pillH)
            pFill.color = Color.rgb(236, 253, 245)
            c.drawRoundRect(pillRect, 3.0f * scale, 3.0f * scale, pFill)
            val pPillBorder = Paint(pLine).apply { color = Color.rgb(110, 231, 183); strokeWidth = 0.75f }
            c.drawRoundRect(pillRect, 3.0f * scale, 3.0f * scale, pPillBorder)
            drawClippedText(
                c,
                "You Saved on this Invoice: ₹${InvoiceDocumentPlanner.formatMoney(fin.youSavedAmount, dp)}",
                pillRect.left + 4f, pillRect.bottom - 4.6f * scale, pillRect.width() - 8f, pGreenBold, alignCenter = true
            )
            ry += pillH + 5.5f * scale
        }

        val endY = max(ly, ry) + 2.5f * scale
        c.drawLine(splitX, topY, splitX, endY, pLine)
        c.drawLine(left, endY, right, endY, pLine)
        return endY
    }

    /**
     * Split Footer:
     * Left (58%): Bank Details + bordered dynamic UPI QR ("SCAN TO PAY") + Terms & Conditions
     *             (+ optional Dispatch / Delivery Verification line if enabled).
     * Right (42%): Authorized Signatory Box (when `showSignatoryBox` is ON) with "FOR <COMPANY>",
     *              uploaded Signature PNG (or styled italic serif signature), Executive dashed "CORP SEAL",
     *              signature rule, "AUTHORIZED SIGNATORY", optional role, and optional Prepared/Checked By.
     */
    private fun drawBankTermsAndSignatoryFooter(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        tokens: StyleTokens,
        signatureBitmap: Bitmap?,
        upiQrBitmap: Bitmap?,
        pBold: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMutedItalic: Paint,
        pBlueLink: Paint,
        pLine: Paint,
        pDashedLine: Paint,
        pFill: Paint
    ): Float {
        val splitX = left + width * 0.58f
        val topY = startY
        var ly = topY + 11f * scale
        val leftW = (splitX - left - 16f).coerceAtLeast(100f)

        // Bank Details + Dynamic UPI QR Box
        if (plan.settings.showBankQr && plan.primaryBank != null) {
            val bank = plan.primaryBank
            drawClippedText(c, "BANK DETAILS & DYNAMIC UPI PAYMENT:", left + 8f, ly, leftW, pSmallBold)
            ly += 5.5f * scale

            var textStartX = left + 8f
            var qrBottomY = ly
            if (upiQrBitmap != null) {
                val qrSize = 40f * scale
                val boxRect = RectF(left + 8f, ly, left + 8f + qrSize + 5.5f * scale, ly + qrSize + 12f * scale)
                c.drawRoundRect(boxRect, 2.8f * scale, 2.8f * scale, pLine)
                c.drawBitmap(upiQrBitmap, null, RectF(boxRect.left + 2.75f * scale, boxRect.top + 2.75f * scale, boxRect.right - 2.75f * scale, boxRect.top + 2.75f * scale + qrSize), null)
                val pScan = makePaint(tokens.family, Typeface.BOLD, (pSmallBold.textSize - 1.3f).coerceAtLeast(4.4f), tokens.primaryTextColor)
                drawClippedText(c, "SCAN TO PAY", boxRect.left + 1f, boxRect.bottom - 2.8f * scale, boxRect.width() - 2f, pScan, alignCenter = true)
                textStartX = boxRect.right + 7f * scale
                qrBottomY = boxRect.bottom + 4f * scale
            }
            val bankTextW = (splitX - textStartX - 6f).coerceAtLeast(60f)
            var by = ly + 9.0f * scale
            drawClippedText(c, "Bank Name: ${bank.bankName}", textStartX, by, bankTextW, pSmallBold)
            by += 9.8f * scale
            if (bank.accountNumber.isNotBlank()) {
                drawClippedText(c, "A/C Number: ${bank.accountNumber}", textStartX, by, bankTextW, pSmall)
                by += 9.8f * scale
            }
            if (bank.ifscCode.isNotBlank()) {
                drawClippedText(c, "IFSC Code: ${bank.ifscCode}", textStartX, by, bankTextW, pSmall)
                by += 9.8f * scale
            }
            if (bank.upiId.isNotBlank()) {
                drawClippedText(c, "UPI ID: ${bank.upiId}", textStartX, by, bankTextW, pBlueLink)
                by += 9.8f * scale
            }
            ly = max(qrBottomY, by + 2.5f * scale)
        }

        // Standard Terms & Conditions
        if (plan.settings.printTerms && plan.termsLines.isNotEmpty()) {
            plan.termsLines.take(4).forEach { line ->
                drawClippedText(c, line, left + 8f, ly + 4f * scale, leftW, pMutedItalic)
                ly += 9.2f * scale
            }
            ly += 2.0f * scale
        }

        // Dispatch & Delivery Verification (only when explicitly enabled in Print Settings)
        if (plan.settings.printDispatchVerification) {
            ly += 3.5f * scale
            drawClippedText(c, "Receiver's Signature & Stamp: ________________________", left + 8f, ly, leftW, pMuted)
            ly += 8f * scale
        }

        // --- RIGHT: AUTHORIZED SIGNATORY BOX ---
        var ry = topY + 12.5f * scale
        val rW = (right - splitX - 16f).coerceAtLeast(80f)
        val rCenter = splitX + (right - splitX) / 2f

        if (plan.settings.showSignatoryBox && plan.settings.signatoryActive) {
            drawClippedText(c, "FOR ${plan.companyName.uppercase(Locale.US)}", splitX + 8f, ry, rW, pSmallBold, alignCenter = true)
            ry += 7f * scale

            if (signatureBitmap != null) {
                val sigH = 28f * scale
                val aspect = (signatureBitmap.width.toFloat() / signatureBitmap.height.coerceAtLeast(1)).coerceIn(0.6f, 4.0f)
                val sigW = (sigH * aspect).coerceAtMost(rW * 0.72f)
                val dst = RectF(rCenter - sigW / 2f, ry, rCenter + sigW / 2f, ry + sigH)
                c.drawBitmap(signatureBitmap, null, dst, null)
                ry += sigH + 6f * scale
            } else {
                // Styled bundled Noto Serif bold-italic signature text matching all 5 reference screenshots
                val pSigScript = makePaint(tokens.serif, Typeface.BOLD_ITALIC, pBold.textSize + 2.8f, Color.rgb(15, 23, 42))
                val sigLabel = plan.settings.authSignatoryName.ifBlank { "Authorized Signatory" }
                ry += 13.5f * scale
                drawClippedText(c, sigLabel, splitX + 8f, ry, rW, pSigScript, alignCenter = true)
                ry += 7f * scale

                // Executive Theme Dashed Circular "CORP SEAL" Stamp
                if (plan.architecture == TemplateArchitecture.EXECUTIVE_THEME) {
                    val radius = 13f * scale
                    val cy = ry + radius + 2f * scale
                    c.drawCircle(rCenter, cy, radius, pDashedLine)
                    val pSeal = makePaint(tokens.family, Typeface.BOLD, (pMuted.textSize - 1.2f).coerceAtLeast(4.5f), tokens.mutedTextColor)
                    drawClippedText(c, "CORP", rCenter - radius, cy - 0.8f, radius * 2f, pSeal, alignCenter = true)
                    drawClippedText(c, "SEAL", rCenter - radius, cy + 5.8f * scale, radius * 2f, pSeal, alignCenter = true)
                    ry = cy + radius + 4.5f * scale
                } else {
                    ry += 8f * scale
                }
            }

            // Signature Rule + Label
            val ruleHalfW = (rW * 0.36f).coerceAtLeast(34f)
            c.drawLine(rCenter - ruleHalfW, ry, rCenter + ruleHalfW, ry, pLine)
            ry += 9.8f * scale
            drawClippedText(c, "AUTHORIZED SIGNATORY", splitX + 8f, ry, rW, pSmallBold, alignCenter = true)
            ry += 8.5f * scale
            if (plan.settings.signatoryRole.isNotBlank() && !plan.settings.signatoryRole.equals("Authorized Signatory", true)) {
                drawClippedText(c, plan.settings.signatoryRole, splitX + 8f, ry, rW, pMuted, alignCenter = true)
                ry += 8.5f * scale
            }
            if (plan.settings.preparedByName.isNotBlank() || plan.settings.checkedByName.isNotBlank()) {
                val prep = listOfNotNull(
                    plan.settings.preparedByName.takeIf { it.isNotBlank() }?.let { "Prepared: $it" },
                    plan.settings.checkedByName.takeIf { it.isNotBlank() }?.let { "Checked: $it" }
                ).joinToString(" | ")
                drawClippedText(c, prep, splitX + 8f, ry, rW, pMuted, alignCenter = true)
                ry += 8.5f * scale
            }
        }

        val endY = max(ly, ry) + 5f * scale
        if (plan.settings.showSignatoryBox && plan.settings.signatoryActive) {
            c.drawLine(splitX, topY, splitX, endY, pLine)
        }
        return endY
    }

    /** Dedicated Payment Receipt (In) & Payment Voucher (Out) structured body rendered inside any selected template. */
    private fun drawPaymentReceiptBody(
        c: Canvas,
        plan: InvoiceDocumentPlan,
        receipt: PaymentReceiptSummary,
        left: Float,
        right: Float,
        width: Float,
        startY: Float,
        scale: Float,
        tokens: StyleTokens,
        pTitle: Paint,
        pBody: Paint,
        pBold: Paint,
        pSmall: Paint,
        pSmallBold: Paint,
        pMuted: Paint,
        pMutedItalic: Paint,
        pLine: Paint,
        pSubtleLine: Paint,
        pFill: Paint
    ): Float {
        val dp = plan.decimalPlaces
        var y = startY + 7f * scale
        val boxLeft = left + 9f
        val boxRight = right - 9f
        val boxW = boxRight - boxLeft

        val hdrH = 18f * scale
        pFill.color = tokens.theadBgColor
        c.drawRect(boxLeft, y, boxRight, y + hdrH, pFill)
        c.drawRect(boxLeft, y, boxRight, y + hdrH, pLine)
        val pHdr = Paint(pSmallBold).apply { color = tokens.theadTextColor }
        drawClippedText(
            c,
            if (receipt.isPaymentOut) "PAYMENT VOUCHER PARTICULARS" else "PAYMENT RECEIPT PARTICULARS",
            boxLeft + 7f, y + hdrH * 0.67f, boxW * 0.65f, pHdr
        )
        drawClippedText(c, "AMOUNT (₹)", boxLeft + boxW * 0.65f, y + hdrH * 0.67f, boxW * 0.35f - 7f, pHdr, alignRight = true)
        y += hdrH

        val rows = buildList {
            add((if (receipt.isPaymentOut) "Paid To" else "Received With Thanks From") to receipt.partyName)
            add("Payment Mode" to receipt.paymentMode)
            if (receipt.referenceNumber.isNotBlank()) add("Reference / UTR / Cheque No." to receipt.referenceNumber)
            add((if (receipt.isPaymentOut) "Amount Paid" else "Amount Received") to "₹${InvoiceDocumentPlanner.formatMoney(receipt.settledAmount, dp)}")
            if (receipt.discountAmount > 0.004) {
                add("Settlement Discount" to "₹${InvoiceDocumentPlanner.formatMoney(receipt.discountAmount, dp)}")
                add("Total Ledger Credit / Settlement" to "₹${InvoiceDocumentPlanner.formatMoney(receipt.totalSettled, dp)}")
            }
            if (receipt.remarks.isNotBlank()) add("Remarks / Against Bill" to receipt.remarks)
        }

        val pMonoAmt = makePaint(tokens.mono, Typeface.BOLD, pBold.textSize, tokens.primaryTextColor)
        val rowH = 18f * scale
        rows.forEachIndexed { idx, (k, v) ->
            val isMoneyRow = v.startsWith("₹")
            val isLast = idx == rows.lastIndex
            if (isMoneyRow) {
                pFill.color = Color.rgb(248, 250, 252)
                c.drawRect(boxLeft, y, boxRight, y + rowH, pFill)
            }
            drawClippedText(c, k, boxLeft + 7f, y + rowH * 0.66f, boxW * 0.45f, pMuted)
            drawClippedText(
                c, v, boxLeft + boxW * 0.45f, y + rowH * 0.66f, boxW * 0.55f - 7f,
                if (isMoneyRow) pMonoAmt else pSmallBold, alignRight = isMoneyRow
            )
            c.drawRect(boxLeft, y, boxRight, y + rowH, if (isLast) pLine else pSubtleLine)
            y += rowH
        }
        c.drawLine(boxLeft, y, boxRight, y, pLine)

        if (plan.settings.printAmountInWords) {
            y += 12f * scale
            drawClippedText(c, "Amount in Words: ${receipt.amountInWords}", boxLeft, y, boxW, pMutedItalic)
            y += 5f * scale
        }
        y += 7f * scale
        c.drawLine(left, y, right, y, pLine)
        return y
    }

    /** Continuous 80mm (226pt) & 58mm (164pt) Thermal POS Receipt Renderer. */
    private fun renderThermal(
        plan: InvoiceDocumentPlan,
        output: OutputStream,
        upiQrBitmap: Bitmap?,
        fonts: BundledFonts
    ) {
        val g = plan.geometry
        val is58 = plan.architecture == TemplateArchitecture.THERMAL_58MM
        val margin = g.marginPt
        val contentRight = g.contentRight
        val centerX = g.pageWidthPt / 2f
        val dp = plan.decimalPlaces

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(g.pageWidthPt, g.pageHeightPt, 1).create())
        val c = page.canvas

        val pTitle = makePaint(fonts.mono, Typeface.BOLD, if (is58) 9.5f else 11.5f, Color.BLACK).apply {
            textAlign = Paint.Align.CENTER
        }
        val pSub = makePaint(fonts.mono, Typeface.NORMAL, if (is58) 6.5f else 7.5f, Color.BLACK).apply {
            textAlign = Paint.Align.CENTER
        }
        val pLeft = makePaint(fonts.mono, Typeface.NORMAL, if (is58) 6.8f else 7.8f, Color.BLACK).apply {
            textAlign = Paint.Align.LEFT
        }
        val pLeftBold = makePaint(fonts.mono, Typeface.BOLD, if (is58) 6.8f else 7.8f, Color.BLACK).apply {
            textAlign = Paint.Align.LEFT
        }
        val pRight = Paint(pLeft).apply { textAlign = Paint.Align.RIGHT }
        val pRightBold = Paint(pLeftBold).apply { textAlign = Paint.Align.RIGHT }
        val pDash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; strokeWidth = 0.6f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }

        var y = 14f + g.topOffsetPt
        if (plan.showCompanyName) {
            c.drawText(plan.companyName.take(if (is58) 22 else 28), centerX, y, pTitle)
            y += 11f
        }
        if (plan.showSupplierGstin && plan.companyGstin.isNotBlank()) {
            c.drawText("GSTIN: ${plan.companyGstin}", centerX, y, pSub)
            y += 9f
        }
        if (plan.showContactEmail && plan.meta.companyPhone.isNotBlank()) {
            c.drawText("Ph: ${plan.meta.companyPhone}", centerX, y, pSub)
            y += 9f
        }
        c.drawText(plan.displayTitle, centerX, y + 2f, pTitle)
        y += 10f
        if (plan.copyStampLabel.isNotBlank()) {
            c.drawText(plan.copyStampLabel, centerX, y, pSub)
            y += 9f
        }
        c.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        c.drawText("${plan.spec.docNumberLabel} ${plan.voucher.voucherNumber}", margin, y, pLeftBold)
        c.drawText(plan.voucher.dateLabel, contentRight, y, pRight)
        y += 10f
        c.drawText("${if (plan.spec.isPurchase) "Vendor" else "Party"}: ${plan.partyName.take(if (is58) 20 else 28)}", margin, y, pLeft)
        y += 9f
        c.drawLine(margin, y, contentRight, y, pDash)
        y += 10f

        if (plan.paymentReceipt != null) {
            val r = plan.paymentReceipt
            c.drawText("Mode: ${r.paymentMode}", margin, y, pLeft)
            y += 10f
            if (r.referenceNumber.isNotBlank()) {
                c.drawText("Ref: ${r.referenceNumber.take(24)}", margin, y, pLeft)
                y += 10f
            }
            c.drawText(if (r.isPaymentOut) "PAID AMOUNT" else "RECEIVED AMOUNT", margin, y + 2f, pLeftBold)
            c.drawText("₹${InvoiceDocumentPlanner.formatMoney(r.settledAmount, dp)}", contentRight, y + 2f, pRightBold)
            y += 12f
        } else {
            if (is58) {
                c.drawText("ITEM", margin, y, pLeftBold)
                c.drawText("QTY", contentRight - 42f, y, pRightBold)
                c.drawText("AMT", contentRight, y, pRightBold)
            } else {
                c.drawText("ITEM", margin, y, pLeftBold)
                c.drawText("QTY", contentRight - 82f, y, pRightBold)
                c.drawText("RATE", contentRight - 44f, y, pRightBold)
                c.drawText("AMT", contentRight, y, pRightBold)
            }
            y += 5f
            c.drawLine(margin, y, contentRight, y, pDash)
            y += 10f

            plan.rows.forEach { row ->
                val name = row.cells["col_name"].orEmpty()
                val qty = row.cells["col_qty"].orEmpty()
                val rate = row.cells["col_rate"].orEmpty()
                val hsn = row.cells["col_hsn"].orEmpty()
                val gst = row.cells["col_gst_rate"].orEmpty()
                val tot = row.cells["col_total"].orEmpty()
                c.drawText(name.take(if (is58) 24 else 32), margin, y, pLeft)
                y += 9f
                if (is58) {
                    c.drawText("@$rate GST $gst", margin + 2f, y, pLeft)
                    c.drawText(qty.take(8), contentRight - 42f, y, pRight)
                    c.drawText(tot, contentRight, y, pRight)
                } else {
                    c.drawText("HSN:${hsn.ifBlank { "-" }} $gst", margin + 2f, y, pLeft)
                    c.drawText(qty.take(9), contentRight - 82f, y, pRight)
                    c.drawText(rate, contentRight - 44f, y, pRight)
                    c.drawText(tot, contentRight, y, pRight)
                }
                y += 10f
            }

            c.drawLine(margin, y, contentRight, y, pDash)
            y += 10f
            val fin = plan.financials
            if (fin.totalIgst > 0.004) {
                c.drawText("IGST", margin, y, pLeft)
                c.drawText(InvoiceDocumentPlanner.formatMoney(fin.totalIgst, dp), contentRight, y, pRight)
                y += 9f
            } else if (fin.totalCgst + fin.totalSgst > 0.004) {
                c.drawText("CGST+SGST", margin, y, pLeft)
                c.drawText(InvoiceDocumentPlanner.formatMoney(fin.totalCgst + fin.totalSgst, dp), contentRight, y, pRight)
                y += 9f
            }
            if (plan.settings.showRoundOffLine && abs(fin.roundOff) > 0.001) {
                c.drawText("Round Off", margin, y, pLeft)
                c.drawText(InvoiceDocumentPlanner.formatMoney(fin.roundOff, dp), contentRight, y, pRight)
                y += 9f
            }
            c.drawText("GRAND TOTAL", margin, y + 2f, pLeftBold)
            c.drawText("₹${InvoiceDocumentPlanner.formatMoney(fin.grandTotal, dp)}", contentRight, y + 2f, pRightBold)
            y += 12f
            if (plan.settings.includeYouSavedBanner && fin.youSavedAmount > 0.005) {
                c.drawText("You Saved ₹${InvoiceDocumentPlanner.formatMoney(fin.youSavedAmount, dp)}!", centerX, y, pSub)
                y += 10f
            }
        }

        c.drawLine(margin, y, contentRight, y, pDash)
        y += 10f
        if (upiQrBitmap != null && plan.settings.showBankQr) {
            val qrSize = if (is58) 60f else 74f
            c.drawBitmap(upiQrBitmap, null, RectF(centerX - qrSize / 2f, y, centerX + qrSize / 2f, y + qrSize), null)
            y += qrSize + 10f
            c.drawText("Scan UPI to Pay", centerX, y, pSub)
            y += 10f
        }
        if (plan.settings.printTerms && plan.termsLines.isNotEmpty()) {
            plan.termsLines.take(2).forEach { tl ->
                c.drawText(tl.take(if (is58) 26 else 36), centerX, y, pSub)
                y += 8.5f
            }
        }
        c.drawText("Thank you for your business!", centerX, y + 2f, pSub)

        doc.finishPage(page)
        doc.writeTo(output)
        doc.close()
    }
}
