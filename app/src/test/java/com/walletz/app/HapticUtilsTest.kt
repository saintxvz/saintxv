package com.walletz.app

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.walletz.app.ui.compose.HapticKind
import com.walletz.app.ui.compose.WalletzHaptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HapticUtilsTest {

    private class RecordingView(context: Context) : View(context) {
        val calls = mutableListOf<Pair<Int, Int>>()

        override fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
            calls += feedbackConstant to flags
            return true
        }
    }

    private fun newView() = RecordingView(ApplicationProvider.getApplicationContext())

    @Test
    fun constantFor_mapsEveryKind() {
        assertNull(WalletzHaptics.constantFor(HapticKind.None, 34))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, WalletzHaptics.constantFor(HapticKind.Click, 34))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, WalletzHaptics.constantFor(HapticKind.Tick, 34))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, WalletzHaptics.constantFor(HapticKind.Heavy, 34))
    }

    @Test
    fun constantFor_confirmFallsBackBelowAndroid11() {
        assertEquals(HapticFeedbackConstants.CONFIRM, WalletzHaptics.constantFor(HapticKind.Confirm, 30))
        assertEquals(HapticFeedbackConstants.CONFIRM, WalletzHaptics.constantFor(HapticKind.Confirm, 34))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, WalletzHaptics.constantFor(HapticKind.Confirm, 29))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, WalletzHaptics.constantFor(HapticKind.Confirm, 24))
    }

    @Test
    fun constantFor_rejectFallsBackBelowAndroid11() {
        assertEquals(HapticFeedbackConstants.REJECT, WalletzHaptics.constantFor(HapticKind.Reject, 30))
        assertEquals(HapticFeedbackConstants.REJECT, WalletzHaptics.constantFor(HapticKind.Reject, 34))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, WalletzHaptics.constantFor(HapticKind.Reject, 29))
    }

    @Test
    fun perform_usesOverrideFlagsToIgnoreSystemHapticSettings() {
        val view = newView()
        WalletzHaptics.perform(view, HapticKind.Click)
        WalletzHaptics.perform(view, HapticKind.Tick)
        WalletzHaptics.perform(view, HapticKind.Heavy)

        assertEquals(3, view.calls.size)
        assertTrue(view.calls.all { it.second != 0 })
    }

    @Test
    fun perform_noneAndNullViewDoNothing() {
        val view = newView()
        WalletzHaptics.perform(view, HapticKind.None)
        assertTrue(view.calls.isEmpty())

        WalletzHaptics.perform(null, HapticKind.Click)
    }
}
