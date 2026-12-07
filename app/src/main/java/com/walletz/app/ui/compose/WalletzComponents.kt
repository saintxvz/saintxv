package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.walletz.app.util.CurrencyUtils
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.theme.AmountSizeLadder
import com.walletz.app.ui.theme.HeroAmountLadder
import com.walletz.app.ui.hig.HigSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.PaddingValues
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.HigContentCard
import com.walletz.app.ui.hig.GlassLens
import com.walletz.app.ui.hig.GlassSurface
import com.walletz.app.ui.hig.HigGrabber
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.ui.compose.HapticKind
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState

fun pocketIconResByKey(iconKey: String?): Int {
    return when (iconKey?.trim()?.lowercase()) {
        CategoryCatalog.ICON_SHOPEEPAY -> R.drawable.ic_wallet_shopeepay
        CategoryCatalog.ICON_OVO -> R.drawable.ic_wallet_ovo
        CategoryCatalog.ICON_BANK -> R.drawable.ic_wallet_bank
        CategoryCatalog.ICON_CARD -> R.drawable.ic_wallet_card
        CategoryCatalog.ICON_SAVINGS -> R.drawable.ic_wallet_savings
        else -> R.drawable.ic_wallet_cash
    }
}

fun weightedIconRes(baseRes: Int, fontWeight: FontWeight = FontWeight.Normal): Int {
    if (fontWeight < FontWeight.SemiBold) return baseRes
    return when (baseRes) {
        R.drawable.ic_delete -> R.drawable.ic_delete_semibold
        R.drawable.ic_file_download -> R.drawable.ic_file_download_semibold
        R.drawable.ic_file_upload -> R.drawable.ic_file_upload_semibold
        R.drawable.ic_receipt -> R.drawable.ic_receipt_semibold
        R.drawable.ic_pockets -> R.drawable.ic_pockets_semibold
        R.drawable.ic_edit -> R.drawable.ic_edit_semibold
        R.drawable.ic_chevron_down -> R.drawable.ic_chevron_down_semibold
        R.drawable.ic_check -> R.drawable.ic_check_semibold
        R.drawable.ic_close_hig -> R.drawable.ic_close_hig_semibold
        R.drawable.ic_wallet_cash -> R.drawable.ic_wallet_cash_semibold
        R.drawable.ic_wallet_shopeepay -> R.drawable.ic_wallet_shopeepay_semibold
        R.drawable.ic_wallet_ovo -> R.drawable.ic_wallet_ovo_semibold
        R.drawable.ic_wallet_bank -> R.drawable.ic_wallet_bank_semibold
        R.drawable.ic_wallet_card -> R.drawable.ic_wallet_card_semibold
        R.drawable.ic_wallet_savings -> R.drawable.ic_wallet_savings_semibold
        else -> baseRes
    }
}

@Composable
fun WalletzIcon(
    iconRes: Int,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal
) {
    Icon(
        painter = painterResource(id = weightedIconRes(iconRes, fontWeight)),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
    )
}

@Composable
fun rememberPressScale(
    scaleDown: Float = 0.96f,
    enabled: Boolean = true
): Pair<MutableInteractionSource, State<Float>> {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedNow = isPressed && enabled
    val scale = animateFloatAsState(
        targetValue = if (pressedNow) scaleDown else 1f,
        animationSpec = if (WalletzMotion.isReduced) snap() else if (pressedNow) HigMotion.press() else HigMotion.bouncyPress(),
        label = "press_scale"
    )
    return interactionSource to scale
}

@Composable
fun Modifier.pressOverlay(
    interactionSource: InteractionSource,
    color: Color = Color.Black,
    maxAlpha: Float = 0.06f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha = animateFloatAsState(
        targetValue = if (isPressed) maxAlpha else 0f,
        animationSpec = when {
            WalletzMotion.isReduced -> snap()
            isPressed -> HigMotion.press()
            else -> HigMotion.smooth()
        },
        label = "press_overlay"
    )
    return this.drawBehind {
        val a = alpha.value
        if (a > 0f) drawRect(color = color.copy(alpha = a))
    }
}

@Composable
fun PressScaleBox(
    modifier: Modifier = Modifier,
    scaleDown: Float = 0.96f,
    hapticTick: Boolean = true,
    haptic: HapticKind = HapticKind.Click,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val (interactionSource, scale) = rememberPressScale(scaleDown = scaleDown, enabled = enabled)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .hapticClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                haptic = if (hapticTick) haptic else HapticKind.None,
                onClick = onClick
            ),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

private val CascadeEntranceEasing = WalletzMotion.FlowEasing
private const val CASCADE_MAX_DELAY_MS = 240

private fun taperedStaggerDelayMs(index: Int, baseStepMs: Int): Int {
    if (index <= 0) return 0
    val raw = when (index) {
        1 -> (baseStepMs * 1.10f).roundToInt()
        2 -> (baseStepMs * 2.15f).roundToInt()
        3 -> (baseStepMs * 3.10f).roundToInt()
        4 -> (baseStepMs * 4.00f).roundToInt()
        else -> {
            val step = index - 4
            (baseStepMs * (4.00f + step * 0.95f)).roundToInt()
        }
    }
    return raw.coerceAtMost(CASCADE_MAX_DELAY_MS)
}

@Composable
fun Modifier.staggeredEntrance(
    visible: Boolean,
    index: Int,
    delayStepMs: Int = 32,
    durationMs: Int = 340,
    offsetYDp: Dp = 18.dp,
    offsetXDp: Dp = 0.dp,
    initialScale: Float = 1f,
    delayMs: Int? = null,
    scaleSpec: FiniteAnimationSpec<Float>? = null
): Modifier {
    val skipBecauseAlreadyVisible = remember { visible }
    if (skipBecauseAlreadyVisible) return this
    val resolvedDelay = delayMs ?: taperedStaggerDelayMs(index, delayStepMs)
    val entranceSpec: FiniteAnimationSpec<Float> = if (WalletzMotion.isReduced) {
        snap()
    } else {
        tween(durationMillis = WalletzMotion.ms(durationMs), delayMillis = WalletzMotion.ms(resolvedDelay), easing = CascadeEntranceEasing)
    }
    val progress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (visible) entranceSpec else snap(),
        label = "stagger_$index"
    )
    val scale = if (initialScale == 1f || scaleSpec == null) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (visible) 1f else initialScale,
            animationSpec = if (visible) scaleSpec else snap(),
            label = "stagger_scale_$index"
        )
    }
    val density = LocalDensity.current
    val offsetXPx = with(density) { offsetXDp.toPx() }
    val offsetYPx = with(density) { offsetYDp.toPx() }
    return this.graphicsLayer {
        val p = if (visible) progress.value else 0f
        alpha = (p / 0.55f).coerceIn(0f, 1f)
        translationX = (1f - p) * offsetXPx
        translationY = (1f - p) * offsetYPx
        if (scale != null) {
            val s = if (visible) scale.value else initialScale
            scaleX = s
            scaleY = s
        } else if (initialScale != 1f) {
            val s = initialScale + (1f - initialScale) * p
            scaleX = s
            scaleY = s
        }
    }
}

