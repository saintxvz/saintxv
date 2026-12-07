package com.walletz.app.ui.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.theme.WalletzColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween as indicatorTween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size as IndicatorSize
import kotlin.math.abs
import kotlin.math.sign
import androidx.compose.ui.composed
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/** Current downward pull-to-overscroll offset (px) for Large Title stretch/follow in [WalletzHeader]. */
val LocalHeaderPullOffset = staticCompositionLocalOf<MutableFloatState> { mutableFloatStateOf(0f) }

/**
 * iOS-style rubber-band [OverscrollEffect] that translates content with progressive resistance
 * instead of stretching, and springs back with release velocity.
 */
@Stable
class IosOverscrollEffect(
    private val scope: CoroutineScope,
    private val headerPullState: MutableFloatState? = null,
    private val pullRefresh: IosPullRefreshState? = null
) : OverscrollEffect {

    private val offsetX = Animatable(0f)
    private val offsetY = Animatable(0f)

    override val isInProgress: Boolean
        get() = abs(offsetX.value) > 0.5f || abs(offsetY.value) > 0.5f

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(
            measurable: Measurable,
            constraints: Constraints
        ): MeasureResult {
            val placeable = measurable.measure(constraints)
            viewportWidth = placeable.width.toFloat()
            viewportHeight = placeable.height.toFloat()
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationX = offsetX.value
                    translationY = offsetY.value
                }
            }
        }
    }

    private var viewportWidth = 0f
    private var viewportHeight = 0f

    /**
     * Rumus rubber band UIScrollView: offset = (1 - 1 / (x * c / d + 1)) * d, dengan c = 0.55 dan d = ukuran
     * viewport, jadi hasilnya sama di semua kerapatan layar. Mengembalikan tambahan offset untuk [delta]
     * jari saat offset sekarang [current] (satu arah dengan delta).
     */
    private fun rubberBand(delta: Float, current: Float, dimension: Float): Float {
        if (dimension <= 0f) return delta * 0.55f / (1f + abs(current) / 140f)
        val c = 0.55f
        val dir = sign(delta)
        val cur = if (sign(current) == dir) abs(current) else 0f
        val frac = (cur / dimension).coerceAtMost(0.95f)
        val rawPull = dimension / c * (1f / (1f - frac) - 1f)
        val newOffset = (1f - 1f / ((rawPull + abs(delta)) * c / dimension + 1f)) * dimension
        return dir * newOffset - current
    }

    private fun updateHeaderPull(y: Float) {
        // Batas 220 px menjaga gerak header tetap seperti sebelum rubber band berbasis viewport.
        headerPullState?.floatValue = y.coerceIn(0f, 220f)
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset
    ): Offset {
        // Pre-scroll: relax any active overscroll if user reverses direction
        val preY = relaxAxis(delta.y, offsetY) { updateHeaderPull(it) }
        val preX = relaxAxis(delta.x, offsetX) {}
        val preConsumed = Offset(preX, preY)

        val leftForScroll = delta - preConsumed
        val consumedByScroll = performScroll(leftForScroll)
        val overscrollDelta = leftForScroll - consumedByScroll

        if (source == NestedScrollSource.UserInput && !WalletzMotion.isReduced) {
            if (abs(overscrollDelta.y) > 0.5f) {
                scope.launch {
                    val next = offsetY.value + rubberBand(overscrollDelta.y, offsetY.value, viewportHeight)
                    offsetY.snapTo(next)
                    updateHeaderPull(next)
                }
            }
            if (abs(overscrollDelta.x) > 0.5f) {
                scope.launch {
                    val next = offsetX.value + rubberBand(overscrollDelta.x, offsetX.value, viewportWidth)
                    offsetX.snapTo(next)
                }
            }
        }
        return preConsumed + consumedByScroll
    }

    private inline fun relaxAxis(
        delta: Float,
        anim: Animatable<Float, *>,
        crossinline onUpdate: (Float) -> Unit
    ): Float {
        val cur = anim.value
        if (abs(cur) <= 0.5f || sign(delta) == sign(cur)) return 0f
        val next = cur + delta
        return if (sign(cur) != sign(next)) {
            scope.launch {
                anim.snapTo(0f)
                onUpdate(0f)
            }
            -cur
        } else {
            scope.launch {
                anim.snapTo(next)
                onUpdate(next)
            }
            delta
        }
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity
    ) {
        // Tarikan ke bawah yang sudah melewati ambang saat jari dilepas memicu refresh (seperti UIRefreshControl).
        val armedRefresh = pullRefresh != null &&
            offsetY.value >= IosPullRefreshState.THRESHOLD_PX &&
            !WalletzMotion.isReduced
        val consumed = performFling(velocity)
        val remaining = velocity - consumed
        if (armedRefresh) pullRefresh.trigger(scope)
        scope.launch {
            if (WalletzMotion.isReduced) {
                offsetY.snapTo(0f)
                updateHeaderPull(0f)
            } else {
                // Subtle bounce if hitting edge with fling velocity, then spring back to 0
                if (abs(remaining.y) > 120f && abs(offsetY.value) < 4f) {
                    val impulse = (remaining.y * 0.025f).coerceIn(-64f, 64f)
                    offsetY.snapTo(impulse)
                    updateHeaderPull(impulse)
                }
                offsetY.animateTo(0f, HigMotion.smooth(), initialVelocity = remaining.y) {
                    updateHeaderPull(value)
                }
                updateHeaderPull(0f)
            }
        }
        scope.launch {
            if (WalletzMotion.isReduced) {
                offsetX.snapTo(0f)
            } else {
                offsetX.animateTo(0f, HigMotion.smooth(), initialVelocity = remaining.x)
            }
        }
    }
}

