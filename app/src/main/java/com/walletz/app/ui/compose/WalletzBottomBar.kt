package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.LocalOverscrollFactory

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.walletz.app.ui.hig.SquircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import com.walletz.app.ui.hig.LocalGlassLightShiftState
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.WalletzUiState
import com.walletz.app.ui.WalletzViewModel
import com.walletz.app.ui.hig.HigMotion
import com.walletz.app.ui.hig.HigSize
import androidx.compose.runtime.CompositionLocalProvider
import com.walletz.app.ui.hig.GlassBackdrop
import com.walletz.app.ui.hig.GlassSheet
import com.walletz.app.ui.hig.LocalSheetPresentation
import com.walletz.app.ui.hig.SheetPresentationState
import com.walletz.app.ui.hig.GlassSnackbar
import com.walletz.app.ui.hig.GlassActionGroup
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigFloatingTabBar
import com.walletz.app.ui.hig.LocalFabMorphAnchor
import com.walletz.app.ui.hig.MorphAnchorState
import com.walletz.app.ui.hig.HigTab
import com.walletz.app.ui.hig.glassSource
import com.walletz.app.ui.hig.rememberCollapseProgress
import com.walletz.app.ui.hig.rememberGlassBackdrop
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.hig.HigRadius
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.theme.WalletzText
import com.walletz.app.util.CsvBackupUtils
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.dayStartMillis
import com.walletz.app.util.DocxReportGenerator
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import com.walletz.app.data.MerchantMemoryStore
import androidx.compose.runtime.collectAsState
import android.app.Activity
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Rect
import com.walletz.app.ui.hig.GlassDialog
import com.walletz.app.notification.PendingDraftStore
import com.walletz.app.ui.theme.ThemePreferenceStore
import com.walletz.app.ui.hig.BalanceTapAction
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.ui.hig.ShakeAction
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontWeight
import com.walletz.app.ui.hig.GlassLens
import com.walletz.app.ui.hig.GlassSurface
import com.walletz.app.ui.hig.GlassVariant

