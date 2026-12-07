package com.walletz.app

import com.walletz.app.ui.compose.BusyCounter
import com.walletz.app.ui.compose.BusyTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusyTimingTest {

    @Test
    fun remainingVisible_countsDownToZero() {
        assertEquals(500L, BusyTiming.remainingVisibleMs(shownAtMs = 1000, nowMs = 1000))
        assertEquals(200L, BusyTiming.remainingVisibleMs(shownAtMs = 1000, nowMs = 1300))
        assertEquals(0L, BusyTiming.remainingVisibleMs(shownAtMs = 1000, nowMs = 1500))
        assertEquals(0L, BusyTiming.remainingVisibleMs(shownAtMs = 1000, nowMs = 9000))
    }

    @Test
    fun remainingVisible_neverNegativeOrAboveMinimum() {
        // Jam mundur (nowMs < shownAtMs) tidak boleh membuat pill tampil lebih dari batas minimum.
        assertEquals(500L, BusyTiming.remainingVisibleMs(shownAtMs = 1000, nowMs = 0))
    }

    @Test
    fun counter_lastEndReportedOnce() {
        val c = BusyCounter()
        c.begin()
        c.begin()
        assertFalse(c.end())
        assertTrue(c.end())
        assertEquals(0, c.active)
    }

    @Test
    fun counter_extraEndDoesNotGoNegative() {
        val c = BusyCounter()
        assertFalse(c.end())
        assertEquals(0, c.active)
        c.begin()
        assertTrue(c.end())
        assertFalse(c.end())
        assertEquals(0, c.active)
    }
}
