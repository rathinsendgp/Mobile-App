package com.example.util.reports

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.ui.screens.reports.formatDecimalQty
import com.example.util.reports.ItemStockReportPdfRendererPart1.ColDef
import com.example.util.reports.ItemStockReportPdfRendererPart1.MARGIN
import com.example.util.reports.ItemStockReportPdfRendererPart1.PORT_H
import com.example.util.reports.ItemStockReportPdfRendererPart1.PORT_W
import com.example.util.reports.ItemStockReportPdfRendererPart1.RichKpiSpec
import com.example.util.reports.ItemStockReportPdfRendererPart1.colBounds
import com.example.util.reports.ItemStockReportPdfRendererPart1.colRoyalBlue
import com.example.util.reports.ItemStockReportPdfRendererPart1.colSubSlate
import com.example.util.reports.ItemStockReportPdfRendererPart1.colTotalTopRule
import com.example.util.reports.ItemStockReportPdfRendererPart1.drawMultiLineTableHeader
import com.example.util.reports.ItemStockReportPdfRendererPart1.drawRichKpiStrip
import com.example.util.reports.ItemStockReportPdfRendererPart1.drawScopePillBar
import com.example.util.reports.ItemStockReportPdfRendererPart1.drawSoftKpiStrip
import com.example.util.reports.ItemStockReportPdfRendererPart1.drawSubStyleBMasthead
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colDesktopNavy
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeBg
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.colSoftBadgeText
import com.example.util.reports.PartyReportStatementAndPnlPdfRenderer.drawPartyWindowsMasthead
import com.example.util.reports.TransactionReportPdfBuilder.formatRsTight
import java.util.Locale

/**
 * Windows-parity PDF renderers (Part 2: Reports 6..9):
 *  6. Item Wise Profit And Loss — A4 Portrait (595 x 842)
 *  7. Category Wise Profit & Loss — A4 Portrait (595 x 842)
 *  8. Sales / Purchase Item Report By Party — A4 Portrait (595 x 842)
 *  9. Item Wise Discount — A4 Portrait (595 x 842)
 */
internal object ItemStockReportPdfRendererPart2 {

    // =========================================================================
    // 6. ITEM WISE PROFIT AND LOSS — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderItemWisePnl(doc: ItemWisePnlReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.036f, Paint.Align.CENTER),
            ColDef(listOf("ITEM", "NAME", "& SKU"), 0.140f, Paint.Align.LEFT),
            ColDef(listOf("SOLD QTY"), 0.088f, Paint.Align.CENTER),
            ColDef(listOf("GROSS SALES", "(₹)"), 0.125f, Paint.Align.RIGHT),
            ColDef(listOf("DISCOUNT (₹)"), 0.115f, Paint.Align.RIGHT),
            ColDef(listOf("NET SALES (₹)"), 0.122f, Paint.Align.RIGHT),
            ColDef(listOf("COST OF", "GOODS (₹)"), 0.122f, Paint.Align.RIGHT),
            ColDef(listOf("GROSS PROFIT", "(₹)"), 0.127f, Paint.Align.RIGHT),
            ColDef(listOf("PROFIT", "MARGIN (%)"), 0.125f, Paint.Align.CENTER)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawHeader(canvas: Canvas, topY: Float): Float {
            val rect = RectF(MARGIN, topY, rightX, topY + 28f)
            canvas.drawRoundRect(rect, 3f, 3f, pal.fillPaint(pal.colNavyDark))
            cols.forEachIndexed { idx, col ->
                val (l, r) = bounds[idx]
                val p = pal.textPaint(6.0f, pal.colWhite, bold = true, align = col.align, letterSpace = 0.028f)
                val lines = col.labelLines
                val totalH = (lines.size - 1) * 7.6f
                val firstY = rect.centerY() - totalH / 2f + 2.1f
                lines.forEachIndexed { li, line ->
                    val x = when (col.align) {
                        Paint.Align.CENTER -> (l + r) / 2f
                        Paint.Align.RIGHT -> r - 4f
                        Paint.Align.LEFT -> l + 4f
                    }
                    canvas.drawText(line, x, firstY + li * 7.6f, p)
                }
            }
            return rect.bottom
        }

