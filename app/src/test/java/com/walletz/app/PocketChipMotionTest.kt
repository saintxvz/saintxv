package com.walletz.app

import com.walletz.app.ui.compose.NewItemTracker
import com.walletz.app.ui.compose.chipScrollTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketChipMotionTest {

    private fun target(left: Int, right: Int, scroll: Int, viewport: Int = 400, max: Int = 1000, margin: Int = 8) =
        chipScrollTarget(left, right, scroll, viewport, max, margin)

    @Test
    fun visibleChip_doesNotScroll() {
        assertEquals(100, target(left = 150, right = 256, scroll = 100))
    }

    @Test
    fun chipCutOnRight_scrollsToRevealIt() {
        // viewport 100..500, chip 450..556 -> kanan + margin = 564, scroll = 564 - 400 = 164
        assertEquals(164, target(left = 450, right = 556, scroll = 100))
    }

    @Test
    fun chipCutOnLeft_scrollsBack() {
        assertEquals(42, target(left = 50, right = 156, scroll = 300))
    }

    @Test
    fun result_isClampedToScrollRange() {
        assertEquals(0, target(left = 0, right = 106, scroll = 300))
        assertEquals(1000, target(left = 1400, right = 1506, scroll = 0, max = 1000))
    }

    @Test
    fun zeroViewport_keepsCurrentScroll() {
        assertEquals(77, target(left = 500, right = 606, scroll = 77, viewport = 0))
    }

    @Test
    fun newItemTracker_initialItemsAreNotNew() {
        val t = NewItemTracker<Long>()
        t.onList(listOf(1, 2, 3))
        assertFalse(t.claimNew(1))
        assertFalse(t.claimNew(3))
    }

    @Test
    fun newItemTracker_laterItemIsNewExactlyOnce() {
        val t = NewItemTracker<Long>()
        t.onList(listOf(1, 2, 3))
        t.onList(listOf(1, 2, 3, 4))
        assertTrue(t.claimNew(4))
        assertFalse(t.claimNew(4))
    }

    @Test
    fun newItemTracker_emptyFirstListThenLoadedIsStillInitial() {
        val t = NewItemTracker<Long>()
        t.onList(emptyList())
        t.onList(listOf(1, 2, 3, 4))
        assertFalse(t.claimNew(1))
        assertFalse(t.claimNew(4))
        t.onList(listOf(1, 2, 3, 4, 5))
        assertTrue(t.claimNew(5))
    }
}
