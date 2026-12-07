// HigControls.kt - content-layer controls that the Material3 widgets cannot be styled into: switch and search field.
// Depends on HigTokens.kt and HigComponents.kt (HigPressable). Uses no icon library: glyphs are drawn.
// Written without a Kotlin compiler available: compile it first and fix only what the compiler flags.
package com.walletz.app.ui.hig

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import com.walletz.app.ui.compose.WalletzMotion
import com.walletz.app.ui.compose.rememberWalletzHaptics
import com.walletz.app.ui.theme.WalletzColors
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val SwitchTrackWidth = 51.dp
private val SwitchTrackHeight = 31.dp
private val SwitchKnobInset = 2.dp

/**
 * iOS-style switch. Track 51 x 31.dp (approx.), knob widens while pressed, spring travel, Role.Switch.
 * On color defaults to the app's primary; pass a green if the design should match iOS exactly.
 * Continuous values (knob position, widening, track color) are read in draw/placement lambdas only.
 */
@Composable
fun HigSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onColor: Color = WalletzColors.SwitchOnGreen,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = rememberWalletzHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val offColor = scheme.onSurface.copy(alpha = 0.16f)

    // Knob bisa digeser seperti UISwitch: posisi jari menggantikan animasi, lepas jari memutuskan lewat posisi + velocity.
    val progressAnim = remember { Animatable(if (checked) 1f else 0f) }
    var dragProgress by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (dragProgress != null) return@LaunchedEffect
        if (progressAnim.isRunning && progressAnim.targetValue == target) return@LaunchedEffect
        if (WalletzMotion.isReduced) progressAnim.snapTo(target) else progressAnim.animateTo(target, HigMotion.snappy())
    }
    val progress: () -> Float = { dragProgress ?: progressAnim.value }
    val widen by animateFloatAsState(
        targetValue = if ((pressed || dragProgress != null) && enabled) 1.2f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.snappy(),
        label = "higSwitchWiden",
    )

    val knobSize = SwitchTrackHeight - SwitchKnobInset * 2

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    haptic.tick()
                    onCheckedChange(it)
                },
            )
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                val travelPx = (SwitchTrackWidth - SwitchKnobInset * 2 - knobSize).toPx().coerceAtLeast(1f)
                val sign = if (rtl) -1f else 1f
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        dragProgress = progressAnim.value
                    },
                    onDragEnd = {
                        val p = dragProgress
                        val v = tracker.calculateVelocity().x * sign / travelPx
                        dragProgress = null
                        if (p != null) {
                            val newChecked = (p + v * 0.12f) > 0.5f
                            if (newChecked != currentChecked) {
                                haptic.tick()
                                currentOnChange(newChecked)
                            }
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                progressAnim.snapTo(p)
                                progressAnim.animateTo(if (newChecked) 1f else 0f, HigMotion.snappy(), initialVelocity = v)
                            }
                        }
                    },
                    onDragCancel = {
                        val p = dragProgress
                        dragProgress = null
                        if (p != null) {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                progressAnim.snapTo(p)
                                progressAnim.animateTo(if (currentChecked) 1f else 0f, HigMotion.snappy())
                            }
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val cur = dragProgress ?: progressAnim.value
                    dragProgress = (cur + dragAmount * sign / travelPx).coerceIn(0f, 1f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(SwitchTrackWidth, SwitchTrackHeight)
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                .drawBehind {
                    drawRoundRect(
                        color = lerp(offColor, onColor, progress()),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset {
                        val travel = (SwitchTrackWidth - SwitchKnobInset * 2 - knobSize).toPx()
                        val dx = SwitchKnobInset.toPx() + travel * progress()
                        IntOffset((if (rtl) -dx else dx).roundToInt(), 0)
                    }
                    .size(knobSize)
                    .graphicsLayer { scaleX = widen }
                    .shadow(
                        elevation = 2.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.22f),
                    )
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

/**
 * Capsule search field: drawn magnifier, clear button while focused and non-empty, ImeAction.Search.
 * [clearLabel] is required so TalkBack reads a localized string.
 */
@Composable
fun HigSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val secondary = scheme.onSurface.copy(alpha = 0.52f)
    val iconColor by animateColorAsState(
        targetValue = if (focused) scheme.primary else secondary,
        animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.color(180),
        label = "searchIconTint",
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) scheme.primary.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.05f),
        animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.color(180),
        label = "searchBorderColor",
    )
    val shadowElev by animateDpAsState(
        targetValue = if (focused) 8.dp else 4.dp,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.snappy(),
        label = "searchShadowElev",
    )
    val focusScale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.snappy(),
        label = "searchFocusScale",
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = HigType.Body.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                onSearch?.invoke()
                focusManager.clearFocus()
            },
        ),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = HigSize.ControlVisual)
                    .graphicsLayer {
                        scaleX = focusScale
                        scaleY = focusScale
                    }
                    .shadow(
                        elevation = shadowElev,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (focused) 0.11f else 0.07f),
                        spotColor = Color.Black.copy(alpha = if (focused) 0.10f else 0.06f),
                    )
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (focused) 0.98f else 0.92f))
                    .border(if (focused) 1.25.dp else 0.5.dp, borderColor, CircleShape)
                    .padding(start = HigSpace.Card),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HigMagnifier(color = iconColor)
                Spacer(Modifier.width(HigSpace.Tight))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(text = placeholder, style = HigType.Body, color = secondary)
                    }
                    inner()
                }
                AnimatedVisibility(
                    visible = value.isNotEmpty(),
                    enter = if (WalletzMotion.isReduced) fadeIn(snap()) else (fadeIn() + scaleIn(initialScale = 0.7f)),
                    exit = if (WalletzMotion.isReduced) fadeOut(snap()) else (fadeOut() + scaleOut(targetScale = 0.7f)),
                ) {
                    HigPressable(
                        onClick = { onValueChange("") },
                        modifier = Modifier
                            .size(HigSize.MinTouch)
                            .semantics { contentDescription = clearLabel },
                    ) {
                        HigClearGlyph(color = secondary)
                    }
                }
                if (value.isEmpty()) {
                    Spacer(Modifier.width(HigSpace.Card))
                }
            }
        },
    )
}

@Composable
private fun HigMagnifier(color: Color, size: Dp = 18.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val stroke = 2.dp.toPx()
        drawCircle(
            color = color,
            radius = w * 0.34f,
            center = Offset(w * 0.42f, w * 0.42f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.67f, w * 0.67f),
            end = Offset(w * 0.92f, w * 0.92f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun HigClearGlyph(color: Color, size: Dp = 18.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        drawCircle(color = color.copy(alpha = 0.35f), radius = w / 2f)
        val a = w * 0.32f
        val b = w * 0.68f
        val stroke = 1.6.dp.toPx()
        drawLine(Color.White, Offset(a, a), Offset(b, b), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(a, b), Offset(b, a), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}