private const val CURRENCY_PREFIX = "Rp "
private const val INTER_BASELINE_BELOW_CENTER = 0.364f

/**
 * Teks awal untuk efek "naik dari nol": digit 1-9 mulai dari 0, sedangkan digit 0 mulai dari 9
 * (berputar ke 0 seperti odometer). Tujuannya supaya SEMUA slot digit berubah karakter dan ikut
 * bergerak; kalau digit 0 mulai dari 0, slot itu tidak berubah dan diam saja (mis. "000" di
 * Rp 1.000.000), sehingga cuma angka depan yang terlihat berputar. Panjang teks tidak berubah.
 */
private fun zeroCounterpartText(formatted: String): String {
    val sb = StringBuilder(formatted.length)
    for (ch in formatted) {
        sb.append(
            when (ch) {
                in '1'..'9' -> '0'
                '0' -> '9'
                else -> ch
            }
        )
    }
    return sb.toString()
}

@Composable
fun MonoOdometerText(
    text: String,
    numericValue: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    staggerMs: Int = 0,
    smallPrefix: Boolean = false,
    prefixScale: Float = 0.6f,
    prefixAlpha: Float = 0.82f,
    sizeLadder: AmountSizeLadder? = null,
    maskScale: Float = 1f,
    rollFromZeroOnEnter: Boolean = false,
    isEntered: Boolean = true,
    brush: Brush? = null,
    perDigitAnimation: Boolean = true
) {
    val animateDigits = animate && !WalletzMotion.isReduced
    val isMasked = text.contains('•')
    var wasMasked by remember { mutableStateOf(isMasked) }
    val isMaskTransition = isMasked || wasMasked
    val holdAtZero = rollFromZeroOnEnter && animateDigits && !isEntered && !isMaskTransition
    val effectiveText = if (holdAtZero) zeroCounterpartText(text) else text
    val effectiveNumeric = if (holdAtZero) 0L else numericValue

    var previousValue by remember { mutableLongStateOf(effectiveNumeric) }
    val isIncreasing = when {
        isMasked && !wasMasked -> false
        !isMasked && wasMasked -> true
        else -> effectiveNumeric >= previousValue
    }
    SideEffect {
        previousValue = effectiveNumeric
        wasMasked = isMasked
    }

    val fontScale = LocalDensity.current.fontScale
    val resolvedSize = sizeLadder?.sizeFor(effectiveText.length, fontScale) ?: style.fontSize
    val glyphStyle = remember(style, resolvedSize) { style.copy(fontSize = resolvedSize) }
    val prefixStyle = remember(glyphStyle, prefixScale) {
        glyphStyle.copy(
            fontSize = if (glyphStyle.fontSize.isSpecified) glyphStyle.fontSize * prefixScale else glyphStyle.fontSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = TextUnit.Unspecified
        )
    }

    val prefixStart = if (!smallPrefix) {
        -1
    } else if (effectiveText.startsWith(CURRENCY_PREFIX)) {
        0
    } else if (effectiveText.length > 1 && (effectiveText[0] == '-' || effectiveText[0] == '+') && effectiveText.startsWith(CURRENCY_PREFIX, 1)) {
        1
    } else {
        -1
    }
    val prefixShiftPx = with(LocalDensity.current) {
        if (glyphStyle.fontSize.isSpecified) {
            val targetSizePx = if (isMasked) glyphStyle.fontSize.toPx() * maskScale else glyphStyle.fontSize.toPx()
            val diffPx = targetSizePx - prefixStyle.fontSize.toPx()
            (diffPx * INTER_BASELINE_BELOW_CENTER).roundToInt().coerceAtLeast(0)
        } else {
            0
        }
    }

    val brushGlyphStyle = remember(glyphStyle, brush) {
        if (brush != null) glyphStyle.copy(brush = brush) else glyphStyle
    }
    val maskGlyphStyle = remember(glyphStyle, maskScale) {
        glyphStyle.copy(
            fontSize = if (glyphStyle.fontSize.isSpecified) glyphStyle.fontSize * maskScale else glyphStyle.fontSize
        )
    }
    val maskBrushGlyphStyle = remember(maskGlyphStyle, brush) {
        if (brush != null) maskGlyphStyle.copy(brush = brush) else maskGlyphStyle
    }

    @Composable
    fun Glyph(ch: Char) {
        val isBullet = ch == '•'
        val activeStyle = if (isBullet) maskGlyphStyle else glyphStyle
        val activeBrushStyle = if (isBullet) maskBrushGlyphStyle else brushGlyphStyle
        if (brush != null) {
            // Gradient vertikal halus pada angka (BasicText: brush di style dipakai apa adanya).
            BasicText(
                text = ch.toString(),
                style = activeBrushStyle,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Text(
                text = ch.toString(),
                style = activeStyle,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    @Composable
    fun StaticOdometerRow(displayText: String, rowModifier: Modifier = Modifier) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val len = displayText.length
            val rowPrefixStart = if (!smallPrefix) {
                -1
            } else if (displayText.startsWith(CURRENCY_PREFIX)) {
                0
            } else if (displayText.length > 1 && (displayText[0] == '-' || displayText[0] == '+') && displayText.startsWith(CURRENCY_PREFIX, 1)) {
                1
            } else {
                -1
            }
            var i = 0
            while (i < len) {
                if (i == rowPrefixStart) {
                    val prefixGap = if (resolvedSize.isSpecified && resolvedSize.value >= 28f) 4.dp else 3.dp
                    Text(
                        text = "Rp",
                        style = prefixStyle,
                        color = color.copy(alpha = prefixAlpha),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(end = prefixGap)
                            .offset { IntOffset(0, prefixShiftPx) }
                    )
                    i += CURRENCY_PREFIX.length
                    continue
                }
                Glyph(displayText[i])
                i++
            }
        }
    }

    if (!animateDigits) {
        StaticOdometerRow(effectiveText, modifier)
    } else if (!perDigitAnimation) {
        val dir = if (isIncreasing) 1 else -1
        AnimatedContent(
            targetState = effectiveText,
            modifier = modifier,
            transitionSpec = {
                if (targetState == initialState) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (slideInVertically(
                        animationSpec = WalletzMotion.enter(durationMs = 220)
                    ) { h -> dir * (h * 0.45f).toInt() } +
                        fadeIn(WalletzMotion.enter(durationMs = 180)))
                        .togetherWith(
                            slideOutVertically(
                                animationSpec = WalletzMotion.exit(durationMs = 140)
                            ) { h -> -dir * (h * 0.45f).toInt() } +
                                fadeOut(WalletzMotion.exit(120))
                        )
                        .using(SizeTransform(clip = false) { _, _ -> WalletzMotion.size() })
                }
            },
            label = "odometer_whole"
        ) { targetText ->
            StaticOdometerRow(targetText)
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val len = effectiveText.length
            var i = 0
            while (i < len) {
                if (i == prefixStart) {
                    key("odometer_prefix") {
                        val prefixGap = if (resolvedSize.isSpecified && resolvedSize.value >= 28f) 4.dp else 3.dp
                        Text(
                            text = "Rp",
                            style = prefixStyle,
                            color = color.copy(alpha = prefixAlpha),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(end = prefixGap)
                                .offset { IntOffset(0, prefixShiftPx) }
                        )
                    }
                    i += CURRENCY_PREFIX.length
                    continue
                }
                val ch = effectiveText[i]
                val rightAlignedIndex = len - 1 - i
                i++
                key(rightAlignedIndex) {
                    if (!(ch.isDigit() || ch == '•')) {
                        Glyph(ch)
                    } else {
                        val delayMs = (rightAlignedIndex * staggerMs).coerceAtMost(120)
                        val dir = if (isIncreasing) 1 else -1
                        AnimatedContent(
                            targetState = ch,
                            transitionSpec = {
                                if (targetState == initialState) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    (slideInVertically(
                                        animationSpec = WalletzMotion.enter(durationMs = 240, delayMs = delayMs)
                                    ) { h -> dir * (h * 0.65f).toInt() } +
                                        fadeIn(WalletzMotion.enter(durationMs = 200, delayMs = delayMs)))
                                        .togetherWith(
                                            slideOutVertically(
                                                animationSpec = WalletzMotion.exit(durationMs = 155)
                                            ) { h -> -dir * (h * 0.65f).toInt() } +
                                                fadeOut(WalletzMotion.exit(135))
                                        )
                                        .using(SizeTransform(clip = false) { _, _ -> WalletzMotion.size() })
                                }
                            },
                            label = "odometer_char_$rightAlignedIndex"
                        ) { animatedChar ->
                            Glyph(animatedChar)
                        }
                    }
                }
            }
        }
    }
}

