package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import kotlinx.coroutines.delay

/** Loading yang lebih cepat dari ini tidak pernah menampilkan skeleton. */
private const val SKELETON_SHOW_AFTER_MS = 250L

/**
 * Skeleton daftar saat `ListPane.Loading`. Tampil hanya bila loading lebih lama dari
 * [SKELETON_SHOW_AFTER_MS]. Pulse alpha lembut; saat Reduce Motion statis (tanpa infinite
 * transition). Murni visual: tidak memicu `listEntered`.
 */
@Composable
fun WalletzListSkeleton(modifier: Modifier = Modifier, count: Int = 4) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_SHOW_AFTER_MS)
        armed = true
    }
    val fadeIn by animateFloatAsState(
        targetValue = if (armed) 1f else 0f,
        animationSpec = WalletzMotion.enter(200),
        label = "skeleton_fade_in"
    )
    val pulse = if (WalletzMotion.isReduced) {
        null
    } else {
        rememberInfiniteTransition(label = "skeleton_pulse").animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(WalletzMotion.ms(900), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton_pulse_alpha"
        )
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fadeIn * (pulse?.value ?: 0.8f) },
        verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)
    ) {
        if (armed) repeat(count) { SkeletonCard() }
    }
}

@Composable
private fun SkeletonCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HigShapes.Control)
            .background(WalletzColors.MonoSurface)
            .border(1.dp, WalletzColors.MonoBorderSubtle, HigShapes.Control)
            .padding(HigSpace.Base),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(WalletzColors.MonoBorderSubtle))
        Spacer(Modifier.width(HigSpace.Base))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
            Box(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(HigShapes.Small).background(WalletzColors.MonoBorderSubtle))
            Box(Modifier.fillMaxWidth(0.30f).height(10.dp).clip(HigShapes.Small).background(WalletzColors.MonoBorderSubtle))
        }
        Spacer(Modifier.width(HigSpace.Base))
        Box(Modifier.width(64.dp).height(14.dp).clip(HigShapes.Small).background(WalletzColors.MonoBorderSubtle))
    }
}
