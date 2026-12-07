package com.walletz.app.ui.compose

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.ui.hig.GlassSurface
import com.walletz.app.ui.hig.GlassVariant
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.ui.hig.TockSoundProfile
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CurrencyUtils
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext

/**
 * Procedural iOS-style soft wooden/glass "tock" click synthesizer (100% offline, zero audio assets).
 * Disabled by default; toggled via SettingsSheet.
 */
object IosTockSoundEngine {
    private const val PREFS_NAME = "walletz_ui_sound"
    private const val KEY_ENABLED = "tock_enabled"
    private const val SAMPLE_RATE = 22_050

    @Volatile
    private var enabledCache: Boolean? = null

    private val glassSamples: ShortArray by lazy {
        val count = (SAMPLE_RATE * 0.011).toInt() // ~11ms crisp crystal glass tock
        ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 420.0)
            val wave = sin(2.0 * PI * 980.0 * t) * 0.65 + sin(2.0 * PI * 1850.0 * t) * 0.35
            (wave * env * 9_500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private val mechanicalSamples: ShortArray by lazy {
        val count = (SAMPLE_RATE * 0.007).toInt() // ~7ms sharp mechanical micro-click
        ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 780.0)
            val wave = sin(2.0 * PI * 2400.0 * t) * 0.60 + sin(2.0 * PI * 4100.0 * t) * 0.40
            (wave * env * 10_500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private val woodSamples: ShortArray by lazy {
        val count = (SAMPLE_RATE * 0.015).toInt() // ~15ms warm soft wood tap
        ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 310.0)
            val wave = sin(2.0 * PI * 520.0 * t) * 0.72 + sin(2.0 * PI * 1040.0 * t) * 0.28
            (wave * env * 9_800.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun isEnabled(context: Context): Boolean {
        if (MotionLabStore.config.soundProfile == TockSoundProfile.OFF) return false
        enabledCache?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val v = prefs.getBoolean(KEY_ENABLED, true)
        enabledCache = v
        return v
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        enabledCache = enabled
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun playTock(context: Context) {
        val profile = MotionLabStore.config.soundProfile
        if (profile == TockSoundProfile.OFF || !isEnabled(context)) return
        playPreview(context, profile)
    }

    fun playPreview(context: Context, profile: TockSoundProfile) {
        if (profile == TockSoundProfile.OFF) return
        val samples = when (profile) {
            TockSoundProfile.GLASS -> glassSamples
            TockSoundProfile.MECHANICAL -> mechanicalSamples
            TockSoundProfile.WOOD -> woodSamples
            TockSoundProfile.OFF -> return
        }
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    runCatching { t?.release() }
                }
                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
            track.play()
        }
    }
}

/**
 * #4: 3D Titanium Tilt (Apple Card feel) driven by gyroscope lightShift (-1f..1f).
 */
fun Modifier.titaniumTilt3d(lightShift: Float, maxDeg: Float = 2.0f): Modifier = this.graphicsLayer {
    val mult = MotionLabStore.tiltMultiplier
    if (!WalletzMotion.isReduced && mult > 0.01f) {
        val effDeg = maxDeg * mult
        val clamped = lightShift.coerceIn(-1f, 1f)
        rotationY = clamped * effDeg
        rotationX = -kotlin.math.abs(clamped) * (effDeg * 0.35f)
        cameraDistance = 14f * density
    }
}

/**
 * #6: Optical Rim-Light Gradient Border — subtle top-left highlight to bottom-right shadow.
 */
fun Modifier.opticalRimBorder(
    shape: Shape = HigShapes.Card,
    width: Dp = 0.85.dp,
    lightShift: Float = 0f
): Modifier =
    this.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val clampedShift = lightShift.coerceIn(-1f, 1f) * MotionLabStore.tiltMultiplier.coerceIn(0f, 1.8f)
        val dx = clampedShift * size.width * 0.36f
        drawOutline(
            outline = outline,
            brush = Brush.linearGradient(
                colors = if (WalletzColors.isDark) {
                    listOf(
                        WalletzColors.MonoWhite.copy(alpha = 0.20f),
                        WalletzColors.Separator.copy(alpha = 0.18f),
                        WalletzColors.MonoWhite.copy(alpha = 0.04f)
                    )
                } else {
                    listOf(
                        WalletzColors.MonoWhite.copy(alpha = 0.90f),
                        WalletzColors.Separator.copy(alpha = 0.22f),
                        WalletzColors.MonoBlack.copy(alpha = 0.06f)
                    )
                },
                start = Offset(dx.coerceIn(-size.width * 0.5f, size.width * 0.5f), 0f),
                end = Offset(size.width + dx.coerceIn(-size.width * 0.5f, size.width * 0.5f), size.height)
            ),
            style = Stroke(width = width.toPx())
        )
    }

/**
 * #12: Ambient Time-of-Day Canvas Tint (subtle 2-3% temperature shift over Light Mode canvas).
 */
@Composable
fun rememberAmbientCanvasTint(): Color {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    return when (hour) {
        in 5..10 -> WalletzColors.Info.copy(alpha = 0.025f)      // Crisp cool morning
        in 17..23, in 0..4 -> WalletzColors.Warning.copy(alpha = 0.024f) // Warm alabaster evening
        else -> Color.Transparent                                 // Pure neutral midday
    }
}

/**
 * #34: iOS 26 Ambient Cashflow Mesh Aura behind Hero Balance Card.
 */
@Composable
fun CashflowMeshAura(
    income: Long,
    expense: Long,
    modifier: Modifier = Modifier
) {
    val primaryTint = when {
        income <= 0L && expense <= 0L -> WalletzColors.Info
        expense > income -> WalletzColors.Expense
        income > 0L && expense.toFloat() / income.toFloat() > 0.8f -> WalletzColors.Warning
        else -> WalletzColors.Income
    }
    val secondaryTint = when {
        expense > income -> WalletzColors.Warning
        else -> WalletzColors.Info
    }
    val infinite = rememberInfiniteTransition(label = "cashflow_aura")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_phase"
    )
    Canvas(modifier = modifier.clipToBounds()) {
        if (WalletzMotion.isReduced) return@Canvas
        val w = size.width
        val h = size.height
        val c1 = Offset(w * (0.25f + 0.08f * cos(phase)), h * (0.35f + 0.08f * sin(phase)))
        val c2 = Offset(w * (0.78f - 0.08f * sin(phase)), h * (0.65f - 0.08f * cos(phase)))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryTint.copy(alpha = if (WalletzColors.isDark) 0.13f else 0.08f), Color.Transparent),
                center = c1,
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = c1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryTint.copy(alpha = if (WalletzColors.isDark) 0.095f else 0.065f), Color.Transparent),
                center = c2,
                radius = w * 0.50f
            ),
            radius = w * 0.50f,
            center = c2
        )
    }
}

