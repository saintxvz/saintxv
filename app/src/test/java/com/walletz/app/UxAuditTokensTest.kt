package com.walletz.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.compose.DONUT_PALETTE
import com.walletz.app.ui.compose.WalletzBackdrop
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.theme.WalletzColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresi audit UX (task.md U2 dan U4). Pemindahan warna ke token WalletzColors harus berdampak visual
 * nol, jadi nilai ARGB token dikunci sama dengan literal lama yang tersebar di UI.
 */
class UxAuditTokensTest {

    @Test
    fun minTouchTarget_is48dp() {
        assertEquals(48.dp, HigSize.MinTouch)
    }

    @Test
    fun donutPalette_isChartPalette_withOriginalSixColors() {
        val expected = listOf(0xFF64D2FF, 0xFF0A84FF, 0xFF63E6E2, 0xFF7D7AFF, 0xFFA1B5C9, 0xFF40C8E0)
            .map { Color(it).toArgb() }
        assertEquals(expected, WalletzColors.ChartPalette.map { it.toArgb() })
        assertEquals(WalletzColors.ChartPalette, DONUT_PALETTE)
    }

    @Test
    fun backdrop_usesTokens_withOriginalValues() {
        assertEquals(Color(0xFF131313).toArgb(), WalletzBackdrop.Top.toArgb())
        assertEquals(Color(0xFF000000).toArgb(), WalletzBackdrop.Bottom.toArgb())
    }

    @Test
    fun gradientTokens_keepOriginalLiterals() {
        fun argb(c: Color) = c.toArgb()
        assertEquals(Color(0xFF161616).toArgb(), argb(WalletzColors.GlassFillTop))
        assertEquals(Color(0xFF252525).toArgb(), argb(WalletzColors.StatsCardTop))
        assertEquals(Color(0xFF151515).toArgb(), argb(WalletzColors.StatsCardMid))
        assertEquals(Color(0xFF101010).toArgb(), argb(WalletzColors.StatsCardBottom))
        assertEquals(Color(0xFFCFCFCF).toArgb(), argb(WalletzColors.BalanceAmountBottom))
        assertEquals(Color(0xFFC9C9C9).toArgb(), argb(WalletzColors.ProgressFillBottom))
        assertEquals(Color(0xFFE2E2E2).toArgb(), argb(WalletzColors.GlassyButtonBottom))
        assertEquals(Color(0xFFEAEAEA).toArgb(), argb(WalletzColors.PillGlassBottom))
        assertEquals(Color(0xFF777777).toArgb(), argb(WalletzColors.SilverEdge))
    }

    @Test
    fun chartPalette_hasDistinctColors() {
        assertTrue(WalletzColors.ChartPalette.map { it.toArgb() }.toSet().size == WalletzColors.ChartPalette.size)
    }
}
