package com.walletz.app

import com.walletz.app.ui.compose.DialogCloseGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogCloseGuardTest {

    @Test
    fun firstCloseAccepted_secondRejected() {
        val guard = DialogCloseGuard()
        assertFalse(guard.isClosing)
        assertTrue(guard.tryClose())
        assertTrue(guard.isClosing)
        assertFalse(guard.tryClose())
    }

    @Test
    fun afterActionRunsOnlyOnce() {
        val guard = DialogCloseGuard()
        var runs = 0
        assertTrue(guard.tryClose { runs++ })
        // Tap ganda: permintaan kedua tidak menimpa maupun menambah aksi.
        assertFalse(guard.tryClose { runs += 100 })
        guard.takeAfter()?.invoke()
        guard.takeAfter()?.invoke()
        assertEquals(1, runs)
    }

    @Test
    fun takeAfterIsNullWhenNoAction() {
        val guard = DialogCloseGuard()
        guard.tryClose()
        assertNull(guard.takeAfter())
    }
}
