package com.walletz.app

import com.walletz.app.ui.compose.shouldUseSnackbar
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageRoutingTest {
    @Test
    fun snackbarWhenNoWindowOverlayIsOpen() {
        assertTrue(shouldUseSnackbar(isWindowOverlayOpen = false))
    }

    @Test
    fun toastWhenSheetOrDialogIsOpen() {
        assertFalse(shouldUseSnackbar(isWindowOverlayOpen = true))
    }
}
