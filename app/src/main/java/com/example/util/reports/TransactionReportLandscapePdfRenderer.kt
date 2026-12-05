package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.util.Locale

internal object TransactionReportLandscapePdfRenderer {

    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN = 26f

    // =========================================================================
    // 1. SALES & PURCHASE REPORT (TRANSACTION-WISE) — A4 LANDSCAPE
    // =========================================================================

    fun renderSalesOrPurchase(doc: SalesPurchaseReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PAGE_W - MARGIN * 2f
        val colWeights = floatArrayOf(0.088f, 0.095f, 0.292f, 0.115f, 0.112f, 0.098f, 0.098f, 0.102f)
        val colX = FloatArray(colWeights.size + 1)
        colX[0] = MARGIN
        for (i in colWeights.indices) colX[i + 1] = colX[i] + usableW * colWeights[i]

        val headers = if (doc.isPurchase) {
            listOf("DATE", "BILL NO.", "SUPPLIER NAME", "TRANSACTION", "BILL AMOUNT (₹)", "DEBIT NOTE (₹)", "PAID AMOUNT (₹)", "BALANCE (₹)")
        } else {
            listOf("DATE", "INVOICE NO.", "CUSTOMER NAME", "TRANSACTION", "INVOICE AMOUNT (₹)", "CREDIT NOTE (₹)", "PAID AMOUNT (₹)", "BALANCE (₹)")
        }

        val headerTextPaint = pal.textPaint(7.4f, pal.colWhite, bold = true, letterSpace = 0.028f)
        val headerRightPaint = pal.textPaint(7.4f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
        val cellPaint = pal.textPaint(8.0f, pal.colInk, bold = false)
        val cellBoldPaint = pal.textPaint(8.0f, pal.colInk, bold = true)
        val numPaint = pal.textPaint(8.0f, pal.colInk, bold = false, mono = false, align = Paint.Align.RIGHT)
        val numMutedPaint = pal.textPaint(8.0f, pal.colMuted, bold = false, mono = false, align = Paint.Align.RIGHT)
        val numBoldPaint = pal.textPaint(8.2f, pal.colInk, bold = true, mono = false, align = Paint.Align.RIGHT)

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas

        fun drawHeaderAndFilter(includeFilter: Boolean): Float {
            var y = pal.drawCompanyMasthead(
                canvas = canvas,
                company = doc.company,
                badgeText = doc.badgeTitle,
                rightLine1 = "Period: ${doc.periodStartIso} to ${doc.periodEndIso}",
                rightLine2 = "Generated: ${doc.generatedAt}",
                margin = MARGIN,
                pageWidth = PAGE_W.toFloat(),
                topY = 24f,
                compactSingleLineMeta = false
            )
            if (includeFilter) {
                val stripRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 21f)
                canvas.drawRoundRect(stripRect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
                canvas.drawRoundRect(stripRect, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.75f))
                val labelP = pal.textPaint(7.4f, pal.colMuted, bold = false)
                val valP = pal.textPaint(7.4f, pal.colInk, bold = true)
                var fx = MARGIN + 8f
                val fy = stripRect.centerY() - (labelP.descent() + labelP.ascent()) / 2f
                doc.filterSummaryPairs.forEach { (k, v) ->
                    val kw = labelP.measureText("$k ")
                    val vw = valP.measureText(v)
                    if (fx + kw + vw < PAGE_W - MARGIN - 165f) {
                        canvas.drawText("$k ", fx, fy, labelP)
                        fx += kw
                        canvas.drawText(v, fx, fy, valP)
                        fx += vw + 11f
                    }
                }
                val totValP = pal.textPaint(7.4f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
                val totValW = totValP.measureText(doc.totalTransactionsLabel)
                canvas.drawText(doc.totalTransactionsLabel, PAGE_W - MARGIN - 8f, fy, totValP)
                val totLabP = pal.textPaint(7.4f, pal.colMuted, bold = false, align = Paint.Align.RIGHT)
                canvas.drawText("Total Transactions: ", PAGE_W - MARGIN - 8f - totValW, fy, totLabP)
                y = stripRect.bottom + 8f
            }
            return y
        }

        fun drawTableHeader(yTop: Float): Float {
            val h = 25f
            val rect = RectF(MARGIN, yTop, PAGE_W - MARGIN, yTop + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colNavy))
            for (i in headers.indices) {
                val cellW = colX[i + 1] - colX[i] - 10f
                if (i >= 4) {
                    val lines = pal.wrapLines(headers[i], headerRightPaint, cellW, maxLines = 2)
                    val baseY = if (lines.size == 1) rect.centerY() - (headerRightPaint.descent() + headerRightPaint.ascent()) / 2f else rect.top + 10.5f
                    lines.forEachIndexed { li, l ->
                        canvas.drawText(l, colX[i + 1] - 6f, baseY + li * 9f, headerRightPaint)
                    }
                } else {
                    val textY = rect.centerY() - (headerTextPaint.descent() + headerTextPaint.ascent()) / 2f
                    canvas.drawText(pal.ellipsize(headers[i], headerTextPaint, cellW), colX[i] + 6f, textY, headerTextPaint)
                }
            }
            return rect.bottom
        }

        fun startNextPage(): Float {
            pal.drawFooter(canvas, doc.footerLeft, doc.footerRight, MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            val yAfterHead = drawHeaderAndFilter(includeFilter = false)
            return drawTableHeader(yAfterHead)
        }

        var y = drawHeaderAndFilter(includeFilter = true)
        y = drawTableHeader(y)

        val rowH = 22f
        if (doc.rows.isEmpty()) {
            val emptyRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 26f)
            canvas.drawRect(emptyRect, pal.fillPaint(pal.colWhite))
            canvas.drawRect(emptyRect, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(8.2f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No transactions recorded in this period.", emptyRect.centerX(), emptyRect.centerY() + 3f, ep)
            y = emptyRect.bottom
        } else {
            doc.rows.forEachIndexed { idx, row ->
                if (y + rowH > PAGE_H - 58f) {
                    y = startNextPage()
                }
                val rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + rowH)
                if (idx % 2 == 1) {
                    canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
                }
                canvas.drawLine(MARGIN, rect.bottom, PAGE_W - MARGIN, rect.bottom, pal.strokePaint(pal.colBorderLight, 0.65f))
                val cy = rect.centerY()
                val ty = cy - (cellPaint.descent() + cellPaint.ascent()) / 2f

                canvas.drawText(row.dateIso, colX[0] + 6f, ty, cellPaint)
                canvas.drawText(pal.ellipsize(row.docNo, cellBoldPaint, colX[2] - colX[1] - 10f), colX[1] + 6f, ty, cellBoldPaint)
                canvas.drawText(pal.ellipsize(row.partyName, cellPaint, colX[3] - colX[2] - 10f), colX[2] + 6f, ty, cellPaint)

                // Colored Transaction badge pill
                val pillBg = if (row.isReturn) pal.colRoseBg else pal.colEmeraldBg
                val pillFg = if (row.isReturn) pal.colRoseDark else pal.colEmeraldText
                pal.drawStatusPill(canvas, row.txLabel, (colX[3] + colX[4]) / 2f, cy, pillBg, pillFg, fontSize = 7.2f)

                // Right-aligned numbers
                canvas.drawText(TransactionReportPdfBuilder.formatNumberPlain(row.primaryAmount), colX[5] - 6f, ty, numPaint)
                canvas.drawText(
                    TransactionReportPdfBuilder.formatNumberPlain(row.noteAmount),
                    colX[6] - 6f,
                    ty,
                    if (row.noteAmount > 0.004) pal.textPaint(8.0f, pal.colRoseDark, align = Paint.Align.RIGHT) else numMutedPaint
                )
                canvas.drawText(
                    TransactionReportPdfBuilder.formatNumberPlain(row.paidAmount),
                    colX[7] - 6f,
                    ty,
                    if (row.paidAmount > 0.004) pal.textPaint(8.0f, pal.colEmeraldText, align = Paint.Align.RIGHT) else numMutedPaint
                )
                canvas.drawText(TransactionReportPdfBuilder.formatNumberPlain(row.runningBalance), colX[8] - 6f, ty, numBoldPaint)

                // Subtle vertical borders for outer frame & column separation
                for (ci in 0..colX.size - 1) {
                    if (ci == 0 || ci == colX.size - 1) {
                        canvas.drawLine(colX[ci], rect.top, colX[ci], rect.bottom, pal.strokePaint(pal.colBorder, 0.7f))
                    }
                }
                y = rect.bottom
            }
        }

        // GRAND TOTAL row (thick dark navy top + bottom rule)
        val totalH = 22f
        if (y + totalH > PAGE_H - 46f) {
            y = startNextPage()
        }
        val totRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + totalH)
        canvas.drawRect(totRect, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawLine(MARGIN, totRect.top, PAGE_W - MARGIN, totRect.top, pal.strokePaint(pal.colNavyDark, 1.3f))
        canvas.drawLine(MARGIN, totRect.bottom, PAGE_W - MARGIN, totRect.bottom, pal.strokePaint(pal.colNavyDark, 1.3f))
        canvas.drawLine(MARGIN, totRect.top, MARGIN, totRect.bottom, pal.strokePaint(pal.colBorder, 0.7f))
        canvas.drawLine(PAGE_W - MARGIN, totRect.top, PAGE_W - MARGIN, totRect.bottom, pal.strokePaint(pal.colBorder, 0.7f))

        val docUnit = if (doc.isPurchase) "Bills" else "Invoices"
        val totLabel = "GRAND TOTAL (${doc.primaryDocCount} $docUnit):"
        val totTy = totRect.centerY() - (numBoldPaint.descent() + numBoldPaint.ascent()) / 2f
        canvas.drawText(totLabel, colX[4] - 6f, totTy, numBoldPaint)
        canvas.drawText(TransactionReportPdfBuilder.formatNumberPlain(doc.grandTotalPrimary), colX[5] - 6f, totTy, numBoldPaint)
        canvas.drawText(
            TransactionReportPdfBuilder.formatNumberPlain(doc.grandTotalNote),
            colX[6] - 6f,
            totTy,
            pal.textPaint(8.2f, pal.colRoseDark, bold = true, align = Paint.Align.RIGHT)
        )
        canvas.drawText(
            TransactionReportPdfBuilder.formatNumberPlain(doc.grandTotalPaid),
            colX[7] - 6f,
            totTy,
            pal.textPaint(8.2f, pal.colEmeraldText, bold = true, align = Paint.Align.RIGHT)
        )
        canvas.drawText(TransactionReportPdfBuilder.formatNumberPlain(doc.grandTotalBalance), colX[8] - 6f, totTy, numBoldPaint)
        y = totRect.bottom + 8f

        // Bottom summary block: BALANCE RULE + 2x6 KPI cards (move to new page if needed)
        val summaryNeededH = 22f + 8f + 42f + 6f + 36f + 16f
        if (y + summaryNeededH > PAGE_H - 34f) {
            pal.drawFooter(canvas, doc.footerLeft, doc.footerRight, MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            y = drawHeaderAndFilter(includeFilter = false)
        }

        // BALANCE RULE box
        val ruleRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 20f)
        canvas.drawRoundRect(ruleRect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(ruleRect, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.75f))
        val ruleBold = pal.textPaint(7.2f, pal.colInk, bold = true)
        val ruleBody = pal.textPaint(7.2f, pal.colInkSub, bold = false)
        val ruleTy = ruleRect.centerY() - (ruleBody.descent() + ruleBody.ascent()) / 2f
        val prefix = "BALANCE RULE: "
        canvas.drawText(prefix, ruleRect.left + 8f, ruleTy, ruleBold)
        val prefixW = ruleBold.measureText(prefix)
        canvas.drawText(pal.ellipsize(doc.balanceRuleText, ruleBody, ruleRect.width() - prefixW - 16f), ruleRect.left + 8f + prefixW, ruleTy, ruleBody)
        y = ruleRect.bottom + 8f

        // 2x6 Colorful KPI Summary Grid
        val gap = 6f
        val cardW = (usableW - gap * 5f) / 6f
        val row1H = 42f
        doc.kpiRow1.take(6).forEachIndexed { i, card ->
            val left = MARGIN + i * (cardW + gap)
            pal.drawCenteredKpiCard(canvas, RectF(left, y, left + cardW, y + row1H), card, labelSize = 6.4f, valueSize = 9.8f)
        }
        y += row1H + 6f
        val row2H = 35f
        doc.kpiRow2.take(6).forEachIndexed { i, card ->
            val left = MARGIN + i * (cardW + gap)
            pal.drawCenteredKpiCard(canvas, RectF(left, y, left + cardW, y + row2H), card, labelSize = 6.4f, valueSize = 9.6f)
        }

        pal.drawFooter(canvas, doc.footerLeft, doc.footerRight, MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
        pdf.finishPage(page)
    }

    // =========================================================================
    // 2. DAY BOOK / ALL TRANSACTIONS — A4 LANDSCAPE
    // =========================================================================

    fun renderDayBook(doc: DayBookReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PAGE_W - MARGIN * 2f
        val colWeights = floatArrayOf(0.11f, 0.12f, 0.145f, 0.345f, 0.14f, 0.14f)
        val colX = FloatArray(colWeights.size + 1)
        colX[0] = MARGIN
        for (i in colWeights.indices) colX[i + 1] = colX[i] + usableW * colWeights[i]

        val headers = listOf("DATE", "TYPE", "REF NO.", "PARTY NAME", "DEBIT (₹)", "CREDIT (₹)")
        val headerL = pal.textPaint(7.6f, pal.colWhite, bold = true, letterSpace = 0.028f)
        val headerC = pal.textPaint(7.6f, pal.colWhite, bold = true, align = Paint.Align.CENTER, letterSpace = 0.028f)
        val headerR = pal.textPaint(7.6f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
        val cellP = pal.textPaint(8.1f, pal.colInk)
        val cellBoldP = pal.textPaint(8.1f, pal.colInk, bold = true)
        val numBoldR = pal.textPaint(8.2f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
        val numMutedR = pal.textPaint(8.1f, pal.colMuted, bold = false, align = Paint.Align.RIGHT)

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas

        fun drawTop(includeStripAndKpi: Boolean): Float {
            var y = pal.drawCompanyMasthead(
                canvas = canvas,
                company = doc.company,
                badgeText = "DAY BOOK / ALL TRANSACTIONS",
                rightLine1 = "Period: ${doc.periodDisplay}",
                rightLine2 = "Generated: ${doc.generatedAt}",
                margin = MARGIN,
                pageWidth = PAGE_W.toFloat(),
                topY = 24f,
                compactSingleLineMeta = true
            )
            if (includeStripAndKpi) {
                val strip = RectF(MARGIN, y, PAGE_W - MARGIN, y + 20f)
                canvas.drawRoundRect(strip, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
                canvas.drawRoundRect(strip, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.75f))
                val kP = pal.textPaint(7.4f, pal.colInk, bold = true)
                val vP = pal.textPaint(7.4f, pal.colInkSub, bold = false)
                var fx = MARGIN + 8f
                val fy = strip.centerY() - (kP.descent() + kP.ascent()) / 2f
                doc.filterSummaryPairs.forEach { (k, v) ->
                    canvas.drawText("$k ", fx, fy, kP)
                    fx += kP.measureText("$k ")
                    canvas.drawText(v, fx, fy, vP)
                    fx += vP.measureText(v) + 12f
                }
                y = strip.bottom + 8f

                // 4-card top KPI strip
                val gap = 8f
                val cardW = (usableW - gap * 3f) / 4f
                val cardH = 36f
                doc.kpiCards.take(4).forEachIndexed { idx, card ->
                    val left = MARGIN + idx * (cardW + gap)
                    pal.drawLeftAlignedKpiCard(canvas, RectF(left, y, left + cardW, y + cardH), card, labelSize = 6.7f, valueSize = 11.2f)
                }
                y += cardH + 9f
            }
            return y
        }

        fun drawTableHeader(yTop: Float): Float {
            val rect = RectF(MARGIN, yTop, PAGE_W - MARGIN, yTop + 21f)
            canvas.drawRect(rect, pal.fillPaint(pal.colNavy))
            val ty = rect.centerY() - (headerL.descent() + headerL.ascent()) / 2f
            canvas.drawText(headers[0], colX[0] + 7f, ty, headerL)
            canvas.drawText(headers[1], (colX[1] + colX[2]) / 2f, ty, headerC)
            canvas.drawText(headers[2], colX[2] + 7f, ty, headerL)
            canvas.drawText(headers[3], colX[3] + 7f, ty, headerL)
            canvas.drawText(headers[4], colX[5] - 7f, ty, headerR)
            canvas.drawText(headers[5], colX[6] - 7f, ty, headerR)
            return rect.bottom
        }

        var y = drawTableHeader(drawTop(includeStripAndKpi = true))
        val rowH = 22f

        if (doc.rows.isEmpty()) {
            val rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 26f)
            canvas.drawRect(rect, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(8.2f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No day book entries recorded for this period.", rect.centerX(), rect.centerY() + 3f, ep)
            y = rect.bottom
        } else {
            doc.rows.forEachIndexed { idx, row ->
                if (y + rowH > PAGE_H - 54f) {
                    pal.drawFooter(canvas, doc.footerLeft, doc.footerRight, MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(drawTop(includeStripAndKpi = false))
                }
                val rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + rowH)
                if (idx % 2 == 1) canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
                canvas.drawLine(MARGIN, rect.bottom, PAGE_W - MARGIN, rect.bottom, pal.strokePaint(pal.colBorderLight, 0.65f))
                for (ci in colX.indices) {
                    canvas.drawLine(colX[ci], rect.top, colX[ci], rect.bottom, pal.strokePaint(pal.colBorderLight, 0.55f))
                }

                val cy = rect.centerY()
                val ty = cy - (cellP.descent() + cellP.ascent()) / 2f
                canvas.drawText(row.dateIso, colX[0] + 7f, ty, cellP)

                val (pBg, pFg, pBd) = when (row.typeBadge.uppercase(Locale.US)) {
                    "SALE" -> Triple(pal.colEmeraldBg, pal.colEmeraldText, pal.colEmeraldBorder)
                    "PURCHASE" -> Triple(pal.colSkyBg, pal.colSkyText, pal.colSkyBorder)
                    "PAYMENT-IN", "INCOME" -> Triple(pal.colEmeraldBg, pal.colEmeraldText, pal.colEmeraldBorder)
                    "PAYMENT-OUT", "EXPENSE" -> Triple(pal.colAmberBg, pal.colAmberText, pal.colAmberBorder)
                    else -> Triple(pal.colRoseBg, pal.colRoseDark, pal.colRoseBorder)
                }
                pal.drawStatusPill(canvas, row.typeBadge, (colX[1] + colX[2]) / 2f, cy, pBg, pFg, pBd, fontSize = 6.8f)

                canvas.drawText(pal.ellipsize(row.refNo, cellBoldP, colX[3] - colX[2] - 12f), colX[2] + 7f, ty, cellBoldP)
                canvas.drawText(pal.ellipsize(row.partyName, cellP, colX[4] - colX[3] - 12f), colX[3] + 7f, ty, cellP)

                canvas.drawText(
                    TransactionReportPdfBuilder.formatNumberPlain(row.debit),
                    colX[5] - 7f,
                    ty,
                    if (row.debit > 0.004) numBoldR else numMutedR
                )
                canvas.drawText(
                    TransactionReportPdfBuilder.formatNumberPlain(row.credit),
                    colX[6] - 7f,
                    ty,
                    if (row.credit > 0.004) numBoldR else numMutedR
                )
                y = rect.bottom
            }
        }

        // GRAND TOTAL row
        val totRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 23f)
        canvas.drawRect(totRect, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawLine(MARGIN, totRect.top, PAGE_W - MARGIN, totRect.top, pal.strokePaint(pal.colNavyDark, 1.3f))
        canvas.drawLine(MARGIN, totRect.bottom, PAGE_W - MARGIN, totRect.bottom, pal.strokePaint(pal.colNavyDark, 1.3f))
        val ty = totRect.centerY() - (cellBoldP.descent() + cellBoldP.ascent()) / 2f
        val entryWord = if (doc.totalEntries == 1) "Entry" else "Entries"
        val partyWord = if (doc.distinctParties == 1) "Party" else "Parties"
        canvas.drawText("GRAND TOTAL", colX[0] + 7f, ty, cellBoldP)
        canvas.drawText("${doc.totalEntries} $entryWord", (colX[1] + colX[2]) / 2f, ty, pal.textPaint(8.1f, pal.colInk, bold = true, align = Paint.Align.CENTER))
        canvas.drawText("-", colX[2] + 7f, ty, cellBoldP)
        canvas.drawText("${doc.distinctParties} $partyWord", colX[3] + 7f, ty, cellBoldP)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalDebit), colX[5] - 7f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalCredit), colX[6] - 7f, ty, numBoldR)

        pal.drawFooter(canvas, doc.footerLeft, doc.footerRight, MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
        pdf.finishPage(page)
    }

    // =========================================================================
    // 3. BILL WISE PROFIT REPORT — A4 LANDSCAPE
    // =========================================================================

    fun renderBillWiseProfit(doc: BillWiseProfitReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PAGE_W - MARGIN * 2f
        val colWeights = floatArrayOf(0.032f, 0.084f, 0.095f, 0.258f, 0.088f, 0.105f, 0.102f, 0.092f, 0.072f, 0.072f)
        val colX = FloatArray(colWeights.size + 1)
        colX[0] = MARGIN
        for (i in colWeights.indices) colX[i + 1] = colX[i] + usableW * colWeights[i]

        val headers = listOf("#", "DATE", "INVOICE NO", "CUSTOMER NAME", "PAYMENT TYPE", "TAXABLE SALES (₹)", "COST OF GOODS (₹)", "PROFIT (₹)", "MARGIN (%)", "STATUS")
        val headerL = pal.textPaint(7.1f, pal.colWhite, bold = true, letterSpace = 0.028f)
        val headerC = pal.textPaint(7.1f, pal.colWhite, bold = true, align = Paint.Align.CENTER, letterSpace = 0.028f)
        val headerR = pal.textPaint(7.1f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
        val cellP = pal.textPaint(7.8f, pal.colInk)
        val cellBoldP = pal.textPaint(7.9f, pal.colInk, bold = true)
        val subP = pal.textPaint(6.8f, pal.colMuted)
        val numR = pal.textPaint(7.9f, pal.colInk, align = Paint.Align.RIGHT)
        val numBoldR = pal.textPaint(8.0f, pal.colInk, bold = true, align = Paint.Align.RIGHT)

        val rowH = 28f
        val firstPageRowsCap = ((PAGE_H - 265f) / rowH).toInt().coerceAtLeast(1)
        val nextPageRowsCap = ((PAGE_H - 155f) / rowH).toInt().coerceAtLeast(1)
        val totalPages = if (doc.rows.size <= firstPageRowsCap) {
            1
        } else {
            1 + ((doc.rows.size - firstPageRowsCap + nextPageRowsCap - 1) / nextPageRowsCap)
        }

        val pageChunks = mutableListOf<List<BillWiseProfitPdfRow>>()
        if (doc.rows.isEmpty()) {
            pageChunks += emptyList<BillWiseProfitPdfRow>()
        } else {
            var idx = 0
            pageChunks += doc.rows.subList(0, minOf(firstPageRowsCap, doc.rows.size))
            idx = minOf(firstPageRowsCap, doc.rows.size)
            while (idx < doc.rows.size) {
                val end = minOf(idx + nextPageRowsCap, doc.rows.size)
                pageChunks += doc.rows.subList(idx, end)
                idx = end
            }
        }

        pageChunks.forEachIndexed { pageIdx, chunk ->
            val pageNum = pageIdx + 1
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            val canvas = page.canvas

            var y = pal.drawCompanyMasthead(
                canvas = canvas,
                company = doc.company,
                badgeText = "BILL WISE PROFIT REPORT",
                rightLine1 = "Period: ${doc.periodStartIso} to ${doc.periodEndIso}",
                rightLine2 = "Generated: ${doc.generatedAt}",
                margin = MARGIN,
                pageWidth = PAGE_W.toFloat(),
                topY = 24f,
                compactSingleLineMeta = false
            )

            if (pageIdx == 0) {
                val gap = 7f
                val cardW = (usableW - gap * 3f) / 4f
                val cardH = 34f
                doc.kpiRow1.take(4).forEachIndexed { i, card ->
                    val left = MARGIN + i * (cardW + gap)
                    pal.drawCenteredKpiCard(canvas, RectF(left, y, left + cardW, y + cardH), card, labelSize = 6.4f, valueSize = 9.8f)
                }
                y += cardH + 6f
                doc.kpiRow2.take(4).forEachIndexed { i, card ->
                    val left = MARGIN + i * (cardW + gap)
                    pal.drawCenteredKpiCard(canvas, RectF(left, y, left + cardW, y + cardH), card, labelSize = 6.4f, valueSize = 9.8f)
                }
                y += cardH + 7f

                // Filter Period / Matching Invoices strip
                val strip = RectF(MARGIN, y, PAGE_W - MARGIN, y + 19f)
                canvas.drawRoundRect(strip, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
                canvas.drawRoundRect(strip, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.7f))
                val fl = pal.textPaint(7.5f, pal.colMuted)
                val fb = pal.textPaint(7.5f, pal.colInk, bold = true)
                val sty = strip.centerY() - (fl.descent() + fl.ascent()) / 2f
                val pfx = "Filter Period: "
                canvas.drawText(pfx, strip.left + 8f, sty, fl)
                canvas.drawText(doc.filterPeriodLabel, strip.left + 8f + fl.measureText(pfx), sty, fb)
                val cntP = pal.textPaint(7.5f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
                val cntStr = "${doc.rows.size}"
                val cntW = cntP.measureText(cntStr)
                canvas.drawText(cntStr, strip.right - 8f, sty, cntP)
                canvas.drawText("Matching Invoices: ", strip.right - 8f - cntW, sty, pal.textPaint(7.5f, pal.colMuted, align = Paint.Align.RIGHT))
                y = strip.bottom + 7f
            }

            // Table Header
            val thH = 26f
            val thRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + thH)
            canvas.drawRect(thRect, pal.fillPaint(pal.colNavy))
            for (i in headers.indices) {
                val cellW = colX[i + 1] - colX[i] - 8f
                when {
                    i == 0 || i == 9 -> {
                        val ty = thRect.centerY() - (headerC.descent() + headerC.ascent()) / 2f
                        canvas.drawText(headers[i], (colX[i] + colX[i + 1]) / 2f, ty, headerC)
                    }
                    i in 5..8 -> {
                        val lines = pal.wrapLines(headers[i], headerR, cellW, maxLines = 2)
                        val baseY = if (lines.size == 1) thRect.centerY() - (headerR.descent() + headerR.ascent()) / 2f else thRect.top + 10.5f
                        lines.forEachIndexed { li, l -> canvas.drawText(l, colX[i + 1] - 5f, baseY + li * 8.8f, headerR) }
                    }
                    else -> {
                        val ty = thRect.centerY() - (headerL.descent() + headerL.ascent()) / 2f
                        canvas.drawText(pal.ellipsize(headers[i], headerL, cellW), colX[i] + 5f, ty, headerL)
                    }
                }
            }
            y = thRect.bottom

            if (chunk.isEmpty()) {
                val er = RectF(MARGIN, y, PAGE_W - MARGIN, y + 26f)
                canvas.drawRect(er, pal.strokePaint(pal.colBorderLight, 0.7f))
                canvas.drawText("No bills match the current period.", er.centerX(), er.centerY() + 3f, pal.textPaint(8.0f, pal.colMuted, align = Paint.Align.CENTER))
                y = er.bottom
            } else {
                chunk.forEachIndexed { rIdx, row ->
                    val rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + rowH)
                    if (rIdx % 2 == 1) canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
                    canvas.drawLine(MARGIN, rect.bottom, PAGE_W - MARGIN, rect.bottom, pal.strokePaint(pal.colBorderLight, 0.65f))
                    for (ci in colX.indices) {
                        canvas.drawLine(colX[ci], rect.top, colX[ci], rect.bottom, pal.strokePaint(pal.colBorderLight, 0.55f))
                    }
                    val cy = rect.centerY()
                    val ty = cy - (cellP.descent() + cellP.ascent()) / 2f

                    canvas.drawText("${row.index}", (colX[0] + colX[1]) / 2f, ty, pal.textPaint(7.8f, pal.colInk, align = Paint.Align.CENTER))
                    canvas.drawText(row.dateIso, colX[1] + 5f, ty, cellP)
                    canvas.drawText(
                        pal.ellipsize(row.invoiceNo, cellBoldP, colX[3] - colX[2] - 8f),
                        colX[2] + 5f,
                        ty,
                        pal.textPaint(7.9f, pal.colSkyText, bold = true)
                    )
                    canvas.drawText(pal.ellipsize(row.customerName, cellBoldP, colX[4] - colX[3] - 10f), colX[3] + 5f, rect.top + 11.5f, cellBoldP)
                    canvas.drawText(pal.ellipsize(row.gstinLabel, subP, colX[4] - colX[3] - 10f), colX[3] + 5f, rect.top + 21.5f, subP)
                    canvas.drawText(pal.ellipsize(row.paymentType, cellP, colX[5] - colX[4] - 8f), colX[4] + 5f, ty, cellP)

                    canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.taxableSales), colX[6] - 5f, ty, numR)
                    canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.costOfGoods), colX[7] - 5f, ty, numR)
                    val profColor = if (row.profit < 0.0) pal.colRoseText else pal.colSkyText
                    canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.profit), colX[8] - 5f, ty, pal.textPaint(7.9f, profColor, bold = true, align = Paint.Align.RIGHT))
                    canvas.drawText(String.format(Locale.US, "%.2f%%", row.marginPct), colX[9] - 5f, ty, numBoldR)

                    val (stBg, stFg) = when (row.status) {
                        "PAID" -> pal.colEmeraldBg to pal.colEmeraldText
                        "PARTIAL" -> pal.colAmberBg to pal.colAmberText
                        else -> pal.colRoseBg to pal.colRoseDark
                    }
                    pal.drawStatusPill(canvas, row.status, (colX[9] + colX[10]) / 2f, cy, stBg, stFg, fontSize = 6.7f)
                    y = rect.bottom
                }
            }

            if (pageIdx == pageChunks.lastIndex) {
                val totRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f)
                canvas.drawRect(totRect, pal.fillPaint(pal.colSurfaceSoft))
                canvas.drawLine(MARGIN, totRect.top, PAGE_W - MARGIN, totRect.top, pal.strokePaint(pal.colNavyDark, 1.3f))
                canvas.drawLine(MARGIN, totRect.bottom, PAGE_W - MARGIN, totRect.bottom, pal.strokePaint(pal.colNavyDark, 1.3f))
                val ty = totRect.centerY() - (numBoldR.descent() + numBoldR.ascent()) / 2f
                val invWord = if (doc.rows.size == 1) "Invoices" else "Invoices"
                canvas.drawText("TOTAL (${doc.rows.size} $invWord)", colX[5] - 6f, ty, numBoldR)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalTaxableSales), colX[6] - 5f, ty, numBoldR)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalCostOfGoods), colX[7] - 5f, ty, numBoldR)
                val profCol = if (doc.totalProfit < 0.0) pal.colRoseText else pal.colSkyText
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalProfit), colX[8] - 5f, ty, pal.textPaint(8.0f, profCol, bold = true, align = Paint.Align.RIGHT))
                canvas.drawText(String.format(Locale.US, "%.2f%%", doc.avgMarginPct), colX[9] - 5f, ty, numBoldR)
                canvas.drawText("-", (colX[9] + colX[10]) / 2f, ty, pal.textPaint(8.0f, pal.colInk, bold = true, align = Paint.Align.CENTER))
            }

            pal.drawFooter(canvas, doc.footerLeft, "Page $pageNum of $totalPages • System Generated Report", MARGIN, PAGE_W.toFloat(), PAGE_H.toFloat())
            pdf.finishPage(page)
        }
    }

    // =========================================================================
    // 4. GENERIC WINDOWS-STYLED REPORT (CASH FLOW, TRIAL BALANCE, PARTY REPORTS)
    // =========================================================================

    fun renderGenericStyled(doc: GenericWindowsReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val pW = if (doc.isLandscape) 842 else 595
        val pH = if (doc.isLandscape) 595 else 842
        val usableW = pW - MARGIN * 2f
        val colCount = doc.headers.size.coerceAtLeast(1)
        val colW = usableW / colCount

        val headerP = pal.textPaint(7.4f, pal.colWhite, bold = true, letterSpace = 0.028f)
        val cellP = pal.textPaint(7.8f, pal.colInk)
        val boldP = pal.textPaint(7.9f, pal.colInk, bold = true)

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pW, pH, pageNum).create())
        var canvas = page.canvas

        fun drawTop(includeKpi: Boolean): Float {
            var y = pal.drawCompanyMasthead(
                canvas = canvas,
                company = doc.company,
                badgeText = doc.badgeTitle,
                rightLine1 = doc.periodLabel,
                rightLine2 = "Generated: ${doc.generatedAt}",
                margin = MARGIN,
                pageWidth = pW.toFloat(),
                topY = 24f,
                compactSingleLineMeta = doc.isLandscape
            )
            if (includeKpi && doc.kpiCards.isNotEmpty()) {
                val perRow = if (doc.isLandscape) minOf(4, doc.kpiCards.size) else minOf(2, doc.kpiCards.size)
                val gap = 7f
                val cardW = (usableW - gap * (perRow - 1)) / perRow
                val cardH = 34f
                doc.kpiCards.chunked(perRow).forEach { rowCards ->
                    rowCards.forEachIndexed { idx, card ->
                        val left = MARGIN + idx * (cardW + gap)
                        pal.drawLeftAlignedKpiCard(canvas, RectF(left, y, left + cardW, y + cardH), card, labelSize = 6.5f, valueSize = 10.2f)
                    }
                    y += cardH + 6f
                }
                y += 4f
            }
            return y
        }

        fun drawHeaderRow(yTop: Float): Float {
            val rect = RectF(MARGIN, yTop, pW - MARGIN, yTop + 21f)
            canvas.drawRect(rect, pal.fillPaint(pal.colNavy))
            val ty = rect.centerY() - (headerP.descent() + headerP.ascent()) / 2f
            doc.headers.forEachIndexed { i, h ->
                canvas.drawText(pal.ellipsize(h.uppercase(Locale.US), headerP, colW - 10f), MARGIN + i * colW + 5f, ty, headerP)
            }
            return rect.bottom
        }

        var y = drawHeaderRow(drawTop(includeKpi = true))
        val rowH = 20f

        if (doc.rows.isEmpty()) {
            val er = RectF(MARGIN, y, pW - MARGIN, y + 24f)
            canvas.drawRect(er, pal.strokePaint(pal.colBorderLight, 0.7f))
            canvas.drawText("No records match the current filters.", er.centerX(), er.centerY() + 3f, pal.textPaint(8.0f, pal.colMuted, align = Paint.Align.CENTER))
        } else {
            doc.rows.forEachIndexed { idx, row ->
                if (y + rowH > pH - 46f) {
                    pal.drawFooter(canvas, doc.footerLeft, "Page $pageNum • ${doc.footerRight}", MARGIN, pW.toFloat(), pH.toFloat())
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pW, pH, pageNum).create())
                    canvas = page.canvas
                    y = drawHeaderRow(drawTop(includeKpi = false))
                }
                val isTotal = row.firstOrNull()?.uppercase(Locale.US)?.let {
                    it.contains("TOTAL") || it.contains("CLOSING") || it.contains("NET ")
                } == true
                val rect = RectF(MARGIN, y, pW - MARGIN, y + rowH)
                if (isTotal) {
                    canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceAlt))
                } else if (idx % 2 == 1) {
                    canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
                }
                canvas.drawLine(MARGIN, rect.bottom, pW - MARGIN, rect.bottom, pal.strokePaint(pal.colBorderLight, 0.65f))
                val pUse = if (isTotal) boldP else cellP
                val ty = rect.centerY() - (pUse.descent() + pUse.ascent()) / 2f
                row.take(colCount).forEachIndexed { ci, cell ->
                    canvas.drawText(pal.ellipsize(cell, pUse, colW - 10f), MARGIN + ci * colW + 5f, ty, pUse)
                }
                y = rect.bottom
            }
        }

        pal.drawFooter(canvas, doc.footerLeft, "Page $pageNum • ${doc.footerRight}", MARGIN, pW.toFloat(), pH.toFloat())
        pdf.finishPage(page)
    }
}
