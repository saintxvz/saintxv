// GlassApi.kt - the engine-independent part of the glass API: tiers, variants, lens presets, press state,
// tier selection, and the painting (tint, sheen, specular, press highlight, dual rim).
// kyant/GlassKit.kt implements GlassBackdrop, rememberGlassBackdrop, glassSource and GlassSurface on top of this
// file, using Kyant's backdrop library.
package com.walletz.app.ui.hig

import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified as isOffsetSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.luminance

enum class GlassTier {
    /** Blur + saturation + edge refraction (minSdk 33+, always active). */
    Lens,
}

enum class GlassVariant { Regular, Clear }

/** Edge refraction strength. Only used in the Lens tier; elsewhere it is ignored. */
@Immutable
class GlassLens(
    val height: Dp,
    val amount: Dp,
    val chromaticAberration: Boolean = false,
) {
    companion object {
        /** Small controls: icon buttons, pills, tab bar, sheets (T7 tuned). */
        val Default = GlassLens(height = 28.dp, amount = 72.dp, chromaticAberration = false)
        /** Tab thumb, FAB, icon buttons: clean optical refraction without chromatic fringing. */
        val Thumb = GlassLens(height = 32.dp, amount = 96.dp, chromaticAberration = false)
        /** Large or text-heavy glass where distortion would hurt reading. */
        val Subtle = GlassLens(height = 18.dp, amount = 36.dp, chromaticAberration = false)
        /** Tile kecil di Home (Income/Expense): sedikit di atas Subtle supaya refraksi tepi lebih terbaca tanpa mengganggu angka. */
        val Tile = GlassLens(height = 22.dp, amount = 48.dp, chromaticAberration = false)
        /** Hero balance card (G8): slightly stronger edge refraction than Subtle without distorting digits. */
        val Hero = GlassLens(height = 24.dp, amount = 52.dp, chromaticAberration = false)
        /** Dialogs and big hero glass. */
        val Deep = GlassLens(height = 32.dp, amount = 72.dp, chromaticAberration = false)
        val None = GlassLens(height = 0.dp, amount = 0.dp, chromaticAberration = false)
    }
}

/**
 * Pergeseran cahaya dinamis (-1f..1f) yang digerakkan oleh scroll list (T6),
 * atau 0f saat Reduce Motion aktif.
 */
val LocalGlassLightShift = compositionLocalOf { 0f }

/** State-backed lightShift agar perubahan saat scroll hanya me-redraw, tidak merekomposisi GlassSurface. */
val LocalGlassLightShiftState = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

/**
 * Press state for the glass "alive" feel: a soft radial highlight under the finger.
 * Create with [rememberGlassPress] from the same interaction source the clickable uses.
 */
@Stable
class GlassPress internal constructor() {
    internal val progress = Animatable(0f)
    internal var position: Offset by mutableStateOf(Offset.Unspecified)
}

@Composable
fun rememberGlassPress(interactionSource: InteractionSource): GlassPress {
    val press = remember { GlassPress() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    press.position = interaction.pressPosition
                    launch {
                        if (com.walletz.app.ui.compose.WalletzMotion.isReduced) press.progress.snapTo(1f)
                        else press.progress.animateTo(1f, HigMotion.press())
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    launch {
                        if (com.walletz.app.ui.compose.WalletzMotion.isReduced) press.progress.snapTo(0f)
                        else press.progress.animateTo(0f, HigMotion.bouncyPress())
                    }
                }
            }
        }
    }
    return press
}

/** Always returns [GlassTier.Lens] (minSdk 33+, no fallback tiers). */
@Composable
fun rememberGlassTier(): GlassTier {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            Log.d("WalletzGlass", "tier=${GlassTier.Lens} sdk=${Build.VERSION.SDK_INT}")
        }
    }
    return GlassTier.Lens
}

// ---------------------------------------------------------------------------------------------
// Shared painting
// ---------------------------------------------------------------------------------------------

/**
 * T3 (v3) & T4/T6: satu sumber kekuatan rim untuk semua surface. Kontrol memakai `Highlight` library +
 * inner bounce rim (T6); kartu konten (`GlassCardStyle.Lite`) memakai `drawGlassRim` dengan skala [CardScale] <= 1.
 */
/**
 * Resep material Liquid Glass per permukaan (G6):
 * | Surface       | Tint alpha     | Blur          | Lens              | Rim                        |
 * |---------------|----------------|---------------|-------------------|----------------------------|
 * | Balance card  | 0.22 (Regular) | 12.dp         | GlassLens.Subtle  | Full (0.92 / 0.94)         |
 * | Row card      | 0.62 (Lite)    | pre-blur 12dp | None              | CardScale (0.82)           |
 * | Tab bar       | 0.22 (Regular) | 12.dp (Bar)   | GlassLens.Default | Full (0.92 / 0.94)         |
 * | Toolbar       | 0.22 (Regular) | 12.dp         | GlassLens.Default | Full (0.92 / 0.94)         |
 * | FAB           | 0.80 (Primary) | 12.dp         | GlassLens.Thumb   | Full (0.92 / 0.94)         |
 * | Sheet         | 0.68 (Surface) | 12.dp         | GlassLens.Default | Full (0.92 / 0.94)         |
 * | Dialog        | 0.68 (Surface) | 12.dp         | GlassLens.Deep    | Full (0.92 / 0.94)         |
 * | Menu          | 0.68 (Surface) | 12.dp         | GlassLens.Subtle  | Full (0.92 / 0.94)         |
 * | Snackbar      | 0.68 (Surface) | 12.dp         | GlassLens.Subtle  | Full (0.92 / 0.94)         |
 */
