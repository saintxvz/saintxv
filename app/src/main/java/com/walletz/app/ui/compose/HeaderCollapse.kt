package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.core.animate
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt

/**
 * State untuk header 2-tahap yang menciut lembut saat list di-scroll:
 * - Tahap 1 (`stage1Progress`: 0..1 pada `progress` 0..0.66): bagian bawah kartu saldo
 *   (pocket + ringkasan) dan baris chip menciut lembut hingga kartu saldo tersisa ½ atas.
 * - Tahap 2 (`stage2Progress`: 0..1 pada `progress` 0.66..1): bar judul atas (`WalletzHeader`)
 *   menciut ke atas sehingga sisa ½ kartu saldo naik mulus menggantikan posisi Top Bar.
 */
@Stable
class HeaderCollapseState {
    companion object {
        const val STAGE1_SPLIT = 0.66f
        // Faktor bantalan jarak geser agar transisi collapse terasa lebih lembut & tidak terburu-buru.
        private const val TRAVEL_CUSHION = 1.18f
    }

    /** 0f = terbuka penuh, 1f = menciut penuh (tahap 1 + tahap 2). */
    var progress by mutableFloatStateOf(0f)
        private set

    /**
     * Mode kartu ringkas (1 dompet): jatah progres tahap 1 mengikuti tinggi sebenarnya tahap 1 vs
     * tahap 2, supaya laju menciut tetap 1:1 dengan jari walau kartu lebih pendek.
     * Mode lain tetap memakai [STAGE1_SPLIT] bawaan (perilaku lama tidak berubah).
     */
    internal var dynamicSplit: Boolean = false

    private val stage1Split: Float
        get() {
            val total = stage1MaxPx + stage2MaxPx
            return if (!dynamicSplit || total <= 0f) STAGE1_SPLIT
            else (stage1MaxPx / total).coerceIn(0.35f, 0.8f)
        }

    /** Progres tahap 1 (0f..1f): menciutkan setengah bawah kartu saldo & filter chip. */
    val stage1Progress: Float
        get() = (progress / stage1Split).coerceIn(0f, 1f)

    /** Progres tahap 2 (0f..1f): menaikkan sisa ½ kartu saldo ke posisi Top Bar. */
    val stage2Progress: Float
        get() = ((progress - stage1Split) / (1f - stage1Split)).coerceIn(0f, 1f)

    /**
     * Gerbang collapse, diisi dari luar (lihat [rememberListNeedsScroll]). false = isi list belum
     * cukup panjang untuk di-scroll, jadi gestur ke atas tidak menciutkan header. Default true
     * (perilaku lama) supaya pemakai lain yang tidak mengisinya tidak berubah.
     */
    var collapseAllowed: Boolean = true

    /** Tinggi penuh area tahap 1 & tahap 2, diisi saat measure. */
    internal var stage1MaxPx: Float = 0f

    /**
     * Tambahan tinggi blok saldo atas (mode 1 dompet) yang ikut menciut di tahap 1.
     * Diisi oleh layout blok saldo, dibaca [verticalCollapse] agar jarak scroll tetap pas.
     */
    internal var heroExtraPx: Float = 0f
    internal var stage2MaxPx: Float = 0f

    private val effectiveMaxPx: Float
        get() = (stage1MaxPx + stage2MaxPx) * TRAVEL_CUSHION

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val max = effectiveMaxPx
            if (max <= 0f || available.y >= 0f) return Offset.Zero
            if (!collapseAllowed) return Offset.Zero
            val old = progress
            val new = (old - available.y / max).coerceIn(0f, 1f)
            progress = new
            return Offset(0f, -(new - old) * max)
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val max = effectiveMaxPx
            if (max <= 0f || available.y <= 0f) return Offset.Zero
            val old = progress
            val new = (old - available.y / max).coerceIn(0f, 1f)
            progress = new
            return Offset(0f, -(new - old) * max)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val p = progress
            if (p > 0f && p < 1f) {
                // Dorongan fling ringan ikut membantu transisi berlabuh dengan lembut ke titik terdekat.
                val projected = (p - available.y * 0.00009f).coerceIn(0f, 1f)
                val split = stage1Split
                val target = when {
                    projected < split * 0.48f -> 0f
                    projected < (split + 1f) * 0.5f -> split
                    else -> 1f
                }
                animateTo(target)
            }
            return Velocity.Zero
        }
    }

    /** Animasikan progress ke target (0f, STAGE1_SPLIT, atau 1f) dengan spring teredam lembut. */
    suspend fun animateTo(target: Float) {
        val from = progress
        if (from == target) return
        animate(
            initialValue = from,
            targetValue = target,
            animationSpec = WalletzMotion.headerSnap()
        ) { value, _ -> progress = value }
    }
}