@Composable
internal fun WalletzBottomBarArea(
    backdrop: GlassBackdrop,
    pagerState: PagerState,
    isTabBarMinimized: Boolean,
    fabHolder: CoordsHolder,
    onQuickAdd: () -> Unit,
    onPitStopSelect: (String) -> Unit = {},
    onTabSelected: (Int) -> Unit,
    onReselectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var tabScrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val islandSize by animateDpAsState(
        targetValue = if (isTabBarMinimized) 52.dp else 58.dp,
        animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.size(),
        label = "floating_plus_island_size"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = HigSpace.Card, vertical = HigSpace.Tight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HigSpace.Base)
    ) {
        HigFloatingTabBar(
            backdrop = backdrop,
            tabs = listOf(
                HigTab(
                    label = stringResource(R.string.tab_home),
                    icon = {
                        Icon(
                            painter = painterResource(
                                id = if (pagerState.targetPage == 0) R.drawable.ic_cat_home_filled else R.drawable.ic_cat_home
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                ),
                HigTab(
                    label = stringResource(R.string.tab_transactions),
                    icon = {
                        Icon(
                            painter = painterResource(
                                id = if (pagerState.targetPage == 1) R.drawable.ic_receipt_filled else R.drawable.ic_receipt
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                ),
                HigTab(
                    label = stringResource(R.string.tab_needs),
                    icon = {
                        Icon(
                            painter = painterResource(
                                id = if (pagerState.targetPage == 2) R.drawable.ic_tab_needs_filled else R.drawable.ic_tab_needs
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                )
            ),
            selectedIndex = pagerState.targetPage,
            onSelect = { idx ->
                if (idx == pagerState.currentPage) {
                    onReselectTab(idx)
                } else {
                    onTabSelected(idx)
                    tabScrollJob?.cancel()
                    tabScrollJob = scope.launch {
                        if (WalletzMotion.isReduced) pagerState.scrollToPage(page = idx) else pagerState.animateScrollToPage(page = idx, animationSpec = WalletzMotion.glide())
                    }
                }
            },
            applyInsets = false,
            minimized = isTabBarMinimized,
            pagerProgress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            modifier = Modifier.weight(1f)
        )
        val plusCd = stringResource(
            if (pagerState.targetPage == 2) R.string.btn_add_need else R.string.btn_add_transaction
        )
        val fabContext = LocalContext.current
        val fabHaptics = rememberWalletzHaptics()
        val fabDensity = LocalDensity.current
        var pitStopOpen by remember { mutableStateOf(false) }
        var pitStopHoverIdx by remember { mutableIntStateOf(-1) }
        val latestOnQuickAdd by rememberUpdatedState(onQuickAdd)
        val latestOnPitStopSelect by rememberUpdatedState(onPitStopSelect)
        val pitStopItems: List<Triple<String, String, Color>> = listOf(
            Triple(CategoryCatalog.TYPE_EXPENSE, stringResource(R.string.label_expense), WalletzColors.Expense),
            Triple(CategoryCatalog.TYPE_INCOME, stringResource(R.string.label_income), WalletzColors.Income),
            Triple(CategoryCatalog.TYPE_TRANSFER, stringResource(R.string.label_transfer), WalletzColors.TextPrimary)
        )
        Box(
            modifier = Modifier.zIndex(if (pitStopOpen) 20f else 1f),
            contentAlignment = Alignment.BottomEnd
        ) {
            // F1 Pit-Stop Hold-and-Flick Floating Liquid Glass Capsules (0 pixels when idle)
            pitStopItems.forEachIndexed { idx, (_, label, dotColor) ->
                val isHovered = pitStopHoverIdx == idx
                val itemOffsetY by animateDpAsState(
                    targetValue = if (pitStopOpen) (-((idx + 1) * 54 + 14)).dp else 0.dp,
                    animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
                    label = "pitstop_y_$idx"
                )
                val itemScale by animateFloatAsState(
                    targetValue = if (!pitStopOpen) 0.55f else if (isHovered) 1.09f else 1f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.liquid(),
                    label = "pitstop_scale_$idx"
                )
                val itemAlpha by animateFloatAsState(
                    targetValue = if (pitStopOpen) 1f else 0f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else WalletzMotion.enter(150),
                    label = "pitstop_alpha_$idx"
                )
                if (pitStopOpen || itemAlpha > 0.02f) {
                    GlassSurface(
                        backdrop = backdrop,
                        shape = CircleShape,
                        variant = GlassVariant.Regular,
                        accent = if (isHovered) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        blurOverride = MotionLabStore.glassBlurDp,
                        lens = GlassLens.Subtle,
                        modifier = Modifier
                            .offset { IntOffset(0, with(fabDensity) { itemOffsetY.roundToPx() }) }
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                                alpha = itemAlpha
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = HigSpace.Card, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isHovered) MaterialTheme.colorScheme.onPrimary else dotColor)
                            )
                            Text(
                                text = label,
                                style = WalletzText.NumericCaption.copy(
                                    fontWeight = if (isHovered) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isHovered) MaterialTheme.colorScheme.onPrimary else WalletzColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            GlassIconButton(
                backdrop = backdrop,
                onClick = {},
                label = plusCd,
                visualSize = islandSize,
                modifier = Modifier
                    .size(islandSize)
                    .onGloballyPositioned { fabHolder.coords = it }
                    .pointerInput(Unit) {
                        val step0Min = with(fabDensity) { 42.dp.toPx() }
                        val step1Min = with(fabDensity) { 98.dp.toPx() }
                        val step2Min = with(fabDensity) { 154.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var triggeredPitStop = false
                            val holdJob = scope.launch {
                                delay(220L)
                                triggeredPitStop = true
                                pitStopOpen = true
                                pitStopHoverIdx = -1
                                fabHaptics.confirm()
                                IosTockSoundEngine.playTock(fabContext)
                            }
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    holdJob.cancel()
                                    if (triggeredPitStop) {
                                        val picked = pitStopHoverIdx
                                        pitStopOpen = false
                                        pitStopHoverIdx = -1
                                        if (picked in pitStopItems.indices) {
                                            fabHaptics.confirm()
                                            latestOnPitStopSelect(pitStopItems[picked].first)
                                        }
                                    } else {
                                        fabHaptics.tick()
                                        latestOnQuickAdd()
                                    }
                                    break
                                }
                                if (triggeredPitStop) {
                                    change.consume()
                                    val upwardPx = down.position.y - change.position.y
                                    val nextHover = when {
                                        upwardPx >= step2Min -> 2
                                        upwardPx >= step1Min -> 1
                                        upwardPx >= step0Min -> 0
                                        else -> -1
                                    }
                                    if (nextHover != pitStopHoverIdx) {
                                        pitStopHoverIdx = nextHover
                                        if (nextHover >= 0) {
                                            fabHaptics.selection()
                                            IosTockSoundEngine.playTock(fabContext)
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                val plusRot by animateFloatAsState(
                    targetValue = if (pitStopOpen) 45f else 0f,
                    animationSpec = if (WalletzMotion.isReduced) snap() else HigMotion.bouncyPress(),
                    label = "fab_pitstop_rot"
                )
                Canvas(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = plusRot }
                ) {
                    val stroke = 2.2.dp.toPx()
                    val cX = size.width / 2f
                    val cY = size.height / 2f
                    val arm = size.minDimension * 0.40f
                    drawLine(
                        color = WalletzColors.TextPrimary,
                        start = Offset(cX - arm, cY),
                        end = Offset(cX + arm, cY),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = WalletzColors.TextPrimary,
                        start = Offset(cX, cY - arm),
                        end = Offset(cX, cY + arm),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
