package com.walletz.app.ui.compose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.theme.WalletzColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment

/**
 * Status pull-to-refresh ala UIRefreshControl. Tarikan diukur dari [LocalHeaderPullOffset] (offset rubber band
 * overscroll teratas). Saat jari dilepas melewati [THRESHOLD_PX], [onRefresh] dipanggil sekali dan spinner tampil
 * minimal [MIN_VISIBLE_MS] supaya tidak berkedip.
 */
@Stable
class IosPullRefreshState(private val onRefresh: () -> Unit) {
    var refreshing by mutableStateOf(false)
        private set

    internal fun trigger(scope: CoroutineScope) {
        if (refreshing) return
        refreshing = true
        onRefresh()
        scope.launch {
            delay(MIN_VISIBLE_MS)
            refreshing = false
        }
    }

    companion object {
        const val THRESHOLD_PX = 150f
        const val MIN_VISIBLE_MS = 750L
    }
}

/** Indikator tarik-untuk-refresh: busur terisi mengikuti tarikan, lalu berputar saat refresh. */
@Composable
fun IosPullRefreshIndicator(state: IosPullRefreshState, modifier: Modifier = Modifier) {
    val pull = LocalHeaderPullOffset.current
    val haptics = rememberWalletzHaptics()
    LaunchedEffect(state) {
        snapshotFlow { pull.floatValue >= IosPullRefreshState.THRESHOLD_PX }
            .collect { armed -> if (armed) haptics.rigid() }
    }
    val pullProgress = (pull.floatValue / IosPullRefreshState.THRESHOLD_PX).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .padding(top = 4.dp)
            .size(30.dp)
            .graphicsLayer {
                alpha = if (state.refreshing) 1f else pullProgress * pullProgress
                translationY = if (state.refreshing) 0f else (pullProgress - 1f) * 12.dp.toPx()
            }
            .shadow(elevation = 3.dp, shape = CircleShape, ambientColor = Color.Black.copy(alpha = 0.14f))
            .clip(CircleShape)
            .background(WalletzColors.PullRefreshBg)
            .border(0.5.dp, WalletzColors.Separator, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        IosDaisySpinner(
            progress = pullProgress,
            isRefreshing = state.refreshing,
            size = 18.dp,
            color = WalletzColors.PullRefreshFg
        )
    }
}
