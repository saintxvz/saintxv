package com.walletz.app.ui.hig

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassMorphTest {

    @Test
    fun morphOrigin_mapsAnchorCenterToHostFraction() {
        val origin = morphOrigin(
            anchor = Rect(331f, 819f, 395f, 883f),
            hostW = 411f,
            hostH = 891f,
        )
        assertEquals(0.883f, origin.pivotFractionX, 0.001f)
        assertEquals(0.955f, origin.pivotFractionY, 0.001f)
    }

    @Test
    fun morphOrigin_clampsOutOfBoundsToUnitRange() {
        val topLeft = morphOrigin(
            anchor = Rect(-100f, -80f, -20f, -10f),
            hostW = 411f,
            hostH = 891f,
        )
        assertEquals(0f, topLeft.pivotFractionX, 0.0001f)
        assertEquals(0f, topLeft.pivotFractionY, 0.0001f)

        val bottomRight = morphOrigin(
            anchor = Rect(450f, 920f, 520f, 990f),
            hostW = 411f,
            hostH = 891f,
        )
        assertEquals(1f, bottomRight.pivotFractionX, 0.0001f)
        assertEquals(1f, bottomRight.pivotFractionY, 0.0001f)
    }

    @Test
    fun morphInitialScale_computesRatioAndClampsBounds() {
        assertEquals(0.162f, morphInitialScale(64f, 395f), 0.001f)
        assertEquals(0.12f, morphInitialScale(10f, 500f), 0.0001f)
        assertEquals(0.30f, morphInitialScale(250f, 395f), 0.0001f)
    }
}
