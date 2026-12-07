package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import com.walletz.app.ui.hig.HigMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.theme.WalletzColors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.launch

/*
 * Micro animation bersama. Semuanya:
 *  - memakai WalletzMotion, jadi ikut slider Kecepatan / Kekenyalan di pengaturan animasi;
 *  - dilewati total saat Reduce Motion aktif (WalletzMotion.isReduced);
 *  - membaca progres di blok graphicsLayer/draw, jadi tidak memicu recomposition tiap frame.
 */

private const val SHAKE_DURATION_MS = 400
private const val SHAKE_CYCLES = 3.5f

/**
 * Goyang horizontal teredam setiap kali [trigger] bertambah (tidak goyang saat pertama tampil).
 * Amplitudo ikut Kekenyalan: makin kenyal, makin lebar dan makin lama meredam.
 */
@Composable
fun Modifier.walletzShake(trigger: Int, amplitude: Dp = 6.dp): Modifier {
    val progress = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger == seen) return@LaunchedEffect
        seen = trigger
        if (WalletzMotion.isReduced) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            tween(WalletzMotion.ms(SHAKE_DURATION_MS), easing = LinearEasing)
        )
        progress.snapTo(0f)
    }
    val amplitudePx = with(LocalDensity.current) { amplitude.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        if (p > 0f && p < 1f) {
            val bounce = 0.25f
            val decay = exp(-(3.2f - 1.6f * bounce) * p)
            translationX = amplitudePx * (1f + 0.6f * bounce) *
                sin(2f * PI.toFloat() * SHAKE_CYCLES * p) * decay
        }
    }
}

/** Goyang memutar (rotasi) teredam, cocok untuk ikon kecil seperti gembok. */
@Composable
fun Modifier.walletzWiggle(trigger: Int, maxDegrees: Float = 16f): Modifier {
    val progress = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger == seen) return@LaunchedEffect
        seen = trigger
        if (WalletzMotion.isReduced) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            tween(WalletzMotion.ms(SHAKE_DURATION_MS + 100), easing = LinearEasing)
        )
        progress.snapTo(0f)
    }
    return this.graphicsLayer {
        val p = progress.value
        if (p > 0f && p < 1f) {
            val bounce = 0.25f
            val decay = exp(-(3f - 1.5f * bounce) * p)
            rotationZ = maxDegrees * (1f + 0.5f * bounce) *
                sin(2f * PI.toFloat() * 3f * p) * decay
        }
    }
}

/**
 * Sorotan putih tipis yang memudar pada item yang baru ditambahkan. [active] true = mainkan satu kali
 * (animasi jalan di scope sendiri, jadi tidak terpotong kalau [active] kembali false di tengah jalan).
 */
@Composable
fun Modifier.walletzNewFlash(active: Boolean, shape: Shape = RectangleShape): Modifier {
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(active) {
        if (!active || WalletzMotion.isReduced) return@LaunchedEffect
        scope.launch {
            alpha.snapTo(1f)
            alpha.animateTo(0f, tween(WalletzMotion.ms(1300), easing = EaseOutCubic))
        }
    }
    return this.drawWithContent {
        drawContent()
        val a = alpha.value
        if (a > 0f) {
            val color = WalletzColors.NewFlashTint.copy(alpha = 0.12f * a)
            when (val outline = shape.createOutline(size, layoutDirection, this)) {
                is Outline.Rectangle -> drawRect(
                    color = color,
                    topLeft = outline.rect.topLeft,
                    size = outline.rect.size
                )
                is Outline.Rounded -> drawPath(
                    path = Path().apply { addRoundRect(outline.roundRect) },
                    color = color
                )
                is Outline.Generic -> drawPath(path = outline.path, color = color)
            }
        }
    }
}

/**
 * Transisi saat saldo disensor/dibuka: konten lama buram + mengecil sedikit lalu memudar, konten
 * baru menajam dan membesar ke ukuran normal. Dua konten benar-benar bertukar (crossfade), jadi
 * tidak ada karakter yang muncul/hilang mendadak walau panjang teks "Rp ••••••" dan angka asli beda.
 * Ukuran kontainer ikut beranimasi, jadi lompatan ukuran font juga tidak terasa.
 *
 * [content] menerima status [hidden] miliknya sendiri. Konten yang sedang keluar harus tetap
 * menampilkan keadaan lamanya, jadi JANGAN baca isBalanceHidden dari luar di dalam [content].
 */
@Composable
fun WalletzMaskSwap(
    isHidden: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (hidden: Boolean) -> Unit
) {
    if (WalletzMotion.isReduced) {
        Box(modifier) { content(isHidden) }
        return
    }
    AnimatedContent(
        targetState = isHidden,
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
        transitionSpec = {
            val origin = TransformOrigin(0f, 0.5f)
            (fadeIn(tween(WalletzMotion.ms(260), WalletzMotion.ms(80), EaseOutCubic)) +
                scaleIn(
                    animationSpec = HigMotion.snappy(),
                    initialScale = 0.94f,
                    transformOrigin = origin
                ))
                .togetherWith(
                    fadeOut(tween(WalletzMotion.ms(180), easing = FastOutSlowInEasing)) +
                        scaleOut(
                            animationSpec = HigMotion.press(),
                            targetScale = 0.96f,
                            transformOrigin = origin
                        )
                )
                .using(SizeTransform(clip = false) { _, _ -> WalletzMotion.size() })
        },
        label = "walletz_mask_swap"
    ) { hidden ->
        val blur by transition.animateFloat(
            transitionSpec = { tween(WalletzMotion.ms(300), easing = EaseOutCubic) },
            label = "walletz_mask_blur"
        ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
        Box(Modifier.graphicsLayer { applyBackdropBlur(blur, 10f) }) {
            content(hidden)
        }
    }
}

/**
 * false di frame pertama konten, lalu true setelah jeda singkat (menunggu fade-in konten mulai
 * terlihat). Dipakai supaya angka yang baru dibuka tampil di nol dulu, lalu berputar naik ke nilai asli.
 */
@Composable
fun rememberRevealed(): Boolean {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WalletzMotion.ms(90).toLong())
        revealed = true
    }
    return revealed
}

