package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.util.Locale
import kotlin.math.abs

/**
 * Shared Windows-parity Party PDF primitives + renderers for:
 *  1. Party Statement (Ledger) — A4 Portrait (595 x 842)
 *  2. Party wise Profit & Loss — A4 Portrait (595 x 842)
 */
internal object PartyReportStatementAndPnlPdfRenderer {

    private const val PORTRAIT_W = 595
    private const val PORTRAIT_H = 842
    private const val MARGIN = 26f

    internal val colDesktopNavy = Color.parseColor("#0F294A")
    internal val colSoftBadgeBg = Color.parseColor("#E0F2FE")
    internal val colSoftBadgeText = Color.parseColor("#0369A1")
    internal val colGroupPillBg = Color.parseColor("#EFF6FF")
    internal val colGroupPillBorder = Color.parseColor("#BFDBFE")
    internal val colGroupPillText = Color.parseColor("#1D4ED8")
    internal val colTotalRowBg = Color.parseColor("#EEF2F6")
    internal val colSkyAccent = Color.parseColor("#0284C7")
    internal val colMintCellBg = Color.parseColor("#ECFDF5")

    internal data class LeftBarKpiSpec(
        val label: String,
        val value: String,
        val subtitle: String,
        val accentColor: Int,
        val labelColor: Int,
        val valueColor: Int,
        val subtitleColor: Int,
        val bgColor: Int = Color.WHITE,
        val borderColor: Int = Color.parseColor("#E2E8F0")
    )

    internal fun drawPartyWindowsMasthead(
        canvas: Canvas,
        pal: ReportPdfPalette,
        company: ReportCompanyHeader,
        badgeText: String,
        badgeBg: Int,
        badgeTextCol: Int,
        reportTitle: String,
        rightLine1Prefix: String,
        rightLine1Bold: String,
        rightLine1Tail: String = "",
        rightLine2Prefix: String = "",
        rightLine2Bold: String = "",
        rightLine2Tail: String = "",
        usePlainPhoneEmail: Boolean = false,
        margin: Float,
        pageWidth: Float,
        topY: Float
    ): Float {
        val rightX = pageWidth - margin
        val namePaint = pal.textPaint(14.5f, colDesktopNavy, bold = true, letterSpace = 0.02f)
        val metaPaint = pal.textPaint(7.4f, pal.colInkSub, bold = false)
        val gstPaint = pal.textPaint(7.4f, pal.colInk, bold = true)

        // Right-side soft pill badge
        val badgePaint = pal.textPaint(6.7f, badgeTextCol, bold = true, letterSpace = 0.028f)
        val badgePadH = 8.5f
        val badgeW = badgePaint.measureText(badgeText) + badgePadH * 2f
        val badgeH = 15.5f
        val badgeRect = RectF(rightX - badgeW, topY, rightX, topY + badgeH)
        canvas.drawRoundRect(badgeRect, 3f, 3f, pal.fillPaint(badgeBg))
        val badgeTy = badgeRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(badgeText, badgeRect.left + badgePadH, badgeTy, badgePaint)

        // Right-side bold title
        val titlePaint = pal.textPaint(13f, pal.colInk, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.02f)
        val titleY = badgeRect.bottom + 15.5f
        canvas.drawText(reportTitle, rightX, titleY, titlePaint)

        // Right-side period + scope lines
        val rMuted = pal.textPaint(7.3f, pal.colMuted, bold = false)
        val rBold = pal.textPaint(7.3f, pal.colInk, bold = true)
        val rMono = pal.textPaint(7.1f, pal.colInkSub, bold = false, mono = true)

        fun drawRightComposedLine(yPos: Float, prefix: String, boldPart: String, tail: String, monoTail: Boolean) {
            if (prefix.isEmpty() && boldPart.isEmpty() && tail.isEmpty()) return
            val tailP = if (monoTail) rMono else rMuted
            val w1 = rMuted.measureText(prefix)
            val w2 = rBold.measureText(boldPart)
            val w3 = tailP.measureText(tail)
            var x = rightX - (w1 + w2 + w3)
            if (prefix.isNotEmpty()) {
                canvas.drawText(prefix, x, yPos, rMuted)
                x += w1
            }
            if (boldPart.isNotEmpty()) {
                canvas.drawText(boldPart, x, yPos, rBold)
                x += w2
            }
            if (tail.isNotEmpty()) {
                canvas.drawText(tail, x, yPos, tailP)
            }
        }

        val line1Y = titleY + 11.5f
        drawRightComposedLine(line1Y, rightLine1Prefix, rightLine1Bold, rightLine1Tail, monoTail = false)
        val line2Y = line1Y + 10.5f
        val isMonoRange = rightLine2Prefix.isEmpty() && rightLine2Bold.isEmpty() && rightLine2Tail.contains(" to ")
        drawRightComposedLine(line2Y, rightLine2Prefix, rightLine2Bold, rightLine2Tail, monoTail = isMonoRange)

        // Left-side company details
        val maxLeftW = (pageWidth - margin * 2f) * 0.54f
        canvas.drawText(pal.ellipsize(company.name, namePaint, maxLeftW), margin, topY + 12.5f, namePaint)
        var leftY = topY + 23.5f
        if (company.address.isNotBlank()) {
            canvas.drawText(pal.ellipsize(company.address, metaPaint, maxLeftW), margin, leftY, metaPaint)
            leftY += 10.5f
        }
        val contact = if (usePlainPhoneEmail) {
            listOf(company.phone, company.email).filter { it.isNotBlank() }.joinToString(" | ")
        } else {
            buildList {
                if (company.phone.isNotBlank()) add("Tel: ${company.phone}")
                if (company.email.isNotBlank()) add("Email: ${company.email}")
            }.joinToString(" | ")
        }
        if (contact.isNotBlank()) {
            canvas.drawText(pal.ellipsize(contact, metaPaint, maxLeftW), margin, leftY, metaPaint)
            leftY += 10.5f
        }
        if (company.gstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${company.gstin}", margin, leftY, gstPaint)
            leftY += 6f
        }

        val dividerY = maxOf(leftY + 2f, line2Y + 5f)
        canvas.drawLine(margin, dividerY, rightX, dividerY, pal.strokePaint(colDesktopNavy, 1.8f))
        return dividerY + 11f
    }

