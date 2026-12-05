package com.example

import android.content.Context
import android.graphics.Paint
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.Typography
import com.example.util.reports.ReportPdfPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TypographyAndPdfSpacingTest {

    @Test
    fun composeTypographyUsesUniformZeroLetterSpacingAndSafeLineHeight() {
        val styles = listOf(
            Typography.displayLarge,
            Typography.headlineLarge,
            Typography.headlineMedium,
            Typography.headlineSmall,
            Typography.titleLarge,
            Typography.titleMedium,
            Typography.titleSmall,
            Typography.bodyLarge,
            Typography.bodyMedium,
            Typography.bodySmall,
            Typography.labelLarge,
            Typography.labelMedium,
            Typography.labelSmall
        )
        styles.forEach { style ->
            assertEquals("Expected 2sp step fontSize on $style", 0, style.fontSize.value.toInt() % 2)
            assertTrue("Expected lineHeight > fontSize on $style", style.lineHeight.value > style.fontSize.value)
        }
        assertTrue(Typography.titleMedium.letterSpacing.value > 0f)
        assertTrue(Typography.bodyMedium.letterSpacing.value > 0f)
        assertTrue(Typography.bodySmall.letterSpacing.value >= 0.4f)
        assertTrue(Typography.labelMedium.letterSpacing.value >= 0.4f)
        assertTrue(Typography.labelSmall.letterSpacing.value >= 0.4f)
    }

    @Test
    fun reportPdfPaletteUsesUniformDefaultTrackingAndHelpers() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val palette = ReportPdfPalette(context)

        val bodyPaint = palette.textPaint(size = 8.0f)
        assertEquals(0.018f, bodyPaint.letterSpacing, 0.0001f)
        assertEquals(palette.sansRegular, bodyPaint.typeface)

        val boldPaint = palette.textPaint(size = 8.0f, bold = true)
        assertEquals(0.018f, boldPaint.letterSpacing, 0.0001f)
        assertEquals(palette.sansBold, boldPaint.typeface)

        val monoBoldPaint = palette.textPaint(
            size = 8.0f,
            bold = true,
            mono = true,
            align = Paint.Align.RIGHT,
            letterSpace = 0.028f
        )
        assertEquals(0.028f, monoBoldPaint.letterSpacing, 0.0001f)
        assertEquals(palette.monoBold, monoBoldPaint.typeface)
        assertEquals(Paint.Align.RIGHT, monoBoldPaint.textAlign)

        val wrapped = palette.wrapLines("Alpha Beta Gamma Delta", bodyPaint, maxWidth = 40f, maxLines = 2)
        assertTrue(wrapped.isNotEmpty())
        assertTrue(wrapped.size <= 2)
    }
}
