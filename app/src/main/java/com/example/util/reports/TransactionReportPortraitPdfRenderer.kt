package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import kotlin.math.abs

internal object TransactionReportPortraitPdfRenderer {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 28f

    // =========================================================================
    // 1. PROFIT & LOSS STATEMENT — A4 PORTRAIT (MULTI-PAGE)
    // =========================================================================

    fun renderProfitAndLoss(doc: ProfitAndLossReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PAGE_W - MARGIN * 2f
        val rightX = PAGE_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = 30f

        fun newPage(): Float {
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            return 28f
        }

        // --- Page 1 Header (BX monogram + Company Masthead | Dark Navy Badge + Subtitle) ---
        val leftMaxW = usableW - 138f
        val monoPaint = pal.textPaint(8.5f, pal.colInk, bold = false)
        val compPaint = pal.textPaint(9.2f, pal.colInk, bold = false)
        val metaBold = pal.textPaint(7.6f, pal.colInk, bold = true)
        val metaReg = pal.textPaint(7.6f, pal.colInkSub, bold = false)

        canvas.drawText(doc.company.monogram, MARGIN, y + 8f, monoPaint)
        canvas.drawText(pal.ellipsize(doc.company.name, compPaint, leftMaxW), MARGIN, y + 20f, compPaint)

        // Build wrapped GSTIN / Address / Phone / Email metadata lines
        val metaLine = buildList {
            if (doc.company.gstin.isNotBlank()) add("GSTIN: ${doc.company.gstin}")
            if (doc.company.address.isNotBlank()) add("Address: ${doc.company.address}")
            if (doc.company.phone.isNotBlank()) add("Phone: ${doc.company.phone}")
            if (doc.company.email.isNotBlank()) add("Email: ${doc.company.email}")
        }.joinToString("  ")
        val metaLines = pal.wrapLines(metaLine, metaReg, leftMaxW, maxLines = 2)
        metaLines.forEachIndexed { i, line ->
            canvas.drawText(line, MARGIN, y + 32f + i * 11f, metaReg)
        }

        // Right-hand dark navy badge ("PROFIT & LOSS\nSTATEMENT") + bold title + subtitle
        val badgeW = 122f
        val badgeH = 26f
        val badgeRect = RectF(rightX - badgeW, y, rightX, y + badgeH)
        canvas.drawRoundRect(badgeRect, 3.5f, 3.5f, pal.fillPaint(pal.colNavy))
        val badgeP = pal.textPaint(7.8f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
        canvas.drawText("PROFIT & LOSS", badgeRect.right - 8f, badgeRect.top + 11f, badgeP)
        canvas.drawText("STATEMENT", badgeRect.right - 8f, badgeRect.top + 21f, badgeP)

        val titleRightP = pal.textPaint(12.2f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
        canvas.drawText("Profit & Loss", rightX, badgeRect.bottom + 15f, titleRightP)
        canvas.drawText("Statement", rightX, badgeRect.bottom + 30f, titleRightP)
        val subRightP = pal.textPaint(7.2f, pal.colMuted, align = Paint.Align.RIGHT)
        canvas.drawText("Simple Professional Format — A4", rightX, badgeRect.bottom + 42f, subRightP)
        canvas.drawText("Portrait", rightX, badgeRect.bottom + 51.5f, subRightP)

        y = badgeRect.bottom + 60f
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colNavyDark, 1.4f))
        y += 10f

        // --- STATEMENT DETAILS box ---
        val detailsRect = RectF(MARGIN, y, rightX, y + 32f)
        canvas.drawRoundRect(detailsRect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(detailsRect, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.75f))
        val detLeftLines = pal.wrapLines(
            "STATEMENT DETAILS  |  ${doc.fyLabel} (${doc.periodStartIso} – ${doc.periodEndIso}) • Period: ${doc.periodPreset} (${doc.periodStartIso} to ${doc.periodEndIso})",
            metaReg,
            usableW * 0.62f,
            maxLines = 2
        )
        detLeftLines.forEachIndexed { idx, l ->
            canvas.drawText(l, detailsRect.left + 8f, detailsRect.top + 13f + idx * 10.5f, if (idx == 0) metaBold else metaReg)
        }
        val detRightLines = pal.wrapLines(
            "Generated: ${doc.generatedAt} • Live Financial Statement",
            metaReg,
            usableW * 0.33f,
            maxLines = 2
        )
        detRightLines.forEachIndexed { idx, l ->
            canvas.drawText(l, detailsRect.left + usableW * 0.65f, detailsRect.top + 13f + idx * 10.5f, metaReg)
        }
        y = detailsRect.bottom + 14f

        // --- KEY FINANCIAL RESULTS ---
        val kfrPaint = pal.textPaint(8.6f, pal.colInk, bold = true, letterSpace = 0.028f)
        canvas.drawText("KEY FINANCIAL RESULTS", MARGIN, y, kfrPaint)
        y += 6f
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colNavyDark, 1.4f))
        y += 14f
        canvas.drawText("PROFITS AND LOSSES SUMMARY", MARGIN, y, kfrPaint)
        y += 6f
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colNavyDark, 1.4f))
        y += 9f

        // 2x4 Color Top-Accented KPI Cards
        val gap = 7f
        val cardW = (usableW - gap * 3f) / 4f
        val cardH = 44f
        val row1Accents = listOf(pal.colEmeraldText, pal.colBorder, pal.colBorder, pal.colBorder)
        doc.kpiRow1.take(4).forEachIndexed { i, card ->
            val left = MARGIN + i * (cardW + gap)
            pal.drawLeftAlignedKpiCard(
                canvas = canvas,
                rect = RectF(left, y, left + cardW, y + cardH),
                card = card,
                topAccentColor = if (i == 0) row1Accents[0] else null,
                labelSize = 6.5f,
                valueSize = 10.5f
            )
        }
        y += cardH + 7f
        val row2Accents = listOf(pal.colPurpleText, pal.colNavyDark, pal.colBorder, pal.colSkyText)
        doc.kpiRow2.take(4).forEachIndexed { i, card ->
            val left = MARGIN + i * (cardW + gap)
            pal.drawLeftAlignedKpiCard(
                canvas = canvas,
                rect = RectF(left, y, left + cardW, y + cardH),
                card = card,
                topAccentColor = if (i != 2) row2Accents[i] else null,
                labelSize = 6.5f,
                valueSize = 10.5f
            )
        }
        y += cardH + 10f

        // --- Render all 6 Boxed P&L Sections ---
        val col2Right = rightX - 96f
        val col3Right = rightX - 8f
        val colHeadL = pal.textPaint(7.6f, pal.colInkSub, bold = true, letterSpace = 0.028f)
        val colHeadR = pal.textPaint(7.6f, pal.colInkSub, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)

        fun drawSectionColumnHeader(sec: PnlStatementSection, yTop: Float): Float {
            val h = 21f
            val r = RectF(MARGIN, yTop, rightX, yTop + h)
            canvas.drawRect(r, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawRect(r, pal.strokePaint(pal.colBorder, 0.75f))
            val ty = r.centerY() - (colHeadL.descent() + colHeadL.ascent()) / 2f
            canvas.drawText("PARTICULARS", r.left + 9f, ty, colHeadL)
            canvas.drawText(sec.col2Header, col2Right, ty, colHeadR)
            canvas.drawText(sec.col3Header, col3Right, ty, colHeadR)
            return r.bottom
        }

        fun drawSectionBanner(sec: PnlStatementSection, yTop: Float): Float {
            val h = 20f
            val r = RectF(MARGIN, yTop, rightX, yTop + h)
            val (bg, fg) = when (sec.headerTone) {
                ReportKpiTone.EMERALD -> pal.colEmeraldBg to pal.colEmeraldText
                ReportKpiTone.ROSE -> pal.colRoseBg to pal.colRoseDark
                ReportKpiTone.SKY -> pal.colSkyBg to pal.colSkyText
                ReportKpiTone.AMBER -> pal.colAmberBg to pal.colAmberText
                else -> pal.colSurfaceSoft to pal.colInk
            }
            canvas.drawRect(r, pal.fillPaint(bg))
            canvas.drawLine(MARGIN, r.top, MARGIN, r.bottom, pal.strokePaint(pal.colBorder, 0.75f))
            canvas.drawLine(rightX, r.top, rightX, r.bottom, pal.strokePaint(pal.colBorder, 0.75f))
            canvas.drawLine(MARGIN, r.bottom, rightX, r.bottom, pal.strokePaint(pal.colBorderLight, 0.7f))
            val p = pal.textPaint(8.0f, fg, bold = true, letterSpace = 0.028f)
            val ty = r.centerY() - (p.descent() + p.ascent()) / 2f
            canvas.drawText(sec.title, r.left + 9f, ty, p)
            return r.bottom
        }

        val rowH = 21.5f
        doc.sections.forEach { sec ->
            // Ensure at least header + banner + 2 rows fit on current page
            if (y + 21f + 20f + rowH * 2f > PAGE_H - 44f) {
                y = newPage()
            }
            y = drawSectionColumnHeader(sec, y)
            y = drawSectionBanner(sec, y)

            sec.rows.forEachIndexed { rIdx, row ->
                if (y + rowH > PAGE_H - 44f) {
                    // Close bottom border of current box segment
                    canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorder, 0.75f))
                    y = newPage()
                    y = drawSectionColumnHeader(sec, y)
                }
                val r = RectF(MARGIN, y, rightX, y + rowH)
                val rowBg = when (row.style) {
                    PnlRowStyle.GOLD_HIGHLIGHT -> pal.colGoldRowBg
                    PnlRowStyle.MINT_HIGHLIGHT -> pal.colMintRowBg
                    PnlRowStyle.PURPLE_HIGHLIGHT -> pal.colPurpleBg
                    else -> pal.colWhite
                }
                canvas.drawRect(r, pal.fillPaint(rowBg))
                canvas.drawLine(MARGIN, r.top, MARGIN, r.bottom, pal.strokePaint(pal.colBorder, 0.75f))
                canvas.drawLine(rightX, r.top, rightX, r.bottom, pal.strokePaint(pal.colBorder, 0.75f))
                val isLastRow = rIdx == sec.rows.lastIndex
                canvas.drawLine(MARGIN, r.bottom, rightX, r.bottom, pal.strokePaint(if (isLastRow) pal.colBorder else pal.colBorderLight, if (isLastRow) 0.8f else 0.6f))

                val isBold = row.style in setOf(
                    PnlRowStyle.BOLD_TOTAL,
                    PnlRowStyle.BOLD_GREEN,
                    PnlRowStyle.GOLD_HIGHLIGHT,
                    PnlRowStyle.MINT_HIGHLIGHT,
                    PnlRowStyle.PURPLE_HIGHLIGHT
                )
                val labelColor = when (row.style) {
                    PnlRowStyle.PURPLE_HIGHLIGHT -> pal.colPurpleText
                    else -> if (isBold) pal.colInk else pal.colInkSub
                }
                val valColor = when (row.style) {
                    PnlRowStyle.BOLD_GREEN, PnlRowStyle.GREEN_TEXT -> pal.colEmeraldText
                    PnlRowStyle.MUTED_ZERO_RED, PnlRowStyle.RED_TEXT -> pal.colRoseText
                    PnlRowStyle.MINT_HIGHLIGHT -> if (row.col2Text.contains("-")) pal.colRoseText else pal.colEmeraldText
                    PnlRowStyle.PURPLE_HIGHLIGHT -> if (row.col2Text.contains("-")) pal.colRoseText else pal.colPurpleText
                    else -> pal.colInk
                }
                val indent = if (isBold) 9f else 18f
                val lp = pal.textPaint(if (isBold) 8.2f else 7.9f, labelColor, bold = isBold)
                val vp = pal.textPaint(if (isBold) 8.2f else 7.9f, valColor, bold = isBold, mono = true, align = Paint.Align.RIGHT)
                val pctCol = when {
                    row.style == PnlRowStyle.BOLD_GREEN -> pal.colEmeraldText
                    row.style == PnlRowStyle.MINT_HIGHLIGHT -> valColor
                    row.style == PnlRowStyle.PURPLE_HIGHLIGHT -> valColor
                    row.style == PnlRowStyle.MUTED_ZERO_RED || row.style == PnlRowStyle.RED_TEXT -> pal.colRoseText
                    row.style == PnlRowStyle.GREEN_TEXT -> pal.colEmeraldText
                    else -> pal.colInkSub
                }
                val pp = pal.textPaint(if (isBold) 8.1f else 7.8f, pctCol, bold = isBold, mono = true, align = Paint.Align.RIGHT)
                val ty = r.centerY() - (lp.descent() + lp.ascent()) / 2f

                canvas.drawText(pal.ellipsize(row.particulars, lp, col2Right - (MARGIN + indent) - 65f), MARGIN + indent, ty, lp)
                canvas.drawText(row.col2Text, col2Right, ty, vp)
                canvas.drawText(row.col3Text, col3Right, ty, pp)
                y = r.bottom
            }
            y += 10f
        }

        // Authoritative footer at bottom of final page
        if (y > PAGE_H - 36f) {
            y = newPage()
        }
        canvas.drawLine(MARGIN, y + 2f, rightX, y + 2f, pal.strokePaint(pal.colBorderLight, 0.8f))
        val footL = pal.textPaint(7.2f, pal.colMuted)
        val footR = pal.textPaint(7.2f, pal.colMuted, align = Paint.Align.RIGHT)
        canvas.drawText(pal.ellipsize(doc.footerLeft, footL, usableW * 0.56f), MARGIN, y + 14f, footL)
        canvas.drawText(doc.footerRight, rightX, y + 14f, footR)

        pdf.finishPage(page)
    }

    // =========================================================================
    // 2. BALANCE SHEET STATEMENT — A4 PORTRAIT (T-FORMAT + SCHEDULES A & B)
    // =========================================================================

    fun renderBalanceSheet(doc: BalanceSheetReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PAGE_W - MARGIN * 2f
        val rightX = PAGE_W - MARGIN

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val canvas = page.canvas

        // --- Masthead ---
        var y = 26f
        val namePaint = pal.textPaint(14.5f, pal.colNavyDark, bold = true, letterSpace = 0.02f)
        val metaPaint = pal.textPaint(7.2f, pal.colInkSub)
        val rightMetaPaint = pal.textPaint(7.4f, pal.colInkSub, align = Paint.Align.RIGHT)

        val pillRect = pal.drawDarkPillBadge(canvas, "BALANCE SHEET STATEMENT", rightX, y, height = 19f, fontSize = 8.4f)
        canvas.drawText(pal.ellipsize(doc.company.name, namePaint, pillRect.left - MARGIN - 12f), MARGIN, y + 14f, namePaint)

        val metaParts = buildList {
            if (doc.company.gstin.isNotBlank()) add("GSTIN: ${doc.company.gstin}")
            if (doc.company.address.isNotBlank()) add(doc.company.address)
            if (doc.company.phone.isNotBlank()) add("Tel: ${doc.company.phone}")
        }
        canvas.drawText(pal.ellipsize(metaParts.joinToString(" • "), metaPaint, usableW - 130f), MARGIN, y + 27f, metaPaint)
        canvas.drawText("As of: ${doc.asOfDateIso}", rightX, y + 28f, pal.textPaint(7.5f, pal.colInk, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("Generated: ${doc.generatedAt}", rightX, y + 38f, rightMetaPaint)

        y += 45f
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colNavyDark, 1.3f))
        y += 10f

        // --- 4-card top KPI strip ---
        val gap = 7f
        val cardW = (usableW - gap * 3f) / 4f
        val cardH = 38f
        doc.kpiCards.take(4).forEachIndexed { idx, card ->
            val left = MARGIN + idx * (cardW + gap)
            pal.drawLeftAlignedKpiCard(canvas, RectF(left, y, left + cardW, y + cardH), card, labelSize = 6.2f, valueSize = 9.8f)
        }
        y += cardH + 9f

        // --- Reconciliation Audit Banner ---
        val hasVariance = abs(doc.varianceAmount) >= 0.01
        val bannerRect = RectF(MARGIN, y, rightX, y + 22f)
        val bannerBg = if (hasVariance) pal.colRoseBg else pal.colEmeraldBg
        val bannerBorder = if (hasVariance) pal.colRoseBorder else pal.colEmeraldBorder
        val bannerFg = if (hasVariance) pal.colRoseDark else pal.colEmeraldText
        canvas.drawRoundRect(bannerRect, 3.5f, 3.5f, pal.fillPaint(bannerBg))
        canvas.drawRoundRect(bannerRect, 3.5f, 3.5f, pal.strokePaint(bannerBorder, 0.8f))

        val bBold = pal.textPaint(7.4f, bannerFg, bold = true)
        val bReg = pal.textPaint(7.4f, bannerFg, bold = false)
        val bRight = pal.textPaint(7.5f, bannerFg, bold = true, align = Paint.Align.RIGHT)
        val bty = bannerRect.centerY() - (bBold.descent() + bBold.ascent()) / 2f

        val lead = "Reconciliation Audit: "
        canvas.drawText(lead, bannerRect.left + 8f, bty, bBold)
        val leadW = bBold.measureText(lead)
        val bodyMsg = if (hasVariance) {
            "Note: Variance detected between assets and claims of ${TransactionReportPdfBuilder.formatRsTight(abs(doc.varianceAmount))}"
        } else {
            "Double-Entry Tallied: Total Assets equal Total Liabilities & Equity."
        }
        canvas.drawText(pal.ellipsize(bodyMsg, bReg, bannerRect.width() - leadW - 115f), bannerRect.left + 8f + leadW, bty, bReg)
        val varLabel = "Variance: ${TransactionReportPdfBuilder.formatRsTight(doc.varianceAmount)}"
        canvas.drawText(varLabel, bannerRect.right - 8f, bty, bRight)
        y = bannerRect.bottom + 11f

        // --- Side-by-Side Classic T-Format Cards (Liabilities & Equity | Assets) ---
        val colGap = 12f
        val halfW = (usableW - colGap) / 2f
        val leftX = MARGIN
        val rightColX = MARGIN + halfW + colGap

        fun measureColumnHeight(items: List<BalanceSheetLineItem>): Float {
            var h = 23f // dark navy header
            items.forEach { item ->
                h += 31f // title + subtitle + spacing
                if (item.subItems.isNotEmpty()) {
                    h += 6f + item.subItems.take(8).size * 12.5f
                }
                h += 7f
            }
            h += 30f // thick divider + TOTAL bar
            return h.coerceAtLeast(155f)
        }

        val tCardH = maxOf(measureColumnHeight(doc.liabilitiesItems), measureColumnHeight(doc.assetItems))
        val leftCardRect = RectF(leftX, y, leftX + halfW, y + tCardH)
        val rightCardRect = RectF(rightColX, y, rightColX + halfW, y + tCardH)

        fun drawTColumnCard(
            rect: RectF,
            headerLeft: String,
            items: List<BalanceSheetLineItem>,
            totalLabel: String,
            totalAmount: Double
        ) {
            canvas.drawRoundRect(rect, 4f, 4f, pal.fillPaint(pal.colWhite))
            canvas.drawRoundRect(rect, 4f, 4f, pal.strokePaint(pal.colBorder, 0.8f))

            val hdrRect = RectF(rect.left, rect.top, rect.right, rect.top + 22f)
            canvas.drawRect(hdrRect, pal.fillPaint(pal.colNavy))
            val hL = pal.textPaint(7.8f, pal.colWhite, bold = true, letterSpace = 0.028f)
            val hR = pal.textPaint(7.8f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val hty = hdrRect.centerY() - (hL.descent() + hL.ascent()) / 2f
            canvas.drawText(headerLeft, hdrRect.left + 8f, hty, hL)
            canvas.drawText("AMOUNT (₹)", hdrRect.right - 8f, hty, hR)

            val titleP = pal.textPaint(8.4f, pal.colInk, bold = true)
            val subP = pal.textPaint(6.8f, pal.colMuted)
            val amtP = pal.textPaint(8.4f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val subItemP = pal.textPaint(7.2f, pal.colInkSub)
            val subAmtP = pal.textPaint(7.2f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)

            var cy = hdrRect.bottom + 15f
            items.forEach { item ->
                val amtStr = TransactionReportPdfBuilder.formatRsNegBefore(item.amount)
                val amtW = amtP.measureText(amtStr)
                canvas.drawText(pal.ellipsize(item.title, titleP, rect.width() - amtW - 22f), rect.left + 8f, cy, titleP)
                canvas.drawText(amtStr, rect.right - 8f, cy, amtP)
                cy += 11f
                canvas.drawText(pal.ellipsize(item.subtitle, subP, rect.width() - 18f), rect.left + 8f, cy, subP)

                if (item.subItems.isNotEmpty()) {
                    cy += 5f
                    canvas.drawLine(rect.left + 10f, cy, rect.right - 10f, cy, pal.strokePaint(pal.colBorderLight, 0.55f))
                    cy += 10.5f
                    item.subItems.take(8).forEach { (partyName, bal) ->
                        val bStr = TransactionReportPdfBuilder.formatRsTight(bal)
                        val bW = subAmtP.measureText(bStr)
                        canvas.drawText(
                            pal.ellipsize("• $partyName", subItemP, rect.width() - bW - 24f),
                            rect.left + 12f,
                            cy,
                            subItemP
                        )
                        canvas.drawText(bStr, rect.right - 8f, cy, subAmtP)
                        cy += 12.5f
                    }
                    cy += 3f
                } else {
                    cy += 14f
                }
            }

            // Thick black divider + TOTAL line at card bottom
            val totLineY = rect.bottom - 26f
            canvas.drawLine(rect.left + 8f, totLineY, rect.right - 8f, totLineY, pal.strokePaint(pal.colNavyDark, 1.5f))
            val totLP = pal.textPaint(8.6f, pal.colInk, bold = true)
            val totRP = pal.textPaint(8.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val totStr = TransactionReportPdfBuilder.formatRsTight(totalAmount)
            val totW = totRP.measureText(totStr)
            canvas.drawText(pal.ellipsize(totalLabel, totLP, rect.width() - totW - 20f), rect.left + 8f, rect.bottom - 9.5f, totLP)
            canvas.drawText(totStr, rect.right - 8f, rect.bottom - 9.5f, totRP)
        }

        drawTColumnCard(
            rect = leftCardRect,
            headerLeft = "LIABILITIES & EQUITY",
            items = doc.liabilitiesItems,
            totalLabel = "TOTAL LIABILITIES & EQUITY",
            totalAmount = doc.totalLiabilitiesAndEquity
        )
        drawTColumnCard(
            rect = rightCardRect,
            headerLeft = "ASSETS",
            items = doc.assetItems,
            totalLabel = "TOTAL ASSETS",
            totalAmount = doc.totalAssets
        )

        y = leftCardRect.bottom + 15f

        // --- Bottom Side-by-Side Schedules A & B ---
        fun drawScheduleTable(
            xStart: Float,
            yTop: Float,
            width: Float,
            heading: String,
            col1Label: String,
            entries: List<Pair<String, Double>>
        ): Float {
            val headP = pal.textPaint(7.6f, pal.colNavyDark, bold = true, letterSpace = 0.028f)
            canvas.drawText(heading, xStart, yTop, headP)
            var cy = yTop + 7f

            val thRect = RectF(xStart, cy, xStart + width, cy + 17f)
            canvas.drawRect(thRect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawRect(thRect, pal.strokePaint(pal.colBorder, 0.7f))
            val thL = pal.textPaint(7.2f, pal.colInkSub, bold = true)
            val thR = pal.textPaint(7.2f, pal.colInkSub, bold = true, align = Paint.Align.RIGHT)
            val thTy = thRect.centerY() - (thL.descent() + thL.ascent()) / 2f
            canvas.drawText(col1Label, thRect.left + 6f, thTy, thL)
            canvas.drawText("Amount (₹)", thRect.right - 6f, thTy, thR)
            val splitX = xStart + width * 0.68f
            canvas.drawLine(splitX, thRect.top, splitX, thRect.bottom, pal.strokePaint(pal.colBorder, 0.7f))
            cy = thRect.bottom

            val cellL = pal.textPaint(7.3f, pal.colInk)
            val cellR = pal.textPaint(7.3f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val showRows = if (entries.isEmpty()) listOf("No records" to -1.0) else entries.take(8)
            showRows.forEach { (party, amt) ->
                val rr = RectF(xStart, cy, xStart + width, cy + 17.5f)
                canvas.drawRect(rr, pal.fillPaint(pal.colWhite))
                canvas.drawRect(rr, pal.strokePaint(pal.colBorder, 0.7f))
                canvas.drawLine(splitX, rr.top, splitX, rr.bottom, pal.strokePaint(pal.colBorder, 0.7f))
                val rty = rr.centerY() - (cellL.descent() + cellL.ascent()) / 2f
                canvas.drawText(pal.ellipsize(party, cellL, splitX - xStart - 10f), rr.left + 6f, rty, cellL)
                val valStr = if (amt < 0.0) "—" else TransactionReportPdfBuilder.formatRsTight(amt)
                canvas.drawText(valStr, rr.right - 6f, rty, cellR)
                cy = rr.bottom
            }
            return cy
        }

        val endA = drawScheduleTable(
            xStart = leftX,
            yTop = y,
            width = halfW,
            heading = "SCHEDULE A: MAJOR CREDITORS / PAYABLES (${doc.scheduleACreditors.size} RECORDS)",
            col1Label = "Supplier / Creditor",
            entries = doc.scheduleACreditors
        )
        val endB = drawScheduleTable(
            xStart = rightColX,
            yTop = y,
            width = halfW,
            heading = "SCHEDULE B: MAJOR DEBTORS / RECEIVABLES (${doc.scheduleBDebtors.size} RECORDS)",
            col1Label = "Customer / Debtor",
            entries = doc.scheduleBDebtors
        )

        val footerTop = maxOf(endA, endB) + 12f
        val lineY = minOf(footerTop, PAGE_H - 30f)
        canvas.drawLine(MARGIN, lineY, rightX, lineY, pal.strokePaint(pal.colBorderLight, 0.8f))
        val fL = pal.textPaint(7.1f, pal.colMuted)
        val fR = pal.textPaint(7.1f, pal.colMuted, align = Paint.Align.RIGHT)
        canvas.drawText(pal.ellipsize(doc.footerLeft, fL, usableW * 0.72f), MARGIN, lineY + 12f, fL)
        canvas.drawText(doc.footerRight, rightX, lineY + 12f, fR)

        pdf.finishPage(page)
    }
}
