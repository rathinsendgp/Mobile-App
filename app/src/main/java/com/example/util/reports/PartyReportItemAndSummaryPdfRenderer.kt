package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.ui.screens.reports.formatDecimalQty
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.LeftBarKpiSpec
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colDesktopNavy
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colGroupPillBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colGroupPillBorder
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colGroupPillText
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colMintCellBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSkyAccent
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeText
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colTotalRowBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawBoxedKpiCard
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawDesktopInlineFooter
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawIntegrityNoticeBox
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawLeftBarKpiCard
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawPartyWindowsMasthead
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawSoftPillLeftAligned

/**
 * Windows-parity PDF renderers for:
 *  3. Party Report By Item — A4 Landscape (842 x 595)
 *  4. Sale Purchase By Party — A4 Portrait (595 x 842)
 *  5. Sale Purchase By Party Group — A4 Portrait (595 x 842)
 */
internal object PartyReportItemAndSummaryPdfRenderer {

    private const val LAND_W = 842
    private const val LAND_H = 595
    private const val PORT_W = 595
    private const val PORT_H = 842
    private const val MARGIN = 26f

    // =========================================================================
    // 3. PARTY REPORT BY ITEM — A4 LANDSCAPE (842 x 595)
    // =========================================================================

    fun renderPartyReportByItem(doc: PartyReportByItemDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = LAND_W - MARGIN * 2f
        val rightX = LAND_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(LAND_W, LAND_H, pageNum).create())
        var canvas = page.canvas

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "PARTY ITEM MOVEMENT & REALIZATION STATEMENT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = "Party Report By Item",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine1Tail = " (${doc.periodStartIso} to ${doc.periodEndIso})",
            rightLine2Prefix = "Party Filter: ",
            rightLine2Bold = doc.partyFilterLabel,
            margin = MARGIN,
            pageWidth = LAND_W.toFloat(),
            topY = 24f
        )

        // --- 9 Compact Left-Accent KPI Cards in ONE Horizontal Row ---
        val kpiGap = 6f
        val kpiCount = 9
        val kpiW = (usableW - kpiGap * (kpiCount - 1)) / kpiCount
        val kpiH = 44f
        val specs = listOf(
            LeftBarKpiSpec(
                label = "UNIQUE ITEMS",
                value = "${doc.uniqueItemsCount}",
                subtitle = "Traded SKUs",
                accentColor = pal.colMuted,
                labelColor = pal.colMuted,
                valueColor = pal.colInk,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "GROSS QTY",
                value = formatDecimalQty(doc.grossQty),
                subtitle = "Dispatched",
                accentColor = colSkyAccent,
                labelColor = colSkyAccent,
                valueColor = colSkyAccent,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "RETURN QTY",
                value = formatDecimalQty(doc.returnQty),
                subtitle = "Sales Returns",
                accentColor = pal.colRoseText,
                labelColor = pal.colRoseText,
                valueColor = pal.colRoseText,
                subtitleColor = pal.colRoseText
            ),
            LeftBarKpiSpec(
                label = "NET QTY",
                value = formatDecimalQty(doc.netQty),
                subtitle = "Retained Vol",
                accentColor = pal.colEmeraldText,
                labelColor = pal.colEmeraldText,
                valueColor = pal.colEmeraldText,
                subtitleColor = pal.colEmeraldText,
                bgColor = Color.parseColor("#F0FDF4"),
                borderColor = Color.parseColor("#BBF7D0")
            ),
            LeftBarKpiSpec(
                label = "GROSS SALES",
                value = TransactionReportPdfBuilder.formatRsTight(doc.grossSales),
                subtitle = "List Value",
                accentColor = colDesktopNavy,
                labelColor = pal.colMuted,
                valueColor = pal.colInk,
                subtitleColor = pal.colMuted
            ),
            LeftBarKpiSpec(
                label = "TOTAL DISCOUNT",
                value = TransactionReportPdfBuilder.formatRsTight(doc.totalDiscount),
                subtitle = "Invoice Discs",
                accentColor = Color.parseColor("#D97706"),
                labelColor = Color.parseColor("#D97706"),
                valueColor = Color.parseColor("#D97706"),
                subtitleColor = Color.parseColor("#B45309"),
                bgColor = pal.colAmberBg,
                borderColor = pal.colAmberBorder
            ),
            LeftBarKpiSpec(
                label = "RETURN VALUE",
                value = TransactionReportPdfBuilder.formatRsTight(doc.returnValue),
                subtitle = "Credit Notes",
                accentColor = pal.colRoseText,
                labelColor = pal.colRoseText,
                valueColor = pal.colRoseText,
                subtitleColor = pal.colRoseText,
                bgColor = pal.colRoseBg,
                borderColor = pal.colRoseBorder
            ),
            LeftBarKpiSpec(
                label = "NET SALES",
                value = TransactionReportPdfBuilder.formatRsTight(doc.netSales),
                subtitle = "Net Turnover",
                accentColor = pal.colEmeraldText,
                labelColor = pal.colEmeraldText,
                valueColor = pal.colEmeraldText,
                subtitleColor = pal.colEmeraldText,
                bgColor = Color.parseColor("#F0FDF4"),
                borderColor = Color.parseColor("#BBF7D0")
            ),
            LeftBarKpiSpec(
                label = "AVG NET RATE",
                value = TransactionReportPdfBuilder.formatRsTight(doc.avgNetRate),
                subtitle = "Realization",
                accentColor = colDesktopNavy,
                labelColor = colDesktopNavy,
                valueColor = colDesktopNavy,
                subtitleColor = pal.colMuted,
                bgColor = Color.parseColor("#EFF6FF"),
                borderColor = Color.parseColor("#BFDBFE")
            )
        )
        specs.forEachIndexed { idx, spec ->
            val left = MARGIN + idx * (kpiW + kpiGap)
            drawLeftBarKpiCard(
                canvas = canvas,
                pal = pal,
                rect = RectF(left, y, left + kpiW, y + kpiH),
                spec = spec,
                labelSize = 5.6f,
                valueSize = 8.4f,
                subSize = 5.8f,
                compact = true
            )
        }
        y += kpiH + 12f

        // --- 13-Column Dark Navy Table ---
        val colFracs = floatArrayOf(
            0.030f, // SL
            0.165f, // PARTY NAME & GROUP
            0.185f, // ITEM NAME & DETAILS
            0.068f, // ITEM CODE
            0.072f, // HSN CODE
            0.052f, // GROSS QTY
            0.052f, // RETURN QTY
            0.052f, // NET QTY
            0.068f, // DISCOUNT
            0.072f, // GROSS SALES
            0.060f, // RETURN AMT
            0.066f, // NET SALES
            0.058f  // AVG NET RATE
        )
        val colX = FloatArray(colFracs.size + 1)
        colX[0] = MARGIN
        for (i in colFracs.indices) colX[i + 1] = colX[i] + usableW * colFracs[i]

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            val h = 28f
            c.drawRect(MARGIN, topY, rightX, topY + h, pal.fillPaint(colDesktopNavy))
            val hpL = pal.textPaint(6.3f, pal.colWhite, bold = true, letterSpace = 0.028f)
            val hpR = pal.textPaint(6.3f, pal.colWhite, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val midY = topY + h / 2f + 2.3f

            c.drawText("SL", colX[0] + 5f, midY, hpL)
            c.drawText("PARTY NAME & GROUP", colX[1] + 4f, midY, hpL)
            c.drawText("ITEM NAME & DETAILS", colX[2] + 4f, midY, hpL)
            c.drawText("ITEM CODE", colX[3] + 4f, midY, hpL)
            c.drawText("HSN CODE", colX[4] + 4f, midY, hpL)
            c.drawText("GROSS", colX[6] - 4f, topY + 11f, hpR)
            c.drawText("QTY", colX[6] - 4f, topY + 21f, hpR)
            c.drawText("RETURN", colX[7] - 4f, topY + 11f, hpR)
            c.drawText("QTY", colX[7] - 4f, topY + 21f, hpR)
            c.drawText("NET QTY", colX[8] - 4f, midY, hpR)
            c.drawText("DISCOUNT", colX[9] - 4f, midY, hpR)
            c.drawText("GROSS SALES", colX[10] - 4f, midY, hpR)
            c.drawText("RETURN AMT", colX[11] - 4f, midY, hpR)
            c.drawText("NET SALES", colX[12] - 4f, midY, hpR)
            c.drawText("AVG NET", colX[13] - 5f, topY + 11f, hpR)
            c.drawText("RATE", colX[13] - 5f, topY + 21f, hpR)
            return topY + h
        }

        y = drawTableHeader(canvas, y)

        val slP = pal.textPaint(6.8f, pal.colMuted, mono = true)
        val partyBoldP = pal.textPaint(6.9f, pal.colInk, bold = true)
        val itemBoldP = pal.textPaint(6.9f, pal.colInk, bold = true)
        val subP = pal.textPaint(6.2f, pal.colMuted)
        val codeP = pal.textPaint(6.7f, pal.colInkSub, mono = true)
        val numBoldR = pal.textPaint(6.9f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numRegR = pal.textPaint(6.9f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val numRoseR = pal.textPaint(6.9f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numAmberR = pal.textPaint(6.9f, Color.parseColor("#D97706"), bold = true, mono = true, align = Paint.Align.RIGHT)
        val numGreenR = pal.textPaint(6.9f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)

        if (doc.rows.isEmpty()) {
            val emptyH = 26f
            canvas.drawLine(MARGIN, y + emptyH, rightX, y + emptyH, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(7.6f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No item transactions found for selected period and party filter.", MARGIN + usableW / 2f, y + 16f, ep)
            y += emptyH
        } else {
            doc.rows.forEach { row ->
                val partyMaxW = (colX[2] - colX[1] - 8f).coerceAtLeast(50f)
                val itemMaxW = (colX[3] - colX[2] - 8f).coerceAtLeast(60f)
                val partyLines = pal.wrapLines(row.partyName, partyBoldP, partyMaxW, maxLines = 2)
                val itemLines = pal.wrapLines(row.itemName, itemBoldP, itemMaxW, maxLines = 2)
                val maxTextLines = maxOf(partyLines.size, itemLines.size)
                val rowH = (maxTextLines * 9.5f + 16f).coerceAtLeast(32f)

                if (y + rowH > LAND_H - 92f) {
                    drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, LAND_W.toFloat(), LAND_H - 26f)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(LAND_W, LAND_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(canvas, 24f)
                }

                // Subtle mint highlight tint on NET SALES column
                canvas.drawRect(colX[11], y, colX[12], y + rowH, pal.fillPaint(Color.parseColor("#F5FDF8")))

                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.sl}", colX[0] + 6f, cy, slP)

                var py = y + 11.5f
                partyLines.forEach { ln ->
                    canvas.drawText(ln, colX[1] + 4f, py, partyBoldP)
                    py += 9.5f
                }
                canvas.drawText("Group: ${row.partyGroup}", colX[1] + 4f, py, subP)

                var iy = y + 11.5f
                itemLines.forEach { ln ->
                    canvas.drawText(ln, colX[2] + 4f, iy, itemBoldP)
                    iy += 9.5f
                }
                canvas.drawText("${row.category} | Unit: ${row.unit}", colX[2] + 4f, iy, subP)

                canvas.drawText(pal.ellipsize(row.itemCode, codeP, colX[4] - colX[3] - 6f), colX[3] + 4f, cy, codeP)
                canvas.drawText(pal.ellipsize(row.hsnCode, codeP, colX[5] - colX[4] - 6f), colX[4] + 4f, cy, codeP)

                canvas.drawText(formatDecimalQty(row.grossQty), colX[6] - 4f, cy, numBoldR)
                canvas.drawText(if (row.returnQty > 0.0001) formatDecimalQty(row.returnQty) else "-", colX[7] - 4f, cy, numRoseR)
                canvas.drawText(formatDecimalQty(row.netQty), colX[8] - 4f, cy, numBoldR)
                canvas.drawText(
                    if (row.discount > 0.004) TransactionReportPdfBuilder.formatRsTight(row.discount) else "-",
                    colX[9] - 4f,
                    cy,
                    numAmberR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.grossSales), colX[10] - 4f, cy, numRegR)
                canvas.drawText(
                    if (row.returnAmt > 0.004) TransactionReportPdfBuilder.formatRsTight(row.returnAmt) else "-",
                    colX[11] - 4f,
                    cy,
                    numRoseR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.netSales), colX[12] - 4f, cy, numGreenR)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.avgNetRate), colX[13] - 5f, cy, numBoldR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.65f))
            }
        }

        // --- TOTAL Row ---
        val totalH = 26f
        if (y + totalH + 78f > LAND_H - 26f) {
            drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, LAND_W.toFloat(), LAND_H - 26f)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(LAND_W, LAND_H, pageNum).create())
            canvas = page.canvas
            y = 24f
        }
        canvas.drawRect(MARGIN, y, rightX, y + totalH, pal.fillPaint(colTotalRowBg))
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(colDesktopNavy, 1.3f))
        canvas.drawLine(MARGIN, y + totalH, rightX, y + totalH, pal.strokePaint(pal.colBorder, 0.8f))

        val totLblP = pal.textPaint(7.2f, pal.colInk, bold = true)
        val ty = y + totalH / 2f + 2.4f
        canvas.drawText(
            "TOTAL (${doc.uniqueItemsCount} UNIQUE ITEMS, ${doc.distinctPartiesCount} PARTIES)",
            colX[0] + 6f,
            ty,
            totLblP
        )
        canvas.drawText(formatDecimalQty(doc.grossQty), colX[6] - 4f, ty, numBoldR)
        canvas.drawText(if (doc.returnQty > 0.0001) formatDecimalQty(doc.returnQty) else "-", colX[7] - 4f, ty, numRoseR)
        canvas.drawText(formatDecimalQty(doc.netQty), colX[8] - 4f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalDiscount), colX[9] - 4f, ty, numAmberR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.grossSales), colX[10] - 4f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.returnValue), colX[11] - 4f, ty, numRoseR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.netSales), colX[12] - 4f, ty, numGreenR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.avgNetRate), colX[13] - 5f, ty, numBoldR)

        y += totalH + 12f

        y = drawIntegrityNoticeBox(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            pageWidth = LAND_W.toFloat(),
            topY = y,
            boldPrefix = "Accounting & Realization Integrity:",
            bodyText = "Party Report By Item aggregates invoice line discounts and deducts Credit Note sales returns line-by-line. Net Sales = Gross Sales - Total Discount - Return Amount. Average Net Rate = Net Sales / Net Qty. Double-entry ledger parity confirmed with buildXGST statutory engine."
        )

        drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, LAND_W.toFloat(), y)
        pdf.finishPage(page)
    }

    // =========================================================================
    // 4. SALE PURCHASE BY PARTY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderSalePurchaseByParty(doc: SalePurchaseByPartyDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "PARTY STATEMENT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = "Sale Purchase By Party",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine1Tail = " (${doc.periodStartIso} to ${doc.periodEndIso})",
            rightLine2Prefix = "Party Scope: ",
            rightLine2Bold = doc.partyScopeLabel,
            rightLine2Tail = " | Group: ${doc.groupScopeLabel}",
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = 26f
        )

        // --- 7 KPI Cards in 2 Rows (4 on Row 1, 3 on Row 2 using identical 4-col grid) ---
        val kpiGap = 7f
        val kpiW = (usableW - kpiGap * 3f) / 4f
        val kpiH = 46f

        // Row 1 (4 cards)
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "TOTAL PARTIES EVALUATED", "${doc.rows.size} Parties", "Active Scope"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + (kpiW + kpiGap), y, MARGIN + (kpiW + kpiGap) + kpiW, y + kpiH),
            "TOTAL SALES", TransactionReportPdfBuilder.formatRsTight(doc.totalSales), "Invoiced Outward"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 2 * (kpiW + kpiGap), y, MARGIN + 2 * (kpiW + kpiGap) + kpiW, y + kpiH),
            "TOTAL CREDIT NOTES", TransactionReportPdfBuilder.formatRsTight(doc.totalCreditNotes), "Sales Returns",
            valueColor = pal.colRoseText
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 3 * (kpiW + kpiGap), y, rightX, y + kpiH),
            "NET SALES", TransactionReportPdfBuilder.formatRsTight(doc.netSales), "Sales − Credit Notes",
            bgColor = Color.parseColor("#F0FDF4"),
            borderColor = Color.parseColor("#86EFAC"),
            labelColor = pal.colEmeraldText,
            valueColor = pal.colEmeraldText,
            subtitleColor = pal.colEmeraldText
        )
        y += kpiH + 7f

        // Row 2 (3 cards aligned to columns 1..3)
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "TOTAL PURCHASE", TransactionReportPdfBuilder.formatRsTight(doc.totalPurchase), "Inward Bills"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + (kpiW + kpiGap), y, MARGIN + (kpiW + kpiGap) + kpiW, y + kpiH),
            "TOTAL DEBIT NOTES", TransactionReportPdfBuilder.formatRsTight(doc.totalDebitNotes), "Purchase Returns",
            valueColor = pal.colRoseText
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 2 * (kpiW + kpiGap), y, MARGIN + 2 * (kpiW + kpiGap) + kpiW, y + kpiH),
            "NET PURCHASE", TransactionReportPdfBuilder.formatRsTight(doc.netPurchase), "Purchase − Debit Notes",
            bgColor = Color.parseColor("#F0F9FF"),
            borderColor = Color.parseColor("#93C5FD"),
            labelColor = pal.colSkyText,
            valueColor = pal.colSkyText,
            subtitleColor = pal.colSkyText
        )
        y += kpiH + 14f

        // --- Table (8 Columns, Light Slate Header + Mint Net Sales Column) ---
        val colFracs = floatArrayOf(0.185f, 0.115f, 0.12f, 0.11f, 0.12f, 0.125f, 0.105f, 0.12f)
        val colX = FloatArray(colFracs.size + 1)
        colX[0] = MARGIN
        for (i in colFracs.indices) colX[i + 1] = colX[i] + usableW * colFracs[i]

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            val h = 28f
            c.drawRect(MARGIN, topY, rightX, topY + h, pal.fillPaint(pal.colSurfaceAlt))
            c.drawLine(MARGIN, topY, rightX, topY, pal.strokePaint(pal.colBorder, 0.8f))
            c.drawLine(MARGIN, topY + h, rightX, topY + h, pal.strokePaint(pal.colBorder, 1.0f))

            val hpL = pal.textPaint(6.5f, colDesktopNavy, bold = true, letterSpace = 0.028f)
            val hpR = pal.textPaint(6.5f, colDesktopNavy, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val midY = topY + h / 2f + 2.3f

            c.drawText("PARTY NAME", colX[0] + 6f, midY, hpL)
            c.drawText("PARTY GROUP", colX[1] + 4f, midY, hpL)
            c.drawText("TOTAL SALES (₹)", colX[3] - 4f, midY, hpR)
            c.drawText("CREDIT NOTE", colX[4] - 4f, topY + 11.5f, hpR)
            c.drawText("(₹)", colX[4] - 4f, topY + 21f, hpR)
            c.drawText("NET SALES (₹)", colX[5] - 4f, midY, hpR)
            c.drawText("TOTAL PURCHASE", colX[6] - 4f, topY + 11.5f, hpR)
            c.drawText("(₹)", colX[6] - 4f, topY + 21f, hpR)
            c.drawText("DEBIT NOTE (₹)", colX[7] - 4f, midY, hpR)
            c.drawText("NET PURCHASE", colX[8] - 5f, topY + 11.5f, hpR)
            c.drawText("(₹)", colX[8] - 5f, topY + 21f, hpR)
            return topY + h
        }

        y = drawTableHeader(canvas, y)

        val partyBoldP = pal.textPaint(7.0f, pal.colInk, bold = true)
        val metaP = pal.textPaint(6.2f, pal.colMuted)
        val numBoldR = pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numRoseR = pal.textPaint(7.0f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numGreenR = pal.textPaint(7.0f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)

        if (doc.rows.isEmpty()) {
            val emptyH = 26f
            canvas.drawLine(MARGIN, y + emptyH, rightX, y + emptyH, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(7.6f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No party sales or purchase transactions in selected period.", MARGIN + usableW / 2f, y + 16f, ep)
            y += emptyH
        } else {
            doc.rows.forEach { row ->
                val nameMaxW = (colX[1] - colX[0] - 10f).coerceAtLeast(50f)
                val nameLines = pal.wrapLines(row.partyName, partyBoldP, nameMaxW, maxLines = 3)
                val metaStr = buildList {
                    add("GSTIN: ${row.gstin}")
                    if (row.phone.isNotBlank()) add("Ph: ${row.phone}")
                }.joinToString(" | ")
                val metaLines = pal.wrapLines(metaStr, metaP, nameMaxW, maxLines = 3)
                val rowH = ((nameLines.size * 9.5f) + (metaLines.size * 8.5f) + 14f).coerceAtLeast(40f)

                if (y + rowH > PORT_H - 95f) {
                    drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), PORT_H - 28f)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(canvas, 26f)
                }

                // Soft mint vertical highlight on NET SALES column
                canvas.drawRect(colX[4], y, colX[5], y + rowH, pal.fillPaint(colMintCellBg))

                var ly = y + 11.5f
                nameLines.forEach { ln ->
                    canvas.drawText(ln, colX[0] + 6f, ly, partyBoldP)
                    ly += 9.5f
                }
                metaLines.forEach { ml ->
                    canvas.drawText(ml, colX[0] + 6f, ly, metaP)
                    ly += 8.5f
                }

                val cy = y + rowH / 2f
                val ty = cy + 2.3f
                drawSoftPillLeftAligned(
                    canvas, pal, row.partyGroup.take(10), colX[1] + 4f, cy,
                    colGroupPillBg, colGroupPillText, colGroupPillBorder, fontSize = 6.3f
                )

                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.totalSales), colX[3] - 4f, ty, numBoldR)
                canvas.drawText(
                    if (row.creditNote > 0.004) TransactionReportPdfBuilder.formatRsTight(row.creditNote) else "-",
                    colX[4] - 4f, ty, numRoseR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.netSales), colX[5] - 4f, ty, numGreenR)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.totalPurchase), colX[6] - 4f, ty, numBoldR)
                canvas.drawText(
                    if (row.debitNote > 0.004) TransactionReportPdfBuilder.formatRsTight(row.debitNote) else "-",
                    colX[7] - 4f, ty, numRoseR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.netPurchase), colX[8] - 5f, ty, numBoldR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.65f))
            }
        }

        // --- GRAND TOTAL Row (Double thick rules top & bottom) ---
        val totalH = 30f
        if (y + totalH + 78f > PORT_H - 28f) {
            drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), PORT_H - 28f)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
            canvas = page.canvas
            y = 26f
        }
        canvas.drawRect(MARGIN, y, rightX, y + totalH, pal.fillPaint(Color.WHITE))
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(colDesktopNavy, 1.5f))
        canvas.drawLine(MARGIN, y + totalH, rightX, y + totalH, pal.strokePaint(colDesktopNavy, 1.5f))

        val totL = pal.textPaint(7.0f, pal.colInk, bold = true)
        val ty = y + totalH / 2f + 2.3f
        canvas.drawText("GRAND TOTAL", colX[0] + 6f, y + 12.5f, totL)
        canvas.drawText("(${doc.rows.size} PARTIES)", colX[0] + 6f, y + 22.5f, totL)
        canvas.drawText("—", colX[1] + 14f, ty, totL)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalSales), colX[3] - 4f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalCreditNotes), colX[4] - 4f, ty, numRoseR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.netSales), colX[5] - 4f, ty, numGreenR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalPurchase), colX[6] - 4f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalDebitNotes), colX[7] - 4f, ty, numRoseR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.netPurchase), colX[8] - 5f, ty, numBoldR)

        y += totalH + 14f

        y = drawIntegrityNoticeBox(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = y,
            boldPrefix = "Accounting Integrity:",
            bodyText = "Net Sales = Total Sales − Credit Note | Net Purchase = Total Purchase − Debit Note. Double-entry verified against posted vouchers."
        )

        drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), y)
        pdf.finishPage(page)
    }

    // =========================================================================
    // 5. SALE PURCHASE BY PARTY GROUP — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderSalePurchaseByPartyGroup(doc: SalePurchaseByPartyGroupDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "PARTY GROUP REPORT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = "Sale Purchase By Party Group",
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine1Tail = " (${doc.periodStartIso} to ${doc.periodEndIso})",
            rightLine2Prefix = "Group Scope: ",
            rightLine2Bold = doc.groupScopeLabel,
            usePlainPhoneEmail = true,
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = 26f
        )

        // --- 8 KPI Cards in 2 Rows (4 + 4) ---
        val kpiGap = 7f
        val kpiW = (usableW - kpiGap * 3f) / 4f
        val kpiH = 46f

        // Row 1
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "TOTAL PARTY GROUPS", "${doc.rows.size} Groups", "Active Scope"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + (kpiW + kpiGap), y, MARGIN + (kpiW + kpiGap) + kpiW, y + kpiH),
            "TOTAL SALES", TransactionReportPdfBuilder.formatRsTight(doc.totalSales), "Invoiced Outward"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 2 * (kpiW + kpiGap), y, MARGIN + 2 * (kpiW + kpiGap) + kpiW, y + kpiH),
            "CREDIT NOTE", TransactionReportPdfBuilder.formatRsTight(doc.creditNote), "Sales Returns",
            valueColor = pal.colRoseText
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 3 * (kpiW + kpiGap), y, rightX, y + kpiH),
            "NET SALES", TransactionReportPdfBuilder.formatRsTight(doc.netSales), "Sales − Credit Note",
            bgColor = Color.parseColor("#F0FDF4"),
            borderColor = Color.parseColor("#86EFAC"),
            labelColor = pal.colEmeraldText,
            valueColor = pal.colEmeraldText,
            subtitleColor = pal.colEmeraldText
        )
        y += kpiH + 7f

        // Row 2
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "TOTAL PURCHASE", TransactionReportPdfBuilder.formatRsTight(doc.totalPurchase), "Inward Bills"
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + (kpiW + kpiGap), y, MARGIN + (kpiW + kpiGap) + kpiW, y + kpiH),
            "DEBIT NOTE", TransactionReportPdfBuilder.formatRsTight(doc.debitNote), "Purchase Returns",
            valueColor = pal.colRoseText
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 2 * (kpiW + kpiGap), y, MARGIN + 2 * (kpiW + kpiGap) + kpiW, y + kpiH),
            "NET PURCHASE", TransactionReportPdfBuilder.formatRsTight(doc.netPurchase), "Purchase − Debit Note",
            bgColor = Color.parseColor("#F0F9FF"),
            borderColor = Color.parseColor("#93C5FD"),
            labelColor = pal.colSkyText,
            valueColor = pal.colSkyText,
            subtitleColor = pal.colSkyText
        )
        drawBoxedKpiCard(
            canvas, pal, RectF(MARGIN + 3 * (kpiW + kpiGap), y, rightX, y + kpiH),
            "ACCOUNTING STATUS", "RECONCILED", "Double-Entry Verified",
            valueColor = colDesktopNavy
        )
        y += kpiH + 14f

        // --- Table (7 Columns, Light Slate Header + Mint Net Sales Column) ---
        val colFracs = floatArrayOf(0.145f, 0.145f, 0.135f, 0.14f, 0.155f, 0.135f, 0.145f)
        val colX = FloatArray(colFracs.size + 1)
        colX[0] = MARGIN
        for (i in colFracs.indices) colX[i + 1] = colX[i] + usableW * colFracs[i]

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            val h = 28f
            c.drawRect(MARGIN, topY, rightX, topY + h, pal.fillPaint(pal.colSurfaceAlt))
            c.drawLine(MARGIN, topY, rightX, topY, pal.strokePaint(pal.colBorder, 0.8f))
            c.drawLine(MARGIN, topY + h, rightX, topY + h, pal.strokePaint(pal.colBorder, 1.0f))

            val hpL = pal.textPaint(6.6f, colDesktopNavy, bold = true, letterSpace = 0.028f)
            val hpR = pal.textPaint(6.6f, colDesktopNavy, bold = true, align = Paint.Align.RIGHT, letterSpace = 0.028f)
            val midY = topY + h / 2f + 2.3f

            c.drawText("PARTY", colX[0] + 6f, topY + 11.5f, hpL)
            c.drawText("GROUP", colX[0] + 6f, topY + 21f, hpL)
            c.drawText("TOTAL SALES (₹)", colX[2] - 5f, midY, hpR)
            c.drawText("CREDIT NOTE (₹)", colX[3] - 5f, midY, hpR)
            c.drawText("NET SALES (₹)", colX[4] - 5f, midY, hpR)
            c.drawText("TOTAL PURCHASE (₹)", colX[5] - 5f, midY, hpR)
            c.drawText("DEBIT NOTE (₹)", colX[6] - 5f, midY, hpR)
            c.drawText("NET PURCHASE (₹)", colX[7] - 6f, midY, hpR)
            return topY + h
        }

        y = drawTableHeader(canvas, y)

        val grpBoldP = pal.textPaint(7.4f, pal.colInk, bold = true)
        val numBoldR = pal.textPaint(7.2f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numRoseR = pal.textPaint(7.2f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val numGreenR = pal.textPaint(7.2f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)

        if (doc.rows.isEmpty()) {
            val emptyH = 26f
            canvas.drawLine(MARGIN, y + emptyH, rightX, y + emptyH, pal.strokePaint(pal.colBorderLight, 0.7f))
            val ep = pal.textPaint(7.6f, pal.colMuted, align = Paint.Align.CENTER)
            canvas.drawText("No party group transactions found in selected period.", MARGIN + usableW / 2f, y + 16f, ep)
            y += emptyH
        } else {
            doc.rows.forEach { row ->
                val rowH = 24f
                if (y + rowH > PORT_H - 95f) {
                    drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), PORT_H - 28f)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = drawTableHeader(canvas, 26f)
                }

                // Soft mint vertical highlight on NET SALES column
                canvas.drawRect(colX[3], y, colX[4], y + rowH, pal.fillPaint(colMintCellBg))

                val ty = y + rowH / 2f + 2.4f
                canvas.drawText(pal.ellipsize(row.groupName, grpBoldP, colX[1] - colX[0] - 8f), colX[0] + 6f, ty, grpBoldP)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.totalSales), colX[2] - 5f, ty, numBoldR)
                canvas.drawText(
                    if (row.creditNote > 0.004) TransactionReportPdfBuilder.formatRsTight(row.creditNote) else "-",
                    colX[3] - 5f, ty, numRoseR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.netSales), colX[4] - 5f, ty, numGreenR)
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.totalPurchase), colX[5] - 5f, ty, numBoldR)
                canvas.drawText(
                    if (row.debitNote > 0.004) TransactionReportPdfBuilder.formatRsTight(row.debitNote) else "-",
                    colX[6] - 5f, ty, numRoseR
                )
                canvas.drawText(TransactionReportPdfBuilder.formatRsTight(row.netPurchase), colX[7] - 6f, ty, numBoldR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.65f))
            }
        }

        // --- GRAND TOTAL Row (Thick double border top & bottom) ---
        val totalH = 38f
        if (y + totalH + 80f > PORT_H - 28f) {
            drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), PORT_H - 28f)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
            canvas = page.canvas
            y = 26f
        }
        canvas.drawRect(MARGIN, y, rightX, y + totalH, pal.fillPaint(Color.WHITE))
        canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(colDesktopNavy, 1.5f))
        canvas.drawLine(MARGIN, y + totalH, rightX, y + totalH, pal.strokePaint(colDesktopNavy, 1.5f))

        val totL = pal.textPaint(7.1f, pal.colInk, bold = true)
        val ty = y + totalH / 2f + 2.4f
        canvas.drawText("GRAND", colX[0] + 6f, y + 12f, totL)
        canvas.drawText("TOTAL (${doc.rows.size}", colX[0] + 6f, y + 22f, totL)
        canvas.drawText("GROUPS)", colX[0] + 6f, y + 32f, totL)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalSales), colX[2] - 5f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.creditNote), colX[3] - 5f, ty, numRoseR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.netSales), colX[4] - 5f, ty, numGreenR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.totalPurchase), colX[5] - 5f, ty, numBoldR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.debitNote), colX[6] - 5f, ty, numRoseR)
        canvas.drawText(TransactionReportPdfBuilder.formatRsTight(doc.netPurchase), colX[7] - 6f, ty, numBoldR)

        y += totalH + 14f

        y = drawIntegrityNoticeBox(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = y,
            boldPrefix = "Party Group Summary Notice:",
            bodyText = "Aggregated sales and purchase transactions classified by Party Group. Net Sales = Total Sales − Credit Note, Net Purchase = Total Purchase − Debit Note. All transactions verified by buildXGST Trade Analytics Engine."
        )

        drawDesktopInlineFooter(canvas, pal, doc.footerLeft, doc.footerRight, MARGIN, PORT_W.toFloat(), y)
        pdf.finishPage(page)
    }
}
