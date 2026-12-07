package com.walletz.app

import com.walletz.app.ui.compose.WalletzBlur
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
class WalletzBlurTest {

    @After
    fun restoreMotion() {
        WalletzMotion.updateAnimatorScale(1f)
    }

    @Test
    @Config(sdk = [34])
    fun blurActive_onApi31PlusWithAnimations_usesThinScrimAndSoftValues() {
        WalletzMotion.updateAnimatorScale(1f)
        assertTrue(WalletzBlur.isActive)
        assertEquals(0.40f, WalletzBlur.scrimColor.alpha, 0.001f)
        assertEquals(0.40f, WalletzBlur.dialogDimAmount, 0.001f)
        // Picker di atas sheet harus lebih tipis daripada dim dialog biasa.
        assertTrue(WalletzBlur.pickerOverSheetDimAmount < WalletzBlur.dialogDimAmount)
        assertEquals(12f, WalletzBlur.SCREEN_RADIUS_DP, 0.001f)
        assertEquals(6f, WalletzBlur.SHEET_RADIUS_DP, 0.001f)
    }

    @Test
    @Config(sdk = [34])
    fun blurSkipped_whenSystemAnimationsOff_fallsBackToSolidDim() {
        WalletzMotion.updateAnimatorScale(0f)
        assertFalse(WalletzBlur.isActive)
        assertEquals(0.65f, WalletzBlur.scrimColor.alpha, 0.001f)
        assertEquals(0.60f, WalletzBlur.dialogDimAmount, 0.001f)
        assertEquals(0.60f, WalletzBlur.pickerOverSheetDimAmount, 0.001f)
    }

}