/**
 * Teks/angka berdenyut warna sesaat saat [value] berubah: hijau ([upColor]) kalau naik, merah
 * ([downColor]) kalau turun, lalu kembali normal. Hanya mewarnai piksel teks (SrcAtop).
 *
 * Sengaja TIDAK berdenyut ketika:
 *  - [enabled] false (mis. saldo sedang disensor: warna akan membocorkan arah perubahan),
 *  - [contextKey] berubah (ganti filter/periode: angka berubah karena tampilan, bukan karena transaksi),
 *  - nilai pertama kali dimuat.
 */
@Composable
fun Modifier.walletzValuePulse(
    value: Long,
    enabled: Boolean,
    contextKey: Any? = null,
    upColor: Color = WalletzColors.Income,
    downColor: Color = WalletzColors.Expense
): Modifier {
    val pulse = remember { Animatable(0f) }
    var tint by remember { mutableStateOf(upColor) }
    var previousValue by remember { mutableLongStateOf(value) }
    var previousKey by remember { mutableStateOf(contextKey) }
    LaunchedEffect(value, enabled, contextKey) {
        val old = previousValue
        previousValue = value
        val keyChanged = previousKey != contextKey
        previousKey = contextKey
        if (!enabled || keyChanged || old == value || WalletzMotion.isReduced) return@LaunchedEffect
        tint = if (value > old) upColor else downColor
        pulse.snapTo(1f)
        pulse.animateTo(0f, tween(WalletzMotion.ms(1100), easing = EaseOutCubic))
    }
    return this
        .graphicsLayer {
            compositingStrategy = if (pulse.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val p = pulse.value
            if (p > 0f) {
                drawRect(color = tint.copy(alpha = 0.75f * p), blendMode = BlendMode.SrcAtop)
            }
        }
}

/**
 * Muncul bertahap (fade + naik sedikit) untuk isi sheet/menu, dengan jeda berdasarkan [index].
 * Dipakai di item yang baru dikomposisi saat sheet/menu dibuka. Item ke-[MAX_ENTRANCE_INDEX] ke atas
 * tidak diberi jeda tambahan supaya daftar panjang tidak terasa lambat.
 */
@Composable
fun Modifier.cascadeIn(
    index: Int,
    stepMs: Int = 40,
    durationMs: Int = 360,
    offsetY: Dp = 10.dp
): Modifier {
    val progress = remember { Animatable(if (WalletzMotion.isReduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (WalletzMotion.isReduced) return@LaunchedEffect
        progress.animateTo(
            1f,
            tween(
                durationMillis = WalletzMotion.ms(durationMs),
                delayMillis = WalletzMotion.ms(index.coerceAtMost(MAX_ENTRANCE_INDEX) * stepMs),
                easing = EaseOutCubic
            )
        )
    }
    val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetPx
    }
}

private const val MAX_ENTRANCE_INDEX = 8

/**
 * Mendeteksi id item yang BARU muncul di [ids] dibanding emisi sebelumnya, untuk disorot sebentar.
 * Tidak menandai apa pun pada emisi pertama, saat [resetKey] berubah (ganti filter), atau saat
 * jumlah item baru melebihi [maxBurst] (mis. import/restore massal).
 */
@Composable
fun rememberNewItemIds(ids: List<Long>, resetKey: Any? = null, maxBurst: Int = 3): Set<Long> {
    var previous by remember { mutableStateOf<Set<Long>?>(null) }
    var previousKey by remember { mutableStateOf(resetKey) }
    var fresh by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val current = remember(ids) { ids.toSet() }
    LaunchedEffect(current, resetKey) {
        val before = previous
        val keyChanged = previousKey != resetKey
        previous = current
        previousKey = resetKey
        fresh = if (before == null || keyChanged) {
            emptySet()
        } else {
            val added = current - before
            if (added.size in 1..maxBurst) added else emptySet()
        }
    }
    return fresh
}

/**
 * Dipakai field input: mengembalikan hitungan yang naik setiap kali [errorText] muncul/berganti
 * ATAU [shakeTrigger] bertambah (mis. user menekan Simpan lagi dengan error yang sama), disertai
 * haptic penolakan. Pasangkan dengan [walletzShake].
 */
@Composable
fun rememberErrorShakeTick(errorText: String?, shakeTrigger: Int): Int {
    val haptics = rememberWalletzHaptics()
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(errorText, shakeTrigger) {
        if (!errorText.isNullOrBlank()) {
            tick++
            haptics.reject()
        }
    }
    return tick
}

/**
 * Masuk menu konteks ala iOS: membesar dari ~84% dengan spring kenyal, berporos di tepi atas, sambil memudar masuk.
 * Dilewati saat Reduce Motion aktif.
 */
@Composable
fun Modifier.walletzMenuPop(): Modifier {
    val progress = remember { Animatable(if (WalletzMotion.isReduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!WalletzMotion.isReduced) progress.animateTo(1f, HigMotion.bouncyPress())
    }
    return this.graphicsLayer {
        val v = progress.value
        val sc = 0.84f + 0.16f * v
        scaleX = sc
        scaleY = sc
        alpha = v.coerceIn(0f, 1f)
        transformOrigin = TransformOrigin(0.5f, 0f)
    }
}
