package com.walletz.app.ui.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.walletz.app.R
import com.walletz.app.ui.hig.GlassBackdrop
import com.walletz.app.ui.hig.HigShapes
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.hig.GlassLens
import com.walletz.app.ui.hig.GlassSheet
import com.walletz.app.ui.hig.GlassSurface
import com.walletz.app.ui.hig.GlassVariant
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.HigRadius
import com.walletz.app.ui.hig.LocalFabMorphAnchor
import com.walletz.app.ui.hig.HigSpace

/** In-hierarchy [GlassSheet] yang isinya tetap memakai bahasa aplikasi. */
@Composable
fun WalletzModalBottomSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    scrimColor: Color,
    dragHandle: @Composable () -> Unit,
    visible: Boolean = true,
    sheetModifier: Modifier = Modifier,
    allowHalfDetent: Boolean = false,
    shrinkBackdrop: Boolean = true,
    morphFromFab: Boolean = false,
    headerTintColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val anchor = if (morphFromFab) LocalFabMorphAnchor.current?.rect else null
    GlassSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        backdrop = currentWalletzBackdrop(),
        modifier = sheetModifier,
        scrollable = false,
        allowHalfDetent = allowHalfDetent,
        shrinkBackdrop = shrinkBackdrop,
        morphFromFab = morphFromFab,
        morphAnchor = anchor,
        reduceMotion = WalletzMotion.isReduced,
        headerTintColor = headerTintColor
    ) {
        content()
    }
}

/** Anchored Liquid Glass popover menu di kanan atas (di bawah tombol ellipsis header). */
@Composable
fun WalletzDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (expanded) {
        BackHandler { onDismissRequest() }
    }
    Box(Modifier.fillMaxSize()) {
        val menuSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 460f)
        val menuExitSpring = spring<Float>(dampingRatio = 0.95f, stiffness = 520f)
        AnimatedVisibility(
            visible = expanded,
            enter = if (WalletzMotion.isReduced) fadeIn(snap()) else fadeIn(tween(140)),
            exit = if (WalletzMotion.isReduced) fadeOut(snap()) else fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest
                    )
            )
        }
        AnimatedVisibility(
            visible = expanded,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 68.dp, end = HigSpace.Card),
            enter = if (WalletzMotion.isReduced) {
                fadeIn(snap())
            } else {
                fadeIn(tween(90)) + scaleIn(
                    initialScale = 0.25f,
                    transformOrigin = TransformOrigin(0.90f, 0f),
                    animationSpec = menuSpring
                )
            },
            exit = if (WalletzMotion.isReduced) {
                fadeOut(snap())
            } else {
                fadeOut(tween(130)) + scaleOut(
                    targetScale = 0.25f,
                    transformOrigin = TransformOrigin(0.90f, 0f),
                    animationSpec = menuExitSpring
                )
            }
        ) {
            GlassSurface(
                backdrop = currentWalletzBackdrop(),
                variant = GlassVariant.Regular,
                blurOverride = 20.dp,
                modifier = modifier
                    .widthIn(min = 224.dp, max = 264.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(HigRadius.Group),
                accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                lens = GlassLens.Subtle
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                        .padding(vertical = HigSpace.Micro)
                ) {
                    content()
                }
            }
        }
    }
}

@androidx.compose.runtime.Stable
class RowContextMenuState {
    var visible by androidx.compose.runtime.mutableStateOf(false)
        private set
    var anchorBounds by androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set
    var onEdit by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)
        private set
    var onDuplicate by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)
        private set
    var onCopyAmount by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)
        private set
    var onDelete by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)
        private set
    var previewContent by androidx.compose.runtime.mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    fun show(
        bounds: androidx.compose.ui.geometry.Rect?,
        preview: @Composable () -> Unit,
        onEdit: () -> Unit,
        onDelete: () -> Unit,
        onDuplicate: (() -> Unit)? = null,
        onCopyAmount: (() -> Unit)? = null,
    ) {
        this.anchorBounds = bounds
        this.previewContent = preview
        this.onEdit = onEdit
        this.onDuplicate = onDuplicate
        this.onCopyAmount = onCopyAmount
        this.onDelete = onDelete
        this.visible = true
    }

    fun dismiss() {
        visible = false
    }
}

val LocalRowContextMenu = androidx.compose.runtime.staticCompositionLocalOf<RowContextMenuState?> { null }

