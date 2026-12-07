package com.walletz.app.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.walletz.app.ui.hig.GlassBackdrop
import com.walletz.app.ui.hig.rememberGlassBackdrop

/** Backdrop untuk kontrol melayang (tab bar, FAB, header capsule, sheet, dialog). */
val LocalWalletzBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** Backdrop khusus kartu di dalam konten. */
val LocalWalletzCardsBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

@Composable
fun currentWalletzBackdrop(): GlassBackdrop = LocalWalletzBackdrop.current ?: rememberGlassBackdrop()

@Composable
fun currentWalletzCardsBackdrop(): GlassBackdrop = LocalWalletzCardsBackdrop.current ?: currentWalletzBackdrop()
