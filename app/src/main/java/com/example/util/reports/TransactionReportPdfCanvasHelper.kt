package com.example.util.reports

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R

/**
 * Shared Canvas typography, color palette, and drawing primitives matching the exact
 * Windows BuildX GST PDF report layouts (A4 Landscape 842x595 and A4 Portrait 595x842).
 * Uses bundled Inter & JetBrains Mono with crisp positive letterSpacing to keep glyphs airy.
 */
internal class ReportPdfPalette(context: Context?) {
    val sansRegular: Typeface
    val sansBold: Typeface
    val monoRegular: Typeface
    val monoBold: Typeface

    init {
        val loadedSans = context?.let { runCatching { ResourcesCompat.getFont(it, R.font.inter) }.getOrNull() }
        val loadedMono = context?.let { runCatching { ResourcesCompat.getFont(it, R.font.jetbrains_mono) }.getOrNull() }
        val baseSans = loadedSans ?: Typeface.SANS_SERIF
        val baseMono = loadedMono ?: Typeface.MONOSPACE
        sansRegular = Typeface.create(baseSans, Typeface.NORMAL)
        sansBold = Typeface.create(baseSans, Typeface.BOLD)
        monoRegular = Typeface.create(baseMono, Typeface.NORMAL)
        monoBold = Typeface.create(baseMono, Typeface.BOLD)
    }

    val colNavy = Color.parseColor("#0F1F38")
    val colNavyDark = Color.parseColor("#0F172A")
    val colInk = Color.parseColor("#0F172A")
    val colInkSub = Color.parseColor("#334155")
    val colMuted = Color.parseColor("#64748B")
    val colMutedLight = Color.parseColor("#94A3B8")
    val colBorder = Color.parseColor("#CBD5E1")
    val colBorderLight = Color.parseColor("#E2E8F0")
    val colSurfaceSoft = Color.parseColor("#F8FAFC")
    val colSurfaceAlt = Color.parseColor("#F1F5F9")
    val colWhite = Color.WHITE

    val colEmeraldText = Color.parseColor("#047857")
    val colEmeraldBg = Color.parseColor("#ECFDF5")
    val colEmeraldBorder = Color.parseColor("#6EE7B7")
    val colMintRowBg = Color.parseColor("#D1FAE5")

    val colRoseText = Color.parseColor("#DC2626")
    val colRoseDark = Color.parseColor("#B91C1C")
    val colRoseBg = Color.parseColor("#FEF2F2")
    val colRoseBorder = Color.parseColor("#FCA5A5")

    val colSkyText = Color.parseColor("#1D4ED8")
    val colSkyBg = Color.parseColor("#EFF6FF")
    val colSkyBorder = Color.parseColor("#93C5FD")

    val colAmberText = Color.parseColor("#B45309")
    val colAmberBg = Color.parseColor("#FFFBEB")
    val colAmberBorder = Color.parseColor("#FCD34D")
    val colGoldRowBg = Color.parseColor("#FEF3C7")

    val colPurpleText = Color.parseColor("#6D28D9")
    val colPurpleBg = Color.parseColor("#F3E8FF")
    val colPurpleBorder = Color.parseColor("#C4B5FD")

    fun textPaint(
        size: Float,
        color: Int = colInk,
        bold: Boolean = false,
        mono: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT,
        letterSpace: Float = 0.018f
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        val resolved = when {
            mono && bold -> monoBold
            mono -> monoRegular
            bold -> sansBold
            else -> sansRegular
        }
        typeface = resolved
        if (bold && !resolved.isBold) {
            isFakeBoldText = true
        }
        textAlign = align
        letterSpacing = letterSpace
    }

    fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    fun strokePaint(color: Int, width: Float = 0.7f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = width
    }

    fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 4f || text.isEmpty()) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(text, 0, mid) + ellW <= maxWidth) {
                lo = mid
            } else {
                hi = mid - 1
            }
        }
        return if (lo <= 0) ellipsis else text.substring(0, lo) + ellipsis
    }

    fun wrapLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 2): List<String> {
        if (text.isBlank()) return emptyList()
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines += current.toString()
                    if (lines.size >= maxLines) {
                        lines[lines.lastIndex] = ellipsize(lines.last(), paint, maxWidth)
                        return lines
                    }
                }
                current = StringBuilder(ellipsize(w, paint, maxWidth))
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines += ellipsize(current.toString(), paint, maxWidth)
        }
        return lines
    }

    fun drawDarkPillBadge(
        canvas: Canvas,
        text: String,
        rightX: Float,
        topY: Float,
        height: Float = 22f,
        fontSize: Float = 9.5f
    ): RectF {
        val paint = textPaint(fontSize, colWhite, bold = true, letterSpace = 0.028f)
        val padH = 12f
        val width = paint.measureText(text) + padH * 2f
        val rect = RectF(rightX - width, topY, rightX, topY + height)
        canvas.drawRoundRect(rect, 4.5f, 4.5f, fillPaint(colNavy))
        val textY = rect.centerY() - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, rect.left + padH, textY, paint)
        return rect
    }

    fun drawStatusPill(
        canvas: Canvas,
        text: String,
        centerX: Float,
        centerY: Float,
        bgColor: Int,
        textColor: Int,
        borderColor: Int? = null,
        fontSize: Float = 7.4f
    ) {
        val p = textPaint(fontSize, textColor, bold = true, align = Paint.Align.CENTER, letterSpace = 0.028f)
        val tw = p.measureText(text)
        val w = (tw + 14f).coerceAtLeast(36f)
        val h = 13.5f
        val rect = RectF(centerX - w / 2f, centerY - h / 2f, centerX + w / 2f, centerY + h / 2f)
        canvas.drawRoundRect(rect, 3f, 3f, fillPaint(bgColor))
        if (borderColor != null) {
            canvas.drawRoundRect(rect, 3f, 3f, strokePaint(borderColor, 0.7f))
        }
        val ty = rect.centerY() - (p.descent() + p.ascent()) / 2f
        canvas.drawText(text, centerX, ty, p)
    }

    fun drawCompanyMasthead(
        canvas: Canvas,
        company: ReportCompanyHeader,
        badgeText: String,
        rightLine1: String,
        rightLine2: String,
        margin: Float,
        pageWidth: Float,
        topY: Float,
        compactSingleLineMeta: Boolean = false
    ): Float {
        val rightX = pageWidth - margin
        val namePaint = textPaint(15f, colNavyDark, bold = true, letterSpace = 0.02f)
        val addrPaint = textPaint(7.8f, colInkSub, bold = false)
        val metaPaint = textPaint(7.6f, colInkSub, bold = false)
        val rightPaint = textPaint(7.8f, colInkSub, bold = false, align = Paint.Align.RIGHT)

        val pillRect = drawDarkPillBadge(canvas, badgeText, rightX, topY, height = 21f, fontSize = 9.2f)
        val maxLeftW = (pillRect.left - margin - 14f).coerceAtLeast(180f)

        canvas.drawText(ellipsize(company.name, namePaint, maxLeftW), margin, topY + 14.5f, namePaint)

        var y = topY + 27f
        if (compactSingleLineMeta) {
            val parts = buildList {
                if (company.gstin.isNotBlank()) add("GSTIN: ${company.gstin}")
                if (company.address.isNotBlank()) add("Address: ${company.address}")
                if (company.phone.isNotBlank()) add("Phone: ${company.phone}")
                if (company.email.isNotBlank()) add("Email: ${company.email}")
            }
            if (parts.isNotEmpty()) {
                canvas.drawText(ellipsize(parts.joinToString("  |  "), metaPaint, maxLeftW + 80f), margin, y, metaPaint)
            }
            if (rightLine1.isNotBlank()) {
                canvas.drawText(rightLine1, rightX, topY + 30f, rightPaint)
            }
            if (rightLine2.isNotBlank()) {
                canvas.drawText(rightLine2, rightX, topY + 40.5f, rightPaint)
            }
            y = topY + 46f
        } else {
            if (company.address.isNotBlank()) {
                canvas.drawText(ellipsize(company.address, addrPaint, maxLeftW), margin, y, addrPaint)
                y += 11f
            }
            val contactParts = buildList {
                if (company.gstin.isNotBlank()) add("GSTIN: ${company.gstin}")
                if (company.phone.isNotBlank()) add("Phone: ${company.phone}")
                if (company.email.isNotBlank()) add("Email: ${company.email}")
            }
            if (contactParts.isNotEmpty()) {
                canvas.drawText(ellipsize(contactParts.joinToString(" • "), metaPaint, maxLeftW + 50f), margin, y, metaPaint)
            }
            if (rightLine1.isNotBlank()) {
                canvas.drawText(rightLine1, rightX, topY + 31f, rightPaint)
            }
            if (rightLine2.isNotBlank()) {
                canvas.drawText(rightLine2, rightX, topY + 41.5f, rightPaint)
            }
            y = maxOf(y + 9f, topY + 48f)
        }

        canvas.drawLine(margin, y, rightX, y, strokePaint(colNavyDark, 1.4f))
        return y + 10f
    }

    fun drawFooter(
        canvas: Canvas,
        leftText: String,
        rightText: String,
        margin: Float,
        pageWidth: Float,
        pageHeight: Float
    ) {
        val lineY = pageHeight - 28f
        canvas.drawLine(margin, lineY, pageWidth - margin, lineY, strokePaint(colBorderLight, 0.8f))
        val leftPaint = textPaint(7.2f, colMuted, bold = false)
        val rightPaint = textPaint(7.2f, colMuted, bold = false, align = Paint.Align.RIGHT)
        canvas.drawText(ellipsize(leftText, leftPaint, pageWidth * 0.56f), margin, lineY + 12f, leftPaint)
        canvas.drawText(rightText, pageWidth - margin, lineY + 12f, rightPaint)
    }

    fun drawCenteredKpiCard(
        canvas: Canvas,
        rect: RectF,
        card: ReportKpiCard,
        labelSize: Float = 6.6f,
        valueSize: Float = 10.5f
    ) {
        val (bg, border, labelCol, valCol) = when (card.tone) {
            ReportKpiTone.EMERALD -> Quad(colEmeraldBg, colEmeraldBorder, colEmeraldText, colEmeraldText)
            ReportKpiTone.ROSE -> Quad(colRoseBg, colRoseBorder, colRoseDark, colRoseDark)
            ReportKpiTone.SKY -> Quad(colWhite, colBorder, colMuted, colSkyText)
            ReportKpiTone.AMBER -> Quad(colAmberBg, colAmberBorder, colAmberText, colAmberText)
            ReportKpiTone.PURPLE -> Quad(colPurpleBg, colPurpleBorder, colPurpleText, colPurpleText)
            ReportKpiTone.NAVY -> Quad(colWhite, colBorder, colMuted, colNavyDark)
            ReportKpiTone.NEUTRAL -> Quad(colWhite, colBorder, colMuted, colInk)
        }
        canvas.drawRoundRect(rect, 4f, 4f, fillPaint(bg))
        canvas.drawRoundRect(rect, 4f, 4f, strokePaint(border, 0.8f))

        val lp = textPaint(labelSize, labelCol, bold = true, align = Paint.Align.CENTER, letterSpace = 0.026f)
        val vp = textPaint(valueSize, valCol, bold = true, mono = false, align = Paint.Align.CENTER, letterSpace = 0.018f)
        val lines = wrapLines(card.label, lp, rect.width() - 10f, maxLines = 2)
        val topLabelY = if (lines.size == 1) rect.top + 13.5f else rect.top + 10.5f
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, rect.centerX(), topLabelY + idx * 8.2f, lp)
        }
        val valueY = if (lines.size == 1) rect.bottom - 10.5f else rect.bottom - 8f
        canvas.drawText(ellipsize(card.value, vp, rect.width() - 8f), rect.centerX(), valueY, vp)
    }

    fun drawLeftAlignedKpiCard(
        canvas: Canvas,
        rect: RectF,
        card: ReportKpiCard,
        topAccentColor: Int? = null,
        labelSize: Float = 6.6f,
        valueSize: Float = 11f
    ) {
        val valColor = when (card.tone) {
            ReportKpiTone.EMERALD -> colEmeraldText
            ReportKpiTone.ROSE -> colRoseText
            ReportKpiTone.SKY -> colSkyText
            ReportKpiTone.PURPLE -> colRoseText
            ReportKpiTone.NAVY -> colNavyDark
            else -> colInk
        }
        canvas.drawRoundRect(rect, 4f, 4f, fillPaint(colWhite))
        canvas.drawRoundRect(rect, 4f, 4f, strokePaint(colBorder, 0.8f))
        if (topAccentColor != null) {
            val accentRect = RectF(rect.left, rect.top, rect.right, rect.top + 2.5f)
            canvas.drawRoundRect(accentRect, 2f, 2f, fillPaint(topAccentColor))
        }
        val lp = textPaint(labelSize, colMuted, bold = true, letterSpace = 0.026f)
        val vp = textPaint(valueSize, valColor, bold = true, mono = true, letterSpace = 0.018f)
        canvas.drawText(ellipsize(card.label, lp, rect.width() - 16f), rect.left + 8f, rect.top + 13.5f, lp)
        canvas.drawText(ellipsize(card.value, vp, rect.width() - 16f), rect.left + 8f, rect.bottom - 10f, vp)
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)
}
