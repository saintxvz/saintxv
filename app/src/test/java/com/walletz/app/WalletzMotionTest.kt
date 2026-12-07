package com.walletz.app

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.walletz.app.ui.compose.WalletzMotion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WalletzMotionTest {

    @After
    fun resetScale() {
        WalletzMotion.updateAnimatorScale(1f)
    }

    @Test
    fun normalScale_usesTweenAndSpring() {
        WalletzMotion.updateAnimatorScale(1f)

        assertFalse(WalletzMotion.isReduced)
        assertTrue(WalletzMotion.enter<Float>() is TweenSpec<*>)
        assertTrue(WalletzMotion.flow<Float>(300) is TweenSpec<*>)
        assertTrue(WalletzMotion.exit<Float>() is TweenSpec<*>)
        assertTrue(WalletzMotion.color<Float>() is TweenSpec<*>)
        assertTrue(WalletzMotion.glide<Float>() is SpringSpec<*>)
        assertTrue(WalletzMotion.pop<Float>() is SpringSpec<*>)
    }

    @Test
    fun zeroScale_snapsEveryHelper() {
        WalletzMotion.updateAnimatorScale(0f)

        assertTrue(WalletzMotion.isReduced)
        assertTrue(WalletzMotion.enter<Float>() is SnapSpec<*>)
        assertTrue(WalletzMotion.flow<Float>(300, 150) is SnapSpec<*>)
        assertEquals(0, (WalletzMotion.flow<Float>(300, 150) as SnapSpec<*>).delay)
        assertTrue(WalletzMotion.exit<Float>() is SnapSpec<*>)
        assertTrue(WalletzMotion.color<Float>() is SnapSpec<*>)
        assertTrue(WalletzMotion.glide<Float>() is SnapSpec<*>)
        assertTrue(WalletzMotion.pop<Float>() is SnapSpec<*>)
    }

    @Test
    fun zeroScale_ignoresStaggerDelay() {
        WalletzMotion.updateAnimatorScale(0f)

        val spec = WalletzMotion.enter<Float>(durationMs = 220, delayMs = 150)

        assertTrue(spec is SnapSpec<*>)
        assertEquals(0, (spec as SnapSpec<*>).delay)
    }

    @Test
    fun fractionalScale_isNotReduced() {
        WalletzMotion.updateAnimatorScale(0.5f)

        assertFalse(WalletzMotion.isReduced)
        assertTrue(WalletzMotion.enter<Float>() is TweenSpec<*>)
    }

    @Test
    fun invalidScale_fallsBackToNormal() {
        WalletzMotion.updateAnimatorScale(Float.NaN)
        assertEquals(1f, WalletzMotion.animatorScale, 0f)

        WalletzMotion.updateAnimatorScale(-2f)
        assertEquals(1f, WalletzMotion.animatorScale, 0f)
        assertFalse(WalletzMotion.isReduced)
    }
}