/** Garis pemisah hairline yang mengikuti token HIG. */
@Composable
fun WalletzHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = Dp.Hairline,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletzDragHandle(dim: (() -> Float)? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        HigGrabber()
    }
}

@Composable
fun MonoSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    collapsedHeight: Dp? = null,
    collapseProgress: (() -> Float)? = null,
    pageOffsetFraction: Float? = null,
    pillInset: Dp = HigSpace.Micro,
    glassy: Boolean = false,
    pill: Boolean = false,
    softThumb: Boolean = false
) {
    // pill = wadah & indikator sama-sama kapsul penuh, jadi kaidah konsentris otomatis terpenuhi.
    val outerShape = if (pill) HigShapes.Pill else HigShapes.Control
    val pillShape = when {
        pill -> HigShapes.Pill
        pillInset == 0.dp -> HigShapes.Control
        else -> HigShapes.Small
    }
    val heightModifier = if (collapsedHeight != null && collapseProgress != null) {
        Modifier.layout { measurable, constraints ->
            val fullPx = height.toPx()
            val minPx = collapsedHeight.toPx()
            val p = collapseProgress().coerceIn(0f, 1f)
            val h = constraints.constrainHeight((fullPx + (minPx - fullPx) * p).roundToInt())
            val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
            layout(placeable.width, h) { placeable.placeRelative(0, 0) }
        }
    } else {
        Modifier.height(height)
    }
    val segContainer: @Composable (@Composable () -> Unit) -> Unit = { inner ->
        if (glassy) {
            GlassSurface(
                backdrop = currentWalletzBackdrop(),
                modifier = modifier
                    .fillMaxWidth()
                    .then(heightModifier),
                shape = outerShape,
                lens = GlassLens.Default
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(pillInset)) {
                    inner()
                }
            }
        } else {
            val trackBg = if (WalletzColors.isDark) WalletzColors.MonoBlack.copy(alpha = 0.42f) else WalletzColors.FillSubtle
            val trackBorder = if (WalletzColors.isDark) WalletzColors.MonoWhite.copy(alpha = 0.08f) else WalletzColors.Separator
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(heightModifier)
                    .clip(outerShape)
                    .background(trackBg)
                    .border(1.dp, trackBorder, outerShape)
                    .padding(pillInset)
            ) {
                inner()
            }
        }
    }
    segContainer {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val count = options.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / count
        val segHaptics = rememberWalletzHaptics()
        val latestSelected by rememberUpdatedState(selectedIndex)
        val latestOnSelect by rememberUpdatedState(onSelect)
        var dragIndexFrac by remember { mutableStateOf<Float?>(null) }
        val isDraggingSeg = dragIndexFrac != null
        val targetOffset = segmentWidth * selectedIndex.coerceIn(0, count - 1)
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = WalletzMotion.glide(),
            label = "pill_slide"
        )
        val effectiveOffset = when {
            dragIndexFrac != null -> segmentWidth * dragIndexFrac!!.coerceIn(0f, (count - 1).toFloat())
            pageOffsetFraction != null -> segmentWidth * pageOffsetFraction.coerceIn(0f, (count - 1).toFloat())
            else -> animatedOffset
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(count) {
                    if (count <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            val segW = (size.width / count.toFloat()).coerceAtLeast(1f)
                            dragIndexFrac = ((start.x / segW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        },
                        onDragEnd = { dragIndexFrac = null },
                        onDragCancel = { dragIndexFrac = null }
                    ) { change, dragAmount ->
                        change.consume()
                        val segW = (size.width / count.toFloat()).coerceAtLeast(1f)
                        val cur = dragIndexFrac ?: latestSelected.toFloat()
                        val next = (cur + dragAmount / segW).coerceIn(0f, (count - 1).toFloat())
                        dragIndexFrac = next
                        val snapped = kotlin.math.round(next).toInt().coerceIn(0, count - 1)
                        if (snapped != latestSelected) {
                            segHaptics.selection()
                            latestOnSelect(snapped)
                        }
                    }
                }
        )
        val travelFraction = if (segmentWidth > 0.dp) {
            val rawFrac = (effectiveOffset / segmentWidth).coerceIn(0f, (count - 1).toFloat())
            rawFrac - kotlin.math.floor(rawFrac)
        } else {
            0f
        }
        val stretchWave = if (WalletzMotion.isReduced) {
            0f
        } else {
            kotlin.math.sin(travelFraction * kotlin.math.PI.toFloat())
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(effectiveOffset.roundToPx(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = 1f + 0.022f * stretchWave
                    scaleY = 1f - 0.018f * stretchWave
                }
                .shadow(
                    elevation = 2.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.12f),
                    spotColor = Color.Black.copy(alpha = 0.12f)
                )
                .clip(pillShape)
                .background(if (WalletzColors.isDark) WalletzColors.MonoSurfaceGlow else WalletzColors.MonoSurface)
                .border(
                    0.5.dp,
                    if (WalletzColors.isDark) WalletzColors.MonoWhite.copy(alpha = 0.14f) else WalletzColors.Separator,
                    pillShape
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, title ->
                val isSelected = if (pageOffsetFraction != null) {
                    kotlin.math.abs(pageOffsetFraction - index.toFloat()) < 0.5f
                } else {
                    index == selectedIndex
                }
                val (segInteraction, segScale) = rememberPressScale(scaleDown = 0.96f)
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) WalletzColors.TextPrimary else WalletzColors.MonoTextSecondary,
                    animationSpec = WalletzMotion.color(175),
                    label = "segment_label_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = segScale.value
                            scaleY = segScale.value
                        }
                        .clip(pillShape)
                        .hapticClickable(
                            interactionSource = segInteraction,
                            indication = null,
                            haptic = HapticKind.Tick
                        ) {
                            if (index != selectedIndex) {
                                onSelect(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = WalletzText.TabLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = labelColor
                    )
                }
            }
        }
    }
    }
}

