// HigComponents.kt - iOS 26 style building blocks on top of GlassKit and HigTokens.
// Requires Material3 1.2+ (surfaceContainer* roles). Uses no icon library: chevrons are drawn.
// Written without a Kotlin compiler available: compile it first and fix only what the compiler flags.
package com.walletz.app.ui.hig

import com.walletz.app.ui.theme.WalletzColors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.isSpecified as isOffsetSpecified
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.walletz.app.ui.compose.WalletzMotion
import com.walletz.app.ui.compose.rememberWalletzHaptics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import com.walletz.app.ui.compose.IosTockSoundEngine
import com.walletz.app.ui.compose.scrollVelocitySheen

// ---------------------------------------------------------------------------------------------
// Colors for the content layer
// ---------------------------------------------------------------------------------------------

/** Screen canvas behind grouped content. Light: surfaceContainerLow. Dark: background. */
@Composable
fun higCanvasColor(): Color {
    val s = MaterialTheme.colorScheme
    return if (s.surface.luminance() > 0.5f) s.surfaceContainerLow else s.background
}

/** Grouped container fill. Light: surfaceContainerLowest (white-ish). Dark: surfaceContainerLow. */
@Composable
fun higGroupColor(): Color {
    val s = MaterialTheme.colorScheme
    return if (s.surface.luminance() > 0.5f) s.surfaceContainerLowest else s.surfaceContainerLow
}

// ---------------------------------------------------------------------------------------------
// Insets for content that scrolls under the floating bars
// ---------------------------------------------------------------------------------------------

@Composable
fun higNavBarInset(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HigSize.NavBar + HigSpace.Tight

@Composable
fun higTabBarInset(): Dp =
    HigSize.TabBar + HigSpace.Tight * 2 +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + HigSpace.Section

// ---------------------------------------------------------------------------------------------
// Primitives
// ---------------------------------------------------------------------------------------------

/** Thin chevron drawn on a Canvas (no icon library). Mirrors in RTL. */
@Composable
fun HigChevron(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    pointsEnd: Boolean = true,
    strokeWidth: Dp = 2.dp,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val flip = pointsEnd == rtl
    Canvas(modifier.size(width = 8.dp, height = 14.dp)) {
        val w = size.width
        val h = size.height
        val s = strokeWidth.toPx()
        val path = Path().apply {
            if (flip) {
                moveTo(w - s / 2f, s / 2f)
                lineTo(s / 2f, h / 2f)
                lineTo(w - s / 2f, h - s / 2f)
            } else {
                moveTo(s / 2f, s / 2f)
                lineTo(w - s / 2f, h / 2f)
                lineTo(s / 2f, h - s / 2f)
            }
        }
        drawPath(path, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Pressable container for content-layer buttons: scales down on press, ticks on click, keeps a Button role. */
@Composable
fun HigPressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    haptics: Boolean = true,
    role: Role = Role.Button,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
        label = "higPressScale",
    )
    val haptic = rememberWalletzHaptics()
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(modifier)
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = {
                    if (haptics) haptic.tick()
                    onClick()
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}


// ---------------------------------------------------------------------------------------------
// Glass controls (control layer)
// ---------------------------------------------------------------------------------------------

/** Circular glass button. 44.dp visual inside a 48.dp hit area; lifts on press. */
@Composable
fun GlassIconButton(
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color = Color.Unspecified,
    visualSize: Dp = HigSize.ControlVisual,
    useBackdrop: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) (if (useBackdrop) 1.10f else 0.94f) else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
        label = "glassPressLift",
    )
    val glassPress = if (useBackdrop) rememberGlassPress(interaction) else null
    val haptic = rememberWalletzHaptics()
    Box(
        modifier = modifier
            .size(HigSize.MinTouch)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.tick()
                    onClick()
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (useBackdrop) {
            GlassSurface(
                backdrop = backdrop,
                modifier = Modifier.size(visualSize),
                shape = CircleShape,
                accent = accent,
                lens = GlassLens.Thumb,
                press = glassPress,
                content = content,
            )
        } else {
            val fillColor = if (accent.isSpecified) accent else scheme.onSurface.copy(alpha = 0.08f)
            Box(
                modifier = Modifier
                    .size(visualSize)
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
                content = content,
            )
        }
    }
}

/** One glass capsule that holds several plain icon buttons. Never nest glass inside it. */
@Composable
fun GlassActionGroup(
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    GlassSurface(
        backdrop = backdrop,
        modifier = modifier.height(HigSize.ControlVisual),
        shape = CircleShape,
        variant = GlassVariant.Regular,
        lens = GlassLens.Thumb,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .padding(horizontal = HigSpace.Micro),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Plain (non-glass) icon button for use inside [GlassActionGroup]. 48.dp hit area. */
@Composable
fun HigPlainIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.pop(),
        label = "plainIconLiquidScale",
    )
    val glassPress = rememberGlassPress(interaction)
    val haptic = rememberWalletzHaptics()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = HigSize.MinTouch, minHeight = HigSize.MinTouch)
            .clip(CircleShape)
            .drawBehind {
                val p = glassPress.progress.value
                val pos = glassPress.position
                if (p > 0f && pos.isOffsetSpecified) {
                    drawRect(
                        Brush.radialGradient(
                            0f to onSurface.copy(alpha = 0.12f * p),
                            0.6f to onSurface.copy(alpha = 0.05f * p),
                            1f to Color.Transparent,
                            center = pos,
                            radius = size.maxDimension * 0.9f,
                        ),
                    )
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.tick()
                    onClick()
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// ---------------------------------------------------------------------------------------------
// Navigation bar with large title
// ---------------------------------------------------------------------------------------------

/** 0f when the large title is fully visible, 1f once it has scrolled away. Read `.value` only inside graphicsLayer {}. */
@Composable
fun rememberCollapseProgress(listState: LazyListState, collapseDistance: Dp = 48.dp): State<Float> {
    val distancePx = with(LocalDensity.current) { collapseDistance.toPx() }
    return remember(listState, distancePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / distancePx).coerceIn(0f, 1f)
            }
        }
    }
}