        fun drawSummaryTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 28f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.1f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 1.0f))

            val lblP = pal.textPaint(6.8f, pal.colInk, bold = true)
            canvas.drawText("SUMMARY", bounds[1].first + 4f, rect.centerY() - 1f, lblP)
            canvas.drawText("TOTAL:", bounds[1].first + 4f, rect.centerY() + 7.5f, lblP)

            val cy = rect.centerY() + 2.3f
            val amberCol = Color.parseColor("#D97706")
            val profitCol = if (doc.grossProfit >= 0.0) pal.colEmeraldText else pal.colRoseText

            canvas.drawText("${formatDecimalQty(doc.totalUnitsSold)} Units", (bounds[2].first + bounds[2].second) / 2f, cy, pal.textPaint(6.8f, pal.colInk, bold = true, align = Paint.Align.CENTER))
            canvas.drawText(formatRsTight(doc.totalGrossSales), bounds[3].second - 4f, cy, pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalDiscountGiven), bounds[4].second - 4f, cy, pal.textPaint(6.8f, amberCol, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.netSalesTurnover), bounds[5].second - 4f, cy, pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalCogs), bounds[6].second - 4f, cy, pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.grossProfit), bounds[7].second - 4f, cy, pal.textPaint(6.8f, profitCol, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(String.format(Locale.US, "%.1f%%", doc.grossMarginPct), (bounds[8].first + bounds[8].second) / 2f, cy, pal.textPaint(6.9f, profitCol, bold = true, mono = true, align = Paint.Align.CENTER))
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        // Dark masthead matching Item_Wise_Profit_Loss_All screenshot
        var y = 24f
        val namePaint = pal.textPaint(14.5f, pal.colInk, bold = true)
        val metaPaint = pal.textPaint(7.2f, colSubSlate)
        val maxLeftW = usableW * 0.56f
        canvas.drawText(pal.ellipsize(doc.company.name, namePaint, maxLeftW), MARGIN, y + 12f, namePaint)
        var leftY = y + 23f
        if (doc.company.gstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${doc.company.gstin}", MARGIN, leftY, metaPaint)
            leftY += 10f
        }
        if (doc.company.address.isNotBlank()) {
            canvas.drawText(pal.ellipsize(doc.company.address, metaPaint, maxLeftW), MARGIN, leftY, metaPaint)
            leftY += 10f
        }
        val phEmail = buildList {
            if (doc.company.phone.isNotBlank()) add("Ph: ${doc.company.phone}")
            if (doc.company.email.isNotBlank()) add("Email: ${doc.company.email}")
        }.joinToString(" | ")
        if (phEmail.isNotBlank()) {
            canvas.drawText(pal.ellipsize(phEmail, metaPaint, maxLeftW), MARGIN, leftY, metaPaint)
            leftY += 8f
        }

        val pillRect = pal.drawDarkPillBadge(canvas, "FINANCIAL REPORT", rightX, y, height = 16.5f, fontSize = 6.8f)
        val titleP = pal.textPaint(12.2f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
        canvas.drawText("Item Wise Profit And Loss", rightX, pillRect.bottom + 14.5f, titleP)
        val genP = pal.textPaint(7.2f, colSubSlate, align = Paint.Align.RIGHT)
        canvas.drawText("Generated: ${doc.generatedDateShort}", rightX, pillRect.bottom + 25.5f, genP)

        val divY = maxOf(leftY + 3f, pillRect.bottom + 32f)
        canvas.drawLine(MARGIN, divY, rightX, divY, pal.strokePaint(pal.colNavyDark, 1.8f))
        y = divY + 10f

        // Scope bar
        val scopeRect = RectF(MARGIN, y, rightX, y + 21f)
        canvas.drawRoundRect(scopeRect, 3.5f, 3.5f, pal.fillPaint(pal.colSurfaceSoft))
        canvas.drawRoundRect(scopeRect, 3.5f, 3.5f, pal.strokePaint(pal.colBorderLight, 0.7f))
        val sBold = pal.textPaint(6.6f, pal.colInk, bold = true)
        val sNorm = pal.textPaint(6.6f, pal.colInkSub)
        val colStep = usableW / 4f
        val scopeItems = listOf(
            "Period: " to "${doc.periodPreset} (${doc.periodStartIso} to ${doc.periodEndIso})",
            "Category: " to doc.categoryScopeLabel,
            "Item Scope: " to doc.itemScopeLabel,
            "Evaluated Items: " to "${doc.totalItemsTraded}"
        )
        scopeItems.forEachIndexed { idx, (lbl, valStr) ->
            val sx = if (idx == 0) MARGIN + 7f else MARGIN + idx * colStep + 20f * (if (idx == 1) 1.1f else if (idx == 2) 0.7f else 0.3f)
            val maxAvail = (if (idx == 0) colStep * 1.4f else colStep * 0.9f)
            val lw = sBold.measureText(lbl)
            canvas.drawText(lbl, sx, scopeRect.centerY() + 2.2f, sBold)
            canvas.drawText(pal.ellipsize(valStr, sNorm, (maxAvail - lw).coerceAtLeast(20f)), sx + lw, scopeRect.centerY() + 2.2f, sNorm)
        }
        y = scopeRect.bottom + 9f

        // 5 KPI cards (4 in row 1, 1 in row 2)
        val kpiGap = 8f
        val kpiW = (usableW - kpiGap * 3f) / 4f
        val kpiH = 38f
        val amberCol = Color.parseColor("#D97706")
        val row1 = listOf(
            Triple("TOTAL ITEMS TRADED", "${doc.totalItemsTraded} (${formatDecimalQty(doc.totalUnitsSold)} Units)", pal.colInk) to Pair(pal.colWhite, pal.colBorder),
            Triple("TOTAL DISCOUNT GIVEN", formatRsTight(doc.totalDiscountGiven), amberCol) to Pair(pal.colAmberBg, pal.colAmberBorder),
            Triple("NET SALES TURNOVER", formatRsTight(doc.netSalesTurnover), pal.colInk) to Pair(pal.colWhite, pal.colBorder),
            Triple("COST OF GOODS (COGS)", formatRsTight(doc.totalCogs), pal.colInk) to Pair(pal.colWhite, pal.colBorder)
        )
        row1.forEachIndexed { idx, (triple, colors) ->
            val left = MARGIN + idx * (kpiW + kpiGap)
            val rect = RectF(left, y, left + kpiW, y + kpiH)
            canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.fillPaint(colors.first))
            canvas.drawRoundRect(rect, 3.5f, 3.5f, pal.strokePaint(colors.second, 0.75f))
            val lblColor = if (idx == 1) amberCol else pal.colMuted
            val lp = pal.textPaint(5.9f, lblColor, bold = true, letterSpace = 0.026f)
            val vp = pal.textPaint(9.5f, triple.third, bold = true, mono = true)
            canvas.drawText(pal.ellipsize(triple.first, lp, kpiW - 12f), rect.left + 7f, rect.top + 12.5f, lp)
            canvas.drawText(pal.ellipsize(triple.second, vp, kpiW - 12f), rect.left + 7f, rect.bottom - 9f, vp)
        }
        y += kpiH + 7f

        // Row 2 single card (Gross Profit)
        val gpPositive = doc.grossProfit >= 0.0
        val gpBg = if (gpPositive) pal.colEmeraldBg else pal.colRoseBg
        val gpBorder = if (gpPositive) pal.colEmeraldBorder else pal.colRoseBorder
        val gpColor = if (gpPositive) pal.colEmeraldText else pal.colRoseText
        val gpRect = RectF(MARGIN, y, MARGIN + kpiW, y + kpiH)
        canvas.drawRoundRect(gpRect, 3.5f, 3.5f, pal.fillPaint(gpBg))
        canvas.drawRoundRect(gpRect, 3.5f, 3.5f, pal.strokePaint(gpBorder, 0.8f))
        val gpLp = pal.textPaint(5.9f, gpColor, bold = true, letterSpace = 0.026f)
        val gpVp = pal.textPaint(9.5f, gpColor, bold = true, mono = true)
        canvas.drawText(
            pal.ellipsize("GROSS PROFIT (${String.format(Locale.US, "%.1f%%", doc.grossMarginPct)})", gpLp, kpiW - 12f),
            gpRect.left + 7f,
            gpRect.top + 12.5f,
            gpLp
        )
        canvas.drawText(pal.ellipsize(formatRsTight(doc.grossProfit), gpVp, kpiW - 12f), gpRect.left + 7f, gpRect.bottom - 9f, gpVp)

        y += kpiH + 10f
        y = drawHeader(canvas, y)

        val idxP = pal.textPaint(6.6f, pal.colMuted, align = Paint.Align.CENTER)
        val itemP = pal.textPaint(6.9f, pal.colInk, bold = true)
        val skuP = pal.textPaint(5.9f, pal.colMuted, mono = true)
        val qtyP = pal.textPaint(6.7f, pal.colInk, bold = true, align = Paint.Align.CENTER)
        val numR = pal.textPaint(6.7f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val amberR = pal.textPaint(6.7f, amberCol, mono = true, align = Paint.Align.RIGHT)
        val boldR = pal.textPaint(6.8f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 54f
        if (doc.rows.isEmpty()) {
            canvas.drawText("No item sales found in this period.", PORT_W / 2f, y + 24f, pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER))
            y += 40f
        } else {
            for (row in doc.rows) {
                val col1MaxW = (bounds[1].second - bounds[1].first - 6f).coerceAtLeast(45f)
                val nameLines = pal.wrapLines(row.itemName, itemP, col1MaxW, maxLines = 5)
                val skuLines = pal.wrapLines("SKU: ${row.sku}", skuP, col1MaxW, maxLines = 2)
                val rowH = ((nameLines.size * 9.2f) + (skuLines.size * 7.6f) + 14f).coerceAtLeast(36f)

                if (y + rowH + 30f > maxBottom) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 26f
                    y = drawHeader(canvas, y)
                }

                val cy = y + rowH / 2f + 2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                var ty = y + 12f
                nameLines.forEach { line ->
                    canvas.drawText(line, bounds[1].first + 4f, ty, itemP)
                    ty += 9.2f
                }
                skuLines.forEach { line ->
                    canvas.drawText(line, bounds[1].first + 4f, ty, skuP)
                    ty += 7.6f
                }
                canvas.drawText("${formatDecimalQty(row.soldQty)} ${row.unit}", (bounds[2].first + bounds[2].second) / 2f, cy, qtyP)
                canvas.drawText(formatRsTight(row.grossSales), bounds[3].second - 4f, cy, numR)
                canvas.drawText(formatRsTight(row.discount), bounds[4].second - 4f, cy, amberR)
                canvas.drawText(formatRsTight(row.netSales), bounds[5].second - 4f, cy, boldR)
                canvas.drawText(formatRsTight(row.cogs), bounds[6].second - 4f, cy, numR)

                val pCol = if (row.grossProfit >= 0.0) pal.colEmeraldText else pal.colRoseText
                canvas.drawText(formatRsTight(row.grossProfit), bounds[7].second - 4f, cy, pal.textPaint(6.8f, pCol, bold = true, mono = true, align = Paint.Align.RIGHT))

                val pillBg = if (row.grossProfit >= 0.0) Color.parseColor("#DCFCE7") else pal.colRoseBg
                val mCx = (bounds[8].first + bounds[8].second) / 2f
                val mRect = RectF(mCx - 19f, cy - 8f, mCx + 19f, cy + 5f)
                canvas.drawRoundRect(mRect, 3f, 3f, pal.fillPaint(pillBg))
                canvas.drawText(
                    String.format(Locale.US, "%.1f%%", row.marginPct),
                    mCx,
                    mRect.centerY() + 2.1f,
                    pal.textPaint(6.4f, pCol, bold = true, mono = true, align = Paint.Align.CENTER)
                )

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawSummaryTotalRow(canvas, y)
        val footY = afterTotal + 12f
        canvas.drawLine(MARGIN, footY - 4f, rightX, footY - 4f, pal.strokePaint(pal.colBorderLight, 0.7f))
        val noticeBold = pal.textPaint(6.2f, pal.colInkSub, bold = true)
        val noticeBody = pal.textPaint(6.2f, pal.colMuted)
        val fullNotice = "Statutory Inventory Costing & Profitability Notice: Gross Profit is calculated in compliance with Indian Accounting Standard (AS 2 / Ind AS 2) Valuation of Inventories using ${doc.valuationMethodLabel} cost basis. This document is a computer-generated financial report authenticated by buildXGST ERP."
        val nLines = pal.wrapLines(fullNotice, noticeBody, usableW, maxLines = 3)
        nLines.forEachIndexed { idx, line ->
            val ly = footY + 7f + idx * 8.6f
            val prefix = "Statutory Inventory Costing & Profitability Notice: "
            if (idx == 0 && line.startsWith(prefix)) {
                canvas.drawText(prefix, MARGIN, ly, noticeBold)
                canvas.drawText(line.removePrefix(prefix), MARGIN + noticeBold.measureText(prefix), ly, noticeBody)
            } else {
                canvas.drawText(line, MARGIN, ly, noticeBody)
            }
        }

        pdf.finishPage(page)
    }

    // =========================================================================
    // 7. CATEGORY WISE PROFIT & LOSS — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderCategoryWisePnl(doc: CategoryWisePnlReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.032f, Paint.Align.CENTER),
            ColDef(listOf("CATEGORY"), 0.118f, Paint.Align.LEFT),
            ColDef(listOf("ITEMS"), 0.068f, Paint.Align.CENTER),
            ColDef(listOf("SOLD", "QTY"), 0.062f, Paint.Align.CENTER),
            ColDef(listOf("GROSS", "SALES"), 0.095f, Paint.Align.RIGHT),
            ColDef(listOf("DISCOUNT"), 0.088f, Paint.Align.RIGHT),
            ColDef(listOf("RETURNS"), 0.082f, Paint.Align.RIGHT),
            ColDef(listOf("NET", "SALES"), 0.092f, Paint.Align.RIGHT),
            ColDef(listOf("COGS"), 0.090f, Paint.Align.RIGHT),
            ColDef(listOf("GROSS", "PROFIT"), 0.096f, Paint.Align.RIGHT),
            ColDef(listOf("GROSS", "LOSS"), 0.087f, Paint.Align.RIGHT),
            ColDef(listOf("MARGIN"), 0.090f, Paint.Align.RIGHT)
        )
        val bounds = colBounds(MARGIN, usableW, cols)
        val amberCol = Color.parseColor("#D97706")

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 23f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.2f

            val lblP = pal.textPaint(6.7f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
            val boldC = pal.textPaint(6.5f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER)
            val boldR = pal.textPaint(6.3f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
            val amberR = pal.textPaint(6.3f, amberCol, bold = true, mono = true, align = Paint.Align.RIGHT)
            val redR = pal.textPaint(6.3f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val greenR = pal.textPaint(6.3f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
            val mutedR = pal.textPaint(6.3f, pal.colMuted, bold = true, mono = true, align = Paint.Align.RIGHT)
            val mCol = if (doc.netProfitBalance >= 0.0) pal.colEmeraldText else pal.colRoseText

            canvas.drawText("TOTAL:", bounds[1].second - 4f, cy, lblP)
            canvas.drawText("${doc.totalCategories}", (bounds[2].first + bounds[2].second) / 2f, cy, boldC)
            canvas.drawText(formatDecimalQty(doc.totalSoldQty), (bounds[3].first + bounds[3].second) / 2f, cy, boldC)
            canvas.drawText(formatRsTight(doc.totalGrossSales), bounds[4].second - 3f, cy, boldR)
            canvas.drawText(formatRsTight(doc.totalDiscount), bounds[5].second - 3f, cy, amberR)
            canvas.drawText("-${formatRsTight(doc.totalReturns)}", bounds[6].second - 3f, cy, redR)
            canvas.drawText(formatRsTight(doc.totalNetSales), bounds[7].second - 3f, cy, boldR)
            canvas.drawText(formatRsTight(doc.totalCogs), bounds[8].second - 3f, cy, boldR)
            canvas.drawText(formatRsTight(doc.totalGrossProfit), bounds[9].second - 3f, cy, greenR)
            canvas.drawText(formatRsTight(doc.totalGrossLoss), bounds[10].second - 3f, cy, if (doc.totalGrossLoss > 0.004) redR else mutedR)
            canvas.drawText(String.format(Locale.US, "%.1f%%", doc.averageMarginPct), bounds[11].second - 3f, cy, pal.textPaint(6.4f, mCol, bold = true, mono = true, align = Paint.Align.RIGHT))
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "CATEGORY WISE PROFIT & LOSS",
            rightLines = listOf(
                "Category: " to doc.categoryScopeLabel,
                "Period: " to doc.periodPreset,
                "Date: " to "${doc.periodStartIso} to ${doc.periodEndIso}"
            ),
            margin = MARGIN,
            pageWidth = PORT_W.toFloat()
        )

        val profitTone = if (doc.netProfitBalance >= 0.0) pal.colEmeraldText else pal.colRoseText
        y = drawSoftKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 42f,
            cards = listOf(
                Triple("NET SALES", formatRsTight(doc.totalNetSales), pal.colInk),
                Triple("TOTAL COGS", formatRsTight(doc.totalCogs), pal.colInk),
                Triple("GROSS PROFIT", formatRsTight(doc.netProfitBalance), profitTone),
                Triple("AVERAGE MARGIN", String.format(Locale.US, "%.1f%%", doc.averageMarginPct), profitTone)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.6f)

        val idxP = pal.textPaint(6.3f, pal.colMuted, align = Paint.Align.CENTER)
        val catP = pal.textPaint(6.6f, pal.colInk, bold = true)
        val itemsP = pal.textPaint(6.2f, pal.colInkSub, align = Paint.Align.CENTER)
        val qtyP = pal.textPaint(6.4f, pal.colInk, bold = true, align = Paint.Align.CENTER)
        val numR = pal.textPaint(6.1f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val amberR = pal.textPaint(6.1f, amberCol, mono = true, align = Paint.Align.RIGHT)
        val redR = pal.textPaint(6.1f, pal.colRoseText, mono = true, align = Paint.Align.RIGHT)
        val boldR = pal.textPaint(6.2f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val greenR = pal.textPaint(6.2f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val mutedR = pal.textPaint(6.1f, pal.colMutedLight, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f
        if (doc.rows.isEmpty()) {
            canvas.drawText("No category profit data found.", PORT_W / 2f, y + 24f, pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER))
            y += 40f
        } else {
            for (row in doc.rows) {
                val rowH = 26f
                if (y + rowH + 25f > maxBottom) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.6f)
                }
                val cy = y + rowH / 2f + 2.2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                canvas.drawText(pal.ellipsize(row.category, catP, bounds[1].second - bounds[1].first - 4f), bounds[1].first + 3f, cy, catP)
                val itemCx = (bounds[2].first + bounds[2].second) / 2f
                canvas.drawText("${row.itemCount}", itemCx, y + 10.5f, itemsP)
                canvas.drawText("items", itemCx, y + 18.5f, itemsP)
                canvas.drawText(formatDecimalQty(row.soldQty), (bounds[3].first + bounds[3].second) / 2f, cy, qtyP)
                canvas.drawText(formatRsTight(row.grossSales), bounds[4].second - 3f, cy, numR)
                canvas.drawText(formatRsTight(row.discount), bounds[5].second - 3f, cy, amberR)
                canvas.drawText("-${formatRsTight(row.returns)}", bounds[6].second - 3f, cy, redR)
                canvas.drawText(formatRsTight(row.netSales), bounds[7].second - 3f, cy, boldR)
                canvas.drawText(formatRsTight(row.cogs), bounds[8].second - 3f, cy, numR)
                canvas.drawText(formatRsTight(row.grossProfit), bounds[9].second - 3f, cy, greenR)
                canvas.drawText(formatRsTight(row.grossLoss), bounds[10].second - 3f, cy, if (row.grossLoss > 0.004) redR else mutedR)
                val mc = if (row.marginPct >= 0.0) pal.colEmeraldText else pal.colRoseText
                canvas.drawText(String.format(Locale.US, "%.1f%%", row.marginPct), bounds[11].second - 3f, cy, pal.textPaint(6.2f, mc, bold = true, mono = true, align = Paint.Align.RIGHT))

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Generated via buildXGST Accounting Suite • Confidential & Proprietary • ${doc.generatedDateShort}",
            PORT_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }

    // =========================================================================
    // 8. SALES / PURCHASE ITEM REPORT BY PARTY — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderItemReportByParty(doc: ItemReportByPartyReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val isP = doc.isPurchase
        val cols = listOf(
            ColDef(listOf("#"), 0.036f, Paint.Align.CENTER),
            ColDef(listOf(if (isP) "SUPPLIER / PARTY NAME &" else "CUSTOMER / PARTY NAME &", "DETAILS"), 0.215f, Paint.Align.LEFT),
            ColDef(listOf("PARTY GROUP"), 0.105f, Paint.Align.LEFT),
            ColDef(listOf("ITEM", "NAME"), 0.130f, Paint.Align.LEFT),
            ColDef(listOf(if (isP) "PUR. QTY" else "SALE QTY"), 0.088f, Paint.Align.RIGHT),
            ColDef(listOf(if (isP) "GROSS PURCH. (₹)" else "GROSS SALES (₹)"), 0.112f, Paint.Align.RIGHT),
            ColDef(listOf(if (isP) "REBATE /" else "SALES", if (isP) "DISC. (₹)" else "DISCOUNT (₹)"), 0.108f, Paint.Align.RIGHT),
            ColDef(listOf(if (isP) "PURCH. RETURN" else "SALES RETURN", "(₹)"), 0.102f, Paint.Align.RIGHT),
            ColDef(listOf(if (isP) "NET PURCH. (₹)" else "NET SALES (₹)"), 0.104f, Paint.Align.RIGHT)
        )
        val bounds = colBounds(MARGIN, usableW, cols)
        val amberCol = Color.parseColor("#D97706")

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 23f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 1.0f))
            val cy = rect.centerY() + 2.2f

            val relWord = if (isP) "PURCHASE" else "SALES"
            canvas.drawText("-", (bounds[0].first + bounds[0].second) / 2f, cy, pal.textPaint(6.7f, pal.colInk, bold = true, align = Paint.Align.CENTER))
            canvas.drawText(
                "TOTAL (${doc.rows.size} $relWord RELATIONSHIPS)",
                bounds[1].first + 4f,
                cy,
                pal.textPaint(6.8f, pal.colInk, bold = true)
            )
            canvas.drawText(formatDecimalQty(doc.totalUnits), bounds[4].second - 4f, cy, pal.textPaint(6.7f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalGross), bounds[5].second - 4f, cy, pal.textPaint(6.7f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalDiscount), bounds[6].second - 4f, cy, pal.textPaint(6.7f, amberCol, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalReturn), bounds[7].second - 4f, cy, pal.textPaint(6.7f, pal.colRoseText, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalNet), bounds[8].second - 4f, cy, pal.textPaint(6.7f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT))
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawPartyWindowsMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            badgeText = "ITEM / STOCK REPORT",
            badgeBg = colSoftBadgeBg,
            badgeTextCol = colSoftBadgeText,
            reportTitle = doc.documentTitle,
            rightLine1Prefix = "Period: ",
            rightLine1Bold = doc.periodPreset,
            rightLine1Tail = " (${doc.periodStartIso} to ${doc.periodEndIso})",
            rightLine2Prefix = "Generated on: ",
            rightLine2Bold = "",
            rightLine2Tail = doc.generatedOn,
            margin = MARGIN,
            pageWidth = PORT_W.toFloat(),
            topY = 24f
        )

        val relSuffix = if (isP) "Purchase Relationships" else "Sales Relationships"
        val unitsSuffix = if (isP) "Purchased Units" else "Sold Units"
        y = drawRichKpiStrip(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            usableW = usableW,
            topY = y,
            height = 46f,
            cards = listOf(
                RichKpiSpec(
                    if (isP) "DISTINCT SUPPLIERS" else "DISTINCT CUSTOMERS",
                    "${doc.distinctPartiesCount}",
                    "${doc.rows.size} $relSuffix",
                    colDesktopNavy
                ),
                RichKpiSpec(
                    if (isP) "DISTINCT ITEMS PURCHASED" else "DISTINCT ITEMS SOLD",
                    "${doc.distinctItemsCount}",
                    "${formatDecimalQty(doc.totalUnits)} $unitsSuffix",
                    colDesktopNavy
                ),
                RichKpiSpec(
                    if (isP) "GROSS PURCHASE" else "GROSS SALES",
                    formatRsTight(doc.totalGross),
                    "Tax Exclusive",
                    pal.colEmeraldText
                ),
                RichKpiSpec(
                    if (isP) "NET PURCHASE VALUE" else "NET SALES VALUE",
                    formatRsTight(doc.totalNet),
                    "Gross ${formatRsTight(doc.totalGross)} − Disc ${formatRsTight(doc.totalDiscount)} − Ret ${formatRsTight(doc.totalReturn)} • ${formatDecimalQty(doc.totalUnits)} Units",
                    pal.colEmeraldText
                )
            )
        )

        val roleScope = if (isP) "Supplier: " else "Customer: "
        y = drawScopePillBar(
            canvas = canvas,
            pal = pal,
            margin = MARGIN,
            rightX = rightX,
            topY = y,
            segments = listOf(
                "Active Filter Scope: $roleScope" to doc.partyGroupScopeLabel,
                "Category: " to doc.categoryScopeLabel,
                "Item: " to doc.itemScopeLabel
            ),
            rightPair = (if (isP) "Net Purchase: " else "Net Sales: ") to formatRsTight(doc.totalNet)
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.8f)

        val idxP = pal.textPaint(6.4f, pal.colMuted, align = Paint.Align.CENTER)
        val partyP = pal.textPaint(6.8f, pal.colInk, bold = true)
        val subP = pal.textPaint(5.9f, pal.colMuted)
        val groupP = pal.textPaint(6.5f, pal.colInkSub)
        val itemP = pal.textPaint(6.6f, pal.colInk, bold = true)
        val qtyR = pal.textPaint(6.6f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT)
        val greenR = pal.textPaint(6.5f, pal.colEmeraldText, mono = true, align = Paint.Align.RIGHT)
        val netR = pal.textPaint(6.6f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)
        val amberR = pal.textPaint(6.5f, amberCol, mono = true, align = Paint.Align.RIGHT)
        val redR = pal.textPaint(6.5f, pal.colRoseText, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f
        if (doc.rows.isEmpty()) {
            canvas.drawText(
                "No party-item transactions match the active filter.",
                PORT_W / 2f,
                y + 24f,
                pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER)
            )
            y += 40f
        } else {
            for (row in doc.rows) {
                val pMaxW = (bounds[1].second - bounds[1].first - 6f).coerceAtLeast(60f)
                val iMaxW = (bounds[3].second - bounds[3].first - 6f).coerceAtLeast(45f)
                val pLines = pal.wrapLines(row.partyName, partyP, pMaxW, maxLines = 4)
                val iLines = pal.wrapLines(row.itemName, itemP, iMaxW, maxLines = 5)
                val contentLines = maxOf(pLines.size + 1, iLines.size)
                val rowH = (contentLines * 9.0f + 12f).coerceAtLeast(32f)

                if (y + rowH + 26f > maxBottom) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 5.8f)
                }

                val cy = y + rowH / 2f + 2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)

                var py = y + 11f
                pLines.forEach { line ->
                    canvas.drawText(line, bounds[1].first + 4f, py, partyP)
                    py += 8.8f
                }
                canvas.drawText(pal.ellipsize(row.gstinOrUrp, subP, pMaxW), bounds[1].first + 4f, py, subP)

                canvas.drawText(pal.ellipsize(row.partyGroup, groupP, bounds[2].second - bounds[2].first - 6f), bounds[2].first + 3f, cy, groupP)

                var iy = y + (rowH - (iLines.size - 1) * 8.8f) / 2f + 2f
                iLines.forEach { line ->
                    canvas.drawText(line, bounds[3].first + 3f, iy, itemP)
                    iy += 8.8f
                }

                canvas.drawText("${formatDecimalQty(row.qty)} ${row.unit}", bounds[4].second - 4f, cy, qtyR)
                canvas.drawText(if (row.grossAmount > 0.004) formatRsTight(row.grossAmount) else "—", bounds[5].second - 4f, cy, greenR)
                canvas.drawText(if (row.discountAmount > 0.004) formatRsTight(row.discountAmount) else "—", bounds[6].second - 4f, cy, amberR)
                canvas.drawText(if (row.returnAmount > 0.004) formatRsTight(row.returnAmount) else "—", bounds[7].second - 4f, cy, redR)
                canvas.drawText(formatRsTight(row.netAmount), bounds[8].second - 4f, cy, netR)

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 14f
        canvas.drawLine(MARGIN, footY - 6f, rightX, footY - 6f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Aggregated from verified sales and purchase vouchers. Non-duplicate unique party and item counting enforced.",
            MARGIN,
            footY + 4f,
            pal.textPaint(6.3f, pal.colMuted)
        )
        canvas.drawText(
            "buildXGST Trading Intelligence Engine",
            rightX,
            footY + 4f,
            pal.textPaint(6.3f, pal.colInk, bold = true, align = Paint.Align.RIGHT)
        )

        pdf.finishPage(page)
    }

    // =========================================================================
    // 9. ITEM WISE DISCOUNT — A4 PORTRAIT (595 x 842)
    // =========================================================================

    fun renderItemWiseDiscount(doc: ItemWiseDiscountReportDoc, pdf: PdfDocument, pal: ReportPdfPalette) {
        val usableW = PORT_W - MARGIN * 2f
        val rightX = PORT_W - MARGIN

        val cols = listOf(
            ColDef(listOf("#"), 0.042f, Paint.Align.CENTER),
            ColDef(listOf("ITEM NAME & SKU"), 0.308f, Paint.Align.LEFT),
            ColDef(listOf("CATEGORY"), 0.100f, Paint.Align.LEFT),
            ColDef(listOf("SALE", "QTY"), 0.088f, Paint.Align.CENTER),
            ColDef(listOf("GROSS", "AMOUNT"), 0.118f, Paint.Align.RIGHT),
            ColDef(listOf("DISCOUNT", "AMOUNT"), 0.118f, Paint.Align.RIGHT),
            ColDef(listOf("NET SALES", "VALUE"), 0.122f, Paint.Align.RIGHT),
            ColDef(listOf("AVG DISC", "%"), 0.104f, Paint.Align.RIGHT)
        )
        val bounds = colBounds(MARGIN, usableW, cols)

        fun drawTotalRow(canvas: Canvas, yPos: Float): Float {
            val h = 23f
            val rect = RectF(MARGIN, yPos, rightX, yPos + h)
            canvas.drawRect(rect, pal.fillPaint(pal.colSurfaceSoft))
            canvas.drawLine(MARGIN, rect.top, rightX, rect.top, pal.strokePaint(colTotalTopRule, 1.0f))
            canvas.drawLine(MARGIN, rect.bottom, rightX, rect.bottom, pal.strokePaint(colTotalTopRule, 0.9f))
            val cy = rect.centerY() + 2.3f

            canvas.drawText("TOTAL:", bounds[2].second - 4f, cy, pal.textPaint(7.0f, pal.colInk, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatDecimalQty(doc.totalSaleQty), (bounds[3].first + bounds[3].second) / 2f, cy, pal.textPaint(7.0f, pal.colInk, bold = true, mono = true, align = Paint.Align.CENTER))
            canvas.drawText(formatRsTight(doc.totalGrossSales), bounds[4].second - 4f, cy, pal.textPaint(6.9f, pal.colInk, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.totalDiscountGiven), bounds[5].second - 4f, cy, pal.textPaint(6.9f, colRoyalBlue, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(formatRsTight(doc.netRealizedValue), bounds[6].second - 4f, cy, pal.textPaint(6.9f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT))
            canvas.drawText(String.format(Locale.US, "%.2f%%", doc.overallDiscountPct), bounds[7].second - 4f, cy, pal.textPaint(6.9f, colRoyalBlue, bold = true, mono = true, align = Paint.Align.RIGHT))
            return rect.bottom
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
        var canvas = page.canvas

        var y = drawSubStyleBMasthead(
            canvas = canvas,
            pal = pal,
            company = doc.company,
            rightTitle = "ITEM WISE DISCOUNT",
            rightLines = listOf(
                "Category: " to doc.categoryScopeLabel,
                "Period: " to "${doc.periodPreset} (${doc.periodStartIso} to ${doc.periodEndIso})"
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
                Triple("TOTAL GROSS SALES", formatRsTight(doc.totalGrossSales), pal.colInk),
                Triple("TOTAL DISCOUNT GIVEN", formatRsTight(doc.totalDiscountGiven), colRoyalBlue),
                Triple("NET REALIZED VALUE", formatRsTight(doc.netRealizedValue), pal.colEmeraldText),
                Triple("OVERALL DISCOUNT %", String.format(Locale.US, "%.2f%%", doc.overallDiscountPct), pal.colInk)
            )
        )

        y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)

        val idxP = pal.textPaint(6.5f, pal.colMuted, align = Paint.Align.CENTER)
        val itemP = pal.textPaint(6.9f, pal.colInk, bold = true)
        val skuP = pal.textPaint(6.0f, pal.colMuted, mono = true)
        val catP = pal.textPaint(6.6f, pal.colInkSub)
        val qtyP = pal.textPaint(6.7f, pal.colInkSub, mono = true, align = Paint.Align.CENTER)
        val numR = pal.textPaint(6.7f, pal.colInkSub, mono = true, align = Paint.Align.RIGHT)
        val blueR = pal.textPaint(6.7f, colRoyalBlue, bold = true, mono = true, align = Paint.Align.RIGHT)
        val greenR = pal.textPaint(6.7f, pal.colEmeraldText, bold = true, mono = true, align = Paint.Align.RIGHT)

        val maxBottom = PORT_H - MARGIN - 45f
        if (doc.rows.isEmpty()) {
            canvas.drawText("No item discount records found.", PORT_W / 2f, y + 24f, pal.textPaint(8f, pal.colMuted, align = Paint.Align.CENTER))
            y += 40f
        } else {
            for (row in doc.rows) {
                val col1MaxW = (bounds[1].second - bounds[1].first - 8f).coerceAtLeast(80f)
                val nameLines = pal.wrapLines(row.itemName, itemP, col1MaxW, maxLines = 3)
                val rowH = (nameLines.size * 9.0f + 16f).coerceAtLeast(30f)

                if (y + rowH + 25f > maxBottom) {
                    drawTotalRow(canvas, y)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PORT_W, PORT_H, pageNum).create())
                    canvas = page.canvas
                    y = 28f
                    y = drawMultiLineTableHeader(canvas, pal, MARGIN, rightX, y, cols, bounds, fontSize = 6.0f)
                }

                val cy = y + rowH / 2f + 2f
                canvas.drawText("${row.index}", (bounds[0].first + bounds[0].second) / 2f, cy, idxP)
                var ty = y + 11f
                nameLines.forEach { line ->
                    canvas.drawText(line, bounds[1].first + 4f, ty, itemP)
                    ty += 9.0f
                }
                canvas.drawText(pal.ellipsize(row.sku, skuP, col1MaxW), bounds[1].first + 4f, ty, skuP)

                canvas.drawText(pal.ellipsize(row.category, catP, bounds[2].second - bounds[2].first - 6f), bounds[2].first + 3f, cy, catP)
                canvas.drawText("${formatDecimalQty(row.saleQty)} ${row.unit}", (bounds[3].first + bounds[3].second) / 2f, cy, qtyP)
                canvas.drawText(formatRsTight(row.grossAmount), bounds[4].second - 4f, cy, numR)
                canvas.drawText(formatRsTight(row.discountAmount), bounds[5].second - 4f, cy, blueR)
                canvas.drawText(formatRsTight(row.netSalesValue), bounds[6].second - 4f, cy, greenR)
                canvas.drawText(
                    String.format(Locale.US, "%.2f%%", row.avgDiscPct),
                    bounds[7].second - 4f,
                    cy,
                    if (row.avgDiscPct > 0.004) blueR else numR
                )

                y += rowH
                canvas.drawLine(MARGIN, y, rightX, y, pal.strokePaint(pal.colBorderLight, 0.55f))
            }
        }

        val afterTotal = drawTotalRow(canvas, y)
        val footY = afterTotal + 16f
        canvas.drawLine(MARGIN, footY - 8f, rightX, footY - 8f, pal.strokePaint(pal.colBorderLight, 0.7f))
        canvas.drawText(
            "Generated via buildXGST Sales & Invoicing Suite • ${doc.generatedDateShort}",
            PORT_W / 2f,
            footY + 3f,
            pal.textPaint(6.8f, pal.colMuted, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }
}
