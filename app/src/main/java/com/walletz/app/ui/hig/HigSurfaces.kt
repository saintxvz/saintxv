// HigSurfaces.kt - glass surfaces for whole-screen glass: card, pill, button, chip, segmented control, dialog, sheet,
// snackbar. Everything is built on GlassSurface, so they all pick up the same tiers, tint and rim. Never hand-roll glass in a screen
// (gradient + alpha + border): if a surface is missing here, add it to this file first, then use it.
// Dialog and sheet are IN-HIERARCHY overlays (not Dialog/ModalBottomSheet windows) so they can sample the real backdrop.
// Place them as siblings ABOVE the glassSource node, inside the screen's root Box. Requires androidx.activity-compose.
// Written without a Kotlin compiler available: compile it first and fix only what the compiler flags.
package com.walletz.app.ui.hig
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import com.walletz.app.ui.compose.WalletzMotion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineStart
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified as isOffsetSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.walletz.app.ui.compose.rememberWalletzHaptics
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import android.view.View
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.mutableStateOf
import kotlin.math.max
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventPass
import com.walletz.app.ui.compose.UndoCountdownRing
import androidx.compose.runtime.key
import androidx.compose.foundation.shape.CornerSize
import com.walletz.app.ui.theme.WalletzColors

private val DialogRadius = 28.dp

// ---------------------------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------------------------

