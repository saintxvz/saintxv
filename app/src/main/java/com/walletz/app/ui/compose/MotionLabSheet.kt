package com.walletz.app.ui.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.hig.LocalGlassLightShiftState
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.ui.hig.MotionPreset
import com.walletz.app.ui.hig.BalanceTapAction
import com.walletz.app.ui.hig.HapticWeight
import com.walletz.app.ui.hig.ShakeAction
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.walletz.app.ui.hig.SparklineAccent
import com.walletz.app.ui.hig.TockSoundProfile
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import com.walletz.app.ui.hig.tabular
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MotionLabSheet(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberWalletzHaptics()
    val cfg = MotionLabStore.config

    WalletzModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        containerColor = WalletzColors.MonoSurface,
        contentColor = WalletzColors.TextPrimary,
        scrimColor = WalletzBlur.scrimColor,
        shrinkBackdrop = false,
        dragHandle = { WalletzDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFlingBehavior())
                .padding(horizontal = HigSpace.Section, vertical = HigSpace.Tight),
            verticalArrangement = Arrangement.spacedBy(HigSpace.Card)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.motion_lab_title),
                        style = WalletzText.Title,
                        color = WalletzColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.motion_lab_subtitle),
                        style = WalletzText.Caption,
                        color = WalletzColors.TextSecondary,
                        maxLines = 2
                    )
                }
                if (!MotionLabStore.isDefault) {
                    Box(
                        modifier = Modifier
                            .padding(end = HigSpace.Tight)
                            .clip(HigShapes.Pill)
                            .background(WalletzColors.FillSubtle)
                            .hapticClickable(haptic = HapticKind.Selection) {
                                MotionLabStore.reset(context)
                                IosTockSoundEngine.playTock(context)
                            }
                            .padding(horizontal = HigSpace.Base, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_reset),
                            style = WalletzText.NumericCaption,
                            color = WalletzColors.TextPrimary
                        )
                    }
                }
                GlassIconButton(
                    backdrop = currentWalletzBackdrop(),
                    onClick = onDismiss,
                    label = stringResource(R.string.btn_done),
                    visualSize = 34.dp,
                    useBackdrop = false
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_hig),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Live Interactive Playground Card
            MotionLabPlaygroundCard()

            // Guardrailed Tactile Sliders
            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HigShapes.Card,
                showBorder = true,
                contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Card)) {
                    MotionSliderItem(
                        title = stringResource(R.string.motion_speed_title),
                        description = stringResource(R.string.motion_speed_desc),
                        valueLabel = "${String.format(java.util.Locale.US, "%.2f", cfg.speedScale)}×",
                        fraction = ((cfg.speedScale - 0.65f) / (1.45f - 0.65f)).coerceIn(0f, 1f),
                        onFractionChange = { f ->
                            val speed = 0.65f + f * (1.45f - 0.65f)
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, speedScale = speed))
                        }
                    )
                    WalletzHairlineDivider()
                    MotionSliderItem(
                        title = stringResource(R.string.motion_bounce_title),
                        description = stringResource(R.string.motion_bounce_desc),
                        valueLabel = "${(cfg.bounciness * 100).roundToInt()}%",
                        fraction = cfg.bounciness,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, bounciness = f))
                        }
                    )
                    WalletzHairlineDivider()
                    MotionSliderItem(
                        title = stringResource(R.string.motion_response_title),
                        description = stringResource(R.string.motion_response_desc),
                        valueLabel = "${(cfg.response * 100).roundToInt()}%",
                        fraction = cfg.response,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, response = f))
                        }
                    )
                    WalletzHairlineDivider()
                    MotionSliderItem(
                        title = stringResource(R.string.motion_swell_title),
                        description = stringResource(R.string.motion_swell_desc),
                        valueLabel = "${(cfg.lensSwell * 100).roundToInt()}%",
                        fraction = cfg.lensSwell,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, lensSwell = f))
                        }
                    )
                    WalletzHairlineDivider()
                    MotionSliderItem(
                        title = stringResource(R.string.motion_tilt_title),
                        description = stringResource(R.string.motion_tilt_desc),
                        valueLabel = if (cfg.tiltStrength <= 0.02f) stringResource(R.string.auto_draft_status_off) else "${(cfg.tiltStrength * 100).roundToInt()}%",
                        fraction = cfg.tiltStrength,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, tiltStrength = f))
                        }
                    )
                    WalletzHairlineDivider()
                    val glassLabel = when {
                        cfg.glassFrost <= 0.25f -> stringResource(R.string.motion_glass_crystal)
                        cfg.glassFrost >= 0.75f -> stringResource(R.string.motion_glass_frosted)
                        else -> "${(cfg.glassFrost * 100).roundToInt()}%"
                    }
                    MotionSliderItem(
                        title = stringResource(R.string.motion_glass_title),
                        description = stringResource(R.string.motion_glass_desc),
                        valueLabel = glassLabel,
                        fraction = cfg.glassFrost,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(preset = MotionPreset.CUSTOM, glassFrost = f))
                        }
                    )
                }
            }

            // HUD Sparkline Color & Glow Card
            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HigShapes.Card,
                showBorder = true,
                contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Base)) {
                    Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                        Text(
                            text = stringResource(R.string.motion_hud_title),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.motion_hud_desc),
                            style = WalletzText.Caption,
                            color = WalletzColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Base),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SparklineAccent.entries.forEach { accent ->
                                val selected = cfg.sparklineAccent == accent
                                val swatchColor = accent.resolve(WalletzColors.isDark)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) WalletzColors.TextPrimary else WalletzColors.Separator,
                                            shape = CircleShape
                                        )
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .hapticClickable(haptic = HapticKind.Selection) {
                                            MotionLabStore.update(context, cfg.copy(sparklineAccent = accent))
                                            IosTockSoundEngine.playTock(context)
                                        }
                                )
                            }
                        }
                    }
                    WalletzHairlineDivider()
                    val glowLabel = when {
                        cfg.sparklineGlow <= 0.15f -> stringResource(R.string.motion_glow_crisp)
                        cfg.sparklineGlow >= 0.85f -> stringResource(R.string.motion_glow_luminous)
                        else -> "${(cfg.sparklineGlow * 100).roundToInt()}%"
                    }
                    MotionSliderItem(
                        title = stringResource(R.string.motion_glow_title),
                        description = stringResource(R.string.motion_glow_desc),
                        valueLabel = glowLabel,
                        fraction = cfg.sparklineGlow,
                        onFractionChange = { f ->
                            MotionLabStore.update(context, cfg.copy(sparklineGlow = f))
                        }
                    )
                }
            }

            // Touch & Sound Card (Haptic Weight + Audio Tock)
            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HigShapes.Card,
                showBorder = true,
                contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Base)) {
                    Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                        Text(
                            text = stringResource(R.string.motion_haptic_title),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.motion_haptic_desc),
                            style = WalletzText.Caption,
                            color = WalletzColors.TextSecondary
                        )
                        val weights = listOf(
                            HapticWeight.WHISPER to R.string.motion_haptic_whisper,
                            HapticWeight.CRISP to R.string.motion_haptic_crisp,
                            HapticWeight.HEAVY to R.string.motion_haptic_heavy,
                            HapticWeight.OFF to R.string.motion_haptic_off
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            weights.forEach { (weight, labelRes) ->
                                val selected = cfg.hapticWeight == weight
                                val bg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else WalletzColors.FillSubtle,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "haptic_bg"
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "haptic_fg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(HigShapes.Pill)
                                        .background(bg)
                                        .hapticClickable(haptic = HapticKind.None) {
                                            MotionLabStore.update(context, cfg.copy(hapticWeight = weight))
                                            if (weight != HapticWeight.OFF) haptics.confirm()
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = WalletzText.NumericCaption.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = fg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    WalletzHairlineDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                        Text(
                            text = stringResource(R.string.motion_sound_title),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.motion_sound_desc),
                            style = WalletzText.Caption,
                            color = WalletzColors.TextSecondary
                        )
                        val profiles = listOf(
                            TockSoundProfile.GLASS to R.string.motion_sound_glass,
                            TockSoundProfile.MECHANICAL to R.string.motion_sound_click,
                            TockSoundProfile.WOOD to R.string.motion_sound_wood,
                            TockSoundProfile.OFF to R.string.motion_sound_off
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            profiles.forEach { (profile, labelRes) ->
                                val selected = cfg.soundProfile == profile
                                val bg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else WalletzColors.FillSubtle,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "sound_bg"
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "sound_fg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(HigShapes.Pill)
                                        .background(bg)
                                        .hapticClickable(haptic = HapticKind.Tick) {
                                            MotionLabStore.update(context, cfg.copy(soundProfile = profile))
                                            if (profile != TockSoundProfile.OFF) {
                                                IosTockSoundEngine.playPreview(context, profile)
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = WalletzText.NumericCaption.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = fg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Gesture Mapping Card (Shake Phone + Tap Balance)
            HigContentCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HigShapes.Card,
                showBorder = true,
                contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Base)) {
                    Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                        Text(
                            text = stringResource(R.string.motion_shake_title),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.motion_shake_desc),
                            style = WalletzText.Caption,
                            color = WalletzColors.TextSecondary
                        )
                        val shakeOptions = listOf(
                            ShakeAction.HIDE_BALANCE to R.string.motion_shake_hide,
                            ShakeAction.QUICK_EXPENSE to R.string.motion_shake_expense,
                            ShakeAction.OFF to R.string.motion_shake_off
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            shakeOptions.forEach { (action, labelRes) ->
                                val selected = cfg.shakeAction == action
                                val bg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else WalletzColors.FillSubtle,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "shake_bg"
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "shake_fg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(HigShapes.Pill)
                                        .background(bg)
                                        .hapticClickable(haptic = HapticKind.Selection) {
                                            MotionLabStore.update(context, cfg.copy(shakeAction = action))
                                            IosTockSoundEngine.playTock(context)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = WalletzText.NumericCaption.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    WalletzHairlineDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Tight)) {
                        Text(
                            text = stringResource(R.string.motion_balance_tap_title),
                            style = WalletzText.BodyStrong,
                            color = WalletzColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.motion_balance_tap_desc),
                            style = WalletzText.Caption,
                            color = WalletzColors.TextSecondary
                        )
                        val tapOptions = listOf(
                            BalanceTapAction.HIDE_BALANCE to R.string.motion_tap_hide,
                            BalanceTapAction.COPY_BALANCE to R.string.motion_tap_copy
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
                        ) {
                            tapOptions.forEach { (action, labelRes) ->
                                val selected = cfg.balanceTapAction == action
                                val bg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else WalletzColors.FillSubtle,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "baltap_bg"
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary,
                                    animationSpec = WalletzMotion.color(160),
                                    label = "baltap_fg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(HigShapes.Pill)
                                        .background(bg)
                                        .hapticClickable(haptic = HapticKind.Selection) {
                                            MotionLabStore.update(context, cfg.copy(balanceTapAction = action))
                                            IosTockSoundEngine.playTock(context)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = WalletzText.NumericCaption.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = fg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(HigSpace.Tight))
        }
    }
}

@Composable
private fun MotionLabPlaygroundCard() {
    val context = LocalContext.current
    val haptics = rememberWalletzHaptics()
    val scope = rememberCoroutineScope()
    val lightShift = LocalGlassLightShiftState.current.value

    var selectedPill by remember { mutableIntStateOf(0) }
    var isHoldingPill by remember { mutableStateOf(false) }
    val orbScale = remember { Animatable(1f) }
    var tapCount by remember { mutableIntStateOf(0) }

    val swellScaleX by animateFloatAsState(
        targetValue = if (isHoldingPill) MotionLabStore.lensScaleX else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else spring(
            dampingRatio = if (isHoldingPill) 0.62f else MotionLabStore.lensReleaseDamping,
            stiffness = MotionLabStore.liquidStiffness
        ),
        label = "lab_swell_x"
    )
    val swellScaleY by animateFloatAsState(
        targetValue = if (isHoldingPill) MotionLabStore.lensScaleY else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else spring(
            dampingRatio = if (isHoldingPill) 0.62f else MotionLabStore.lensReleaseDamping,
            stiffness = MotionLabStore.liquidStiffness
        ),
        label = "lab_swell_y"
    )
    val pillIndexAnim = remember { Animatable(0f) }
    LaunchedEffect(selectedPill) {
        if (WalletzMotion.isReduced) pillIndexAnim.snapTo(selectedPill.toFloat())
        else pillIndexAnim.animateTo(selectedPill.toFloat(), HigMotion.liquid())
    }

    HigContentCard(
        modifier = Modifier
            .fillMaxWidth()
            .titaniumTilt3d(lightShift = lightShift, maxDeg = 3.0f)
            .opticalRimBorder(HigShapes.Card, lightShift = lightShift),
        shape = HigShapes.Card,
        showBorder = true,
        contentPadding = PaddingValues(horizontal = HigSpace.Card, vertical = HigSpace.Base)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(HigSpace.Base)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.motion_lab_preview_title),
                    style = WalletzText.SectionLabel,
                    color = WalletzColors.TextSecondary
                )
                Text(
                    text = "~${MotionLabStore.estimatedSettleMs} ms · ${stringResource(R.string.motion_lab_preview_hint)}",
                    style = HigType.Caption2.tabular(),
                    color = WalletzColors.MonoTextMuted
                )
            }

            // Live Spring Curve Oscilloscope (real-time analytical damped harmonic wave)
            val hudColor = MotionLabStore.sparklineColor(WalletzColors.isDark)
            val hudGlow = MotionLabStore.config.sparklineGlow
            val zeta = MotionLabStore.liquidDamping.toDouble().coerceIn(0.40, 0.96)
            val omega = sqrt(MotionLabStore.liquidStiffness.toDouble())
            val speedScale = MotionLabStore.config.speedScale.toDouble()
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val w = size.width
                val h = size.height
                val topY = h * 0.28f
                val botY = h * 0.88f
                val spanY = botY - topY

                // Dotted target baseline (1.0)
                drawLine(
                    color = WalletzColors.MonoTextMuted.copy(alpha = 0.32f),
                    start = Offset(0f, topY),
                    end = Offset(w, topY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                val path = Path()
                val steps = 72
                val totalTimeSec = 0.65 / speedScale
                val wd = omega * sqrt((1.0 - zeta * zeta).coerceAtLeast(0.01))
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val t = frac * totalTimeSec
                    val decay = exp(-zeta * omega * t)
                    val resp = 1.0 - decay * (cos(wd * t) + (zeta / sqrt((1.0 - zeta * zeta).coerceAtLeast(0.01))) * sin(wd * t))
                    val x = frac * w
                    val y = (botY - resp.toFloat() * spanY).coerceIn(2.dp.toPx(), h - 2.dp.toPx())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                if (hudGlow > 0.02f) {
                    drawPath(
                        path = path,
                        color = hudColor.copy(alpha = 0.36f * hudGlow),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                drawPath(
                    path = path,
                    color = hudColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)
            ) {
                // Interactive Mini Liquid Pill (tests Response, Bounciness & Lens Swell)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .background(
                            if (WalletzColors.isDark) WalletzColors.MonoBlack.copy(alpha = 0.45f)
                            else WalletzColors.FillSubtle,
                            HigShapes.Pill
                        )
                        .border(0.75.dp, WalletzColors.Separator, HigShapes.Pill)
                        .padding(3.dp)
                ) {
                    val segW = maxWidth / 3f
                    val segWPx = with(LocalDensity.current) { segW.toPx() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((pillIndexAnim.value * segWPx).roundToInt(), 0) }
                            .width(segW)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = swellScaleX
                                scaleY = swellScaleY
                                clip = false
                            }
                            .clip(CircleShape)
                            .background(
                                if (isHoldingPill) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                else if (WalletzColors.isDark) WalletzColors.MonoSurfaceGlow else WalletzColors.MonoSurface
                            )
                            .border(
                                0.75.dp,
                                if (isHoldingPill) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else WalletzColors.Separator,
                                CircleShape
                            )
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        listOf("A", "B", "C").forEachIndexed { idx, lbl ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(idx) {
                                        detectTapGestures(
                                            onPress = {
                                                isHoldingPill = true
                                                haptics.selection()
                                                IosTockSoundEngine.playTock(context)
                                                selectedPill = idx
                                                tryAwaitRelease()
                                                isHoldingPill = false
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = WalletzText.NumericCaption.copy(
                                        fontWeight = if (selectedPill == idx) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selectedPill == idx) WalletzColors.TextPrimary else WalletzColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                // Interactive Tap Orb (tests Press Bounce & Tock Sound)
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .graphicsLayer {
                            scaleX = orbScale.value
                            scaleY = orbScale.value
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    scope.launch {
                                        orbScale.animateTo(0.84f, HigMotion.press())
                                    }
                                    haptics.tick()
                                    IosTockSoundEngine.playTock(context)
                                    tryAwaitRelease()
                                    tapCount++
                                    scope.launch {
                                        orbScale.animateTo(1f, HigMotion.bouncyPress())
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tapCount == 0) "●" else "${tapCount % 100}",
                        style = WalletzText.NumericCaption.tabular().copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun MotionSliderItem(
    title: String,
    description: String,
    valueLabel: String,
    fraction: Float,
    onFractionChange: (Float) -> Unit
) {
    val haptics = rememberWalletzHaptics()
    var lastDetent by remember { mutableIntStateOf((fraction * 10f).roundToInt()) }
    var isDragging by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 6.dp,
        animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.liquid(),
        label = "ios26_slider_track_h"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.16f else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else if (isDragging) HigMotion.liquid() else HigMotion.bouncyPress(),
        label = "ios26_slider_thumb_scale"
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = WalletzText.BodyStrong,
                color = WalletzColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel,
                style = HigType.Caption1.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = WalletzColors.TextSecondary
            )
        }
        Text(
            text = description,
            style = WalletzText.Caption,
            color = WalletzColors.MonoTextMuted
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val next = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        haptics.selection()
                        onFractionChange(next)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val next = (startOffset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            haptics.selection()
                            onFractionChange(next)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    ) { change, _ ->
                        change.consume()
                        val next = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val detent = (next * 10f).roundToInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            haptics.tick()
                        }
                        onFractionChange(next)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val trackW = maxWidth
            val thumbSize = 26.dp
            val travelW = (trackW - thumbSize).coerceAtLeast(0.dp)
            // iOS 26 Elastic Track (thickens smoothly on drag)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(WalletzColors.FillMuted)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            // iOS 26 Tactile Thumb Knob (swells 1.16x with soft drop shadow on drag, bouncy settle on release)
            Box(
                modifier = Modifier
                    .offset(x = travelW * fraction.coerceIn(0f, 1f))
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(
                        elevation = if (isDragging) 6.dp else 3.dp,
                        shape = CircleShape,
                        ambientColor = WalletzColors.MonoBlack.copy(alpha = 0.22f),
                        spotColor = WalletzColors.MonoBlack.copy(alpha = 0.22f)
                    )
                    .clip(CircleShape)
                    .background(
                        if (isDragging) WalletzColors.MonoWhite.copy(alpha = 0.96f)
                        else if (WalletzColors.isDark) WalletzColors.MonoWhite
                        else WalletzColors.MonoSurface
                    )
                    .border(
                        width = if (isDragging) 1.dp else 0.75.dp,
                        color = if (WalletzColors.isDark) WalletzColors.MonoBlack.copy(alpha = 0.20f)
                        else WalletzColors.MonoBlack.copy(alpha = 0.14f),
                        shape = CircleShape
                    )
            )
        }
    }
}