@Composable
fun MonoWalletSelector(
    label: String,
    selectedWallet: String,
    pockets: List<PocketEntity> = CategoryCatalog.defaultPocketEntities(),
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePockets = pockets.ifEmpty { CategoryCatalog.defaultPocketEntities() }
    val useScrollRow = activePockets.size > 3

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = WalletzText.SectionLabel
        )
        Spacer(modifier = Modifier.height(HigSpace.Tight))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (useScrollRow) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight)
        ) {
            activePockets.forEach { pocket ->
                val isSelected = CategoryCatalog.normalizeWalletSource(selectedWallet)
                    .equals(pocket.name, ignoreCase = true)
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) WalletzColors.ChipSelectedBg else WalletzColors.FillSubtle,
                    animationSpec = WalletzMotion.color(),
                    label = "wallet_sel_bg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) WalletzColors.ChipSelectedBorder else WalletzColors.Separator,
                    animationSpec = WalletzMotion.color(),
                    label = "wallet_sel_border"
                )
                val borderWidth = 1.dp
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) WalletzColors.TextPrimary else WalletzColors.MonoTextSecondary,
                    animationSpec = WalletzMotion.color(),
                    label = "wallet_sel_text"
                )

                val iconPop = remember { androidx.compose.animation.core.Animatable(1f) }
                LaunchedEffect(isSelected) {
                    if (isSelected && !WalletzMotion.isReduced) {
                        iconPop.snapTo(1.20f)
                        iconPop.animateTo(1f, animationSpec = WalletzMotion.pop())
                    } else {
                        iconPop.snapTo(1f)
                    }
                }

                PressScaleBox(
                    modifier = if (useScrollRow) {
                        Modifier.height(48.dp)
                    } else {
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                    },
                    scaleDown = 0.96f,
                    haptic = HapticKind.Tick,
                    onClick = { onSelect(pocket.name) }
                ) {
                    Row(
                        modifier = Modifier
                            .then(if (useScrollRow) Modifier else Modifier.fillMaxSize())
                            .height(48.dp)
                            .clip(HigShapes.Control)
                            .background(bgColor)
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = HigShapes.Control
                            )
                            .padding(horizontal = HigSpace.Base),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = weightedIconRes(pocketIconResByKey(pocket.iconKey), if (isSelected) FontWeight.SemiBold else FontWeight.Medium)),
                            contentDescription = pocket.name,
                            tint = WalletzColors.pocketColor(pocket),
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    val s = iconPop.value
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        Spacer(modifier = Modifier.width(HigSpace.Micro))
                        Text(
                            text = CategoryCatalog.displayPocketName(pocket.name, DateSyncUtils.activeIsIndonesian),
                            style = if (isSelected) WalletzText.ChipSelected else WalletzText.Chip,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonoCategoryDropdown(
    label: String,
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    labelForCategory: (String) -> String = { it }
) {
    var expanded by remember { mutableStateOf(false) }
    val (interactionSource, scale) = rememberPressScale(scaleDown = 0.98f)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = WalletzMotion.enter(230),
        label = "dropdown_chevron_rot"
    )
    val borderColor by animateColorAsState(
        targetValue = if (expanded) WalletzColors.TextPrimary else WalletzColors.MonoBorder,
        animationSpec = WalletzMotion.color(),
        label = "dropdown_border"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = WalletzText.SectionLabel
        )
        Spacer(modifier = Modifier.height(HigSpace.Tight))
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
                    .clip(HigShapes.Control)
                    .background(WalletzColors.MonoSurface)
                    .pressOverlay(interactionSource)
                    .border(1.dp, borderColor, HigShapes.Control)
                    .hapticClickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        expanded = !expanded
                    }
                    .padding(horizontal = HigSpace.Card),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        (slideInVertically(WalletzMotion.enter(190)) { h -> h / 4 } + fadeIn(WalletzMotion.enter(170)))
                            .togetherWith(slideOutVertically(WalletzMotion.exit(140)) { h -> -h / 4 } + fadeOut(WalletzMotion.exit(130)))
                    },
                    label = "dropdown_category_label"
                ) { catLabel ->
                    Text(
                        text = labelForCategory(catLabel),
                        style = WalletzText.Body,
                        color = WalletzColors.TextPrimary
                    )
                }
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_down),
                    contentDescription = null,
                    tint = WalletzColors.MonoTextSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            rotationZ = if (WalletzMotion.isReduced) {
                                if (expanded) 180f else 0f
                            } else {
                                chevronRotation
                            }
                        }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(WalletzMotion.enter(180)) + expandVertically(WalletzMotion.enter(210)),
                exit = fadeOut(WalletzMotion.exit(140)) + shrinkVertically(WalletzMotion.exit(155))
            ) {
                HigContentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HigSpace.Micro),
                    shape = HigShapes.Small,
                    contentPadding = PaddingValues(vertical = HigSpace.Micro)
                ) {
                    categories.forEach { cat ->
                        val active = cat == selectedCategory
                        HapticDropdownMenuItem(
                            haptic = HapticKind.Tick,
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)) {
                                    Icon(painter = painterResource(categoryIconRes(cat)), contentDescription = null, tint = WalletzColors.MonoTextSecondary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = labelForCategory(cat),
                                        style = if (active) WalletzText.BodyStrong else WalletzText.Body,
                                        color = if (active) WalletzColors.TextPrimary else WalletzColors.MonoTextSecondary
                                    )
                                }
                            },
                            onClick = {
                                onSelect(cat)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    shakeTrigger: Int = 0,
    singleLine: Boolean = true,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    requestFocus: Boolean = false
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val hasError = !errorText.isNullOrBlank()
    val containerColor by animateColorAsState(
        targetValue = when {
            hasError -> WalletzColors.Danger.copy(alpha = 0.12f)
            isFocused -> WalletzColors.MonoSurface
            else -> WalletzColors.FillSubtle
        },
        animationSpec = WalletzMotion.color(160),
        label = "ios_text_field_fill"
    )
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    val shakeTick = rememberErrorShakeTick(errorText, shakeTrigger)
    Column(modifier = modifier.fillMaxWidth().walletzShake(shakeTick)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (requestFocus) Modifier.focusRequester(focusRequester) else Modifier)
                .semantics { if (hasError) error(errorText.orEmpty()) },
            singleLine = singleLine,
            textStyle = WalletzText.FieldText,
            cursorBrush = SolidColor(WalletzColors.Info),
            keyboardOptions = KeyboardOptions(capitalization = capitalization),
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HigSize.RowMin)
                        .clip(HigShapes.Control)
                        .background(containerColor)
                        .then(
                            if (hasError) Modifier.border(1.dp, WalletzColors.Danger.copy(alpha = 0.55f), HigShapes.Control)
                            else if (isFocused) Modifier.border(1.5.dp, WalletzColors.Info.copy(alpha = 0.65f), HigShapes.Control)
                            else Modifier
                        )
                        .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = WalletzText.FieldText,
                            color = WalletzColors.MonoTextPlaceholder,
                            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
        AnimatedVisibility(
            visible = hasError,
            enter = fadeIn(animationSpec = WalletzMotion.enter(210)) + expandVertically(animationSpec = WalletzMotion.enter(235)),
            exit = fadeOut(animationSpec = WalletzMotion.exit(145)) + shrinkVertically(animationSpec = WalletzMotion.exit(155))
        ) {
            Column {
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = errorText.orEmpty(),
                    style = WalletzText.Caption,
                    color = WalletzColors.Danger
                )
            }
        }
    }
}