/** Readable content color for text and icons drawn on a glass surface with the given [accent] tint. */
@Composable
fun glassOnAccent(accent: Color): Color {
    val s = MaterialTheme.colorScheme
    if (!accent.isSpecified) return s.onSurface
    return when (accent) {
        s.primary -> s.onPrimary
        s.secondary -> s.onSecondary
        s.tertiary -> s.onTertiary
        s.error -> s.onError
        else -> {
            val effective = if (accent.alpha < 1f) accent.compositeOver(s.surface) else accent
            if (effective.luminance() > 0.52f) s.onSurface else s.onPrimary
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Pill, button, chip
// ---------------------------------------------------------------------------------------------

/**
 * Capsule glass container: date pills, status pills, busy indicators. Pass [onClick] to make it a button
 * (lifts on press, ticks, 48.dp hit area). [accent] tints it; use that for the one primary action only.
 */
@Composable
fun GlassPill(
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Color = Color.Unspecified,
    minHeight: Dp = HigSize.ControlVisual,
    useBackdrop: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = HigSpace.Card),
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) (if (useBackdrop) 1.06f else 0.97f) else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.liquid(),
        label = "glassPillLift",
    )
    val glassPress = if (onClick != null && useBackdrop) rememberGlassPress(interaction) else null
    val haptic = rememberWalletzHaptics()
    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.tick()
                    onClick()
                },
            )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (onClick != null) Modifier.glassTouchSpecular() else Modifier)
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (useBackdrop) {
            GlassSurface(
                backdrop = backdrop,
                modifier = Modifier.heightIn(min = minHeight),
                shape = CircleShape,
                accent = accent,
                press = glassPress,
            ) {
                CompositionLocalProvider(LocalContentColor provides glassOnAccent(accent)) {
                    Row(
                        modifier = Modifier.padding(contentPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                        content = content,
                    )
                }
            }
        } else {
            val fillColor = if (accent.isSpecified) accent else scheme.onSurface.copy(alpha = 0.08f)
            Box(
                modifier = Modifier
                    .heightIn(min = minHeight)
                    .clip(CircleShape)
                    .background(fillColor)
                    .then(
                        if (!accent.isSpecified) {
                            Modifier.border(0.5.dp, scheme.onSurface.copy(alpha = 0.06f), CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides glassOnAccent(accent)) {
                    Row(
                        modifier = Modifier.padding(contentPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * Text button on glass. [prominent] = tinted with the theme primary.
 * Pass [useBackdrop] = false when placed inside a [GlassSheet] to avoid glass-on-glass.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    useBackdrop: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val accent = when {
        isDestructive -> com.walletz.app.ui.theme.WalletzColors.Danger.copy(alpha = 0.14f)
        prominent -> MaterialTheme.colorScheme.primary
        else -> Color.Unspecified
    }
    GlassPill(
        backdrop = backdrop,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.52f)
            .semantics { if (!enabled) disabled() },
        onClick = if (enabled) onClick else null,
        accent = accent,
        minHeight = HigSize.Button,
        useBackdrop = useBackdrop,
        contentPadding = PaddingValues(horizontal = HigSpace.Section),
    ) {
        if (leading != null) leading()
        Text(
            text = text,
            style = HigType.Headline,
            color = if (isDestructive) com.walletz.app.ui.theme.WalletzColors.Danger else LocalContentColor.current,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** Filter or wallet chip on glass. Selected chips are tinted with the theme primary. */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    GlassPill(
        backdrop = backdrop,
        modifier = modifier.semantics { this.selected = selected },
        onClick = onClick,
        accent = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
        contentPadding = PaddingValues(horizontal = HigSpace.Base),
    ) {
        if (leading != null) leading()
        Text(
            text = label,
            style = HigType.Subheadline.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Card
// ---------------------------------------------------------------------------------------------

// ---------------------------------------------------------------------------------------------
// Segmented control
// ---------------------------------------------------------------------------------------------

/** Segmented control with a glass track and a sliding thumb (tabs such as Transactions / Needs). Keep labels short. */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    allowReselect: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberWalletzHaptics()
    val hasSelection = selectedIndex in options.indices
    val clampedIndex = if (hasSelection) selectedIndex else 0
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HigSize.ControlVisual),
    ) {
        // Track Light Mode iOS 26: fill netral tipis agar tidak terjadi glass-on-glass.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(scheme.onSurface.copy(alpha = 0.08f), CircleShape)
                .border(0.5.dp, scheme.onSurface.copy(alpha = 0.06f), CircleShape)
        )
        BoxWithConstraints(Modifier.fillMaxSize().padding(3.dp)) {
            val itemWidth = maxWidth / options.size.coerceAtLeast(1)
            val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val visualIndex = if (rtl) options.size - 1 - clampedIndex else clampedIndex
            val maxIndex = (options.size - 1).coerceAtLeast(0).toFloat()
            var isDragging by remember { mutableStateOf(false) }
            var dragFraction by remember { mutableStateOf<Float?>(null) }
            val thumbAnim = remember { Animatable(visualIndex.toFloat()) }
            val thumbScope = rememberCoroutineScope()
            LaunchedEffect(visualIndex) {
                if (isDragging) return@LaunchedEffect
                if (thumbAnim.isRunning && thumbAnim.targetValue == visualIndex.toFloat()) return@LaunchedEffect
                if (WalletzMotion.isReduced) thumbAnim.snapTo(visualIndex.toFloat())
                else thumbAnim.animateTo(visualIndex.toFloat(), HigMotion.liquid())
            }
            val currentItemWidthPx by rememberUpdatedState(itemWidthPx)
            val currentSelected by rememberUpdatedState(selectedIndex)
            val currentOnSelect by rememberUpdatedState(onSelect)
            val currentVisualIndex by rememberUpdatedState(visualIndex)
            val optionInteractions = remember(options.size) { List(options.size) { MutableInteractionSource() } }
            val pressedStates = optionInteractions.map { it.collectIsPressedAsState().value }
            val anyPressed = pressedStates.any { it }
            val isLensActive = isDragging || anyPressed
            val thumbScale by animateFloatAsState(
                targetValue = if (isLensActive) 1.06f else 1f,
                animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.liquid(),
                label = "glassSegmentThumbScale",
            )
            if (hasSelection || isDragging) {
                val thumbModifier = Modifier
                    .offset {
                        val f = if (isDragging) (dragFraction ?: thumbAnim.value) else thumbAnim.value
                        IntOffset((f * itemWidthPx).roundToInt(), 0)
                    }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                if (isLensActive) {
                    GlassSurface(
                        backdrop = backdrop,
                        modifier = thumbModifier,
                        shape = CircleShape,
                        variant = GlassVariant.Clear,
                        accent = Color.White.copy(alpha = 0.22f),
lens = GlassLens.Thumb,
                        blurOverride = HigBlur.ThumbDrag,
                    ) {}
                } else {
                    Box(
                        modifier = thumbModifier
                            .shadow(
                                elevation = 2.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.12f),
                                spotColor = Color.Black.copy(alpha = 0.12f),
                            )
                            .clip(CircleShape)
                            .background(if (WalletzColors.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White)
                            .border(0.5.dp, if (WalletzColors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.06f), CircleShape)
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxSize()
                    .pointerInput(options.size, rtl) {
                        if (options.size <= 1) return@pointerInput
                        val tracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                val w = currentItemWidthPx.coerceAtLeast(1f)
                                isDragging = true
                                tracker.resetTracking()
                                dragFraction = ((startOffset.x / w) - 0.5f).coerceIn(0f, maxIndex)
                            },
                            onDragEnd = {
                                val f = dragFraction
                                val vFrac = tracker.calculateVelocity().x / currentItemWidthPx.coerceAtLeast(1f)
                                isDragging = false
                                dragFraction = null
                                if (f != null) {
                                    // Tujuan diproyeksikan ~120 ms ke depan mengikuti kecepatan jari, seperti paging UIScrollView.
                                    val rawTarget = (f + vFrac * 0.12f).roundToInt().coerceIn(0, options.size - 1)
                                    val index = if (rtl) options.size - 1 - rawTarget else rawTarget
                                    if (index != currentSelected) {
                                        haptic.tick()
                                        currentOnSelect(index)
                                    }
                                    thumbScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        thumbAnim.snapTo(f)
                                        if (WalletzMotion.isReduced) thumbAnim.snapTo(rawTarget.toFloat())
                                        else thumbAnim.animateTo(rawTarget.toFloat(), HigMotion.liquid(), initialVelocity = vFrac)
                                    }
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                dragFraction = null
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val w = currentItemWidthPx.coerceAtLeast(1f)
                            val cur = dragFraction ?: currentVisualIndex.toFloat()
                            val nextF = (cur + dragAmount / w).coerceIn(0f, maxIndex)
                            dragFraction = nextF
                            val raw = nextF.roundToInt().coerceIn(0, options.size - 1)
                            val index = if (rtl) options.size - 1 - raw else raw
                            if (index != currentSelected) {
                                haptic.tick()
                                currentOnSelect(index)
                            }
                        }
                    },
            ) {
                options.forEachIndexed { index, label ->
                    val isSelected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = isSelected,
                                interactionSource = optionInteractions[index],
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected || allowReselect) {
                                        haptic.tick()
                                        onSelect(index)
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = HigType.Subheadline.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) scheme.onSurface else scheme.onSurface.copy(alpha = 0.68f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight(Alignment.CenterVertically),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Dialog, sheet, snackbar (in-hierarchy overlays)
// ---------------------------------------------------------------------------------------------

/**
 * Alert or form dialog as real glass. Replaces AlertDialog/Dialog. The caller owns [visible]: set it to false in
 * [onDismissRequest]. Taps on the scrim and the system back gesture call [onDismissRequest].
 */
@Composable
fun GlassDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(HigSpace.Section),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    var backProgress by remember(visible) { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = visible) { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { event ->
                backProgress = event.progress.coerceIn(0f, 1f)
            }
            backProgress = 0f
            dismiss()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = if (WalletzMotion.isReduced) fadeIn(snap()) else fadeIn(),
            exit = if (WalletzMotion.isReduced) fadeOut(snap()) else fadeOut(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scrim)
                    .pointerInput(Unit) { detectTapGestures { dismiss() } },
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.Center).safeDrawingPadding(),
            // Alert iOS masuk dari skala sedikit lebih besar lalu mengecil ke 1, bukan membesar dari bawah 1.
            enter = if (WalletzMotion.isReduced) {
                fadeIn(snap())
            } else {
                fadeIn(tween(90)) + scaleIn(spring(dampingRatio = 0.84f, stiffness = 400f), initialScale = 1.12f)
            },
            exit = if (WalletzMotion.isReduced) {
                fadeOut(snap())
            } else {
                fadeOut(tween(130)) + scaleOut(spring(dampingRatio = 0.95f, stiffness = 450f), targetScale = 0.96f)
            },
        ) {
            val backScale = 1f - (0.08f * backProgress)
            GlassSurface(
                backdrop = backdrop,
                modifier = modifier
                    .graphicsLayer {
                        scaleX = backScale
                        scaleY = backScale
                        alpha = 1f - (0.18f * backProgress)
                    }
                    .padding(HigSpace.Section)
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = SquircleShape(DialogRadius),
                variant = GlassVariant.Regular,
                accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                blurOverride = 22.dp,
                lens = GlassLens.Deep,
                contentAlignment = Alignment.TopStart,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState(), flingBehavior = com.walletz.app.ui.compose.rememberIosFlingBehavior())
                        .padding(contentPadding),
                    content = content,
                )
            }
        }
    }
}

/**
 * Seberapa dalam sheet menutupi layar utama (0..1), dilaporkan oleh tiap [GlassSheet] mengikuti animasi masuk/keluar
 * dan drag-nya. Layar utama membacanya di blok graphicsLayer untuk mengecil seperti page sheet iOS, jadi skalanya
 * menempel pada posisi sheet (bukan animasi terpisah). Beberapa sheet sekaligus: yang terdalam yang berlaku.
 */
@Stable
class SheetPresentationState {
    private val depths = mutableStateMapOf<Any, Float>()

    val depth: Float get() = depths.values.maxOrNull() ?: 0f

    internal fun report(key: Any, value: Float) {
        depths[key] = value
    }

    internal fun clear(key: Any) {
        depths.remove(key)
    }
}

val LocalSheetPresentation = staticCompositionLocalOf<SheetPresentationState?> { null }

/**
 * Bottom sheet as real glass, floating with a margin and concentric corners. Replaces ModalBottomSheet. Drag the
 * grabber down to dismiss. The caller owns [visible]: set it to false in [onDismissRequest].
 *
 * Aturan konfirmasi form (G14):
 * - Form isian (New Transaction, Add Need, Adjust Balance): gunakan tombol ✕/✓ di header.
 * - Konfirmasi cepat atau destruktif / manajer daftar (Manage Pockets, Reset, Delete): gunakan tombol bawah.
 */
@Composable
fun GlassSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    allowHalfDetent: Boolean = false,
    shrinkBackdrop: Boolean = true,
    edgeAttached: Boolean = false,
    morphFromFab: Boolean = false,
    morphAnchor: Rect? = null,
    reduceMotion: Boolean = false,
    headerTintColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    var backProgress by remember(visible) { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = visible) { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { event ->
                backProgress = event.progress.coerceIn(0f, 1f)
            }
            backProgress = 0f
            dismiss()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = visible
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f

    // Kedalaman sheet untuk layar utama: masuk/keluar (pegas yang sama dengan slide sheet) x relaksasi saat di-drag
    // x faktor detent (sheet setengah tinggi tidak menarik layar mundur, seperti iOS).
    val presentation = LocalSheetPresentation.current
    val presenceKey = remember { Any() }
    val dragFraction = remember { mutableFloatStateOf(0f) }
    val detentFactor = remember { mutableFloatStateOf(1f) }
    // Mulai dari 0 (bukan dari target) supaya sheet yang langsung tampil tetap menganimasikan layar belakang.
    val presenceAnim = remember { Animatable(0f) }
    val sheetKeyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(visible, reduceMotion) {
        if (!visible) sheetKeyboard?.hide()
        val target = if (visible) 1f else 0f
        if (reduceMotion) {
            presenceAnim.snapTo(target)
        } else {
            presenceAnim.animateTo(
                targetValue = target,
                animationSpec = if (visible) spring(dampingRatio = 0.90f, stiffness = 355f) else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
            )
        }
    }
    DisposableEffect(presentation) { onDispose { presentation?.clear(presenceKey) } }
    LaunchedEffect(presentation, reduceMotion, shrinkBackdrop) {
        snapshotFlow {
            if (reduceMotion || !shrinkBackdrop) 0f else presenceAnim.value.coerceIn(0f, 1f) * (1f - dragFraction.floatValue) * detentFactor.floatValue
        }.collect { presentation?.report(presenceKey, it) }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (reduceMotion) fadeIn(androidx.compose.animation.core.snap()) else fadeIn(spring(dampingRatio = 0.88f, stiffness = 390f)),
            exit = if (reduceMotion) fadeOut(androidx.compose.animation.core.snap()) else fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 450f)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - dragFraction.floatValue }
                    .background(scrim)
                    .pointerInput(Unit) { detectTapGestures { dismiss() } },
            )
        }
        val useMorph = morphFromFab && morphAnchor != null && !reduceMotion
        val sheetSpring = spring<IntOffset>(dampingRatio = 0.90f, stiffness = 355f)
        val sheetExitSpring = spring<IntOffset>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
        val cfg = LocalConfiguration.current
        val density = LocalDensity.current
        val hostW = with(density) { cfg.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)
        val hostH = with(density) { cfg.screenHeightDp.dp.toPx() }.coerceAtLeast(1f)
        val anchorRect = if (useMorph) morphAnchor else null
        val morphOriginVal = if (anchorRect != null) morphOrigin(anchorRect, hostW, hostH) else androidx.compose.ui.graphics.TransformOrigin.Center
        val morphScaleVal = if (anchorRect != null) morphInitialScale(anchorRect.width, hostW) else 0.9f
        val sheetEnter = when {
            reduceMotion -> fadeIn(androidx.compose.animation.core.snap())
            useMorph -> fadeIn(tween(110)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 400f),
                initialScale = morphScaleVal,
                transformOrigin = morphOriginVal,
            )
            else -> slideInVertically(sheetSpring) { it }
        }
        val sheetExit = when {
            reduceMotion -> fadeOut(androidx.compose.animation.core.snap())
            useMorph -> fadeOut(tween(110)) + scaleOut(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f),
                targetScale = morphScaleVal,
                transformOrigin = morphOriginVal,
            )
            else -> slideOutVertically(sheetExitSpring) { it }
        }
        if (useMorph) {
            AnimatedVisibility(
                visibleState = visibleState,
                modifier = Modifier.fillMaxSize(),
                enter = sheetEnter,
                exit = sheetExit,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    GlassSheetSurface(
                        backdrop = backdrop,
                        modifier = modifier,
                        scrollable = scrollable,
                        allowHalfDetent = allowHalfDetent,
                        edgeAttached = edgeAttached,
                        maxSheetHeight = maxSheetHeight,
                        backProgress = backProgress,
                        dragFraction = dragFraction,
                        detentFactor = detentFactor,
                        onDismiss = { dismiss() },
                        headerTintColor = headerTintColor,
                        content = content,
                    )
                }
            }
        } else {
            AnimatedVisibility(
                visibleState = visibleState,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = sheetEnter,
                exit = sheetExit,
            ) {
                GlassSheetSurface(
                    backdrop = backdrop,
                    modifier = modifier,
                    scrollable = scrollable,
                    allowHalfDetent = allowHalfDetent,
                    edgeAttached = edgeAttached,
                    maxSheetHeight = maxSheetHeight,
                    backProgress = backProgress,
                    dragFraction = dragFraction,
                    detentFactor = detentFactor,
                    onDismiss = { dismiss() },
                    headerTintColor = headerTintColor,
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun GlassSheetSurface(
    backdrop: GlassBackdrop,
    modifier: Modifier,
    scrollable: Boolean,
    allowHalfDetent: Boolean,
    edgeAttached: Boolean,
    maxSheetHeight: androidx.compose.ui.unit.Dp,
    backProgress: Float,
    dragFraction: MutableFloatState,
    detentFactor: MutableFloatState,
    onDismiss: () -> Unit,
    headerTintColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    var isExpanded by remember(allowHalfDetent) { mutableStateOf(!allowHalfDetent) }
    val halfSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.55f
    val targetMaxHeight by animateDpAsState(
        targetValue = if (isExpanded) maxSheetHeight else halfSheetHeight,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.snappy(),
        label = "sheet_detent_height"
    )
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val hideKbPx = with(density) { 12.dp.toPx() }
    val overDragLimitPx = with(density) { 24.dp.toPx() }
    val dismissPx = with(density) { 80.dp.toPx() }
    val expandPx = with(density) { 56.dp.toPx() }
    val backTranslatePx = with(density) { (44.dp * backProgress).toPx() }
    val backScale = 1f - (0.06f * backProgress)
    // Tinggi sheet terukur: jarak drag untuk "sheet hilang". Layar belakang dan scrim mengikuti jarak ini.
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    // Laporkan posisi drag dan detent ke GlassSheet (dibaca di luar komposisi, tanpa recomposition per frame).
    LaunchedEffect(allowHalfDetent, maxSheetHeight, halfSheetHeight, dismissPx) {
        launch {
            snapshotFlow {
                val range = if (sheetHeightPx > 0f) sheetHeightPx else dismissPx * 2.2f
                dragY.value / range
            }.collect {
                dragFraction.floatValue = it.coerceIn(0f, 1f)
            }
        }
        launch {
            snapshotFlow {
                if (allowHalfDetent) ((targetMaxHeight - halfSheetHeight) / (maxSheetHeight - halfSheetHeight)).coerceIn(0f, 1f) else 1f
            }.collect { detentFactor.floatValue = it }
        }
    }
    // Satu pintu untuk mengakhiri drag (grabber maupun scroll isi): detent, tutup, atau kembali ke posisi awal.
    val sheetSnapSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 390f)
    val detentHaptic = rememberWalletzHaptics()
    val finishDrag: (Float) -> Unit = { vy ->
        scope.launch {
            when {
                allowHalfDetent && !isExpanded && (dragY.value < -expandPx || vy < -600f) -> {
                    isExpanded = true
                    detentHaptic.rigid()
                    if (WalletzMotion.isReduced) dragY.snapTo(0f) else dragY.animateTo(0f, sheetSnapSpring, initialVelocity = vy)
                }
                allowHalfDetent && isExpanded && (dragY.value in expandPx..dismissPx || vy in 450f..1100f) -> {
                    isExpanded = false
                    detentHaptic.rigid()
                    if (WalletzMotion.isReduced) dragY.snapTo(0f) else dragY.animateTo(0f, sheetSnapSpring, initialVelocity = vy)
                }
                dragY.value > dismissPx || vy > 1100f -> {
                    keyboard?.hide()
                    val dismissTarget = if (sheetHeightPx > 0f) sheetHeightPx else dismissPx * 2.2f
                    if (WalletzMotion.isReduced) dragY.snapTo(dismissTarget) else dragY.animateTo(dismissTarget, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 450f), initialVelocity = vy)
                    onDismiss()
                }
                else -> {
                    if (WalletzMotion.isReduced) dragY.snapTo(0f) else dragY.animateTo(0f, sheetSnapSpring, initialVelocity = vy)
                }
            }
        }
    }
    val currentFinishDrag by rememberUpdatedState(finishDrag)
    // Seperti sheet iOS: isi yang sudah di paling atas menarik sheet turun saat di-scroll ke bawah, dan scroll
    // ke atas lebih dulu mengembalikan sheet sebelum isi bergulir.
    val sheetNestedScroll = remember(dragY, scope) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || dragY.value <= 0f) return Offset.Zero
                val consumed = maxOf(available.y, -dragY.value)
                scope.launch(start = CoroutineStart.UNDISPATCHED) { dragY.snapTo(dragY.value + consumed) }
                return Offset(0f, consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                val nextY = dragY.value + available.y
                if (nextY > hideKbPx) keyboard?.hide()
                scope.launch(start = CoroutineStart.UNDISPATCHED) { dragY.snapTo(nextY) }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (kotlin.math.abs(dragY.value) < 0.5f) return Velocity.Zero
                currentFinishDrag(available.y)
                return available
            }
        }
    }
    val outerPlacementMod = if (edgeAttached) {
        Modifier
            .fillMaxWidth()
            .imePadding()
    } else {
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = HigSpace.Tight, vertical = HigSpace.Tight)
    }
    val sheetShape = if (edgeAttached) {
        SquircleShape(topStart = CornerSize(HigRadius.Sheet), topEnd = CornerSize(HigRadius.Sheet), bottomEnd = CornerSize(0.dp), bottomStart = CornerSize(0.dp))
    } else {
        SquircleShape(HigRadius.Sheet)
    }
    GlassSurface(
        backdrop = backdrop,
        modifier = modifier
            .nestedScroll(sheetNestedScroll)
            .onSizeChanged { sheetHeightPx = it.height.toFloat() }
            .then(outerPlacementMod)
            .offset { IntOffset(0, dragY.value.roundToInt()) }
            .graphicsLayer {
                scaleX = backScale
                scaleY = backScale
                translationY = backTranslatePx
                alpha = 1f - (0.14f * backProgress)
            },
        shape = sheetShape,
        variant = GlassVariant.Regular,
        accent = if (WalletzColors.isDark) {
            WalletzColors.MonoSurface.copy(alpha = 0.99f)
        } else {
            WalletzColors.MonoSurfaceElevated.copy(alpha = 0.98f)
        },
        blurOverride = 6.dp,
        lens = GlassLens.None,
        contentAlignment = Alignment.TopStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    if (!WalletzColors.isDark && headerTintColor != Color.Unspecified) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(headerTintColor.copy(alpha = 0.08f), Color.Transparent),
                                center = Offset(size.width * 0.5f, 0f),
                                radius = size.width * 0.85f
                            )
                        )
                    }
                    drawContent()
                    val outline = sheetShape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = Brush.verticalGradient(
                            colors = if (WalletzColors.isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.05f),
                                    Color.White.copy(alpha = 0.02f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.50f),
                                    Color.White.copy(alpha = 0.16f),
                                    Color.Black.copy(alpha = 0.04f)
                                )
                            }
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
        ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp)
                    .pointerInput(allowHalfDetent, isExpanded) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = { finishDrag(tracker.calculateVelocity().y) },
                            onDragCancel = {
                                scope.launch { dragY.animateTo(0f, sheetSnapSpring) }
                            },
                        ) { change, amount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val minDrag = if (allowHalfDetent && !isExpanded) -expandPx * 2f else -overDragLimitPx
                            val delta = if ((isExpanded || !allowHalfDetent) && (dragY.value < 0f || (dragY.value == 0f && amount < 0f))) {
                                val pulled = kotlin.math.abs(dragY.value)
                                val resist = 1f / (1f + (pulled / overDragLimitPx.coerceAtLeast(1f)) * 2.2f)
                                amount * (0.34f * resist)
                            } else {
                                amount
                            }
                            val nextY = (dragY.value + delta).coerceAtLeast(minDrag)
                            if (nextY > hideKbPx) keyboard?.hide()
                            scope.launch {
                                dragY.snapTo(nextY)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                HigGrabber()
            }
            val scrollMod = if (scrollable) {
                Modifier
                    .verticalScroll(rememberScrollState(), flingBehavior = com.walletz.app.ui.compose.rememberIosFlingBehavior())
                    .padding(start = HigSpace.Section, end = HigSpace.Section, bottom = HigSpace.Section)
            } else {
                Modifier
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = targetMaxHeight)
                    .then(if (edgeAttached) Modifier.navigationBarsPadding() else Modifier)
                    .then(scrollMod),
                content = content,
            )
        }
        }
    }
}