/** Use as the first LazyColumn item. */
@Composable
fun HigLargeTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = HigType.LargeTitle,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(horizontal = HigSpace.Screen, vertical = HigSpace.Tight)
            .semantics { heading() },
    )
}

/**
 * Transparent overlay bar: glass back button, centered inline title that fades in on scroll,
 * trailing actions slot (put a [GlassActionGroup] in it), and a soft scroll-edge fade ([edgeFade] sets its color).
 * Place it as a sibling ABOVE the glassSource node.
 * [backLabel] is required on purpose: pass a localized string (stringResource) so TalkBack reads it in the app language.
 */
@Composable
fun HigNavBar(
    title: String,
    collapseProgress: State<Float>,
    backdrop: GlassBackdrop,
    backLabel: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    edgeFade: Color = higCanvasColor(),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    // [edgeFade] should match what sits behind the bar so the scroll-edge fade blends in. The default is the screen
    // canvas (flat screens). On a gradient, image or wallpaper background pass Color.Transparent to switch the fade off.
    val canvas = edgeFade
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = collapseProgress.value }
                .background(
                    Brush.verticalGradient(
                        0f to canvas.copy(alpha = 0.94f),
                        0.65f to canvas.copy(alpha = 0.78f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = HigSize.NavBar)
                    .padding(horizontal = HigSpace.Tight),
            ) {
                Text(
                    text = title,
                    style = HigType.Headline,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.5f)
                        .graphicsLayer { alpha = collapseProgress.value }
                        .semantics { heading() },
                )
                if (onBack != null) {
                    GlassIconButton(
                        backdrop = backdrop,
                        onClick = onBack,
                        label = backLabel,
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        HigChevron(pointsEnd = false, color = scheme.onSurface)
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
            Spacer(Modifier.height(HigSpace.Tight))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Floating tab bar
// ---------------------------------------------------------------------------------------------

@Immutable
class HigTab(val label: String, val icon: @Composable () -> Unit)

/** Floating glass capsule tab bar with a sliding highlight. Replaces NavigationBar. */
@Composable
fun HigFloatingTabBar(
    backdrop: GlassBackdrop,
    tabs: List<HigTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    applyInsets: Boolean = true,
    minimized: Boolean = false,
    pagerProgress: (() -> Float)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberWalletzHaptics()
    val tabContext = LocalContext.current
    val outerMod = if (applyInsets) {
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = HigSpace.Screen + HigSpace.Micro, vertical = HigSpace.Tight)
    } else {
        modifier
    }
    Box(
        modifier = outerMod,
        contentAlignment = Alignment.Center,
    ) {
        val barHeight by animateDpAsState(
            targetValue = if (minimized) 52.dp else HigSize.TabBar,
            animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.size(),
            label = "tabBarHeight",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
        ) {
            // Bar latar dipisah sebagai sibling agar thumb lens saat membesar tidak terpotong oleh shape kapsul bar.
            val barLightShift = LocalGlassLightShiftState.current.value
            GlassSurface(
                backdrop = backdrop,
                modifier = Modifier
                    .matchParentSize()
                    .scrollVelocitySheen(barLightShift),
                shape = CircleShape,
                variant = GlassVariant.Regular,
                lens = remember { GlassLens(height = GlassLens.Default.height, amount = GlassLens.Default.amount, chromaticAberration = false) },
                blurOverride = MotionLabStore.glassBlurDp,
            ) {}
            BoxWithConstraints(Modifier.fillMaxSize().padding(HigSpace.Micro)) {
                val itemWidth = maxWidth / tabs.size
                val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                // offset {} is in absolute x, and a Row lays items out from the right in RTL, so mirror the index.
                val visualIndex = if (rtl) tabs.size - 1 - selectedIndex else selectedIndex
                var isDragging by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableStateOf<Float?>(null) }
                val maxIndex = (tabs.size - 1).coerceAtLeast(0).toFloat()
                // Thumb memakai Animatable supaya lepas jari membawa velocity (proyeksi tujuan + spring berawal dari kecepatan jari).
                val thumbAnim = remember { Animatable(visualIndex.toFloat()) }
                val thumbScope = rememberCoroutineScope()
                LaunchedEffect(visualIndex, pagerProgress == null) {
                    if (pagerProgress != null || isDragging) return@LaunchedEffect
                    if (thumbAnim.isRunning && thumbAnim.targetValue == visualIndex.toFloat()) return@LaunchedEffect
                    if (WalletzMotion.isReduced) thumbAnim.snapTo(visualIndex.toFloat())
                    else thumbAnim.animateTo(visualIndex.toFloat(), HigMotion.liquid())
                }
                val tabInteractions = remember(tabs.size) { List(tabs.size) { MutableInteractionSource() } }
                val tabPressedStates = tabInteractions.map { it.collectIsPressedAsState().value }
                val anyTabPressed = tabPressedStates.any { it }
                val isLensActive = isDragging || anyTabPressed
                val lensSpring = if (isLensActive) {
                    spring<Float>(dampingRatio = 0.62f, stiffness = MotionLabStore.liquidStiffness)
                } else {
                    spring<Float>(dampingRatio = MotionLabStore.lensReleaseDamping, stiffness = MotionLabStore.liquidStiffness)
                }
                val indicatorScaleX by animateFloatAsState(
                    targetValue = if (isLensActive) MotionLabStore.lensScaleX else 1f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else lensSpring,
                    label = "tabThumbScaleX",
                )
                val indicatorScaleY by animateFloatAsState(
                    targetValue = if (isLensActive) MotionLabStore.lensScaleY else 1f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else lensSpring,
                    label = "tabThumbScaleY",
                )
                val showGlassLens = isLensActive || indicatorScaleY > 1.02f
                val currentSelected by rememberUpdatedState(selectedIndex)
                val currentOnSelect by rememberUpdatedState(onSelect)
                val currentItemWidthPx by rememberUpdatedState(itemWidthPx)
                val currentVisualIndex by rememberUpdatedState(visualIndex)
                val thumbModifier = Modifier
                    .offset {
                        val f = when {
                            isDragging -> dragFraction ?: thumbAnim.value
                            pagerProgress == null || thumbAnim.isRunning -> thumbAnim.value
                            else -> {
                                val p = pagerProgress().coerceIn(0f, maxIndex)
                                if (rtl) maxIndex - p else p
                            }
                        }
                        IntOffset((f * itemWidthPx).roundToInt(), 0)
                    }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = indicatorScaleX
                        scaleY = indicatorScaleY
                        clip = false
                    }
                if (showGlassLens) {
                    GlassSurface(
                        backdrop = backdrop,
                        modifier = thumbModifier,
                        shape = CircleShape,
                        variant = GlassVariant.Clear,
                        accent = Color.White.copy(alpha = if (WalletzColors.isDark) 0.14f else 0.24f),
                        lens = GlassLens.Thumb,
                        blurOverride = HigBlur.ThumbDrag,
                    ) {}
                } else {
                    Box(
                        modifier = thumbModifier
                            .clip(CircleShape)
                            .background(scheme.onSurface.copy(alpha = 0.08f))
                            .border(
                                width = 0.5.dp,
                                color = scheme.onSurface.copy(alpha = 0.06f),
                                shape = CircleShape,
                            )
                    )
                }
                // Bar labels stop scaling at 1.3x (iOS caps tab bar text too); screen content still reflows at 2.0.
                val density = LocalDensity.current
                val cappedDensity = remember(density.density, density.fontScale) {
                    Density(density.density, density.fontScale.coerceAtMost(1.3f))
                }
                CompositionLocalProvider(LocalDensity provides cappedDensity) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(tabs.size, rtl) {
                                // Drag across the bar to change tab, like the iOS 26 selected-tab lens.
                                // Keyed only on (tabs.size, rtl) so FAB resize never cancels an active drag.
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
                                            val rawTarget = kotlin.math.round(f + vFrac * 0.12f).toInt().coerceIn(0, tabs.size - 1)
                                            val index = if (rtl) tabs.size - 1 - rawTarget else rawTarget
                                            if (index != currentSelected) {
                                                haptic.selection()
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
                                    val raw = kotlin.math.round(nextF).toInt().coerceIn(0, tabs.size - 1)
                                    val index = if (rtl) tabs.size - 1 - raw else raw
                                    if (index != currentSelected) {
                                        haptic.selection()
                                        IosTockSoundEngine.playTock(tabContext)
                                        currentOnSelect(index)
                                    }
                                }
                            },
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = index == selectedIndex
                            val color = if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.78f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics { contentDescription = tab.label }
                                    .selectable(
                                        selected = selected,
                                        interactionSource = tabInteractions[index],
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = {
                                            haptic.tick()
                                            onSelect(index)
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val iconBounce = remember { Animatable(1f) }
                                    LaunchedEffect(selected) {
                                        if (selected && !WalletzMotion.isReduced) {
                                            iconBounce.snapTo(0.84f)
                                            iconBounce.animateTo(1f, HigMotion.bouncyPress())
                                        } else {
                                            iconBounce.snapTo(1f)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier.graphicsLayer {
                                            val s = iconBounce.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                    ) {
                                        CompositionLocalProvider(LocalContentColor provides color) { tab.icon() }
                                    }
                                    // Label dibaca lewat contentDescription Box induk; jangan dibaca dua kali.
                                    AnimatedVisibility(visible = !minimized) {
                                        Text(
                                            text = tab.label,
                                            style = HigType.Caption2,
                                            color = color,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .clearAndSetSemantics { },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Inset grouped list (content layer)
// ---------------------------------------------------------------------------------------------

/**
 * Content-layer card (HIG §3.2): uses an opaque/semi-opaque grouped surface rather than Liquid Glass,
 * keeping clear separation between the content layer and the floating functional glass layer.
 */
@Composable
fun HigContentCard(
    modifier: Modifier = Modifier,
    shape: Shape = HigShapes.Card,
    showBorder: Boolean = true,
    backdrop: GlassBackdrop? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(HigSpace.Card),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.98f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
        label = "higContentCardPress",
    )
    val haptic = rememberWalletzHaptics()
    val clickMod = if (onClick != null) {
        Modifier.clickable(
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
    if (backdrop != null) {
        val glassPress = if (onClick != null) rememberGlassPress(interaction) else null
        GlassSurface(
            backdrop = backdrop,
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .then(clickMod),
            shape = shape,
            variant = GlassVariant.Regular,
            lens = GlassLens.Subtle,
            press = glassPress,
            contentAlignment = Alignment.TopStart,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.07f),
                    spotColor = Color.Black.copy(alpha = 0.06f),
                )
                .clip(shape)
                .then(clickMod),
            shape = shape,
            color = higGroupColor(),
            border = if (showBorder) {
                BorderStroke(
                    width = 0.5.dp,
                    color = Color(0xFF3C3C43).copy(alpha = 0.04f)
                )
            } else null,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/** One continuous container for a logical group of rows. Put [HigInsetDivider] between rows, not after the last. */
@Composable
fun HigInsetGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HigSpace.Screen),
        shape = RoundedCornerShape(HigRadius.Group),
        color = higGroupColor(),
    ) {
        Column(content = content)
    }
}

/** Hairline divider indented to the row text. Use startIndent = HigSize.RowTextStartWithIcon when rows have a leading icon. */
@Composable
fun HigInsetDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = HigSpace.Card,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = Dp.Hairline,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

/** Standard row: optional leading icon tile, title/subtitle, trailing slot, chevron. Merges semantics for TalkBack. */
@Composable
fun HigRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val base = modifier
        .fillMaxWidth()
        .drawBehind {
            if (pressed) drawRect(scheme.onSurface.copy(alpha = 0.08f))
        }
    val clickableModifier = if (onClick != null) {
        base.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        base
    }
    Row(
        modifier = clickableModifier
            .defaultMinSize(minHeight = HigSize.RowMin)
            .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(HigSpace.Base))
        }
        Column(Modifier.weight(1f)) {
            Text(text = title, style = HigType.Body, color = scheme.onSurface)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = HigType.Subheadline,
                    color = scheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(HigSpace.Tight))
            trailing()
        }
        if (showChevron) {
            Spacer(Modifier.width(HigSpace.Tight))
            HigChevron(color = scheme.onSurface.copy(alpha = 0.3f))
        }
    }
}

/** Label + value row. Stacks vertically at font scale >= 1.35 so values are never truncated. */
@Composable
fun HigValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = HigType.Body.tabular(),
) {
    val scheme = MaterialTheme.colorScheme
    val stacked = LocalDensity.current.fontScale >= 1.35f
    val rowModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = HigSize.RowMin)
        .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base)
        .semantics(mergeDescendants = true) {}
    if (stacked) {
        Column(rowModifier) {
            Text(text = title, style = HigType.Subheadline, color = scheme.onSurface.copy(alpha = 0.6f))
            Text(text = value, style = valueStyle, color = scheme.onSurface)
        }
    } else {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = HigType.Body,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = valueStyle,
                color = scheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
fun HigSectionHeader(text: String, modifier: Modifier = Modifier, uppercase: Boolean = false) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        style = HigType.Footnote,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier
            .padding(
                start = HigSpace.Screen + HigSpace.Card,
                end = HigSpace.Screen,
                top = HigSpace.Section,
                bottom = HigSpace.Tight,
            )
            .semantics { heading() },
    )
}

@Composable
fun HigSectionFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = HigType.Footnote,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        modifier = modifier.padding(
            start = HigSpace.Screen + HigSpace.Card,
            end = HigSpace.Screen,
            top = HigSpace.Tight,
        ),
    )
}

/** Corner shape for item [index] of [count] when a group is built from separate LazyColumn items. */
fun higGroupShape(index: Int, count: Int, radius: Dp = HigRadius.Group): Shape = when {
    count <= 1 -> RoundedCornerShape(radius)
    index == 0 -> RoundedCornerShape(topStart = radius, topEnd = radius)
    index == count - 1 -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
    else -> RectangleShape
}

// ---------------------------------------------------------------------------------------------
// Segmented control and sheet grabber
// ---------------------------------------------------------------------------------------------

/** 36 x 5 capsule grabber for sheets. */
@Composable
fun HigGrabber(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(vertical = HigSpace.Tight)
            .size(HigSize.GrabberWidth, HigSize.GrabberHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)),
    )
}