@Composable
fun IosRowContextMenuOverlay(
    state: RowContextMenuState,
    backdrop: com.walletz.app.ui.hig.GlassBackdrop
) {
    if (state.visible) {
        BackHandler { state.dismiss() }
    }
    val menuSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 460f)
    val menuExitSpring = spring<Float>(dampingRatio = 0.95f, stiffness = 520f)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = state.visible,
            enter = if (WalletzMotion.isReduced) fadeIn(snap()) else fadeIn(tween(150)),
            exit = if (WalletzMotion.isReduced) fadeOut(snap()) else fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.26f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { state.dismiss() }
                    )
            )
        }

        AnimatedVisibility(
            visible = state.visible,
            enter = if (WalletzMotion.isReduced) {
                fadeIn(snap())
            } else {
                fadeIn(tween(110)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = menuSpring
                )
            },
            exit = if (WalletzMotion.isReduced) {
                fadeOut(snap())
            } else {
                fadeOut(tween(120)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = menuExitSpring
                )
            }
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val maxW = with(density) { maxWidth.toPx() }
                val maxH = with(density) { maxHeight.toPx() }
                val marginPx = with(density) { HigSpace.Card.toPx() }
                val gapPx = with(density) { HigSpace.Tight.toPx() }
                val approxMenuH = with(density) { 124.dp.toPx() }
                val bounds = state.anchorBounds
                val rowW = (bounds?.width ?: (maxW - marginPx * 2f)).coerceAtLeast(1f)
                val rowH = (bounds?.height ?: with(density) { 64.dp.toPx() }).coerceAtLeast(1f)
                val rawTop = bounds?.top ?: ((maxH - rowH - approxMenuH) * 0.5f)
                val placeAbove = rawTop + rowH + gapPx + approxMenuH + marginPx > maxH
                val clampedTop = if (placeAbove) {
                    rawTop.coerceIn(marginPx + approxMenuH + gapPx, (maxH - rowH - marginPx).coerceAtLeast(marginPx))
                } else {
                    rawTop.coerceIn(marginPx, (maxH - rowH - gapPx - approxMenuH - marginPx).coerceAtLeast(marginPx))
                }
                val rowLeft = (bounds?.left ?: marginPx).coerceIn(0f, (maxW - rowW).coerceAtLeast(0f))
                val rowWidthDp = with(density) { rowW.toDp() }
                val menuTopPx = if (placeAbove) clampedTop - gapPx - approxMenuH else clampedTop + rowH + gapPx

                // Lifted row preview
                GlassSurface(
                    backdrop = backdrop,
                    modifier = Modifier
                        .androidxOffset(xPx = rowLeft, yPx = clampedTop)
                        .androidxWidth(rowWidthDp)
                        .androidxGraphicsScale(1.03f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = com.walletz.app.ui.hig.HigShapes.Card,
                    accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    lens = GlassLens.Deep
                ) {
                    state.previewContent?.invoke()
                }

                // Floating glass menu
                GlassSurface(
                    backdrop = backdrop,
                    modifier = Modifier
                        .androidxOffset(
                            xPx = (rowLeft + rowW - with(density) { 210.dp.toPx() }).coerceAtLeast(marginPx),
                            yPx = menuTopPx
                        )
                        .widthIn(min = 190.dp, max = 224.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(HigRadius.Group),
                    accent = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    lens = GlassLens.Subtle,
                    blurOverride = 16.dp
                ) {
                    Column(modifier = Modifier.padding(vertical = HigSpace.Micro)) {
                        HeaderMenuItem(
                            index = 0,
                            label = androidx.compose.ui.res.stringResource(com.walletz.app.R.string.action_edit),
                            iconRes = com.walletz.app.R.drawable.ic_edit,
                            onClick = {
                                state.dismiss()
                                state.onEdit?.invoke()
                            }
                        )
                        if (state.onDuplicate != null) {
                            HeaderMenuItem(
                                index = 1,
                                label = androidx.compose.ui.res.stringResource(com.walletz.app.R.string.action_duplicate),
                                iconRes = com.walletz.app.R.drawable.ic_repeat,
                                onClick = {
                                    state.dismiss()
                                    state.onDuplicate?.invoke()
                                }
                            )
                        }
                        if (state.onCopyAmount != null) {
                            HeaderMenuItem(
                                index = 2,
                                label = androidx.compose.ui.res.stringResource(com.walletz.app.R.string.action_copy_amount),
                                iconRes = com.walletz.app.R.drawable.ic_receipt,
                                onClick = {
                                    state.dismiss()
                                    state.onCopyAmount?.invoke()
                                }
                            )
                        }
                        HeaderMenuDivider()
                        HeaderMenuItem(
                            index = 3,
                            label = androidx.compose.ui.res.stringResource(com.walletz.app.R.string.btn_delete_confirm),
                            iconRes = com.walletz.app.R.drawable.ic_delete,
                            isDestructive = true,
                            onClick = {
                                state.dismiss()
                                state.onDelete?.invoke()
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.androidxOffset(xPx: Float, yPx: Float): Modifier =
    this.offset {
        IntOffset(xPx.roundToInt(), yPx.roundToInt())
    }

private fun Modifier.androidxWidth(width: Dp): Modifier =
    this.width(width)

private fun Modifier.androidxGraphicsScale(scale: Float): Modifier =
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
