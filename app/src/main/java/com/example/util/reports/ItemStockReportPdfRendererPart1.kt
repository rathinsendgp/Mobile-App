package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.ui.screens.reports.formatDecimalQty
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colDesktopNavy
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeText
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawDesktopInlineFooter
import com.example.util.reports.TransactionReportPdfBuilder.formatRsNegBefore
import com.example.util.reports.TransactionReportPdfBuilder.formatRsTight
import com.example.viewmodel.formatIndianLong

/**
 * Windows-parity PDF renderers (Part 1: Reports 1..5):
 *  1. Stock Summary — A4 Portrait (595 x 842)
 *  2. Stock Detail Movement Ledger — A4 Landscape (842 x 595)
 *  3. Low Stock Summary — A4 Portrait (595 x 842)
 *  4. Stock Summary By Category — A4 Portrait (595 x 842)
 *  5. Sale / Purchase By Category — A4 Portrait (595 x 842)
 */
internal object ItemStockReportPdfRendererPart1 {

    internal const val PORT_W = 595
    internal const val PORT_H = 842
    internal const val LAND_W = 842
    internal const val LAND_H = 595
    internal const val MARGIN = 26f

    internal val colRoyalNavy = Color.parseColor("#1E3A8A")
    internal val colSubSlate = Color.parseColor("#475569")
    internal val colHeaderBg = Color.parseColor("#F1F5F9")
    internal val colHeaderBorder = Color.parseColor("#334155")
    internal val colTotalTopRule = Color.parseColor("#0F172A")
    internal val colRoyalBlue = Color.parseColor("#2563EB")

    internal data class ColDef(
        val labelLines: List<String>,
        val widthRatio: Float,
        val align: Paint.Align = Paint.Align.LEFT
    )

    internal fun colBounds(margin: Float, usableW: Float, defs: List<ColDef>): List<Pair<Float, Float>> {
        var x = margin
        return defs.map { d ->
            val w = usableW * d.widthRatio
            val pair = x to (x + w)
            x += w
            pair
        }
    }

    /**
     * Sub-style B masthead matching Low Stock Summary, Stock Detail, Category Stock,
     * Sale/Purchase By Category, Category Wise P&L, and Item Wise Discount.
     */
    internal fun drawSubStyleBMasthead(
        canvas: Canvas,
        pal: ReportPdfPalette,
        company: ReportCompanyHeader,
        rightTitle: String,
        rightLines: List<Pair<String, String>>,
        margin: Float,
        pageWidth: Float,
        topY: Float = 26f
    ): Float {
        val rightX = pageWidth - margin
        val namePaint = pal.textPaint(13f, pal.colInk, bold = true, letterSpace = 0.02f)
        val metaPaint = pal.textPaint(7.2f, colSubSlate, bold = false)
        val titlePaint = pal.textPaint(13f, colRoyalNavy, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.02f)

        val maxLeftW = (pageWidth - margin * 2f) * 0.56f
        canvas.drawText(pal.ellipsize(company.name, namePaint, maxLeftW), margin, topY + 12f, namePaint)
        var leftY = topY + 23f
        if (company.address.isNotBlank()) {
            canvas.drawText(pal.ellipsize(company.address, metaPaint, maxLeftW), margin, leftY, metaPaint)
            leftY += 10f
        }
        val gstPhone = buildList {
            if (company.gstin.isNotBlank()) add("GSTIN: ${company.gstin}")
            if (company.phone.isNotBlank()) add("Phone: ${company.phone}")
        }.joinToString(" • ")
        if (gstPhone.isNotBlank()) {
            canvas.drawText(pal.ellipsize(gstPhone, metaPaint, maxLeftW), margin, leftY, metaPaint)
            leftY += 8f
        }

        canvas.drawText(rightTitle, rightX, topY + 12f, titlePaint)
        val rMuted = pal.textPaint(7.2f, colSubSlate, bold = false)
        val rBold = pal.textPaint(7.2f, pal.colInk, bold = true)
        var rY = topY + 23f
        rightLines.forEach { (prefix, boldVal) ->
            val w1 = rMuted.measureText(prefix)
            val w2 = rBold.measureText(boldVal)
            val startX = rightX - (w1 + w2)
            if (prefix.isNotEmpty()) canvas.drawText(prefix, startX, rY, rMuted)
            if (boldVal.isNotEmpty()) canvas.drawText(boldVal, startX + w1, rY, rBold)
            rY += 10f
        }

        val lineY = maxOf(leftY + 3f, rY + 2f)
        canvas.drawLine(margin, lineY, rightX, lineY, pal.strokePaint(colRoyalNavy, 1.5f))
        return lineY + 11f
    }