@Stable
class IosOverscrollFactory(
    private val scope: CoroutineScope,
    private val headerPullState: MutableFloatState,
    private val pullRefresh: IosPullRefreshState? = null
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect =
        IosOverscrollEffect(scope = scope, headerPullState = headerPullState, pullRefresh = pullRefresh)

    override fun equals(other: Any?): Boolean =
        other is IosOverscrollFactory && other.scope === scope &&
            other.headerPullState === headerPullState && other.pullRefresh === pullRefresh

    override fun hashCode(): Int =
        31 * (31 * scope.hashCode() + headerPullState.hashCode()) + (pullRefresh?.hashCode() ?: 0)
}

@Composable
fun rememberIosOverscrollFactory(
    headerPullState: MutableFloatState,
    pullRefresh: IosPullRefreshState? = null
): OverscrollFactory {
    val scope = rememberCoroutineScope()
    return remember(scope, headerPullState, pullRefresh) { IosOverscrollFactory(scope, headerPullState, pullRefresh) }
}

/**
 * Fling dengan deselerasi seperti UIScrollView. decelerationRate normal iOS = 0.998 per ms, atau sekitar 2.0 per
 * detik. exponentialDecay memakai friksi 4.2 x frictionMultiplier per detik, jadi 2.0 / 4.2 = 0.48 (dipakai di bawah).
 */
@Composable
fun rememberIosFlingBehavior(): FlingBehavior {
    val decaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 0.48f) }
    return remember(decaySpec) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (abs(initialVelocity) <= 1f) return initialVelocity
                var velocityLeft = initialVelocity
                var lastValue = 0f
                AnimationState(initialValue = 0f, initialVelocity = initialVelocity).animateDecay(decaySpec) {
                    val delta = value - lastValue
                    val consumed = scrollBy(delta)
                    lastValue = value
                    velocityLeft = this.velocity
                    if (abs(delta - consumed) > 0.5f) {
                        this.cancelAnimation()
                    }
                }
                return velocityLeft
            }
        }
    }
}

/**
 * Soft iOS-style top scroll edge fade so list cards dissolve smoothly under the header when scrolled.
 */
@Composable
fun Modifier.iosTopScrollEdgeFade(listState: LazyListState): Modifier {
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6
        }
    }
    val edgeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = WalletzMotion.exit(180),
        label = "ios_top_edge_fade"
    )
    if (edgeAlpha <= 0.001f) return this
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fadePx = 14.dp.toPx()
            val topAlpha = 1f - edgeAlpha
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = topAlpha),
                    1f to Color.Black,
                    startY = 0f,
                    endY = fadePx
                ),
                size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                blendMode = BlendMode.DstIn
            )
            drawLine(
                color = WalletzColors.Separator.copy(alpha = 0.50f * edgeAlpha),
                start = Offset(0f, 0.5.dp.toPx()),
                end = Offset(size.width, 0.5.dp.toPx()),
                strokeWidth = 0.5.dp.toPx()
            )
        }
}

/**
 * Indikator scroll tipis ala iOS: kapsul putih transparan di tepi kanan, muncul saat list bergulir lalu memudar
 * setelah diam sebentar. Posisi dan tinggi diperkirakan dari ukuran rata-rata item yang terlihat.
 */
@Composable
fun Modifier.iosScrollIndicator(listState: LazyListState): Modifier {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                alpha.animateTo(1f, indicatorTween(100))
            } else {
                delay(700)
                alpha.animateTo(0f, indicatorTween(320))
            }
        }
    }
    return this.drawWithContent {
        drawContent()
        val a = alpha.value
        if (a <= 0.01f) return@drawWithContent
        val info = listState.layoutInfo
        val visible = info.visibleItemsInfo
        if (visible.isEmpty() || info.totalItemsCount == 0) return@drawWithContent
        val avg = visible.sumOf { it.size }.toFloat() / visible.size
        val viewport = (info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding).toFloat()
        val content = avg * info.totalItemsCount
        if (viewport <= 0f || content <= viewport * 1.05f) return@drawWithContent
        val first = visible.first()
        val scrolled = (first.index * avg - first.offset).coerceIn(0f, content - viewport)
        val minThumb = 28.dp.toPx()
        val thumbH = (viewport / content * viewport).coerceIn(minThumb, viewport)
        val travel = viewport - thumbH
        val y = info.beforeContentPadding + scrolled / (content - viewport) * travel
        val w = 2.5.dp.toPx()
        drawRoundRect(
            color = WalletzColors.ScrollIndicator.copy(alpha = WalletzColors.ScrollIndicator.alpha * a),
            topLeft = Offset(size.width - w - 2.dp.toPx(), y),
            size = IndicatorSize(w, thumbH),
            cornerRadius = CornerRadius(w / 2f)
        )
    }
}


/**
 * iOS-style interactive drag-to-dismiss keyboard: hides the software keyboard and clears focus
 * as soon as the user starts dragging a list or sheet vertically.
 */
fun Modifier.iosDragToDismissKeyboard(): Modifier = composed {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val conn = remember(keyboard, focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 4f) {
                    keyboard?.hide()
                    focusManager.clearFocus(force = false)
                }
                return Offset.Zero
            }
        }
    }
    this.nestedScroll(conn)
}