@Composable
fun MonoAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = false,
    errorText: String? = null,
    shakeTrigger: Int = 0
) {
    // Kursor dipertahankan di posisi edit (tidak lompat ke akhir) lewat AmountInputState.
    val inputState = remember { AmountInputState(value) }
    val tfv = inputState.textFieldValue(value)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val hasError = !errorText.isNullOrBlank()
    val containerColor by animateColorAsState(
        targetValue = when {
            hasError -> WalletzColors.Danger.copy(alpha = 0.12f)
            isFocused -> WalletzColors.MonoSurface
            else -> WalletzColors.FillSubtle
        },
        animationSpec = WalletzMotion.color(160),
        label = "ios_amount_field_fill"
    )

    val shakeTick = rememberErrorShakeTick(errorText, shakeTrigger)
    Column(modifier = modifier.fillMaxWidth().walletzShake(shakeTick)) {
        BasicTextField(
            value = tfv,
            onValueChange = { incoming ->
                inputState.onInput(incoming, previous = value, allowNegative = allowNegative, onValueChange = onValueChange)
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (hasError) error(errorText.orEmpty()) },
            singleLine = true,
            textStyle = WalletzText.FieldAmount,
            cursorBrush = SolidColor(WalletzColors.Info),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Number
            ),
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HigSize.RowMin)
                        .clip(HigShapes.Control)
                        .background(containerColor)
                        .then(
                            if (hasError) Modifier.border(1.dp, WalletzColors.Danger.copy(alpha = 0.55f), HigShapes.Control)
                            else if (isFocused) Modifier.border(1.5.dp, WalletzColors.Info.copy(alpha = 0.65f), HigShapes.Control)
                            else Modifier
                        )
                        .padding(horizontal = HigSpace.Card, vertical = HigSpace.Base),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_currency_prefix) + " ",
                        style = WalletzText.Amount,
                        color = WalletzColors.MonoTextSecondary
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = WalletzText.Body,
                                color = WalletzColors.MonoTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
        AnimatedVisibility(
            visible = hasError,
            enter = fadeIn(animationSpec = WalletzMotion.enter(210)) + expandVertically(animationSpec = WalletzMotion.enter(235)),
            exit = fadeOut(animationSpec = WalletzMotion.exit(145)) + shrinkVertically(animationSpec = WalletzMotion.exit(155))
        ) {
            Column {
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = errorText.orEmpty(),
                    style = WalletzText.Caption,
                    color = WalletzColors.Danger
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MonoHeroAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    shakeTrigger: Int = 0,
    autoFocus: Boolean = false
) {
    val inputState = remember { AmountInputState(value) }
    val tfv = inputState.textFieldValue(value)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusLineProgress = animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = WalletzMotion.enter(220),
        label = "hero_amount_focus_line"
    )

    val fontScale = LocalDensity.current.fontScale
    val amountSize = HeroAmountLadder.sizeFor(value.length, fontScale)
    val amountStyle = remember(amountSize, value.isEmpty()) {
        WalletzText.HeroAmount.copy(
            fontSize = amountSize,
            color = WalletzColors.TextPrimary,
            textAlign = TextAlign.Start
        )
    }
    val placeholderStyle = remember(amountStyle) {
        amountStyle.copy(color = WalletzColors.MonoTextMuted)
    }
    val prefixShiftPx = with(LocalDensity.current) {
        val gap = amountSize.toPx() - WalletzText.CurrencyPrefix.fontSize.toPx()
        (gap * INTER_BASELINE_BELOW_CENTER).roundToInt().coerceAtLeast(0)
    }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(260)
            try {
                focusRequester.requestFocus()
                keyboard?.show()
            } catch (_: IllegalStateException) {
            }
        }
    }

    val dialContext = LocalContext.current
    val dialHaptics = rememberWalletzHaptics()
    val dialStepPx = with(LocalDensity.current) { 16.dp.toPx() }.coerceAtLeast(8f)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    var isDialScrubbing by remember { mutableStateOf(false) }
    var dialStepLabel by remember { mutableStateOf("+5k") }
    var dialPhasePx by remember { mutableFloatStateOf(0f) }

    val shakeTick = rememberErrorShakeTick(errorText, shakeTrigger)
    Column(modifier = modifier.fillMaxWidth().walletzShake(shakeTick)) {
        BasicTextField(
            value = tfv,
            onValueChange = { incoming ->
                inputState.onInput(incoming, previous = value, allowNegative = false, onValueChange = onValueChange)
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .pointerInput(dialStepPx) {
                    var accumPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDialScrubbing = true
                            accumPx = 0f
                            keyboard?.hide()
                            dialHaptics.selection()
                        },
                        onDragEnd = {
                            isDialScrubbing = false
                            accumPx = 0f
                        },
                        onDragCancel = {
                            isDialScrubbing = false
                            accumPx = 0f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        dialPhasePx = (dialPhasePx + dragAmount) % (dialStepPx * 10f)
                        accumPx += dragAmount
                        val absSpeed = kotlin.math.abs(dragAmount)
                        val stepVal = when {
                            absSpeed >= 26f -> 25_000L
                            absSpeed >= 9f -> 5_000L
                            else -> 1_000L
                        }
                        dialStepLabel = when (stepVal) {
                            25_000L -> "+25k"
                            5_000L -> "+5k"
                            else -> "+1k"
                        }
                        val steps = (accumPx / dialStepPx).toInt()
                        if (steps != 0) {
                            accumPx -= steps * dialStepPx
                            val curAmt = CurrencyUtils.parseAmount(latestValue, allowNegative = false)
                            val rawNext = curAmt + steps.toLong() * stepVal
                            val nextAmt = rawNext.coerceIn(0L, 1_000_000_000L)
                            if (nextAmt != curAmt) {
                                dialHaptics.tick()
                                IosTockSoundEngine.playTock(dialContext)
                                latestOnValueChange(
                                    if (nextAmt <= 0L) "" else CurrencyUtils.formatPlainNumber(nextAmt)
                                )
                            } else if (rawNext < 0L) {
                                dialHaptics.rigid()
                            }
                        }
                    }
                }
                .drawBehind {
                    val baseStrokePx = 1.dp.toPx()
                    drawRect(
                        color = WalletzColors.FillMuted,
                        topLeft = Offset(0f, this.size.height - baseStrokePx),
                        size = Size(this.size.width, baseStrokePx)
                    )
                    val p = if (WalletzMotion.isReduced) (if (isFocused) 1f else 0f) else focusLineProgress.value
                    if (p > 0.001f) {
                        val activeStrokePx = 1.5.dp.toPx()
                        val halfWidth = (this.size.width * 0.5f) * p
                        val centerX = this.size.width * 0.5f
                        drawRect(
                            color = WalletzColors.Info,
                            topLeft = Offset(centerX - halfWidth, this.size.height - activeStrokePx),
                            size = Size(halfWidth * 2f, activeStrokePx)
                        )
                    }
                },
            singleLine = true,
            textStyle = amountStyle,
            cursorBrush = SolidColor(WalletzColors.Info),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = HigSpace.Base),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_currency_prefix),
                        style = WalletzText.CurrencyPrefix,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset { IntOffset(0, prefixShiftPx) }
                    )
                    Spacer(modifier = Modifier.width(HigSpace.Tight))
                    Box(
                        modifier = Modifier.widthIn(min = 24.dp),
                        contentAlignment = if (value.isEmpty()) Alignment.CenterStart else Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = stringResource(R.string.hint_hero_amount),
                                style = placeholderStyle.copy(textAlign = TextAlign.Start),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
        AnimatedVisibility(
            visible = isDialScrubbing,
            enter = fadeIn(WalletzMotion.enter(150)) + expandVertically(WalletzMotion.enter(180)),
            exit = fadeOut(WalletzMotion.exit(120)) + shrinkVertically(WalletzMotion.exit(140))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HigSpace.Tight, bottom = HigSpace.Micro),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(HigShapes.Pill)
                        .background(WalletzColors.FillSubtle)
                        .border(0.5.dp, WalletzColors.Separator, HigShapes.Pill)
                        .padding(horizontal = HigSpace.Base, vertical = 3.dp)
                ) {
                    Text(
                        text = "‹  $dialStepLabel / tick  ›",
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.TextSecondary,
                        maxLines = 1
                    )
                }
                val tickBaseColor = WalletzColors.TextPrimary
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val centerX = w * 0.5f
                    val spacing = 10.dp.toPx()
                    val offsetMod = ((dialPhasePx % spacing) + spacing) % spacing
                    val countHalf = ((w * 0.5f) / spacing).toInt() + 2
                    for (i in -countHalf..countHalf) {
                        val x = centerX + i * spacing + (offsetMod - spacing * 0.5f)
                        if (x < 0f || x > w) continue
                        val distFrac = (kotlin.math.abs(x - centerX) / (w * 0.48f)).coerceIn(0f, 1f)
                        val edgeFade = (1f - distFrac * distFrac).coerceIn(0f, 1f)
                        val isMajor = ((i % 5) == 0)
                        val tickH = if (isMajor) h * 0.52f else h * 0.34f
                        val topY = (h - tickH) * 0.5f
                        drawLine(
                            color = tickBaseColor.copy(alpha = (if (isMajor) 0.52f else 0.28f) * edgeFade),
                            start = Offset(x, topY),
                            end = Offset(x, topY + tickH),
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // Glowing center indicator needle
                    drawLine(
                        color = tickBaseColor.copy(alpha = 0.28f),
                        start = Offset(centerX, 2.dp.toPx()),
                        end = Offset(centerX, h - 2.dp.toPx()),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tickBaseColor,
                        start = Offset(centerX, 2.dp.toPx()),
                        end = Offset(centerX, h - 2.dp.toPx()),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = !errorText.isNullOrBlank(),
            enter = fadeIn(animationSpec = WalletzMotion.enter(210)) + expandVertically(animationSpec = WalletzMotion.enter(235)),
            exit = fadeOut(animationSpec = WalletzMotion.exit(145)) + shrinkVertically(animationSpec = WalletzMotion.exit(155))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(HigSpace.Tight))
                Text(
                    text = errorText.orEmpty(),
                    style = WalletzText.Caption,
                    color = WalletzColors.Danger,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    iconRes: Int,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var shown by remember { mutableStateOf(WalletzMotion.isReduced) }
    LaunchedEffect(Unit) { shown = true }
    val progress = animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = WalletzMotion.enter(260),
        label = "empty_state_in"
    )
    val badgePop = animateFloatAsState(
        targetValue = if (shown) 1f else 0.86f,
        animationSpec = WalletzMotion.pop(),
        label = "empty_state_badge_pop"
    )
    val glideOffsetPx = with(LocalDensity.current) { 8.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = if (WalletzMotion.isReduced) 1f else progress.value
                alpha = (p / 0.65f).coerceIn(0f, 1f)
                val sc = 0.96f + 0.04f * p
                scaleX = sc
                scaleY = sc
                translationY = (1f - p) * glideOffsetPx
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        HigContentCard(
            modifier = Modifier
                .fillMaxWidth(),
            shape = HigShapes.Card,
            contentPadding = PaddingValues(horizontal = HigSpace.Section, vertical = HigSpace.Section)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            val b = if (WalletzMotion.isReduced) 1f else badgePop.value
                            scaleX = b
                            scaleY = b
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(WalletzColors.FillMuted, WalletzColors.FillSubtle)
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = WalletzColors.Separator,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(HigSpace.Base))
                Text(
                    text = title,
                    style = WalletzText.ItemTitleCompact,
                    color = WalletzColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(HigSpace.Micro))
                Text(
                    text = message,
                    style = WalletzText.BodyCompact,
                    color = WalletzColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                if (actionLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.height(HigSpace.Card))
                    Box(
                        modifier = Modifier
                            .heightIn(min = HigSize.ControlVisual)
                            .clip(CircleShape)
                            .background(WalletzColors.Info)
                            .hapticClickable(onClick = onAction)
                            .padding(horizontal = HigSpace.Section, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = actionLabel,
                            style = WalletzText.Button,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

object CategoryPreferences {
    private const val PREFS_NAME = "walletz_category_prefs"
    private const val KEY_PREFIX = "last_category_"
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile
    private var isWarmedUp = false

    fun warmUp(context: android.content.Context) {
        if (isWarmedUp) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(KEY_PREFIX) && v is String) {
                cache[k.removePrefix(KEY_PREFIX)] = v
            }
        }
        isWarmedUp = true
    }

    fun getLastUsedCategory(context: android.content.Context, key: String): String? {
        cache[key]?.let { return it }
        if (isWarmedUp) return null
        val value = context.applicationContext
            .getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_PREFIX + key, null)
        if (value != null) cache[key] = value
        return value
    }

    fun saveLastUsedCategory(context: android.content.Context, key: String, category: String) {
        cache[key] = category
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PREFIX + key, category)
            .apply()
    }

    fun resolveDefaultCategory(
        context: android.content.Context,
        prefKey: String,
        availableCategories: List<String>,
        transactions: List<TransactionEntity>,
        txType: String
    ): String {
        val last = getLastUsedCategory(context, prefKey)
        if (last != null && last in availableCategories) return last
        val counts = transactions
            .asSequence()
            .take(120)
            .filter { it.type == txType && it.category in availableCategories }
            .groupingBy { it.category }
            .eachCount()
        val mostFrequent = counts.maxByOrNull { it.value }?.key
        return mostFrequent ?: availableCategories.first()
    }

    fun orderByFrequency(
        availableCategories: List<String>,
        transactions: List<TransactionEntity>,
        txType: String
    ): List<String> {
        val counts = transactions
            .asSequence()
            .take(120)
            .filter { it.type == txType }
            .groupingBy { it.category }
            .eachCount()
        return availableCategories.sortedWith(
            compareByDescending<String> { counts[it] ?: 0 }
                .thenBy { availableCategories.indexOf(it) }
        )
    }
}

private fun Modifier.bleedHorizontal(padding: Dp): Modifier =
    if (padding <= 0.dp) this else this.layout { measurable, constraints ->
        val padPx = padding.roundToPx()
        val expandedMax = if (constraints.hasBoundedWidth) constraints.maxWidth + padPx * 2 else constraints.maxWidth
        val expandedMin = if (constraints.hasBoundedWidth) constraints.minWidth + padPx * 2 else constraints.minWidth
        val placeable = measurable.measure(
            constraints.copy(minWidth = expandedMin, maxWidth = expandedMax)
        )
        layout((placeable.width - padPx * 2).coerceAtLeast(0), placeable.height) {
            placeable.place(-padPx, 0)
        }
    }

@Composable
fun MonoCategoryChipRow(
    label: String,
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    topCount: Int = 5,
    horizontalBleed: Dp = 0.dp,
    labelForCategory: (String) -> String = { it }
) {
    var showAll by remember { mutableStateOf(false) }
    val topCategories = remember(categories, selectedCategory, topCount) {
        val initial = categories.take(topCount)
        if (selectedCategory in initial || selectedCategory !in categories) {
            initial
        } else {
            (initial.dropLast(1) + selectedCategory).distinct()
        }
    }
    val extraCategories = remember(categories, topCategories) {
        categories.filter { it !in topCategories }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = WalletzText.SectionLabel
        )
        Spacer(modifier = Modifier.height(HigSpace.Tight))
        val hGap = HigSpace.Tight
        val vGap = HigSpace.Micro
        androidx.compose.ui.layout.Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
            topCategories.forEach { cat ->
                CategoryChipPill(
                    category = cat,
                    label = labelForCategory(cat),
                    selected = cat == selectedCategory,
                    onClick = { onSelect(cat) }
                )
            }
            if (extraCategories.isNotEmpty()) {
                val (moreInteraction, moreScale) = rememberPressScale(scaleDown = 0.94f)
                Box(
                    modifier = Modifier
                        .heightIn(min = HigSize.MinTouch)
                        .hapticClickable(
                            interactionSource = moreInteraction,
                            indication = null,
                            haptic = HapticKind.Tick
                        ) { showAll = !showAll },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .graphicsLayer {
                                scaleX = moreScale.value
                                scaleY = moreScale.value
                            }
                            .clip(HigShapes.Pill)
                            .background(
                                if (showAll) WalletzColors.MonoChipSelected else WalletzColors.MonoSurfaceGlow
                            )
                            .border(
                                width = 1.dp,
                                color = if (showAll) WalletzColors.TextPrimary else WalletzColors.MonoBorder,
                                shape = HigShapes.Pill
                            )
                            .padding(horizontal = HigSpace.Base),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
                    ) {
                        Text(
                            text = stringResource(R.string.chip_more),
                            style = if (showAll) WalletzText.ChipSelected else WalletzText.Chip,
                            color = if (showAll) WalletzColors.TextPrimary else WalletzColors.MonoTextSecondary
                        )
                        val moreChevRot by animateFloatAsState(
                            targetValue = if (showAll) 180f else 0f,
                            animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.enter(200),
                            label = "more_cat_chevron"
                        )
                        Icon(
                            painter = painterResource(id = weightedIconRes(R.drawable.ic_chevron_down, if (showAll) FontWeight.SemiBold else FontWeight.Medium)),
                            contentDescription = null,
                            tint = WalletzColors.MonoTextSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { rotationZ = moreChevRot }
                        )
                    }
                }
            }
        }
        ) { measurables, constraints ->
            val hGapPx = hGap.roundToPx()
            val vGapPx = vGap.roundToPx()
            val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val rows = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
            var currentRow = mutableListOf<androidx.compose.ui.layout.Placeable>()
            var currentW = 0
            measurables.forEach { measurable ->
                val p = measurable.measure(childConstraints)
                val nextW = if (currentRow.isEmpty()) p.width else currentW + hGapPx + p.width
                if (currentRow.isNotEmpty() && nextW > maxW) {
                    rows.add(currentRow)
                    currentRow = mutableListOf(p)
                    currentW = p.width
                } else {
                    currentRow.add(p)
                    currentW = nextW
                }
            }
            if (currentRow.isNotEmpty()) rows.add(currentRow)
            val totalH = rows.foldIndexed(0) { idx, acc, row ->
                val rowH = row.maxOfOrNull { it.height } ?: 0
                acc + rowH + if (idx > 0) vGapPx else 0
            }
            val layoutW = if (constraints.hasBoundedWidth) constraints.maxWidth else (rows.maxOfOrNull { r ->
                r.sumOf { it.width } + (r.size - 1).coerceAtLeast(0) * hGapPx
            } ?: 0)
            layout(layoutW, totalH.coerceAtLeast(constraints.minHeight)) {
                var y = 0
                rows.forEach { row ->
                    var x = 0
                    val rowH = row.maxOfOrNull { it.height } ?: 0
                    row.forEach { p ->
                        p.placeRelative(x, y + (rowH - p.height) / 2)
                        x += p.width + hGapPx
                    }
                    y += rowH + vGapPx
                }
            }
        }

        AnimatedVisibility(
            visible = showAll && extraCategories.isNotEmpty(),
            enter = fadeIn(WalletzMotion.enter(180)) + expandVertically(WalletzMotion.enter(210)),
            exit = fadeOut(WalletzMotion.exit(140)) + shrinkVertically(WalletzMotion.exit(155))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HigSpace.Micro)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(HigSpace.Tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                extraCategories.forEach { cat ->
                    CategoryChipPill(
                        category = cat,
                        label = labelForCategory(cat),
                        selected = cat == selectedCategory,
                        onClick = {
                            onSelect(cat)
                            showAll = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChipPill(
    category: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val (interaction, scale) = rememberPressScale(scaleDown = 0.94f)
    val bgColor by animateColorAsState(
        targetValue = if (selected) WalletzColors.ChipSelectedBg else WalletzColors.FillSubtle,
        animationSpec = WalletzMotion.color(),
        label = "cat_chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) WalletzColors.ChipSelectedBorder else WalletzColors.Separator,
        animationSpec = WalletzMotion.color(),
        label = "cat_chip_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) WalletzColors.Info else WalletzColors.MonoTextSecondary,
        animationSpec = WalletzMotion.color(),
        label = "cat_chip_fg"
    )

    Box(
        modifier = Modifier
            .heightIn(min = HigSize.MinTouch)
            .hapticClickable(
                interactionSource = interaction,
                indication = null,
                haptic = HapticKind.Tick,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(HigShapes.Pill)
                .background(bgColor)
                .border(1.dp, borderColor, HigShapes.Pill)
                .padding(horizontal = HigSpace.Base),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
        ) {
            Icon(
                painter = painterResource(id = categoryIconRes(category)),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = if (selected) WalletzText.ChipSelected else WalletzText.Chip,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * iOS-style Keyboard Accessory Bar: muncul halus saat keyboard terbuka di sheet input nominal,
 * menyediakan pintasan cepat (+10k, +50k, 000) dan tombol Selesai tanpa menutup keyboard dulu.
 */
@Composable
fun IosKeyboardAccessoryBar(
    onAddDelta: (Long) -> Unit,
    onAppendTripleZero: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    AnimatedVisibility(
        visible = imeVisible,
        modifier = modifier.fillMaxWidth(),
        enter = fadeIn(WalletzMotion.enter(150)) + expandVertically(WalletzMotion.enter(180)),
        exit = fadeOut(WalletzMotion.exit(110)) + shrinkVertically(WalletzMotion.exit(130))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = HigSpace.Micro)
                .clip(HigShapes.Pill)
                .background(WalletzColors.MonoSurfaceElevated)
                .border(0.75.dp, WalletzColors.Separator, HigShapes.Pill)
                .padding(horizontal = HigSpace.Tight, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HigSpace.Micro)
        ) {
            val shortcuts = listOf(
                "+10k" to { onAddDelta(10_000L) },
                "+50k" to { onAddDelta(50_000L) },
                "000" to onAppendTripleZero
            )
            shortcuts.forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .background(WalletzColors.MonoSurface)
                        .border(0.5.dp, WalletzColors.Separator, CircleShape)
                        .hapticClickable(haptic = HapticKind.Tick, onClick = action)
                        .padding(horizontal = HigSpace.Base, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = WalletzText.NumericCaption,
                        color = WalletzColors.TextPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(CircleShape)
                    .background(WalletzColors.Info)
                    .hapticClickable(haptic = HapticKind.Click, onClick = onDone)
                    .padding(horizontal = HigSpace.Card, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.btn_done),
                    style = WalletzText.ButtonSmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