/**
 * #10: iOS 12-Petal Daisy Spinner (UIRefreshControl).
 * Petals draw in 1-by-1 with [progress] (0f..1f) and rotate cleanly while [isRefreshing].
 */
@Composable
fun IosDaisySpinner(
    progress: Float,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = WalletzColors.TextSecondary
) {
    val infinite = rememberInfiniteTransition(label = "ios_daisy")
    val spinStep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 840, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "daisy_step"
    )
    Canvas(modifier = modifier.size(size)) {
        val petalCount = 12
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.48f
        val innerR = this.size.minDimension * 0.24f
        val strokeW = this.size.minDimension * 0.105f
        val visiblePetals = if (isRefreshing) petalCount else (progress.coerceIn(0f, 1f) * petalCount).toInt()
        val activeHead = if (isRefreshing) spinStep.toInt() % petalCount else petalCount - 1

        for (i in 0 until visiblePetals) {
            val angleRad = ((i * 30f) - 90f) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val alpha = if (isRefreshing) {
                val dist = (activeHead - i + petalCount) % petalCount
                (1f - (dist / petalCount.toFloat()) * 0.78f).coerceIn(0.22f, 1f)
            } else {
                0.78f
            }
            drawLine(
                color = color.copy(alpha = alpha),
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * #11: Apple Pay-Style "Done" Ring Overlay on Transfer / Rebalance success.
 */
@Composable
fun ApplePayDoneOverlay(
    visible: Boolean,
    label: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringSweep = remember { Animatable(0f) }
    val checkTrim = remember { Animatable(0f) }
    val haptics = rememberWalletzHaptics()

    LaunchedEffect(visible) {
        if (visible) {
            ringSweep.snapTo(0f)
            checkTrim.snapTo(0f)
            ringSweep.animateTo(360f, tween(durationMillis = 320))
            haptics.confirm()
            checkTrim.animateTo(1f, tween(durationMillis = 220))
            delay(550L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + scaleIn(spring(dampingRatio = 0.82f, stiffness = 420f), initialScale = 0.86f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
        modifier = modifier
    ) {
        GlassSurface(
            backdrop = currentWalletzBackdrop(),
            shape = HigShapes.Card,
            variant = GlassVariant.Regular,
            accent = WalletzColors.MonoSurface.copy(alpha = 0.92f),
            blurOverride = 20.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(HigSpace.Base)
            ) {
                Canvas(modifier = Modifier.size(56.dp)) {
                    val strokeW = 3.5.dp.toPx()
                    val pad = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    drawArc(
                        color = WalletzColors.Info.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = WalletzColors.Info,
                        startAngle = -90f,
                        sweepAngle = ringSweep.value,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    if (checkTrim.value > 0.01f) {
                        val fullPath = Path().apply {
                            moveTo(size.width * 0.28f, size.height * 0.52f)
                            lineTo(size.width * 0.44f, size.height * 0.67f)
                            lineTo(size.width * 0.72f, size.height * 0.36f)
                        }
                        val measure = PathMeasure()
                        measure.setPath(fullPath, false)
                        val partial = Path()
                        measure.getSegment(0f, measure.length * checkTrim.value, partial, true)
                        drawPath(
                            path = partial,
                            color = WalletzColors.Info,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
                Text(
                    text = label,
                    style = WalletzText.BodyStrong,
                    color = WalletzColors.TextPrimary
                )
            }
        }
    }
}

/**
 * #13: Live Balance Delta Ghost Tag (+Rp X / -Rp X) rising and fading beside Hero Balance.
 */
@Composable
fun BalanceDeltaGhostTag(
    deltaAmount: Long?,
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        if (deltaAmount != null && deltaAmount != 0L && triggerKey > 0) {
            anim.snapTo(0f)
            anim.animateTo(1f, tween(durationMillis = 1_350))
        }
    }
    if (deltaAmount == null || deltaAmount == 0L || triggerKey == 0 || anim.value >= 0.99f) return
    val p = anim.value
    val alpha = when {
        p < 0.15f -> p / 0.15f
        p > 0.65f -> ((1f - p) / 0.35f).coerceIn(0f, 1f)
        else -> 1f
    }
    val isPos = deltaAmount > 0L
    Text(
        text = CurrencyUtils.formatSignedRupiah(kotlin.math.abs(deltaAmount), isPos),
        style = WalletzText.NumericCaption,
        color = if (isPos) WalletzColors.Income else WalletzColors.Expense,
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = -p * 26f
        }
    )
}

/**
 * #15: Zero-Spend Streak Badge with subtle Apple Fitness-inspired sparkle shimmer.
 */
@Composable
fun ZeroSpendStreakBadge(
    zeroSpendDays: Int,
    modifier: Modifier = Modifier
) {
    if (zeroSpendDays <= 0) return
    val infinite = rememberInfiniteTransition(label = "zero_spend_sparkle")
    val shimmer by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_alpha"
    )
    Row(
        modifier = modifier
            .clip(HigShapes.Pill)
            .background(WalletzColors.Income.copy(alpha = 0.12f))
            .border(0.5.dp, WalletzColors.Income.copy(alpha = 0.35f), HigShapes.Pill)
            .padding(horizontal = HigSpace.Tight, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .graphicsLayer {
                    alpha = if (WalletzMotion.isReduced) 1f else shimmer
                    val s = if (WalletzMotion.isReduced) 1f else (0.9f + 0.25f * shimmer)
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(WalletzColors.Income)
        )
        Text(
            text = stringResource(R.string.badge_zero_spend_fmt, zeroSpendDays),
            style = WalletzText.NumericCaption,
            color = WalletzColors.Income,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * #28: Thin 5-second countdown ring for Undo action inside GlassSnackbar.
 */
@Composable
fun UndoCountdownRing(
    durationMs: Int = 5_000,
    color: Color = WalletzColors.Info,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        progress.animateTo(0f, tween(durationMillis = durationMs, easing = LinearEasing))
    }
    Canvas(modifier = modifier.size(16.dp)) {
        val sw = 1.8.dp.toPx()
        val pad = sw / 2f
        val arcSize = Size(size.width - sw, size.height - sw)
        drawArc(
            color = color.copy(alpha = 0.22f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress.value,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
    }
}

/**
 * #30: Haptic "Rubber Wall" horizontal recoil when user hits a min/empty boundary.
 */
fun Modifier.rubberWallRecoil(triggerTick: Int): Modifier = composed {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(triggerTick) {
        if (triggerTick > 0 && !WalletzMotion.isReduced) {
            offset.snapTo(-6f)
            offset.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 900f))
        }
    }
    this.graphicsLayer { translationX = offset.value }
}

/**
 * #33: SwiftUI ContentUnavailableView gentle breathing float for empty states.
 */
fun Modifier.iosBreathingFloat(): Modifier = composed {
    if (WalletzMotion.isReduced) return@composed this
    val infinite = rememberInfiniteTransition(label = "ios_empty_breath")
    val dy by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "empty_float_y"
    )
    this.graphicsLayer { translationY = dy }
}

/**
 * #36: Scroll-Velocity Specular Sheen gliding along the top edge of Floating Tab Bar.
 */
fun Modifier.scrollVelocitySheen(shift: Float): Modifier = this.drawWithContent {
    drawContent()
    val norm = ((shift.coerceIn(-1f, 1f) + 1f) * 0.5f)
    val centerX = size.width * norm
    val sheenWidth = size.width * 0.36f
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, WalletzColors.MonoWhite.copy(alpha = if (WalletzColors.isDark) 0.22f else 0.65f), Color.Transparent),
            startX = centerX - sheenWidth,
            endX = centerX + sheenWidth
        ),
        start = Offset(0f, 1.dp.toPx()),
        end = Offset(size.width, 1.dp.toPx()),
        strokeWidth = 1.2.dp.toPx()
    )
}

/**
 * #37: Apple Wallet Entry Pop + Blue Confirmation Flash for newly added rows.
 */
fun Modifier.appleWalletEntryPop(active: Boolean): Modifier = composed {
    val popScale = remember { Animatable(if (active) 0.96f else 1f) }
    LaunchedEffect(active) {
        if (active && !WalletzMotion.isReduced) {
            popScale.snapTo(0.96f)
            popScale.animateTo(1.015f, spring(dampingRatio = 0.65f, stiffness = 520f))
            popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f))
        }
    }
    this.graphicsLayer {
        scaleX = popScale.value
        scaleY = popScale.value
    }
}

/**
 * Momentum Gear-Shift Haptics (zero visual pixels):
 * - Fires a crisp micro-detent when scrolling across section boundaries.
 * - Fires a soft-thud + subtle tock when hitting the top or bottom scroll boundary.
 * Strictly rate-limited so it never spams on fast flings.
 */
fun Modifier.momentumGearShiftHaptics(listState: LazyListState): Modifier = composed {
    val haptics = rememberWalletzHaptics()
    val context = LocalContext.current
    LaunchedEffect(listState) {
        var lastFirstIdx = listState.firstVisibleItemIndex
        var wasAtTop = !listState.canScrollBackward
        var wasAtBottom = !listState.canScrollForward
        var lastBoundaryTickMs = 0L
        var lastGearTickMs = 0L
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                listState.firstVisibleItemIndex,
                Pair(!listState.canScrollBackward, !listState.canScrollForward)
            )
        }.collect { (scrolling, firstIdx, edges) ->
            val (atTop, atBottom) = edges
            val now = System.currentTimeMillis()
            if (scrolling) {
                if (firstIdx != lastFirstIdx && now - lastGearTickMs >= 95L) {
                    val delta = kotlin.math.abs(firstIdx - lastFirstIdx)
                    if (delta >= 1 && (firstIdx % 3 == 0 || delta >= 2)) {
                        lastGearTickMs = now
                        haptics.selection()
                    }
                }
                if (((atTop && !wasAtTop) || (atBottom && !wasAtBottom)) && now - lastBoundaryTickMs >= 240L) {
                    lastBoundaryTickMs = now
                    haptics.soft()
                    IosTockSoundEngine.playTock(context)
                }
            }
            lastFirstIdx = firstIdx
            wasAtTop = atTop
            wasAtBottom = atBottom
        }
    }
    this
}