    internal fun drawLeftBarKpiCard(
        canvas: Canvas,
        pal: ReportPdfPalette,
        rect: RectF,
        spec: LeftBarKpiSpec,
        labelSize: Float = 6.2f,
        valueSize: Float = 9.8f,
        subSize: Float = 6.3f,
        compact: Boolean = false
    ) {
        canvas.drawRoundRect(rect, 4f, 4f, pal.fillPaint(spec.bgColor))
        canvas.drawRoundRect(rect, 4f, 4f, pal.strokePaint(spec.borderColor, 0.7f))

        // Left accent bar inside rounded card
        val barW = if (compact) 2.2f else 2.6f
        val barRect = RectF(rect.left, rect.top + 1f, rect.left + barW, rect.bottom - 1f)
        canvas.drawRoundRect(barRect, 1.5f, 1.5f, pal.fillPaint(spec.accentColor))

        val padL = if (compact) 6f else 8.5f
        val maxW = (rect.width() - padL - 5f).coerceAtLeast(24f)
        val lp = pal.textPaint(labelSize, spec.labelColor, bold = true, letterSpace = 0.026f)
        val vp = pal.textPaint(valueSize, spec.valueColor, bold = true, mono = true, letterSpace = 0.018f)
        val sp = pal.textPaint(subSize, spec.subtitleColor, bold = false)

        canvas.drawText(pal.ellipsize(spec.label, lp, maxW), rect.left + padL, rect.top + (if (compact) 11f else 13f), lp)
        canvas.drawText(pal.ellipsize(spec.value, vp, maxW), rect.left + padL, rect.centerY() + (if (compact) 4.2f else 4.8f), vp)
        canvas.drawText(pal.ellipsize(spec.subtitle, sp, maxW), rect.left + padL, rect.bottom - (if (compact) 6.5f else 8f), sp)
    }

