package com.walletz.app.ui.hig

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin

@Stable
class MorphAnchorState {
    var rect: Rect? by mutableStateOf(null) // koordinat relatif host (root Box MainScreen)
}

val LocalFabMorphAnchor = staticCompositionLocalOf<MorphAnchorState?> { null }

/** Titik asal skala, sebagai fraksi dari ukuran host (layout penuh). */
internal fun morphOrigin(anchor: Rect, hostW: Float, hostH: Float) = TransformOrigin(
    (anchor.center.x / hostW).coerceIn(0f, 1f),
    (anchor.center.y / hostH).coerceIn(0f, 1f),
)

/** Skala awal supaya lebar sheet ≈ lebar FAB. */
internal fun morphInitialScale(anchorWidth: Float, sheetWidth: Float) =
    (anchorWidth / sheetWidth).coerceIn(0.12f, 0.30f)
