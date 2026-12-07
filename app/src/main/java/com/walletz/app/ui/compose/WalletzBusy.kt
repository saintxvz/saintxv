package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import androidx.compose.foundation.layout.PaddingValues
import com.walletz.app.ui.hig.GlassPill
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Angka waktu indikator proses. Bukan durasi animasi, jadi tidak ikut slider Kecepatan. */
internal object BusyTiming {
    /** Proses yang lebih cepat dari ini tidak pernah menampilkan pill (hindari kedip). */
    const val SHOW_AFTER_MS = 250L

    /** Begitu pill muncul, ia tampil minimal selama ini. */
    const val MIN_VISIBLE_MS = 500L

    /** Sisa waktu agar pill yang tampil sejak [shownAtMs] genap [MIN_VISIBLE_MS]. */
    fun remainingVisibleMs(shownAtMs: Long, nowMs: Long): Long =
        (shownAtMs + MIN_VISIBLE_MS - nowMs).coerceIn(0L, MIN_VISIBLE_MS)
}

/**
 * Penghitung proses yang sedang berjalan. [end] tidak pernah membuat hitungan di bawah nol,
 * jadi pemanggilan berlebih (mis. karena exception) tidak merusak status. Hanya untuk main thread.
 */
internal class BusyCounter {
    var active: Int = 0
        private set

    fun begin() {
        active++
    }

    /** @return true bila ini proses terakhir yang selesai (hitungan kembali ke nol). */
    fun end(): Boolean {
        if (active <= 0) return false
        active--
        return active == 0
    }
}

/**
 * Status indikator proses untuk export/import. Bungkus pekerjaan dengan [track]; pill hanya tampil
 * bila pekerjaan lebih lama dari [BusyTiming.SHOW_AFTER_MS], lalu tampil minimal
 * [BusyTiming.MIN_VISIBLE_MS]. [track] baru kembali setelah pill selesai keluar, jadi pemanggil
 * bisa langsung menampilkan snackbar hasil sesudahnya.
 */
@Stable
class WalletzBusyState {
    var label: String by mutableStateOf("")
        private set
    var visible: Boolean by mutableStateOf(false)
        private set

    private val counter = BusyCounter()
    private var shownAtMs = 0L

    suspend fun <T> track(text: String, block: suspend () -> T): T {
        counter.begin()
        label = text
        try {
            return coroutineScope {
                val gate = launch {
                    delay(BusyTiming.SHOW_AFTER_MS)
                    if (!visible) {
                        visible = true
                        shownAtMs = SystemClock.elapsedRealtime()
                    }
                }
                try {
                    block()
                } finally {
                    gate.cancel()
                }
            }
        } finally {
            // Selalu dijalankan, juga saat exception atau pembatalan: pill tidak boleh menggantung.
            release()
        }
    }

    private suspend fun release() {
        if (!counter.end()) return
        if (!visible) return
        try {
            delay(BusyTiming.remainingVisibleMs(shownAtMs, SystemClock.elapsedRealtime()))
        } finally {
            visible = false
        }
        // Tunggu animasi keluar pill selesai sebelum pemanggil menampilkan snackbar hasil.
        if (!WalletzMotion.isReduced) delay(WalletzMotion.ms(PILL_EXIT_MS).toLong())
    }

    internal companion object {
        const val PILL_ENTER_MS = 200
        const val PILL_EXIT_MS = 160
    }
}

@Composable
fun rememberWalletzBusyState(): WalletzBusyState = remember { WalletzBusyState() }

/** Overlay di atas konten layar utama: pill kecil bergaya glass di tengah atas. */
@Composable
fun WalletzBusyOverlay(state: WalletzBusyState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = HigSpace.Tight),
        contentAlignment = Alignment.TopCenter
    ) {
        WalletzBusyPill(visible = state.visible, label = state.label)
    }
}

@Composable
fun WalletzBusyPill(visible: Boolean, label: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(WalletzMotion.enter(WalletzBusyState.PILL_ENTER_MS)) +
            scaleIn(WalletzMotion.enter(WalletzBusyState.PILL_ENTER_MS), initialScale = 0.92f),
        exit = fadeOut(WalletzMotion.exit(WalletzBusyState.PILL_EXIT_MS)) +
            scaleOut(WalletzMotion.exit(WalletzBusyState.PILL_EXIT_MS), targetScale = 0.96f)
    ) {
        GlassPill(
            backdrop = currentWalletzBackdrop(),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            contentPadding = PaddingValues(horizontal = HigSpace.Base, vertical = HigSpace.Tight)
        ) {
            WalletzSpinner(
                contentDescription = stringResource(R.string.cd_busy_progress),
                color = WalletzColors.TextPrimary
            )
            Text(text = label, style = WalletzText.Caption, color = WalletzColors.TextPrimary)
        }
    }
}

/**
 * Spinner arc kecil. Saat Reduce Motion aktif arc statis dan tidak ada infinite transition sama
 * sekali. Rotasi dibaca hanya di blok gambar (tanpa recomposition per frame).
 */
@Composable
private fun WalletzSpinner(contentDescription: String, color: Color) {
    val rotation: State<Float>? = if (WalletzMotion.isReduced) {
        null
    } else {
        rememberInfiniteTransition(label = "busy_spinner").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = WalletzMotion.ms(900), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "busy_spinner_rotation"
        )
    }
    Canvas(
        modifier = Modifier
            .size(14.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val stroke = 2.dp.toPx()
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(stroke / 2f, stroke / 2f)
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke)
        )
        rotate(degrees = rotation?.value ?: 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}