/**
 * Transient message on glass (replaces Snackbar). Keep the app's existing SnackbarHostState or event logic: collect
 * it into [visible] and [message], and hide it after the same timeout the old code used. Position it with
 * [modifier], for example Modifier.align(Alignment.BottomCenter).padding(bottom = higTabBarInset()).
 */
@Composable
fun GlassSnackbar(
    visible: Boolean,
    message: String,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (WalletzMotion.isReduced) {
            fadeIn(snap())
        } else {
            slideInVertically(HigMotion.bouncyPress()) { -it } +
                scaleIn(HigMotion.bouncyPress(), initialScale = 0.88f) +
                fadeIn(tween(140))
        },
        exit = if (WalletzMotion.isReduced) {
            fadeOut(snap())
        } else {
            slideOutVertically(HigMotion.smooth()) { -it } +
                scaleOut(HigMotion.smooth(), targetScale = 0.90f) +
                fadeOut(tween(120))
        },
    ) {
        GlassSurface(
            backdrop = backdrop,
            modifier = Modifier
                .padding(horizontal = HigSpace.Screen)
                .widthIn(min = 140.dp, max = 300.dp),
            shape = CircleShape,
            variant = GlassVariant.Regular,
            accent = Color.Unspecified,
            blurOverride = 12.dp,
            lens = GlassLens.Subtle,
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .padding(horizontal = HigSpace.Base, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
            ) {
                Text(
                    text = message,
                    style = HigType.Footnote.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (actionLabel != null) {
                    HigPressable(onClick = onAction) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            key(message) {
                                UndoCountdownRing(
                                    durationMs = 2_800,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = actionLabel,
                                style = HigType.Footnote.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * iOS 26 Liquid Glass fingertip specular highlight: renders a soft radial white glow directly
 * beneath the touch point without consuming pointer events, fading smoothly on release.
 */
fun Modifier.glassTouchSpecular(): Modifier = composed {
    val touchPos = remember { mutableStateOf<Offset?>(null) }
    val glowAlpha = animateFloatAsState(
        targetValue = if (touchPos.value != null) 0.28f else 0f,
        animationSpec = if (WalletzMotion.isReduced) snap() else tween(durationMillis = if (touchPos.value != null) 90 else 240),
        label = "glass_touch_specular"
    )
    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touchPos.value = down.position
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active == null) {
                        touchPos.value = null
                        break
                    }
                    touchPos.value = active.position
                }
            }
        }
        .drawWithContent {
            drawContent()
            val pos = touchPos.value
            val a = glowAlpha.value
            if (pos != null && a > 0.005f) {
                val r = (size.maxDimension * 0.65f).coerceAtLeast(48f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = a), Color.Transparent),
                        center = pos,
                        radius = r
                    )
                )
            }
        }
}
