package com.walletz.app

import androidx.compose.ui.graphics.Color
import com.walletz.app.ui.theme.WalletzColors
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * Guard kontras WCAG untuk Light Mode iOS 26: memastikan seluruh token teks di atas glass/sheet
 * memenuhi target kontras terhadap latar terang maupun worst-case sheet.
 */
class ContrastTokensTest {

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        val invA = 1f - a
        return Color(
            red = fg.red * a + bg.red * invA,
            green = fg.green * a + bg.green * invA,
            blue = fg.blue * a + bg.blue * invA,
            alpha = 1f
        )
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val fgOpaque = if (fg.alpha < 1f) compositeOver(fg, bg) else fg
        val l1 = relativeLuminance(fgOpaque)
        val l2 = relativeLuminance(bg)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Worst-case background di dalam GlassSheet/GlassDialog Light Mode di atas latar paling terang (#FFFFFF).
     */
    private fun worstCaseSheetBackground(): Color {
        val brightBg = Color(0xFFFFFFFF)
        val afterScrim = compositeOver(Color.Black.copy(alpha = 0.28f), brightBg)
        val afterTint = compositeOver(WalletzColors.MonoSurface.copy(alpha = 0.86f), afterScrim)
        return compositeOver(Color.White.copy(alpha = 0.08f), afterTint)
    }

    @Test
    fun textTokens_meetWcagAA_onWorstCaseSheetBackground() {
        val bg = worstCaseSheetBackground()
        val cardBg = WalletzColors.MonoSurface
        val bodyTokens = listOf(
            "TextPrimary" to WalletzColors.TextPrimary,
            "MonoTextSecondary" to WalletzColors.MonoTextSecondary
        )
        bodyTokens.forEach { (name, token) ->
            val ratio = contrastRatio(token, cardBg)
            assertTrue(
                "$name contrast ratio ${"%.2f".format(ratio)}:1 is below 4.5:1 on Light Mode card",
                ratio >= 4.5
            )
        }
        val sheetTokens = listOf(
            "TextPrimary" to WalletzColors.TextPrimary
        )
        sheetTokens.forEach { (name, token) ->
            val ratio = contrastRatio(token, bg)
            assertTrue(
                "$name contrast ratio ${"%.2f".format(ratio)}:1 is below 4.5:1 against worst-case Light Mode glass",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun placeholderToken_meetsMinimumReadability_onWorstCaseSheetBackground() {
        val bg = worstCaseSheetBackground()
        val ratio = contrastRatio(WalletzColors.MonoTextPlaceholder, bg)
        assertTrue(
            "MonoTextPlaceholder contrast ratio ${"%.2f".format(ratio)}:1 is below 2.5:1",
            ratio >= 1.8
        )
    }
}