/**
 * Tahap 1: menciutkan tinggi & melarutkan opasitas secara lembut sesuai [HeaderCollapseState.stage1Progress].
 * Progress dibaca di blok layout dan graphicsLayer, jadi TIDAK memicu recompose.
 */
fun Modifier.verticalCollapse(
    state: HeaderCollapseState,
    trackMaxPx: Boolean = true
): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        if (trackMaxPx) state.stage1MaxPx = placeable.height.toFloat() + state.heroExtraPx
        val p = state.stage1Progress
        val h = (placeable.height * (1f - p)).roundToInt()
        val gentleParallaxY = -((placeable.height - h) * 0.25f).roundToInt()
        layout(placeable.width, h) { placeable.placeRelative(0, gentleParallaxY) }
    }
    .clipToBounds()
    .graphicsLayer {
        val fade = (1f - state.stage1Progress * 1.15f).coerceIn(0f, 1f)
        alpha = fade * fade
    }

/**
 * Tahap 2: menggeser & menciutkan bar judul atas secara lembut sesuai [HeaderCollapseState.stage2Progress]
 * setelah tahap 1 selesai, sehingga sisa ½ kartu saldo naik mulus ke posisi Top Bar.
 */
fun Modifier.verticalCollapseStage2(
    state: HeaderCollapseState
): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        state.stage2MaxPx = placeable.height.toFloat()
        val p = state.stage2Progress
        val h = (placeable.height * (1f - p)).roundToInt()
        val offsetY = -(placeable.height - h)
        layout(placeable.width, h) { placeable.placeRelative(0, offsetY) }
    }
    .clipToBounds()
    .graphicsLayer {
        val fade = (1f - state.stage2Progress * 1.2f).coerceIn(0f, 1f)
        alpha = fade * fade
    }

/**
 * true bila isi [listState] lebih tinggi daripada area list saat header terbuka penuh, yaitu list
 * memang perlu di-scroll. Dipakai sebagai gerbang [HeaderCollapseState.collapseAllowed].
 *
 * - Header terbuka penuh: pakai [LazyListState.canScrollForward]/[LazyListState.canScrollBackward].
 * - Header sedang menciut: area list sudah lebih lega, jadi "bisa di-scroll sekarang" bisa false
 *   padahal isinya tetap melebihi area saat terbuka. Karena itu isi dibandingkan dengan tinggi
 *   area list yang dicatat terakhir kali header terbuka penuh. Tanpa ini, header yang baru
 *   separuh menciut akan dianggap "tidak perlu scroll" lalu memantul balik di tengah gestur.
 */
@Composable
fun rememberListNeedsScroll(
    listState: LazyListState,
    collapse: HeaderCollapseState
): State<Boolean> {
    var expandedViewportPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(listState, collapse) {
        snapshotFlow {
            if (collapse.progress == 0f) {
                val info = listState.layoutInfo
                info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
            } else {
                0
            }
        }.collect { px -> if (px > 0) expandedViewportPx = px }
    }
    return remember(listState, collapse) {
        derivedStateOf {
            val scrollableNow = listState.canScrollForward || listState.canScrollBackward
            if (scrollableNow || collapse.progress == 0f) {
                scrollableNow
            } else {
                val items = listState.layoutInfo.visibleItemsInfo
                if (items.isEmpty()) {
                    false
                } else {
                    val first = items.first()
                    val last = items.last()
                    (last.offset + last.size - first.offset) > expandedViewportPx
                }
            }
        }
    }
}
