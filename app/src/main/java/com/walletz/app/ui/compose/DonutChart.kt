package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import com.walletz.app.ui.hig.HigMotion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.util.CategoryStat
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.CurrencyUtils
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Enam warna dengan luminansi mirip dan saturasi sedang, supaya kategori tetap terbedakan di
 * latar OLED (palet abu lama: slot 5 dan 6 hampir menyatu dengan hitam). Urutan mengikuti
 * peringkat kategori, jadi kategori terbesar selalu biru.
 */
val DONUT_PALETTE: List<Color> get() = WalletzColors.ChartPalette

fun donutColorForIndex(index: Int): Color {
    return DONUT_PALETTE[index % DONUT_PALETTE.size]
}

@Composable
fun DonutChart(
    stats: List<CategoryStat>,
    totalLabel: String,
    subtitleLabel: String,
    selectedIndex: Int,
    onSliceSelected: (Int) -> Unit,
    contentDesc: String,
    modifier: Modifier = Modifier,
    chartSize: Dp = 210.dp,
    hideAmounts: Boolean = false
) {
    // Donat kecil (kartu Home): lubang tengahnya hanya ~70dp, jadi isi tengah dibuat ringkas (persen + nama
    // kategori) dan tidak memakai nominal Rupiah penuh yang dulu terpotong menjadi "Rp •...".
    val compact = chartSize < 160.dp
    val haptics = rememberWalletzHaptics()
    val sweepAnim = remember { Animatable(0f) }
    val hasSelection = selectedIndex in stats.indices

    val selectionProgress by animateFloatAsState(
        targetValue = if (hasSelection) 1f else 0f,
        animationSpec = WalletzMotion.pop(),
        label = "slice_expand"
    )

    val dimmedAlpha by animateFloatAsState(
        targetValue = if (hasSelection) 0.34f else 1f,
        animationSpec = WalletzMotion.color(),
        label = "slice_dim_alpha"
    )

    // Sweep hanya diputar saat data PERTAMA kali muncul. Perubahan data berikutnya di-morph
    // (lihat bawah), bukan di-reset ke nol, jadi chart tidak berkedip tiap ada transaksi baru.
    val hasData = stats.isNotEmpty()
    LaunchedEffect(hasData) {
        if (hasData) {
            sweepAnim.snapTo(0f)
            sweepAnim.animateTo(
                targetValue = 1f,
                animationSpec = WalletzMotion.flow(700)
            )
        } else {
            sweepAnim.snapTo(0f)
        }
    }

    val totalAmount = remember(stats) { stats.sumOf { it.totalAmount } }

    // Morph sudut tiap slice saat data berubah (ukuran list sama): dari sapuan lama ke baru.
    val targetRaw = remember(stats, totalAmount) {
        if (totalAmount <= 0L) emptyList()
        else stats.map { (it.totalAmount.toFloat() / totalAmount.toFloat()) * 360f }
    }
    val morph = remember { Animatable(1f) }
    var fromRaw by remember { mutableStateOf(targetRaw) }
    var toRaw by remember { mutableStateOf(targetRaw) }
    LaunchedEffect(targetRaw) {
        if (targetRaw == toRaw) return@LaunchedEffect
        val m = morph.value
        fromRaw = if (fromRaw.size == toRaw.size) {
            List(toRaw.size) { i -> fromRaw[i] + (toRaw[i] - fromRaw[i]) * m }
        } else {
            toRaw
        }
        toRaw = targetRaw
        morph.snapTo(0f)
        morph.animateTo(1f, if (WalletzMotion.isReduced) snap() else HigMotion.smooth())
    }
    val sliceRanges = remember(stats, totalAmount) {
        if (stats.isEmpty() || totalAmount <= 0L) emptyList()
        else {
            var acc = 0f
            stats.map { stat ->
                val raw = (stat.totalAmount.toFloat() / totalAmount.toFloat()) * 360f
                val pair = acc to (acc + raw)
                acc += raw
                pair
            }
        }
    }

    val activeStat = stats.getOrNull(selectedIndex)
    val primaryText = when {
        activeStat == null -> totalLabel
        compact || hideAmounts -> "${activeStat.percentage}%"
        else -> CurrencyUtils.formatRupiah(activeStat.totalAmount)
    }
    val secondaryText = when {
        activeStat == null -> subtitleLabel
        compact -> CategoryCatalog.displayCategoryShort(activeStat.category, DateSyncUtils.activeIsIndonesian)
        hideAmounts -> CategoryCatalog.displayCategory(activeStat.category, DateSyncUtils.activeIsIndonesian)
        else -> "${CategoryCatalog.displayCategory(activeStat.category, DateSyncUtils.activeIsIndonesian)} (${activeStat.percentage}%)"
    }

    Box(
        modifier = modifier
            .size(chartSize)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sliceRanges, selectedIndex) {
                    val tolerancePx = 3.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val hit = donutHit(
                            pos = down.position,
                            w = size.width.toFloat(),
                            h = size.height.toFloat(),
                            ranges = sliceRanges,
                            hasSelection = selectedIndex != -1,
                            tolerancePx = tolerancePx
                        )
                        // Sentuhan di luar cincin tidak dikonsumsi: kartu induk yang menanganinya (buka Statistik).
                        // Sentuhan di cincin dikonsumsi sejak awal supaya kartu induk tidak menyalakan efek press
                        // glass lalu membatalkannya (itu yang terasa janggal).
                        if (hit == DONUT_HIT_NONE) return@awaitEachGesture
                        down.consume()
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        up.consume()
                        haptics.tick()
                        onSliceSelected(if (hit == DONUT_HIT_CLEAR || hit == selectedIndex) -1 else hit)
                    }
                }
                .drawWithCache {
                    val diameter = min(size.width, size.height)
                    if (diameter <= 0f) return@drawWithCache onDrawBehind { }
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val center = Offset(cx, cy)

                    // Cincin lebih ramping agar proporsional di modal sheet
                    val strokeWidth = diameter * 0.112f
                    val radius = (diameter / 2f) - (strokeWidth * 0.78f)
                    val topLeft = Offset(cx - radius, cy - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)

                    val innerWellRadius = (radius - (strokeWidth * 0.5f) - 5.dp.toPx()).coerceAtLeast(0f)
                    val innerWellBrush = if (innerWellRadius > 0f) {
                        Brush.verticalGradient(
                            colors = listOf(
                                WalletzColors.FillSubtle.copy(alpha = 0.60f),
                                WalletzColors.FillSubtle.copy(alpha = 0.25f)
                            ),
                            startY = cy - innerWellRadius,
                            endY = cy + innerWellRadius
                        )
                    } else {
                        null
                    }
                    val innerWellRimBrush = if (innerWellRadius > 0f) {
                        Brush.verticalGradient(
                            colors = listOf(
                                WalletzColors.Separator,
                                WalletzColors.FillSubtle
                            ),
                            startY = cy - innerWellRadius,
                            endY = cy + innerWellRadius
                        )
                    } else {
                        null
                    }
                    val innerWellRimStroke = Stroke(width = 1.dp.toPx())
                    val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    val rimBrush = Brush.verticalGradient(
                        colors = listOf(
                            WalletzColors.FillMuted,
                            Color.White.copy(alpha = 0.04f)
                        ),
                        startY = cy - radius - strokeWidth * 0.5f,
                        endY = cy + radius + strokeWidth * 0.5f
                    )
                    val rimStroke = Stroke(width = 0.9.dp.toPx())
                    // glass:ok data chart canvas segment sheen
                    val sheenBrush = Brush.verticalGradient(
                        colors = listOf(
                            WalletzColors.FillMuted,
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        startY = cy - radius - strokeWidth * 0.5f,
                        endY = cy + radius + strokeWidth * 0.5f
                    )
                    val haloPadPx = 6.dp.toPx()
                    val outerHighlightOffsetPx = 0.6.dp.toPx()
                    val innerBevelOffsetPx = 0.5.dp.toPx()
                    val outerHighlightStroke = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Butt)
                    val innerBevelStroke = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Butt)

                    onDrawBehind {
                        // 1. Lensa kaca frosted di bagian tengah donat
                        if (innerWellRadius > 0f && innerWellBrush != null && innerWellRimBrush != null) {
                            // glass:ok data chart canvas inner well
                            drawCircle(
                                brush = innerWellBrush,
                                radius = innerWellRadius,
                                center = center
                            )
                            drawCircle(
                                brush = innerWellRimBrush,
                                radius = innerWellRadius,
                                center = center,
                                style = innerWellRimStroke
                            )
                        }

                        // 2. Track kaca transparan + specular rim luar & dalam
                        // glass:ok data chart canvas track
                        drawArc(
                            color = WalletzColors.FillSubtle,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                        drawCircle(
                            brush = rimBrush,
                            radius = radius + strokeWidth * 0.5f,
                            center = center,
                            style = rimStroke
                        )
                        drawCircle(
                            brush = rimBrush,
                            radius = radius - strokeWidth * 0.5f,
                            center = center,
                            style = rimStroke
                        )

                        // 3. Segmen donat bergaya tinted glass dengan specular top-sheen & edge highlight
                        if (stats.isNotEmpty() && totalAmount > 0L) {
                            val gapDegrees = if (stats.size > 1) 2.2f else 0f
                            val maxSweep = 360f * sweepAnim.value
                            var accSweep = 0f

                            val f = fromRaw
                            val t = toRaw
                            val m = morph.value
                            val canMorph = f.size == stats.size && t.size == stats.size

                            stats.forEachIndexed { index, stat ->
                                val rawSweep = if (canMorph) {
                                    f[index] + (t[index] - f[index]) * m
                                } else {
                                    (stat.totalAmount.toFloat() / totalAmount.toFloat()) * 360f
                                }
                                if (accSweep < maxSweep) {
                                    val visibleRaw = (maxSweep - accSweep).coerceAtMost(rawSweep)
                                    val isSelected = index == selectedIndex
                                    val expand = if (isSelected) 1f + (0.22f * selectionProgress) else 1f
                                    val activeStroke = strokeWidth * expand
                                    val activeStrokeStyle = if (expand == 1f) trackStroke else Stroke(width = activeStroke, cap = StrokeCap.Butt)
                                    val alphaFactor = if (!hasSelection || isSelected) 1f else dimmedAlpha
                                    val baseColor = WalletzColors.categoryColor(stat.category)
                                    val startAngle = -90f + accSweep + (gapDegrees / 2f)
                                    val drawSweep = (visibleRaw - gapDegrees).coerceAtLeast(1.2f)

                                    // Soft outer halo saat slice dipilih
                                    if (isSelected && selectionProgress > 0.01f) {
                                        drawArc(
                                            color = baseColor.copy(alpha = 0.20f * selectionProgress),
                                            startAngle = startAngle,
                                            sweepAngle = drawSweep,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = activeStroke + haloPadPx * selectionProgress, cap = StrokeCap.Butt)
                                        )
                                    }

                                    // Badan segmen kaca semi-transparan
                                    drawArc(
                                        color = baseColor.copy(alpha = 0.84f * alphaFactor),
                                        startAngle = startAngle,
                                        sweepAngle = drawSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = activeStrokeStyle
                                    )

                                    // Kilau cahaya vertikal khas permukaan kaca
                                    if (alphaFactor > 0.4f) {
                                        drawArc(
                                            brush = sheenBrush,
                                            startAngle = startAngle,
                                            sweepAngle = drawSweep,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = activeStrokeStyle
                                        )
                                    }

                                    // Garis specular luar & bevel dalam di sepanjang segmen
                                    val outerHighlightRadius = radius + (activeStroke * 0.5f) - outerHighlightOffsetPx
                                    val innerBevelRadius = radius - (activeStroke * 0.5f) + innerBevelOffsetPx
                                    drawArc(
                                        color = Color.White.copy(
                                            alpha = (if (isSelected) 0.72f else 0.48f) * alphaFactor
                                        ),
                                        startAngle = startAngle,
                                        sweepAngle = drawSweep,
                                        useCenter = false,
                                        topLeft = Offset(cx - outerHighlightRadius, cy - outerHighlightRadius),
                                        size = Size(outerHighlightRadius * 2f, outerHighlightRadius * 2f),
                                        style = outerHighlightStroke
                                    )
                                    drawArc(
                                        color = Color.Black.copy(alpha = 0.08f * alphaFactor),
                                        startAngle = startAngle,
                                        sweepAngle = drawSweep,
                                        useCenter = false,
                                        topLeft = Offset(cx - innerBevelRadius, cy - innerBevelRadius),
                                        size = Size(innerBevelRadius * 2f, innerBevelRadius * 2f),
                                        style = innerBevelStroke
                                    )
                                }
                                accSweep += rawSweep
                            }
                        }
                    }
                }
        )

        AnimatedContent(
            targetState = primaryText to secondaryText,
            transitionSpec = {
                (fadeIn(animationSpec = WalletzMotion.enter(210)) + scaleIn(initialScale = 0.92f, animationSpec = WalletzMotion.enter(210)))
                    .togetherWith(fadeOut(animationSpec = WalletzMotion.exit(135)) + scaleOut(targetScale = 0.92f, animationSpec = WalletzMotion.exit(135)))
            },
            label = "donut_center_readout",
            modifier = if (compact) {
                Modifier.widthIn(max = chartSize * 0.713f - 12.dp)
            } else {
                Modifier.padding(horizontal = HigSpace.Hero)
            }
        ) { (targetPrimary, targetSecondary) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = targetPrimary,
                    style = if (compact) WalletzText.Title else WalletzText.AmountLarge,
                    color = WalletzColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (targetSecondary.isNotEmpty()) {
                    Text(
                        text = targetSecondary,
                        style = if (compact) {
                            HigType.Caption2.copy(color = WalletzColors.MonoTextSecondary)
                        } else {
                            WalletzText.Caption
                        },
                        color = WalletzColors.MonoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private const val DONUT_HIT_NONE = -1
private const val DONUT_HIT_CLEAR = -2

/**
 * Hit-test donat: indeks slice (>= 0) bila menyentuh cincin, [DONUT_HIT_CLEAR] bila menyentuh lubang tengah
 * saat ada slice terpilih, selain itu [DONUT_HIT_NONE]. Area sentuh = cincin + toleransi kecil (dulu terlalu
 * lebar sampai menutup lubang tengah dan tepi luar).
 */
private fun donutHit(
    pos: Offset,
    w: Float,
    h: Float,
    ranges: List<Pair<Float, Float>>,
    hasSelection: Boolean,
    tolerancePx: Float
): Int {
    if (ranges.isEmpty()) return DONUT_HIT_NONE
    val diameter = min(w, h)
    val strokeWidth = diameter * 0.112f
    val radius = (diameter / 2f) - (strokeWidth * 0.78f)
    val dx = pos.x - w / 2f
    val dy = pos.y - h / 2f
    val dist = hypot(dx, dy)
    val inner = radius - strokeWidth * 0.5f - tolerancePx
    val outer = radius + strokeWidth * 0.5f * 1.22f + tolerancePx
    return when {
        dist in inner..outer -> {
            var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
            if (deg < 0f) deg += 360f
            val idx = ranges.indexOfFirst { (s, e) -> deg >= s && deg < e }
            if (idx >= 0) idx else DONUT_HIT_NONE
        }
        dist < inner && hasSelection -> DONUT_HIT_CLEAR
        else -> DONUT_HIT_NONE
    }
}