internal object GlassRim {
    const val HighLight = 0.92f
    const val LowLight = 0.24f
    const val OuterHairlineLight = 0.08f

    /** Alpha `Highlight` library pada kontrol iOS 26 Light Mode. */
    const val ControlHighlightLight = 0.68f

    val Stroke = 0.6.dp
    val InnerStroke = 0.5.dp
    val InnerInset = 1.25.dp
    val OuterEdgeTint = Color(0xFF000000)
}

internal class GlassPalette(
    val tint: Color,
    val sheenAlpha: Float,
    val rimHigh: Float,
    val rimLow: Float,
    val blur: Dp,
) {
    val sheenBrush: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = sheenAlpha), Color.Transparent),
    )
    private val specAlpha = 0.16f * (sheenAlpha / 0.12f).coerceIn(0.45f, 1.3f)
    val specColors: List<Color> = listOf(Color.White.copy(alpha = specAlpha), Color.Transparent)
    val outerRimStops: Array<Pair<Float, Color>> = arrayOf(
        0f to Color.White.copy(alpha = rimHigh),
        0.24f to Color.White.copy(alpha = rimHigh * 0.45f),
        0.52f to GlassRim.OuterEdgeTint.copy(alpha = GlassRim.OuterHairlineLight),
        0.84f to GlassRim.OuterEdgeTint.copy(alpha = GlassRim.OuterHairlineLight * 0.85f),
        1f to Color.White.copy(alpha = rimLow),
    )
    val innerRimBrush: Brush = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.34f),
        0.55f to Color.White.copy(alpha = 0.10f),
        1f to Color.White.copy(alpha = 0.22f),
    )
}

@Composable
internal fun rememberGlassPalette(tier: GlassTier, variant: GlassVariant, accent: Color): GlassPalette {
    val surface = MaterialTheme.colorScheme.surface
    val frost = MotionLabStore.config.glassFrost
    return remember(tier, variant, accent, surface, frost) {
        val isDark = surface.luminance() < 0.5f
        val tint = when {
            accent.isSpecified -> if (accent.alpha < 0.99f) accent else accent.copy(alpha = 0.90f)
            isDark && variant == GlassVariant.Regular -> Color(0xFF1C1C1E).copy(alpha = MotionLabStore.glassRegularAlphaDark)
            isDark -> Color(0xFF2C2C2E).copy(alpha = MotionLabStore.glassClearAlphaDark)
            variant == GlassVariant.Regular -> Color.White.copy(alpha = MotionLabStore.glassRegularAlphaLight)
            else -> Color.White.copy(alpha = MotionLabStore.glassClearAlphaLight)
        }
        val blur = if (variant == GlassVariant.Regular) MotionLabStore.glassBlurDp else (MotionLabStore.glassBlurDp * 0.45f)
        GlassPalette(
            tint = tint,
            sheenAlpha = if (isDark) (if (variant == GlassVariant.Regular) 0.14f else 0.10f) else (if (variant == GlassVariant.Regular) 0.26f else 0.18f),
            rimHigh = if (isDark) 0.36f else GlassRim.HighLight,
            rimLow = if (isDark) 0.18f else GlassRim.LowLight,
            blur = blur,
        )
    }
}

