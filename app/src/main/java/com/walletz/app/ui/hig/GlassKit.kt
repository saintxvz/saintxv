// kyant/GlassKit.kt - the glass engine: Kyant's backdrop library (Apache-2.0).
// Gradle: implementation("io.github.kyant0:backdrop:2.0.1")
// HigComponents/HigControls/HigSurfaces build on the GlassBackdrop / GlassSurface API declared here.
package com.walletz.app.ui.hig

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.min

/**
 * Holds the library's [LayerBackdrop] and the active tier.
 * Create with [rememberGlassBackdrop], put [glassSource] on the content node,
 * and draw [GlassSurface]s as siblings ABOVE it (never inside it).
 */
@Stable
class GlassBackdrop internal constructor(
    internal val layer: LayerBackdrop,
    initialTier: GlassTier,
) {
    var tier: GlassTier by mutableStateOf(initialTier)
        internal set

    internal val sourceLayer: GraphicsLayer get() = layer.graphicsLayer
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberLayerBackdrop()
    val tier = rememberGlassTier()
    val backdrop = remember(layer) { GlassBackdrop(layer, tier) }
    SideEffect { backdrop.tier = tier }
    return backdrop
}

/** Put on the node that contains the scrolling content. Glass surfaces must be siblings above it. */
fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier =
    this.layerBackdrop(backdrop.layer)

/**
 * A glass surface drawn by the library: vibrancy -> blur -> lens (the order matters), plus Light Mode highlight and shadow.
 * [accent] makes it a tinted/prominent glass (use for the one primary action only).
 * [lens] only matters in the Lens tier and only for corner-based shapes.
 */
@Composable
fun GlassSurface(
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    variant: GlassVariant = GlassVariant.Clear,
    accent: Color = Color.Unspecified,
    lens: GlassLens = GlassLens.Default,
    press: GlassPress? = null,
    blurOverride: Dp? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val tier = backdrop.tier
    val palette = rememberGlassPalette(tier, variant, accent)
    val drawCache = remember(shape, palette) { GlassDrawCache(shape, palette) }
    val lightShiftState = LocalGlassLightShiftState.current
    val source: Backdrop = backdrop.layer
    val canRefract = shape is CornerBasedShape &&
        lens.height.value > 0f &&
        lens.amount.value > 0f

    val elevationShadow = remember(variant) {
        if (variant == GlassVariant.Regular) {
            Shadow(
                radius = 16.dp,
                offset = DpOffset(0.dp, 6.dp),
                color = Color.Black.copy(alpha = 0.08f),
            )
        } else {
            Shadow(
                radius = 12.dp,
                offset = DpOffset(0.dp, 4.dp),
                color = Color.Black.copy(alpha = 0.06f),
            )
        }
    }

    Box(
        modifier = modifier
            .drawBackdrop(
                backdrop = source,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur((blurOverride ?: palette.blur).toPx())
                    if (canRefract) {
                        val s = size
                        val height = if (s.isSpecified) min(lens.height.toPx(), s.minDimension * 0.5f) else lens.height.toPx()
                        lens(
                            refractionHeight = height,
                            refractionAmount = lens.amount.toPx(),
                            depthEffect = true,
                            chromaticAberration = lens.chromaticAberration,
                        )
                    }
                },
                highlight = { Highlight.Default.copy(alpha = GlassRim.ControlHighlightLight) },
                shadow = { elevationShadow },
                onDrawSurface = { drawGlassBody(palette, press, lightShiftState.value, drawCache) },
                onDrawFront = { drawGlassRim(palette, lightShiftState.value, drawCache, drawOuter = true) },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}
