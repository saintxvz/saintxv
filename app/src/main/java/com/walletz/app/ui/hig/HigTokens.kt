// HigTokens.kt - spacing, sizes, radii, shapes, type ramp, springs.
package com.walletz.app.ui.hig

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletz.app.ui.theme.WalletzFonts

/** 4/8 pt grid. Use these instead of raw literals. */
object HigSpace {
    val Micro = 4.dp
    val Tight = 8.dp
    val Base = 12.dp
    val Card = 16.dp
    val Screen = 16.dp
    val Section = 24.dp
    val Hero = 32.dp
}

object HigSize {
    /** Android minimum touch target. */
    val MinTouch = 48.dp
    /** Apple's 44pt visual control size. */
    val ControlVisual = 44.dp
    val NavBar = 44.dp
    val TabBar = 64.dp
    val RowMin = 52.dp
    val RowIcon = 32.dp
    /** Card (16) + icon (32) + Base (12): divider indent when a row has a leading icon. */
    val RowTextStartWithIcon = 60.dp
    val Button = 50.dp
    val GrabberWidth = 36.dp
    val GrabberHeight = 5.dp
}

/** House approximations of iOS 26 radii (larger than classic iOS). */
object HigRadius {
    val Small = 8.dp
    val Control = 12.dp
    val BackCard = 18.dp
    val Group = 24.dp
    val Card = 20.dp
    val Sheet = 38.dp
    val MinInner = 6.dp
}

/**
 * Continuous-corner (squircle) [CornerBasedShape] approximating Apple's G2 corner curve
 * while remaining a [CornerBasedShape] so [GlassSurface] edge refraction stays active.
 */
class SquircleShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    constructor(radius: Dp) : this(
        CornerSize(radius),
        CornerSize(radius),
        CornerSize(radius),
        CornerSize(radius),
    )

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val w = size.width
        val h = size.height
        val tl = (if (layoutDirection == LayoutDirection.Ltr) topStart else topEnd).coerceAtMost(minOf(w, h) / 2f)
        val tr = (if (layoutDirection == LayoutDirection.Ltr) topEnd else topStart).coerceAtMost(minOf(w, h) / 2f)
        val br = (if (layoutDirection == LayoutDirection.Ltr) bottomEnd else bottomStart).coerceAtMost(minOf(w, h) / 2f)
        val bl = (if (layoutDirection == LayoutDirection.Ltr) bottomStart else bottomEnd).coerceAtMost(minOf(w, h) / 2f)

        // Smoothness factor extends the curve lead-in beyond radius and pulls control points closer to corners.
        val s = 1.28f
        val k = 0.22f
        val path = Path().apply {
            val tlExt = (tl * s).coerceAtMost(w / 2f)
            val trExt = (tr * s).coerceAtMost(w / 2f)
            val brExt = (br * s).coerceAtMost(w / 2f)
            val blExt = (bl * s).coerceAtMost(w / 2f)
            val tlExtY = (tl * s).coerceAtMost(h / 2f)
            val trExtY = (tr * s).coerceAtMost(h / 2f)
            val brExtY = (br * s).coerceAtMost(h / 2f)
            val blExtY = (bl * s).coerceAtMost(h / 2f)

            moveTo(tlExt, 0f)
            lineTo(w - trExt, 0f)
            if (tr > 0f) {
                cubicTo(w - tr * k, 0f, w, tr * k, w, trExtY)
            }
            lineTo(w, h - brExtY)
            if (br > 0f) {
                cubicTo(w, h - br * k, w - br * k, h, w - brExt, h)
            }
            lineTo(blExt, h)
            if (bl > 0f) {
                cubicTo(bl * k, h, 0f, h - bl * k, 0f, h - blExtY)
            }
            lineTo(0f, tlExtY)
            if (tl > 0f) {
                cubicTo(0f, tl * k, tl * k, 0f, tlExt, 0f)
            }
            close()
        }
        return Outline.Generic(path)
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = SquircleShape(topStart, topEnd, bottomEnd, bottomStart)
}

object HigShapes {
    val Small = SquircleShape(HigRadius.Small)
    val Control = SquircleShape(HigRadius.Control)
    val Card = SquircleShape(HigRadius.Card)
    val Group = SquircleShape(HigRadius.Group)
    val Sheet = SquircleShape(HigRadius.Sheet)
    val Pill = CircleShape
}

object HigBlur {
    val Bar = 5.dp        // tab bar + FAB, satu nilai agar keduanya sama
    val ThumbIdle = 0.5.dp   // thumb lebih jernih dari bar induknya
    val ThumbDrag = 0.dp
}

/** Inner radius = outer radius - container padding, never below [HigRadius.MinInner]. */
fun concentricRadius(outerRadius: Dp, containerPadding: Dp): Dp =
    (outerRadius - containerPadding).coerceAtLeast(HigRadius.MinInner)

/**
 * T11.1, T11.4, T11.5: Sumber ramp tipografi tunggal (11 / 12 / 13 / 15 / 17 / 20 / 22 / 28 / 34 sp).
 */
object HigType {
    @Suppress("DEPRECATION")
    private val Base = TextStyle(
        fontFamily = WalletzFonts.SfProDisplay,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )

    val LargeTitle = Base.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.40).sp)
    val Title1 = Base.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.36).sp)
    val Title2 = Base.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.26).sp)
    val Title3 = Base.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.45).sp)
    private val BaseText = Base.copy(fontFamily = WalletzFonts.SfProText)

    val Headline = BaseText.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.41).sp)
    val Body = BaseText.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.41).sp)
    val Subheadline = BaseText.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.24).sp)
    val Callout = BaseText.copy(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.32).sp)
    val Footnote = BaseText.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.08).sp)
    val Caption1 = BaseText.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
    val Caption2 = BaseText.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.06.sp)
}

/** Tabular figures so digits keep equal width. Ignored silently if the font lacks the "tnum" feature. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Drop SF-specific tracking when the app font is not SF-like. */
fun TextStyle.noTracking(): TextStyle = copy(letterSpacing = 0.sp)

/**
 * Spring presets. Damping ~ (1 - bounce); stiffness ~ (2*pi / duration)^2.
 * Only press() and smooth() are critically damped; snappy() and liquid() overshoot slightly on purpose.
 */
object HigMotion {
    fun <T> press(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = (MotionLabStore.liquidStiffness * 1.15f).coerceIn(320f, 760f)
    )
    fun <T> bouncyPress(): SpringSpec<T> = spring(
        dampingRatio = MotionLabStore.bouncyDamping,
        stiffness = MotionLabStore.liquidStiffness
    )
    fun <T> smooth(): SpringSpec<T> = spring(
        dampingRatio = 0.96f,
        stiffness = MotionLabStore.smoothStiffness
    )
    fun <T> snappy(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = (MotionLabStore.liquidStiffness * 1.15f).coerceIn(300f, 700f)
    )
    fun <T> liquid(): SpringSpec<T> = spring(
        dampingRatio = MotionLabStore.liquidDamping,
        stiffness = MotionLabStore.liquidStiffness
    )
}