internal class GlassDrawCache(
    private val shape: Shape,
    private val palette: GlassPalette,
) {
    private var lastSize: Size = Size.Unspecified
    private var lastLayoutDirection: LayoutDirection? = null
    private var lastDensity: Float = -1f

    var outerOutline: Outline? = null
        private set
    var innerOutline: Outline? = null
        private set
    var insetPx: Float = 0f
        private set
    var outerStroke: Stroke = Stroke(width = 1f)
        private set
    var innerStroke: Stroke = Stroke(width = 1f)
        private set
    var specBrush: Brush? = null
        private set
    var pressBrush: Brush? = null
        private set
    private var rimShader: android.graphics.LinearGradient? = null
    private val rimMatrix = android.graphics.Matrix()
    var outerRimBrush: ShaderBrush? = null
        private set

    fun ensureFor(size: Size, layoutDirection: LayoutDirection, density: Density) {
        if (size == lastSize && layoutDirection == lastLayoutDirection && density.density == lastDensity) {
            return
        }
        lastSize = size
        lastLayoutDirection = layoutDirection
        lastDensity = density.density
        with(density) {
            insetPx = GlassRim.InnerInset.toPx()
            outerStroke = Stroke(width = GlassRim.Stroke.toPx())
            innerStroke = Stroke(width = GlassRim.InnerStroke.toPx())
            outerOutline = shape.createOutline(size, layoutDirection, this)
            innerOutline = if (size.width > insetPx * 4f && size.height > insetPx * 4f) {
                shape.createOutline(
                    Size(size.width - insetPx * 2f, size.height - insetPx * 2f),
                    layoutDirection,
                    this,
                )
            } else {
                null
            }
        }
        specBrush = Brush.radialGradient(
            colors = palette.specColors,
            center = Offset(size.width * 0.16f, size.height * 0.16f),
            radius = (size.maxDimension * 0.58f).coerceAtLeast(1f),
        )
        pressBrush = Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.70f),
            0.45f to Color(0xFF007AFF).copy(alpha = 0.10f),
            1f to Color.Transparent,
            center = Offset.Zero,
            radius = (size.minDimension * 1.75f).coerceAtLeast(1f),
        )
        val shader = android.graphics.LinearGradient(
            0f,
            0f,
            size.width.coerceAtLeast(1f),
            size.height.coerceAtLeast(1f),
            IntArray(palette.outerRimStops.size) { palette.outerRimStops[it].second.toArgb() },
            FloatArray(palette.outerRimStops.size) { palette.outerRimStops[it].first },
            android.graphics.Shader.TileMode.CLAMP,
        )
        rimShader = shader
        outerRimBrush = object : ShaderBrush() {
            override fun createShader(size: Size): Shader = shader
        }
    }

    fun updateRimShift(shiftPx: Float) {
        if (shiftPx == 0f) {
            rimMatrix.reset()
        } else {
            rimMatrix.setTranslate(shiftPx, 0f)
        }
        rimShader?.setLocalMatrix(rimMatrix)
    }
}

/** Tint wash, top sheen, T6 specular blob, and radial press highlight (T8). Draw before content. */
internal fun DrawScope.drawGlassBody(
    palette: GlassPalette,
    press: GlassPress?,
    lightShift: Float = 0f,
    cache: GlassDrawCache,
) {
    if (size.width <= 0f || size.height <= 0f) return
    cache.ensureFor(size, layoutDirection, this)
    drawRect(palette.tint)
    drawRect(palette.sheenBrush)
    // T6: Specular highlight blob di sudut kiri-atas, bergeser halus mengikuti scroll / posisi tekan.
    val specBrush = cache.specBrush
    val shiftX = (lightShift.coerceIn(-1f, 1f) * 0.12f)
    val pressProgress = press?.progress?.value ?: 0f
    val pressPos = press?.position ?: Offset.Unspecified
    if (specBrush != null) {
        if (pressProgress > 0.01f && pressPos.isOffsetSpecified) {
            val dx = size.width * shiftX + (pressPos.x - size.width * 0.16f) * 0.45f * pressProgress
            val dy = (pressPos.y - size.height * 0.16f) * 0.45f * pressProgress
            translate(left = dx, top = dy) {
                drawRect(brush = specBrush, topLeft = Offset(-dx, -dy), size = size)
            }
        } else if (lightShift == 0f) {
            drawRect(specBrush)
        } else {
            val dx = size.width * ((0.16f + shiftX).coerceIn(0.04f, 0.40f) - 0.16f)
            translate(left = dx, top = 0f) {
                drawRect(brush = specBrush, topLeft = Offset(-dx, 0f), size = size)
            }
        }
    }
    val pressBrush = cache.pressBrush
    if (pressBrush != null && press != null && pressProgress > 0f && pressPos.isOffsetSpecified) {
        translate(left = pressPos.x, top = pressPos.y) {
            drawRect(
                brush = pressBrush,
                topLeft = Offset(-pressPos.x, -pressPos.y),
                size = size,
                alpha = pressProgress,
            )
        }
    }
}

/**
 * T6 Dual rim: stroke luar terang (kiri-atas) + stroke dalam inset ±1.5dp dengan arah gradien dibalik
 * (bounce light dari kanan-bawah) agar tepi kaca terasa memiliki ketebalan.
 */
internal fun DrawScope.drawGlassRim(
    palette: GlassPalette,
    lightShift: Float = 0f,
    cache: GlassDrawCache,
    drawOuter: Boolean = true,
) {
    if (size.width <= 0f || size.height <= 0f) return
    cache.ensureFor(size, layoutDirection, this)
    if (drawOuter) {
        val outerOutline = cache.outerOutline
        val outerRimBrush = cache.outerRimBrush
        if (outerOutline != null && outerRimBrush != null) {
            val shiftPx = if (lightShift == 0f) 0f else size.width * 0.12f * lightShift.coerceIn(-1f, 1f)
            cache.updateRimShift(shiftPx)
            drawOutline(
                outline = outerOutline,
                brush = outerRimBrush,
                style = cache.outerStroke,
            )
        }
    }
    val innerOutline = cache.innerOutline
    if (innerOutline != null) {
        inset(cache.insetPx) {
            drawOutline(
                outline = innerOutline,
                brush = palette.innerRimBrush,
                style = cache.innerStroke,
            )
        }
    }
}