    internal fun drawBoxedKpiCard(
        canvas: Canvas,
        pal: ReportPdfPalette,
        rect: RectF,
        label: String,
        value: String,
        subtitle: String,
        bgColor: Int = Color.parseColor("#F8FAFC"),
        borderColor: Int = Color.parseColor("#CBD5E1"),
        labelColor: Int = pal.colMuted,
        valueColor: Int = pal.colInk,
        subtitleColor: Int = pal.colMuted
    ) {
        canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.fillPaint(bgColor))
        canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.strokePaint(borderColor, 0.75f))

        val padL = 8f
        val maxW = (rect.width() - 14f).coerceAtLeast(30f)
        val lp = pal.textPaint(6.3f, labelColor, bold = true, letterSpace = 0.026f)
        val vp = pal.textPaint(9.8f, valueColor, bold = true, mono = true, letterSpace = 0.018f)
        val sp = pal.textPaint(6.4f, subtitleColor, bold = false)

        canvas.drawText(pal.ellipsize(label, lp, maxW), rect.left + padL, rect.top + 12.5f, lp)
        canvas.drawText(pal.ellipsize(value, vp, maxW), rect.left + padL, rect.centerY() + 4.5f, vp)
        canvas.drawText(pal.ellipsize(subtitle, sp, maxW), rect.left + padL, rect.bottom - 7.5f, sp)
    }

    internal fun drawIntegrityNoticeBox(
        canvas: Canvas,
        pal: ReportPdfPalette,
        margin: Float,
        pageWidth: Float,
        topY: Float,
        boldPrefix: String,
        bodyText: String
    ): Float {
        val rightX = pageWidth - margin
        val maxW = (rightX - margin) - 20f
        val boldP = pal.textPaint(6.9f, pal.colInk, bold = true)
        val bodyP = pal.textPaint(6.9f, pal.colInkSub, bold = false)

        val fullText = "$boldPrefix $bodyText"
        val lines = pal.wrapLines(fullText, bodyP, maxW, maxLines = 4)
        val boxH = (lines.size * 10.2f + 16f).coerceAtLeast(28f)
        val rect = RectF(margin, topY, rightX, topY + boxH)

        canvas.drawRoundRect(rect, 3f, 3f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(rect, 3f, 3f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawRect(rect.left, rect.top, rect.left + 2.6f, rect.bottom, pal.fillPaint(colDesktopNavy))

        val startX = rect.left + 10f
        var ty = rect.top + 13.5f
        lines.forEachIndexed { idx, line ->
            if (idx == 0 && line.startsWith(boldPrefix)) {
                canvas.drawText(boldPrefix, startX, ty, boldP)
                val rest = line.removePrefix(boldPrefix)
                val bw = boldP.measureText(boldPrefix)
                canvas.drawText(rest, startX + bw, ty, bodyP)
            } else {
                canvas.drawText(line, startX, ty, bodyP)
            }
            ty += 10.2f
        }
        return rect.bottom + 14f
    }

    internal fun drawDesktopInlineFooter(
        canvas: Canvas,
        pal: ReportPdfPalette,
        leftText: String,
        rightText: String,
        margin: Float,
        pageWidth: Float,
        yPos: Float
    ) {
        val rightX = pageWidth - margin
        canvas.drawLine(margin, yPos, rightX, yPos, pal.strokePaint(pal.colBorderLight, 0.75f))
        val lp = pal.textPaint(6.8f, pal.colMuted, bold = false)
        val rp = pal.textPaint(6.8f, pal.colMuted, bold = false, align = Paint.Align.RIGHT)
        canvas.drawText(pal.ellipsize(leftText, lp, pageWidth * 0.56f), margin, yPos + 12f, lp)
        canvas.drawText(rightText, rightX, yPos + 12f, rp)
    }

    internal fun drawSoftPillLeftAligned(
        canvas: Canvas,
        pal: ReportPdfPalette,
        text: String,
        leftX: Float,
        centerY: Float,
        bgColor: Int,
        textColor: Int,
        borderColor: Int? = null,
        fontSize: Float = 6.6f
    ) {
        val p = pal.textPaint(fontSize, textColor, bold = true, letterSpace = 0.028f)
        val tw = p.measureText(text)
        val padH = 6f
        val w = (tw + padH * 2f).coerceAtLeast(24f)
        val h = 13f
        val rect = RectF(leftX, centerY - h / 2f, leftX + w, centerY + h / 2f)
        canvas.drawRoundRect(rect, 3f, 3f, pal.fillPaint(bgColor))
        if (borderColor != null) {
            canvas.drawRoundRect(rect, 3f, 3f, pal.strokePaint(borderColor, 0.65f))
        }
        val ty = rect.centerY() - (p.descent() + p.ascent()) / 2f
        canvas.drawText(text, rect.left + padH, ty, p)
    }

    // =========================================================================
    // 1. PARTY STATEMENT — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderPartyStatement(doc: PartyStatementReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORTRAIT_W - MARGIN * 2f
        val rightX = PORTRAIT_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
        var canvas = page.canvas

        val (badgeBg, badgeCol) = when (doc.statusTone) {
            ReportKpiTone.ROSE -> pal.colRoseBg to pal.colRoseDark
            ReportKpiTone.EMERALD -> pal.colEmeraldBg to pal.colEmeraldText
            else -> colSoftBadgeBg to colSoftBadgeText
        }

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = doc.statusBadgeText,
            badgeBg = badgeBg,
            badgeTextCol = badgeCol,
            reportTitle = "Party Statement",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine2Tail = "${doc.periodStartIso} to ${doc.periodEndIso}",
            margin = MARGIN,
            pageWidth = PORTRAIT_W.toFloat(),
            topY = 26f
        )

        // --- STATEMENT ISSUED TO | ACCOUNT DETAILS Card ---
        val infoH = 64f
        val infoRect = RectF(MARGIN, y, rightX, y + infoH)
        canvas.drawRoundRect(infoRect, 4f, 4f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(infoRect, 4f, 4f, pal.strokePaint(pal.colBorder, 0.75f))

        val splitX = MARGIN + usableW * 0.56f
        canvas.drawLine(splitX, infoRect.top + 8f, splitX, infoRect.bottom - 8f, pal.strokePaint(pal.colBorderLight, 0.75f))

        val secLblP = pal.textPaint(6.4f, pal.colMuted, bold = true, letterSpace = 0.028f)
        val partyTitleP = pal.textPaint(9.8f, pal.colInk, bold = true)
        val infoRegP = pal.textPaint(7.2f, pal.colInkSub, bold = false)
        val infoBoldP = pal.textPaint(7.2f, pal.colInk, bold = true)

        canvas.drawText("STATEMENT ISSUED TO", infoRect.left + 10f, infoRect.top + 14f, secLblP)
        canvas.drawText(pal.ellipsize(doc.partyName, partyTitleP, splitX - infoRect.left - 18f), infoRect.left + 10f, infoRect.top + 28f, partyTitleP)
        canvas.drawText(pal.ellipsize(doc.partyAddress, infoRegP, splitX - infoRect.left - 18f), infoRect.left + 10f, infoRect.top + 41f, infoRegP)
        val mobLabel = "Mobile: "
        canvas.drawText(mobLabel, infoRect.left + 10f, infoRect.top + 53.5f, infoRegP)
        canvas.drawText(pal.ellipsize(doc.partyMobile, infoBoldP, splitX - infoRect.left - 55f), infoRect.left + 10f + infoRegP.measureText(mobLabel), infoRect.top + 53.5f, infoBoldP)

        val rightInfoX = splitX + 12f
        val rightInfoMaxW = rightX - rightInfoX - 8f
        canvas.drawText("ACCOUNT DETAILS", rightInfoX, infoRect.top + 14f, secLblP)
        val gstLbl = "GSTIN: "
        canvas.drawText(gstLbl, rightInfoX, infoRect.top + 27f, infoRegP)
        canvas.drawText(pal.ellipsize(doc.partyGstin, infoBoldP, rightInfoMaxW - infoRegP.measureText(gstLbl)), rightInfoX + infoRegP.measureText(gstLbl), infoRect.top + 27f, infoBoldP)

        val grpLbl = "Group / Category: "
        canvas.drawText(grpLbl, rightInfoX, infoRect.top + 40f, infoRegP)
        canvas.drawText(pal.ellipsize(doc.partyGroup, infoBoldP, rightInfoMaxW - infoRegP.measureText(grpLbl)), rightInfoX + infoRegP.measureText(grpLbl), infoRect.top + 40f, infoBoldP)

        val entLbl = "Total Ledger Entries: "
        canvas.drawText(entLbl, rightInfoX, infoRect.top + 53f, infoRegP)
        canvas.drawText("${doc.rows.size}", rightInfoX + infoRegP.measureText(entLbl), infoRect.top + 53f, infoBoldP)

        y = infoRect.bottom + 12f

        // --- 4 KPI Cards Row ---
        val kpiGap = 8f
        val kpiW = (usableW - kpiGap * 3f) / 4f
        val kpiH = 48f
        val closingIsDr = doc.closingNet >= -0.004
        val closingAccent = when {
            doc.closingNet > 0.004 -> colSkyAccent
            doc.closingNet < -0.004 -> pal.colRoseText
            else -> pal.colEmeraldText
        }
        val closingBg = when {
            doc.closingNet > 0.004 -> Color.parseColor("#F0F9FF")
            doc.closingNet < -0.004 -> pal.colRoseBg
            else -> pal.colEmeraldBg
        }
        val closingSub = when {
            doc.closingNet > 0.004 -> "Net Receivable (Amount Due)"
            doc.closingNet < -0.004 -> "Net Payable (Amount Owed)"
            else -> "Account Settled"
        }

        val kpiSpecs = listOf(
            LeftBarKpiSpec(
                label = "OPENING BALANCE",
                value = PartyReportPdfBuilder.formatDrCrSigned(doc.openingNet),
                subtitle = "Brought Forward",
                accentColor = pal.colMuted,
                labelColor = pal.colMuted,
                valueColor = pal.colInk,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "TOTAL DEBIT (DR)",
                value = TransactionReportPdfBuilder.formatRsTight(doc.totalDebit),
                subtitle = "Sales & Vouchers Dr",
                accentColor = colSkyAccent,
                labelColor = colSkyAccent,
                valueColor = colSkyAccent,
                subtitleColor = colSkyAccent
            ),
            LeftBarKpiSpec(
                label = "TOTAL CREDIT (CR)",
                value = TransactionReportPdfBuilder.formatRsTight(doc.totalCredit),
                subtitle = "Payments & Receipts Cr",
                accentColor = pal.colRoseText,
                labelColor = pal.colRoseText,
                valueColor = pal.colRoseText,
                subtitleColor = pal.colRoseText
            ),
            LeftBarKpiSpec(
                label = "CLOSING BALANCE",
                value = PartyReportPdfBuilder.formatDrCrSigned(doc.closingNet),
                subtitle = closingSub,
                accentColor = closingAccent,
                labelColor = closingAccent,
                valueColor = closingAccent,
                subtitleColor = closingAccent,
                bgColor = closingBg,
                borderColor = if (closingIsDr) Color.parseColor("#BAE6FD") else pal.colRoseBorder
            )
        )
        kpiSpecs.forEachIndexed { idx, spec ->
            val left = MARGIN + idx * (kpiW + kpiGap)
            drawLeftBarKpiCard(canvas, pal, RectF(left, y, left + kpiW, y + kpiH), spec, valueSize = 9.5f)
        }
        y += kpiH + 14f

        // --- Ledger Table (8 Columns) ---
        val colFracs = floatArrayOf(0.115f, 0.115f, 0.145f, 0.155f, 0.105f, 0.115f, 0.11f, 0.14f)
        val colX = FloatArray(colFracs.size + 1)
        colX[0] = MARGIN
        for (i in colFracs.indices) colX[i + 1] = colX[i] + usableW * colFracs[i]

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            val h = 28f
            c.drawRect(MARGIN, topY, rightX, topY + h, pal.fillPaint(colDesktopNavy))
            val hpL = pal.textPaint(6.8f, pal.colWhite, bold = true, letterSpace = 0.028f)
            val hpR = pal.textPaint(6.8f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val midY = topY + h / 2f + 2.5f
            c.drawText("DATE", colX[0] + 6f, midY, hpL)
            c.drawText("TYPE", colX[1] + 4f, midY, hpL)
            c.drawText("VOUCHER NO", colX[2] + 4f, midY, hpL)
            c.drawText("CREDIT NOTE", colX[3] + 4f, midY, hpL)
            c.drawText("MODE", colX[4] + 4f, midY, hpL)
            c.drawText("DEBIT (₹)", colX[6] - 5f, midY, hpR)
            c.drawText("CREDIT (₹)", colX[7] - 5f, midY, hpR)
            c.drawText("BALANCE", colX[8] - 6f, topY + 11.5f, hpR)
            c.drawText("(₹)", colX[8] - 6f, topY + 21.5f, hpR)
            return topY + h
        }

        y = drawTableHeader(canvas, y)

        val dateP = pal.textPaint(7.1f, pal.colInkSub, mono = true)
        val boldP = pal.textPaint(7.2f, pal.colInk, bold = true)
        val regP = pal.textPaint(7.1f, pal.colInkSub)
        val numBoldR = pal.textPaint(7.2f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numMutedR = pal.textPaint(7.2f, pal.colMuted, mono = true, align = Paint.Align.RIGHT)
        val balDrP = pal.textPaint(7.2f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val balCrP = pal.textPaint(7.2f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)

        if (doc.rows.isEmpty()) {
            val emptyH = 26f
            canvas.drawLine(MARGIN, y + emptyH, rightX, y + emptyH, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(7.6f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No ledger entries recorded in this period.", MARGIN + usableW / 2f, y + 16f, ep)
            y += emptyH
        } else {
            doc.rows.forEach { row ->
                val rowH = 24f
                if (y + rowH > PORTRAIT_H - 90f) {
                    drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), PORTRAIT_H - 28f)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(canvas, 26f)
                }
                val cy = y + rowH / 2f
                val ty = cy + 2.5f

                canvas.drawText(pal.ellipsize(row.dateIso, dateP, colX[1] - colX[0] - 8f), colX[0] + 6f, ty, dateP)

                val (tBg, tCol) = when {
                    row.typeBadge.contains("SALE") -> colSoftBadgeBg to colSoftBadgeText
                    row.typeBadge.contains("CREDIT") || row.typeBadge.contains("PAY") -> pal.colEmeraldBg to pal.colEmeraldText
                    row.typeBadge.contains("PURCHASE") || row.typeBadge.contains("DEBIT") -> pal.colAmberBg to pal.colAmberText
                    else -> pal.colSurfaceAlt to pal.colInkSub
                }
                drawSoftPillLeftAligned(canvas, pal, row.typeBadge.take(10), colX[1] + 3f, cy, tBg, tCol, fontSize = 6.2f)

                canvas.drawText(pal.ellipsize(row.voucherNo, boldP, colX[3] - colX[2] - 6f), colX[2] + 4f, ty, boldP)
                canvas.drawText(pal.ellipsize(row.creditNoteRef, regP, colX[4] - colX[3] - 6f), colX[3] + 4f, ty, regP)
                canvas.drawText(pal.ellipsize(row.mode, regP, colX[5] - colX[4] - 6f), colX[4] + 4f, ty, regP)

                if (row.debit > 0.004) {
                    canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.debit), colX[6] - 5f, ty, numBoldR)
                } else {
                    canvas.drawText("-", colX[6] - 5f, ty, numMutedR)
                }
                if (row.credit > 0.004) {
                    canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.credit), colX[7] - 5f, ty, numBoldR)
                } else {
                    canvas.drawText("-", colX[7] - 5f, ty, numMutedR)
                }

                val balText = PartyReportPdfBuilder.formatDrCrSigned(row.runningNet)
                canvas.drawText(balText, colX[8] - 6f, ty, if (row.runningNet >= -0.004) balDrP else balCrP)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.65f))
            }
        }

        // --- TOTAL IN-PERIOD ACTIVITY & CLOSING BALANCE Footer Row ---
        val totalH = 34f
        if (y + totalH + 85f > PORTRAIT_H - 28f) {
            drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), PORTRAIT_H - 28f)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
            canvas = page.canvas
            y = 26f
        }
        canvas.drawRect(MARGIN, y, rightX, y + totalH, pal.fillPaint(colTotalRowBg))
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(colDesktopNavy, 1.3f))
        canvas.drawLine(MARGIN, y + totalH, rightX, y + totalH, pal.strokePaint(pal.colBorder, 0.8f))

        val totLblP = pal.textPaint(7.4f, pal.colInk, bold = true, letterSpace = 0.018f)
        val totNumP = pal.textPaint(7.4f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val totClosingP = pal.textPaint(8.0f, closingAccent, bold = true, mono = true, align = Paint.Align.RIGHT)
        val totSuffixP = pal.textPaint(7.2f, closingAccent, bold = true, align = Paint.Align.RIGHT)

        canvas.drawText("TOTAL IN-PERIOD ACTIVITY & CLOSING BALANCE", colX[0] + 6f, y + totalH / 2f + 2.5f, totLblP)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalDebit), colX[6] - 5f, y + totalH / 2f + 2.5f, totNumP)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalCredit), colX[7] - 5f, y + totalH / 2f + 2.5f, totNumP)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(abs(doc.closingNet)), colX[8] - 6f, y + 14.5f, totClosingP)
        canvas.drawText(if (doc.closingNet >= -0.004) "Dr" else "Cr", colX[8] - 6f, y + 26f, totSuffixP)

        y += totalH + 14f

        y = drawIntegrityNoticeBox(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            pageWidth = PORTRAIT_W.toFloat(),
            topY = y,
            boldPrefix = "Ledger Accounting Integrity Notice:",
            bodyText = "This Party Statement represents the official financial ledger transcript extracted from the buildXGST accounting engine. All debit entries reflect supplies, debit notes, or disbursements, while credit entries reflect purchases, remittances, or credit adjustments. The running balance is computed cumulatively."
        )

        drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), y)
        pdf.finishPage(page)
    }

    // =========================================================================
    // 2. PARTY WISE PROFIT & LOSS — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderPartyWisePnl(doc: PartyWisePnlReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORTRAIT_W - MARGIN * 2f
        val rightX = PORTRAIT_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "PARTY PROFITABILITY STATEMENT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = "Party wise Profit & Loss",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine2Tail = "${doc.periodStartIso} to ${doc.periodEndIso}",
            margin = MARGIN,
            pageWidth = PORTRAIT_W.toFloat(),
            topY = 26f
        )

        // --- 4 KPI Cards Row ---
        val kpiGap = 8f
        val kpiW = (usableW - kpiGap * 3f) / 4f
        val kpiH = 48f
        val grossPos = doc.grossProfit >= -0.004
        val netPos = doc.netProfit >= -0.004

        val kpiSpecs = listOf(
            LeftBarKpiSpec(
                label = "TOTAL SALES TURNOVER",
                value = TransactionReportPdfBuilder.formatRsTight(doc.totalSalesTurnover),
                subtitle = "${doc.rows.size} Parties Evaluated",
                accentColor = colDesktopNavy,
                labelColor = pal.colMuted,
                valueColor = pal.colInk,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "COST OF SALES (COGS)",
                value = TransactionReportPdfBuilder.formatRsTight(doc.totalCogs),
                subtitle = "Purchase & Direct Costs",
                accentColor = pal.colMuted,
                labelColor = pal.colMuted,
                valueColor = pal.colInk,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "GROSS PROFIT",
                value = TransactionReportPdfBuilder.formatRsTight(doc.grossProfit),
                subtitle = String.format(Locale.US, "Gross Margin: %.1f%%", doc.grossMarginPct),
                accentColor = if (grossPos) pal.colEmeraldText else pal.colRoseText,
                labelColor = if (grossPos) pal.colEmeraldText else pal.colRoseText,
                valueColor = if (grossPos) pal.colEmeraldText else pal.colRoseText,
                subtitleColor = if (grossPos) pal.colEmeraldText else pal.colRoseText,
                bgColor = if (grossPos) Color.parseColor("#F0FDF4") else pal.colRoseBg,
                borderColor = if (grossPos) Color.parseColor("#BBF7D0") else pal.colRoseBorder
            ),
            LeftBarKpiSpec(
                label = "NET PROFIT / LOSS",
                value = TransactionReportPdfBuilder.formatRsTight(doc.netProfit),
                subtitle = "After Overheads & Taxes",
                accentColor = if (netPos) colDesktopNavy else pal.colRoseText,
                labelColor = if (netPos) colDesktopNavy else pal.colRoseText,
                valueColor = if (netPos) colDesktopNavy else pal.colRoseText,
                subtitleColor = pal.colMuted,
                bgColor = if (netPos) Color.parseColor("#EFF6FF") else pal.colRoseBg,
                borderColor = if (netPos) Color.parseColor("#BFDBFE") else pal.colRoseBorder
            )
        )
        kpiSpecs.forEachIndexed { idx, spec ->
            val left = MARGIN + idx * (kpiW + kpiGap)
            drawLeftBarKpiCard(canvas, pal, RectF(left, y, left + kpiW, y + kpiH), spec, valueSize = 9.8f)
        }
        y += kpiH + 14f

        // --- Table (7 Columns) ---
        val colFracs = floatArrayOf(0.285f, 0.115f, 0.135f, 0.125f, 0.125f, 0.10f, 0.115f)
        val colX = FloatArray(colFracs.size + 1)
        colX[0] = MARGIN
        for (i in colFracs.indices) colX[i + 1] = colX[i] + usableW * colFracs[i]

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            val h = 28f
            c.drawRect(MARGIN, topY, rightX, topY + h, pal.fillPaint(colDesktopNavy))
            val hpL = pal.textPaint(6.8f, pal.colWhite, bold = true, letterSpace = 0.028f)
            val hpR = pal.textPaint(6.8f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val midY = topY + h / 2f + 2.5f

            c.drawText("PARTY NAME & DETAILS", colX[0] + 7f, midY, hpL)
            c.drawText("GROUP", colX[1] + 5f, midY, hpL)
            c.drawText("TOTAL SALES", colX[3] - 5f, topY + 11.5f, hpR)
            c.drawText("(₹)", colX[3] - 5f, topY + 21.5f, hpR)
            c.drawText("COST OF", colX[4] - 5f, topY + 11.5f, hpR)
            c.drawText("GOODS (₹)", colX[4] - 5f, topY + 21.5f, hpR)
            c.drawText("GROSS", colX[5] - 5f, topY + 11.5f, hpR)
            c.drawText("PROFIT (₹)", colX[5] - 5f, topY + 21.5f, hpR)
            c.drawText("MARGIN %", colX[6] - 5f, midY, hpR)
            c.drawText("STATUS", colX[7] - 7f, midY, hpR)
            return topY + h
        }

        y = drawTableHeader(canvas, y)

        val partyBoldP = pal.textPaint(7.4f, pal.colInk, bold = true)
        val subMetaP = pal.textPaint(6.6f, pal.colMuted)
        val salesP = pal.textPaint(7.3f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val cogsP = pal.textPaint(7.3f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val profPosP = pal.textPaint(7.3f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val profNegP = pal.textPaint(7.3f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val margP = pal.textPaint(7.3f, pal.colSkyText, bold = true, mono = true, align = Paint.Align.RIGHT)

        if (doc.rows.isEmpty()) {
            val emptyH = 26f
            canvas.drawLine(MARGIN, y + emptyH, rightX, y + emptyH, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(7.6f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No party profitability data in selected period.", MARGIN + usableW / 2f, y + 16f, ep)
            y += emptyH
        } else {
            doc.rows.forEach { row ->
                val nameMaxW = (colX[1] - colX[0] - 12f).coerceAtLeast(60f)
                val nameLines = pal.wrapLines(row.partyName, partyBoldP, nameMaxW, maxLines = 2)
                val hasPhone = row.phone.isNotBlank()
                val rowH = (nameLines.size * 10.5f + (if (hasPhone) 24f else 15f)).coerceAtLeast(36f)

                if (y + rowH > PORTRAIT_H - 95f) {
                    drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), PORTRAIT_H - 28f)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(canvas, 26f)
                }

                var ly = y + 12f
                nameLines.forEach { ln ->
                    canvas.drawText(ln, colX[0] + 7f, ly, partyBoldP)
                    ly += 10.2f
                }
                canvas.drawText("GSTIN: ${row.gstin}", colX[0] + 7f, ly, subMetaP)
                if (hasPhone) {
                    canvas.drawText("Tel: ${row.phone}", colX[0] + 7f, ly + 9.2f, subMetaP)
                }

                val cy = y + rowH / 2f
                val ty = cy + 2.5f
                drawSoftPillLeftAligned(
                    canvas = canvas,
                    pal = pal,
                    text = row.partyGroup.take(12),
                    leftX = colX[1] + 4f,
                    centerY = cy,
                    bgColor = colGroupPillBg,
                    textColor = colGroupPillText,
                    borderColor = colGroupPillBorder,
                    fontSize = 6.4f
                )

                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.totalSales), colX[3] - 5f, ty, salesP)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.cogs), colX[4] - 5f, ty, cogsP)
                canvas.drawText(
                    TransactionReportPdfBuilder.formatRsTight(row.grossProfit),
                    colX[5] - 5f,
                    ty,
                    if (row.grossProfit >= -0.004) profPosP else profNegP
                )
                canvas.drawText(String.format(Locale.US, "%.1f%%", row.marginPct), colX[6] - 5f, ty, margP)

                val (sBg, sCol) = when (row.statusTone) {
                    ReportKpiTone.ROSE -> pal.colRoseBg to pal.colRoseDark
                    ReportKpiTone.EMERALD -> Color.parseColor("#DCFCE7") to pal.colEmeraldText
                    else -> pal.colSurfaceAlt to pal.colInkSub
                }
                pal.drawStatusPill(canvas, row.statusLabel, (colX[6] + colX[7]) / 2f, cy, sBg, sCol, fontSize = 6.4f)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.65f))
            }
        }

        // --- TOTAL Row ---
        val totalH = 30f
        if (y + totalH + 85f > PORTRAIT_H - 28f) {
            drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), PORTRAIT_H - 28f)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageNum).create())
            canvas = page.canvas
            y = 26f
        }
        canvas.drawRect(MARGIN, y, rightX, y + totalH, pal.fillPaint(colTotalRowBg))
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(colDesktopNavy, 1.3f))
        canvas.drawLine(MARGIN, y + totalH, rightX, y + totalH, pal.strokePaint(pal.colBorder, 0.8f))

        val totBoldL = pal.textPaint(7.2f, pal.colInk, bold = true)
        val ty = y + totalH / 2f + 2.5f
        canvas.drawText("TOTAL (${doc.rows.size} PARTIES", colX[0] + 7f, y + 12.5f, totBoldL)
        canvas.drawText("EVALUATED)", colX[0] + 7f, y + 22.5f, totBoldL)
        canvas.drawText("${doc.rows.size} Parties", colX[1] + 5f, ty, totBoldL)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalSalesTurnover), colX[3] - 5f, ty, salesP)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalCogs), colX[4] - 5f, ty, salesP)
        canvas.drawText(
            TransactionReportPdfBuilder.formatRsTight(doc.grossProfit),
            colX[5] - 5f,
            ty,
            if (grossPos) profPosP else profNegP
        )
        canvas.drawText(String.format(Locale.US, "%.1f%%", doc.grossMarginPct), colX[6] - 5f, ty, margP)
        val totStatusP = pal.textPaint(
            7.2f,
            if (grossPos) pal.colEmeraldText else pal.colRoseText,
            bold = true,
            align = Paint.Align.RIGHT
        )
        canvas.drawText(if (grossPos) "Profitable" else "Loss", colX[7] - 7f, ty, totStatusP)

        y += totalH + 14f

        y = drawIntegrityNoticeBox(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            pageWidth = PORTRAIT_W.toFloat(),
            topY = y,
            boldPrefix = "Accounting & Profitability Engine Notice:",
            bodyText = "Cost of Goods Sold (COGS) is evaluated on a tax-exclusive FIFO / purchase cost basis from item masters. Gross Margin is computed as (Total Sales − COGS) / Total Sales × 100. Net Profit reflects allocated operating margins."
        )

        drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORTRAIT_W.toFloat(), y)
        pdf.finishPage(page)
    }
}