    /**
     * Soft card row used by Sub-style B (rounded #F8FAFC card, muted label, bold mono value).
     */
    internal fun drawSoftKpiStrip(
        canvas: Canvas,
        pal: ReportPdfPalette,
        margin: Float,
        usableW: Float,
        topY: Float,
        height: Float,
        cards: List<Triple<String, String, Int>>
    ): Float {
        val gap = 8f
        val cardW = (usableW - gap * (cards.size - 1)) / cards.size
        cards.forEachIndexed { idx, (label, value, valColor) ->
            val left = margin + idx * (cardW + gap)
            val rect = RectF(left, topY, left + cardW, topY + height)
            canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.strokePaint(pal.colBorder, 0.7f))

            val maxW = (rect.width() - 14f).coerceAtLeast(30f)
            val lp = pal.textPaint(6.1f, pal.colMuted, bold = true, letterSpace = 0.026f)
            val vp = pal.textPaint(9.8f, valColor, bold = true, mono = true, letterSpace = 0.018f)
            canvas.drawText(pal.ellipsize(label, lp, maxW), rect.left + 8f, rect.top + 13f, lp)
            canvas.drawText(pal.ellipsize(value, vp, maxW), rect.left + 8f, rect.bottom - 9.5f, vp)
        }
        return topY + height + 11f
    }

    /**
     * Sub-style A KPI strip with label, big value, and subtitle line.
     */
    internal fun drawRichKpiStrip(
        canvas: Canvas,
        pal: ReportPdfPalette,
        margin: Float,
        usableW: Float,
        topY: Float,
        height: Float,
        cards: List<RichKpiSpec>
    ): Float {
        val gap = 8f
        val cardW = (usableW - gap * (cards.size - 1)) / cards.size
        cards.forEachIndexed { idx, spec ->
            val left = margin + idx * (cardW + gap)
            val rect = RectF(left, topY, left + cardW, topY + height)
            canvas.drawRoundRect(rect, 4f, 4f, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawRoundRect(rect, 4f, 4f, pal.strokePaint(pal.colBorder, 0.7f))
            val maxW = (rect.width() - 14f).coerceAtLeast(24f)
            val lp = pal.textPaint(6.0f, pal.colMuted, bold = true, letterSpace = 0.026f)
            val vp = pal.textPaint(10.0f, spec.valueColor, bold = true, mono = true, letterSpace = 0.018f)
            val sp = pal.textPaint(5.9f, pal.colMuted, bold = false)
            canvas.drawText(pal.ellipsize(spec.label, lp, maxW), rect.left + 7.5f, rect.top + 12f, lp)
            canvas.drawText(pal.ellipsize(spec.value, vp, maxW), rect.left + 7.5f, rect.centerY() + 3.5f, vp)
            canvas.drawText(pal.ellipsize(spec.subtitle, sp, maxW), rect.left + 7.5f, rect.bottom - 7f, sp)
        }
        return topY + height + 9f
    }

    internal data class RichKpiSpec(
        val label: String,
        val value: String,
        val subtitle: String,
        val valueColor: Int
    )

    internal fun drawMultiLineTableHeader(
        canvas: Canvas,
        pal: ReportPdfPalette,
        margin: Float,
        rightX: Float,
        topY: Float,
        cols: List<ColDef>,
        bounds: List<Pair<Float, Float>>,
        bgColor: Int = pal.colSurfaceSoft,
        textColor: Int = pal.colInkSub,
        bottomBorderColor: Int = colHeaderBorder,
        topBorderColor: Int = pal.colBorder,
        fontSize: Float = 6.3f
    ): Float {
        val maxLines = cols.maxOf { it.labelLines.size }.coerceAtLeast(1)
        val headerH = if (maxLines >= 2) 25f else 20f
        val rect = RectF(margin, topY, rightX, topY + headerH)
        canvas.drawRect(rect, pal.fillPaint(bgColor))
        if (topBorderColor != Color.TRANSPARENT) {
            canvas.drawLine(margin, rect.top, rightX, rect.top, pal.strokePaint(topBorderColor, 0.7f))
        }
        canvas.drawLine(margin, rect.bottom, rightX, rect.bottom, pal.strokePaint(bottomBorderColor, 1.1f))

        cols.forEachIndexed { idx, col ->
            val (l, r) = bounds[idx]
            val p = pal.textPaint(fontSize, textColor, bold = true, align = col.align, letterSpace = 0.028f)
            val lines = col.labelLines
            val totalTextH = (lines.size - 1) * 7.8f
            val firstBaseline = rect.centerY() - totalTextH / 2f + 2.2f
            lines.forEachIndexed { li, line ->
                val x = when (col.align) {
                    Paint.Align.CENTER -> (l + r) / 2f
                    Paint.Align.RIGHT -> r - 4f
                    Paint.Align.LEFT -> l + 4f
                }
                canvas.drawText(line, x, firstBaseline + li * 7.8f, p)
            }
        }
        return rect.bottom
    }

    internal fun drawScopePillBar(
        canvas: Canvas,
        pal: ReportPdfPalette,
        margin: Float,
        rightX: Float,
        topY: Float,
        segments: List<Pair<String, String>>,
        rightPair: Pair<String, String>? = null
    ): Float {
        val rect = RectF(margin, topY, rightX, topY + 21f)
        canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.75f))

        val boldP = pal.textPaint(6.8f, pal.colInk, bold = true)
        val normP = pal.textPaint(6.8f, pal.colInkSub, bold = false)
        var x = margin + 8f
        val baseline = rect.centerY() + 2.3f
        val rightReserved = if (rightPair != null) {
            boldP.measureText(rightPair.first + rightPair.second) + 16f
        } else 8f
        val maxLeftX = rightX - rightReserved

        segments.forEachIndexed { idx, (label, value) ->
            if (x >= maxLeftX) return@forEachIndexed
            if (idx > 0) {
                val sep = "  |  "
                canvas.drawText(sep, x, baseline, pal.textPaint(6.8f, pal.colMutedLight, false))
                x += pal.textPaint(6.8f, pal.colMutedLight, false).measureText(sep)
            }
            val lw = boldP.measureText(label)
            if (x + lw < maxLeftX) {
                canvas.drawText(label, x, baseline, boldP)
                x += lw
            }
            val vw = normP.measureText(value)
            val avail = (maxLeftX - x).coerceAtLeast(10f)
            canvas.drawText(pal.ellipsize(value, normP, avail), x, baseline, normP)
            x += vw.coerceAtMost(avail)
        }

        if (rightPair != null) {
            val w1 = boldP.measureText(rightPair.first)
            val w2 = boldP.measureText(rightPair.second)
            val rx = rightX - 8f - (w1 + w2)
            canvas.drawText(rightPair.first, rx, baseline, normP)
            canvas.drawText(rightPair.second, rx + w1, baseline, boldP)
        }
        return rect.bottom + 8f
    }

    // =========================================================================
    // 1. STOCK SUMMARY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderStockSummary(doc: StockSummaryReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.036f, Paint.Align.CENTER),
            ColDef(listOf("ITEM NAME &", "CATEGORY"), 0.214f, Paint.Align.LEFT),
            ColDef(listOf("SKU /", "CODE"), 0.088f, Paint.Align.LEFT),
            ColDef(listOf("UNIT"), 0.052f, Paint.Align.CENTER),
            ColDef(listOf("OPENING"), 0.068f, Paint.Align.RIGHT),
            ColDef(listOf("IN"), 0.055f, Paint.Align.RIGHT),
            ColDef(listOf("OUT"), 0.055f, Paint.Align.RIGHT),
            ColDef(listOf("CURRENT"), 0.068f, Paint.Align.RIGHT),
            ColDef(listOf("PURCHASE", "RATE"), 0.086f, Paint.Align.RIGHT),
            ColDef(listOf("SELLING", "RATE"), 0.086f, Paint.Align.RIGHT),
            ColDef(listOf("STOCK VALUE", "(₹)"), 0.104f, Paint.Align.RIGHT),
            ColDef(listOf("STATUS"), 0.088f, Paint.Align.CENTER)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val totalH = 22f
            val rect = RectF(MARGIN, yPos, rightX, yPos + totalH)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 1.0f))

            val boldDark = pal.textPaint(6.8f, pal.colInk, bold = true)
            val monoRight = pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val monoGreen = pal.textPaint(6.8f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val monoRed = pal.textPaint(6.8f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val statusP = pal.textPaint(6.0f, pal.colInk, bold = true, align = Paint.Align.CENTER)
            val cy = rect.centerY() + 2.3f

            canvas.drawText("-", (bounds[0].first + bounds[0].second) / 2f, cy, pal.textPaint(6.8f, pal.colInk, bold = true, align = Paint.Align.CENTER))
            canvas.drawText("TOTAL (${doc.totalItems} ITEMS)", bounds[1].first + 4f, cy, boldDark)
            canvas.drawText(formatDecimalQty(doc.totalOpeningQty), bounds[4].second - 4f, cy, monoRight)
            canvas.drawText("+${formatDecimalQty(doc.totalInQty)}", bounds[5].second - 4f, cy, monoGreen)
            canvas.drawText("-${formatDecimalQty(doc.totalOutQty)}", bounds[6].second - 4f, cy, monoRed)
            canvas.drawText(formatDecimalQty(doc.totalCurrentQty), bounds[7].second - 4f, cy, monoRight)
            canvas.drawText(formatRsTight(doc.totalStockValue), bounds[10].second - 4f, cy, monoGreen)

            val stLines = listOf("${doc.lowStockCount} Low / ${doc.outOfStockCount}", "Out")
            val stCx = (bounds[11].first + bounds[11].second) / 2f
            canvas.drawText(stLines[0], stCx, rect.centerY() - 1f, statusP)
            canvas.drawText(stLines[1], stCx, rect.centerY() + 7f, statusP)
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = PartyReportStatementAndPnlPdfRenderer.drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "INVENTORY / STOCK REPORT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = "Stock Summary",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine1Tail = " (${doc.periodStartIso} to ${doc.periodEndIso})",
            rightLine2Prefix = "Generated on: ",
            rightLine2Bold = "",
            rightLine2Tail = doc.generatedOn,
            usePlainPhoneEmail = false,
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = 24f
        )

        y = drawRichKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 44f,
            cards = listOf(
                RichKpiSpec("TOTAL ITEMS", "${doc.totalItems}", "${doc.inStockCount} In Stock • ${doc.lowStockCount} Low", colDesktopNavy),
                RichKpiSpec("TOTAL STOCK QTY", formatDecimalQty(doc.totalCurrentQty), "On-hand inventory units", colDesktopNavy),
                RichKpiSpec("TOTAL STOCK VALUE", formatRsTight(doc.totalStockValue), "Purchase/Cost valuation rate", pal.colEmeraldText),
                RichKpiSpec("STOCK HEALTH / ALERTS", "${doc.outOfStockCount} Out • ${doc.lowStockCount} Low", "Reorder replenishment alert", pal.colRoseText)
            )
        )

        y = drawScopePillBar(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            rightX = rightX,
            topY = y,
            segments = listOf(
                "Scope: " to doc.categoryScopeLabel,
                "Items Evaluated: " to "${doc.evaluatedCount} of ${doc.totalCatalogCount}",
                "Total Valuation: " to formatRsTight(doc.totalStockValue)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)

        val itemPaint = pal.textPaint(6.9f, pal.colInk, bold = true)
        val catPaint = pal.textPaint(6.0f, pal.colMuted, bold = false)
        val monoPaint = pal.textPaint(6.5f, pal.colInkSub, bold = false, mono = true)
        val monoRightPaint = pal.textPaint(6.5f, pal.colInkSub, bold = false, mono = true, align = Paint.Align.RIGHT)
        val monoBoldRight = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val greenRight = pal.textPaint(6.5f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val redRight = pal.textPaint(6.5f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val idxPaint = pal.textPaint(6.5f, pal.colMuted, bold = false, align = Paint.Align.CENTER)
        val unitPaint = pal.textPaint(6.4f, pal.colInkSub, bold = false, align = Paint.Align.CENTER)

        val totalReserve = 24f
        val footerReserve = 52f
        val maxTableBottom = PORT_H - MARGIN - footerReserve

        if (doc.rows.isEmpty()) {
            val emptyY = y + 26f
            canvas.drawText(
                "No inventory items match the selected filter criteria.",
                PORT_W / 2f,
                emptyY,
                pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER)
            )
            y = emptyY + 18f
        } else {
            for (row in doc.rows) {
                val col1MaxW = (bounds[1].second - bounds[1].first - 8f).coerceAtLeast(60f)
                val nameLines = pal.wrapLines(row.itemName, itemPaint, col1MaxW, maxLines = 4)
                val rowH = (nameLines.size * 8.6f + 16f).coerceAtLeast(28f)

                if (y + rowH + totalReserve > maxTableBottom) {
                    drawTotalRow(canvas, y)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)
                }

                val cy = y + rowH / 2f + 2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxPaint)

                val textStartY = y + 10.5f
                nameLines.forEachIndexed { li, line ->
                    canvas.drawText(line, bounds[1].first + 4f, textStartY + li * 8.6f, itemPaint)
                }
                canvas.drawText(
                    pal.ellipsize(row.category, catPaint, col1MaxW),
                    bounds[1].first + 4f,
                    textStartY + nameLines.size * 8.6f,
                    catPaint
                )

                val skuMaxW = (bounds[2].second - bounds[2].first - 6f).coerceAtLeast(24f)
                canvas.drawText(pal.ellipsize(row.skuOrCode, monoPaint, skuMaxW), bounds[2].first + 3f, cy, monoPaint)
                canvas.drawText(row.unit, (bounds[3].first + bounds[3].second) / 2f, cy, unitPaint)
                canvas.drawText(formatDecimalQty(row.openingQty), bounds[4].second - 4f, cy, monoRightPaint)
                canvas.drawText("+${formatDecimalQty(row.inQty)}", bounds[5].second - 4f, cy, greenRight)
                canvas.drawText("-${formatDecimalQty(row.outQty)}", bounds[6].second - 4f, cy, redRight)
                canvas.drawText(formatDecimalQty(row.currentQty), bounds[7].second - 4f, cy, monoBoldRight)
                canvas.drawText(formatRsTight(row.purchaseRate), bounds[8].second - 4f, cy, monoRightPaint)
                canvas.drawText(formatRsTight(row.sellingRate), bounds[9].second - 4f, cy, monoRightPaint)
                canvas.drawText(formatRsTight(row.stockValue), bounds[10].second - 4f, cy, monoBoldRight)

                val (pillBg, pillText) = when (row.statusTone) {
                    ReportKpiTone.EMERALD -> Color.parseColor("#DCFCE7") to pal.colEmeraldText
                    ReportKpiTone.AMBER -> pal.colAmberBg to pal.colAmberText
                    else -> pal.colRoseBg to pal.colRoseDark
                }
                val stCx = (bounds[11].first + bounds[11].second) / 2f
                val stColW = (bounds[11].second - bounds[11].first - 4f).coerceAtLeast(30f)
                if (row.statusLabel.contains("Out", true) || row.statusLabel.contains("Low", true)) {
                    val words = row.statusLabel.split(" ")
                    val pillH = if (words.size >= 2) 18f else 13f
                    val pillRect = RectF(stCx - stColW / 2f, y + rowH / 2f - pillH / 2f, stCx + stColW / 2f, y + rowH / 2f + pillH / 2f)
                    canvas.drawRoundRect(pillRect, 3f, 3f, pal.fillPaint(pillBg))
                    val sp = pal.textPaint(5.7f, pillText, bold = true, align = Paint.Align.CENTER)
                    if (words.size >= 2) {
                        canvas.drawText(words[0], stCx, pillRect.centerY() - 1f, sp)
                        canvas.drawText(words.drop(1).joinToString(" "), stCx, pillRect.centerY() + 6.5f, sp)
                    } else {
                        canvas.drawText(row.statusLabel, stCx, pillRect.centerY() + 2f, sp)
                    }
                } else {
                    val pillRect = RectF(stCx - stColW / 2f, y + rowH / 2f - 6.5f, stCx + stColW / 2f, y + rowH / 2f + 6.5f)
                    canvas.drawRoundRect(pillRect, 3f, 3f, pal.fillPaint(pillBg))
                    val sp = pal.textPaint(5.8f, pillText, bold = true, align = Paint.Align.CENTER)
                    canvas.drawText(row.statusLabel, stCx, pillRect.centerY() + 2f, sp)
                }

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotalY = drawTotalRow(canvas, y)
        val noticeTop = afterTotalY + 12f
        canvas.drawLine(MARGIN, noticeTop - 6f, rightX, noticeTop - 6f, pal.strokePaint(pal.colBorderLight, 0.7f))

        val noticeBold = pal.textPaint(6.4f, pal.colInk, bold = true)
        val noticeBody = pal.textPaint(6.4f, pal.colMuted, bold = false)
        val leftMaxW = usableW * 0.70f
        val prefix = "Inventory Valuation Summary: "
        val body = "Stock Value = ${doc.valuationMethodLabel} Inventory Valuation. Complies with Accounting Standard (AS 2 / Ind AS 2) Valuation of Inventories."
        val lines = pal.wrapLines(prefix + body, noticeBody, leftMaxW, maxLines = 3)
        lines.forEachIndexed { idx, line ->
            val ly = noticeTop + 5f + idx * 8.8f
            if (idx == 0 && line.startsWith(prefix)) {
                canvas.drawText(prefix, MARGIN, ly, noticeBold)
                canvas.drawText(line.removePrefix(prefix), MARGIN + noticeBold.measureText(prefix), ly, noticeBody)
            } else {
                canvas.drawText(line, MARGIN, ly, noticeBody)
            }
        }
        val engineP = pal.textPaint(6.4f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
        canvas.drawText("buildXGST Inventory Intelligence", rightX, noticeTop + 5f, engineP)
        canvas.drawText("Engine", rightX, noticeTop + 13.8f, engineP)

        pdf.finishPage(page)
    }

    // =========================================================================
    // 2. STOCK DETAIL MOVEMENT LEDGER — A4 LANDSCAPE (842 x 595)
    // =========================================================================

    fun renderStockDetailLedger(doc: StockDetailLedgerReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = LAND_W - MARGIN * 2f
        val rightX = LAND_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.032f, Paint.Align.CENTER),
            ColDef(listOf("DATE"), 0.078f, Paint.Align.LEFT),
            ColDef(listOf("VOUCHER NO"), 0.095f, Paint.Align.LEFT),
            ColDef(listOf("TYPE"), 0.100f, Paint.Align.LEFT),
            ColDef(listOf("PARTY", "NAME"), 0.125f, Paint.Align.LEFT),
            ColDef(listOf("ITEM NAME"), 0.180f, Paint.Align.LEFT),
            ColDef(listOf("CATEGORY"), 0.075f, Paint.Align.LEFT),
            ColDef(listOf("INWARD"), 0.062f, Paint.Align.CENTER),
            ColDef(listOf("OUTWARD"), 0.062f, Paint.Align.CENTER),
            ColDef(listOf("BALANCE"), 0.062f, Paint.Align.CENTER),
            ColDef(listOf("RATE (₹)"), 0.062f, Paint.Align.RIGHT),
            ColDef(listOf("VALUE (₹)"), 0.067f, Paint.Align.RIGHT)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 22f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.3f
            val lblP = pal.textPaint(7.0f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            val greenC = pal.textPaint(7.0f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.CENTER)
            val redC = pal.textPaint(7.0f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.CENTER)
            val boldC = pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER)
            val boldR = pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)

            canvas.drawText("TOTAL:", bounds[6].second - 6f, cy, lblP)
            canvas.drawText("+${formatDecimalQty(doc.totalInwardQty)}", (bounds[7].first + bounds[7].second) / 2f, cy, greenC)
            canvas.drawText("-${formatDecimalQty(doc.totalOutwardQty)}", (bounds[8].first + bounds[8].second) / 2f, cy, redC)
            canvas.drawText(formatDecimalQty(doc.netBalanceQty), (bounds[9].first + bounds[9].second) / 2f, cy, boldC)
            canvas.drawText(formatRsTight(doc.netMovementValue), bounds[11].second - 4f, cy, boldR)
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(LAND_W, LAND_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "STOCK DETAIL MOVEMENT LEDGER",
            rightLines = listOf(
                "Item: " to "${doc.itemScopeLabel} • Category: ${doc.categoryScopeLabel}",
                "Period: " to "${doc.periodPreset} (${doc.periodStartIso} to ${doc.periodEndIso})"
            ),
            margin = MARGIN,
            pageWidth = LAND_W.toFloat(),
            topY = 22f
        )

        y = drawSoftKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 42f,
            cards = listOf(
                Triple("TOTAL MOVEMENTS", "${doc.totalMovements}", pal.colInk),
                Triple("TOTAL INWARD QTY", "+${formatDecimalQty(doc.totalInwardQty)}", pal.colEmeraldText),
                Triple("TOTAL OUTWARD QTY", "-${formatDecimalQty(doc.totalOutwardQty)}", pal.colRoseText),
                Triple("NET MOVEMENT VALUE", formatRsTight(doc.netMovementValue), pal.colInk)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.2f)

        val idxP = pal.textPaint(6.5f, pal.colMuted, align = Paint.Align.CENTER)
        val monoP = pal.textPaint(6.6f, pal.colInkSub, mono = true)
        val monoBoldP = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true)
        val bodyP = pal.textPaint(6.6f, pal.colInkSub)
        val itemP = pal.textPaint(6.7f, pal.colInk, bold = true)
        val inC = pal.textPaint(6.6f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.CENTER)
        val outC = pal.textPaint(6.6f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.CENTER)
        val balC = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER)
        val mutedC = pal.textPaint(6.6f, pal.colMutedLight, align = Paint.Align.CENTER)
        val rateR = pal.textPaint(6.6f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val valR = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxTableBottom = LAND_H - MARGIN - 42f

        if (doc.rows.isEmpty()) {
            canvas.drawText(
                "No stock movements found for this period and filter.",
                LAND_W / 2f,
                y + 24f,
                pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER)
            )
            y += 40f
        } else {
            for (row in doc.rows) {
                val partyMaxW = (bounds[4].second - bounds[4].first - 6f).coerceAtLeast(45f)
                val itemMaxW = (bounds[5].second - bounds[5].first - 6f).coerceAtLeast(60f)
                val partyLines = pal.wrapLines(row.partyName, bodyP, partyMaxW, maxLines = 3)
                val itemLines = pal.wrapLines(row.itemName, itemP, itemMaxW, maxLines = 3)
                val maxLines = maxOf(partyLines.size, itemLines.size, 1)
                val rowH = (maxLines * 9.0f + 10f).coerceAtLeast(24f)

                if (y + rowH + 24f > maxTableBottom) {
                    drawTotalRow(canvas, y)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(LAND_W, LAND_H, pageNum).create())
                    canvas = page.canvas
                    y = 24f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.2f)
                }

                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                canvas.drawText(pal.ellipsize(row.dateIso, monoP, bounds[1].second - bounds[1].first - 6f), bounds[1].first + 3f, cy, monoP)
                canvas.drawText(pal.ellipsize(row.voucherNo, monoBoldP, bounds[2].second - bounds[2].first - 6f), bounds[2].first + 3f, cy, monoBoldP)
                canvas.drawText(pal.ellipsize(row.typeLabel, bodyP, bounds[3].second - bounds[3].first - 6f), bounds[3].first + 3f, cy, bodyP)

                val partyStartY = y + (rowH - (partyLines.size - 1) * 9.0f) / 2f + 2.2f
                partyLines.forEachIndexed { li, line ->
                    canvas.drawText(line, bounds[4].first + 3f, partyStartY + li * 9.0f, bodyP)
                }
                val itemStartY = y + (rowH - (itemLines.size - 1) * 9.0f) / 2f + 2.2f
                itemLines.forEachIndexed { li, line ->
                    canvas.drawText(line, bounds[5].first + 3f, itemStartY + li * 9.0f, itemP)
                }

                canvas.drawText(pal.ellipsize(row.category, bodyP, bounds[6].second - bounds[6].first - 6f), bounds[6].first + 3f, cy, bodyP)

                val inCx = (bounds[7].first + bounds[7].second) / 2f
                if (row.inwardQty > 0.0001) canvas.drawText("+${formatDecimalQty(row.inwardQty)}", inCx, cy, inC) else canvas.drawText("-", inCx, cy, mutedC)

                val outCx = (bounds[8].first + bounds[8].second) / 2f
                if (row.outwardQty > 0.0001) canvas.drawText("-${formatDecimalQty(row.outwardQty)}", outCx, cy, outC) else canvas.drawText("-", outCx, cy, mutedC)

                canvas.drawText(formatDecimalQty(row.balanceQty), (bounds[9].first + bounds[9].second) / 2f, cy, balC)
                canvas.drawText(formatRsTight(row.rate), bounds[10].second - 4f, cy, rateR)
                canvas.drawText(formatRsTight(row.value), bounds[11].second - 4f, cy, valR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Maintained in accordance with Section 35(1) & Rule 56 of CGST Rules 2017 for stock registers • Generated via buildXGST",
            LAND_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }

    // =========================================================================
    // 3. LOW STOCK SUMMARY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderLowStockSummary(doc: LowStockSummaryReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.036f, Paint.Align.CENTER),
            ColDef(listOf("SKU"), 0.092f, Paint.Align.LEFT),
            ColDef(listOf("PRODUCT NAME"), 0.236f, Paint.Align.LEFT),
            ColDef(listOf("CATEGORY"), 0.088f, Paint.Align.LEFT),
            ColDef(listOf("PURCHASE", "RATE"), 0.095f, Paint.Align.RIGHT),
            ColDef(listOf("SALE", "RATE"), 0.085f, Paint.Align.RIGHT),
            ColDef(listOf("CURRENT", "STOCK"), 0.095f, Paint.Align.RIGHT),
            ColDef(listOf("MIN", "REORDER"), 0.082f, Paint.Align.RIGHT),
            ColDef(listOf("STOCK", "VALUE"), 0.095f, Paint.Align.RIGHT),
            ColDef(listOf("STATUS"), 0.096f, Paint.Align.CENTER)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 22f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.3f

            canvas.drawText(
                "TOTAL REORDER ITEMS:",
                bounds[4].second - 4f,
                cy,
                pal.textPaint(6.9f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                "${doc.lowStockCount} items",
                bounds[5].second - 4f,
                cy,
                pal.textPaint(6.9f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                formatDecimalQty(doc.totalMinReorder),
                bounds[7].second - 4f,
                cy,
                pal.textPaint(6.9f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                formatRsTight(doc.atRiskValuation),
                bounds[8].second - 4f,
                cy,
                pal.textPaint(6.9f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
            )
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "LOW STOCK SUMMARY",
            rightLines = listOf(
                "Category: " to doc.categoryScopeLabel,
                "Date: " to "${doc.periodStartIso} to ${doc.periodEndIso}"
            ),
            margin = MARGIN,
            pageWidth = PORT_W.toFloat()
        )

        val alertCol = if (doc.isHealthy) pal.colEmeraldText else pal.colRoseText
        y = drawSoftKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 42f,
            cards = listOf(
                Triple("LOW STOCK ITEMS", "${doc.lowStockCount}", alertCol),
                Triple("CRITICAL REORDER ITEMS", "${doc.criticalReorderCount}", alertCol),
                Triple("AT-RISK VALUATION", formatRsTight(doc.atRiskValuation), alertCol),
                Triple("REORDER STATUS", doc.reorderStatusLabel, alertCol)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)

        val idxP = pal.textPaint(6.5f, pal.colMuted, align = Paint.Align.CENTER)
        val monoP = pal.textPaint(6.4f, pal.colInkSub, mono = true)
        val prodP = pal.textPaint(6.8f, pal.colInk, bold = true)
        val catP = pal.textPaint(6.5f, pal.colInkSub)
        val numR = pal.textPaint(6.5f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val redR = pal.textPaint(6.6f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f

        if (doc.rows.isEmpty()) {
            canvas.drawText(
                "All items are above their minimum reorder levels.",
                PORT_W / 2f,
                y + 24f,
                pal.textPaint(8f, pal.colEmeraldText, bold = true, align = Paint.Align.CENTER)
            )
            y += 40f
        } else {
            for (row in doc.rows) {
                val prodMaxW = (bounds[2].second - bounds[2].first - 6f).coerceAtLeast(60f)
                val lines = pal.wrapLines(row.productName, prodP, prodMaxW, maxLines = 3)
                val rowH = (lines.size * 9.0f + 12f).coerceAtLeast(28f)

                if (y + rowH + 24f > maxBottom) {
                    drawTotalRow(canvas, y)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)
                }

                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                canvas.drawText(pal.ellipsize(row.sku, monoP, bounds[1].second - bounds[1].first - 6f), bounds[1].first + 3f, cy, monoP)
                val prodStartY = y + (rowH - (lines.size - 1) * 9.0f) / 2f + 2.2f
                lines.forEachIndexed { li, line ->
                    canvas.drawText(line, bounds[2].first + 3f, prodStartY + li * 9.0f, prodP)
                }
                canvas.drawText(pal.ellipsize(row.category, catP, bounds[3].second - bounds[3].first - 6f), bounds[3].first + 3f, cy, catP)
                canvas.drawText(formatRsTight(row.purchaseRate), bounds[4].second - 4f, cy, numR)
                canvas.drawText(formatRsTight(row.saleRate), bounds[5].second - 4f, cy, numR)
                canvas.drawText("${formatDecimalQty(row.currentQty)} ${row.unit}", bounds[6].second - 4f, cy, redR)
                canvas.drawText(formatDecimalQty(row.minReorder), bounds[7].second - 4f, cy, numR)
                canvas.drawText(formatRsTight(row.stockValue), bounds[8].second - 4f, cy, redR)

                val stCx = (bounds[9].first + bounds[9].second) / 2f
                val stW = (bounds[9].second - bounds[9].first - 6f).coerceAtLeast(32f)
                val pillRect = RectF(stCx - stW / 2f, y + rowH / 2f - 9f, stCx + stW / 2f, y + rowH / 2f + 9f)
                canvas.drawRoundRect(pillRect, 7f, 7f, pal.fillPaint(Color.parseColor("#FEE2E2")))
                val sp = pal.textPaint(5.7f, pal.colRoseDark, bold = true, align = Paint.Align.CENTER)
                val words = row.statusLabel.split(" ")
                if (words.size >= 2) {
                    canvas.drawText(words[0], stCx, pillRect.centerY() - 1f, sp)
                    canvas.drawText(words.drop(1).joinToString(" "), stCx, pillRect.centerY() + 6.5f, sp)
                } else {
                    canvas.drawText(row.statusLabel, stCx, pillRect.centerY() + 2f, sp)
                }

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Generated via buildXGST Inventory & Accounting Suite • ${doc.generatedDateShort}",
            PORT_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }

    // =========================================================================
    // 4. STOCK SUMMARY BY CATEGORY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderStockSummaryByCategory(doc: StockSummaryByCategoryReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.042f, Paint.Align.CENTER),
            ColDef(listOf("CATEGORY"), 0.165f, Paint.Align.LEFT),
            ColDef(listOf("ITEMS"), 0.100f, Paint.Align.CENTER),
            ColDef(listOf("OPENING"), 0.105f, Paint.Align.RIGHT),
            ColDef(listOf("STOCK IN"), 0.105f, Paint.Align.RIGHT),
            ColDef(listOf("STOCK OUT"), 0.108f, Paint.Align.RIGHT),
            ColDef(listOf("CURRENT STOCK"), 0.135f, Paint.Align.RIGHT),
            ColDef(listOf("VALUATION"), 0.135f, Paint.Align.RIGHT),
            ColDef(listOf("LOW STOCK"), 0.105f, Paint.Align.CENTER)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 23f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.3f
            val lblP = pal.textPaint(7.0f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            val boldC = pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER)
            val boldR = pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val greenR = pal.textPaint(7.0f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val redR = pal.textPaint(7.0f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)

            canvas.drawText("TOTAL:", bounds[1].second - 6f, cy, lblP)
            canvas.drawText("${doc.totalItems}", (bounds[2].first + bounds[2].second) / 2f, cy, boldC)
            canvas.drawText(formatDecimalQty(doc.totalOpeningQty), bounds[3].second - 4f, cy, boldR)
            canvas.drawText("+${formatDecimalQty(doc.totalStockInQty)}", bounds[4].second - 4f, cy, greenR)
            canvas.drawText("-${formatDecimalQty(doc.totalStockOutQty)}", bounds[5].second - 4f, cy, redR)
            canvas.drawText(formatDecimalQty(doc.totalStockQty), bounds[6].second - 4f, cy, boldR)
            canvas.drawText(formatRsTight(doc.totalValuation), bounds[7].second - 4f, cy, greenR)
            canvas.drawText("${doc.totalLowStockItems}", (bounds[8].first + bounds[8].second) / 2f, cy, boldC)
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "STOCK SUMMARY BY CATEGORY",
            rightLines = listOf(
                "Period: " to doc.periodPreset,
                "Date: " to "${doc.periodStartIso} to ${doc.periodEndIso}"
            ),
            margin = MARGIN,
            pageWidth = PORT_W.toFloat()
        )

        y = drawSoftKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 42f,
            cards = listOf(
                Triple("TOTAL ITEMS", "${doc.totalItems}", pal.colInk),
                Triple("TOTAL STOCK QTY", formatDecimalQty(doc.totalStockQty), pal.colInk),
                Triple("TOTAL STOCK VALUATION", formatRsTight(doc.totalValuation), pal.colEmeraldText),
                Triple("LOW STOCK ITEMS", "${doc.totalLowStockItems} Items", pal.colRoseText)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.1f)

        val idxP = pal.textPaint(6.6f, pal.colMuted, align = Paint.Align.CENTER)
        val catP = pal.textPaint(7.0f, pal.colInk, bold = true)
        val itemsP = pal.textPaint(6.6f, pal.colInkSub, align = Paint.Align.CENTER)
        val numR = pal.textPaint(6.7f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val greenR = pal.textPaint(6.7f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val redR = pal.textPaint(6.7f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val boldR = pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f
        if (doc.rows.isEmpty()) {
            canvas.drawText("No category stock records found.", PORT_W / 2f, y + 24f, pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER))
            y += 40f
        } else {
            for (row in doc.rows) {
                val rowH = 24f
                if (y + rowH + 25f > maxBottom) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.1f)
                }
                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                canvas.drawText(pal.ellipsize(row.category, catP, bounds[1].second - bounds[1].first - 6f), bounds[1].first + 4f, cy, catP)
                canvas.drawText("${row.itemCount} items", (bounds[2].first + bounds[2].second) / 2f, cy, itemsP)
                canvas.drawText(formatDecimalQty(row.openingQty), bounds[3].second - 4f, cy, numR)
                canvas.drawText("+${formatDecimalQty(row.stockInQty)}", bounds[4].second - 4f, cy, greenR)
                canvas.drawText("-${formatDecimalQty(row.stockOutQty)}", bounds[5].second - 4f, cy, redR)
                canvas.drawText(formatDecimalQty(row.currentQty), bounds[6].second - 4f, cy, boldR)
                canvas.drawText(formatRsTight(row.valuation), bounds[7].second - 4f, cy, greenR)

                val lowCx = (bounds[8].first + bounds[8].second) / 2f
                val badgeBg = if (row.lowStockCount > 0) Color.parseColor("#DCFCE7") else pal.colSurfaceAlt
                val badgeFg = if (row.lowStockCount > 0) pal.colEmeraldText else pal.colMuted
                val pillRect = RectF(lowCx - 11f, y + rowH / 2f - 7f, lowCx + 11f, y + rowH / 2f + 7f)
                canvas.drawRoundRect(pillRect, 7f, 7f, pal.fillPaint(badgeBg))
                canvas.drawText("${row.lowStockCount}", lowCx, pillRect.centerY() + 2.2f, pal.textPaint(6.4f, badgeFg, bold = true, align = Paint.Align.CENTER))

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Generated via buildXGST Inventory Suite • ${doc.generatedDateShort}",
            PORT_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }

    // =========================================================================
    // 5. SALE / PURCHASE BY CATEGORY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderSalePurchaseByCategory(doc: SalePurchaseByCategoryReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.038f, Paint.Align.CENTER),
            ColDef(listOf("CATEGORY"), 0.140f, Paint.Align.LEFT),
            ColDef(listOf("ITEMS"), 0.092f, Paint.Align.CENTER),
            ColDef(listOf("TOTAL SALES"), 0.120f, Paint.Align.RIGHT),
            ColDef(listOf("SALES RETURN"), 0.120f, Paint.Align.RIGHT),
            ColDef(listOf("NET SALES"), 0.118f, Paint.Align.RIGHT),
            ColDef(listOf("TOTAL PURCHASE"), 0.128f, Paint.Align.RIGHT),
            ColDef(listOf("PURCHASE RETURN"), 0.128f, Paint.Align.RIGHT),
            ColDef(listOf("NET PURCHASE"), 0.116f, Paint.Align.RIGHT)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 23f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.3f
            val lblP = pal.textPaint(6.8f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            val boldC = pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER)
            val boldR = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val redR = pal.textPaint(6.6f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val greenR = pal.textPaint(6.6f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val amberR = pal.textPaint(6.6f, Color.parseColor("#D97706"), bold = true, mono = true, align = Paint.Align.RIGHT)
            val navyR = pal.textPaint(6.6f, colRoyalNavy, bold = true, mono = true, align = Paint.Align.RIGHT)

            canvas.drawText("TOTAL:", bounds[1].second - 5f, cy, lblP)
            canvas.drawText("${doc.totalItems}", (bounds[2].first + bounds[2].second) / 2f, cy, boldC)
            canvas.drawText(formatRsTight(doc.totalSales), bounds[3].second - 4f, cy, boldR)
            canvas.drawText("-${formatRsTight(doc.totalSalesReturns)}", bounds[4].second - 4f, cy, redR)
            canvas.drawText(formatRsTight(doc.netSalesTurnover), bounds[5].second - 4f, cy, greenR)
            canvas.drawText(formatRsTight(doc.totalPurchase), bounds[6].second - 4f, cy, boldR)
            canvas.drawText("-${formatRsTight(doc.totalPurchaseReturns)}", bounds[7].second - 4f, cy, amberR)
            canvas.drawText(formatRsTight(doc.netPurchaseVolume), bounds[8].second - 4f, cy, navyR)
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "SALE / PURCHASE BY CATEGORY",
            rightLines = listOf(
                "Period: " to doc.periodPreset,
                "Date: " to "${doc.periodStartIso} to ${doc.periodEndIso}"
            ),
            margin = MARGIN,
            pageWidth = PORT_W.toFloat()
        )

        val amberCol = Color.parseColor("#D97706")
        y = drawSoftKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 42f,
            cards = listOf(
                Triple("NET SALES TURNOVER", formatRsTight(doc.netSalesTurnover), pal.colEmeraldText),
                Triple("SALES RETURNS", "-${formatRsTight(doc.totalSalesReturns)}", pal.colRoseText),
                Triple("NET PURCHASE VOLUME", formatRsTight(doc.netPurchaseVolume), pal.colInk),
                Triple("PURCHASE RETURNS", "-${formatRsTight(doc.totalPurchaseReturns)}", amberCol)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.7f)

        val idxP = pal.textPaint(6.5f, pal.colMuted, align = Paint.Align.CENTER)
        val catP = pal.textPaint(6.8f, pal.colInk, bold = true)
        val itemsP = pal.textPaint(6.5f, pal.colInkSub, align = Paint.Align.CENTER)
        val numR = pal.textPaint(6.4f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val redR = pal.textPaint(6.4f, pal.colRoseText, mono = true, align = Paint.Align.RIGHT)
        val greenR = pal.textPaint(6.4f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val amberR = pal.textPaint(6.4f, amberCol, mono = true, align = Paint.Align.RIGHT)
        val navyR = pal.textPaint(6.4f, colRoyalNavy, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f
        if (doc.rows.isEmpty()) {
            canvas.drawText("No category sales or purchase activity found.", PORT_W / 2f, y + 24f, pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER))
            y += 40f
        } else {
            for (row in doc.rows) {
                val rowH = 24f
                if (y + rowH + 25f > maxBottom) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.7f)
                }
                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                canvas.drawText(pal.ellipsize(row.category, catP, bounds[1].second - bounds[1].first - 5f), bounds[1].first + 3f, cy, catP)
                canvas.drawText("${row.itemCount} items", (bounds[2].first + bounds[2].second) / 2f, cy, itemsP)
                canvas.drawText(formatRsTight(row.totalSales), bounds[3].second - 4f, cy, numR)
                canvas.drawText("-${formatRsTight(row.salesReturn)}", bounds[4].second - 4f, cy, redR)
                canvas.drawText(formatRsTight(row.netSales), bounds[5].second - 4f, cy, greenR)
                canvas.drawText(formatRsTight(row.totalPurchase), bounds[6].second - 4f, cy, numR)
                canvas.drawText("-${formatRsTight(row.purchaseReturn)}", bounds[7].second - 4f, cy, amberR)
                canvas.drawText(formatRsTight(row.netPurchase), bounds[8].second - 4f, cy, navyR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Generated via buildXGST Accounting Suite • ${doc.generatedDateShort}",
            PORT_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }
}
